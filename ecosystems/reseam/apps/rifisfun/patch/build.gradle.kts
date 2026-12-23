// SPDX-License-Identifier: AGPL-3.0-or-later

reseamStrings {
    objectName = "app.edbfi.patches.rifisfun.RifPatchStrings"
}

tasks.processResources {
    from("src/main/strings/values/strings.xml") {
        into("edbfi/rifisfun")
    }
}

dependencies {
    compileOnly(project(":shared:xml:patch"))
    testImplementation(project(":shared:xml:patch"))
    testImplementation(libs.junit)
}

// Patch-time Java from behaviour/patch/, which Morphe's patches compile too. This module runs the JUnit 4 tests of its
// own leaves and of those the Sync module shares.
for (leaf in listOf("imgur/options", "reddit/oauth", "rifisfun/platinum", "rifisfun/typedtext")) {
    val behaviour = rootDir.resolve("../../behaviour/patch/$leaf")
    the<SourceSetContainer>().named("main") { java.srcDir(behaviour.resolve("src/main/java")) }
    the<SourceSetContainer>().named("test") { java.srcDir(behaviour.resolve("src/test/java")) }
}
// The XML the tests read.
the<SourceSetContainer>().named("test") { for (set in listOf("main", "test")) java.srcDir(rootDir.resolve("../../behaviour/patch/xml/dom/src/$set/java")) }
