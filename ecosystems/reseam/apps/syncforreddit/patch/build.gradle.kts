// SPDX-License-Identifier: AGPL-3.0-or-later

reseamStrings {
    objectName = "app.edbfi.patches.syncforreddit.SyncPatchStrings"
}

dependencies {
    compileOnly(project(":shared:xml:patch"))
    testImplementation(project(":shared:xml:patch"))
    testImplementation(libs.junit)
}

// Patch-time Java from behaviour/patch/, which Morphe's patches compile too. The rif module runs the shared option tests.
for (leaf in listOf("imgur/options", "reddit/oauth", "syncforreddit/media", "syncforreddit/ultra")) {
    the<SourceSetContainer>().named("main") { java.srcDir(rootDir.resolve("../../behaviour/patch/$leaf/src/main/java")) }
}
for (tests in listOf("syncforreddit/ultra/src/test", "xml/dom/src/main", "xml/dom/src/test")) {
    the<SourceSetContainer>().named("test") { java.srcDir(rootDir.resolve("../../behaviour/patch/$tests/java")) }
}
