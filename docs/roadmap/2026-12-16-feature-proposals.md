# NEXORA feature proposals — 2026-12-16

Repository baseline reviewed: `main` at `dab3383391d047dfe5285a45bbd703921ed625a8` (NEXORA 4.7.3 / versionCode 40703). The app is native Java, minSdk 23, targetSdk 35, applicationId `com.novahome.launcher`. Existing Music foreground service, MediaSession, local feature preferences, updater and Supabase/Firebase integrations are present.

This is a proposal document only. No app feature is implemented in this change; the six proposals below require source-level work and validation before release.

## 1. Persistent playback queue and restore
- **Value:** Resume the same listening session after leaving Music or restarting the app, and avoid rebuilding the queue every time.
- **Scope:** Add a versioned local queue model (content URI, title, artist, stable MediaStore ID where available, current index and shuffle state); persist it with app-private preferences or a small JSON file. Restore only entries that still resolve and gracefully drop revoked/deleted media. Keep playback in the existing `MusicPlaybackService`.
- **Risks:** Media permissions can be revoked; MediaStore IDs and content URIs may become stale; persistence must not expose file paths or corrupt the queue on interrupted writes.
- **Tests:** Unit-test serialization, migration, invalid entries, index bounds and shuffle restoration; instrumentation-test process recreation and playback controls; test permission revocation and deleted tracks on API 23 and API 33+.

## 2. Configurable music sleep timer with fade-out
- **Value:** Let listeners stop playback automatically at bedtime without draining the battery or requiring manual intervention.
- **Scope:** Add a timer UI (15/30/45/60 minutes plus custom duration), store a monotonic deadline, schedule a cancellable app-scoped task, and stop/pause through the existing service. Optional short fade-out should use a bounded volume ramp and be cancellable when the user resumes playback.
- **Risks:** Doze/background restrictions, reboot behavior, duplicate timers, and stale callbacks could stop music unexpectedly. Do not request exact-alarm permission for a non-critical convenience feature.
- **Tests:** Unit-test deadline and cancellation logic with an injected clock; verify pause/resume, replacement timer, process death, reboot policy and service shutdown on real devices across Android 6–15.

## 3. Smart local playlists
- **Value:** Make the music library useful immediately by generating playlists such as Recently Added, Most Played and Short Tracks without requiring a cloud account.
- **Scope:** Build deterministic playlists from MediaStore metadata and a small app-private play-history store. Keep all processing on-device; provide an opt-out and clear-history action. Reuse existing track list and playback entry points.
- **Risks:** Metadata may be missing or inaccurate; media access differs across Android versions; play-history storage must remain bounded and private.
- **Tests:** Unit-test sorting, duplicate handling, retention limits and missing metadata; instrumentation-test MediaStore permission flows, empty libraries and large libraries on API 23 and API 33+.

## 4. Music library backup and restore
- **Value:** Preserve user-created playlists and preferences when changing phones or reinstalling NEXORA.
- **Scope:** Export only app-owned metadata (playlist names, ordered media references, favorites, playback preferences) through Android's Storage Access Framework. Import with schema versioning, validation and conflict handling. Never copy copyrighted audio files.
- **Risks:** Imported URIs may not exist on another device; malicious or malformed backup files could exhaust memory or inject unexpected paths; backups may contain private listening metadata.
- **Tests:** Unit-test schema versions, malformed JSON, oversized input limits and conflict rules; instrumentation-test SAF export/import, cancellation, missing media and cross-version restore.

## 5. Home-screen Music widget
- **Value:** Give users quick access to now-playing information and playback without opening the full app.
- **Scope:** Add a compact Android AppWidgetProvider using the existing MediaSession/service state. Include play/pause, next, track title and artist; update only on meaningful playback changes and use explicit immutable PendingIntents.
- **Risks:** Widget update frequency and background limits; stale artwork; PendingIntent security; manufacturer-specific launcher behavior.
- **Tests:** Instrument widget add/remove, action routing, playback state refresh and stale-service recovery on API 23, API 31+ and at least one OEM launcher.

## 6. Launcher layout backup and restore
- **Value:** Protect home-screen personalization from accidental resets and make setup on a new device faster.
- **Scope:** Serialize only NEXORA-owned layout settings (tile order, visibility, accent and supported preferences) to a versioned SAF backup. Restore through a preview/confirm step and validate every restored item against the current feature registry.
- **Risks:** Feature IDs may change between releases; invalid imports could hide essential navigation; backups should not include account tokens, Supabase credentials or device identifiers.
- **Tests:** Unit-test schema migration, unknown IDs, duplicates and safe defaults; instrumentation-test export, preview, cancel, restore and reset on compact and large displays.

## Implementation order
1. Persistent playback queue.
2. Sleep timer.
3. Smart local playlists.
4. Library backup/restore.
5. Launcher layout backup/restore.
6. Music widget.

Keep the package ID, release signing configuration, updater, and Supabase integration unchanged. No release should be considered until CI build, signing-certificate comparison, relevant automated tests, and physical-device checks pass.
