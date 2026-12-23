// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.layout.keeptypedtextinview

import app.edbfi.behaviour.rifisfun.typedtext.TypedText
import app.edbfi.behaviour.xml.dom.DomNode
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.Document

@Suppress("unused")
val keepTypedTextInViewPatch =
    patch(
        name = "Keep typed text in view",
        description = "Keeps the line being typed in view when writing a long reply.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)

        execute {
            val documents = mutableMapOf<String, Document>()
            try {
                TypedText.LAYOUTS.associateWithTo(documents) { document("res/layout/$it.xml") }
                TypedText.edit(documents.mapValues { DomNode(it.value.documentElement) }).run()
            } finally {
                documents.values.forEach { it.close() }
            }
        }
    }
