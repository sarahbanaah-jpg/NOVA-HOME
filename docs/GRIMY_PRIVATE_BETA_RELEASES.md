# GRIMY private beta release channel

## Security model
- Stable users remain on the public GitHub stable feed.
- Beta metadata is returned only by the authenticated `nova-beta-release` Edge Function.
- The function requires a confirmed Supabase Auth user, an approved beta licence, and a device already registered to that account (admins are checked against `nova_beta_admins`).
- APKs belong in the private `grimy-beta-apks` Storage bucket. The function creates a 60-second signed download URL only after authorization.
- Release records are service-role-only. Do not expose service-role credentials in the Android app.
- The client must independently verify SHA-256, package ID, version code, and the pinned release signing certificate before invoking Android's installer.

## Release registration
1. Build and sign the beta APK with the same release key as the installed stable app.
2. Compute SHA-256 of the APK and SHA-256 of the signing certificate.
3. Upload the APK to the private `grimy-beta-apks` bucket using a unique object path.
4. Insert a row into `public.nova_beta_releases` using a trusted server-side admin session or SQL editor. Set `enabled=false` until the release is ready.
5. Set `rollout_percent=1` for the initial 1% cohort. Enable only after client verification and end-to-end tests pass.
6. Disable the previous release when replacing it. Never place beta APKs in public GitHub release assets.

## Important status
This server component does not itself publish an APK or alter the stable updater. The Android client must call the endpoint only after explicit beta opt-in and must never fall back from a failed beta authorization to a beta URL. Until that client integration and tests are merged, stable builds should not offer beta updates.
