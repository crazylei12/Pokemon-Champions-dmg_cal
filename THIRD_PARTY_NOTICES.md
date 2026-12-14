# Third-party notices

This repository contains, builds upon, or generates data from third-party software and data. This document is an attribution summary. The complete tracked license copies are in `third_party/licenses/`, and source-local licenses remain beside imported source material.

When an Android APK is built, the project copies these notices and license texts into the APK under `assets/licenses/`. The ML Kit Chinese, Japanese and Latin text-recognition artifacts' own third-party license files are also extracted into `assets/licenses/ml-kit/`, `assets/licenses/ml-kit/japanese/` and `assets/licenses/ml-kit/latin/` during the build.

## Project license scope

Original code authored for this project is released under the MIT License in the repository-root `LICENSE` file, with copyright held by `crazylei12`.

The project MIT License applies only to material the project copyright holder has the right to license. It does not relicense third-party software, data, names, trademarks, images or other assets; those remain subject to their own licenses and rights.

## Smogon damage-calc

- Upstream: <https://github.com/smogon/damage-calc>
- Location: `external/smogon-damage-calc/` Git submodule
- Pinned revision: `99d995322262893cbf841b7e11b05c273ea2c807`
- License: MIT
- License copy: `third_party/licenses/smogon-damage-calc-MIT.txt`

The generated `android-app/app/src/main/assets/damage-engine.js` bundle and the base set data used for `src/data/damage/champions-presets.json` come from this pinned dependency together with project adapter code. The upstream copyright and permission notice are retained in the submodule and copied independently into the public source tree and built APK.

## pkmn/ps (`@pkmn/dex` and `@pkmn/mods`)

- Upstream: <https://github.com/pkmn/ps>
- Packages: `@pkmn/dex` and `@pkmn/mods`, both version `0.11.2`, with exact npm tarball integrity hashes retained in `package-lock.json`
- Reviewed source revision: [`627408b1e3f2775da06442d87eb4f78ee0792338`](https://github.com/pkmn/ps/commit/627408b1e3f2775da06442d87eb4f78ee0792338), which sets both package versions to `0.11.2`; the published npm metadata does not declare a `gitHead`, so this source reference is not an npm-attested build revision
- License: MIT
- License copies: `third_party/licenses/pkmn-ps-MIT.txt` and `third_party/licenses/pkmn-mods-MIT.txt`

`tools/android/export-champions-presets.mjs` applies the `@pkmn/mods/champions` data to `@pkmn/dex` to obtain the pinned Pokémon Showdown Champions learnsets. Those results are included in the generated `src/data/damage/champions-presets.json` file, so the license is retained even though the packages themselves are not copied into the APK as standalone modules. The reviewed repository-root MIT license is unchanged and credits `Copyright (c) 2020-2026 pkmn contributors`. The published `@pkmn/mods` package also carries a source-local MIT license with the separate notice `Copyright (c) 2011-2021 Guangcong Luo and other contributors http://pokemonshowdown.com/`; that notice remains applicable to its Showdown-derived data.

## Pokémon Showdown Champions supplement

The Champions December data supplements in `src/data/damage/champions-showdown-snapshot.json` and `src/data/damage/champions-upstream-update.json` are derived directly from Pokémon Showdown (<https://github.com/smogon/pokemon-showdown>), revision `24c80eefdadc02bbcac1d3a3e69c9f89dad244f7` (2026-12-10), under the MIT license. Its license is retained in `third_party/licenses/pokemon-showdown-MIT.txt`. `tools/generate-champions-snapshot.mjs` records the source revision and regenerates metadata and learnset differences against the pinned @pkmn packages. Simulator event functions are not copied into these metadata snapshots. `tools/android/prepare-champions-calc.mjs` applies the supplements only to generated Champions calculator data; the upstream submodule source remains untouched. Named upstream additions do not assert verification of new client numeric IDs.

## 42arch Pokémon Chinese dataset

- Upstream: <https://github.com/42arch/pokemon-dataset-zh>
- Location: `src/data/localization/sources/42arch-pokemon-dataset-zh/`
- License: MIT
- Source-local license: `src/data/localization/sources/42arch-pokemon-dataset-zh/LICENSE`

The generated `src/data/localization/zh-Hans.json` retains only the localized name mappings used by the app. The upstream README says the dataset was scraped from 52Poké, so the public tree does not redistribute the four complete raw JSON snapshots, which also contained unused descriptions and other fields. The original source README and license remain tracked for provenance, and the license is copied into built APKs as `assets/licenses/42arch-pokemon-dataset-zh-MIT.txt`. The upstream MIT notice does not by itself clear any independent rights in source-site text, names or trademarks.

## PokeAPI metadata and sprite-source index

- PokeAPI upstream: <https://github.com/PokeAPI/pokeapi>
- PokeAPI license: BSD 3-Clause
- Japanese OCR aliases in `own-ja.json` use the species, move, item and ability name tables in `data/v2/csv`.
- License copy: `third_party/licenses/pokeapi-BSD-3-Clause.txt`
- Sprite index upstream: <https://github.com/PokeAPI/sprites>
- Repository dedication: CC0 1.0, subject to the upstream rights warning
- License and warning copy: `third_party/licenses/pokeapi-sprites-CC0-1.0.txt`

`src/data/pokemon-icons/` contains source metadata, mappings, remote URLs and a generated catalog used by local development tools. The public repository does not contain the downloaded Pokémon image files.

The PokeAPI sprites license expressly says that the image contents are copyright The Pokémon Company. CC0 for the repository does not clear third-party image, character or trademark rights. This project does not treat those images, character features, or the compiled Android recognition feature pack as MIT-licensed. Downloaded source images remain excluded; the compiled `team-preview-templates-v2.bin` feature data is distributed only as a required runtime component of the unofficial assistant, and all underlying third-party rights remain with their respective owners.

### Android v2 recognition feature-pack source review

The updated pack contains 1,084 non-source-image feature records:

- 718 catalog records are derived from locally downloaded Champions sprites indexed through 52Poké and Bulbagarden Archives, with PokeAPI fallbacks where needed. Their exact URLs and source IDs are retained in the icon catalog. The original images are excluded from the repository and APK; underlying Pokémon image rights remain with their owners.
- 366 labeled records are derived from locally captured Pokémon Champions evaluation screenshots across the project's three private test corpora. These records were retained byte-for-byte during the September catalog refresh because the original corpora were unavailable. Earlier accuracy results are retained as historical evidence only; the updated pack has not been re-evaluated against screenshots. The screenshots, crops, labels and intermediate templates are excluded from the repository and APK.

This review establishes provenance and distribution boundaries, not ownership of or a new license for the underlying Pokémon material. The public runtime pack contains the compiled matching features required for offline interoperability, while raw images and intermediate datasets remain private and excluded. Neither the pack nor its underlying third-party character features are granted under the repository MIT License.

## Android runtime dependencies

The Android app declares these principal runtime dependencies:

- AndroidX and Jetpack Compose components: Apache License 2.0.
- Kotlin standard/runtime components: Apache License 2.0.
- OpenCV for Android `4.13.0`: Apache License 2.0.
- Google ML Kit Chinese text recognition `16.0.1`: governed by the ML Kit Terms of Service and applicable artifact notices.
- Google ML Kit Japanese text recognition `16.0.1`: governed by the ML Kit Terms of Service and applicable artifact notices.
- Google ML Kit Latin text recognition `16.0.1`: governed by the ML Kit Terms of Service and applicable artifact notices.

The shared Apache License 2.0 text is kept at `third_party/licenses/APACHE-2.0.txt`. The ML Kit Terms of Service pointer is kept at `third_party/licenses/ml-kit-TERMS.txt`, and the build extracts `third_party_licenses.txt` plus `third_party_licenses.json` from all three ML Kit AARs into their respective APK directories. Android builds can also resolve transitive dependencies; review the resolved dependency report again whenever dependency versions change.

## Development and build tooling

Node.js packages used to build or check the project retain their own package metadata and licenses in a local dependency installation. Direct build-only packages currently include `sharp` (Apache License 2.0), `esbuild` (MIT), TypeScript (Apache License 2.0), and `@types/node` (MIT). They are not committed as `node_modules` and are not shipped as standalone APK libraries; generated outputs remain subject to any applicable upstream notices described above.

The Gradle wrapper JAR is distributed by the Gradle project under Apache License 2.0 and contains its own `META-INF/LICENSE` notice. Test-only and optional local Python dependencies are development tools and are not included in release APKs.

## Excluded image and private inputs

The public repository intentionally excludes:

- downloaded images from 52Poké, Bulbagarden, PokeAPI or other sites;
- screenshots captured from Pokémon Champions;
- user-labeled screenshot crops;
- generated image-template caches and intermediate training data. The finalized Android v2 feature pack is the sole tracked runtime exception.

Developers who obtain, generate or redistribute such files are responsible for checking the applicable terms and obtaining any necessary permission. A repository-level software license must not be assumed to cover third-party Pokémon imagery.

## Trademarks and affiliation

Pokémon and related names, characters and imagery are trademarks or copyrighted material of their respective owners. This is an unofficial fan-made development project and is not endorsed by or affiliated with Nintendo, Creatures, GAME FREAK, The Pokémon Company or the Pokémon Champions team.

## Google Play Integrity

- Artifact: `com.google.android.play:integrity:1.6.0`
- Purpose: generate a fresh integrity proof for public team-code login.
- License declared by the artifact: [Play Integrity API Terms of Service](https://developer.android.com/google/play/integrity/overview#tos).
- Runtime dependencies include Google Play services and the Play Store. This SDK is not covered by the project MIT license.
