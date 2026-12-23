// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import app.edbfi.behaviour.reddit.api.AppToken;
import app.edbfi.behaviour.reddit.api.MoreComments.Wanted;
import app.edbfi.runtime.rifisfun.api.CommentRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;

/** Answers rif's refused {@code /api/morechildren} requests from comment pages. */
public final class MoreComments {
    private MoreComments() {}

    /** Turned on by the "Fix load more comments" patch. */
    public static boolean isEnabled() {
        return false;
    }

    static RequestHook.Rewrite rewrite(Object engine, String url, String token, Object[] form) {
        if (form == null || url == null || !url.contains("/api/morechildren")) return null;
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException error) {
            return null;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !app.edbfi.behaviour.reddit.api.MoreComments.isEndpoint(uri.getPath())
                || !AppToken.usesAppToken(uri.getScheme(), uri.getHost(), uri.getPath())) return null;
        Wanted wanted = CommentRequest.wanted(Arrays.asList(form));
        if (wanted == null) return null;
        String origin = uri.getScheme() + "://" + uri.getHost();
        return new RequestHook.Rewrite(CommentRequest.firstPage(origin, wanted), false,
                body -> CommentRequest.answer(body, wanted, origin, token, App.redditUserAgent(),
                        () -> RequestHook.isCancelled(engine)));
    }
}
