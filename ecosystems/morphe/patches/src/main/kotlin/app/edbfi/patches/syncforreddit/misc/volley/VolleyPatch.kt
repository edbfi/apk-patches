// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.misc.volley

import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.extensionMethod
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.prototype
import app.edbfi.patches.shared.smali
import app.edbfi.patches.syncforreddit.misc.extension.EXTENSION
import app.edbfi.patches.syncforreddit.misc.extension.extensionPatch
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Gives the extension the client Volley sends Sync's requests with, for the patches whose code sends its own. */
internal val volleyPatch =
    patch {
        dependsOn(extensionPatch)

        execute {
            // performRequest asks Sync's helper for its client just before it sends.
            val performRequest = PerformRequestFingerprint.matchSingle().originalMethod
            val getters = performRequest.implementation!!.instructions.filter { it.opcode == Opcode.INVOKE_STATIC }
                .mapNotNull { it.getReference<MethodReference>() }.filter { it.prototype == "()Lokhttp3/OkHttpClient;" }
            val getter = getters.singleOrNull() ?: throw PatchException("Expected one client getter in performRequest, found ${getters.size}")

            fillStandIn(
                "$EXTENSION/Volley;",
                "client",
                locals = 1,
                """
                    invoke-static { }, ${getter.smali()}
                    move-result-object v0
                    return-object v0
                """,
            ).apply()
        }
    }

/**
 * Lets the static `answer(Request)` of the extension class [className] answer the Volley requests it owns before the
 * app sends them, failures included. It returns null for every other request, which goes on as before.
 */
internal fun answerRequests(className: String): Edit {
    val answer = extensionMethod("$EXTENSION/$className;", "answer")
    return PerformRequestFingerprint.matchSingle().method.insert(
        0,
        """
            invoke-static/range { p1 .. p1 }, ${answer.smali()}
            move-result-object v0
            if-eqz v0, :original
            return-object v0
        """,
        locals = 1,
    )
}
