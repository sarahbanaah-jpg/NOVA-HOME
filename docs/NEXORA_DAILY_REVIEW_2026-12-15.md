# NEXORA daily feature review — 15 December 2026

## Verified repository baseline

- Reviewed current `main` at commit `862c9967274eb756bee31bc41d98111dc9e2b0ed`.
- Android app: native Java, application ID and namespace `com.novahome.launcher`, version `4.6.5` (code `40605`), min SDK 23, target/compile SDK 35, Java 17.
- Existing app includes a dedicated music playback service/player and 3D visualizer, launcher personalization, GRIMI/social features, Supabase functions, and a dedicated updater stack.
- Current main's Android workflow completed successfully for the 4.6.5 merge. This is not evidence that any new feature branch has built.
- PR #40 is still open as a draft, based on an older main revision; its local-message-search change has a failed Actions run. Do not merge it as-is. Rebase/rework and diagnose the failure against current main first.

## Exactly six proposed features

### 1. Persistent, reorderable music queue
**Value:** Lets listeners build a continuous listening session rather than repeatedly selecting tracks.

**Implementation scope:** Extend the existing music service/player queue model; persist stable media identifiers and order locally; expose reorder, remove, play-next, and clear actions. Keep playback ownership in the service and retain current media-session/notification controls. No new backend is required.

**Risks:** MediaStore items can be deleted or moved; queue restoration can point to stale IDs; service/UI state can diverge.

**Tests:** Queue reorder/remove/play-next; process death and restore; missing media pruning; duplicate tracks; rotation/background playback; notification controls; API 23 and API 35.

### 2. Sleep timer with optional fade-out
**Value:** Useful for bedtime listening and reduces unnecessary overnight playback.

**Implementation scope:** Add a timer surface to the existing player; schedule against elapsed realtime while playback is active; cancel/reset controls; optional short volume ramp before pause. Keep timer state in the playback service so it survives activity recreation.

**Risks:** Timer drift, device reboot, audio focus changes, volume conflicts, and foreground-service lifecycle edge cases.

**Tests:** Pause/resume behavior; timer cancellation; activity recreation; audio focus loss; fade completion; reboot policy; battery saver and API-level behavior.

### 3. Smart local playlists
**Value:** Automatically organizes a user's own library into useful collections such as recently added, most played, and never played.

**Implementation scope:** Build playlists from existing MediaStore metadata and locally maintained play history; provide explicit refresh and explainable rules. Avoid uploading listening history to Supabase by default.

**Risks:** Media permission changes, inaccurate metadata, privacy concerns, and expensive full-library scans.

**Tests:** Empty and large libraries; permission denied/revoked; duplicate tracks; metadata edits; incremental refresh; no network dependency; verify history stays on-device.

### 4. NEXORA home-screen widget
**Value:** Gives quick access to the current track and core playback controls without opening the app.

**Implementation scope:** Add a small/large AppWidgetProvider backed by the existing playback service/media session; show track title/artist/art when available and play/pause/next actions. Use immutable, appropriately scoped PendingIntents and update throttling.

**Risks:** Widget update limits, stale artwork, process death, lock-screen privacy, and OEM launcher differences.

**Tests:** Add/remove/resize widget; playback state changes; process death; unavailable artwork; multiple widget instances; Android 12+ PendingIntent mutability; Tecno/OEM launcher validation.

### 5. Launcher layout backup and restore
**Value:** Protects user customization when reinstalling or moving to a new phone.

**Implementation scope:** Export only app-owned launcher configuration (layout, shortcuts that can be recreated, theme preferences) to a versioned JSON archive; validate schema and preview before restore. Do not export credentials, tokens, private messages, or app data belonging to other packages.

**Risks:** Malformed imports, incompatible schema versions, shortcut targets no longer installed, and accidental overwrite of a current layout.

**Tests:** Round-trip export/import; malformed and oversized archives; unknown schema version; missing target apps; cancel/rollback; verify secrets and unrelated app data are excluded.

### 6. Accessibility and reduced-motion controls
**Value:** Makes the launcher usable for more people and helps reduce animation load on lower-end devices.

**Implementation scope:** Add a user-facing reduced-motion preference that respects Android animator settings, plus scalable text, adequate touch targets, and content descriptions in high-traffic launcher/player screens. Preserve the existing visual design when motion is enabled.

**Risks:** Animation state inconsistencies, clipped layouts at larger font scales, and regressions in existing transitions.

**Tests:** System animator scale 0; app preference on/off; font scales 1.0–1.5+; TalkBack traversal; contrast and touch-target review; low-memory device profiling.

## Delivery order

1. Persistent queue (best first implementation candidate; local-only and builds on the existing player).
2. Sleep timer.
3. Reduced-motion/accessibility baseline.
4. Smart playlists.
5. Home-screen widget.
6. Backup/restore after a schema and rollback design review.

## Compatibility and release gates

- Do not change `applicationId`, namespace, signing configuration, versioning policy, updater code, Firebase/Supabase credentials, or Supabase project configuration for these proposals.
- Keep private data local unless a separate, explicit sync design is reviewed.
- Every implementation must be on a feature branch and tested on API 23 plus a current Android device.
- A green GitHub Actions run is required before merge consideration; physical-device validation is required for playback, widget, launcher, and accessibility behavior.
- No merge to `main` and no release publication are part of this review.
