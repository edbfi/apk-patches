// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.media.imgur

import app.edbfi.behaviour.imgur.options.ImgurOptions
import app.edbfi.patches.shared.catalogOption
import app.edbfi.patches.shared.catalogPatch
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.syncforreddit.Catalog
import app.edbfi.patches.syncforreddit.EXTENSION
import app.edbfi.patches.syncforreddit.SYNC_FOR_REDDIT
import app.edbfi.patches.syncforreddit.addToImageClient
import app.edbfi.patches.syncforreddit.answerRequests
import app.edbfi.patches.syncforreddit.imageClientHookPatch
import app.edbfi.patches.syncforreddit.media.thumbnails.ThumbnailFingerprint
import app.edbfi.patches.syncforreddit.volleyPatch
import app.morphe.patcher.util.matchSingle

private const val IMGUR = "$EXTENSION/Imgur;"

@Suppress("unused")
val fixImgurPatch =
    catalogPatch(Catalog.IMGUR) {
        compatibleWith(SYNC_FOR_REDDIT)
        dependsOn(volleyPatch, imageClientHookPatch)

        val clientId by catalogOption(Catalog.IMGUR_IMGURCLIENTID, ImgurOptions.SYNC_DEFAULT_CLIENT_ID) { ImgurOptions.clientIdProblem(it) == null }

        execute {
            imgurRequestFingerprints.forEach { it.matchSingle() }
            // Newer Imgur links put a title before the ID (/a/funny-cat-AbC1234), which the app would cut to "funny".
            ImgurIdFingerprint.matchSingle().method.insert(
                0,
                """
                    invoke-static { p0 }, $IMGUR->withoutTitle(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object p0
                """,
            )
            // A post that links an album and got no thumbnail from Reddit takes the album's cover.
            ThumbnailFingerprint.matchSingle().method.insert(
                0,
                """
                    invoke-static/range { p0 .. p0 }, $IMGUR->postThumbnail(Lorg/json/JSONObject;)Ljava/lang/String;
                    move-result-object v0
                    if-eqz v0, :original
                    return-object v0
                """,
                locals = 1,
            )

            fillStandIn("$IMGUR->clientId()Ljava/lang/String;", ImgurOptions.clientId(clientId!!))
            answerRequests("Imgur")
            addToImageClient("Imgur")
        }
    }
