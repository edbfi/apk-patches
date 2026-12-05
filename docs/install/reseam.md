# Reseam preview

Start with the original APK for the version on the [app’s page](../../README.md#supported-apps).
If you are updating, follow the [instructions for keeping your data and Reddit login](../../README.md#install).

Use [Reseam Manager 1.5.3](https://github.com/Reseam/manager/releases/tag/v1.5.3) or later. To build a local preview,
put the [Reseam 1.4.0 CLI](https://github.com/Reseam/reseam/releases/tag/v1.4.0) on your `PATH` as `reseam`.
The CLI needs Java 17 or newer. On arm64 Linux, use the x64 JVM and wrapper described in [AGENTS.md](../../AGENTS.md#reseam-ecosystemsreseam).

For a local preview, generate your own test signer and use its public key in Manager or the CLI.
`just reseam-check` verifies this flow with a temporary key. To keep a test bundle for manual use, run:

```sh
just reseam-build
mkdir -p tmp/reseam-preview
reseam bundle keygen --out tmp/reseam-preview/bundle.key
reseam bundle pubkey --key tmp/reseam-preview/bundle.key > tmp/reseam-preview/bundle.pub
reseam bundle sign --key tmp/reseam-preview/bundle.key \
  --out tmp/reseam-preview/edbfi-patches.reseam ecosystems/reseam/build/reseam/unsigned/edbfi-patches.reseam
```

For Manager, copy the signed `edbfi-patches.reseam` to your phone. Open **Settings → Patch sources → Add patch source**
and pick the file. Compare **Signed by** with the first 16 characters of `tmp/reseam-preview/bundle.pub`, then add the
source. Tap **Pick an APK** and select the original APK.

Once the [latest release](https://github.com/edbfi/apk-patches/releases/latest) includes `patches.json`, you can add
`https://github.com/edbfi/apk-patches/releases/latest/download/patches.json` in the same menu and check the signer
against `keys/reseam-signing.pub` in that release's tag.

For the CLI, pass the full bundle public key:

```sh
reseam patch app.apk --bundle tmp/reseam-preview/edbfi-patches.reseam \
  --trust "$(cat tmp/reseam-preview/bundle.pub)" --output patched.apk
```

Reseam Manager for Android, and the Sync and rif APKs it and the CLI produce, require Android 7.0 or later. Reseam
builds the code it adds to those APKs for Android 7.0 and signs them with APK Signature Scheme v2 only.

Reseam adds crash reporting to patched apps. On the device, Reseam Manager receives reports from the apps it patched.
Open the app's page in Manager, open **Crash reports**, select a crash, and use the copy icon or **Share report**.

To update an existing ECDSA P-256 installation, put its original key and certificate in a
password-protected PKCS#12 (`.p12`) file with a single private-key entry.
In Manager, use **Settings → Signing key → Import**. With the CLI, add
`--keystore signing.p12` to the command above and set `RESEAM_KEYSTORE_PASSWORD` to the
file's password.

If your app was signed by ReVanced Manager, use the [Morphe Manager migration steps](morphe.md#already-have-a-patched-version)
to keep its data. Morphe Manager imports the exported BKS key directly. Reseam accepts only ECDSA P-256 keys.

If you already have the original RSA key and certificate in a PKCS#12 file, you can use Android SDK Build Tools
to sign Reseam's output. Replace `original-alias` with that key's alias.

```sh
apksigner sign --ks original.p12 --ks-key-alias original-alias --out update.apk patched.apk
```

To get the installed APK, run `adb shell pm path PACKAGE` with the app's package from [Supported apps](../../README.md#supported-apps). Copy the
path ending in `base.apk`, omit the `package:` prefix, and run `adb pull PATH installed.apk`. Compare the signer
certificate SHA-256 digests before updating. For the ECDSA CLI example, use `patched.apk` in the first command.

```sh
apksigner verify --min-sdk-version 24 --verbose --print-certs update.apk
apksigner verify --min-sdk-version 24 --verbose --print-certs installed.apk
```
