// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.misc.enableultra

import app.edbfi.behaviour.syncforreddit.ultra.MlKitSheetsCall
import app.edbfi.behaviour.syncforreddit.ultra.TranslationCredit
import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.addToClass
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.isCallTo
import app.edbfi.patches.shared.localRegisters
import app.edbfi.patches.shared.newMethod
import app.edbfi.patches.shared.parameterList
import app.edbfi.patches.shared.prototype
import app.edbfi.patches.shared.rewriteStrings
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.string
import app.edbfi.patches.syncforreddit.SourceStringsFingerprint
import app.edbfi.patches.syncforreddit.misc.extension.EXTENSION
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Field
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

internal const val EXTRACT_TEXT_SOURCE = "ExtractTextAsyncAlertDialogBottomSheet.java"
private const val TRANSLATE_SOURCE = "TranslateAsyncAlertDialogBottomSheet.java"
private const val TRANSLATE_ALL_SOURCE = "TranslateAllAsyncAlertDialogBottomSheet.java"
private const val ML_KIT = "$EXTENSION/MlKit;"

private const val STRING = "Ljava/lang/String;"
private const val EXCEPTION = "Ljava/lang/Exception;"
private const val CONTENT_VALUES = "[Landroid/content/ContentValues;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"

private const val UNDETECTED = "Could not detect language"
private const val DETECTION_FAILED = "Error detecting language"
private const val TRANSLATED_ALL = "Translation complete"
private const val EXTRACTION_FAILED = "Error extracting text"
private const val NO_TEXT = "No text found"

private const val ON_SUCCESS = "Lcom/google/android/gms/tasks/OnSuccessListener;"
private const val FRAGMENT = "Landroidx/fragment/app/Fragment;"

/**
 * Translate and Extract text run Google's ML Kit on the device; detecting a language and recognizing text need Google
 * Play services. These edits keep Sync's own code and fix where it fails without them, or late:
 * - Translations end in plain "Translated by Google": Sync's badge was an image on its server.
 * - A failed language detection names its cause and opens Sync's "Translate from" picker, as Sync does when it
 *   detects no language, instead of ending in "Error detecting language". Neither happens once the sheet is gone.
 * - A translation that finishes after its sheet closed, or was recreated on rotation, is saved without closing the
 *   sheet, which crashed the app.
 * - Translate all ends with "Translation complete" only when it translated something, else with why it didn't.
 * - Extract text names why recognition failed, closes with "Error extracting text" when the image fails to load
 *   instead of spinning, and drops an image or result that arrives after its sheet closed or was recreated on rotation,
 *   which crashed the app. It closes once the sheet has settled, which an image held in memory doesn't wait for.
 * Reseam's `MlKitEdits.kt` makes the same changes: change both.
 */
internal fun mlKitEdits(): List<Edit> {
    checkMlKitApi()
    val isLive = SheetIsLiveFingerprint.matchSingle().originalMethod
    val view = FragmentViewFingerprint.matchSingle().originalMethod
    val fillIsLive = fillStandIn(
        "$ML_KIT->isLive(Ljava/lang/Object;)Z",
        locals = 0,
        """
            check-cast p0, ${isLive.definingClass}
            invoke-virtual { p0 }, ${isLive.smali()}
            move-result p0
            return p0
        """,
    )
    return plainAttribution() + fillIsLive + languageDetectionEdits(isLive, view) + saveTranslationEdits(isLive) +
        translateAllEdit() + extractTextEdits(isLive, view)
}

private fun checkMlKitApi() = MlKitSheetsCall.ALL.forEach { call ->
    val method = classDefByOrNull(call.owner)?.methods?.singleOrNull {
        it.name == call.name && it.prototype == call.prototype
    }
    if (method == null || !AccessFlags.PUBLIC.isSet(method.accessFlags) || AccessFlags.STATIC.isSet(method.accessFlags) != call.isStatic) {
        throw PatchException("Expected $call for the runtime's MlKitSheets")
    }
}

/** Ends a translation with plain "Translated by Google", in TranslationHelper's comment and post formats. */
private fun plainAttribution(): List<Edit> {
    val formats = TranslationAttributionFingerprint.matchAllOrNull().orEmpty().map { it.method }
    if (formats.size != 2) throw PatchException("Expected the comment and post translation formats, found ${formats.size}")
    return formats.map { method ->
        method.rewriteStrings { if (it == TranslationCredit.LINK) TranslationCredit.TEXT else null }.expect(1, "translation badges in ${method.name}")
    }
}

/**
 * Translate's language detection: its success listener's branch for no detected language shows "Could not detect
 * language", opens the "Translate from" picker and closes the sheet. A failed detection now does the same through the
 * extension, which names the cause and runs that branch once the sheet has settled, on a listener without text, for
 * which the branch skips its own message: Sync only detects a language for text, so its own listeners always have some.
 * The branch does nothing once its sheet is no longer live: dismissed, or recreated by a rotation.
 */
private fun languageDetectionEdits(
    isLive: MethodReference,
    view: MethodReference,
): List<Edit> {
    val detected = SourceStringsFingerprint(TRANSLATE_SOURCE, "und", UNDETECTED).matchSingle().method
    val failed = SourceStringsFingerprint(TRANSLATE_SOURCE, DETECTION_FAILED).matchSingle().method
    if (!detected.isInstance(STRING) || !AccessFlags.PUBLIC.isSet(detected.accessFlags) || !failed.isInstance(EXCEPTION)) {
        throw PatchException("Unexpected language detection listeners ${detected.definingClass}->${detected.name}, ${failed.definingClass}->${failed.name}")
    }
    val (notice, register) = toastOf(detected, UNDETECTED)
    val picker = detected.instructions.getOrNull(notice + 2)
    if (picker?.opcode != Opcode.CONST_CLASS || (picker as OneRegisterInstruction).registerA != register) {
        throw PatchException("${detected.definingClass}->${detected.name} doesn't open the language picker after \"$UNDETECTED\"")
    }
    val listener = detected.definingClass
    if (classDefByOrNull(listener)?.interfaces?.contains(ON_SUCCESS) != true) throw PatchException("$listener isn't a $ON_SUCCESS")
    val text = instanceField(listener) { it.type == STRING }
    val sheetField = instanceField(failed.definingClass) { true }
    val sheet = sheetField.type
    val listenerSheet = instanceField(listener) { it.type == sheet }
    requireSheet(sheet, isLive)
    val constructors = classDefByOrNull(listener)!!.methods.filter { it.name == "<init>" && it.parameterList == sheet + STRING }
    val init = constructors.singleOrNull() ?: throw PatchException("$listener has no constructor taking the sheet and the text")
    if (FRAGMENT !in superclasses(sheet)) throw PatchException("$sheet isn't a fragment")

    // `static void edbfiDetectionFailed(sheet, failure)` on the failure listener.
    val helper = newMethod(
        failed.definingClass,
        "edbfiDetectionFailed",
        listOf(sheet, EXCEPTION),
        "V",
        AccessFlags.STATIC.value,
        locals = 3,
        """
            invoke-virtual { p0 }, ${view.smali()}
            move-result-object v0
            new-instance v1, $listener
            const-string v2, ""
            invoke-direct { v1, p0, v2 }, ${init.smali()}
            invoke-static { p0, v0, v1, p1 }, $ML_KIT->languageDetectionFailed(Ljava/lang/Object;Landroid/view/View;$ON_SUCCESS$EXCEPTION)V
            return-void
        """,
    )

    return listOf(
        helper.addToClass(),
        detected.insert(
            notice,
            """
                iget-object v$register, p0, ${listenerSheet.smali()}
                invoke-virtual { v$register }, ${isLive.smali()}
                move-result v$register
                if-nez v$register, :live
                return-void
                :live
                iget-object v$register, p0, ${text.smali()}
                invoke-virtual { v$register }, Ljava/lang/String;->isEmpty()Z
                move-result v$register
                if-nez v$register, :picker
            """,
            locals = 0,
            "picker" to notice + 2,
        ),
        failed.insert(
            0,
            """
                iget-object v0, p0, ${sheetField.smali()}
                invoke-static { v0, p1 }, ${helper.smali()}
                return-void
            """,
            locals = 1,
        ),
    )
}

/**
 * Translate saves a comment's or a post's translation, then closes its sheet. A translation can finish after the sheet
 * was closed or recreated on rotation, when closing it crashed: it is still saved, and only a live sheet is closed.
 */
private fun saveTranslationEdits(isLive: MethodReference): List<Edit> = listOf(
    "body_raw" to "body_processed",
    "selftext_raw" to "selftext_processed",
).map { (raw, processed) ->
    val save = SourceStringsFingerprint(TRANSLATE_SOURCE, raw, processed).matchSingle().method
    requireSheet(save.definingClass, isLive)
    val code = save.instructions
    val close = code.getOrNull(code.size - 2)
    if (AccessFlags.STATIC.isSet(save.accessFlags) || code.last().opcode != Opcode.RETURN_VOID || code.count { it.opcode == Opcode.RETURN_VOID } != 1 ||
        close?.opcode != Opcode.INVOKE_VIRTUAL || (close as FiveRegisterInstruction).registerCount != 1 ||
        close.registerC != save.localRegisters() ||
        close.getReference<MethodReference>()?.let { it.prototype == "()V" && it.definingClass in superclasses(save.definingClass) } != true
    ) {
        throw PatchException("${save.definingClass}->${save.name} doesn't end by closing its sheet")
    }
    save.insert(
        code.lastIndex - 1,
        """
            invoke-virtual { p0 }, ${isLive.smali()}
            move-result v0
            if-eqz v0, :gone
        """,
        locals = 1,
        "gone" to code.lastIndex,
    )
}

/** Makes Translate all's closing message, "Translation complete", say whether it translated anything. */
private fun translateAllEdit(): Edit {
    val finish = SourceStringsFingerprint(TRANSLATE_ALL_SOURCE, TRANSLATED_ALL, "ERROR: (").matchSingle().method
    if (AccessFlags.STATIC.isSet(finish.accessFlags)) throw PatchException("Translate all's ${finish.name} is static")
    val (notice, register) = toastOf(finish, TRANSLATED_ALL)
    val results = instanceField(finish.definingClass) { it.type == CONTENT_VALUES }
    // The code replaces the literal, but more than one instruction can't: it goes in after it, then the literal goes, and
    // a branch to the literal lands on the code.
    val message = finish.insert(
        notice + 1,
        """
            iget-object v$register, p0, ${results.smali()}
            invoke-static { v$register }, $ML_KIT->translateAllFinished($CONTENT_VALUES)$STRING
            move-result-object v$register
        """,
    )
    return Edit {
        message.apply()
        finish.removeInstruction(notice)
    }
}

/**
 * Extract text's sheet loads the image with Glide into a target that only handles success, recognizes its text and
 * shows it, or closes with a message. Each step now does nothing once the sheet is no longer live: dismissed, or
 * recreated by a rotation, when closing it crashed. Every close, on a failure or no text found, goes through the
 * extension once the sheet has settled: an image Glide holds in memory is recognized while the sheet still slides in,
 * when closing it left it spinning.
 */
private fun extractTextEdits(
    isLive: MethodReference,
    view: MethodReference,
): List<Edit> {
    val failed = SourceStringsFingerprint(EXTRACT_TEXT_SOURCE, EXTRACTION_FAILED).matchSingle().method
    val succeeded = SourceStringsFingerprint(EXTRACT_TEXT_SOURCE, NO_TEXT).matchSingle().method
    val recognize = RecognizeBitmapFingerprint.matchSingle().method
    val sheet = recognize.definingClass
    requireSheet(sheet, isLive)
    if (FRAGMENT !in superclasses(sheet)) throw PatchException("$sheet isn't a fragment")
    if (!failed.isInstance(EXCEPTION) || !succeeded.isInstance("Lcom/google/mlkit/vision/text/Text;")) {
        throw PatchException("Unexpected text recognition listeners ${failed.definingClass}->${failed.name}, ${succeeded.definingClass}->${succeeded.name}")
    }
    val failedSheet = instanceField(failed.definingClass) { it.type == sheet }
    val succeededSheet = instanceField(succeeded.definingClass) { it.type == sheet }

    // `close(sheet, message)`: Sync's toast, then dismissing the sheet.
    val code = failed.instructions
    val notice = code.indices.singleOrNull { code[it].string == EXTRACTION_FAILED }
        ?: throw PatchException("Expected one \"$EXTRACTION_FAILED\" in ${failed.definingClass}->${failed.name}")
    val closeCall = code.getOrNull(notice + 1)
    val close = closeCall?.getReference<MethodReference>()
    if (closeCall?.opcode != Opcode.INVOKE_STATIC || (closeCall as FiveRegisterInstruction).registerCount != 2 ||
        closeCall.registerD != (code[notice] as OneRegisterInstruction).registerA || close?.definingClass != sheet ||
        close.prototype != "($sheet$STRING)V"
    ) {
        throw PatchException("${failed.definingClass}->${failed.name} doesn't close the sheet with \"$EXTRACTION_FAILED\"")
    }
    // `close` is the sheet's package-private accessor to its private close, which the extension, in another package,
    // can't call: it calls what that close does, Sync's toast and then the sheet's dismiss, both public.
    val (toast, dismiss) = closeCalls(sheet, close)

    // `close(sheet, "No text found")`: the message is in one register, the sheet in another, and the call returns.
    val found = succeeded.instructions
    val noText = found.indices.singleOrNull { found[it].string == NO_TEXT }
        ?: throw PatchException("Expected one \"$NO_TEXT\" in ${succeeded.definingClass}->${succeeded.name}")
    val noTextCall = found.getOrNull(noText + 1) as? FiveRegisterInstruction
    if (noTextCall == null || found[noText + 1].opcode != Opcode.INVOKE_STATIC || noTextCall.registerCount != 2 ||
        noTextCall.registerD != (found[noText] as OneRegisterInstruction).registerA || noTextCall.registerC == noTextCall.registerD ||
        found[noText + 1].getReference<MethodReference>() != close
    ) {
        throw PatchException("${succeeded.definingClass}->${succeeded.name} doesn't close the sheet with \"$NO_TEXT\"")
    }
    val noTextSheet = noTextCall.registerC
    val noTextMessage = noTextCall.registerD
    // The added code returns, so it may overwrite any other register.
    val noTextView = (0 until (succeeded.implementation?.registerCount ?: 0)).firstOrNull { it != noTextSheet && it != noTextMessage && it < 16 }
        ?: throw PatchException("${succeeded.definingClass}->${succeeded.name} has no register for the sheet's view")

    // The Glide target the sheet loads its image into: the one class it creates that extends Glide's BaseTarget.
    val loadFailed = GlideLoadFailedFingerprint.matchSingle().originalMethod
    val targets = classDefByOrNull(sheet)!!.methods.flatMap { method ->
        (method.implementation?.instructions?.toList() ?: emptyList()).filter { it.opcode == Opcode.NEW_INSTANCE }
            .mapNotNull { it.getReference<TypeReference>()?.type }
    }.distinct().filter { superclasses(it).contains(loadFailed.definingClass) }
    val target = targets.singleOrNull() ?: throw PatchException("Expected one Glide target in $sheet, found $targets")
    val overrides = superclasses(target).takeWhile { it != loadFailed.definingClass }.filter { type ->
        classDefByOrNull(type)?.methods?.any { it.name == loadFailed.name && it.parameterList == DRAWABLE } == true
    }
    if (overrides.isNotEmpty()) throw PatchException("Glide's load failure is already handled in $overrides")
    val targetSheet = instanceField(target) { it.type == sheet }

    return listOf(
        fillStandIn(
            "$ML_KIT->closeSheet(Ljava/lang/Object;$STRING)V",
            locals = 0,
            """
                check-cast p0, ${dismiss.definingClass}
                invoke-static { p1 }, ${toast.smali()}
                invoke-virtual { p0 }, ${dismiss.smali()}
                return-void
            """,
        ),
        // Glide hands over an image it holds in memory at once, while the sheet makes its view and before its dialog
        // shows, so the sheet only needs a view: it has none once dismissed or recreated by a rotation.
        recognize.insert(
            0,
            """
                invoke-virtual { p0 }, ${view.smali()}
                move-result-object v0
                if-nez v0, :original
                return-void
            """,
            locals = 1,
        ),
        // Nothing happens once the sheet is no longer live.
        succeeded.insert(
            0,
            """
                iget-object v0, p0, ${succeededSheet.smali()}
                invoke-virtual { v0 }, ${isLive.smali()}
                move-result v0
                if-nez v0, :original
                return-void
            """,
            locals = 1,
        ),
        succeeded.insert(
            noText + 1,
            """
                invoke-virtual { v$noTextSheet }, ${view.smali()}
                move-result-object v$noTextView
                invoke-static { v$noTextSheet, v$noTextView, v$noTextMessage }, $ML_KIT->closeExtractText(Ljava/lang/Object;Landroid/view/View;$STRING)V
                return-void
            """,
        ),
        failed.insert(
            0,
            """
                iget-object v0, p0, ${failedSheet.smali()}
                invoke-virtual { v0 }, ${isLive.smali()}
                move-result p0
                if-eqz p0, :gone
                invoke-static { p1 }, $ML_KIT->textRecognitionFailed($EXCEPTION)$STRING
                move-result-object p1
                invoke-virtual { v0 }, ${view.smali()}
                move-result-object p0
                invoke-static { v0, p0, p1 }, $ML_KIT->closeExtractText(Ljava/lang/Object;Landroid/view/View;$STRING)V
                :gone
                return-void
            """,
            locals = 1,
        ),
        newMethod(
            target,
            loadFailed.name,
            listOf(DRAWABLE),
            "V",
            AccessFlags.PUBLIC.value,
            locals = 2,
            """
                iget-object v0, p0, ${targetSheet.smali()}
                invoke-virtual { v0 }, ${isLive.smali()}
                move-result v1
                if-eqz v1, :gone
                invoke-virtual { v0 }, ${view.smali()}
                move-result-object v1
                const-string p1, "$EXTRACTION_FAILED"
                invoke-static { v0, v1, p1 }, $ML_KIT->closeExtractText(Ljava/lang/Object;Landroid/view/View;$STRING)V
                :gone
                return-void
            """,
        ).addToClass(),
    )
}

/**
 * The toast and the dismiss that Extract text's [sheet] closes with, through its static accessor [close] to its private
 * close: `close(message)` shows the message with a public static toast, then dismisses the sheet with a public method.
 */
private fun closeCalls(
    sheet: String,
    close: MethodReference,
): Pair<MethodReference, MethodReference> {
    fun body(reference: MethodReference?) = classDefByOrNull(sheet)?.methods?.singleOrNull {
        isCallTo(reference, it)
    }?.implementation?.instructions?.toList().orEmpty()
    fun isPublic(
        reference: MethodReference,
        static: Boolean,
    ): Boolean {
        val owner = classDefByOrNull(reference.definingClass) ?: return false
        val method = owner.methods.singleOrNull { isCallTo(reference, it) } ?: return false
        return AccessFlags.PUBLIC.isSet(owner.accessFlags) && AccessFlags.PUBLIC.isSet(method.accessFlags) && AccessFlags.STATIC.isSet(method.accessFlags) == static
    }
    val accessor = body(close)
    val closeTarget = accessor.firstOrNull()?.takeIf { it.opcode == Opcode.INVOKE_DIRECT && accessor.size == 2 }?.getReference<MethodReference>()
    val code = body(closeTarget)
    val toast = code.getOrNull(0)?.takeIf { it.opcode == Opcode.INVOKE_STATIC }?.getReference<MethodReference>()
    val dismiss = code.getOrNull(1)?.takeIf { it.opcode == Opcode.INVOKE_VIRTUAL }?.getReference<MethodReference>()
    if (closeTarget?.definingClass != sheet || code.size != 3 || code[2].opcode != Opcode.RETURN_VOID ||
        toast == null || toast.prototype != "($STRING)V" || !isPublic(toast, static = true) ||
        dismiss == null || dismiss.prototype != "()V" || !isPublic(dismiss, static = false) ||
        dismiss.definingClass !in superclasses(sheet)
    ) {
        throw PatchException("$sheet doesn't close with a public toast and dismiss through ${close.name}")
    }
    return toast to dismiss
}

/** The `const-string` of [literal] in [method] and its register, which the next instruction passes to a toast. */
private fun toastOf(
    method: MutableMethod,
    literal: String,
): Pair<Int, Int> {
    val code = method.instructions
    val notice = code.indices.singleOrNull { code[it].string == literal }
        ?: throw PatchException("Expected one \"$literal\" in ${method.definingClass}->${method.name}")
    val register = (code[notice] as OneRegisterInstruction).registerA
    val call = code.getOrNull(notice + 1)
    val toast = call?.getReference<MethodReference>()
    if (call?.opcode != Opcode.INVOKE_STATIC || (call as FiveRegisterInstruction).registerCount != 1 || call.registerC != register ||
        toast?.prototype != "($STRING)V"
    ) {
        throw PatchException("${method.definingClass}->${method.name} doesn't show \"$literal\" as expected")
    }
    return notice to register
}

/** The one instance field of [type] that [matches]. */
private fun instanceField(
    type: String,
    matches: (Field) -> Boolean,
): Field {
    val fields = (classDefByOrNull(type)?.fields?.toList() ?: emptyList()).filter { !AccessFlags.STATIC.isSet(it.accessFlags) && matches(it) }
    return fields.singleOrNull() ?: throw PatchException("Expected one such field in $type, found ${fields.size}")
}

/** [type] and its superclasses, nearest first, as far as the app holds them. */
private fun superclasses(type: String): List<String> = generateSequence(type) { classDefByOrNull(it)?.superclass }.toList()

/** Checks that [sheet] is a Sync sheet, whose [isLive] the edits call. */
private fun requireSheet(
    sheet: String,
    isLive: MethodReference,
) {
    if (isLive.definingClass !in superclasses(sheet)) throw PatchException("$sheet doesn't extend ${isLive.definingClass}")
}

/** Whether [this] is an instance method taking a [parameter] and returning void. */
private fun Method.isInstance(parameter: String) = !AccessFlags.STATIC.isSet(accessFlags) && prototype == "($parameter)V"
