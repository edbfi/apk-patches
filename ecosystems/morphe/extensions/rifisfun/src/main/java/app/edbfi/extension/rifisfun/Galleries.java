// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import app.edbfi.behaviour.reddit.api.PostPage;
import app.edbfi.runtime.rifisfun.media.PostListings;

/** rif's request engine handles single-post lookups from the gallery, inline video, post and reply screens. */
public final class Galleries {
    private Galleries() {}

    /** Turned on by the "Fix galleries" patch. */
    public static boolean isEnabled() {
        return false;
    }

    /** The patch supplies the R8-renamed class that sends the gallery viewer's request. */
    public static String viewerRequest() {
        return "";
    }

    static RequestHook.Rewrite rewrite(Object engine, String url) {
        if (url == null || !url.contains("/api/info")) return null;
        PostPage page = PostPage.fromInfo(url);
        if (page == null) return null;
        boolean viewer = engine != null && engine.getClass().getName().equals(viewerRequest());
        return new RequestHook.Rewrite(page.url, true, body -> PostListings.read(body, page.post, viewer));
    }
}
