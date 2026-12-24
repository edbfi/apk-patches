// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.layout.hidegfycatpreviews

import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.insertOnEveryPath
import app.edbfi.patches.shared.one
import app.edbfi.patches.shared.parameterList
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.string
import app.edbfi.patches.syncforreddit.SYNC_FOR_REDDIT
import app.edbfi.patches.syncforreddit.misc.extension.EXTENSION
import app.edbfi.patches.syncforreddit.misc.extension.extensionPatch
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val GFYCAT = "$EXTENSION/Gfycat;"
private const val STRING = "Ljava/lang/String;"

@Suppress("unused")
val hideGfycatPreviewsPatch =
    patch(
        name = "Hide Gfycat link previews",
        description = "Hides the blank previews of Gfycat links in comments and posts. Gfycat shut down in 2023.",
        default = true,
    ) {
        compatibleWith(SYNC_FOR_REDDIT)
        dependsOn(extensionPatch)

        execute {
            // The app's own rule for a Gfycat link is what sends one to Gfycat's dead hosts, so it is the patch's rule.
            val isGfycat = IsGfycatFingerprint.matchSingle().originalMethod
            val edits =
                listOf(
                    fillStandIn(
                        "$GFYCAT->isGfycat($STRING)Z",
                        locals = 0,
                        """
                            invoke-static { p0 }, ${isGfycat.smali()}
                            move-result p0
                            return p0
                        """,
                    ),
                    commentPreviewEdit(isGfycat),
                    postMediaEdit(isGfycat),
                )
            edits.forEach { it.apply() }
        }
    }

/** Skips the preview the app adds after a Gfycat link in comments and posts, loaded from its dead image server. */
private fun commentPreviewEdit(isGfycat: MethodReference): Edit {
    val method = LinkPreviewFingerprint(isGfycat).matchSingle().method
    val code = method.instructions
    // The last test before the preview: link.contains("tenor.com") turns it on. Then `if-eqz preview, :skip`.
    val tenor = code.indices.filter { code[it].string == "tenor.com" }.one("\"tenor.com\" literal in ${method.name}")
    val contains = code.getOrNull(tenor + 1)
    val containsReference = contains?.getReference<MethodReference>()
    if (contains?.opcode != Opcode.INVOKE_VIRTUAL || containsReference?.name != "contains" || containsReference.definingClass != STRING) {
        throw PatchException("The \"tenor.com\" literal isn't tested with String.contains in ${method.name}")
    }
    val link = (contains as FiveRegisterInstruction).registerC
    val tenorRead = code.getOrNull(tenor + 2)
    if (tenorRead?.opcode != Opcode.MOVE_RESULT) throw PatchException("The \"tenor.com\" test's result isn't read in ${method.name}")
    val tenorResult = (tenorRead as OneRegisterInstruction).registerA
    val decision = (tenor + 3 until code.size).firstOrNull {
        code[it].opcode == Opcode.IF_EQZ && (code[it] as OneRegisterInstruction).registerA != tenorResult
    } ?: throw PatchException("No preview decision follows the \"tenor.com\" test in ${method.name}")
    val preview = (code[decision] as OneRegisterInstruction).registerA
    // The preview: new nb.d(link, index), built right after the decision.
    val builds = (decision + 1 until minOf(decision + 9, code.size)).any {
        val reference = code[it].getReference<MethodReference>()
        code[it].opcode == Opcode.INVOKE_DIRECT && reference?.name == "<init>" && reference.parameterList == "${STRING}Ljava/lang/Integer;"
    }
    if (!builds) throw PatchException("The preview decision in ${method.name} doesn't build a preview")

    // Every branch to the decision has to ask too.
    return method.insertOnEveryPath(
        decision,
        """
            invoke-static { v$link, v$preview }, $GFYCAT->showsPreview(${STRING}Z)Z
            move-result v$preview
        """,
    )
}

/**
 * Parses a Gfycat link post as a plain link (3), as the app parses any other link: with Reddit's own preview it gets
 * type 9 and shows that, without one it shows the link. As a video (4) it would show a dead poster or the link as its
 * image, and Enhanced autoplay would ask the image server for it.
 */
private fun postMediaEdit(isGfycat: MethodReference): Edit = PostMediaFingerprint(isGfycat).matchSingle().method.insert(
    0,
    // The JSON, then its type.
    """
        invoke-static/range { p0 .. p1 }, $GFYCAT->parsedType(Lorg/json/JSONObject;I)I
        move-result p1
    """,
)
