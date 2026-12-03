// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import android.util.Log;
import app.edbfi.behaviour.reddit.api.PostPage;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;

/**
 * Answers the app's gallery request, {@code GET /api/info.json?id=t3_<post>}, which Reddit refuses this client (403),
 * from the post's own page {@code /comments/<post>}, which it still serves. The page's first element is the same
 * listing, holding the post with its {@code gallery_data} and {@code media_metadata}.
 */
public final class Galleries {
    private static final String ENDPOINT = "https://oauth.reddit.com/api/info.json?id=t3_";

    private Galleries() {}

    /** Turned on by the "Fix galleries" patch. */
    public static boolean isEnabled() {
        return false;
    }

    static boolean handles(String url) {
        return url != null && url.startsWith(ENDPOINT);
    }

    /**
     * Never returns null: the app's own request would only get Reddit's 403. A failure becomes an error response, which
     * the app reports as "Error loading album".
     */
    static NetworkResponse answer(Request<?> request) {
        String url = request.getUrl();
        try {
            String post = handles(url) ? PostPage.postId(url) : null;
            if (post == null) throw new IllegalArgumentException("Unexpected gallery URL: " + url);
            Http.Reply reply = Http.send("GET", PostPage.pageUrl(url, post), request.getHeaders(), null, true);
            if (reply.status != 200) return VolleyHook.response(reply);
            JSONArray page = new JSONArray(new String(reply.body, StandardCharsets.UTF_8));
            return VolleyHook.json(200, PostPage.listing(page, post).toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception error) {
            Log.w(VolleyHook.TAG, "Gallery request failed: " + url, error);
            return VolleyHook.json(502, new byte[0]);
        }
    }
}
