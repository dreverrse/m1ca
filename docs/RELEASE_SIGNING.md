# Release signing

The release APK is signed with a persistent self-signed key, not a debug key.

    subject      CN=m1ca, O=dreverrse, C=ID
    type         RSA 4096, PKCS12 bundle
    alias        m1ca
    valid until  2056-12-18
    sha256      35:B9:6F:81:B5:CA:78:8E:BB:A7:1C:26:14:C6:0F:BA:3A:2C:DD:0B:29:90:59:7C:BF:51:3D:FB:01:C7:8A:8B

## Where it lives

GitHub Actions secrets (repo dreverrse/m1ca):

    M1CA_KEYSTORE_B64         base64 of the PKCS12 file
    M1CA_KEYSTORE_PASSWORD    store password
    M1CA_KEY_ALIAS            m1ca
    M1CA_KEY_PASSWORD         key password

`android.yml` restores them into `RUNNER_TEMP/m1ca-release.p12` before the
Gradle build, exports `M1CA_KEYSTORE_PATH` / `M1CA_KEYSTORE_PASSWORD` /
`M1CA_KEY_ALIAS` / `M1CA_KEY_PASSWORD` through `GITHUB_ENV`, and `app/build.gradle.kts`
picks up the `release` signing config from there.

A step named **Verify release signature** fails the build when the produced APK
still contains the `Android Debug` certificate, so a missing secret cannot ship
a debug-signed release silently.

## Rules

- Never change this key. Every future APK must carry the same signature or
  installed copies refuse to update ("app not installed").
- Never commit the keystore or its password. The `.p12` is not in the repo.
- If the key is lost, the only recovery is a new key plus every user
  uninstalling and reinstalling.
- Fingerprint above is the one to compare when checking a downloaded APK.
