// SPDX-License-Identifier: AGPL-3.0-or-later

dependencies {
    // Sync bundles OkHttp, so the extension calls the app's copy.
    compileOnly(libs.okhttp)
}
