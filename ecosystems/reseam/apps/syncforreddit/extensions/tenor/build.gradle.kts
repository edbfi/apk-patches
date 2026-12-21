// SPDX-License-Identifier: AGPL-3.0-or-later

dependencies {
    compileOnly(project(":shared:behaviour-tenor-api"))
    // Sync bundles OkHttp, so the extension calls the app's copy.
    compileOnly(libs.okhttp)
    testImplementation(project(":shared:behaviour-tenor-api"))
    // ImageClientTest builds Sync's image client with every part the image client hook adds.
    testImplementation(project(":shared:behaviour-web-previews"))
    testImplementation(project(":apps:syncforreddit:extensions:websitepreviews"))
    testImplementation(project(":apps:syncforreddit:extensions:imageserver"))
    testImplementation(libs.okhttp)
    testImplementation(libs.org.json)
}
