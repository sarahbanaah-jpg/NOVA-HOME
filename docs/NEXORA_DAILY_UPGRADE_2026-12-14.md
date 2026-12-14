# NEXORA Daily Upgrade — 2026-12-14

This is a six-feature proposal based on the repository state inspected on 2026-12-14. It is intentionally documentation-only: current main has overlapping, unmerged work for NEXORA 4.0 groups/status/offline transfer (PR #32), Supabase authentication (PR #36), and selectable GRIMI voices/innovation foundation (PR #38). Do not duplicate those efforts or build on incompatible branches before choosing the integration baseline.

## Compatibility baseline

- Application ID: `com.novahome.launcher`.
- Main Gradle version: `4.5.6`, versionCode `40506`.
- Native Java Android; min SDK 23, compile/target SDK 35.
- Preserve GitHub Actions signing secrets and signer-certificate comparison.
- Preserve the in-app GitHub Releases updater.
- Supabase is the intended data/backend direction, but PR #36 is still open; do not assume its auth migration is live on main.
- Never put service-role keys, provider secrets, private signing material, or encryption private keys in the APK or repository.

## Exactly six proposed features

### 1. Per-conversation message search
**Value:** Find older messages without scrolling through long conversations.

**Scope:** Add conversation search over messages already synchronized to the device. Maintain a local derived index keyed by conversation/message ID, support pagination and clear-search, and rebuild from authorized message rows. No new backend search service in the first iteration.

**Risks:** Local index exposure on shared devices, stale results after deletion, and performance costs on low-memory phones.

**Tests:** Case-insensitive/partial matching, Unicode, empty queries, deletion invalidation, conversation isolation, large synthetic conversations, and no message text in logs.

### 2. Pinned messages
**Value:** Keep important instructions, addresses, files and announcements easy to find.

**Scope:** Add pin/unpin and a pinned section per conversation. Store pin metadata separately; enforce membership and role permissions server-side; cap pins. Start with one pin per direct chat and a small group cap.

**Risks:** Authorization mistakes, orphaned pins after message deletion, and outdated pinned content.

**Tests:** Member/non-member access, role rules, pin limits, unpinning, deletion cleanup and sync across two accounts.

### 3. Scheduled message sending
**Value:** Compose now and send later for reminders and cross-time-zone coordination.

**Scope:** Add a local scheduled-message queue with explicit send time, edit/cancel actions and pending state. Use WorkManager for best-effort dispatch. Explain that background restrictions/force-stop can delay sending. Do not promise server delivery while offline.

**Risks:** Duplicate retries, DST/time-zone errors, late delivery after cancellation, and battery restrictions.

**Tests:** Fake-clock/DST, idempotency, cancel/edit races, reboot persistence, offline behavior and force-stop limitation messaging.

### 4. Granular presence and profile privacy
**Value:** Let users control visibility of online status, last-seen, profile photo and read receipts.

**Scope:** Add per-field privacy settings with conservative defaults. Enforce visibility server-side in Supabase queries/RPC or policies; client-only hiding is insufficient. Integrate only after the PR #36 auth baseline is resolved.

**Risks:** RLS leaks, stale cached data, and presence signals revealing activity despite hidden last-seen.

**Tests:** Two-user/group policy tests, anonymous/non-contact access, cache invalidation and API response omission of restricted fields.

### 5. Account data export
**Value:** Give users a portable copy of their profile, messages and uploaded-file metadata.

**Scope:** Add an explicit export request and user-scoped archive (JSON plus manifest; media as a separate download). Prefer a server-side job with short-lived signed URLs and expiry. Exclude other users' private data and all secrets. Requires agreed Supabase auth baseline.

**Risks:** Cross-account leakage, oversized exports, signed-URL exposure and accidental token inclusion.

**Tests:** Ownership/RLS, schema validation, large-account pagination, URL expiry, redaction and cross-user exclusion.

### 6. Account deletion and data-erasure workflow
**Value:** Provide a clear, trustworthy account closure and deletion request.

**Scope:** Add confirmation, recent-authentication requirement and server-side deletion job. Define retention exceptions (legal records and messages already delivered to other participants). Revoke sessions and clean owned storage. Never implement as client-side table deletes.

**Risks:** Irreversible loss, partial cleanup, deletion of shared history belonging to others, and bypassed re-authentication.

**Tests:** Staged deletion, retry/idempotency, storage cleanup, session revocation, shared-message retention, content-free audit trail and failed-job recovery.

## Suggested delivery order

1. Message search (local-only, lowest backend coupling).
2. Pinned messages (after chat schema and authorization baseline are merged).
3. Presence/profile privacy (server-side policy work).
4. Scheduled sending (best-effort local MVP, then assess trusted server scheduler).
5. Account data export.
6. Account deletion and erasure.

## Release gates

- Resolve competing open authentication/feature branches before integrating chat-dependent work.
- Preserve application ID, monotonic versioning, original release signing and signer-fingerprint checks.
- Preserve updater behavior; feature-branch CI artifacts must remain separate from main releases.
- Run Android CI and backend policy tests; compile success alone is not feature completion.
- Perform two-account physical-device tests before merging chat, privacy, export or deletion work.
- This proposal does not claim any feature is implemented in the APK or released.
