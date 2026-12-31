# 🎒 Tomorrow's Bag

A native Android app for tracking which notebooks a kid needs to bring to
school the next day — no sign-up, no account, and no internet access. The
only copy that can go to the cloud is an encrypted Android backup.

## Status

- [x] Kid mode — greets the kid by name, shows their class, a subject grid
      to tap for tomorrow, a note field, and an "All Packed!" confirmation
- [x] Parent mode — kid's name/class/location, a usual weekly plan per
      weekday (suggests subjects automatically), manage subjects
      (add/rename/remove + emoji), school holidays (take priority over
      guessing), and history of past days
- [x] Everything stored locally (Room database + SharedPreferences) — fully
      standalone, not connected to any account or the web version
- [x] Android's own Google backup is used only when it is end-to-end
      encrypted (Android 9+ with a screen lock); otherwise nothing is backed up

## Installing the latest build

Every push to `main` runs the tests, rebuilds the app and publishes the APK
to a rolling [**Latest build**](../../releases/tag/latest-debug) release —
download the newest `.apk` there and install it directly (allow installs from
this source when prompted).

## Signing

Android takes an update only from the key that signed the installed app. The first
builds used `app/debug.keystore`, which is public, so published builds are signed with
a private key, `signing/release.p12`, which is locked with the `RELEASE_KEY_PASSWORD`
repository secret. `signing/rotation.lineage` tells phones that it took over from the
old key, so installed copies update in place and Android 9+ then refuses the old key.
Android 8 only knows the old one.

To set it up once, add the secret (at least 20 random characters, and keep a copy in a
password manager: without it no more updates can be made), then run the
[Signing key](../../actions/workflows/signing-key.yml) workflow. Until then, builds use
the old key.

## Building locally

```
./gradlew testDebugUnitTest assembleRelease
```

The APK lands at `app/build/outputs/apk/release/app-release.apk`.

## Tech

- Kotlin + Jetpack Compose (Material 3), MVVM (one shared ViewModel, no
  Hilt/Dagger — a hand-written factory wires it up in `TomorrowsBagApp`)
- Room for local storage, `SharedPreferences` for the small profile fields
- `compileSdk`/`targetSdk` 35, `minSdk` 26
