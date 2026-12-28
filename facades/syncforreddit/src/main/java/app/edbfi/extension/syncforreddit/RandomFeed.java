// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import app.edbfi.runtime.syncforreddit.network.RandomAnswer;
import app.reseam.runtime.Export;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;

/** Sync's request for a random subreddit, answered before Volley sends it. */
public final class RandomFeed {
    private RandomFeed() {}

    /** {@link RandomAnswer#answer}. */
    @Export
    public static NetworkResponse answer(Request<?> request) {
        return RandomAnswer.answer(request, Volley::client);
    }
}
