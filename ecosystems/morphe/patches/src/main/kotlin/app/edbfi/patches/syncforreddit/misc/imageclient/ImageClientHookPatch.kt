// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.misc.imageclient

import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.extensionMethod
import app.edbfi.patches.shared.insertOnEveryPath
import app.edbfi.patches.shared.isCallTo
import app.edbfi.patches.shared.smali
import app.edbfi.patches.syncforreddit.misc.extension.EXTENSION
import app.edbfi.patches.syncforreddit.misc.extension.extensionPatch
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Makes the app's image client fail its developer's image server's links on the phone, as the server refuses them (401)
 * and nothing should send it the links people scroll past. Patches add the parts that answer some of these links with
 * [addToImageClient].
 */
internal val imageClientHookPatch =
    patch {
        dependsOn(extensionPatch)

        execute {
            val method = ImageClientFingerprint.matchSingle().method
            val builds = method.instructions.withIndex().filter { it.value.isClientBuild() }
            val build = builds.singleOrNull()?.index ?: throw PatchException("Expected one client build in ${method.name}, found ${builds.size}")
            method.addPart("ImageServer", build, method.getInstruction<FiveRegisterInstruction>(build).registerC).apply()
        }
    }

/**
 * Adds a part to the app's image client: the static `addTo(OkHttpClient.Builder)` of the extension class [className].
 * It runs after the app's own interceptor and before ImageServer, and before website previews whichever is added first:
 * those load pages through the parts after them, and Fix Imgur's part also takes imgur.com/a/ URLs, which may be one.
 */
internal fun addToImageClient(className: String): Edit {
    val after = listOf("WebsitePreviews", "ImageServer").map { extensionMethod("$EXTENSION/$it;", "addTo") }
    val method = ImageClientFingerprint.matchSingle().method
    val next = method.instructions.indexOfFirst { call -> after.any { isCallTo(call.getReference<MethodReference>(), it) } }
    if (next < 0) throw PatchException("${method.name} doesn't add ImageServer")
    return method.addPart(className, next, method.getInstruction<RegisterRangeInstruction>(next).startRegister)
}

/** Both branches of the DNS over HTTPS setting land on `build()`, and then on the first part. */
private fun MutableMethod.addPart(
    className: String,
    index: Int,
    builder: Int,
) = insertOnEveryPath(index, "invoke-static/range { v$builder .. v$builder }, ${extensionMethod("$EXTENSION/$className;", "addTo").smali()}")
