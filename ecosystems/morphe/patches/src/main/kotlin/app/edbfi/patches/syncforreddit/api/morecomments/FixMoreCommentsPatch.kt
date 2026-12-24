// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.api.morecomments

import app.edbfi.patches.syncforreddit.SYNC_FOR_REDDIT
import app.edbfi.patches.syncforreddit.answerRequests
import app.edbfi.patches.syncforreddit.volleyPatch
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle

@Suppress("unused")
val fixMoreCommentsPatch =
    patch(
        name = "Fix View more comments",
        description = "Fixes \"View more\" not loading further comments.",
        default = true,
    ) {
        compatibleWith(SYNC_FOR_REDDIT)
        dependsOn(volleyPatch)

        execute {
            MoreCommentsRequestFingerprint.matchSingle()
            answerRequests("MoreComments").apply()
        }
    }
