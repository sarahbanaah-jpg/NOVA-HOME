# NOVA FILES

NOVA FILES is a native Java Android file manager with an AMOLED black and violet liquid-glass visual identity.

## App details
- Application ID: `com.novahome.launcher` (retained to preserve upgrade compatibility with the previous NOVA HOME package)
- Version: 2.0.0
- Version code: 20000
- Minimum Android: 6.0 (API 23)
- Target / compile SDK: 35
- Java + Android SDK; no Kotlin, Compose or Flutter.

## File management
- Android Storage Access Framework folder access.
- Browse user-selected internal shared storage or SD card locations.
- Remember the selected folder permission across app restarts.
- Sort folders before files, alphabetical order.
- Search current folder.
- Open and share files with installed Android apps.
- Create folders, rename and delete entries where the selected document provider permits those operations.
- View file metadata and size.

The app asks the user to select a storage folder using Android's system picker. It does not request unrestricted access to all files. Android may prevent selection or modification of protected system folders.

## In-app updates
- Checks the GitHub Releases latest-release endpoint automatically when the app opens.
- Manual **Check for app updates** action in the app's top-right menu.
- Compares semantic release tag versions against the installed version code.
- Displays release notes before download.
- Shows an Android update-available notification when a newer release is found (notification permission is requested on Android 13+).
- Downloads the APK through Android DownloadManager with its native progress/completion notification.
- Uses AndroidX FileProvider to hand the downloaded APK securely to the Android package installer.
- Requests Android's per-app install-unknown-apps approval when needed; installation remains user-confirmed by Android.
- Displays a What's New dialog after an app version changes.

### Publishing updates
Create a GitHub Release on the default `main` branch with a semantic version tag such as `v2.0.1` and attach the signed APK asset. The app reads the latest public GitHub Release and selects the first `.apk` asset.

For each future version, update both:
- `versionName` to the release tag without the leading `v`
- `versionCode` using the updater's scheme: `major * 10000 + minor * 100 + patch` (for example, 2.0.1 = 20001)

The GitHub Actions workflow builds branch test APKs but only publishes a GitHub Release from `main`.

## Signing
The workflow reuses the configured repository secrets:
- `NOVA_KEYSTORE_BASE64`
- `NOVA_KEYSTORE_PASSWORD`
- `NOVA_KEY_ALIAS`
- `NOVA_KEY_PASSWORD`

Keep the original keystore and all corresponding credentials. If the secrets are unavailable, CI creates an unsigned debug test APK; that APK cannot update an already installed signed production app.

## Build and test
GitHub Actions builds the branch after relevant pushes. Before merging to `main`, install the branch APK on a test device and verify:
1. App installs and appears in the app drawer as NOVA FILES.
2. Internal storage and SD card selection works.
3. Folder navigation, search, open/share, create, rename and delete work on supported providers.
4. Manual and automatic update checks work when a newer GitHub Release with an APK is available.
5. Download completes, Android installer opens, and update installs over the same signed package.
6. What's New appears after version upgrade.

A successful CI build does not replace real-device testing of storage providers and Android package installation behavior.
