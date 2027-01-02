<p align="center">
  <img src="assets/apk-patches.svg" alt="apk-patches logo" width="160" height="160">
</p>

<h1 align="center">apk-patches</h1>

<p align="center">
  <strong>Signed patches for Android apps, for Morphe and Reseam.</strong>
</p>

<p align="center">
  <a href="https://github.com/edbfi/apk-patches/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/edbfi/apk-patches/ci.yml?branch=main&amp;event=push&amp;label=CI&amp;style=flat" alt="CI"></a>
  <a href="https://android.googlesource.com/platform/manifest" title="Android Open Source Project source manifest"><img src="https://img.shields.io/badge/Android-3DDC84?style=flat&amp;logo=android&amp;logoColor=black" alt="Android"></a>
  <a href="https://github.com/JetBrains/kotlin" title="Kotlin source"><img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat&amp;logo=kotlin&amp;logoColor=white" alt="Kotlin"></a>
  <a href="https://github.com/MorpheApp/morphe-patcher" title="Morphe Patcher framework source"><img src="https://img.shields.io/badge/Morphe-1C1B1F?style=flat" alt="Morphe"></a>
  <br>
  <a href="https://github.com/edbfi/apk-patches/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0--or--later-blue?style=flat" alt="License: AGPL-3.0-or-later"></a>
  <a href="https://github.com/edbfi/apk-patches/releases/latest"><img src="https://img.shields.io/github/v/release/edbfi/apk-patches?sort=semver&amp;style=flat&amp;color=blue" alt="Latest release"></a>
</p>

Keep using rif is fun and Sync for Reddit, two Reddit apps that are no longer developed. The patches restore login, repair images, videos and links that stopped working, and remove ads.

## Supported apps

| App | Package | Morphe | Reseam preview |
| --- | --- | --- | --- |
| rif is fun | `com.andrewshu.android.reddit` | [14 patches](docs/rifisfun.md) | [14 patches](docs/rifisfun.md) |
| Sync for Reddit | `com.laurencedawson.reddit_sync` | [18 patches](docs/syncforreddit.md) | [18 patches](docs/syncforreddit.md) |

## Install

Patch a fresh copy of the original APK, in the version listed on the app's page. Follow the guide for [Morphe](docs/install/morphe.md) or [Reseam preview](docs/install/reseam.md).

**Updating?** Keep the app installed, sign the new APK with the same key and reuse your **Spoof client** settings. That preserves your data and Reddit login.

**Coming from ReVanced?** The edbfi patches for it are retired, and [v0.4.0](https://github.com/edbfi/apk-patches/releases/tag/v0.4.0) was the last release with them. To keep your data, [import your signing key in Morphe](docs/install/morphe.md#already-have-a-patched-version).

## Help

[Report a problem or request a patch](https://github.com/edbfi/apk-patches/issues/new/choose). For problems with a Manager or CLI, contact [Morphe](https://github.com/MorpheApp) or [Reseam](https://github.com/Reseam).

To build or change the patches, see [AGENTS.md](AGENTS.md).

## License

[AGPL-3.0-or-later](LICENSE) for original code and artwork. The [REA skill](.rea/reverse-engineer-anything.LICENSE) is MIT-licensed, the Gradle wrapper is Apache-2.0-licensed, and dependencies keep their own licenses.
