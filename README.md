<p align="center">
  <img src="assets/apk-patches.svg" alt="apk-patches logo" width="160" height="160">
</p>
<h1 align="center">apk-patches</h1>
<p align="center"><strong>Signed patches for Android apps, for Morphe and Reseam.</strong></p>
<p align="center">
  <a href="https://github.com/edbfi/apk-patches/blob/main/LICENSE">
    <img src="https://img.shields.io/badge/license-AGPL--3.0--or--later-blue?style=flat" alt="License: AGPL-3.0-or-later">
  </a>
  <a href="https://github.com/JetBrains/kotlin" title="Kotlin source">
    <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat&amp;logo=kotlin&amp;logoColor=white" alt="Kotlin">
  </a>
  <a href="https://github.com/MorpheApp/morphe-patcher" title="Morphe Patcher framework source">
    <img src="https://img.shields.io/badge/Morphe-1C1B1F?style=flat" alt="Morphe">
  </a>
  <a href="https://android.googlesource.com/platform/manifest" title="Android Open Source Project source manifest">
    <img src="https://img.shields.io/badge/Android-3DDC84?style=flat&amp;logo=android&amp;logoColor=black" alt="Android">
  </a>
  <a href="https://github.com/edbfi/apk-patches/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/edbfi/apk-patches/ci.yml?branch=main&amp;event=push&amp;label=CI&amp;style=flat" alt="CI"></a>
</p>

Install the [Morphe release](docs/install/morphe.md) or build the [Reseam preview](docs/install/reseam.md) locally.

> [!IMPORTANT]
> **The edbfi patches for ReVanced are retired.** The last bundle is in
> [v0.4.0](https://github.com/edbfi/apk-patches/releases/tag/v0.4.0). Until v1.0.0, the ReVanced Manager feed in
> each release points to that bundle.
> To keep your app data and Reddit login when you switch, follow the [update instructions](#install).
> Earlier bundles remain in [Releases](https://github.com/edbfi/apk-patches/releases), with
> [archived installation instructions](https://github.com/edbfi/apk-patches/blob/v0.4.0/README.md#install).

## Supported apps

| App | Package | Morphe | Reseam preview |
| --- | --- | --- | --- |
| rif is fun | `com.andrewshu.android.reddit` | [12 patches](docs/rifisfun.md) | [12 patches](docs/rifisfun.md) |
| Sync for Reddit | `com.laurencedawson.reddit_sync` | [15 patches](docs/syncforreddit.md) | [15 patches](docs/syncforreddit.md) |

Each link opens the app's page with its patches, options, known issues and app versions. Morphe and Reseam share one
page per app: what both editions have in common comes first, and each edition's own details follow in a section you can
expand.

**Patch the version listed for your edition.** Morphe CLI skips patches on other versions unless you force them, and
Morphe Manager asks you to confirm.

## Install

Use a manager on your phone or a CLI on a computer. Start with the original APK for the version on the app's page.

**Updating an existing installation?** Sign the update with the same APK signing key to keep the app's data.
Reuse your **Spoof client** settings, including the OAuth client ID, redirect URI and User-Agent, to keep your Reddit
login. If you change clients, remove and re-add your accounts as described for
[rif](docs/rifisfun.md#spoof-client) or [Sync](docs/syncforreddit.md#spoof-client).

### Morphe Manager

[Add the source and patch an APK](docs/install/morphe.md#morphe-manager).

#### Already have a patched version?

[Import the original signing key](docs/install/morphe.md#already-have-a-patched-version) before updating.

### Morphe CLI

[Patch an APK with Morphe desktop](docs/install/morphe.md#morphe-cli).

### Reseam preview

[Build a preview and install it with Reseam Manager or the CLI](docs/install/reseam.md).

## Verify a download

[Check the Morphe bundle’s signature and attestation](docs/install/morphe.md#verify-a-download).

## Report a problem

[Open an issue](https://github.com/edbfi/apk-patches/issues/new/choose) with the form that fits:

- **Patching fails**: patching stops, or the patched APK won't install.
- **Bug in a patched app**: the app misbehaves after patching.

Both forms ask which bundle you patched with and need a log; the form says where to find it.

Report problems with the managers, CLIs or their own patches to the upstream project:
[Morphe](https://github.com/MorpheApp) or [Reseam](https://github.com/Reseam).

## Request a patch

Use the [Patch request](https://github.com/edbfi/apk-patches/issues/new?template=3-patch-request.yml) form for a new
app or one already supported. Select the editions you want the patch in.

## Contribute

Build commands, patch rules and commit conventions are in [AGENTS.md](AGENTS.md).

## License

Original code and artwork by edbfi are licensed under the [GNU Affero General Public License](LICENSE),
version 3 or (at your option) any later version (`AGPL-3.0-or-later`).

The vendored [REA skill](.agents/skills/reverse-engineer-anything.LICENSE) remains MIT-licensed. The Gradle
wrapper remains Apache-2.0-licensed, and dependencies retain their respective licenses.
