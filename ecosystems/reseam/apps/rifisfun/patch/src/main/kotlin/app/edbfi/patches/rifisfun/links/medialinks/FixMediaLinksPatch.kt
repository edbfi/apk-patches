// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.rifisfun.links.medialinks

import app.edbfi.extension.rifisfun.medialinks.bindings.MediaLinks
import app.edbfi.patches.rifisfun.RifPatchStrings
import app.edbfi.patches.rifisfun.rifIsFun
import app.reseam.patch.Type
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.fieldRef
import app.reseam.patch.dex.methodRef
import app.reseam.patch.dex.opcode
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.replace
import app.reseam.patch.types.MethodRef

private const val REDDIT_VIDEO = "com.andrewshu.android.reddit.things.objects.ThreadMediaRedditVideo"

/** rif's in-app link opener; the link is its first parameter. Fix share links hooks it as well. */
internal val openLink = method("open in-app link") {
    flags(AccessFlags.STATIC)
    paramCount(10)
    param(0, Type.String)
    param(1, Type.String)
    param(3, Type.String)
    param(4, Type.String)
    param(5, Type.Boolean)
    param(6, "com.andrewshu.android.reddit.ads.WhitelistStatus")
    param(7, "androidx.fragment.app.FragmentManager")
    param(8, "android.content.Context")
    returns(Type.Void)
}

/** rif's cache of Reddit video metadata, which every Reddit video player, both link paths and downloads read first. */
private val videoCache = klass("rif Reddit video cache") {
    strings("Bad reddit video URL: %s", "https://v.redd.it/")
}

/** The cache's key: `https://v.redd.it/<id>` for a v.redd.it, `/video/<id>` or `/link/…/video/<id>` link. */
private val videoKey = method("rif Reddit video cache key") {
    inClass(videoCache)
    flags(AccessFlags.PRIVATE)
    params(Type.String)
    returns(Type.String)
    strings("Bad reddit video URL: %s")
}

/** The cache's lookup: the metadata kept under the link's key, else null, and the player asks Reddit's API. */
private val cachedVideo = method("rif cached Reddit video") {
    inClass(videoCache)
    params(Type.String)
    returns(REDDIT_VIDEO)
    calls(videoKey)
    calls { owner("java.util.HashMap"); name("get") }
}

private val cache = cachedVideo.field("rif Reddit video cache map") {
    owner(videoCache.descriptor)
    type("java.util.HashMap")
}

val fixMediaLinks = patch(RifPatchStrings.fixMediaLinks) {
    description(RifPatchStrings.fixMediaLinksDescription)
    compatibleWith(rifIsFun)
    execute {
        openLink.method
        videoKey.method
        // The replacement does all the lookup did: key the link, read the map, get the key's entry and return it.
        val lookup = cachedVideo.method.instructions
        check(
            lookup.map { it.opcode } == listOf(
                Opcode.INVOKE_DIRECT,
                Opcode.MOVE_RESULT_OBJECT,
                Opcode.IGET_OBJECT,
                Opcode.INVOKE_VIRTUAL,
                Opcode.MOVE_RESULT_OBJECT,
                Opcode.CHECK_CAST,
                Opcode.RETURN_OBJECT,
            ) &&
                lookup[0].methodRef == videoKey.ref &&
                lookup[2].fieldRef == cache.ref &&
                lookup[3].methodRef == MethodRef("Ljava/util/HashMap;", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")
        ) { "rif's Reddit video cache lookup does more than return the link's cached entry." }
        // Before rif classifies the link. Its order beside Fix share links' hook doesn't matter: a media link's path is
        // /media or /link/…, never a share link's.
        openLink.before { param(0).assign(MediaLinks.unwrap(param(0))) }
        // rif looks a video up through Reddit's API, which finds no video embedded in a comment. The cache answers a
        // Reddit video link it holds nothing for with the video's playlists instead; a listing's post still leaves its
        // own metadata. The extension gets the link too: rif keys any link with a /video/<n> path, on any host.
        cachedVideo.replace {
            returnValue(MediaLinks.cachedVideo(thisObject.field(cache), thisObject.call(videoKey, param(0)), param(0)))
        }
    }
}
