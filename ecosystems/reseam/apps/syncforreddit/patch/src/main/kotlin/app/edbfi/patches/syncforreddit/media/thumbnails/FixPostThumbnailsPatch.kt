// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.syncforreddit.media.thumbnails

import app.edbfi.extension.syncforreddit.bindings.Thumbnails
import app.edbfi.patches.syncforreddit.SyncPatchStrings
import app.edbfi.patches.syncforreddit.syncForReddit
import app.reseam.patch.Type
import app.reseam.patch.after
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.points

internal val postThumbnail = method("Post thumbnail URL helper") {
    params("org.json.JSONObject")
    returns(Type.String)
    strings("thumbnail", "url", "thumbs.redditmedia.com")
}

private val thumbnailRead = postThumbnail.points("Read the listing's thumbnail URL") {
    invokeVirtual { owner("org.json.JSONObject"); name("optString"); params(Type.String) }
    argument(1) { string("thumbnail") }
    then { resultOf(Type.String) }
}.single().captureAs("url", Type.String)

val fixPostThumbnails = patch(SyncPatchStrings.fixPostThumbnails) {
    description(SyncPatchStrings.fixPostThumbnailsDescription)
    compatibleWith(syncForReddit)

    execute {
        // Listings escape & as &amp; in the URL. Decoding it here, as it is read, leaves titles and other text to Sync,
        // which decodes them itself.
        thumbnailRead.after { capture("url").assign(Thumbnails.decode(capture("url"))) }
    }
}
