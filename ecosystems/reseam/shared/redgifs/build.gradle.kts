// SPDX-License-Identifier: AGPL-3.0-or-later

dependencies {
    compileOnly(project(":shared:behaviour-redgifs-api"))
    testImplementation(project(":shared:behaviour-redgifs-api"))
    testImplementation(libs.org.json)
}
