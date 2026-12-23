// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import app.edbfi.runtime.syncforreddit.network.RedgifsAnswer;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.google.android.exoplayer2.upstream.DataSource;

/** Sync's Redgifs requests and videos, answered by {@link RedgifsAnswer}, and the switch {@link VolleyHook} reads. */
public final class Redgifs {
    private static final RedgifsAnswer REDGIFS = new RedgifsAnswer(VolleyHook::client);

    private Redgifs() {}

    /** Turned on by the "Fix Redgifs" patch. */
    public static boolean isEnabled() {
        return false;
    }

    static NetworkResponse answer(Request<?> request) {
        return REDGIFS.answer(request);
    }

    /** Wraps each of Sync's two video sources: {@link RedgifsAnswer#autoplay}. */
    public static DataSource.Factory autoplay(DataSource.Factory upstream) {
        return REDGIFS.autoplay(upstream);
    }
}
