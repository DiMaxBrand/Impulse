package eu.siacs.conversations.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import eu.siacs.conversations.R
import java.io.File
import java.io.IOException

object UpdateDownloader {

    fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    // Update APKs live in their own subfolder, exclusive to this feature — never shared with
    // received attachments or anything else — so it can be wiped wholesale without risk.
    const val UPDATES_SUBDIR = "impulse_updates"

    fun startDownload(context: Context, info: UpdateInfo): Long {
        // Only drops the stale "downloaded and ready" *pointer* from prefs — not the files
        // themselves (ApkCleanupWorker's nightly run owns that). Deleting here used to also mean
        // clearing pendingReleaseTitle/pendingReleaseNotes moments after the caller had just set
        // them for *this* download — clearDownloadedApk() only touches the stale pointer, not
        // those.
        UpdatePreferences(context).clearDownloadedApk()
        val subPath = "$UPDATES_SUBDIR/impulse-update-${info.versionName}.apk"
        // Versioned filenames mean a different version never collides — but re-fetching the exact
        // same version (nightly cleanup hasn't run yet since an earlier download of it) could
        // land on a file that's already there. Rather than lean on DownloadManager's own
        // overwrite behavior at an existing destination — not something worth trusting blindly
        // across every Android version/storage mode — just clear that one file explicitly first.
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        fun request() = DownloadManager.Request(Uri.parse(info.downloadUrl))
            .setTitle("Impulse ${info.versionName}")
            .setDescription("Downloading update…")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        try {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { directory ->
                File(directory, subPath).delete()
                return dm.enqueue(request().setDestinationInExternalFilesDir(
                    context, Environment.DIRECTORY_DOWNLOADS, subPath,
                ))
            }
        } catch (_: SecurityException) {
            // Some devices reject external app directories owned by a clone profile.
        } catch (_: IllegalStateException) {
            // External app storage may be unavailable.
        }
        // Let DownloadManager pick its own destination inside this profile.
        return try {
            dm.enqueue(request())
        } catch (_: SecurityException) {
            -1L
        } catch (_: IllegalStateException) {
            -1L
        }
    }

    internal fun privateUpdatesDir(context: Context) = File(context.filesDir, UPDATES_SUBDIR)

    @Synchronized
    private fun resolveDownloadedApk(context: Context, dm: DownloadManager, id: Long, localUri: String?): DownloadProgress {
        val externalDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val originalPath = localUri?.let(Uri::parse)?.takeIf { it.scheme == "file" }?.path
        val originalFile = originalPath?.let(::File)
        if (externalDir != null && originalFile?.parentFile == File(externalDir, UPDATES_SUBDIR) &&
            originalFile.isFile && originalFile.canRead()
        ) return DownloadProgress.Complete(requireNotNull(localUri))

        // The system-owned destination need not be a readable file path. Copy via the
        // download descriptor before sharing the APK with either installer.
        val directory = privateUpdatesDir(context)
        val apk = File(directory, "download-$id.apk")
        if (apk.isFile && apk.length() > 0) return DownloadProgress.Complete(Uri.fromFile(apk).toString())
        val partial = File(directory, "download-$id.partial")
        return try {
            directory.mkdirs()
            android.os.ParcelFileDescriptor.AutoCloseInputStream(dm.openDownloadedFile(id)).use { input ->
                partial.outputStream().use { output -> input.copyTo(output) }
            }
            if (partial.length() == 0L || !partial.renameTo(apk)) throw IOException("Could not save update APK")
            DownloadProgress.Complete(Uri.fromFile(apk).toString())
        } catch (_: IOException) {
            DownloadProgress.Failed(context.getString(R.string.update_download_error_file_error))
        } catch (_: SecurityException) {
            DownloadProgress.Failed(context.getString(R.string.update_download_error_file_error))
        } finally {
            partial.delete()
        }
    }

    fun cancelDownload(context: Context, downloadId: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.remove(downloadId)
    }

    fun queryProgress(context: Context, downloadId: Long): DownloadProgress {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(downloadId)
        dm.query(query).use { cursor ->
            if (!cursor.moveToFirst()) return DownloadProgress.Unknown
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val fraction = if (total > 0) downloaded.toFloat() / total.toFloat() else 0f
            return when (status) {
                DownloadManager.STATUS_RUNNING ->
                    DownloadProgress.InProgress(fraction, statusText = null, downloaded, total)
                DownloadManager.STATUS_PENDING ->
                    DownloadProgress.InProgress(
                        fraction,
                        context.getString(R.string.update_download_status_queued),
                        downloaded,
                        total,
                    )
                DownloadManager.STATUS_PAUSED ->
                    DownloadProgress.InProgress(fraction, pausedReasonText(context, reason), downloaded, total)
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                    resolveDownloadedApk(context, dm, downloadId, localUri)
                }
                DownloadManager.STATUS_FAILED ->
                    DownloadProgress.Failed(failedReasonText(context, reason))
                else -> DownloadProgress.Unknown
            }
        }
    }

    private fun pausedReasonText(context: Context, reason: Int): String = when (reason) {
        DownloadManager.PAUSED_WAITING_FOR_NETWORK ->
            context.getString(R.string.update_download_status_waiting_for_network)
        DownloadManager.PAUSED_WAITING_TO_RETRY -> context.getString(R.string.update_download_status_retrying)
        DownloadManager.PAUSED_QUEUED_FOR_WIFI ->
            context.getString(R.string.update_download_status_waiting_for_wifi)
        else -> context.getString(R.string.update_download_status_paused)
    }

    private fun failedReasonText(context: Context, reason: Int): String = when (reason) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> context.getString(R.string.update_download_error_insufficient_space)
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> context.getString(R.string.update_download_error_device_not_found)
        DownloadManager.ERROR_CANNOT_RESUME -> context.getString(R.string.update_download_error_cannot_resume)
        DownloadManager.ERROR_HTTP_DATA_ERROR -> context.getString(R.string.update_download_error_http_data)
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> context.getString(R.string.update_download_error_too_many_redirects)
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> context.getString(R.string.update_download_error_unhandled_http_code)
        DownloadManager.ERROR_FILE_ERROR -> context.getString(R.string.update_download_error_file_error)
        else -> context.getString(R.string.update_download_error_generic)
    }

    fun installApk(context: Context, filePath: String) {
        UpdateTimingHistory.markInstallStart(context)
        val file = File(Uri.parse(filePath).path ?: filePath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    sealed class DownloadProgress {
        data class InProgress(
            val fraction: Float,
            val statusText: String? = null,
            val downloadedBytes: Long = 0L,
            val totalBytes: Long = 0L,
        ) : DownloadProgress()
        data class Complete(val localUri: String) : DownloadProgress()
        data class Failed(val reasonText: String) : DownloadProgress()
        object Unknown : DownloadProgress()
    }
}
