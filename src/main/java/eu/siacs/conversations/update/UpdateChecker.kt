package eu.siacs.conversations.update

import eu.siacs.conversations.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class UpdateChecker(private val client: OkHttpClient) {

    fun checkForUpdate(channel: UpdateChannel, transitionTarget: UpdateChannel? = null): CheckResult {
        // fetchReleases() returns null only on a genuine failure to check (no connectivity, a
        // timeout, GitHub erroring/rate-limiting, an unparseable response) -- never for a
        // legitimately empty release list, which parses fine as an empty List. Treating that
        // failure as UpToDate would tell the user they're current when the check never actually
        // ran; CheckFailed keeps "we don't know" distinct from "confirmed you're current."
        var failure: CheckResult = CheckResult.CheckFailed
        val releases = mutableListOf<JSONObject>()
        var page = 1
        do {
            val batch = fetchReleases(page) { failure = it } ?: return failure
            releases.addAll(batch.releases)
            page++
        } while (batch.hasNext)
        val current = parseVersion(stripBuildMeta(BuildConfig.VERSION_NAME)) ?: return CheckResult.CheckFailed
        // The notes of every release on this channel, whatever it compares to the installed
        // version -- bug-report matching reads these after ANY outcome (an update available, up
        // to date, ...). A report's fix can be named in a release the phone has already installed.
        lastReleaseNotes = releases
            .filter { releaseMatchesChannel(it.optString("tag_name"), channel) }
            .mapNotNull { release ->
                val tag = release.optString("tag_name")
                if (parseVersion(tag) == null) return@mapNotNull null
                NewerRelease(tag, release.optString("body"))
            }

        val best = releases
            .filter { releaseMatchesChannel(it.optString("tag_name"), channel) }
            .mapNotNull { release ->
                val tag = release.optString("tag_name")
                val version = parseVersion(tag) ?: return@mapNotNull null
                val apkUrl = findApkAsset(release) ?: return@mapNotNull null
                Triple(version, apkUrl, tag) to release
            }
            .maxWithOrNull { (a, _), (b, _) ->
                fun priority(version: SemVer): Int {
                    val tier = UpdateChannel.fromVersion("${version.major}.${version.minor}.${version.patch}" +
                        (version.preType?.let { "-$it.${version.preNum}" } ?: ""))
                    return if (transitionTarget != null && tier != null && tier.ordinal < channel.ordinal &&
                        compareSemver(version, current) > 0) 1 else 0
                }
                val rank = priority(a.first).compareTo(priority(b.first))
                if (rank != 0) rank else compareSemver(a.first, b.first)
            }
            ?: return CheckResult.UpToDate
        val (bestTriple, bestRelease) = best

        // Notes of every release on this channel newer than what is installed, not just the
        // newest: several can be published between two checks, and a bug-report ID may be named
        // in any of them.
        val newer = releases
            .filter { releaseMatchesChannel(it.optString("tag_name"), channel) }
            .mapNotNull { release ->
                val tag = release.optString("tag_name")
                val version = parseVersion(tag) ?: return@mapNotNull null
                if (compareSemver(version, current) <= 0) return@mapNotNull null
                NewerRelease(tag, release.optString("body"))
            }

        val cmp = compareSemver(bestTriple.first, current)
        return when {
            cmp > 0 -> CheckResult.UpdateAvailable(
                UpdateInfo(
                    versionName = bestTriple.third,
                    channel = channel,
                    downloadUrl = bestTriple.second,
                    releaseNotes = bestRelease.optString("body"),
                    releaseTitle = bestRelease.optString("name"),
                ),
                newer,
            )
            cmp < 0 -> CheckResult.ChannelBehind
            else -> CheckResult.UpToDate
        }
    }

    /** A release's version and notes, as far as bug-report matching needs it. */
    data class NewerRelease(val versionName: String, val notes: String)

    /** Notes of all channel releases seen by the most recent [checkForUpdate] call. */
    @Volatile
    var lastReleaseNotes: List<NewerRelease> = emptyList()
        private set

    sealed class CheckResult {
        data class UpdateAvailable(
            val info: UpdateInfo,
            val newerReleases: List<NewerRelease> = emptyList(),
        ) : CheckResult()
        object UpToDate : CheckResult()
        // The best release on this channel is older than what is currently installed.
        // Shown when the user switches to a less-cutting-edge channel mid-cycle.
        object ChannelBehind : CheckResult()
        // The check itself couldn't complete (no connectivity, a timeout, GitHub
        // erroring/rate-limiting, an unparseable response) -- never claim UpToDate for this.
        object CheckFailed : CheckResult()
        data class RateLimited(val retryAtMillis: Long?) : CheckResult()
    }

    /** Every published release with an APK asset, newest first, regardless of channel or how
     * it compares to the installed version. Powers the developer-options manual version picker,
     * which deliberately bypasses the checkForUpdate() upgrade-only restriction. */
    fun listReleases(): List<UpdateInfo> {
        val releases = fetchReleases(1, pageSize = 50)?.releases ?: return emptyList()
        return releases
            .mapNotNull { release ->
                val tag = release.optString("tag_name")
                if (tag.isNullOrEmpty()) return@mapNotNull null
                val version = parseVersion(tag) ?: return@mapNotNull null
                val apkUrl = findApkAsset(release) ?: return@mapNotNull null
                Triple(version, apkUrl, tag) to release
            }
            .sortedWith { (a, _), (b, _) -> compareSemver(b.first, a.first) }
            .map { (triple, release) ->
                val (_, apkUrl, tag) = triple
                val channel = when {
                    tag.contains("-alpha.") -> UpdateChannel.ALPHA
                    tag.contains("-beta.") -> UpdateChannel.BETA
                    tag.contains("-rc.") -> UpdateChannel.RC
                    else -> UpdateChannel.STABLE
                }
                UpdateInfo(
                    versionName = tag,
                    channel = channel,
                    downloadUrl = apkUrl,
                    releaseNotes = release.optString("body"),
                    releaseTitle = release.optString("name"),
                )
            }
    }

    private data class ReleasePage(val releases: List<JSONObject>, val hasNext: Boolean)

    private fun fetchReleases(
        page: Int,
        pageSize: Int = 100,
        onRateLimit: (CheckResult.RateLimited) -> Unit = {},
    ): ReleasePage? {
        val request = Request.Builder()
            .url("https://api.github.com/repos/DiMaxBrand/Impulse/releases?per_page=$pageSize&page=$page")
            .header("Accept", "application/vnd.github+json")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 403 || response.code == 429) {
                        val message = runCatching {
                            JSONObject(response.peekBody(8192).string()).optString("message")
                        }.getOrDefault("")
                        val exhausted = response.header("X-RateLimit-Remaining") == "0"
                        if (response.code == 429 || exhausted || message.contains("rate limit", ignoreCase = true)) {
                            val now = java.time.Instant.now()
                            val retry = response.header("Retry-After")?.let { value ->
                                runCatching {
                                    value.toLongOrNull()?.takeIf { it >= 0 }?.let(now::plusSeconds)
                                        ?: java.time.ZonedDateTime.parse(value, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
                                }.getOrNull()
                            } ?: if (exhausted) response.header("X-RateLimit-Reset")?.toLongOrNull()?.let {
                                runCatching { java.time.Instant.ofEpochSecond(it) }.getOrNull()
                            } else null
                            onRateLimit(CheckResult.RateLimited(retry?.takeIf { it > now }?.let {
                                runCatching { it.toEpochMilli() }.getOrNull()
                            }))
                        }
                    }
                    return null
                }
                val body = response.body?.string() ?: return null
                val array = JSONArray(body)
                ReleasePage(
                    (0 until array.length()).map { array.getJSONObject(it) },
                    response.header("Link")?.contains("rel=\"next\"") == true,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Complete history for support's chat-derived overview, including fixes older than this APK.
     * A partial/failed history is not an authoritative "still waiting" answer. */
    fun trackingHistory(): List<NewerRelease>? {
        val notes = mutableListOf<NewerRelease>()
        var page = 1
        while (true) {
            val request = Request.Builder()
                .url("https://api.github.com/repos/DiMaxBrand/Impulse/releases?per_page=100&page=$page")
                .header("Accept", "application/vnd.github+json").build()
            val array = try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return null
                    JSONArray(response.body?.string() ?: return null)
                }
            } catch (_: Exception) { return null }
            for (i in 0 until array.length()) {
                val release = array.getJSONObject(i)
                val tag = release.optString("tag_name")
                if (!release.optBoolean("draft") && parseVersion(tag) != null && findApkAsset(release) != null) {
                    notes += NewerRelease(tag, release.optString("body"))
                }
            }
            if (array.length() < 100) return notes
            page++
        }
    }

    private fun findApkAsset(release: JSONObject): String? {
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name")
            if (name.endsWith(".apk")) {
                return asset.optString("browser_download_url")
            }
        }
        return null
    }

    private fun releaseMatchesChannel(tag: String, channel: UpdateChannel): Boolean {
        val base = stripBuildMeta(tag)
        val isStable = !base.contains('-')
        // Each channel is inclusive of all tiers at or above it in stability, so that
        // e.g. a beta subscriber automatically receives an RC or stable release when it
        // drops — without having to manually switch channels.
        return when (channel) {
            UpdateChannel.STABLE -> isStable
            UpdateChannel.RC    -> isStable || base.contains("-rc.")
            UpdateChannel.BETA  -> isStable || base.contains("-rc.") || base.contains("-beta.")
            UpdateChannel.ALPHA -> isStable || base.contains("-rc.") || base.contains("-beta.") || base.contains("-alpha.")
        }
    }

    companion object {
        fun stripBuildMeta(version: String): String = version.substringBefore('+')

        data class SemVer(
            val major: Int,
            val minor: Int,
            val patch: Int,
            val preType: String?,
            val preNum: Int,
        )

        fun parseVersion(raw: String): SemVer? {
            val base = stripBuildMeta(raw)
            val dashIdx = base.indexOf('-')
            val corePart = if (dashIdx >= 0) base.substring(0, dashIdx) else base
            val prePart = if (dashIdx >= 0) base.substring(dashIdx + 1) else null

            val parts = corePart.split('.')
            if (parts.size < 3) return null
            val major = parts[0].toIntOrNull() ?: return null
            val minor = parts[1].toIntOrNull() ?: return null
            val patch = parts[2].toIntOrNull() ?: return null

            var preType: String? = null
            var preNum = 0
            if (prePart != null) {
                val dotIdx = prePart.lastIndexOf('.')
                if (dotIdx >= 0) {
                    preType = prePart.substring(0, dotIdx)
                    preNum = prePart.substring(dotIdx + 1).toIntOrNull() ?: 0
                } else {
                    preType = prePart
                }
            }
            return SemVer(major, minor, patch, preType, preNum)
        }

        // Shared by every place that decides whether a *stored* version string (pending or
        // already-downloaded) is still worth acting on — file/pref presence alone isn't enough,
        // since whatever wrote it can only be trusted at the moment it ran; what's actually
        // installed can move on without that state ever being told to reconcile. Always re-derive
        // from BuildConfig.VERSION_NAME — the one source of truth for what's running right now —
        // rather than some other cached "current version" value that could itself be stale.
        fun isNewerThanInstalled(versionName: String?): Boolean {
            if (versionName == null) return false
            val current = parseVersion(stripBuildMeta(BuildConfig.VERSION_NAME)) ?: return true
            val candidate = parseVersion(versionName) ?: return false
            return compareSemver(candidate, current) > 0
        }

        fun compareSemver(a: SemVer, b: SemVer): Int {
            val core = compareValuesBy(a, b, { it.major }, { it.minor }, { it.patch })
            if (core != 0) return core
            // stable (no pre) > any pre-release
            if (a.preType == null && b.preType != null) return 1
            if (a.preType != null && b.preType == null) return -1
            if (a.preType == null && b.preType == null) return 0
            // From 1.16, the suffix number is shared across all unstable channels.
            // Older versions retain their historical channel-first ordering.
            if ((a.major > 1 || (a.major == 1 && a.minor >= 16)) &&
                a.preType in listOf("alpha", "beta", "rc") && b.preType in listOf("alpha", "beta", "rc")) {
                return a.preNum.compareTo(b.preNum)
            }
            val preOrder = listOf("alpha", "beta", "rc")
            val aOrd = preOrder.indexOf(a.preType)
            val bOrd = preOrder.indexOf(b.preType)
            val ordCmp = aOrd.compareTo(bOrd)
            if (ordCmp != 0) return ordCmp
            return a.preNum.compareTo(b.preNum)
        }
    }
}

internal fun githubRateLimitMessage(context: android.content.Context, retryAtMillis: Long?): String {
    if (retryAtMillis == null) return context.getString(eu.siacs.conversations.R.string.updates_github_rate_limit)
    val time = android.text.format.DateUtils.formatDateTime(
        context, retryAtMillis, android.text.format.DateUtils.FORMAT_SHOW_TIME or
            (if (android.text.format.DateUtils.isToday(retryAtMillis)) 0 else android.text.format.DateUtils.FORMAT_SHOW_DATE),
    )
    return context.getString(eu.siacs.conversations.R.string.updates_github_rate_limit_retry, time)
}
