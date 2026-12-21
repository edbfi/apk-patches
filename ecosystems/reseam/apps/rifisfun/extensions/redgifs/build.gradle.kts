// SPDX-License-Identifier: AGPL-3.0-or-later

dependencies {
    compileOnly(project(":shared:behaviour-redgifs-api"))
    compileOnly(project(":shared:redgifs"))
    testImplementation(project(":shared:behaviour-redgifs-api"))
    testImplementation(project(":shared:redgifs"))
    testImplementation(libs.org.json)
}
