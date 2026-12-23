// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.misc.fiximgur

import app.edbfi.behaviour.imgur.options.ImgurOptions
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.misc.extension.EXTENSION
import app.edbfi.patches.rifisfun.misc.extension.extensionPatch
import app.edbfi.patches.shared.addToClass
import app.edbfi.patches.shared.extensionMethod
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.isCallTo
import app.edbfi.patches.shared.newMethod
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.string
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val IMGUR = "$EXTENSION/Imgur;"

@Suppress("unused")
val fixImgurPatch =
    patch(
        name = "Fix Imgur",
        description = "Fixes Imgur albums and album thumbnails failing to load, and links with a title in them.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        val clientId by stringOption(
            key = "Imgur client ID",
            default = ImgurOptions.RIF_DEFAULT_CLIENT_ID,
            description = "The Imgur API client ID to load albums with. The default is the app's own.",
            required = true,
        ) { ImgurOptions.clientIdProblem(it) == null }

        execute {
            // The album viewer: a task of the request engine, which sends to the proxy URL it was built with. A new
            // background method in the task skips the send and parses the extension's answer instead.
            val send = SendFingerprint.matchSingle().originalMethod
            val engine = send.definingClass
            val parser = AlbumParserFingerprint.matchSingle().originalMethod
            val task = parser.definingClass
            val proxyUrl = ProxyAlbumUrlFingerprint.matchSingle().originalMethod
            // The task is an inner class of the viewer's model, which builds the proxy URL. This relies on R8 keeping
            // the `Outer$Inner` form of inner class names, an obfuscation detail: should that change, this fails here.
            if (!task.startsWith(proxyUrl.definingClass.removeSuffix(";") + "$")) {
                throw PatchException("The album parser $task isn't in the class of the proxy URL, ${proxyUrl.definingClass}")
            }
            if (!extendsClass(task, engine)) throw PatchException("$task doesn't extend the request engine $engine")
            val background = BackgroundFingerprint(engine, send.name).matchSingle().originalMethod
            val requestUri = RequestUriFingerprint(engine).matchSingle().originalMethod
            val engineParser = EngineParserFingerprint(engine).matchSingle().originalMethod

            // The thumbnail loader's cover lookups take the link in p1 and return the thumbnail URL.
            val cover = extensionMethod(IMGUR, "cover").smali()
            val covers = coverMethods().map { method ->
                method.insert(
                    0,
                    """
                        invoke-static/range { p1 .. p1 }, $cover
                        move-result-object v0
                        return-object v0
                    """,
                    locals = 1,
                )
            }
            val edits = covers + albumBackground(task, background.name, requestUri, engineParser).addToClass() +
                fillStandIn(IMGUR, "clientId", ImgurOptions.clientId(clientId!!))

            edits.forEach { it.apply() }
        }
    }

/** Whether [type] is [ancestor] or extends it. */
private fun extendsClass(
    type: String,
    ancestor: String,
): Boolean {
    var current: String? = type
    while (current != null) {
        if (current == ancestor) return true
        current = classDefByOrNull(current)?.superclass
    }
    return false
}

/**
 * The album and gallery cover lookups, which must be the only two matches of [CoverFingerprint], in one class, and only
 * one of them for galleries.
 */
private fun coverMethods(): List<MutableMethod> {
    val found = CoverFingerprint.matchAllOrNull().orEmpty()
    val gallery = found.filter { match -> match.originalMethod.implementation?.instructions?.any { it.string == "gallery" } == true }
    if (found.size != 2 || gallery.size != 1 || found.map { it.originalMethod.definingClass }.distinct().size != 1) {
        throw PatchException("Expected the album and gallery cover lookups in one class, found ${found.map { "${it.originalMethod.definingClass}->${it.originalMethod.name}" }}")
    }
    return found.map { it.method }
}

/**
 * The album task's background method: the album from the extension, parsed by the task's own parser, or null, which
 * the viewer shows as a failed load. A parser exception becomes null too, as in the engine's send method.
 */
private fun albumBackground(
    task: String,
    name: String,
    requestUri: MethodReference,
    parser: MethodReference,
): MutableMethod {
    val method = newMethod(
        task,
        name,
        listOf("[Ljava/lang/Void;"),
        "Ljava/lang/Object;",
        AccessFlags.PROTECTED.value or AccessFlags.VARARGS.value,
        locals = 1,
        """
            invoke-virtual { p0 }, ${requestUri.smali()}
            move-result-object v0
            invoke-static { v0 }, ${extensionMethod(IMGUR, "album").smali()}
            move-result-object v0
            if-eqz v0, :failed
            invoke-virtual { p0, v0 }, ${parser.smali()}
            move-result-object v0
            return-object v0
            :failed
            const/4 v0, 0x0
            return-object v0
            move-exception v0
            invoke-static { v0 }, ${extensionMethod(IMGUR, "parseFailed").smali()}
            goto :failed
        """,
    )
    // Catch what the parser throws: from its call up to the return after its result, handled by the move-exception.
    // Match its whole signature: R8 may give the URL getter, called first on the same class, the same short name.
    val instructions = method.instructions.toList()
    val parse = instructions.indexOfFirst { isCallTo(it.getReference<MethodReference>(), parser) }
    val handler = instructions.indexOfFirst { it.opcode == Opcode.MOVE_EXCEPTION }
    if (parse < 0 || instructions[parse + 1].opcode != Opcode.MOVE_RESULT_OBJECT || handler <= parse) {
        throw PatchException("The album task's background method didn't assemble as expected")
    }
    val implementation = method.implementation!!
    implementation.addCatch(
        "Ljava/lang/Exception;",
        implementation.newLabelForIndex(parse),
        implementation.newLabelForIndex(parse + 2),
        implementation.newLabelForIndex(handler),
    )
    return method
}
