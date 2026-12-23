// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.misc.extension

import app.edbfi.patches.shared.Edit
import app.edbfi.patches.shared.extensionMethod
import app.edbfi.patches.shared.returnEarlyEdit
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getMutableMethod

/** The package of the Java the extension adds to the app, as a type descriptor prefix. */
internal const val EXTENSION = "Lapp/edbfi/extension/syncforreddit"

/** Adds the extension's classes to the app. Patches that call into it depend on this one. */
internal val extensionPatch =
    patch {
        // As named in extensions/syncforreddit/build.gradle.kts.
        extendWith("extensions/edbfi/syncforreddit.mpe")
    }

/**
 * Makes the extension class's `isEnabled()`, false as built, return true once applied. Look it up with the rest of a
 * patch's checks, before its first change.
 */
internal fun extensionSwitch(className: String): Edit = extensionMethod("$EXTENSION/$className;", "isEnabled").getMutableMethod().returnEarlyEdit(true)

/** Turns the extension class on, for a patch whose only change this is or whose other changes are already made. */
internal fun enableInExtension(className: String) = extensionSwitch(className).apply()
