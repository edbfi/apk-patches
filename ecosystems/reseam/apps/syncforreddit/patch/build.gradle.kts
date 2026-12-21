// SPDX-License-Identifier: AGPL-3.0-or-later

reseamStrings {
    objectName = "app.edbfi.patches.syncforreddit.SyncPatchStrings"
}

dependencies {
    add("reseamExtensions", project(":shared:imgur"))
    add("reseamExtensions", project(":shared:runtime-net-http"))
    add("reseamExtensions", project(":shared:runtime-reddit-api"))
    add("reseamExtensions", project(":shared:runtime-reddit-media"))
    add("reseamExtensions", project(":shared:runtime-redgifs-api"))
    add("reseamExtensions", project(":shared:runtime-syncforreddit-mlkit"))
    add("reseamExtensions", project(":shared:behaviour-reddit-links"))
    add("reseamExtensions", project(":shared:behaviour-reddit-api"))
    add("reseamExtensions", project(":shared:behaviour-reddit-media"))
    add("reseamExtensions", project(":shared:behaviour-imgur-api"))
    add("reseamExtensions", project(":shared:behaviour-redgifs-api"))
    add("reseamExtensions", project(":shared:behaviour-tenor-api"))
    add("reseamExtensions", project(":shared:behaviour-web-previews"))
    add("reseamExtensions", project(":shared:behaviour-mlkit-messages"))
}

// Patch-time Java from behaviour/patch/, which Morphe's patches compile too. The rif module runs its tests.
for (leaf in listOf("reddit/oauth", "imgur/options")) {
    the<SourceSetContainer>().named("main") { java.srcDir(rootDir.resolve("../../behaviour/patch/$leaf/src/main/java")) }
}
