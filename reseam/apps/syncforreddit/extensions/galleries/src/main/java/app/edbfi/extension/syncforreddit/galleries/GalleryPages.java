// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.syncforreddit.galleries;

import app.edbfi.behaviour.reddit.api.PostPage;
import app.reseam.runtime.Export;
import java.net.URISyntaxException;
import org.json.JSONArray;
import org.json.JSONException;

/** Sync's gallery request, sent to the post's page and read back as the listing the app expects. */
public final class GalleryPages {
    private GalleryPages() {}

    /** The post's page for the app's gallery URL, or that URL for any other request. */
    @Export
    public static String pageUrl(String appUrl) {
        String post = PostPage.postId(appUrl);
        if (post == null) return appUrl;
        try {
            return PostPage.pageUrl(appUrl, post);
        } catch (URISyntaxException error) {
            return appUrl;
        }
    }

    /** The post's listing from the page the request asked for. Throws for any other request or page. */
    @Export
    public static String listing(String body, String requestUrl) throws JSONException {
        String post = PostPage.pagePostId(requestUrl);
        if (post == null) throw new JSONException("Not a post page: " + requestUrl);
        return PostPage.listing(new JSONArray(body), post).toString();
    }
}
