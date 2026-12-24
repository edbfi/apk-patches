// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.syncforreddit.layout.gfycat

import app.edbfi.extension.syncforreddit.bindings.Gfycat
import app.edbfi.patches.syncforreddit.SyncPatchStrings
import app.edbfi.patches.syncforreddit.syncForReddit
import app.reseam.patch.Type
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.types.MethodRef

private const val JSON_OBJECT = "Lorg/json/JSONObject;"

private val linkHost = method("Link host parser") {
    params(Type.String)
    returns(Type.String)
    flags(AccessFlags.STATIC)
    strings("www.")
    calls(MethodRef("Ljava/net/URI;", "create", "(Ljava/lang/String;)Ljava/net/URI;"))
    calls(MethodRef("Ljava/net/URI;", "getHost", "()Ljava/lang/String;"))
}

// Stock's own test for a Gfycat link, which sends it to the dead hosts: a host ending in gfycat.com, other than the
// site's four homepage forms.
private val isGfycatLink = method("Gfycat link classifier") {
    params(Type.String)
    returns(Type.Boolean)
    strings("gfycat.com", "http://gfycat.com/", "https://gfycat.com/")
    calls(linkHost)
}

private val redditPreview = method("Reddit post preview selection") {
    flags(AccessFlags.PRIVATE or AccessFlags.STATIC)
    strings("There was only one preview so lets use the source!", "url", "width", "height")
}

private val postMedia = method("Post media parser") {
    params(JSON_OBJECT, Type.Int, Type.Int, Type.Int)
    strings("https://thumbs.gfycat.com/", "-poster.jpg", "USING YOUTUBE")
    calls(isGfycatLink)
    calls(redditPreview)
}

private val commentLink = method("Comment link renderer") {
    strings("tenor.com", ".jpeg", "Is user link: ")
    calls(isGfycatLink)
}

val hideGfycatLinkPreviews = patch(SyncPatchStrings.hideGfycatLinkPreviews) {
    description(SyncPatchStrings.hideGfycatLinkPreviewsDescription)
    compatibleWith(syncForReddit)

    execute {
        val commentPreviewBranch = commentLink.points {
            invokeVirtual { owner(Type.String); name("contains") }
            argument(1) { string("tenor.com") }
        }.single().captureArgumentAs("url", 0)
            .next {
                resultOf(Type.Boolean)
                then { opcode(Opcode.IF_EQZ) }
                then { opcode(Opcode.MOVE) }
                then { opcode(Opcode.IF_EQZ) }
            }
            .captureAs("showPreview", Type.Boolean)

        Gfycat.isGfycat.implement { returnValue(call(isGfycatLink, param(0))) }

        // Sync's plain link path keeps an independent Reddit preview as type 9, or shows the bare link as type 3.
        postMedia.before { param(1).assign(Gfycat.parsedType(param(0), param(1))) }
        commentPreviewBranch.before {
            capture("showPreview").assign(Gfycat.showsPreview(capture("url"), capture("showPreview")))
        }
    }
}
