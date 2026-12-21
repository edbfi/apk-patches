// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.imgur.options;

import java.util.regex.Pattern;

/**
 * Fix Imgur's "Imgur client ID" option. Imgur's client IDs are letters and digits; spaces around one, as a paste may
 * bring, are dropped.
 */
public final class ImgurOptions {
    private ImgurOptions() {}

    private static final Pattern CLIENT_ID = Pattern.compile("[A-Za-z0-9]+");

    /** Null for a client ID the patch can use, else why it can't; a missing value is a problem. */
    public static String clientIdProblem(String clientId) {
        if (clientId == null || !CLIENT_ID.matcher(clientId.trim()).matches()) {
            return "Imgur client ID must be an Imgur API client ID: letters and digits only.";
        }
        return null;
    }

    /** The client ID the app sends: the option without its leading and trailing spaces. Throws for a problem. */
    public static String clientId(String clientId) {
        String problem = clientIdProblem(clientId);
        if (problem != null) throw new IllegalArgumentException(problem);
        return clientId.trim();
    }
}
