# NOVA FILES

Native Android file manager written in Java.

## Current build

- App name: NOVA FILES
- Application ID: `com.novahome.launcher` (kept to preserve signed in-place upgrade compatibility)
- Version: 2.0.0 (versionCode 6)
- Minimum Android: 6.0 (API 23)
- Target SDK: 35
- AMOLED black interface with violet accents and translucent liquid-glass panels
- Android Storage Access Framework folder access for internal shared storage and SD cards
- Browse folders, live search, open files, share files, create folders, rename items, delete items, and inspect file details
- No broad all-files permission: the user explicitly grants access to a chosen storage tree through Android's system picker

## Storage access

On first launch, choose a folder in internal shared storage or on an SD card. To browse another storage location later, use **CHANGE** or the top-right menu. Android may restrict selection of certain protected system folders; this is an Android platform restriction, not an app limitation.

## Signed releases

The workflow uses the existing signing secrets, if configured:

- `NOVA_KEYSTORE_BASE64`
- `NOVA_KEYSTORE_PASSWORD`
- `NOVA_KEY_ALIAS`
- `NOVA_KEY_PASSWORD`

Do not replace the signing keystore after users install a signed build. Without all required secrets, the workflow creates an unsigned debug test APK rather than a production-signed release.

## Testing

Test the APK on the target Android device. Confirm internal storage and SD card selection, folder navigation, file opening/sharing, and create/rename/delete operations with files that can safely be discarded. Android document providers can vary in which operations they support.