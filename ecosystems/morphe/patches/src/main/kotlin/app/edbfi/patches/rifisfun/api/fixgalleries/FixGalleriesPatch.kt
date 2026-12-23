// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.api.fixgalleries

import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.misc.extension.EXTENSION
import app.edbfi.patches.rifisfun.misc.extension.extensionPatch
import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.checkNoBranchTo
import app.edbfi.patches.shared.hasFlags
import app.edbfi.patches.shared.localRegisters
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val GALLERIES = "$EXTENSION/Galleries;"

@Suppress("unused")
val fixGalleriesPatch =
    patch(
        name = "Fix galleries",
        description = "Fixes Reddit galleries and inline Reddit videos failing to load, including gallery images Reddit marks as failed.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            val galleryUrl = GalleryUrlFingerprint(GalleryLoaderFingerprint.matchSingle().originalMethod.definingClass).matchSingle().method
            val galleryParser = GalleryParserFingerprint.matchSingle().method
            val videoUrl = VideoUrlFingerprint.matchSingle().method
            val videoParser = VideoParserFingerprint(videoUrl.definingClass).matchSingle().method
            val thingsUrl = ThingsUrlFingerprint.matchSingle().method
            val thingsParser = ThingsParserFingerprint(thingsUrl.definingClass).matchSingle().method

            val edits = listOf(
                galleryUrl.requestPage(),
                videoUrl.requestPage(),
                thingsUrl.requestPage(),
                galleryParser.readPage("galleryListing", readRequestUri(galleryParser.definingClass)),
                videoParser.readPage("listing", readRequestUri(videoParser.definingClass)),
                thingsParser.readPage("listing", readLoaderUri(thingsParser.definingClass)),
            )

            edits.forEach { it.apply() }
        }
    }

/** Makes the method that builds a request's URI build the one of the post's page. */
private fun MutableMethod.requestPage(): Edit {
    val builds = instructions.withIndex().filter { (_, instruction) ->
        instruction.getReference<MethodReference>()?.let { it.definingClass == "Landroid/net/Uri\$Builder;" && it.name == "build" } == true
    }
    val result = (builds.singleOrNull() ?: throw PatchException("Expected one URI built in $definingClass->$name, found ${builds.size}")).index + 1
    if (getInstruction<Instruction>(result).opcode != Opcode.MOVE_RESULT_OBJECT) throw PatchException("$definingClass->$name keeps no URI")
    val uri = getInstruction<OneRegisterInstruction>(result).registerA
    checkNoBranchTo(result + 1)
    return Edit(1) {
        addInstructions(
            result + 1,
            """
                invoke-static/range { v$uri .. v$uri }, $GALLERIES->pageUri($URI)$URI
                move-result-object v$uri
            """,
        )
    }
}

/** Hands the parser what the extension's [listing] makes of the reply. [readUri] puts the request's URI in v0. */
private fun MutableMethod.readPage(
    listing: String,
    readUri: String,
): Edit {
    if (localRegisters() < 1 || implementation!!.registerCount > 16) throw PatchException("$definingClass->$name's registers don't fit the code")
    checkNoBranchTo(0)
    return Edit(1) {
        addInstructions(
            0,
            """
                $readUri
                invoke-static { p1, v0 }, $GALLERIES->$listing(Ljava/io/InputStream;$URI)Ljava/io/InputStream;
                move-result-object p1
            """,
        )
    }
}

/** Reads a request task's URI with the one protected final getter of a Uri it inherits from rif's request engine. */
private fun readRequestUri(task: String): String {
    val getters = generateSequence(classDefByOrNull(task)) { type -> type.superclass?.let { classDefByOrNull(it) } }
        .flatMap { it.methods }
        .filter { it.hasFlags(AccessFlags.PROTECTED, AccessFlags.FINAL) && it.parameterTypes.isEmpty() && it.returnType == URI }
        .toList()
    val getter = getters.singleOrNull() ?: throw PatchException("Expected one request URI getter in $task, found ${getters.size}")
    return """
        invoke-virtual { p0 }, ${getter.definingClass}->${getter.name}()$URI
        move-result-object v0
    """
}

/** Reads the request URI from its field in the class [loader] extends. */
private fun readLoaderUri(loader: String): String {
    val requestLoader = classDefByOrNull(loader)?.superclass?.let { classDefByOrNull(it) } ?: throw PatchException("No superclass of $loader")
    val fields = requestLoader.instanceFields.filter { it.type == URI }
    val field = fields.singleOrNull() ?: throw PatchException("Expected one request URI in ${requestLoader.type}, found ${fields.size}")
    return "iget-object v0, p0, ${requestLoader.type}->${field.name}:$URI"
}
