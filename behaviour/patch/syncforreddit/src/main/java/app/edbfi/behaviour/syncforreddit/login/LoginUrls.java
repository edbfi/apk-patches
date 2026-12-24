// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.syncforreddit.login;

import java.util.List;

/**
 * The URLs of Sync's login. Their host, ssl.reddit.com, answers 301 to www.reddit.com, which turns the token POSTs into
 * GETs, so the patches move them there. The authorize URL holds Sync's client ID.
 */
public final class LoginUrls {
    private LoginUrls() {}

    /** How each literal the login holds on that host starts. */
    public static final String STOCK = "https://ssl.reddit.com/api/v1/";
    private static final String WWW = "https://www.reddit.com/api/v1/";
    private static final String CLIENT_ID = "client_id=";

    /**
     * Throws IllegalStateException unless these literals, every one in the app that starts with {@link #STOCK}, are the
     * login's: four token requests, the login page's check for the authorize URL, and that URL, alone with a client ID.
     */
    public static void check(List<String> urls) {
        int withClientId = 0;
        boolean authorize = false;
        for (String url : urls) {
            if (!url.contains(CLIENT_ID)) continue;
            withClientId++;
            authorize = url.startsWith(STOCK + "authorize.compact?");
        }
        if (urls.size() != 6 || withClientId != 1 || !authorize) {
            throw new IllegalStateException("Expected 6 ssl.reddit.com API URLs, only the authorize URL with a client ID, found " + urls);
        }
    }

    /** The URL on www.reddit.com, a client ID in it replaced by this one, or null for a literal that isn't one of them. */
    public static String onWww(String literal, String clientId) {
        if (!literal.startsWith(STOCK)) return null;
        return WWW + literal.substring(STOCK.length()).replaceAll(CLIENT_ID + "[^&]*", CLIENT_ID + clientId);
    }
}
