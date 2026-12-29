# Impulse — To-Do

## Incoming ringtone offer

- [ ] Device-test the first-launch preview with a system ringtone, an app-specific Android notification sound, and a HyperOS workaround sound. Check both choices, Back dismissal, rotation, silent channels, and Classic mode; check that playback stops when leaving the app.

## 1.16 — in progress

- [ ] Unified onboarding: device-test new and existing account setup, CAPTCHA and external registration links, certificate login, backup restore and QR invites; verify avatar publishing/privacy, interruptions and process restart, update-channel transitions and update-now, permissions, and the playful progress indicator. Test Expressive and Liquid Glass appearances before promotion.
- [x] Update channels: one increasing unstable sequence now spans alpha, beta and RC while preserving pre-1.16 ordering compatibility. The updater and channel-transition logic are included in every 1.16 release.
- [x] Update-channel transition option: keep receiving eligible updates while progressing toward a chosen more stable channel, never accepting older builds. Device-check the picker and installed-update progression.
- [x] Onboarding: initial-account setup now opens an expressive welcome tour for editing, local pins, the message menu and Liquid Glass before notification setup.
- [ ] Replace the remaining tour illustration with cropped real app footage: pin and jump. The edit/save and Liquid Glass slides use looping real-app recordings, and the context-menu slide uses a real-app screenshot. Integrate update-channel choice into onboarding and device-test the first-run flow, including later standalone permission prompts.

## Launcher icon — 1.16

- [x] Migrate everyone to the Impulse icon once in 1.16; people can switch back to Conversations afterward.


## Liquid Glass playground physics — 1.15.1-rc.9

- [x] Some jitter remains when holding pieces squashed against another piece or the floor (observed in RC 19); accepted as a known playground limitation for 1.15.1.

- `BUG-8RSC`: distinguish resting support from impact pressure. Real physics should squash on
  momentum-driven impacts (including the floor), while finger-driven compression follows live
  contact pressure and releases as soon as contact pressure eases. Keep the deformed visual bounds
  synchronized with collision fixtures. Static weight alone should not squash or cause idle
  bouncing. Preserve the independent Real physics, Do not squash, and rotation controls. In the
  playground layout, put field height/width before the action buttons and keep those buttons closest
  to the field.
- Check on device that gravity still acts with Slippery floor off, and that bodies stay still at rest.
- Check on device that a fast swipe can launch a resting body and that impact squash/recovery settles
  without a repeated bounce loop.

## Demo conversations

- [x] Add an isolated, opt-in demo using the real list and chat screens, temporary conversations, a bottom-left exit control, and local-only message and status actions.
- [ ] Device-test the demo, including real Liquid Glass animations, grouped photos, status changes, and recovery to the real list. Test demo voice recording and the local call flow on device. Add safe simulation for reactions and remaining actions; these currently report that they are unavailable.

## Custom predictive-back transitions

- [ ] Add and device-test custom predictive-back animations across screens, starting with the conversation list and chat. This is not a 1.15 stable-release blocker.

## Message activity indicators — 1.16

- [x] Add transient chat indicators for more than typing. Use distinct states for recording audio, recording video, opening the gallery, choosing a file, and choosing a location or contact. The compact gallery-selection state speaks through the existing gallery icon alone; it does not claim photo or video before a choice is made.
- [x] Show distinct transfer states for uploading audio, a photo, a video, and a file. Pair the upload affordance with the media-type icon so the activity is understandable at a glance. For an active upload, keep the compact activity indicator non-tappable and show a smooth, wavy linear progress indicator in the unused horizontal space to its right rather than opening a dialog.
- [x] Keep every activity indicator informational and non-tappable: no explanatory card or dialog. The icon, optional upload/media-type pairing, and upload progress are sufficient to explain the transient state at a glance.
- [x] Implement the animated recording-microphone geometry: `AnimatedRecordingMicrophone` keeps the Material Symbols Rounded silhouette while independently moving the capsule and the two sides of its U-shaped support. It is deterministic rather than an audio-level meter, so a recipient is never misled into thinking they are hearing live volume, and is shown through the transient-status protocol.
- [x] Define a lightweight, rate-limited protocol for upload progress. It transmits the state plus media type and coarse progress only while an upload is active, expires promptly, survives receiver reconnects through heartbeats, and is optional so older XMPP clients simply ignore it. It follows the existing Send chat states privacy control.
- [ ] Device-test interoperability with other XMPP clients, expiration and multi-device behavior.

## Message layout comparison — beta.362

- Slightly mute timestamps and neutral metadata. Add an off-by-default developer flag for the pre-beta-357 message and reaction layout.

## Multiline edit animation — beta.361

- Preserve per-character edit animation while keeping multiline text in one paragraph for word wrapping and explicit line breaks.
- Ignore reflected self-account editing indicators and clear stale Saved Messages editing flags.

## Single-line status placement — beta.360

- Allow a taller status footer to share a single text line while retaining the multiline overlap guard.

## Thumbnail clarity and text status — beta.359

- Decode cropped previews at a suitable resolution with a separate cache key, and remeasure message status placement when the text layout becomes available. Long-distance navigation still needs a fully prepared viewport transition.

## Scroll transition overlap — beta.358

- Suppress message placement animations during button-driven navigation, scrolling, and the first settled frames after a history-window swap.

## Dynamic text/status layout — beta.357

- Measure the final line and complete status footer together: share the final line when possible, widen short bubbles within their limit, and use a separate footer line when needed. Specialized content retains its existing footer layout.
- Remove unconditional extra bubble padding for reactions. Measure the reaction row against the footer's horizontal bounds to choose attachment or separate placement.

## Captioned media sizing — beta.356

- Size single photo/video bubbles from the preview and wrap captions inside that width. Use a centered crop for very tall previews, a narrow media frame and consistent downloading proportions; retain the full image in the viewer.

## Message avatars — beta.355

- Reserve space for outgoing avatars beside wide message bubbles and media groups, and clarify the incoming/outgoing avatar switches.

## Release note headings — beta.354

- Show the localized What's new heading in displayed release notes, while keeping developer notes labeled and visible only for support accounts.

## Reply status wording — beta.353

- Use «Делаю» for the Russian Working reply status.

## Localized release notes — beta.352

- Select Russian or English release titles and notes for the app language, and show developer notes in the app only to support accounts. Keep the full GitHub release body for tracking IDs and public access.

## Add contact help sizing — beta.351

- Give the address help card an explicit screen-aware width and more vertical room for its instructions and actions.

## Add contact help — beta.350

- Explain where to find an Impulse address and provide shortcuts to scan a contact QR code, invite someone, or enter an address.

## Automatic download preference compilation — beta.349

- `BUG` release build failure: the network-specific preference defaults are literal booleans and byte counts, while existing helpers interpret arguments as Android resource IDs. Add literal-default overloads and use long byte-count defaults.

## Automatic download compile fix — beta.348

- Add the missing Android ConnectivityManager import used by the separate Wi-Fi/mobile download policy. Beta 347 failed Java compilation before release creation.

## Separate automatic media download networks — beta.347

- Incoming automatic downloads have independent Wi-Fi and mobile-data switches and size limits. Both switches default on; Wi-Fi defaults to 50 MiB, mobile data to 5 MiB. The size choices no longer include Never; the network switch controls whether downloads are automatic.

## Reply status message row — beta.346

- Show the active local reply status as a clear-glass chip above the composer with animated dots, a picker control and a clear action. The status picker overlay no longer captures taps across its full area or shows Android’s default gray tap indication outside the actual choices.

## ARM64-only distribution — beta.339

- GitHub releases now produce and attach only `Impulse_arm64.apk`. Android 8 did not guarantee
  ARM64, but the unsupported 32-bit ARM and x86/ChromeOS paths would otherwise add native-library
  packaging work and large downloads for devices Impulse is no longer intended to support.
- The updater remains a single-asset downloader; no universal or split-APK fallback is retained.

## Reply status — beta.333

- Native Working/Checking/Waiting transitions, manual clear, optional clear on the next text or
  attachment send, account/peer-scoped state and 30-minute expiry. No chat body/unread item is sent;
  receiving a status sends no automatic reply. Updated clients advertise the protocol. Hidden
  archive events and self-device copies use timestamps/clear tombstones to reject stale replays.
- Attachments and exact `...` suggestion open the chooser in both styles. Material expands the
  selected entry over its attachment container. Glass opens an independently blurred upper plane
  sampling the attachment menu below, without merging into it, preferring room below the entry.
- Local chip permits changing/removing the status; peer indicator shares the typing slot. Dot
  motion follows the full-animation setting. Older clients ignore the extension. End-to-end
  multi-device delivery and UI still need verification with updated phones.

## Reply-status manager registration — beta.335

- `BUG-ST3N`: beta.333 created the ReplyStatusManager but did not register it in the per-connection
  manager map, so selecting a status dereferenced a null manager. It is now registered and every
  UI/parser lookup tolerates the brief connection-starting state by showing the existing connect
  message or skipping a transient inbound event rather than crashing.

## Recording waveform and paused preview — beta.332

- Live recording envelope is median-binned into a fixed number of displayed bars, smoothing only
  the visual values. It extends behind a washed-out timer/dot area. The full history is rebinned as
  recording grows. Pausing removes the dot, moves the Expressive timer and exposes a central preview
  play control; the adjacent control becomes a resume microphone. The glass timer panel stays wide.
- Pauses finalize encoded segments for reliable Ogg/MP4 preview. Resuming starts another segment;
  sending remuxes their encoded samples without re-encoding. Final recordings retain normal naming.
- Discard animates into the bin mouth with a fixed left clip. Expressive Send retains active colors
  while the existing one-second guard still ignores early taps. Reply status and recording send
  launch morphs are covered in beta.333 and beta.334 respectively.
- Paused preview, resumed export and physical-phone rendering require device verification.

## Liquid Glass send launch — beta.334

- Text launches a visual copy from the composer; voice launches a copy of the minutes/seconds
  label. Both resize with horizontal liquid wobble over 880 ms and fade into a recording of the
  actual destination bubble, including its contents and tail, before revealing the ordinary row.
- Existing rows draw from their previous positions while reserving the new bubble's space. A
  newest send moves older messages up by the full insertion height; when messages exist on both
  sides, half of that space is reserved on each side. Rapid sends retain the current visual offsets.
- Sending is independent of the effect. Prepared voice files supply their own exact message ID.
  Off-screen destinations use the ordinary row; no forced history jump. Scrolling, backgrounding,
  chat changes and disabling full effects cancel visual copies. The effect is Liquid Glass only.
- Compile and focused geometry/state regression checks cover endpoints, finite voice geometry,
  wobble settling, displacement, rapid sends and cleanup. Physical-phone animation quality,
  simultaneous arrival, paused voice export and multi-device Reply status still need verification.

## Composer-origin Liquid Glass launch — beta.341

- The composer is captured as rendered pixels before send and held as an independent layer. It must
  remain opaque at launch and morph from its original position/shape into the message bubble; a
  separate transparent overlay or fade handoff breaks the effect. Each rapid send keeps its own
  capture so later input cannot overwrite an earlier launch.

## Tailed Liquid Glass launch — beta.336

- `BUG-6FM3`: the tailed launch shape is a Compose GenericShape, while the backdrop library's
  lens effect only accepts rounded-corner shapes. The launch keeps its glass blur and continuous
  growing tail, but no longer requests the incompatible lens effect, preventing the attach crash.

## Share Location resume — beta.337

- `BUG-UG4P`: a cached location can arrive synchronously while Share Location resumes. Its
  location-dot overlay intentionally has no bitmap icon, but the Kotlin conversion made that
  optional parameter non-null and crashed the marker refresh. The icon contract is nullable again.

## Remaining chat gap after beta.329 — beta.331

- `BUG-PQK4` persists on the updated phone. Padding is now limited to actual occlusion measured
  in screen coordinates, preventing stale visible-IME reports or adjustResize from reserving
  keyboard space twice. Layout changes recompute the remaining occlusion after a late resize.
- Added cases for an incorrectly visible IME, an already-resized frame, and partial/late resize.
  This needs confirmation on the affected Xiaomi; the earlier resume reset alone did not solve it.

## Fixed-item notification navigation — beta.330

- Notifications that a tracked fix/change is available now open Updates and request the same
  check as "Check now". The request is consumed once; returning from an installer or ordinary
  resume does not repeat it. Existing Updates activities receive the new intent as well.

## Chat shifted after returning to the app — beta.329

- `BUG-PQK4`: reconcile Liquid Glass keyboard padding on every activity resume, including when
  the glass handler is already installed. Clear interrupted animation state and request fresh insets.
  Settled hidden-keyboard insets reserve no space, even if a stale height is supplied; animation
  frames still interpolate normally. Material/tablet layouts retain their existing handling.
- Regression checks cover interrupted animation recovery, hide animation, repeat setup/resume,
  and unaffected Material/tablet frames. The reported Xiaomi resume sequence needs phone testing.

## Accidental voice recording taps — beta.328

- The send button is inactive for the first 1,000 ms of active recording time. Early send taps
  are ignored and the recording continues; nothing is discarded. Pause time does not count.
  Compose recording uses a monotonic clock and stops
  failed/empty files from being committed. The legacy recorder applies the threshold at the send
  tap, before its delayed stop, and releases the recorder even if stopping fails.

## Audio preparation failure — beta.327

- `BUG-A5TM`, `BUG-XNXU`: handle `MediaPlayer.prepare()` failures instead of letting them crash the play/seek
  tap. Release failed players, clear active playback, expose an EN/RU retry message, and consume
  asynchronous media errors without marking audio listened or advancing automatically.
- The report does not establish why the original file could not be prepared; malformed or
  unsupported media remains unplayable, with a retryable failure instead of an app crash.

## Tracking references — beta.326

- Include `BUG-B33K`, `BUG-TVKQ`, and the test report `BUG-2BAW` in beta.326's release description
  (user request, 2026-11-06). This release only bumps the version and closes tracking references.
  `BUG-B33K` and `BUG-TVKQ` are duplicate reports of the Glass lab constructor crash in beta 254, already fixed
  in beta 255 by commit `9643f2a61` under `BUG-WXZ7`. Describe this as linking older reports
  to an existing fix, not as a newly fixed crash.

## Surface glass and sampling cost — beta.322

- User selected style 2, **Surface**, for playground controls: clear optics plus a translucent
  surface, without the separate fog layer. Clear prototype objects stay clear.
- Adaptive ink records 96×32 samples before GPU readback; readbacks are serialized and spaced,
  and pause during control dragging and playground transitions. Initial ink follows the theme.
- The mode overlay has its own composition scope; page opacity is applied in graphics layers.
  Glass-lab slider preferences are debounced while the visual values remain immediate.
- Stationary drag wrappers use CenterStart alignment: the slider track is centred behind its thumb,
  and both navigation layers and the indicator share the bar's vertical centre (beta.321 offset fix).
- Actual frame pacing still needs phone verification; desktop compilation is not a GPU benchmark.

## Glass playground and dragging — beta.321

- Slider/tab gestures live on stationary parents, with synchronous drag targets and direct position
  tracking; only settling/press/velocity deformation springs. Toggle/button press mechanics retain
  their spring behavior. The playground lens tracks window-space pointer travel and squishes at bounds.
- Prototype controls use adaptive frosted glass; test pieces remain clear. Mode actors crossfade
  source/destination contents, interpolate frost and sample the prototype pattern. The bottom bar
  enters its held state first, then its indicator and panel travel as separate actors.
- Fluid button corners are live providers, radius/frost changes wake the host, and geometry changes
  invalidate cached non-fluid glass images. Device checks are still needed for visual handoffs.

## Call audio and car controls — beta.320

- Android 15+ with Call integration enabled uses `TransactionalCallIntegration` (Jetpack
  Core-Telecom), replacing the legacy ConnectionService endpoint path disabled upstream on API 35.
  `selfManagedAvailable()` still describes the old path; settings use `systemIntegrationAvailable()`.
- Without system integration, Android 12+ uses `CommunicationDeviceRouter` and actual communication
  device callbacks. Older Android retains SCO with explicit user-route priority. Transfers to the
  phone must not automatically reconnect Bluetooth audio.
- Seven Robolectric routing tests cover phone/Bluetooth switching, device changes, failed requests,
  queued callbacks and cleanup. Real car answer/hang-up and private-audio transfer still need device
  testing; a car may keep its call screen while the call is routed privately to the phone.

## Liquid glass — where it is going (decided after testing beta.171)

- **Graduated (beta.233)**: the `LIQUID_GLASS` flag is gone. Appearance has an "Interface style"
  picker (Material 3 Expressive, the default, or Liquid glass; same card as the update channel picker,
  with an info button per option). It is *not* a rendering-engine switch: it turns glass on for the
  parts that have a glass version, and the rest of the app stays Material. The choice is the
  `interface_style` preference (`LiquidGlass.style()`); anyone who had the old flag on is moved to
  glass once. `ConversationsActivity` recreates itself on resume when the style changed.
  Appearance itself turns to glass (`GlassSkinHost`/`LocalGlassSkin`: `ExpressiveGroupRow`, switches
  and sliders check the skin; first pick sweeps light across the screen and the rows jelly in), the
  glass info card has a live preview, and the **Glass lab** (`GlassTuning`) appears below the picker
  while glass is on. Screens that adopt glass should use `LiquidToggle`/`LiquidSlider`.
- **Jelly menus (beta.180)**: the menu morph has separate width/height progress (width springs first,
  height lags and overshoots, volume-trading squash), the open panel can be dragged (toward its button
  squeezes it back and closes on release; away stretches it and springs back), and pulling a closed
  button down starts revealing the menu and opens it on release. Next: a real metaball/SDF
  smooth-union AGSL glass (rounded-rect `smin`, refraction from the SDF gradient) with a try/catch
  fallback to the plain container; no off-the-shelf Compose library exists for it.
- **Two branches, not a layer on top**: with the option off, screens render exactly as before; with it
  on, the glass version is its own from-scratch composable (no Material surface under it). beta.171
  put glass on top of the Material bar and it showed: a clipped rectangular shadow (the Material
  `Surface` clips its content), the old send-button shape under the glass, bubbles clipped to their
  bounds. Glass pieces must never sit inside a clipping parent.
- **Mechanics come from the Backdrop demo app** (`catalog/components`: LiquidButton, LiquidToggle,
  LiquidSlider, LiquidBottomTabs, `InteractiveHighlight`, `DampedDragAnimation`), ported in
  `ui/glass/`: press glow, ~5% follow with a `tanh` curve, stretch along the drag, velocity squash,
  chromatic aberration. beta.172 did the core + playground + chat-list top row.
- **Plan, shipped in parts**: (1) core + playground + top row; (2) the glass search pill morphs into
  the expanded search, and a generic "button morphs into a menu" (Apple-style) used for QR, the
  paperclip and the three dots; (3) chat message bar from scratch (separate bubbles, attach menu,
  voice-recording mode with discard / timer / pause / send, the field stretches and pushes the send
  bubble instead of the text stretching); (4) chat top bar as separate bubbles (back, name pill, call,
  video, three-dots menu) and the birthday card with a glass tint.
- **Status**: (1) shipped beta.172, (2) beta.173, (3) beta.174 (`ui/glass/LiquidInputBar.kt`; the
  Material bar is the original code again and shares only `ComposerTextField` with it), (4) beta.175
  (`ui/glass/LiquidTopBar.kt`: back, contact pill, call, video, three dots that grow into the menu;
  birthday card as tinted glass; the Material top bar's data logic moved into shared helpers
  `rememberChatHeaderState` / `chatSubtitle` / `rememberChatMenuFlags` that both bars call).
- **beta.177 (core)**: `GlassStack` (`ui/glass/GlassStack.kt`): every glass piece of a screen takes a
  slot in composition (= draw) order, records its finished look including its icon (`layerBackdrop`)
  and looks through the screen plus the slots below it, so a piece dragged over another bends it
  (double refraction; the library's own demo app lacks this). `LiquidGlassStyle` (blur, surface
  opacity, lens, chromatic aberration, vibrancy) per piece, with presets Button / Panel / Menu / Sheet.
  The chat's glass bars now float over the messages (the list fills the area and runs under them)
  instead of standing in a column above it, which drew the list over a dragged bubble. Perf: the
  search host read the animation value in its body and rebuilt the whole chat list every frame, now
  derived; menus keep constant effect settings; the full-screen search drops blur and lens past 0.8.
- **beta.178 (media)**: glass play button on a video thumbnail in the chat (a plain panel over the
  picture, so a tap still opens the viewer) and in the viewer (a real button over the pager, not
  inside it: the pager is what the glass looks through, a piece inside it would look at itself).
  The viewer's glass top bar (`ui/glass/LiquidViewerTopBar.kt`) starts out looking like the chat's
  and turns into the viewer's: back and name stay, the picture slides out of the pill, call and video
  turn into share and download, the three dots stay with the viewer's own menu, the line under the
  name goes from status to date. The two screens are two activities, so this is an imitation: the
  viewer fades in over the chat instead of the default slide (`res/anim/glass_*`), and the bar is
  drawn identically at the same place. Only when the viewer was opened from the chat
  (`fromChat`) with the flag on.
- **Still open for the glass chat**: the stranger and pinned-message banners are still Material;
  selection-mode copy is a plain bubble; the in-app update sheet, dialogs and bottom sheets have no
  glass version; the viewer's filmstrip and the save card are still Material. Making the viewer a
  layer inside the chat (one activity) would make the bar truly shared, but is a big change.
- **Known bug to chase**: with the beta.171 glass bar, a line wrap in the field pushed the bar below
  the keyboard until the keyboard was reopened. Not understood. beta.174 rebuilt the bar without the
  suspects (the clipping `Surface`, a `graphicsLayer` scale on the EditText, `animateContentSize`);
  if it still happens, look at how the EditText's rectangle-on-screen request reaches the
  Compose root, and try `imePadding()`.

## Liquid glass — experiment behind a flag (beta.171, branch unified-compose-search)

`FeatureFlag.LIQUID_GLASS`, default off, Android 13+ only (the refraction is an AGSL shader; below
that the flag does nothing). Uses the Kyant0 backdrop library (`io.github.kyant0:backdrop:1.0.6`, the
Android-only Compose build; 2.x is Compose Multiplatform and pulls in the JetBrains runtime).

- **Built**: `ui/LiquidGlass.kt` (glass modifier, `LiquidState` stretch/spring physics, `liquidTouch` /
  `liquidFeel`); chat list top row (`LiquidTopRow.kt`: search pill, QR bubble, avatar bubble inside its
  own glass rim, all stretchable, list scrolls under them); chat message bar (`InputBar(glass = ...)` in
  `ConversationScreen.kt`: attach / field / send are separate glass bubbles over the list; the field
  grows on a spring and jiggles per added line, the text swells as a line fills up, the send button
  shrinks as the field grows); Developer options > Liquid glass playground (bottom tab bar with a
  springy, draggable glass indicator, draggable lens, buttons).
- **Not tried on a device** when it shipped. Known rough edges to check: the expanded search animation
  has no collapsed bar to grow from; glass over very plain backgrounds is faint in light theme; the
  chat list FAB is still the XML one (not glass); recording bar is only wrapped in a glass pill.
- **Not done**: bottom tabs on a real screen (playground only), glass chat top bar, glass FAB, glass
  dialogs/sheets. Revisit the Compose Multiplatform 2.x line only if 1.0.x is dropped.
- **Sandbox note**: Maven Central rate-limits this sandbox's IP; resolve the dependency through
  Google's mirror with a local `~/.gradle/init.d` script (not committed). CI is unaffected.

## Contact birthdays — built (beta.161, branch unified-compose-search)

Let people set a birthday that their contacts see.

- **Where it lives (no server configuration needed)**: published over PEP (`BirthdayManager`),
  node `urn:xmpp:impulse:birthday:0`, text `1950-10-15` or `--10-15` without a year, access model
  `presence` so only people on the roster can read it (enforced by the server). A node of our own
  rather than XEP-0292 vCard4: vCard4 is one item per person, so publishing only a birthday would
  overwrite whatever other clients keep there. The node is advertised with +notify, the server
  pushes the last value on login; `BirthdayStore` caches it per account and contact.
- **Done**: Birthday row (with date picker and a "show my year" switch) in the Settings screen's
  account card; one-time "New: your birthday" dialog; birthday (and age, when the year is shared)
  in contact details; banner at the top of a one-to-one chat on the day.
- **Not done**: a notification on the day (needs a daily check and a notification channel), a
  birthdays list, showing it in group chat member lists.

## Branding

- [ ] README rebrand — remove upstream store links, update issue tracker URL, add roadmap section.

## Locked ecosystem — decide the actual stance, not started

New-account creation is currently hardcoded to `on-chat.ru`
(`EditAccountActivity.getUserModeDomain()` — the username-only field shown
whenever `jidToEdit == null`, both first-run onboarding and later "add
account"). Editing an *already-added* account still exposes the raw JID
field with no domain restriction, so the lock only really covers account
*creation*, not the app in general. Left as-is deliberately for now — the
domain isn't discoverable/advertised anywhere a stranger would stumble into
it, so the gap is low-risk today.

Needs a real decision before doing anything further, not an assumption
either way:
- [ ] Stay a genuinely locked single-server ecosystem (Impulse only ever
  talks to `on-chat.ru`) — if so, the edit-existing-account path should
  probably get the same lock, and the stale `Config.MAGIC_CREATE_DOMAIN =
  "conversations.im"` (leftover from upstream Conversations, not actually
  used by `getUserModeDomain()`) should be cleaned up or repointed so it
  stops being misleading.
- [ ] Or open it up, with the domain surfaced somewhere deliberate — an
  "advanced options" section in new-account creation naming `on-chat.ru`
  explicitly instead of silently hardcoding it, so someone who *does* want
  a different server isn't just blocked with no explanation.

## Typography & UI refresh — future branch, not started

Transition the app's font to **Google Sans Flex**.

- [ ] **Link to the Appearance screen** — when the font lands, add it to the
  Compose **Appearance** screen (`AppearanceScreen.kt`) as a "Font" choice
  (Google Sans Flex / system default) next to the text-size slider, and make the
  slider drive the variable font's size/width axes. It was deliberately left out
  of the Appearance overhaul (beta.148) so that screen doesn't ship a half-done
  font option; the font work above is the thing that unblocks it.

- [ ] **Developer Options font demo** — same spirit as the shape catalog: a screen to preview Google Sans Flex, switch between it and other options live, with a few presets and something interactive to play with the variable-font axes.
- [ ] **New Welcome Screen** — full Expressive rebuild using the new font, morphing shapes animating in the background.

## Message edit: letter-level morph, advanced mode — plan only, blocked on Google Sans Flex, not started

Default mode **shipped in 1.15.0-beta.62** — `ConversationScreen.kt`'s
`computeMorphOps()`/`MorphingMessageText`, wired through `MessageBubble`.
Character-level diff (LCS, per Unicode code point) between the old body and
the new one: removed characters shrink+fade out, inserted characters
grow+fade+blur in, survivors just sit there while `FlowRow` re-measures
every frame and reflows around the animating ones — not a whole-string
crossfade. Unblur and morph run concurrently (not sequenced) so the old
wording is never seen fully sharp at any single frame, preserving the
editing-blur's actual purpose. Scoped to plain text only (no links, `/me`,
emoji-only sizing, or file/media bubbles) and both bodies under 400 code
points; anything outside that still gets the old instant-swap behavior, no
regression. Diff is per-code-point, not grapheme-cluster-aware — a
documented, accepted limitation for heavy emoji use, not attempted.

**What's left — advanced mode**, a new Developer Options / Feature Flags
toggle, off by default, power-user only: instead of every character
animating together, stagger each character's transition slightly in time
(one after another, not synchronized) and have surviving/appearing
characters **stretch** through Google Sans Flex's variable-width/weight axes
as they resize to fill freed or opening space, instead of just translating.
Framed as "feels more premium but takes more time" — deliberately opt-in,
not the default experience.

- **Real blocker**: the stretch half of advanced mode needs Google Sans Flex
  actually integrated first — still a parked, not-started thread (see the
  Typography & UI refresh section above). The staggered-timing half doesn't
  strictly need the font and could ship alone, but that alone is the less
  interesting half of "advanced mode" — probably worth waiting to do both
  together once the font work resumes, rather than shipping stagger-only now
  and stretch later as a second pass.
- **Effort**: medium once Google Sans Flex lands — the diff/reflow engine
  and the FlowRow-based renderer already exist from the default mode; this
  is staggering the per-character timing (each op's `AnimatedVisibility`
  already exists individually, just needs a per-index delay) and swapping
  the width animation for a font-axis animation once there's an actual
  variable font to drive.

## Bug-report tracking ID + fix notification — same category as headphones, needs stable to exist first

> **Built (1.15.0-beta.141).** `BugReportRegistry` stores the IDs; `ExceptionHelper.trackedReport()` adds the header; "Report a problem" in Help and support sends a manual report the same way; `UpdateCheckHelper.performCheck()` matches IDs in the release notes it just fetched (oldest matching release first) and posts a notification; the Updates screen card shows the waiting IDs and turns into a "ask support" wording after 14 days. Ordinary report entries are dropped after 45 days.
>
> **Support chat tracking (1.15.0-beta.324).** Outgoing Tracks also send a passive, bilingual announcement from the support account. The support-only Updates overview derives items from that account's stored chat history, including archived conversations and old report headers; there is no separate support item registry. Complete published release history is cached separately for matching old fixes. Hidden outgoing Tracks encountered during normal archive catch-up are preserved as deduplicated local history events, without resending anything. Recipients can rebuild tracking from authenticated support messages; support notification bookkeeping survives expiry and installation to prevent repeat notices. No recipient tracking lists are requested or sent back.

Only makes sense once stable releases (and the post-stable hotfix branching
rule in `AGENTS.md`) are real — a report's fix might land as a hotfix on the
stable channel specifically, not through the reporter's next regular update,
so "did this ship yet" can't just mean "is there a newer version."

- [x] Every report sent via `ExceptionHelper.checkForCrash()` /
  `reportCaughtException()` gets a short random tracking ID generated at
  send time (format: `BUG-XXXX`, e.g. `BUG-7F3K` — short enough to hand-type
  into a release description, distinctive enough not to false-match
  unrelated numbers already in release notes like version/RC numbers).
  - [x] Report text includes the ID plus a line aimed at whoever reads it in
    the support chat (the dev, not the reporter): "Include this ID in the
    release description to notify the reporting user when it ships."
  - [x] Report text also includes the reporter's current update channel
    (`UpdatePreferences.selectedChannel` or equivalent) — the fix needs to
    be targeted and verified against the right channel.
  - [x] Both report dialogs (`crash_report_message` and
    `error_report_message`) get an added line telling the *reporter*:
    something like "If fixed, you'll be notified here — please don't switch
    update channels until then," since the fix ships to whichever channel
    they were on when they reported it.
  - [x] App persists every pending ID locally — DB table vs. a
    `SharedPreferences`-backed class matching the existing
    `UpdatePreferences`/`OnboardingPreferences` pattern is an open
    implementation choice, not decided yet. Either way: store the ID,
    channel, and timestamp sent; drop it once matched (or after the
    long-pending cutoff below, whichever comes first) so this doesn't grow
    unbounded.
  - [x] After each update check (already fetches release notes/changelog
    text), scan the new release's notes for any locally-stored ID. On a
    match, fire a notification: the reported issue was fixed in this
    release, and drop the ID from local storage.
  - [x] Updates screen (`UpdatesScreen.kt`/`UpdatesActivity` — there's a lot
    of empty space below the "Check Now" button already) gets a card,
    visible only while at least one pending ID exists: "Waiting for a fix
    from the developer" + the ID(s). If a report has been pending longer
    than some reasonable cutoff (14 days? — pick a real number when this
    gets built) without a matching release, the card's wording shifts to
    suggest reaching out to support manually instead, in case the automatic
    match never fires (dev forgot to include the ID, or it's a rarer case
    that genuinely needs more attention than a routine hotfix).

## Video circles (round video messages) — plan only, not started

`ic_videocam_24dp` (currently the video-*call* icon; visually it's
just a camera icon) reused as a new button inside `RecordingBar` —
the voice-recording bar — positioned between the pause and send
buttons. Tapping it switches from voice recording into an in-app,
`SharedTransitionLayout`-driven circular video recorder that expands
from that button's position, with the rest of the screen blurred
except the bottom bar (dedicated recording controls). Not the system
camera app.

- **Entry point**: a new icon added to `RecordingBar`, between the
  existing pause and send buttons — not a top-bar icon. Reuses the
  `ic_videocam_24dp` asset (currently used for the top bar's video
  *call* button, a separate WebRTC feature — don't touch that usage,
  just reuse the same drawable here). The existing "take photo" attach
  menu option launches the *system* camera via
  `MediaStore.ACTION_IMAGE_CAPTURE` (`ConversationComposeFragment.
  onTakePhoto()`) and isn't reusable — this feature needs in-app
  preview, not an external app hand-off.
- **Transition**: `SharedTransitionLayout` + `Modifier.sharedBounds`
  genuinely fits here (unlike the mic→recording-bar swap, or the
  mic→send icon morph — both plain `AnimatedContent` cases) — the
  button *is* the same visual circle that grows from its position in
  the recording bar into the centered recorder, a real position/size
  change between two different composables.
- **Background blur**: `Modifier.blur()` (native `RenderEffect`,
  unconditionally available — minSdk 33 is well past the API 31
  requirement) on the message list + top bar while the recorder is
  expanded. This is a general Compose graphics primitive, not a
  Material 3 Expressive API — Expressive only comes in for the
  transition's motion (spring specs), not the blur itself. Bottom bar
  is explicitly excluded from the blur and swaps to dedicated
  recording controls, the same pattern `RecordingBar` already uses to
  replace the composer during voice recording.
- **In-app camera preview + capture**: requires adding CameraX as a
  new dependency (`camera-core`, `camera-camera2`, `camera-lifecycle`,
  `camera-video`, `camera-view`) — not currently in the project, and
  the only reasonable choice for this (raw Camera2 is far more complex
  and CameraX exists specifically to abstract it away; the legacy
  `android.hardware.Camera` API has been deprecated since API 21). A
  `PreviewView` clipped to `CircleShape`, embedded via `AndroidView`
  (same pattern as the composer's `EditText`), with CameraX's
  `VideoCapture` use case doing the actual recording.
- **Transport**: reuse the existing video-attachment upload pipeline
  (HTTP upload), with a metadata flag marking it as a "circle" so
  supporting clients render it differently; non-supporting clients see
  a normal video attachment (graceful degradation) — same approach
  already used for XEP-0444 reactions/replies in this app.
- **Effort**: large — new dependency, new permission handling (camera
  + mic, on top of the existing mic-only voice recording), a new UI
  surface, and circular-video playback support in the message bubble.

## Known material3 library bugs to revisit

- [ ] **`material3` `ButtonGroup`'s `toggleableItem`/`clickableItem` render empty content** on our pinned `1.5.0-alpha21` (hit on the delete-message sheet's action row and the Developer Options > Feature flags picker; worked around both times with `customItem` + a hand-styled `Button`, see `DeleteMessageSheet` in `ConversationScreen.kt` and `FeatureFlagsActivity.kt`). Checked androidx release notes through `1.5.0-alpha26` (Aug 2026, the latest published at the time of checking) — no stable/beta of `1.5.0` exists yet, and no changelog entry confirms this specific bug fixed. `alpha22` promoted `ButtonGroup` to stable and dropped the old alpha22-deprecated experimental APIs (possibly including whatever `toggleableItem`/`clickableItem` looked like on `alpha21`); `alpha25` changed `ButtonGroupScope` to a `sealed interface` and reshaped `animateWidth`'s `compressionLimit` param (`PaddingValues` → `Dp`) — both would require rewriting our two call sites regardless. Revisit once `material3` `1.5.0` reaches stable/RC, not before — the API kept breaking release to release with no confirmation the actual bug we hit is gone.

## Developer options

Hidden behind a long-press on the version row in Settings > About.
Multi-finger taps (three, then two) and a custom 3-second hold were
all tried first but proved unreliable on the legacy Preference/ListView
row: the first finger's touchdown already arms the list's own click
detection before additional pointers register, and the list's own
long-press gesture detector cancels any custom-duration touch tracking
at the standard ~500ms threshold. Standard `setOnLongClickListener`
is the one gesture this widget is actually built to cooperate with.
Currently implemented: reset update-sheet pause timer; shape catalog
screen. Backlog:

- [ ] **Update system**
  - [ ] Force a channel check right now, bypassing the weekly `UpdateCheckWorker` schedule
  - [ ] Simulate a paused/failed download state (fake `STATUS_PAUSED`/`STATUS_FAILED` + reason code) to preview status text without needing real bad network conditions
  - [ ] Read-only dump of all `UpdatePreferences` values (`activeDownloadId`, `downloadedApkPath`, `sheetDismissedUntil`, `pendingNoWifi`, etc.)
  - [ ] Force-run `ApkCleanupWorker` immediately instead of waiting for midnight
  - [ ] Show WorkManager's next-run time for `UpdateCheckWorker`/`ApkCleanupWorker` to confirm they're actually scheduled
- [ ] **Re-arm one-shot prompts** (currently only resettable via a full app-data wipe)
  - [x] Reset the battery-optimization dialog flag
  - [ ] Reset the notification-permission request flag
  - [x] Reset `hasInstalledUpdate` (the "first update" flag)
- [ ] **Crash/diagnostics**
  - [ ] Trigger a test crash, to confirm the crash-reporting pipeline reaches `support@on-chat.ru` end to end
  - [x] One-tap "copy debug info" (version name/code, DB schema version, device model, Android version) for bug reports — done: "Copy info for support" in Help and support (version, phone, Android; no DB schema yet)
- [ ] **Storage**
  - [ ] Cache/media size breakdown with a clear button per category (avatars, attachments, etc.)

## Progressive blur-up media loading — future, not a patch-sized fix

Telegram-style: show a pixelated/blurry placeholder instantly, stream the
full-res version in behind it, blur the low-quality intermediate render so
the pixelation itself never shows (blur, not just downscale). Applies both
directions: the in-app viewer should show the blurry thumbnail (or nothing,
if nothing's loaded yet) while downloading, and the full/blurry version
while uploading — same progress indicator either way, direction doesn't
matter to the visual. Open question of a ChatGPT-image-gen-style dynamic
reveal (sharp region growing in behind the blur) considered but not settled
on. Decided: **not gated to Weak Connection Mode** — apply everywhere, since
Weak Connection Mode is about reducing data use and blur-up costs nothing extra
(the bytes are already streaming in; this only changes how intermediate
frames render). Animation note: when progress arrives in big discontinuous
jumps (e.g. 0% → 50% in one tick, not a smooth stream) the blur/reveal
transition should ease via a bouncy spring rather than snapping instantly —
same spirit as the app's other spring-based status transitions (see
`MessageStatusIcon.kt`'s bounce-to-green), not a plain tween.

## General

- [ ] **Polls — graceful degradation for clients that haven't updated yet.** Not started; logged
  now because the question came up before any poll code exists. Confirmed: the mechanism already
  exists and needs no new infrastructure — XEP-0428 Fallback Indication, already used for OMEMO,
  PGP, and message retraction (`MessageGenerator.kt`'s `OMEMO_FALLBACK_MESSAGE`/
  `PGP_FALLBACK_MESSAGE`/`RETRACTION_FALLBACK_MESSAGE`, parsed back out in `MessageParser.java` via
  `Fallback.get(...)`). A poll message should ship a plain-text summary body ("X started a poll:
  '...' — update Impulse to vote.") alongside the structured poll extension, marked with the same
  `<fallback for="...">` element other clients (old Impulse or a different XMPP client entirely)
  already know to fall back to. No version negotiation needed — it's per-message, client-side, and
  works today for the three existing cases.
- [ ] **In-app emoji picker — after the first stable release ships, not before.** Same idea as
  WhatsApp/Telegram/most native Android and iOS messaging apps: tapping a trigger dismisses the
  system keyboard and an in-app emoji grid takes over that same screen space instead — genuinely
  useful on keyboards with weak/no native emoji support (people still generally prefer their
  messaging app's own picker over the system IME's when the option exists). Emoji rendering
  itself is already handled (`androidx.emoji2`/`emoji2-emojipicker` are existing dependencies —
  worth checking whether `emoji2-emojipicker`'s own `EmojiPickerView` can be reused directly
  rather than building a picker grid from scratch). Placement brainstorm, not decided yet:
  - **Leading icon inside the text input pill** (WhatsApp/Telegram convention) — a smiley sits
    inside the rounded `Surface` before the `EditText` starts, rather than as another icon in the
    outer row. Most recognizable placement, keeps the composer's current 3-slot rhythm (attach /
    field / mic-send) visually intact since it doesn't add a 4th top-level icon.
  - **A dedicated icon in the outer composer row**, alongside attach and mic/send — simpler to
    wire up structurally (no change to the text-field `Surface`'s internal layout) but crowds an
    already-3-icon row, more of a problem on narrow screens.
  - Swap-on-tap with the existing attach button (long-press or a secondary state) — rejected as a
    starting idea, too undiscoverable for a first version.
- [ ] **Weak Connection Mode, part 2** — `FeatureFlag.WEAK_CONNECTION_MODE` (legacy stored key: `emergency_mode`; see `XmppConnectionService.refreshWeakConnectionMode()`/`isWeakConnectionModeActive()`) currently only reuses the `isDataSaverDisabled()` gate (the name is historical) to hold back optional traffic -- new avatar fetches and media auto-download -- while any account is `SERVER_NOT_FOUND`/`CONNECTION_TIMEOUT`. Confirmed-but-not-yet-built for a second pass:
  - [ ] Limit/skip MAM catch-up history sync while active
  - [ ] Disable message carbons (XEP-0280) while active — less XML per message
  - [x] Longer connection/read timeouts while active (x3 for socket, connect, disco and ping; retries at most every minute) -- beta.277
  - [x] Visible indicator with a "Turn off" button (`WeakConnectionBanner`, chat list); turns itself off after all accounts were online for 45 s -- beta.277
  - [x] Priority order on a weak link: after bind, MAM catch-up, carbons, server commands and device sync wait until the connection has held 20 s (queued messages and presence go first) -- beta.278
  - [ ] Still open on that: cap/limit the catch-up window itself, not just delay it
  - [ ] "Send-only" light session for when a full session can't hold: connect, send queued messages (marked sent on the XEP-0198 ack), send NO presence so nothing is routed to us, disconnect; the real catch-up happens on the next full connection. Resent messages already carry their compose time (XEP-0203 delay via `resendMessage(.., delay=true)`)
    Decision: parked until beta.278's longer timeouts + deferred catch-up are tried on a real weak link. It is still a full TCP+TLS+login+bind session (only the roster/bookmarks/disco/MAM/presence part is skipped), so the gain is modest: the cost on a bad link is round trips (~5-6), not bytes. Cheaper variant: resume the XEP-0198 stream (skips login+bind) when the server still holds it. A truly session-less send needs an HTTP gateway module on the server or a side channel, neither of which the app can rely on.
  - [ ] Look at what the connect handshake does after bind (disco, bookmarks, etc.) -- a link that carries a login may still not carry all of it
- [ ] **Phone number layer (behind a feature flag, not started)** -- find an Impulse account by phone number. Decisions so far:
  - Sign-up asks for the username (marked "required") and a phone number (marked "recommended"). Typing the number *is* the consent to be found by it: no opt-out, no separate switch.
  - Normalise the same way when storing and when looking up: drop spaces, brackets and dashes; format matching only for numbers whose length is known (Russian first: `+7` and 10 digits; a leading `8` or a missing `+7` becomes `+7`).
  - The Add contact field accepts an address *or* a number starting with `+` (or a bare Russian number), in any of those spellings.
  - Never show someone's phone number unless this phone already has it (the person was added by number, or is in the address book).
  - Lookup is a hash of the normalised number -> account address. Where the directory lives is open: a small Prosody module (unique per account, first come first served, only the owner can set its own number) is the safe option; a plain PubSub node with open publish needs no new code but lets anyone claim any number. No SMS verification is planned, so impersonation by claiming someone else's number is the known risk.
  - Existing accounts (including people on other apps) get a number by typing it in a settings screen / a web page.
- [x] **Add to address book** -- "Add to contacts" (contact details and the shared contact card) first shows a short note (pick the person from the list if they are there, otherwise create a new contact), then opens the phone's contacts screen with the name and the Impulse address filled in, and the phone number only when the address book does not already have it -- beta.292
- [ ] **Container transform on the rest of Start Chat's + menu items** — "Invite" now grows into
  its destination via a shared-bounds transform inline in `StartConversationScreen.kt` (see
  `inviteExpanded` there). The user wants every item in that FAB menu doing the same, including
  Discover Channels (its own full-screen `ChannelDiscoveryActivity`, a real cross-Activity case —
  true Compose shared-element continuity doesn't cross Activity boundaries, so this one specifically
  either needs merging into `StartConversationActivity` too or a fallback like a clip-reveal
  `ActivityOptions` transition) and Add Contact/Join Public Channel/Create Public Channel/Create
  Private Group Chat (currently legacy `DialogFragment`s, not Compose — each needs individual
  conversion before it can participate in a shared transform). Scoped out of the Invite work
  itself since converting four more flows, one of them cross-Activity, is a much bigger job than
  one flag-gated screen.
- [ ] **Voice message transcription** — on-demand, on-device via ML Kit Speech Recognition (`com.google.mlkit:speech-recognition`). Tap a "transcribe" button on the audio bubble → POST the downloaded `.ogg`/`.m4a` to the on-device model → store result in a new `transcript TEXT` column on the message → display below the waveform. Model (~80 MB) is downloaded on demand, no API key needed. Same ML Kit family as subject segmentation already used for 3D avatars.
- [ ] **Remove cache** — add a "Clear cached files" action in Settings (or under Settings → Storage) that deletes downloaded/cached media from the app's private cache directory. "Automatically save to gallery" is now on by default, so cached copies are redundant once files are saved to shared storage.

## reimagine-conversation-screen: context sheet backlog

Items missing from the long-press sheet vs the old XML screen.
Cherry-pick targets from `allow-deleting-messages` are noted.

| Item | Status | Notes |
|---|---|---|
| **Retry decryption** | N/A | Dropped — PGP-only feature, not used in this app |
| **Retry P2P** | [ ] | Failed send, file not yet uploaded, peer online |
| **Report & block** | [ ] | Received from stranger, server has spam reporting |
| **Open with** | [ ] | Geo URIs / audio files when OsmAnd is installed |

## Message resend: timestamp handling — plan only, not started

Two existing resend paths already disagree on this, apparently by accident
rather than design:

- `XmppConnectionService.resendMessage()` (used by `sendUnsentMessages()`,
  the automatic retry-on-reconnect path) never touches the timestamp —
  preserves the original compose time.
- `XmppConnectionService.resendFailedMessages()` (the manual "tap to retry"
  action, both `ConversationFragment` and `ConversationComposeFragment`)
  explicitly does `message.setTime(System.currentTimeMillis())` then
  `conversation.sort()` — bumps the message to "now" and re-sorts it to
  wherever that lands, discarding when it was actually composed.

- [ ] **Plain failed → manual retry: keep the original timestamp, don't
  re-sort.** Matches what auto-retry-on-reconnect already does, and matches
  mainstream messenger conventions (WhatsApp/Signal/Telegram all keep a
  retried message in its original position) — the failed state itself
  already communicates "this didn't go out yet" without also needing to
  move it. Remove the `setTime`/`sort()` call from `resendFailedMessages()`
  for this case.
- [ ] **Cancelled (`ERROR_MESSAGE_CANCELLED`) → manual resend: reset to the
  current time.** Cancelling is a deliberate user act, not a transient
  failure — resending it later is closer to composing a new message than
  retrying an old one. Anti-abuse angle: without this, a message cancelled
  and resent hours later would otherwise sit at its original (now
  misleading) position. Needs the two cases distinguished in
  `resendFailedMessages()` by checking `message.getErrorMessage() ==
  Message.ERROR_MESSAGE_CANCELLED` rather than one blanket behavior for all
  of `STATUS_SEND_FAILED`.
- [ ] Open question, not resolved in discussion: whether there's a time
  cutoff even for the plain-failed case (e.g. cancelled-and-resent 1 hour
  later vs. 6 hours later treated differently) — needs a real decision
  before implementing, not just "probably."

## Automatic message resend — shipped (1.15.0-beta.147)

> **Built (1.15.0-beta.147).** `XmppConnectionService.autoResendTick()`: every 5 minutes, per online account, failed plain-text unencrypted messages younger than 24 h whose error is not permanent (forbidden / item-not-found / policy-violation / not-acceptable / not-authorized / ...) are sent again, keeping the original timestamp; at most 6 attempts each (attempt counts are in memory, so a service restart resets them). Attachments, OMEMO and cancelled uploads are never retried. No "retrying" UI.

Not all `STATUS_SEND_FAILED` causes are the same kind of failure — auto-retry
must not treat them uniformly. Sources found in the codebase:

- **Server-rejected stanza** (`XmppConnection.java`) — could be transient
  (`service-unavailable`, `remote-server-timeout`) or permanent
  (`item-not-found`, `forbidden`, `policy-violation`).
- **HTTP upload failed** (`HttpUploadConnection.java`) — network hiccup, or
  the endpoint genuinely rejecting the file.
- **File transfer failed** (`JingleFileTransferConnection.java`) — includes
  a distinct `ERROR_MESSAGE_CANCELLED` case: the user *deliberately*
  cancelled an upload. Auto-retrying this would re-send something the user
  explicitly stopped — not an edge case, actively wrong if not excluded.
- **OMEMO encryption failure** (`AxolotlService.java`) — usually a real
  trust/device-list problem, not something a plain retry fixes.
- **Carbon/receipt parsing errors** (`MessageParser.java`).

Discussed design, user's stated preference:
- [x] Only retry causes that are actually transient — exclude
  `ERROR_MESSAGE_CANCELLED` and permanent policy/trust errors outright, per
  the list above.
- [x] Retry cadence: **every 5 minutes while the account is online/connected**
  — not on a tighter loop, and not at all while offline (the existing
  reconnect-triggered `sendUnsentMessages()` path already covers "connection
  just came back," so this is specifically for "connection is up but this
  particular send keeps failing").
- [x] No UI "retrying…" state — user explicitly doesn't think one is needed;
  the message should just look like a normal failed message until it either
  succeeds (see the scroll-button indicator below) or exhausts retries and
  reverts to today's plain manual-retry state.
- [x] Cap retries at six attempts per message so a permanently failing message
  does not retry forever; counts reset when the service restarts.

## Scroll-to-bottom button: multifunctional redesign — partially shipped

> **Built (1.15.0-beta.147), resent-message part only.** While an automatically re-sent message is off screen the button becomes a neutral (tertiary) "!" in a circle; tapping it expands, as a shared-bounds container transform, into a card with a hero icon, the explanation and a highlighted "Got it", which then scrolls to and highlights the message. The wording is generic ("probably because the connection was unstable") -- it deliberately does not blame the other contact. **Still open:** the heart for a new reaction off screen, and how these states interact with the plain arrow (right now the resent state wins while the message is off screen).

Current behavior (`ConversationScreen.kt`): a single down-arrow FAB, appears
once `listState.firstVisibleItemIndex > 2` (i.e. once the nearest 3 messages
have scrolled out of view), scrolls to the newest message on tap. Confirmed
correct via code + user's own on-device test.

Discussed direction: same button, same position, but its icon and tap
behavior change depending on what's happened off-screen while scrolled up —
"button" per the user's own preference (spoke "indicator" out loud via
speech-to-text but explicitly wants "button" in writing). All icons from
**Material Symbols Rounded**, matching the rest of the app.

- [x] **New reaction off-screen** → icon becomes a heart outline (Material
  Symbols Rounded), replacing the plain down-arrow.
- [x] **A message that failed to send, then got auto-resent successfully
  (see automatic-resend above), sitting off-screen** → icon becomes an
  exclamation mark in a circle (not the red/error-toned one used for the
  earlier permission-warning modal — same shape, but a neutral/attention
  tone, "nothing bad"). Tapping it does two things at once: scrolls to the
  resent message's position, **and** — via the same shared-bounds container
  transform already built for the notification-setup skip-warning modal
  (scrim + centered elevated card, `SharedTransitionLayout`) — expands into
  a centered card. Reuses that exact established component/pattern, not a
  new one.
  - [x] Card wording uses a neutral generic explanation rather than a contact
    name: it correctly describes an outgoing message that initially failed and
    then succeeded, without assigning a cause to the other person.
  - [x] The triggering condition is the user's own outgoing message being
    automatically resent; it is not a remote delivery-status feature.
- [x] These states take priority over the plain down-arrow while their
  corresponding message remains off-screen; otherwise the normal arrow is used.

## Double-tap quick reactions — shipped (1.15.0-beta.34–39)

Deliberately different from WhatsApp/Telegram's silent double-tap-for-heart:
double-tapping a message **asks** what reaction to apply — every time,
unless the user has explicitly opted out via "remember my decision."

- [x] **Trigger**: double-tap fires on the whole message row (bubble
  included, not just the margins), via a non-consuming `awaitEachGesture`
  watcher layered over the row's existing `combinedClickable` — see
  `MessageRow` in `ConversationScreen.kt`.
- [x] **Build order**: `QuickReactionPicker.kt`/`QuickReactionDialogFragment.kt`
  built first as planned; `AddReactionDialog.java`/`AddReactionActivity.kt`
  ported last, as `AddReactionDialogFragment.kt` — see below.
- [x] **The dialog/card**: two choices (heart, thumbs-up), long-press for
  real Unicode variants (heart = color variants, thumbs-up = Fitzpatrick
  skin-tone modifiers), tertiary-colored variant popup, single "Remember"
  checkbox (defaults checked). Buttons sit in a real connected
  `ButtonGroup` (not two floating circles), each using Material3's own
  native checked-state shape (`IconButtonDefaults.toggleableShapes()`) —
  simpler and more consistent than a bespoke custom `Morph` pair, which is
  what shipped first and was later replaced.
- [x] **Toggle behavior**: double-tapping a message that already has your
  quick reaction removes it (a committed single-emoji action, unlike the
  browse-and-add `AddReactionActivity` picker, which never removes).
- [x] **Persistence + Settings entry**: `AppSettings.getQuickReactionEmoji`/
  `isQuickReactionRemember`/`setQuickReaction`; Settings → Interface →
  "Quick Reactions" opens the same `QuickReactionDialogFragment` (a modal
  overlay card, not a full-screen Activity — the first version was a full
  Activity and got corrected).
- [x] **`AddReactionDialog`/`AddReactionActivity` port to Compose** —
  `AddReactionDialogFragment.kt`, wired in as the single live call site
  (`ConversationComposeFragment.onAddReaction`; the legacy
  `XmppActivity.addReaction()`/`AddReactionDialog.java` is now only
  reachable from the unused legacy `ConversationFragment`/`MessageAdapter`
  paths). Kept visually close to the original: connected shortcut row,
  "..." button to the still-Java `AddReactionActivity`/`EmojiPickerView`
  full picker (untouched, out of scope), keyboard-icon toggle for
  free-form emoji text entry (multi-emoji paste/typed submit preserved),
  `reaction_picker_hint` string kept, MUC restricted allow-list (≤6 emoji)
  still pins the row and hides "..."/keyboard/hint. One real behavior
  change: the shortcut row is no longer the static `Reaction.SUGGESTIONS`
  six — it's `AppSettings.getRecentReactionEmojis()`, a most-recently-used
  list seeded with those same six (`AppSettings.recordReactionEmojiUsed`),
  distinct from the *quick*-reaction default which deliberately stays
  fixed (double-tap muscle memory would be undermined by a shifting
  target). Native shape-morphing was *not* carried over to this dialog's
  row buttons in the end — superseded by the same
  `IconButtonDefaults.toggleableShapes()` simplification made to
  `QuickReactionPicker`, for the same consistency reason.

## Appearance overhaul — built (beta.148)

Replaced the legacy Interface preference screen with a Compose **Appearance**
screen (`AppearanceActivity`/`AppearanceScreen.kt`, state in `AppearanceState.kt`).
Done: dynamic colors default ON (one-time migration) and honoured by Compose;
seed-based accent fallback (default green) shared by Compose and View screens;
theme preview chips; message text size slider; date labels switch; haptics switch;
chat background (plain/tinted/photo + dimming); animation level
(Full/Automatic/Reduced/Off — `EXPERIMENTAL_ANIMATIONS` flag removed, its effects
are now part of Full). Not done / later: icon style (filled vs outlined), chat-list
density, Google Sans Flex (see Typography section above).

## Chat screen: still missing vs. the old XML fragment, and the attachment overhaul

Built (beta.149): heart on the scroll button for new reactions; auto-resend interval
in Settings → Connection; auto-resend now covers attachments and all encryption modes.

Not yet in the Compose chat (old `ConversationFragment` had them):
- [ ] Attach menu only has gallery / camera / file (+ voice via the mic). Missing: **record video**
  (`ATTACHMENT_CHOICE_RECORD_VIDEO`) and **send location** (`ATTACHMENT_CHOICE_LOCATION`).
- [ ] PGP send path (`onChooseEncryption` exists, PGP key prompts not checked).
- [ ] Old menu items worth checking one by one: report-and-block, ongoing-call entry, invite.
- [ ] **Attachment overhaul** (user asked to think about it, after beta.149): a Compose attach sheet
  with all six choices as large tiles (container-transform from the paperclip), recent photos strip,
  and the shared media picker from `allow-sending-videos`.

## Merging glass (fluid layer) — move every glass element onto it

Prototype in the Glass lab (`ui/glass/GlassFluid.kt`), reusable layer in `ui/glass/FluidGlass.kt`
(shapes, bridges, one shader for the sharp glass and a blurred+veiled copy for frosted elements),
host/element glue in `ui/glass/FluidGlassHost.kt`. A `GlassStack` with a fluid host (`withFluid`) makes
`LiquidGlassButton` / `LiquidGlassPanel` register as elements instead of drawing their own node.
Behind the developer flag `MERGING_GLASS` (off by default).

- [x] Slice 1: chat top bar (bubbles side by side), clear glass only.
- [x] Slice 2: message bar (attach, field, pause, send) — the field is frosted (first use of the frosted copy);
      its bulge is `fluidStretch`, the send bubble's give is `fluidShift`/`fluidPresence`.
- [x] Slice 3: chat list top row (avatar, search pill, QR); the pill that grows into the search is still slot-based.
- [x] Slice 4: media viewer top bar (the centred play button is a lone element and stays as it was).
- [x] The banners under the chat top bar (birthday, pinned) are in the top bar's host.
- [ ] Menus (`LiquidMorph`) grow out of a bubble: they stay slot-based until the fluid layer can grow an element.
- Known gaps vs the old nodes: no `tint`/`surfaceColor` per element, no `extraLayerBlock` on the glass (it still
  moves the content), per-element brightness is weighted by closeness, the library's own rim highlight and
  shadow are replaced by the shader's.
