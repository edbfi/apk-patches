// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.api.random

import app.edbfi.extension.syncforreddit.bindings.RandomFeed
import app.edbfi.patches.syncforreddit.SyncPatchStrings
import app.edbfi.patches.syncforreddit.answerRequests
import app.edbfi.patches.syncforreddit.syncForReddit
import app.edbfi.patches.syncforreddit.volley
import app.reseam.patch.patch

val fixRandom = patch(SyncPatchStrings.random) {
    description(SyncPatchStrings.randomDescription)
    compatibleWith(syncForReddit)
    dependsOn(volley)

    execute {
        // Reddit retired the endpoint.
        answerRequests(RandomFeed.answer)
    }
}
