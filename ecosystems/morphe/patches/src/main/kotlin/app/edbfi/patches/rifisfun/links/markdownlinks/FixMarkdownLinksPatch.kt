// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.links.markdownlinks

import app.edbfi.patches.rifisfun.Catalog
import app.edbfi.patches.rifisfun.EXTENSION
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.extensionPatch
import app.edbfi.patches.shared.catalogPatch
import app.edbfi.patches.shared.insert
import app.morphe.patcher.util.matchSingle

@Suppress("unused")
val fixMarkdownLinksPatch =
    catalogPatch(Catalog.MARKDOWNLINKS) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            // The HTML arrives unescaped; fix it before the parser sees it. See MarkdownLinks.
            ParseHtmlFingerprint.matchSingle().method.insert(
                0,
                """
                    invoke-static/range { p0 .. p0 }, $EXTENSION/MarkdownLinks;->fix(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object p0
                """,
            )
        }
    }
