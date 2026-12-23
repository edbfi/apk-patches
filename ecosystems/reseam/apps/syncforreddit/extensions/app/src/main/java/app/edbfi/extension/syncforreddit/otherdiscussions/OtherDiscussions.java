// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.syncforreddit.otherdiscussions;

import app.reseam.runtime.Export;

/**
 * Turns Sync's "Other discussions" listing into a Reddit search for the link.
 * {@code app.edbfi.behaviour.syncforreddit.network.OtherDiscussions} holds the rule.
 */
public final class OtherDiscussions {
    private OtherDiscussions() {}

    /**
     * Called first by Sync's posts URL builder with each of its listing keys. Returns the search key, or the key
     * unchanged.
     */
    @Export
    public static String asSearch(String key) {
        return app.edbfi.behaviour.syncforreddit.network.OtherDiscussions.asSearch(key);
    }
}
