# Android application

The Android app is a native Kotlin and Jetpack Compose project targeting Android 13+.

It provides a local manual damage calculator, private saved-team storage, a user-authorized MediaProjection session, a draggable overlay or opt-in battle HUD, and optional screenshot recognition. Damage calculations run inside a local WebView against the generated JavaScript engine. Network access supports a GitHub update check on cold start, manual update checks, and user-triggered public team-code queries through a fixed, maintainer-operated HTTPS proxy. The query body contains only the ten-character public code; the proxy can see that code and connection metadata, but receives no screenshots, saved-team library or calculation inputs. Official sessions stay on the server. The current client neither bundles nor reads an official session seed, logs in, automatically retries, nor falls back to the official service. Old private session files may remain after upgrading but are not read by the current query path; retirement does not imply secure erasure or credential revocation. Queries do not launch the game or require a user-installed interception certificate. Proxy availability is not guaranteed. See the root README for usage. Screenshots and calculations remain local.

## Build on Windows

From the repository root:

```powershell
npm.cmd run android:setup
npm.cmd run android:doctor
npm.cmd run android:test-engine
npm.cmd run android:assemble
```

The default debug build produces two separate single-ABI APKs:

```text
android-app/app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
android-app/app/build/outputs/apk/debug/app-x86_64-debug.apk
```

For this signed phone-only production build, use the following version (skip `version:set` on an already-versioned checkout):

```powershell
npm.cmd run version:set -- 1.1.20 25
npm.cmd test
npm.cmd run android:assemble-release-arm64
```

The phone release APK is written to `android-app/app/build/outputs/apk/release/app-arm64-v8a-release.apk`. The `android:assemble-release-arm64` command compiles only `arm64-v8a`; it does not create an emulator or universal APK. The default `android:assemble-release` command remains available when maintainers intentionally need both the ARM64 phone artifact and the local `x86_64` emulator artifact. Release builds require the stable signing key and externally supplied proxy access authorization. Never put authorization values in source or documentation. The embedded app access credential is extractable and revocable, not strong user authentication. TLS validates the dedicated CA and server identity; queries do not follow redirects or downgrade to HTTP.

The app version and Android version code come from the root `package.json`. The current release is standard Android 1.1.20 (25), ARM64 only. The production build, automated tests and APK checks passed. No device reinstall or live team-code query was performed in this round. Source is identified by tag `v1.1.20`. Replay and HarmonyOS are outside this release. The application ID and production signer are unchanged. Installing this package over an older replay build switches to the standard feature set. `config/android-release-variant.txt` identifies the build. Settings can manually check the stable or preview channel from `crazylei12/Pokemon-Champions-dmg_cal`. See the [public 1.1.20 release notes](../docs/release_1.1.20_public_zh.md) and [release guide](../docs/android_update_release_guide_zh.md) for release status. Download [Pokemon-Champions-Assistant-v1.1.20-arm64.apk](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/download/v1.1.20/Pokemon-Champions-Assistant-v1.1.20-arm64.apk) from [v1.1.20](https://github.com/crazylei12/Pokemon-Champions-dmg_cal/releases/tag/v1.1.20). Future releases must use a strictly higher version code.

Android Studio is optional. If it is installed separately, open `android-app/`; `local.properties` remains local and is ignored by Git.

Since 1.1.19, the app distinguishes status-matched allowlisted errors: `404 + TEAM_NOT_FOUND` means explicitly not found, `502 + UPSTREAM_PROTOCOL_ERROR` means this query result could not be recognized, and `503 + SESSION_UNAVAILABLE / SERVICE_BUSY` means maintenance or busy. Unknown, malformed or mismatched errors use conservative fixed messages, never server messages, request IDs or raw bodies. A failed query does not lock out a later manual query; there is no automatic retry or official fallback. This changes client messaging, not server-side existence detection.

Historical changes below describe their original versions and verification, not this release's acceptance results.

Version 1.1.14 removes the global spread-damage toggle and its saved/request fields. Single-target attacks no longer receive an incorrect doubles spread penalty; actual spread moves retain automatic handling. Double-to-single-to-double transitions are covered in both calculation directions. See the root README and release notes for verification details.

Version 1.1.17 updates the pinned Champions kernel and metadata, adds poisoned and independent Fire Boost battle conditions, and fixes Fire Boost stacking with Solar Power. The production phone WebView passed 12 native requests for both directions across doubles/singles/doubles and a separate Fire Boost round trip. Client Master Data v20 and recognition templates are unchanged.

## Recognition assets

The public tree includes localization, ROI configuration and the finalized Android `team-preview-templates-v2.bin` runtime feature pack. Personal screenshots, downloaded source images, labeled crops, intermediate templates and generated `.pkl` caches remain excluded.

Maintainers can reproduce or replace the feature pack only after supplying a local corpus they are permitted to use:

```powershell
python -m pip install -r requirements-recognition.txt
npm.cmd run recognition:android:templates
```

A clean checkout builds with the tracked finalized pack and supports offline team-preview matching. The build and APK release checks reject a missing pack or mismatched feature/ROI hashes.
