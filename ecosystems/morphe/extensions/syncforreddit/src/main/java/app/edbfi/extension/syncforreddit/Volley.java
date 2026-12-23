// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import okhttp3.OkHttpClient;

/** What the answers to Sync's Volley requests need of Sync. */
public final class Volley {
    private Volley() {}

    /** The client Volley sends Sync's requests with: VolleyPatch.kt makes it ask Sync's getter. */
    static native OkHttpClient client();
}
