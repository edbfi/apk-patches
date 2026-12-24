// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.rifisfun.media.imgur

import app.edbfi.behaviour.imgur.options.ImgurOptions
import app.edbfi.extension.rifisfun.bindings.AlbumParser
import app.edbfi.extension.rifisfun.bindings.Imgur
import app.edbfi.patches.rifisfun.RifPatchStrings
import app.edbfi.patches.rifisfun.rifIsFun
import app.reseam.patch.Type
import app.reseam.patch.addMethod
import app.reseam.patch.classTarget
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.replace

private const val IMGUR_URI = "android.net.Uri"
private const val INPUT_STREAM = "java.io.InputStream"
private const val BACKGROUND_PROTO = "([Ljava/lang/Void;)Ljava/lang/Object;"
private const val PARSE_PROTO = "(Ljava/io/InputStream;)Ljava/lang/Object;"

// The interface method AlbumParser declares, which the task gains.
private const val PARSE_METHOD = "parseImgurAlbum"

private val albumResponse = method("Parse Imgur album response") {
    params(INPUT_STREAM)
    calls { owner("com.bluelinelabs.logansquare.LoganSquare"); name("parse") }
    calls { owner("com.andrewshu.android.reddit.imgur.ImgurV3AlbumResponse") }
}

private val albumLoader = classTarget("Imgur album loader") {
    albumResponse.method.classDef
}

// The request engine the album task extends, obfuscated: its background method, which sends the task's request and
// parses the reply with the task's parser, and its one protected final getter of a Uri, the URL the task was made with.
private val requestBackground = method("Request engine background") {
    inClass(albumLoader, inherited = true)
    flags(AccessFlags.PROTECTED or AccessFlags.VARARGS)
    params("[Ljava/lang/Void;")
    returns(Type.Object)
}

private val requestUri = method("Request engine URI") {
    inClass(albumLoader, inherited = true)
    flags(AccessFlags.PROTECTED or AccessFlags.FINAL)
    params()
    returns(IMGUR_URI)
}

/** The album viewer's URL, on its developer's proxy: the extension reads the album's ID from this path. */
private val proxyAlbumUrl = method("Imgur album proxy URL") {
    flags(AccessFlags.STATIC)
    params(Type.String, Type.Boolean)
    returns(IMGUR_URI)
    strings("api", "imgur", "3", "gallery", "album")
}

private val albumCover = method("Imgur album cover URI") {
    params(IMGUR_URI)
    returns(Type.String)
    strings("cover", "album")
    calls { owner("com.andrewshu.android.reddit.imgur.ImgurV3AlbumResponse") }
}

private val galleryCover = method("Imgur gallery cover URI") {
    params(IMGUR_URI)
    returns(Type.String)
    strings("cover", "gallery", "album")
    calls { owner("com.andrewshu.android.reddit.imgur.ImgurV3GalleryAlbumResponse") }
}

val fixImgur = patch(RifPatchStrings.imgur) {
    description(RifPatchStrings.imgurDescription)
    compatibleWith(rifIsFun)
    val clientId = stringOption(
        "imgurClientId",
        RifPatchStrings.imgurImgurclientid,
        RifPatchStrings.imgurImgurclientidDescription,
        default = ImgurOptions.RIF_DEFAULT_CLIENT_ID,
        required = true,
    )

    execute {
        val id = ImgurOptions.clientId(options[clientId])
        val task = albumLoader.classDef
        val background = requestBackground.method
        check(background.classDef.descriptor != task.descriptor && task.method(background.name, BACKGROUND_PROTO) == null) {
            "The Imgur album task already has its own background method"
        }
        check(task.method(PARSE_METHOD, PARSE_PROTO) == null) { "The Imgur album task already has $PARSE_METHOD" }

        // The task is an inner class of the viewer's model, which builds the URL.
        check(task.descriptor.startsWith(proxyAlbumUrl.owner.removeSuffix(";") + "$")) {
            "The album task ${task.descriptor} isn't in the class of the proxy URL, ${proxyAlbumUrl.owner}"
        }

        Imgur.clientId.implement { returnValue(string(id)) }
        // The task skips the engine's request: the album comes from Imgur's API and goes to the task's own parser.
        task.addInterface(AlbumParser.descriptor)
        albumLoader.addMethod(PARSE_METHOD, PARSE_PROTO) {
            returnValue(thisObject.call(albumResponse, param(0)))
        }
        albumLoader.addMethod(
            background.name,
            BACKGROUND_PROTO,
            accessFlags = AccessFlags.PROTECTED or AccessFlags.VARARGS,
        ) {
            returnValue(Imgur.album(thisObject, thisObject.call(requestUri)))
        }
        albumCover.replace { returnValue(Imgur.cover(param(0))) }
        galleryCover.replace { returnValue(Imgur.cover(param(0))) }
    }
}
