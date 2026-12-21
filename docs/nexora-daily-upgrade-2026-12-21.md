# NEXORA Daily Upgrade — 21 December 2026

This is a documentation-only feature proposal based on the current `main` snapshot
(`11d9a1537cffd5bd9cd262e3e8d6047a1a10eb4b`). It does not change Android source,
backend schema, signing, package identity, updater behavior, or release configuration.

## Compatibility baseline

- Application ID / namespace: `com.novahome.launcher`
- Native Java Android application; minimum SDK 23, compile/target SDK 35
- Existing release signing remains environment-configured; never add or print credentials
- Existing updater and Supabase-backed account/social features remain authoritative
- Keep changes isolated from the open NEXORA Home restoration and NEXORA Island work
- No merge to `main`, release publication, or credential-dependent deployment is authorized

## Six new feature proposals

### 1. NEXORA Universal Search

**Value:** Let users find content and destinations across NEXORA without navigating each module separately.

**Implementation scope:** Add a Java search entry point and a small local index of explicitly supported app-owned records (for example, locally stored recent destinations and user-created content). Route results through existing activities. Search remote account data only through existing authenticated Supabase APIs and only when the user is signed in. Do not index notification contents or other apps' private data.

**Risks:** Stale indexes, accidental cross-account results, and search latency on low-memory devices.

**Tests:** Unit-test tokenization and ranking; verify signed-out results contain no account data; switch accounts and confirm index isolation; test empty queries, Unicode, large local datasets, and offline behavior.

### 2. NEXORA Home Screen Widgets

**Value:** Provide glanceable access to a small set of useful NEXORA actions without opening the full app.

**Implementation scope:** Introduce a minimal Java `AppWidgetProvider` and RemoteViews layout for a compact launcher widget. Start with static shortcuts/status that can be derived locally; refresh through bounded WorkManager jobs only where needed. Widget taps must open existing activities and respect current authentication gates.

**Risks:** Launcher-specific rendering differences, delayed refresh under Doze, and stale information being mistaken for live status.

**Tests:** Verify add/remove/resize flows on API 23, 26, 31, and 35; test reboot and force-stop behavior; validate PendingIntent mutability flags; confirm widget data does not expose private account content on the lock screen.

### 3. NEXORA Contextual App Shortcuts

**Value:** Make frequent destinations reachable directly from the Android launcher and long-press app icon menu.

**Implementation scope:** Add static shortcuts for safe public destinations and dynamic shortcuts only for destinations the user has recently opened. Use explicit, non-exported activity targets where possible; gate private destinations through the existing sign-in flow. Keep a normal app launch path on API 23–25 where launcher shortcuts are unavailable.

**Risks:** Launcher support varies; stale dynamic shortcuts may expose private destination names; shortcut intents can become invalid after refactors.

**Tests:** Test API 23–25 fallback and API 26+ shortcut behavior; validate all intent targets; clear dynamic shortcuts on sign-out/account change; verify private destinations re-check authorization after launch.

### 4. NEXORA Secure Module Lock

**Value:** Let users require the device's existing screen-lock credential before opening selected sensitive NEXORA modules.

**Implementation scope:** Add an opt-in local preference per supported module. Use Android's system device-credential confirmation flow through `KeyguardManager` for broad API compatibility, with a clear fallback when no secure screen lock is configured. Store only lock preferences locally; never store the device PIN, password, or biometric material. Re-check the gate on each protected entry rather than trusting a stale activity state.

**Risks:** Device credential setup varies by OEM; careless lifecycle handling could leave a protected screen visible after backgrounding.

**Tests:** Test no-lock, secure-lock, cancel, incorrect credential, process recreation, screen-off/on, activity task switching, and API 23–35 behavior. Confirm no credential data is logged or transmitted.

### 5. NEXORA Share-Inbox

**Value:** Allow users to share text, links, and supported files from other Android apps directly into an intentional NEXORA destination.

**Implementation scope:** Add narrowly scoped `ACTION_SEND` / `ACTION_SEND_MULTIPLE` intent filters and a native confirmation screen. Validate MIME types, URI grants, size limits, and file names; use the system document/content resolver rather than broad storage permissions. Do not auto-upload shared content. Users choose whether to save locally or send through an authenticated existing feature.

**Risks:** Malformed or oversized content, temporary URI permission expiry, and untrusted filenames or MIME metadata.

**Tests:** Test text, links, images, multiple files, revoked URI grants, malformed MIME types, oversized input, duplicate delivery, and API 23–35. Verify no upload occurs before explicit user action.

### 6. NEXORA Community Safety Controls

**Value:** Give users practical control over unwanted interactions in existing Supabase-backed social and group features.

**Implementation scope:** Add per-user mute and block controls with clear consequences. Enforce block decisions in server-side access policies and existing message/request functions; client-side hiding alone is insufficient. Add a small, auditable report flow with rate limits and minimal retained evidence. Keep administrator actions separate from ordinary user permissions.

**Risks:** RLS policy mistakes, abuse of reporting, accidental exposure of reporter identity, and migration compatibility with existing social data.

**Tests:** Add Supabase SQL/RLS tests for both directions of a block; verify blocked users cannot create new direct interactions; test mute as a client-side notification preference; test report rate limits, account isolation, and regression of existing accepted friendships and group membership.

## Implementation recommendation

1. Implement Contextual App Shortcuts first: isolated Android framework work with limited backend impact.
2. Implement Share-Inbox after validating the existing activity navigation and file handling.
3. Prototype Universal Search against a narrowly defined local data set before adding remote queries.
4. Build the Home Screen Widget only after deciding which data is safe to expose outside the app.
5. Implement Secure Module Lock after lifecycle and task-switching tests are available.
6. Treat Community Safety Controls as a separate backend-reviewed change requiring RLS tests and migration review.

## Verification gates

- Rebase/compare against the latest `main` before any source change.
- Do not edit `applicationId`, namespace, signing configuration, updater, or Supabase project configuration.
- Keep each feature in its own development branch and PR.
- Run the repository's Android CI for Android changes; run SQL/RLS tests for backend changes.
- Device-test launcher, lifecycle, lock-screen, and URI-sharing behavior on physical Android devices before claiming completion.
- Never merge or publish from these development branches.
- If required Supabase administrative access or physical-device coverage is unavailable, leave the affected feature unimplemented and document the exact blocker.
