// SPDX-License-Identifier: AGPL-3.0-or-later

dependencies {
    compileOnly(project(":shared:behaviour-web-previews"))
    compileOnly(project(":shared:behaviour-tenor-api"))
    // Sync bundles OkHttp, so the extension calls the app's copy.
    compileOnly(libs.okhttp)
    testImplementation(project(":shared:behaviour-web-previews"))
    testImplementation(project(":shared:behaviour-tenor-api"))
    // Sync's image client as the image client hook builds it, with ImageServer last.
    testImplementation(project(":apps:syncforreddit:extensions:imageserver"))
    testImplementation(libs.okhttp)
}
