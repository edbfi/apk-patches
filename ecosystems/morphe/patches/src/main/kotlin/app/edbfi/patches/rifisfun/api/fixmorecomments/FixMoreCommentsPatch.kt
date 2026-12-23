// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.api.fixmorecomments

import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.misc.extension.EXTENSION
import app.edbfi.patches.rifisfun.misc.extension.extensionPatch
import app.edbfi.patches.shared.checkNoBranchTo
import app.edbfi.patches.shared.localRegisters
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.addMethod
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableField.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableField

private const val MORE_COMMENTS = "$EXTENSION/MoreComments;"
private const val OBJECT = "Ljava/lang/Object;"
private const val URI = "Landroid/net/Uri;"

@Suppress("unused")
val fixMoreCommentsPatch =
    patch(
        name = "Fix load more comments",
        description = "Fixes \"load more comments\" not loading further comments.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            checkFormPair()
            val loader = MoreCommentsFormFingerprint.matchSingle().originalMethod.definingClass
            val requestLoader = superclass(loader)
            val headers = RequestHeadersFingerprint(requestLoader.type).matchSingle().originalMethod
            val loadCanceled = LoadCanceledFingerprint(superclass(requestLoader.type).type).matchSingle().originalMethod
            val standIn = IsLoadCanceledFingerprint.matchSingle().method
            val parser = MoreCommentsParserFingerprint(loader).matchSingle().method
            if (parser.localRegisters() < 1 || parser.implementation!!.registerCount > 16) throw PatchException("${parser.name}'s registers don't fit the code")
            parser.checkNoBranchTo(0)

            // The loader hands its superclass's constructor the endpoint and the form.
            val constructor = MoreCommentsConstructorFingerprint(loader).matchSingle().method
            val calls = constructor.instructions.withIndex().filter { (_, instruction) ->
                instruction.getReference<MethodReference>()?.let {
                    it.definingClass == requestLoader.type && it.name == "<init>" &&
                        it.parameterTypes.map { type -> type.toString() } == listOf("Landroid/content/Context;", URI, "Ljava/util/List;")
                } == true
            }
            val send = calls.singleOrNull()?.index ?: throw PatchException("Expected one request in $loader's constructor, found ${calls.size}")
            constructor.checkNoBranchTo(send)
            val call = constructor.getInstruction<FiveRegisterInstruction>(send)
            val (self, endpoint, form) = Triple(call.registerC, call.registerE, call.registerF)

            val request = "$loader->edbfiRequest:$OBJECT"
            mutableClassDefBy(loader).apply {
                // First, as it fails if the loader has its own.
                addMethod(
                    headers.name,
                    listOf(AccessFlags.PROTECTED),
                    "V",
                    headers.parameterTypes.map { it.toString() },
                    """
                        iget-object v0, p0, $request
                        invoke-static { v0, p3, p4 }, $MORE_COMMENTS->sending(${OBJECT}Ljava/lang/String;$URI)V
                        invoke-super { p0, p1, p2, p3, p4 }, ${requestLoader.type}->${headers.name}(${headers.parameterTypes.joinToString("")})V
                        return-void
                    """,
                )
                val flags = AccessFlags.PRIVATE.value or AccessFlags.SYNTHETIC.value
                fields.add(ImmutableField(loader, "edbfiRequest", OBJECT, flags, null, null, null).toMutable())
            }
            // The form's register holds the request until the form is needed. Before its superclass's constructor, a
            // constructor can already write a field of its own class, as those of inner classes do.
            constructor.addInstructions(
                send,
                """
                    invoke-static { v$form }, $MORE_COMMENTS->request(Ljava/util/List;)$OBJECT
                    move-result-object v$form
                    iput-object v$form, v$self, $request
                    invoke-static { v$form, v$endpoint }, $MORE_COMMENTS->uri($OBJECT$URI)$URI
                    move-result-object v$endpoint
                    invoke-static { v$form }, $MORE_COMMENTS->form($OBJECT)Ljava/util/List;
                    move-result-object v$form
                """,
            )
            parser.addInstructions(
                0,
                """
                    iget-object v0, p0, $request
                    invoke-static { v0, p0, p1 }, $MORE_COMMENTS->answer($OBJECT${OBJECT}Ljava/io/InputStream;)Ljava/io/InputStream;
                    move-result-object p1
                """,
            )
            standIn.addInstructions(
                0,
                """
                    check-cast p0, ${loadCanceled.definingClass}
                    invoke-virtual { p0 }, ${loadCanceled.definingClass}->${loadCanceled.name}()Z
                    move-result p0
                    return p0
                """,
            )
        }
    }

/** CommentRequest reads the two public fields of rif's R8-renamed AndroidX Pair through a compile-only stub. */
private fun checkFormPair() {
    val pair = classDefByOrNull("Landroidx/core/util/c;") ?: throw PatchException("Missing rif form pair")
    for (name in listOf("a", "b")) {
        val field = pair.instanceFields.singleOrNull { it.name == name }
        if (field?.type != OBJECT || !AccessFlags.PUBLIC.isSet(field.accessFlags)) {
            throw PatchException("Expected public Object $name on rif's form pair")
        }
    }
}

private fun superclass(type: String): ClassDef = classDefByOrNull(type)?.superclass?.let { classDefByOrNull(it) } ?: throw PatchException("No superclass of $type")
