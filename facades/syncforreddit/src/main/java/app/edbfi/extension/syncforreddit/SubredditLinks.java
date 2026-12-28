// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import app.edbfi.behaviour.reddit.links.LinkQueries;
import app.reseam.runtime.Export;

/** Links to subreddits, users and multireddits with a query or fragment. */
public final class SubredditLinks {
    private SubredditLinks() {}

    /** Called first by Sync's checks for these links and by what reads the names in them: {@link LinkQueries#strip}. */
    @Export
    public static String withoutQuery(String link) {
        return LinkQueries.strip(link);
    }
}
