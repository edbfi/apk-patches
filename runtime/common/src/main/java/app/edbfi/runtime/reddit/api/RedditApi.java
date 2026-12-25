// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.reddit.api;

import app.edbfi.behaviour.net.http.Http;
import app.edbfi.behaviour.net.http.Redirects;
import app.edbfi.behaviour.reddit.api.AppToken;
import java.io.IOException;
import java.util.Map;

/**
 * Reddit API pages the extensions read themselves with the app's token, such as a post's page or a comment's: a GET
 * whose every hop must be an https Reddit API URL on the one host the app sent the token to.
 */
public final class RedditApi {
    /** Redirects followed by hand, at most. */
    public static final int MAX_REDIRECTS = 5;
    /** A page's size, at most: a comment page of {@code limit=500} can run to several megabytes. */
    public static final int MAX_BYTES = 16 * 1024 * 1024;

    private RedditApi() {}

    /**
     * A GET of {@code url} on {@code host} with {@code headers}, the app's token among them. That and every redirect must
     * be an https URL on the host, without user info, on the default port, that takes Reddit's token: anything else throws
     * IOException before it is sent.
     */
    public static Http.Reply get(Http.Transport transport, String url, String host, Map<String, String> headers,
            int timeoutMs) throws IOException {
        return Redirects.get(transport, url, headers, uri -> uri.getHost().equalsIgnoreCase(host)
                && AppToken.usesAppToken(uri.getScheme(), uri.getHost(), uri.getPath()), MAX_REDIRECTS, timeoutMs, MAX_BYTES);
    }
}
