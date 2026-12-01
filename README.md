# NOVA HOME

ColorOS-inspired Android home launcher built with Kotlin and Jetpack Compose.

## ColorOS-inspired launcher (2.0.2 test build)

- Package: `com.novahome.launcher`
- Kotlin + Jetpack Compose, native Android
- Minimum Android: 8.0 (API 26)
- Target SDK: 35
- Live clock/date, translucent search and floating dock
- Installed-app discovery, alphabetical ordering, app launch and searchable app drawer
- Existing Supabase account and GitHub Releases updater retained in the native tools activity
- Existing signed GitHub Actions release workflow and keystore secret names retained

## Signed releases

The workflow uses these repository Actions secrets when configured:

- `NOVA_KEYSTORE_BASE64`
- `NOVA_KEYSTORE_PASSWORD`
- `NOVA_KEY_ALIAS`
- `NOVA_KEY_PASSWORD`

Never commit the keystore or its Base64 representation. Keep the same keystore for every production update.

## Testing

The current Compose launcher build is a test release. Verify the home-app chooser, app visibility, app drawer/search, app launching, account flow, update flow, and device-specific behavior before making it the default launcher. Advanced widgets, multiple home pages, folder editing, and full icon theming remain future work. Test the home-app chooser, app visibility, drawer/search, app launching, account flow, update flow, and device-specific behavior before making it the default launcher.