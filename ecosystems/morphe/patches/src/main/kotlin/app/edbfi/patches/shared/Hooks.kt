// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.shared

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.addInstructionsAtControlFlowLabel
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patcher.util.smali.toInstructions
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.util.MethodUtil

/**
 * A change to the app, checked but not yet made. The patcher keeps a failed patch's changes, so a patch looks up and
 * checks everything it needs, then [apply]s its edits.
 */
internal fun interface Edit {
    fun apply()
}

/**
 * Inserts [code] before the instruction at [index], once checked:
 * - no branch lands on that instruction, as it would skip the code;
 * - the method has the [locals] registers before p0, v0 on, that the code uses as its own;
 * - every register in the code fits the instruction that names it.
 *
 * The code can jump to `:original`, the instruction it goes before, and to [labels], each an instruction's index now.
 * The edit finds its instructions again when applied, so other inserts into the method can go before it.
 */
internal fun MutableMethod.insert(
    index: Int,
    code: String,
    locals: Int = 0,
    vararg labels: Pair<String, Int>,
): Edit {
    checkNoBranchTo(index)
    return insertion(index, code, locals, labels.toMap()) { at, targets -> addInstructions(at, code, *targets) }
}

/** [insert] at an instruction branches may land on: they run the code too. */
internal fun MutableMethod.insertOnEveryPath(
    index: Int,
    code: String,
    locals: Int = 0,
): Edit = insertion(index, code, locals, emptyMap()) { at, targets -> addInstructionsAtControlFlowLabel(at, code, *targets) }

private fun MutableMethod.insertion(
    index: Int,
    code: String,
    locals: Int,
    labels: Map<String, Int>,
    add: (Int, Array<ExternalLabel>) -> Unit,
): Edit {
    val available = localRegisters()
    if (available < locals) throw PatchException("$definingClass->$name has $available local registers, $locals are needed")
    // A result or an exception can only be read right after the call or at the start of the handler.
    if (getInstruction(index).opcode in RESULT_READS) throw PatchException("Instruction $index of $definingClass->$name reads a result")
    val targets = labels + ("original" to index)
    try {
        // Morphe would copy a register out of an instruction's reach to another one, which this doesn't.
        (code + targets.keys.joinToString("") { "\n:$it\nnop" }).toInstructions(this)
    } catch (error: IllegalStateException) {
        throw PatchException("The code for $definingClass->$name doesn't assemble", error)
    }
    val place = getInstruction(index).location
    val places = targets.mapValues { getInstruction(it.value).location }
    return Edit { add(place.index, places.map { (label, target) -> ExternalLabel(label, target.index) }.toTypedArray()) }
}

private val RESULT_READS = setOf(Opcode.MOVE_RESULT, Opcode.MOVE_RESULT_WIDE, Opcode.MOVE_RESULT_OBJECT, Opcode.MOVE_EXCEPTION)

/** Throws if a branch lands on the instruction at [index]. */
internal fun MutableMethod.checkNoBranchTo(index: Int) {
    if (getInstruction<BuilderInstruction>(index).location.labels.isNotEmpty()) throw PatchException("A branch lands on instruction $index of $definingClass->$name")
}

/** A method for the class [type], assembled from [code], with [locals] registers before its parameters. */
internal fun newMethod(
    type: String,
    name: String,
    parameters: List<String>,
    returnType: String,
    accessFlags: Int,
    locals: Int,
    code: String,
): MutableMethod {
    val registers = locals + MethodUtil.getParameterRegisterCount(parameters, AccessFlags.STATIC.isSet(accessFlags))
    val types = parameters.map { ImmutableMethodParameter(it, null, null) }
    return ImmutableMethod(type, name, types, returnType, accessFlags, null, null, MutableMethodImplementation(registers))
        .toMutable().apply { addInstructions(0, code) }
}

/** Adds this [newMethod] to its class, which must not have one of its name and parameters. */
internal fun MutableMethod.addToClass(): Edit {
    val owner = classDefByOrNull(definingClass) ?: throw PatchException("No class $definingClass")
    if (owner.methods.any { it.name == name && it.parameterList == parameterList }) throw PatchException("$definingClass already has $name($parameterList)")
    return Edit { putInClass() }
}

/** Puts this [newMethod] in its class, in place of the one with its signature. */
internal fun MutableMethod.putInClass() = mutableClassDefBy(definingClass).run {
    // The dex writer reads every method; change the direct or virtual set too, in case it was read apart from them.
    for (set in listOf(methods, if (MethodUtil.isDirect(this@putInClass)) directMethods else virtualMethods)) {
        set.remove(this@putInClass)
        set.add(this@putInClass)
    }
}
