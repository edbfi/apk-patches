// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.net.Uri;
import android.util.Log;
import app.edbfi.behaviour.imgur.api.ImgurAlbums;
import app.edbfi.behaviour.imgur.api.ImgurLinks;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the app's Imgur albums and album thumbnails from Imgur's own API. The app asked its developer's proxy,
 * {@code api.redditisfun.com/api/imgur/3/…}, whose host no longer exists. Its parser already reads the API's album
 * shape.
 */
public final class Imgur {
    private static final String API = "https://api.imgur.com/3/";
    // The path of the proxy's album URLs, which the album viewer builds: …/album/<id> or …/gallery/album/<id>.
    private static final String PROXY_PATH = "/api/imgur/3/";

    /** Imgur's API, sent the client ID and the system's own User-Agent. */
    static final ImgurAlbums.Api IMGUR = path -> {
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Client-ID " + clientId());
        headers.put("User-Agent", Http.systemUserAgent());
        Http.Reply reply = Http.send("GET", API + path, headers, null);
        return new ImgurAlbums.Reply(reply.status, reply.body);
    };

    private Imgur() {}

    /** Turned on by the "Fix Imgur" patch. */
    public static boolean isEnabled() {
        return false;
    }

    /** The patch's "Imgur client ID" option. */
    public static String clientId() {
        return "";
    }

    /**
     * Called by the album viewer, on its background thread, in place of its request to the proxy URL it built. Returns
     * the album response for its parser, or null for a failed load, which it reports.
     */
    public static InputStream album(Uri proxyUrl) {
        String url = String.valueOf(proxyUrl);
        if (!isEnabled()) return null;
        try {
            return new ByteArrayInputStream(ImgurAlbums.album(proxyAlbumId(url), IMGUR));
        } catch (Exception error) {
            Log.w(App.TAG, "Imgur album failed: " + url, error);
            return null;
        }
    }

    /** Called by the album viewer when its parser rejects the album {@link #album(Uri)} returned. */
    public static void parseFailed(Throwable error) {
        Log.w(App.TAG, "Imgur album didn't parse", error);
    }

    /**
     * Called by the album thumbnail loader, on its background thread, in place of its request to the proxy. Returns the
     * thumbnail URL of the album's cover for an Imgur album link, or null for none, which it reports as a failed load.
     */
    public static String cover(Uri link) {
        String url = String.valueOf(link);
        if (!isEnabled()) return null;
        try {
            return ImgurAlbums.thumbnail(ImgurAlbums.cover(ImgurLinks.linkAlbumId(url), IMGUR), "l");
        } catch (Exception error) {
            Log.w(App.TAG, "Imgur album cover failed: " + url, error);
            return null;
        }
    }

    /** The album ID at the end of the viewer's proxy URL, …/api/imgur/3/(gallery/)album/<id>. */
    static String proxyAlbumId(String url) {
        List<String> segments = segments(url);
        String path = "/" + String.join("/", segments) + "/";
        int size = segments.size();
        if (!path.startsWith(PROXY_PATH) || size < 5 || !"album".equals(segments.get(size - 2))) {
            throw new IllegalArgumentException("Unexpected Imgur album URL: " + url);
        }
        try {
            return ImgurLinks.id(segments.get(size - 1));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("No Imgur ID in " + url, error);
        }
    }

    private static List<String> segments(String url) {
        String path;
        try {
            path = new URI(url).getPath();
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("Bad URL: " + url, error);
        }
        List<String> segments = new ArrayList<>();
        if (path == null) return segments;
        for (String segment : Arrays.asList(path.split("/"))) {
            if (!segment.isEmpty()) segments.add(segment);
        }
        return segments;
    }
}
