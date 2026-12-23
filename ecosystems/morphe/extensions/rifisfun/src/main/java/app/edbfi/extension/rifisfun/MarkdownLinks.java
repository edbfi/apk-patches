// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.util.Log;

/**
 * "Fix markdown links": shows markdown links that Reddit leaves as text as the links they were written as.
 * {@code app.edbfi.behaviour.rifisfun.links.MarkdownLinks} holds the rules.
 */
public final class MarkdownLinks {
    private MarkdownLinks() {}

    /** Called with the HTML of every body the app renders as text, before it parses it. Never throws. */
    public static String fix(String html) {
        try {
            return app.edbfi.behaviour.rifisfun.links.MarkdownLinks.fix(html);
        } catch (RuntimeException error) {
            Log.w(App.TAG, "Fix markdown links failed", error);
            return html;
        }
    }
}
