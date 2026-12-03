// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.galleries;

import android.net.Uri;
import app.edbfi.behaviour.reddit.api.PostPage;
import app.reseam.runtime.Export;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;

/** rif's gallery and inline-video requests, sent to the post's page and read back as the listing rif expects. */
public final class GalleryPages {
    private GalleryPages() {}

    /** The post's page for a request for one post, or the app's URI for any other request. */
    @Export
    public static Uri pageUri(Uri app) {
        if (app == null) return null;
        String url = app.toString();
        String post = PostPage.postId(url);
        if (post == null) return app;
        try {
            return Uri.parse(PostPage.pageUrl(url, post));
        } catch (URISyntaxException error) {
            return app;
        }
    }

    /** The post's listing from the page the loader asked for. Fails for any other request or page. */
    @Export
    public static InputStream listing(InputStream body, Uri request) throws IOException {
        String requestUrl = request == null ? null : request.toString();
        // Check the request before reading a body it can't be the page for.
        if (PostPage.pagePostId(requestUrl) == null) throw new IOException("Not a post page: " + requestUrl);
        return new ByteArrayInputStream(listing(readAll(body), requestUrl));
    }

    static byte[] listing(byte[] body, String requestUrl) throws IOException {
        String post = PostPage.pagePostId(requestUrl);
        if (post == null) throw new IOException("Not a post page: " + requestUrl);
        try {
            JSONArray page = new JSONArray(new String(body, StandardCharsets.UTF_8));
            return PostPage.listing(page, post).toString().getBytes(StandardCharsets.UTF_8);
        } catch (JSONException error) {
            throw new IOException("Unexpected page for post " + post, error);
        }
    }

    static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int count; (count = input.read(buffer)) != -1; ) output.write(buffer, 0, count);
        return output.toByteArray();
    }
}
