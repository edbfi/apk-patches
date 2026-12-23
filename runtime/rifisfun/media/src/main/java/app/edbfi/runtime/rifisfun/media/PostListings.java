// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.rifisfun.media;

import android.util.Log;
import app.edbfi.behaviour.reddit.media.GalleryListing;
import app.edbfi.runtime.net.http.Http;
import app.edbfi.runtime.reddit.api.RedditApi;
import app.edbfi.runtime.reddit.media.ImageProbe;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.json.JSONException;

/** rif reads a post page as a listing. Only its gallery viewer needs to wait for image lookups. */
public final class PostListings {
    // Match rif's timeout. Each page is read once so the probe needs no cache.
    private static final ImageProbe IMAGES = new ImageProbe(20_000, false);

    private PostListings() {}

    public static InputStream read(InputStream body, String post, boolean viewer) throws IOException {
        if (post == null) throw new IOException("Not a post page");
        try {
            byte[] page = Http.read(body, RedditApi.MAX_BYTES);
            return new ByteArrayInputStream(GalleryListing.read(page, post, viewer ? IMAGES.lookup() : null));
        } catch (IOException error) {
            Log.w("edbfi", "Failed to read post " + post, error);
            throw error;
        } catch (JSONException error) {
            Log.w("edbfi", "Unexpected page for post " + post, error);
            throw new IOException("Unexpected page for post " + post, error);
        }
    }
}
