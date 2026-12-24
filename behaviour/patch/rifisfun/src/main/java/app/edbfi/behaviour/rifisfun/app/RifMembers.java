// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.rifisfun.app;

import app.edbfi.behaviour.app.AppMethod;

/** What the patches change, call or read in rif is fun 5.6.22, its last version. */
public final class RifMembers {
    private RifMembers() {}

    /**
     * Turns the HTML of a body rif shows as text into that text: comments, self posts, inbox and modmail messages,
     * sidebars and submission rules. Wiki pages and table popouts are shown in a WebView and never reach it.
     */
    public static final AppMethod PARSE_HTML = AppMethod.holding(
            "Lo5/z;->f(Ljava/lang/String;Lb5/i;)Ljava/lang/String;", "org.ccil.cowan.tagsoup.Parser", "Error parsing HTML");
}
