# Aurora Quest 1.0.0: APK verification

The APK was built only by GitHub Actions. It was downloaded from the Release into a temporary folder and checked there. It was never installed on a phone.

## CI evidence

- `main` run (tests, signed build, apksigner verify, artifact): https://github.com/bily31/aurora-quest/actions/runs/52952922646 (success; the Release step was skipped as designed for non-tag pushes)
- `v1.0.0` tag run (same steps plus GitHub Release): https://github.com/bily31/aurora-quest/actions/runs/52953547840 (success)
- Release: https://github.com/bily31/aurora-quest/releases/tag/v1.0.0
  - `aurora-quest-v1.0.0.apk` (6755240 bytes)
  - `aurora-quest-v1.0.0.apk.sha256`

## Commands and output (abridged)

```
gh release download v1.0.0 --repo bily31/aurora-quest --dir .
cat aurora-quest-v1.0.0.apk.sha256
382208ad801945b9d4208eb8ee4a03437b665b6eba064c8d22dcaab504a2a526  aurora-quest-v1.0.0.apk

sha256sum aurora-quest-v1.0.0.apk
382208ad801945b9d4208eb8ee4a03437b665b6eba064c8d22dcaab504a2a526  aurora-quest-v1.0.0.apk
```

SHA-256: `382208ad801945b9d4208eb8ee4a03437b665b6eba064c8d22dcaab504a2a526`. The downloaded file matches the published `.sha256` and the GitHub asset digest.

```
aapt2 dump badging aurora-quest-v1.0.0.apk
package: name='com.bily31.auroraquest' versionCode='1' versionName='1.0.0' platformBuildVersionName='15' compileSdkVersion='35'
minSdkVersion:'26'
targetSdkVersion:'35'
application-label:'Aurora Quest'
launchable-activity: name='com.bily31.auroraquest.MainActivity'
uses-permission: name='com.bily31.auroraquest.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

The only permission is the app-private signature permission that AndroidX adds automatically. There is no INTERNET permission and no dangerous permission.

```
apksigner verify --verbose --print-certs aurora-quest-v1.0.0.apk
Verifies
Verified using v2 scheme (APK Signature Scheme v2): true
Number of signers: 1
V2 Signer: certificate DN: CN=Aurora Quest CI, O=bily31, C=US
V2 Signer: certificate SHA-256 digest: 2e823afdbb6872a0bda3dd663f532bd6da9faf072569c423bc53945679af92f9
V2 Signer: key algorithm: RSA, key size (bits): 2048
```

## Notes

- The signing key is a temporary keystore created inside CI with `keytool` on every run and never stored in the repository. The certificate therefore differs from run to run. It is suitable for verification only, not for update continuity.
- The APK was not installed or run on a device, as the task forbids. Visual behaviour of the UI was therefore not verified at runtime.
