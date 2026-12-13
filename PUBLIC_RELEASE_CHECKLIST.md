# Public release checklist

This repository is the curated public tree. It was created without the private repository's Git history.

## Current release scope: v1.1.19

The user has authorized publishing the latest stable release with only the standard Android ARM64 APK, including its matching source commit and tag. Replay and HarmonyOS branches and artifacts are outside this release. Apply the platform-specific checks below only to platforms and variants included in the requested release. This release moves Android team-code queries to the fixed HTTPS proxy and distinguishes single-query protocol failures from maintenance, busy and not-found responses. The formerly distributed official session seed is no longer packaged or read by the production client. Client Master Data v20, damage calculations and recognition templates are unchanged from v1.1.17. Keep device identifiers, diagnostic records, server operations files and private configuration outside the public release commit. Distinguish historical device acceptance from the checks rerun for this release.

## Every stable release (within its requested scope)

- [ ] Review all commits and tracked-file changes since the previous release tag.
- [ ] Increase the semantic version and platform version codes; keep the tag, APK/HAP names and release title aligned.
- [ ] Update `CHANGELOG.md`, `README.md`, the Android README, release notes, release guide and any changed third-party notices.
- [ ] Run `npm.cmd test`, release lint, third-party license checks and `npm.cmd audit --omit=dev --audit-level=high`.
- [ ] Build the requested release ABI set from a clean output directory. For a public phone-only release, use `npm.cmd run android:assemble-release-arm64` and confirm no emulator or universal APK was generated.
- [ ] Verify the APK version, single production signer, exact ABI, recognition feature/ROI hashes, packaged license assets and declared update and team-code network permissions. Reject any official session seed/private configuration in the APK; verify the fixed proxy endpoint, dedicated public CA and release cleartext prohibition.
- [ ] Supply `TEAM_CODE_PROXY_ACCESS_TOKEN` or local Gradle property `teamCodeProxyAccessToken` only through private build configuration; release builds must fail when absent. Never print the value or commit it. The token is extractable from the APK and is only an abuse gate, not strong identity.
- [ ] Verify proxy HTTPS uses the dedicated CA only for `47.103.153.110`, preserves normal IP SAN validation, retains system trust for other hosts, rejects redirects, and never falls back to official login/private phone session state. Never use trust-all or permissive hostname verification.
- [ ] Run fake-transport JVM and Android platform tests for successful schema, code mismatch, status-matched business errors, HTTP 404/429/502/503/504 and authorization failures, malformed/unknown error bodies, TLS/I/O/timeout failures, response size limit and failure-then-success without retry/fallback. Only 404 + TEAM_NOT_FOUND may claim not found; a single unrecognized result must not claim global maintenance. Never display server-provided messages or raw bodies. Run live checks only when explicitly authorized; metadata must exclude headers, tokens, session data and server bodies.
- [ ] On each of the two release phones, record `AppStorageUpgradeFingerprintTest#readOnlyAppStorageFingerprint` before and after the same-signer in-place upgrade while idle. Compare file count, sizes and SHA-256 without exporting file bodies or user filenames. Retain old private official state without reading it in production. Reuse the existing public-team preview UI test; mark all unrun device checks unverified.
- [ ] If one Release contains optional APK variants, give every asset an unambiguous name, verify each artifact independently, record the exact source commit/tag, and prove each installed build prefers its matching variant while still offering the other.
- [ ] If variants are intended to replace one another while preserving data, verify the same application ID, version code and production signer; state clearly that they cannot be installed side by side.
- [ ] Record the APK byte size and SHA-256 in the release notes and release guide, then confirm the uploaded GitHub asset digest matches.
- [ ] For HarmonyOS, build and independently verify signed standard/replay HAPs: same bundle, version and certificate; exact product pages, permissions, resources and ABI set; standard must exclude replay implementation while replay must include it.
- [ ] Record each HAP byte size, SHA-256, signing certificate and exact source commit. Keep signing keys, Provision Profile and local signing configuration outside Git.
- [ ] Require ARM64 HarmonyOS real-device evidence for install, upgrade, permissions, floating UI, capture/OCR and recording claims. If unavailable, mark both artifacts clearly as untested previews and ask users to report problems; source, package and emulator evidence must not be labeled as a device PASS.
- [ ] Use unambiguous platform/variant asset names so Android update selection never consumes a HAP and HarmonyOS selection never consumes an APK.
- [ ] Push the release commit and matching tag, publish a non-draft/non-prerelease GitHub Release, mark it latest and re-check the public download.

## Included

- Android application source and Gradle wrapper.
- HarmonyOS standard/replay application source, Native library source, build scripts and package-verification tools.
- TypeScript damage contracts and engine adapter.
- Generated localized name mappings with the source README and license; unused raw scraped descriptions are excluded.
- Generated Smogon-based damage presets and license notice.
- ROI configuration, recognition code and reproducible generation tools.
- The finalized Android v2 recognition feature pack and verification metadata required for offline runtime use; source images and intermediate datasets remain excluded.
- Core architecture and data-contract documents.
- A synthetic test fixture that contains no captured user team.
- The public dedicated proxy CA certificate (not its private key); app production queries post only the requested public team code to `https://47.103.153.110/v1/team-code/resolve`.
- Five curated README demonstration images with no user-identifying data; the v1.1.8 phone-gallery image masks both game nicknames, and any third-party game content is shown only to document interoperability and is excluded from the project license.

## Intentionally excluded

- `.git` history from the private maintenance repository.
- Personal teams, test exports and app-private backups.
- Official session seeds, private official query state, server credentials, CA/leaf private keys and service-token build input files. Historical v1.1.16 seed distribution does not authorize it in new APKs.
- Private or raw game screenshots, OCR samples, evaluation datasets and contact sheets.
- Downloaded Pokémon image assets and local labeled crops.
- Complete upstream localization snapshots containing unused scraped descriptions and metadata.
- Recognition `.pkl` caches, intermediate generated templates and all Android template `.bin` files except the single finalized v2 runtime feature pack.
- APK/AAB/HAP files, signing keys, Provision Profiles, local signing configuration, Android/HarmonyOS SDK state, IDE state and dependencies.
- Device-specific debug records and internal agent planning files.

## Before making the GitHub repository public

- [x] Choose a license for the original project code. Do not reuse a third-party license file as the project license by accident.
- [x] Review `THIRD_PARTY_NOTICES.md` and keep all bundled third-party license files.
- [x] Confirm `git submodule status` points at the reviewed Smogon revision.
- [x] Run `npm.cmd run check:licenses` and confirm the license copies, generated-data attribution and APK packaging configuration agree.
- [x] Run `npm test` from a clean dependency install.
- [x] Run the Android build; its final release check must confirm `assets/licenses/`, arm64-only native code and only the declared update-check network permission.
- [x] Run Gitleaks against the staged public tree and inspect every tracked binary and unusually large file.
- [x] Confirm no unreviewed screenshots, teams, caches, APKs, signing files, `.env` files or device identifiers are tracked; review each intentionally published documentation image for privacy and rights boundaries.
- [x] Review every recognition feature-pack source corpus separately and record the result in `THIRD_PARTY_NOTICES.md`: source images and labeled screenshots are excluded, the finalized runtime feature pack is not relicensed under MIT, and underlying third-party rights remain with their owners.
- [x] For the first stable Android release, review the application ID, stable signing fingerprint, privacy disclosure, permission explanations and release versioning.

Recommended final inspection:

```powershell
git status --short --branch
git ls-files
git count-objects -vH
git log --oneline --decorate --all
```
