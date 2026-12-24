// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.media.tenor

import app.edbfi.patches.syncforreddit.SYNC_FOR_REDDIT
import app.edbfi.patches.syncforreddit.addToImageClient
import app.edbfi.patches.syncforreddit.imageClientHookPatch
import app.edbfi.patches.syncforreddit.volleyPatch
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle

@Suppress("unused")
val fixTenorPatch =
    patch(
        name = "Fix Tenor previews",
        description = "Fixes previews of Tenor links in comments and posts staying blank.",
        default = true,
    ) {
        compatibleWith(SYNC_FOR_REDDIT)
        dependsOn(volleyPatch, imageClientHookPatch)

        execute {
            tenorPreviewFingerprints.forEach { it.matchSingle() }
            addToImageClient("Tenor").apply()
        }
    }
