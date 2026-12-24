// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.features.ultra

import app.edbfi.behaviour.syncforreddit.app.UltraMembers
import app.edbfi.behaviour.syncforreddit.ultra.TranslationCredit
import app.edbfi.patches.shared.addToClass
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.find
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.mutable
import app.edbfi.patches.shared.newMethod
import app.edbfi.patches.shared.only
import app.edbfi.patches.shared.registers
import app.edbfi.patches.shared.replaceBody
import app.edbfi.patches.shared.returnUnless
import app.edbfi.patches.shared.rewriteStrings
import app.edbfi.patches.shared.smali
import app.edbfi.patches.syncforreddit.EXTENSION
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode

private const val ML_KIT = "$EXTENSION/MlKit;"
private const val STRING = "Ljava/lang/String;"
private const val EXCEPTION = "Ljava/lang/Exception;"
private const val CONTENT_VALUES = "[Landroid/content/ContentValues;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"
private const val ON_SUCCESS = "Lcom/google/android/gms/tasks/OnSuccessListener;"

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
internal fun fixMlKit() {
    UltraMembers.ML_KIT_CALLS.forEach { it.find() }
    fillStandIn("$ML_KIT->isLive(Ljava/lang/Object;)Z", UltraMembers.IS_LIVE)
    for (format in UltraMembers.TRANSLATION_FORMATS) {
        format.mutable().rewriteStrings(1, "translation badges") { if (it == TranslationCredit.LINK) TranslationCredit.TEXT else null }
    }
    fixLanguageDetection()
    fixSavedTranslations()
    fixTranslateAll()
    fixExtractText()
}

/**
 * Translate's language detection: its success listener's branch for no detected language shows "Could not detect
 * language", opens the "Translate from" picker and closes the sheet. A failed detection now does the same through the
 * extension, which names the cause and runs that branch once the sheet has settled, on a listener without text, for
 * which the branch skips its own message: Sync only detects a language for text, so its own listeners always have some.
 * The branch does nothing once its sheet is no longer live: dismissed, or recreated by a rotation.
 */
private fun fixLanguageDetection() {
    val detected = UltraMembers.LANGUAGE_DETECTED.mutable()
    val notice = detected.only(
        "notice before the language picker",
        string("Could not detect language"),
        methodCall(smali = "${UltraMembers.TOAST}"),
        opcode(Opcode.CONST_CLASS),
    )
    // The code uses the notice's register, which the picker's class overwrites.
    val register = detected.registers(notice).single()
    if (detected.registers(notice + 2).single() != register) throw PatchException("The language picker reads v$register")
    detected.insert(
        notice,
        """
            iget-object v$register, p0, ${UltraMembers.LANGUAGE_LISTENER_SHEET.smali()}
            invoke-virtual { v$register }, ${UltraMembers.IS_LIVE.smali()}
            move-result v$register
            if-nez v$register, :live
            return-void
            :live
            iget-object v$register, p0, ${UltraMembers.LANGUAGE_LISTENER_TEXT.smali()}
            invoke-virtual { v$register }, Ljava/lang/String;->isEmpty()Z
            move-result v$register
            if-nez v$register, :picker
        """,
        locals = 0,
        "picker" to notice + 2,
    )
    UltraMembers.LANGUAGE_DETECTION_FAILED.mutable().replaceBody(
        """
            iget-object v0, p0, ${UltraMembers.LANGUAGE_DETECTION_FAILED_SHEET.smali()}
            invoke-virtual { v0 }, ${UltraMembers.GET_VIEW.smali()}
            move-result-object v1
            new-instance v2, ${UltraMembers.LANGUAGE_LISTENER.owner}
            const-string v3, ""
            invoke-direct { v2, v0, v3 }, ${UltraMembers.LANGUAGE_LISTENER.smali()}
            invoke-static { v0, v1, v2, p1 }, $ML_KIT->languageDetectionFailed(Ljava/lang/Object;Landroid/view/View;$ON_SUCCESS$EXCEPTION)V
            return-void
        """,
        locals = 4,
    )
}

/**
 * Translate saves a comment's or a post's translation, then closes its sheet. A translation can finish after the sheet
 * was closed or recreated on rotation, when closing it crashed: it is still saved, and only a live sheet is closed.
 */
private fun fixSavedTranslations() = UltraMembers.SAVE_TRANSLATION.forEach {
    val save = it.mutable()
    val close = save.only("close of the sheet at the end", methodCall(smali = "${UltraMembers.DISMISS}"), opcode(Opcode.RETURN_VOID))
    save.insert(
        close,
        """
            invoke-virtual { p0 }, ${UltraMembers.IS_LIVE.smali()}
            move-result v0
            if-eqz v0, :gone
        """,
        locals = 1,
        "gone" to close + 1,
    )
}

/** Makes Translate all's closing message, "Translation complete", say whether it translated anything. */
private fun fixTranslateAll() {
    val finish = UltraMembers.TRANSLATE_NEXT.mutable()
    val notice = finish.only("closing message", string("Translation complete"), methodCall(smali = "${UltraMembers.TOAST}"))
    val register = finish.registers(notice).single()
    // The code replaces the literal, but more than one instruction can't: it goes in after it, then the literal goes, and
    // a branch to the literal lands on the code.
    finish.insert(
        notice + 1,
        """
            iget-object v$register, p0, ${UltraMembers.TRANSLATIONS.smali()}
            invoke-static { v$register }, $ML_KIT->translateAllFinished($CONTENT_VALUES)$STRING
            move-result-object v$register
        """,
    )
    finish.removeInstruction(notice)
}

/**
 * Extract text's sheet loads the image with Glide into a target that only handles success, recognizes its text and
 * shows it, or closes with a message. A result now does nothing once the sheet is no longer live: dismissed, or
 * recreated by a rotation, when closing it crashed. Every close, on a failure or no text found, goes through the
 * extension, which waits until the sheet has settled: an image Glide holds in memory is recognized while the sheet still
 * slides in, when closing it left it spinning.
 */
private fun fixExtractText() {
    val view = UltraMembers.GET_VIEW.smali()
    val close = UltraMembers.CLOSE_ACCESSOR.smali()
    fillStandIn(
        "$ML_KIT->closeSheet(Ljava/lang/Object;$STRING)V",
        locals = 0,
        """
            check-cast p0, ${UltraMembers.DISMISS.owner}
            invoke-static { p1 }, ${UltraMembers.TOAST.smali()}
            invoke-virtual { p0 }, ${UltraMembers.DISMISS.smali()}
            return-void
        """,
    )
    // Glide hands over an image it holds in memory at once, while the sheet makes its view and before its dialog
    // shows, so the sheet only needs a view: it has none once dismissed or recreated by a rotation.
    UltraMembers.RECOGNIZE_TEXT.mutable().returnUnless(0, locals = 1, "invoke-virtual { p0 }, $view")
    // Nothing happens once the sheet is no longer live.
    UltraMembers.TEXT_RECOGNIZED.mutable().returnUnless(
        0,
        locals = 1,
        """
            iget-object v0, p0, ${UltraMembers.TEXT_RECOGNIZED_SHEET.smali()}
            invoke-virtual { v0 }, ${UltraMembers.IS_LIVE.smali()}
        """,
    )
    UltraMembers.CLOSE_EXTRACT_TEXT.mutable().replaceBody(
        """
            invoke-virtual { p0 }, $view
            move-result-object v0
            invoke-static { p0, v0, p1 }, $ML_KIT->closeExtractText(Ljava/lang/Object;Landroid/view/View;$STRING)V
            return-void
        """,
        locals = 1,
    )
    UltraMembers.TEXT_RECOGNITION_FAILED.mutable().replaceBody(
        """
            iget-object v0, p0, ${UltraMembers.TEXT_RECOGNITION_FAILED_SHEET.smali()}
            invoke-static { p1 }, $ML_KIT->textRecognitionFailed($EXCEPTION)$STRING
            move-result-object v1
            invoke-static { v0, v1 }, $close
            return-void
        """,
        locals = 2,
    )
    newMethod(
        UltraMembers.IMAGE_TARGET_SHEET.owner,
        UltraMembers.LOAD_FAILED.find().name,
        listOf(DRAWABLE),
        "V",
        AccessFlags.PUBLIC.value,
        locals = 2,
        """
            iget-object v0, p0, ${UltraMembers.IMAGE_TARGET_SHEET.smali()}
            const-string v1, "Error extracting text"
            invoke-static { v0, v1 }, $close
            return-void
        """,
    ).addToClass()
}
