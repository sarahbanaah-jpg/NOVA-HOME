# NEXORA

NEXORA is a native Java Android application. Tapping its app icon opens NEXORA directly; it does not replace or register as the device's Android Home screen.

## App identity and upgrade compatibility
- Public app name: NEXORA
- Application ID: `com.novahome.launcher` (preserved for in-place updates)
- Version: 4.2.0
- Version code: 40200
- Minimum Android: 6.0 (API 23)
- Compile / target SDK: 35
- Native Java + Android SDK; no Kotlin, Compose or Flutter.

## NOVA GUARD 2.4.0 Christmas interface\n- Mandatory animated snow background is rendered natively in Java behind the beta-access gate and main app interface. It is decorative and does not intercept touch input.\n- Existing Java bottom navigation continues to provide Home, Files, Categories and Settings; the Compose XML/Kotlin examples were translated into the existing native Java architecture rather than adding Compose or Material Components.\n\n## Current device-care tools
- Device health summary reads current battery level, internal storage capacity/free space, Android release and reported security patch.
- Privacy shortcut opens this app's Android settings page.
- Network shortcut opens Android Wi-Fi settings.
- App manager and storage care open Android's built-in management screens.
- Install safety opens Android's per-app unknown-source installation setting on supported versions.
- Existing file browsing, selected-folder access and SD-card support are retained.

**Security scope:** the current device check is a diagnostics summary, not an antivirus engine. It does not claim to detect malware or certify that a device is clean. APK reputation scanning, on-device threat signatures, online threat-intelligence integration, cleanup workflows, broader permission auditing and secure computer/file-transfer features remain future implementation work. Android limits access to other apps' private data and background process control; features must respect those platform restrictions.

## In-app updates
- Retains the existing GitHub Releases latest-release check and manual update action.
- Retains release-note display, update-available notifications, DownloadManager progress reporting, APK handoff through AndroidX FileProvider, and the What's New dialog.
- The updater continues to read releases from `sarahbanaah-jpg/NOVA-HOME`.
- Release tags use the version scheme `major * 10000 + minor * 100 + patch`; for example, 2.3.0 maps to versionCode 20300.
- The workflow publishes a release only from `main`; feature branches produce test artifacts.

## Signing and installation compatibility
An in-place update requires the same package ID **and the exact signing certificate used for the installed NOVA FILES APK**. GitHub Actions reads the configured NOVA keystore secrets. Do not publish an update if the original keystore is unavailable or the generated APK is signed with a different key. An unsigned debug APK is only for testing and cannot update a production-signed installation.

## NOVA GUARD 2.3.0 signing audit
- CI compared the SHA-256 signing certificate extracted from the original public NOVA FILES v2.2.0 APK with the signed NOVA GUARD 2.3.0 candidate; the fingerprints matched.
- The signed candidate was built successfully on the feature branch. A physical-device upgrade and updater end-to-end test are still recommended before broad rollout.
- This release is the initial NOVA GUARD device-care foundation, not a claim of a complete antivirus engine.

## Release validation checklist
1. Confirm the original signing secrets are configured and the release APK is signed with the matching certificate.
2. Build the branch and install its APK over a test NOVA FILES 2.2.0 installation.
3. Confirm the app label and icon display NOVA GUARD and the existing beta access flow still works.
4. Verify internal storage, SD-card selection, file browsing and media playback.
5. Verify manual and automatic update checks, release notes, notifications, download progress, installer handoff and What's New.
6. Test on a real Android device before merging and publishing the release.


## GRIMY MOVIES 2.6.1
- Home screen lets users choose Watch Movies or AI Chat.
- Movies opens the configured movie page inside Android WebView.
- AI Chat opens the supplied Nuance Labs website after the local access-key prompt.
- The AI access prompt displays the WhatsApp request contact supplied by the app owner.
- Website camera, microphone and location requests are checked against Android runtime permissions, then shown in a separate per-site Allow/Deny prompt.
- Website file-upload controls open Android's system document picker; selected files are granted to the page without broad storage access.
- WebView uses the normal HTTP cache, hardware acceleration and retained page state when switching back to the same section.
- Christmas snowfall and the existing in-app updater remain enabled.

**Access-key limitation:** the current key check is performed locally in the app. A key embedded in an APK can be extracted or shared; this is a convenience gate, not secure server-side authorization. The Nuance Labs URL currently resolves to its public company/technology website, not a dedicated chatbot page.


### Playback and access-request behaviour
- AI access-key requests open WhatsApp externally with a pre-filled message to the GRIMY contact.
- HTML5 video fullscreen playback switches to landscape and immersive fullscreen; leaving fullscreen restores the previous orientation.


## GRIMY MOVIES 2.7.0 — entertainment platform
- Adds an on-device watchlist for saving the current movie or AI website page.
- Adds a recently viewed list (up to 30 pages), stored locally on the device.
- Adds in-page text search for supported website pages.
- Adds HTML5 video playback-rate controls (0.75× to 2×) when the website exposes a standard video element.
- Adds a data-saver toggle that pauses webpage image loading; it does not change the website's own video bitrate.
- Adds privacy controls with a shortcut to Android app permissions and a cache/history clear action. Website sign-in cookies are deliberately retained.
- Keeps the app ID, existing release signing configuration, in-app updater, Christmas snowfall, embedded Movies and AI website flows, and existing website permission prompts.
- Movie catalogue, subtitles, video quality and playback capabilities still depend on the third-party website and its player; the app does not claim to own or license third-party content.


## GRIMY MOVIES 2.7.2 — Kernl Music entry
- Adds a dedicated **KERNL MUSIC** button to the main section chooser.
- The button opens the original Kernl Android app when package `com.gavin.mymusic` is installed.
- Kernl is intentionally kept as a separate, unchanged APK. Android does not support merging an already-compiled APK into another app as an embedded in-process section. Install the original Kernl APK separately; GRIMY MOVIES then acts as its launcher.
- The existing GRIMY MOVIES package ID, release signing setup, in-app updater, movie and AI sections, Christmas snowfall, and other existing features are retained.
- The updater implementation itself is unchanged.
- Version code: 20702.


## GRIMY MOVIES 2.7.4 — Device Community
- Adds a Device Community screen reachable from the main GRIMY MOVIES chooser.
- Registers a random app-installation UUID with the existing MEDIAHUB-PRO Supabase project and records manufacturer, model, Android release/API, app version and primary ABI.
- Refreshes device registration at most every 12 hours when the app is active; registration failure does not block movie playback or the updater.
- Publishes aggregate manufacturer/model counts for devices seen in the last 90 days. It does not publish account names, emails, IMEI, serial numbers or installation IDs.
- Uses a server-side Edge Function and the existing public.device_directory table. The service-role key remains server-side.
- Keeps package ID, release signing configuration, in-app updater, movie/AI website flows and existing update UI unchanged.
- Version code: 20704.


## GRIMI AI — NOVA HOME assistant (feature branch)
- Adds a native GRIMI AI screen to the existing home chooser and menu; movie browsing, Orbit, and the in-app updater remain in place.
- Text chat uses the Groq Chat Completions API through the Supabase Edge Function `grimi-ai`; the Groq credential is never shipped in the APK or GitHub source.
- Voice input uses Android's on-device/system speech-recognition intent and spoken replies use Android TextToSpeech. Microphone permission is requested only when the user taps the microphone.
- Shared quota is enforced server-side in UTC: 10 requests per installation UUID per day and 100 requests total per day. The device identifier is hashed before storage. The daily global cap protects the shared Groq account even if clients are modified.
- Supabase project: MEDIAHUB-PRO (`grdiscsxmmhlyoaxjnko`). Edge Function deployment: `grimi-ai`, version 2. Groq model: `openai/gpt-oss-20b`.
- **Required deployment step:** add `GROQ_API_KEY` in Supabase Dashboard → Edge Functions → Secrets. Do not add the key to GitHub Actions, Java source, HTML, JavaScript, or an APK. The function returns a setup message until the secret is configured.
- **Capability boundary:** this initial release provides AI chat, voice input, and spoken responses. It does not silently make calls, send SMS, read notifications, toggle protected settings, or run as an always-listening wake-word service. Those require separate Android APIs, runtime permissions, and explicit user confirmation.
- Device quotas currently use a persistent app-installation UUID; reinstalling or clearing app data can create a new device identity. The shared 100-request daily cap remains server-enforced.


## GRIMY MOVIES 2.8.7 — GRIMI AI and Device Community owner tools
- Improves GRIMI AI handling of quota exhaustion, server errors, empty responses and malformed replies; avoids UI callbacks after the screen is destroyed.
- Restores the private Device Community owner dashboard with server-verified owner access, device search/refresh and device-record removal.
- Adds owner-action audit records. Device registration stores app-generated installation IDs and basic device/app diagnostics, not IMEI or precise location.
- Watch Movies remains Coming Soon.
- Existing in-app update system and its UI are unchanged.
- Version code: 20807.


## GRIMY MOVIES 3.0.0 — GRIMY Suite

- GRIMY CONNECT: Supabase email/password sign-in, public usernames, exact-username discovery, friend requests and acceptance.
- GRIMY CHAT: authenticated one-to-one text messages for accepted contacts. A manual refresh is available; this build does not claim realtime typing/presence or push delivery.
- GRIMY CLOUD: private per-account Supabase Storage with upload/list/download for common media and documents, up to 100 MB per file.
- GRIMY MUSIC: local Android MediaStore music browsing and playback. It does not stream licensed online catalogues.
- GRIMY NOTIFICATIONS: in-app account/message notification inbox; new messages create a database notification. Android push notifications are not included in this release.
- GRIMI INTELLIGENCE: entry point to the existing GRIMI AI assistant.
- Database tables are protected with RLS. Profiles are visible only to signed-in users; messages require an accepted friendship; cloud objects are scoped to the authenticated user's UUID folder. Service-role credentials remain server-side.
- The Supabase social Edge Function validates the caller's JWT before accepting a friend request or marking a notification read.
- Account creation may require email confirmation depending on the Supabase Auth project's confirmation setting.
- GRIMY SHARE supports expiring online share codes; the NEXORA 4.0 branch adds a separate Nearby offline transfer mode for NEXORA peers.
- App label: NEXORA. The app is a normal Android application and is not registered as a selectable Android Home launcher.\n- Version: 3.0.0 / versionCode 30000. Package/application ID and release signing configuration are unchanged.


## NEXORA 3.1.0 — app identity and launch behaviour
- Renames the installed app label to NEXORA.
- Opens as a normal Android app from the app icon; removes the Android HOME intent filter so it cannot take over the device home screen.
- Preserves the existing application ID, release signing configuration, and in-app updater implementation.
- Fixes the stray literal newline text in the activity declaration in AndroidManifest.xml.
- Version: 3.1.0 / versionCode 30100.


## NEXORA 4.0.0 — coordinated feature release (in development)
- Retains the existing application ID, original release-signing configuration and in-app updater.
- App identity is NEXORA and the app remains a normal Android application, not a replacement Home screen.
- Adds public/private groups, owner invitations for accepted contacts, member-only group conversations, per-member group-message inbox entries, and 24-hour text/image/video statuses stored in a private bucket. Status media is readable only by the owner and accepted contacts while active.
- Adds message seen receipts and foreground conversation refresh. Adds background inbox polling via WorkManager (minimum 15-minute interval); this is not FCM instant push and Android battery/force-stop settings can delay it.
- Adds long-press deletion for private Drive files.
- Adds direct offline NEXORA-to-NEXORA file transfer through Google Nearby Connections (Bluetooth/Wi-Fi radios, authenticated connection-code confirmation, file metadata and save-to-location flow). Both devices must have Wi-Fi and Bluetooth enabled and the Nearby runtime permissions granted; this feature still needs real-device throughput/interoperability testing.
- Groups and statuses are protected by row-level security; group membership checks are performed by a private-schema helper that validates the signed-in user.
- Remaining 4.0 scope: FCM instant push, WebRTC voice/video calls (TURN relay required), GRIMI AI 2.0 upgrades, and final security, Community/Admin, Drive/Drop and physical-device interoperability testing.
- Do not treat this development branch as a published release. CI branch builds are test artifacts only.


## NEXORA 4.1 push notifications and administrator
- Firebase Authentication is required to open the app. Email/password sign-in, account creation and password reset are provided by LoginActivity.
- Firebase Cloud Messaging registers signed-in Android devices in Firestore under their owning Firebase UID.
- The Notification Admin menu is shown only for `leonelsquare7@gmail.com`; the callable backend independently validates the verified Firebase ID token before sending.
- Broadcasts support all registered devices or up to 500 selected Firebase user IDs. Delivery counts and history are stored in `admin_notifications`.
- Official releases can trigger an announcement through the HTTPS `announceRelease` function after GitHub creates the release. Set Firebase secret `RELEASE_WEBHOOK_SECRET` and GitHub repository secret `NEXORA_RELEASE_WEBHOOK_SECRET` to the same high-entropy value.
- Enable Email/Password and email verification in Firebase Authentication. Deploy Functions and Firestore rules to project `nova-6744d` using an authorized Firebase CLI account. See the Firebase Console and Functions deployment requirements before release.
- The existing in-app updater implementation is not modified. Signing-certificate comparison remains mandatory.


## NEXORA 4.2.0 — open launch and Supabase-first accounts
- Removes the forced Firebase sign-in screen from app startup. The app opens directly to its main chooser without requiring registration.
- GRIMY CONNECT continues to use Supabase Auth for optional account-based social, chat, groups, statuses, cloud and notification features. Users only sign in when opening those features.
- Keeps the existing Supabase project, publishable client configuration, RLS-protected tables and server-side Edge Functions unchanged.
- Preserves the existing application ID, signing configuration, updater, movie/AI entry points and other app modules.
- Version: 4.2.0 / versionCode 40200.


## NEXORA 4.7.3 — display refinement candidate
- Restores visual hierarchy on the home screen: primary destinations use refined violet surfaces, Music receives a distinct premium treatment, and utility actions use quieter dark surfaces.
- Preserves the home ScrollView and increases bottom spacing so the final actions remain reachable on smaller displays.
- Reduces music-player vertical density and adapts visualizer height to available screen height, leaving more usable space for the library on compact devices.
- Package ID, Supabase integration, signing configuration, updater, and existing feature navigation remain unchanged.


## NEXORA 4.7.4 — display and scrolling repair
- Makes the home action layout responsive to compact-width and short-height Android displays, reducing card heights and vertical gaps while retaining the existing home navigation and single scroll container.
- Changes NEXORA Music to use one page-level vertical scroll container so the visualizer, playback controls, search field and complete local library remain reachable on short screens and when the keyboard is open.
- Reduces the visualizer's height on compact displays to leave more usable room for playback and library controls.
- Preserves the Java implementation, application ID, Firebase/Supabase-related existing integrations, release signing configuration, updater and existing app features.
- Release candidate requires a successful CI build and signing-certificate comparison before publication; test scrolling on a physical Android device after installation.
