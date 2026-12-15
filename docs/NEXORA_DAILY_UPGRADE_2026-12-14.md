# NEXORA Daily Upgrade — 2026-12-14

Repository review date: 14 December 2026. This review supersedes the stale version baseline in the earlier daily-plan draft (PR #39).

## Verified compatibility baseline

- Repository default branch: `main`.
- Current `app/build.gradle`: applicationId/namespace `com.novahome.launcher`, versionName `4.5.7`, versionCode `40507`, minSdk 23, compileSdk 35, targetSdk 35, Java 17.
- The app uses native Java Android code.
- The existing GitHub Actions workflow reads the established NOVA signing secrets, compares the candidate APK signer certificate with the latest published release, and only publishes a signed release from `main`. Feature branches are test-artifact builds.
- The existing in-app updater remains in `UpdateManager` / `UpdateActivity`; this change does not edit those files.
- Supabase social/chat/cloud functionality exists in `GrimySuiteActivity`; PR #36 proposes a separate Supabase Auth migration and is still open. Do not assume that migration is merged.
- The main README is stale and still describes older app/version history; the Gradle file is the source of truth for the current main version.

## Existing work that must not be duplicated

- PR #32: NEXORA groups, 24-hour statuses, offline Nearby transfer and push foundation.
- PR #36: Supabase authentication/session migration and admin notifications.
- PR #38: selectable GRIMI voice and innovation/OAuth foundation.
- PR #39: earlier documentation-only daily feature plan; its version baseline is stale.
- Main already contains direct messaging, friend requests, groups/status entry points, cloud storage, local music, notifications and GRIMI AI. Its current chat view loads up to 100 messages and polls periodically.

## Exactly six high-value feature proposals

### 1. Local conversation message search — implemented in this branch; CI/device validation pending
**Value:** Find older messages in a conversation without manually scrolling.

**Implementation scope:** Adds a search field and explicit Search action to the existing conversation screen. It filters the most recently loaded 100 authorized messages in memory; it does not create a new backend endpoint or store a second copy of message text. Refresh updates the searchable set.

**Risks:** Search is limited to the 100 messages currently fetched; users may mistake it for full-history search. The local in-memory results disappear when leaving the screen. Avoid logging message content.

**Tests:** Android compile; empty query; case-insensitive and Unicode matching; no-match state; refresh while a query is active; sent-message refresh; verify results never cross conversation boundaries. Physical-device test with two accounts.

### 2. Pinned messages
**Value:** Keep important instructions, links and files accessible.

**Implementation scope:** Add pin/unpin metadata and a pinned section per direct/group conversation. Store metadata separately from message bodies; enforce membership and group-role permissions server-side. Introduce only after the active chat schema/auth baseline is selected.

**Risks:** Authorization mistakes, stale pins after message deletion, and pinning content no longer visible to a member.

**Tests:** Member/non-member access, role rules, pin limits, unpinning, deletion cleanup and sync across two accounts.

### 3. Scheduled message sending
**Value:** Compose a message now and send it later.

**Implementation scope:** Add a pending-message queue with send time, edit/cancel controls and WorkManager dispatch. First release should clearly describe delivery as best-effort under Android background limits; no claim of server delivery while the device is offline.

**Risks:** Duplicate retries, daylight-saving/time-zone errors, cancellation races, battery restrictions and force-stop delays.

**Tests:** Fake-clock and time-zone cases, idempotency, edit/cancel races, reboot persistence, offline behavior and force-stop messaging.

### 4. Granular profile and presence privacy
**Value:** Let users choose who can see profile photo, online state, last-seen and read receipts.

**Implementation scope:** Add per-field privacy preferences with conservative defaults. Enforce visibility in Supabase queries/RPC/RLS; client-only hiding is not sufficient. Integrate after the auth/session baseline is resolved.

**Risks:** RLS leaks, stale cached profile data, and presence metadata revealing activity indirectly.

**Tests:** Two-user and group policy tests, anonymous/non-contact access, cache invalidation and API response omission of restricted fields.

### 5. Account data export
**Value:** Give users a portable copy of their own account data.

**Implementation scope:** Add an explicit export request and user-scoped archive (JSON plus manifest; media separately). Prefer a server-side job, short-lived signed download links and automatic expiry. Exclude other users' private data and all credentials.

**Risks:** Cross-account leakage, oversized exports, signed-link exposure and accidental token inclusion.

**Tests:** Ownership/RLS, schema validation, large-account pagination, URL expiry, secret redaction and cross-user exclusion.

### 6. Account deletion and data-erasure workflow
**Value:** Provide a transparent way to close an account and request deletion.

**Implementation scope:** Add a confirmation flow, recent-authentication requirement and server-side deletion job. Define retention for legal records and messages already delivered to other participants. Revoke sessions and clean owned storage; never implement as client-side table deletes.

**Risks:** Irreversible loss, partial cleanup, deleting shared history belonging to others, and re-authentication bypass.

**Tests:** Staged deletion, retry/idempotency, storage cleanup, session revocation, shared-message retention, content-free audit trail and failed-job recovery.

## Delivery order

1. Validate and merge local message search after CI and device testing.
2. Resolve the chat schema/auth integration baseline, then add pinned messages.
3. Add server-enforced privacy controls.
4. Add best-effort scheduled sending.
5. Implement user-scoped data export.
6. Implement account deletion only after retention and recovery behavior is reviewed.

## Validation and release gates

- No package ID, version, signing, updater, or production Supabase configuration changes are made in this branch.
- Run the Android pull-request build and inspect its result before considering the code change validated.
- Test search on a physical device with two separate accounts.
- Do not merge to `main` or publish a release from this branch.
- No CI result or device test is claimed by this document; both remain pending.
