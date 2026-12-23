// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun.galleries;

import android.net.Uri;
import app.edbfi.behaviour.reddit.api.PostPage;
import app.edbfi.runtime.rifisfun.media.PostListings;
import app.reseam.runtime.Export;
import java.io.IOException;
import java.io.InputStream;

/** rif's loaders keep the rewritten URI until they parse the reply. */
public final class GalleryPages {
    private GalleryPages() {}

    @Export
    public static Uri pageUri(Uri app) {
        if (app == null) return null;
        PostPage page = PostPage.fromInfo(app.toString());
        return page == null ? app : Uri.parse(page.url);
    }

    @Export
    public static InputStream listing(InputStream body, Uri request) throws IOException {
        return PostListings.read(body, post(request), false);
    }

    @Export
    public static InputStream galleryListing(InputStream body, Uri request) throws IOException {
        return PostListings.read(body, post(request), true);
    }

    /** The things loader also requests several IDs together. Leave those replies alone. */
    @Export
    public static InputStream thingsListing(InputStream body, Uri request) throws IOException {
        return things(body, request == null ? null : request.toString());
    }

    static InputStream things(InputStream body, String requestUrl) throws IOException {
        String post = PostPage.pagePostId(requestUrl);
        return post == null ? body : PostListings.read(body, post, false);
    }

    private static String post(Uri request) {
        return request == null ? null : PostPage.pagePostId(request.toString());
    }
}
