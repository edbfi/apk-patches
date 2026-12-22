// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import app.edbfi.runtime.net.http.Http;
import app.edbfi.runtime.syncforreddit.network.MoreCommentsAnswer;
import app.edbfi.runtime.syncforreddit.network.RedgifsAnswer;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import java.util.Map;
import java.util.TreeMap;

/**
 * Runs first in Volley's {@code BasicNetwork.performRequest}, on Volley's network threads. A handler a patch turned
 * on answers the requests it owns, failures included; for every other request it returns null and the app sends its
 * own request as before.
 */
public final class VolleyHook {
    static final String TAG = "edbfi";
    /** How long the extension's own requests wait to connect and for each read. */
    static final int TIMEOUT_MS = 10_000;

    private VolleyHook() {}

    public static NetworkResponse perform(Request<?> request) {
        NetworkResponse answer = Redgifs.isEnabled() ? RedgifsAnswer.answer(request) : null;
        if (answer == null && MoreComments.isEnabled()) answer = MoreCommentsAnswer.answer(request);
        if (answer == null && Imgur.isEnabled() && Imgur.handles(request.getUrl())) answer = Imgur.answer(request);
        return answer;
    }

    static NetworkResponse response(Http.Reply reply) {
        return new NetworkResponse(reply.status, reply.body, reply.headers, false, 0);
    }

    /** A response the extension made itself. */
    static NetworkResponse json(int status, byte[] body) {
        return response(new Http.Reply(status, body, jsonHeaders()));
    }

    static Map<String, String> jsonHeaders() {
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put("Content-Type", "application/json");
        return headers;
    }
}
