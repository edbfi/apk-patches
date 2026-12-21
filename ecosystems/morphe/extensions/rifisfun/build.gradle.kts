// SPDX-License-Identifier: AGPL-3.0-or-later
extensions.configure<com.android.build.api.dsl.ApplicationExtension> {
    // rif is fun's own minSdk.
    defaultConfig.minSdk = 21
    // Lets unit tests reach code that logs with android.util.Log.
    testOptions.unitTests.isReturnDefaultValues = true
    // Shared behaviour, compiled in from behaviour/ with its tests; lint checks it against this app's minSdk.
    for (leaf in listOf("reddit/api", "reddit/media", "reddit/links", "imgur/api", "redgifs/api")) {
        val behaviour = rootDir.resolve("../../behaviour/app/$leaf")
        sourceSets.getByName("main").java.srcDir(behaviour.resolve("src/main/java"))
        sourceSets.getByName("test").java.srcDir(behaviour.resolve("src/test/java"))
    }
}

// Keep the Java extension's DEX free of Kotlin, as Sync's does: kotlin-stdlib stays on the compile, test and Android
// lint classpaths only. Extension code must not use kotlin.*: rif ships no Kotlin.
extensions.configure<com.android.build.api.variant.ApplicationAndroidComponentsExtension> {
    onVariants { variant ->
        variant.runtimeConfiguration.exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
    }
}

dependencies {
    compileOnly(project(":extensions:rifisfun:stub"))
    // Lets tests load extension classes that implement the app's types; they never call the stubs.
    testImplementation(project(":extensions:rifisfun:stub"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

extension {
    // Not the plugin's default, extensions/rifisfun.mpe: another bundle could have a file there, and bundles loaded
    // together share one class loader. ExtensionPatch.kt reads it from this path.
    name = "extensions/edbfi/rifisfun.mpe"
}
