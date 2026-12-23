// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.shared

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.Method

// Injected code names the extension's methods in smali, which no compiler checks: a renamed one would only fail in the
// app. So a patch looks up each one it needs with the rest of its checks, before its first change.

/** The extension's public static method [name] of the class [type], for the app's code to call by its [smali] name. */
internal fun extensionMethod(
    type: String,
    name: String,
): Method = onlyMethod(type, name, AccessFlags.PUBLIC, AccessFlags.STATIC)

/**
 * Fills a stand-in, a static `native` method [name] of the extension's class [type] through which the extension calls
 * the app or reads an option: it becomes [code], with [locals] registers before its parameters.
 */
internal fun fillStandIn(
    type: String,
    name: String,
    locals: Int,
    code: String,
): Edit {
    val standIn = onlyMethod(type, name, AccessFlags.STATIC, AccessFlags.NATIVE)
    val flags = standIn.accessFlags and AccessFlags.NATIVE.value.inv()
    val filled = newMethod(type, name, standIn.parameterTypes.map { it.toString() }, standIn.returnType, flags, locals, code)
    return Edit { filled.putInClass() }
}

/** Fills a stand-in that returns an option's [value], which must hold nothing a smali string escapes. */
internal fun fillStandIn(
    type: String,
    name: String,
    value: String,
): Edit = fillStandIn(type, name, locals = 1, "const-string v0, \"$value\"\nreturn-object v0")

/** The one method of its name, which extension classes don't overload. */
private fun onlyMethod(
    type: String,
    name: String,
    vararg flags: AccessFlags,
): Method {
    val found = classDefByOrNull(type)?.methods?.filter { it.name == name } ?: throw PatchException("The extension added no $type")
    return found.singleOrNull()?.takeIf { it.hasFlags(*flags) }
        ?: throw PatchException("Expected one ${flags.joinToString(" ")} method $name in the extension's $type, found ${found.map { it.smali() }}")
}
