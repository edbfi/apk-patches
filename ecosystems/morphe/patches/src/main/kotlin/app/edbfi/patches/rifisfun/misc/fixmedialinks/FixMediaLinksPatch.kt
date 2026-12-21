// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.misc.fixmedialinks

import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.misc.extension.EXTENSION
import app.edbfi.patches.rifisfun.misc.extension.extensionPatch
import app.edbfi.patches.rifisfun.misc.fixslinks.LinkOpenerFingerprint
import app.edbfi.patches.rifisfun.misc.fixslinks.localRegisters
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

/**
 * Unwraps the link at the start of the app's in-app link opener (see Fix /s/ links), before the app classifies it.
 * The app's Reddit video player looks a video up through Reddit's API, which finds no video embedded in a comment, so
 * its cache answers a Reddit video link it holds nothing for with the video's playlists.
 */
@Suppress("unused")
val fixMediaLinksPatch =
    patch(
        name = "Fix media links",
        description = "Opens reddit.com/media links and Reddit's video player links as the image or video they show.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            val opener = LinkOpenerFingerprint.matchSingle().method
            if (opener.localRegisters() < 1) throw PatchException("The in-app link opener has no local register")
            val key = VideoKeyFingerprint.matchSingle().originalMethod
            val lookup = CachedVideoFingerprint(key.definingClass).matchSingle().method
            // The lookup keys the link, reads the cache map, gets the key's entry and returns it, and nothing more: a
            // new start does all that in the extension, which also needs the link the key came from.
            val code = lookup.instructions
            val keyCall = code.getOrNull(0)?.getReference<MethodReference>()
            val mapRead = code.getOrNull(2)?.getReference<FieldReference>()
            val entryGet = code.getOrNull(3)?.getReference<MethodReference>()
            val keysAndGets =
                code.map { it.opcode } == listOf(
                    Opcode.INVOKE_DIRECT,
                    Opcode.MOVE_RESULT_OBJECT,
                    Opcode.IGET_OBJECT,
                    Opcode.INVOKE_VIRTUAL,
                    Opcode.MOVE_RESULT_OBJECT,
                    Opcode.CHECK_CAST,
                    Opcode.RETURN_OBJECT,
                ) &&
                    keyCall?.definingClass == key.definingClass && keyCall.name == key.name &&
                    keyCall.parameterTypes.map { it.toString() } == listOf("Ljava/lang/String;") && keyCall.returnType == "Ljava/lang/String;" &&
                    mapRead?.definingClass == key.definingClass && mapRead.type == "Ljava/util/HashMap;" &&
                    entryGet?.definingClass == "Ljava/util/HashMap;" && entryGet.name == "get" &&
                    entryGet.parameterTypes.map { it.toString() } == listOf("Ljava/lang/Object;") && entryGet.returnType == "Ljava/lang/Object;" &&
                    code[5].getReference<TypeReference>()?.type == REDDIT_VIDEO
            if (!keysAndGets) throw PatchException("The video cache lookup does more than return the link's cached entry")
            // The new start keeps the key in a local, then reuses `this` for the map: p0 and p1 must be v0..v15.
            val registers = lookup.implementation!!.registerCount
            if (registers - 2 < 1 || registers > 16) throw PatchException("The video cache lookup has $registers registers")
            val mapField = "${mapRead!!.definingClass}->${mapRead.name}:${mapRead.type}"
            val keyMethod = "${key.definingClass}->${key.name}(Ljava/lang/String;)Ljava/lang/String;"

            // The URL is p0, which may be above v15.
            opener.addInstructions(
                0,
                """
                    invoke-static/range { p0 .. p0 }, $EXTENSION/MediaLinks;->unwrap(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object v0
                    move-object/from16 p0, v0
                """,
            )
            lookup.addInstructions(
                0,
                """
                    invoke-direct { p0, p1 }, $keyMethod
                    move-result-object v0
                    iget-object p0, p0, $mapField
                    invoke-static { p0, v0, p1 }, $EXTENSION/MediaLinks;->cachedVideo(Ljava/util/HashMap;Ljava/lang/String;Ljava/lang/String;)$REDDIT_VIDEO
                    move-result-object v0
                    return-object v0
                """,
            )
        }
    }
