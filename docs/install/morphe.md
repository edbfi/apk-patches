# Install with Morphe

Start with the original APK for the version on the [app’s page](../../README.md#supported-apps).
If you are updating, follow the [instructions for keeping your data and Reddit login](../../README.md#install).

## Morphe Manager

1. Open **Sources**, tap **+**, paste this URL and tap **Add**:

   ```text
   https://github.com/edbfi/apk-patches
   ```

2. If another tool patched the app on your phone, [give Morphe Manager that tool's key](#already-have-a-patched-version)
   first.
3. Pick the app's APK and patch. Morphe Manager's own **Morphe Patches** has no patches for these apps, so there is
   nothing to untick.

### Already have a patched version?

Android installs an update only if it is signed with the same key as the app on your phone. Otherwise you must
uninstall the app first, which erases its data. Morphe Manager signs with its own key, so give it the key of the tool
that patched your app before you patch.

To migrate from ReVanced Manager:

1. In ReVanced Manager, open **Settings → Import & export**. Under **Keystore**, note the alias and password, then tap
   **Export**.
2. In Morphe Manager, open **Settings → Signing key**, tap **Import**, pick the exported file and enter the alias and
   password if prompted. Keep the original export as a backup.

If another tool patched it, import that tool's key in Morphe Manager. To set custom **Spoof client** options, enable
**Settings → Expert mode** and configure **Spoof client** on the patch selection screen before patching.

## Morphe CLI

Download `morphe-desktop-<version>-all.jar` from
[Morphe desktop's releases](https://github.com/MorpheApp/morphe-desktop/releases) and replace `VERSION` with the
version in the downloaded filename.

```sh
java -jar morphe-desktop-VERSION-all.jar patch -p https://github.com/edbfi/apk-patches app.apk
```

- For an update, pass the original APK keystore with `--keystore`, `--keystore-entry-alias` and its matching
  password options. Run `patch --help` for option syntax.
- It downloads the latest bundle and checks its signature, as Morphe Manager does.
- It also takes a downloaded file, `-p patches-X.Y.Z.mpp`, but doesn't check a file's signature.
  [Verify it](#verify-a-download) first.
- It signs patched APKs with signature scheme v2 only, so they install on Android 7.0 or later.

## Verify a download

The Morphe bundle is signed with the [public key](../../keys/release-signing.asc), fingerprint
`7B40 A51F C15C 376F 09D1  6979 893C 92F2 3E64 7FC8`.

Morphe Manager and the CLI remember the signer of downloaded bundles. For v0.4.0, Manager's **Signed by** reads
`bb0f 2749 5a09 70ea`. When upgrading to v0.5.0, re-add the source in Manager and verify the new signer
`655a fbc8 7122 68b2`.

Morphe CLI 2.2.0 refuses the changed signer. To update its pin, locate `patches/edbfi-apk-patches/` under the
data root printed by the CLI. Replace its `signing.key` with a copy of `keys/morphe-signing.pub` from the v0.5.0
tag. Retry the original command. The CLI will verify the downloaded bundle against the new key.

To check a downloaded bundle yourself, download it and its `.asc` from a
[release](https://github.com/edbfi/apk-patches/releases), and the [public key](../../keys/release-signing.asc), then:

```sh
gpg --import release-signing.asc
gpg --verify patches-X.Y.Z.mpp.asc patches-X.Y.Z.mpp
gh attestation verify patches-X.Y.Z.mpp --repo edbfi/apk-patches
```

The last command needs the [GitHub CLI](https://cli.github.com).
