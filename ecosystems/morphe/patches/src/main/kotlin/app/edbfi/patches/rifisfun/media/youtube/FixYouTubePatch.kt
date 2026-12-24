// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.media.youtube

import app.edbfi.behaviour.rifisfun.app.RifMembers
import app.edbfi.patches.rifisfun.Catalog
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.RIF_PACKAGE
import app.edbfi.patches.shared.catalogPatch
import app.edbfi.patches.shared.mutable
import app.edbfi.patches.shared.rewriteStrings

private const val APP_ORIGIN = "https://www.youtube.com"

// YouTube's embedded player wants the embedding app named in the Referer, `https://<app ID>`; a WebView page sets it
// with its base URL. The player page claimed to be www.youtube.com, which YouTube now refuses.
private const val ORIGIN = "https://$RIF_PACKAGE"

@Suppress("unused")
val fixYouTubePatch =
    catalogPatch(Catalog.YOUTUBE) {
        compatibleWith(RIF_IS_FUN)

        execute {
            // The one origin is the player's `origin` var and the base URL, and so the Referer, of its page.
            RifMembers.YOUTUBE_OPTIONS.mutable().rewriteStrings(1, "origin") { if (it == APP_ORIGIN) ORIGIN else null }
        }
    }
