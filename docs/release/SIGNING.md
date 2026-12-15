# Signing the Kairos release (owner steps)

Play App Signing holds the key that signs what users install (ADR-0009; STD-SECURITY rule 2). You
create only an **upload key**, which proves to Play that an upload came from you. Nothing here is
in the repository: no keystore, no password. CI reads four GitHub Actions secrets and, when they
are absent (as now), builds an **unsigned** AAB and says so in the log. It never uses the debug
key for the AAB.

## 1. Create the upload key (once, on a machine you trust, not the VM)

```
keytool -genkeypair -v \
  -keystore kairos-upload.jks \
  -alias kairos-upload \
  -keyalg RSA -keysize 4096 -validity 9125 \
  -dname "CN=Kairos upload key, O=<your name>, C=IN"
```

`keytool` asks for a keystore password and a key password (use two long random ones from your
password manager; the same value for both is allowed for a PKCS12 store). Validity 9125 days is 25
years; Play requires the key to be valid past 2033.

Check it: `keytool -list -v -keystore kairos-upload.jks -alias kairos-upload`.

## 2. Back it up before anything else

- Put `kairos-upload.jks` and both passwords in your password manager (as an attachment plus the
  passwords), **and** a second copy on an offline drive or in a second encrypted store.
- Never commit it, e-mail it or paste it in a chat. `.gitignore` already refuses `*.jks`.
- If you lose the upload key you can ask Play support to register a new one (Play App Signing
  makes this recoverable), but it takes days. If the *app signing* key were lost without Play App
  Signing it could never be recovered, which is why you enrol (step 4).

## 3. Put it in four GitHub Actions secrets

Repository, Settings, Secrets and variables, Actions, New repository secret:

| Secret | Value |
|---|---|
| `KAIROS_UPLOAD_KEYSTORE_B64` | `base64 -w0 kairos-upload.jks` (one line) |
| `KAIROS_UPLOAD_KEYSTORE_PASSWORD` | the keystore password |
| `KAIROS_UPLOAD_KEY_ALIAS` | `kairos-upload` |
| `KAIROS_UPLOAD_KEY_PASSWORD` | the key password |

The CI `release` job passes these to the one step that builds the AAB, and only on a push, never on
a pull request. With all four set, `bundleRelease` signs with the upload key and the job's log says
`SIGNING: the upload key is configured`. With any missing, the log says
`SIGNING: no upload key configured` and the AAB is unsigned.

To sign on your own machine instead: export `KAIROS_UPLOAD_KEYSTORE_FILE=/path/kairos-upload.jks`
(or the `_B64` variable) together with the other three, then run
`./gradlew :app:bundleRelease` from `android/` with `KAIROS_VERSION_CODE` set (see the checklist).

## 4. Enrol in Play App Signing

In the Play Console, when you create the app and upload the first AAB under Release, Setup, App
signing, choose **Use Play-generated app signing key** (the default for new apps). Play keeps the
app signing key; your upload key only authorises uploads. Download and keep the Play-provided
certificate fingerprints (SHA-1 and SHA-256) for any API that needs them later.

Then upload the signed AAB `kairos-release-<versionCode>.aab` from the CI run's `kairos-release-aab`
artifact to the **Internal testing** track.

## 5. Rotating or revoking

- Compromised or lost upload key: Play Console, Setup, App signing, Request upload key reset;
  generate a new key as in step 1, replace the four secrets, and keep the old one backed up until
  Play confirms the reset.
- Rotate the GitHub secrets whenever someone who could read them leaves the project.
