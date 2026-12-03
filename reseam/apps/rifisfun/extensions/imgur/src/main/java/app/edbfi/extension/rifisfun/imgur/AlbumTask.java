// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.imgur;

import android.util.Log;
import app.edbfi.behaviour.imgur.api.ImgurAlbums;
import app.edbfi.behaviour.imgur.api.ImgurLinks;
import app.edbfi.extension.shared.imgur.Imgur;
import app.reseam.runtime.Export;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * rif's album viewer, loaded from Imgur's API. Its task would send its request, with rif's Reddit User-Agent and
 * cookies, to its developer's proxy, {@code api.redditisfun.com/api/imgur/3/…}, whose host no longer exists. The
 * patch runs this in place of the task's request.
 */
public final class AlbumTask {
    private static final String TAG = "edbfi";
    // The path of the proxy's album URLs, which the viewer builds: …/album/<id> or …/gallery/album/<id>.
    private static final String PROXY_PATH = "/api/imgur/3/";
    // rif's own requests time out after 20 seconds.
    private static final int TIMEOUT_MS = 20_000;

    private AlbumTask() {}

    /**
     * Called by the album task on its background thread, in place of its request. Returns the album as the task's
     * parser reads it, or null for a failed load, which the viewer reports.
     */
    @Export
    public static Object load(Object task, String proxyUrl, String clientId) {
        return load(task, proxyUrl, Imgur.api(clientId, TIMEOUT_MS));
    }

    static Object load(Object task, String proxyUrl, ImgurAlbums.Api api) {
        byte[] album;
        try {
            album = ImgurAlbums.album(proxyAlbumId(proxyUrl), api);
        } catch (Exception error) {
            Log.w(TAG, "Imgur album failed: " + proxyUrl, error);
            return null;
        }
        try {
            return ((AlbumParser) task).parseImgurAlbum(new ByteArrayInputStream(album));
        } catch (Exception error) {
            Log.w(TAG, "Imgur album didn't parse: " + proxyUrl, error);
            return null;
        }
    }

    /** The thumbnail of the album's cover for an Imgur album link, or null, which the loader reports as failed. */
    @Export
    public static String cover(Object link, String clientId) {
        return Imgur.cover(String.valueOf(link), clientId, "l");
    }

    /** The album ID at the end of the viewer's proxy URL, …/api/imgur/3/(gallery/)album/<id>, titled or not. */
    static String proxyAlbumId(String url) {
        String path;
        try {
            path = new URI(url).getPath();
        } catch (URISyntaxException | NullPointerException error) {
            throw new IllegalArgumentException("Bad URL: " + url, error);
        }
        if (path == null || !path.startsWith(PROXY_PATH)) {
            throw new IllegalArgumentException("Unexpected Imgur album URL: " + url);
        }
        String[] segments = path.substring(PROXY_PATH.length()).split("/");
        boolean album = segments.length == 2 && segments[0].equals("album")
                || segments.length == 3 && segments[0].equals("gallery") && segments[1].equals("album");
        if (!album) throw new IllegalArgumentException("Unexpected Imgur album URL: " + url);
        return ImgurLinks.id(segments[segments.length - 1]);
    }
}
