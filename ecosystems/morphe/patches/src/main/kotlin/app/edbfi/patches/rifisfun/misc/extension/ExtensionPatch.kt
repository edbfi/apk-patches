// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.misc.extension

import app.edbfi.patches.rifisfun.OkHttpClientFactoryFingerprint
import app.edbfi.patches.rifisfun.UserAgentFingerprint
import app.edbfi.patches.shared.extensionMethod
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.smali
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle

/** The package of the Java the extension adds to the app, as a type descriptor prefix. */
internal const val EXTENSION = "Lapp/edbfi/extension/rifisfun"

private const val APP = "$EXTENSION/App;"

/** Adds the extension's classes to the app and hands it the app's context. Patches that call into it depend on this one. */
internal val extensionPatch =
    patch {
        // As named in extensions/rifisfun/build.gradle.kts.
        extendWith("extensions/edbfi/rifisfun.mpe")

        execute {
            // The User-Agent method's class fingerprint must be unique too: the class fingerprint resolves to its first match.
            OkHttpClientFactoryFingerprint.matchSingle()
            val userAgent = UserAgentFingerprint.matchSingle().originalMethod
            val edits = listOf(
                ApplicationOnCreateFingerprint.matchSingle().method.insert(0, "invoke-static/range { p0 .. p0 }, ${extensionMethod(APP, "init").smali()}"),
                // Requests the extension sends Reddit itself carry the app's own User-Agent, Spoof client's when applied.
                fillStandIn(
                    APP,
                    "redditUserAgent",
                    locals = 1,
                    """
                        invoke-static { }, ${userAgent.smali()}
                        move-result-object v0
                        return-object v0
                    """,
                ),
            )
            edits.forEach { it.apply() }
        }
    }
