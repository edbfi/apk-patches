// SPDX-License-Identifier: AGPL-3.0-or-later
// Named like every patch's fingerprint file, however many it holds.
@file:Suppress("ktlint:standard:filename")

package app.edbfi.patches.rifisfun.misc.fixmedialinks

import app.edbfi.patches.shared.hasFlags
import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/** rif's Reddit video metadata, which it reads from the API's `reddit_video` with LoganSquare. */
internal const val REDDIT_VIDEO = "Lcom/andrewshu/android/reddit/things/objects/ThreadMediaRedditVideo;"

/**
 * The Reddit video cache's key: `https://v.redd.it/<id>` for a v.redd.it, `/video/<id>` or `/link/…/video/<id>` link.
 * It logs the links it can't read.
 */
internal object VideoKeyFingerprint : Fingerprint(
    returnType = "Ljava/lang/String;",
    parameters = listOf("Ljava/lang/String;"),
    strings = listOf("Bad reddit video URL: %s", "https://v.redd.it/"),
    custom = { method, _ -> method.hasFlags(AccessFlags.PRIVATE) },
)

/**
 * The cache's lookup, which every Reddit video player, both link paths and downloads call first: the metadata kept
 * under the link's key, else null, and the player asks Reddit's API.
 */
internal class CachedVideoFingerprint(cache: String) :
    Fingerprint(
        definingClass = cache,
        isStatic = false,
        returnType = REDDIT_VIDEO,
        parameters = listOf("Ljava/lang/String;"),
    )
