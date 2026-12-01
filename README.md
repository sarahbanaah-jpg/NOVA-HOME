# NOVA HOME

Native Android launcher written in Java.

## Current build

- Package: `com.novahome.launcher`
- Version: 1.1.0 (versionCode 2)
- Minimum Android: 6.0 (API 23)
- Target SDK: 35
- Launcher app list, alphabetical sorting, app search, app launch, long-press App info/uninstall
- AMOLED dark interface with clock/date and Settings, Account, and Updates shortcuts
- Supabase email/password sign-in and registration using the existing MEDIAHUB-PRO Supabase project
- GitHub Releases-based APK update checker and DownloadManager installation handoff

## Supabase

NOVA HOME uses the public publishable key for project `grdiscsxmmhlyoaxjnko`. It does not contain or use a service-role key. Supabase Auth identities are shared at the project level with other apps using that same project.

## Signed GitHub releases

The workflow publishes a signed APK only when all four repository Actions secrets are configured:

- `NOVA_KEYSTORE_BASE64`
- `NOVA_KEYSTORE_PASSWORD`
- `NOVA_KEY_ALIAS`
- `NOVA_KEY_PASSWORD`

The release keystore must be kept private and backed up securely. Never commit it or its Base64 representation. Do not replace the keystore after users install a signed release, or Android will reject future in-place updates.

If the signing secrets are not configured, Actions creates an unsigned/debug test artifact instead of publishing a production release.

## Important testing note

Test on the target phone before selecting NOVA HOME as the default launcher. Verify app visibility, home/recents behavior, incoming calls, notifications, widgets, permissions, and update installation on the actual Android/HiOS build. This project is an actively evolving launcher, not yet a Play Store-certified product.
