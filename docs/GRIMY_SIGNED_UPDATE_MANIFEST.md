# GRIMY MOVIES signed update manifest

## Status
The Android verifier and strict manifest-validation path are present on the hardening branch. **Signed-manifest enforcement is not active yet** because the app does not contain the owner's offline-generated public key. Until that public key is pinned, the existing GitHub release updater remains active to avoid stranding existing users. Do not call this candidate a fully hardened updater or publish it as the final security release.

## Key custody
Use a dedicated ECDSA P-256 update-manifest key. It must be different from the Android APK signing keystore. Generate and retain the private key offline, preferably on a dedicated trusted machine or hardware-backed key store. Never commit it, paste it into chat, put it in the APK, or store it beside the APK signing secrets in GitHub Actions. Keep an encrypted offline backup under owner control.

Example OpenSSL commands on a trusted offline computer:

```sh
openssl ecparam -name prime256v1 -genkey -noout -out grimy-update-private.pem
openssl ec -in grimy-update-private.pem -pubout -outform DER | base64 -w 0 > grimy-update-public.x509.b64
```

Only the contents of `grimy-update-public.x509.b64` are intended to be copied into the app source constant `SIGNED_MANIFEST_PUBLIC_KEY_X509_BASE64`. Keep the private PEM offline.

## Manifest format
Publish these two assets alongside the APK in every stable GitHub Release:
- `update-manifest.json`
- `update-manifest.sig` (Base64-encoded detached ECDSA signature)

Example manifest (replace every example value for the actual release):

```json
{
  "schemaVersion": 1,
  "keyId": "grimy-update-p256-v1",
  "packageName": "com.novahome.launcher",
  "versionName": "2.7.5",
  "versionCode": 20705,
  "apkUrl": "https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/v2.7.5/app-release.apk",
  "sha256": "REPLACE_WITH_64_HEX_SHA256",
  "minimumVersionCode": 20703,
  "expiresAt": "2027-01-31T23:59:59Z",
  "releaseNotes": "Security hardening and redesigned home."
}
```

The signature must cover the exact bytes of the JSON file. Do not reformat, re-indent, or rewrite it after signing.

```sh
openssl dgst -sha256 -sign grimy-update-private.pem -out update-manifest.sig.der update-manifest.json
base64 -w 0 update-manifest.sig.der > update-manifest.sig
```

The app fetches both assets from the fixed GitHub latest-release download URLs, verifies the signature over the exact manifest bytes, checks key ID, package, version mapping, expiry, HTTPS host/path and SHA-256 format, then downloads the APK. It separately verifies the APK digest, package ID, increasing version code and installed signing certificate before handing off to Android's installer.

## Activation and release gates
1. Generate the key offline and retain two protected backups.
2. Add only the public X.509 Base64 value to `UpdateManager.java`; never add the private key.
3. Build and test a signed staging release and a deliberately invalid signature.
4. Test expired manifests, modified JSON, modified APK, wrong package, wrong version, wrong APK signer, old version/rollback and untrusted URL.
5. Verify upgrade from the current public release on a physical Android 14 device.
6. Only then switch stable releases to require both manifest assets and enable signed-manifest-only mode.
7. Keep the APK signing keystore unchanged. Android's installer confirmation is still required.

## Other security controls retained
- HTTPS-only app networking and WebView mixed-content blocking.
- WebView SSL errors are canceled, never bypassed.
- APK digest, package, version and signing-certificate checks.
- Private beta authorization remains server-side with short-lived signed download URLs.
- Do not add Supabase service-role credentials to the APK.
- Do not use packers or antivirus-evasion techniques.

This is a defense-in-depth implementation, not a claim of military-grade security or OWASP certification.
