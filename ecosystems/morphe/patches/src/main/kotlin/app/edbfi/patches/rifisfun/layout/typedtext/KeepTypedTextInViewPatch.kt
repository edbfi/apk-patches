// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.layout.typedtext

import app.edbfi.behaviour.rifisfun.typedtext.TypedText
import app.edbfi.behaviour.xml.dom.DomNode
import app.edbfi.patches.rifisfun.Catalog
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.shared.catalogPatch
import app.edbfi.patches.shared.withDocuments

@Suppress("unused")
val keepTypedTextInViewPatch =
    catalogPatch(Catalog.TYPEDTEXT) {
        compatibleWith(RIF_IS_FUN)

        execute {
            withDocuments(TypedText.LAYOUTS.map { "res/layout/$it.xml" }) { layouts ->
                TypedText.edit(TypedText.LAYOUTS.zip(layouts.map { DomNode(it.documentElement) }).toMap()).run()
            }
        }
    }
