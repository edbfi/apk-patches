// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.reddit.links;

/**
 * Links to a subreddit, user or multireddit that go on after its name, as {@code reddit.com/r/pics/?utm_source=share}
 * does. Sync takes only the question mark out before it matches the whole link, so what follows made it another kind of
 * link.
 */
public final class LinkQueries {
    private LinkQueries() {}

    /**
     * The link up to its query or fragment. Sync also passes names here, of subreddits and of its own feeds, such as
     * {@code subs-search######cats}. Those stay whole: only a link has a slash before its first {@code ?} or {@code #}.
     */
    public static String strip(String link) {
        if (link == null) return null;
        for (int at = 0; at < link.length(); at++) {
            char next = link.charAt(at);
            if (next == '?' || next == '#') return link.lastIndexOf('/', at) < 0 ? link : link.substring(0, at);
        }
        return link;
    }
}
