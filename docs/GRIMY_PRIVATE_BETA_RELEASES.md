# GRIMY private beta release channel

## Security model
- Stable users remain on the public GitHub stable feed. Beta enrollment is optional and does not gate normal app startup.
- The Android app exposes a separate **Private Beta Program** entry. It uses the existing Supabase sign-in/request/approval flow and never changes the stable updater feed.
- Beta metadata is returned only by the authenticated `nova-beta-release` Edge Function.
- The function requires a confirmed Supabase Auth user, an approved beta licence, and a device already registered to that account (admins are checked against `nova_beta_admins`).
- APKs belong in the private `grimy-beta-apks` Storage bucket. The function creates a 60-second signed download URL only after authorization.
- Release records are service-role-only. Do not expose service-role credentials in the Android app.
- The Android client checks channel, package ID, version code, APK SHA-256, and the active signing-certificate SHA-256 against the installed app before opening Android's package installer.
- Android's installer confirmation and install-source permission remain required; a normal third-party app cannot silently self-install.

## Release registration
1. Build and sign the beta APK with the same release key as the installed stable app.
2. Compute SHA-256 of the APK and SHA-256 of the active signing certificate.
3. Upload the APK to the private `grimy-beta-apks` bucket using a unique object path.
4. Insert a row into `public.nova_beta_releases` using a trusted server-side admin session or SQL editor. Set `enabled=false` until the release is ready.
5. Set `rollout_percent=1` for the initial 1% cohort. Enable only after CI, negative authorization tests, and real-device upgrade tests pass.
6. Disable the previous release when replacing it. Never place beta APKs in public GitHub release assets.

## Current status
- Server-side private release authorization is deployed.
- Android beta entry, authenticated metadata request, short-lived URL download, checksum verification, package/version validation, and signer comparison have been added on the draft PR branch.
- Stable updater code and public app startup remain unchanged.
- Still required before release: CI/build result, tests for unauthorized/pending/revoked/wrong-device/expired URL/tampered APK/wrong signer cases, and real-device installation over the currently published stable build.
- No beta APK has been uploaded or registered. No beta release is enabled. Do not merge or publish until the outstanding checks pass.
