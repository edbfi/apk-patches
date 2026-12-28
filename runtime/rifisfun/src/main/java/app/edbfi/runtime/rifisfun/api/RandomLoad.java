// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.rifisfun.api;

import app.edbfi.behaviour.net.http.Http;
import app.edbfi.behaviour.rifisfun.api.RandomFeed;
import app.edbfi.runtime.reddit.api.RandomSubreddits;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sends rif's requests for {@code /r/random} to a random subreddit instead. rif still thinks of the feed as r/random and
 * takes the subreddit's name from its posts, as it did when Reddit redirected it.
 */
public final class RandomLoad {
    /** rif's User-Agent, asked for only when it is needed: every request of rif's loaders comes past here. */
    public interface UserAgent {
        String get();
    }

    private RandomLoad() {}

    /**
     * What rif requests instead of {@code url}, which it sends with {@code token} (null or empty for none), or null to
     * leave the request alone: any other one, and Random when there is no subreddit for it, so that rif reports Reddit's
     * failure.
     */
    public static String url(String url, String token, UserAgent userAgent) {
        RandomFeed feed = RandomFeed.parse(url);
        if (feed == null) return null;
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("User-Agent", userAgent.get());
        if (token != null && !token.isEmpty()) headers.put("Authorization", "bearer " + token);
        String subreddit = RandomSubreddits.pick(Http.NETWORK, feed.origin(), headers);
        return subreddit == null ? null : feed.of(subreddit);
    }
}
