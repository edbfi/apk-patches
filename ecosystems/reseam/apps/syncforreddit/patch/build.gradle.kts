// SPDX-License-Identifier: AGPL-3.0-or-later

reseamStrings {
    objectName = "app.edbfi.patches.syncforreddit.SyncPatchStrings"
}

// Patch-time Java from behaviour/patch/, which Morphe's patches compile too. The rif module runs the shared option tests.
for (leaf in listOf("reddit/oauth", "imgur/options", "syncforreddit/media")) {
    the<SourceSetContainer>().named("main") { java.srcDir(rootDir.resolve("../../behaviour/patch/$leaf/src/main/java")) }
}
