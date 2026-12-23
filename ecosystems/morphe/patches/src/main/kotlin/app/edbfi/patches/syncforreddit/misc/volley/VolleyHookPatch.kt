// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.misc.volley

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

private const val VOLLEY_HOOK = "$EXTENSION/VolleyHook;"

/** Lets the extension answer a Volley request before the app sends it; a null answer sends the app's request. */
internal val volleyHookPatch =
    patch {
        dependsOn(extensionPatch)

        execute {
            val performRequest = PerformRequestFingerprint.matchSingle().method
            // performRequest asks Sync's helper for its client just before it sends: the answers use the same one.
            val getters = performRequest.implementation!!.instructions.filter { it.opcode == Opcode.INVOKE_STATIC }
                .mapNotNull { it.getReference<MethodReference>() }.filter { it.prototype == "()Lokhttp3/OkHttpClient;" }
            val getter = getters.singleOrNull() ?: throw PatchException("Expected one client getter in performRequest, found ${getters.size}")

            val edits = listOf(
                fillStandIn(
                    VOLLEY_HOOK,
                    "client",
                    locals = 1,
                    """
                        invoke-static { }, ${getter.smali()}
                        move-result-object v0
                        return-object v0
                    """,
                ),
                performRequest.insert(
                    0,
                    """
                        invoke-static/range { p1 .. p1 }, ${extensionMethod(VOLLEY_HOOK, "perform").smali()}
                        move-result-object v0
                        if-eqz v0, :original
                        return-object v0
                    """,
                    locals = 1,
                ),
            )
            edits.forEach { it.apply() }
        }
    }
