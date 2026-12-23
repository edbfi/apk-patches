// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.rifisfun.platinum;

/** What rif's settings say once Enable golden platinum makes the pro features work with ads off. */
public final class ProTexts {
    private ProTexts() {}

    /** The ads setting's title and summary. */
    public static final String ADS_TITLE = "Show ads";
    public static final String ADS_SUMMARY = "Pro features stay on either way";

    private static final String REQUIRES_ADS = "Requires ads enabled";

    /** Whether a setting's summary starts by saying that it needs ads on. */
    public static boolean requiresAds(String summary) {
        return summary.startsWith(REQUIRES_ADS);
    }

    /** Such a summary without that. */
    public static String withoutRequiresAds(String summary) {
        String rest = summary.substring(REQUIRES_ADS.length());
        return (rest.startsWith(".") ? rest.substring(1) : rest).trim();
    }
}
