// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.util.Log;
import app.edbfi.behaviour.reddit.media.RedditVideos;
import com.andrewshu.android.reddit.things.objects.ThreadMediaRedditVideo;
import com.bluelinelabs.logansquare.LoganSquare;
import java.io.IOException;
import java.util.HashMap;

/**
 * Unwraps Reddit's media viewer links ({@code reddit.com/media?url=<image or video URL>}) and video player links
 * ({@code reddit.com/link/<id>/video/<media ID>/player}), which the app opens as a post or can't play.
 * {@code app.edbfi.behaviour.reddit.links.MediaLinks} and {@code app.edbfi.behaviour.reddit.media.RedditVideos} hold
 * the rules.
 */
public final class MediaLinks {
    private MediaLinks() {}

    /**
     * Called first by the app's in-app link opener. Returns the image or video URL, or the link unchanged. Never
     * throws.
     */
    public static String unwrap(String url) {
        try {
            return app.edbfi.behaviour.reddit.links.MediaLinks.unwrap(url);
        } catch (RuntimeException error) {
            Log.w(App.TAG, "Fix media links failed", error);
            return url;
        }
    }

    /**
     * Called by the app's Reddit video cache in place of its lookup, with the cache, the link's key and the link.
     * Returns the cached metadata, which a listing's post leaves, or else, for a link to a Reddit-hosted video,
     * metadata naming the video's playlists. Without it, the app asks Reddit's API, which finds no video embedded in a
     * comment. The link decides, not the key: the app keys any link with a {@code /video/<n>} path. Never throws.
     */
    public static ThreadMediaRedditVideo cachedVideo(HashMap<?, ?> cache, String key, String link) {
        try {
            Object cached = cache.get(key);
            if (cached != null) return (ThreadMediaRedditVideo) cached;
            String metadata = RedditVideos.metadata(link);
            return metadata == null ? null : LoganSquare.parse(metadata, ThreadMediaRedditVideo.class);
        } catch (IOException | RuntimeException | LinkageError error) {
            // A LinkageError if the app lost LoganSquare or the video's mapper: the app then asks its API as before.
            Log.w(App.TAG, "Could not describe " + link, error);
            return null;
        }
    }
}
