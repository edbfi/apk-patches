// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.syncforreddit.app;

import app.edbfi.behaviour.app.AppMethod;

/**
 * What the patches change, call or read in Sync for Reddit v23.06.30-13:39, its last version. R8 kept each class's source
 * file name.
 */
public final class SyncMembers {
    private SyncMembers() {}

    /**
     * Builds every post listing's URL from its key, given twice (second and third parameters). "Other discussions" is the
     * key {@code seen###<URL-encoded link>}, which becomes {@code submit.json?url=}; a search key, {@code
     * search###<subreddit>###<query>}, becomes {@code search.json?q=}.
     */
    public static final AppMethod POSTS_URL = AppMethod.from("OAuthPostsRequest.java",
            "Ly8/k0;->b(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Lo8/g;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
            "submit.json?url=", "search.json?q=");
}
