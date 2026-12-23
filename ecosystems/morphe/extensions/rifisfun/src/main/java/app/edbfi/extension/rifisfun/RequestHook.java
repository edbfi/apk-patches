// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.util.Log;
import java.io.IOException;
import java.io.InputStream;

/**
 * rif calls all three hooks on one thread. Keep only a matched request's rewrite until its successful reply.
 * A failed request has no response callback, so the next request must also clear the previous rewrite.
 */
public final class RequestHook {
    private static final ThreadLocal<Rewrite> CURRENT = new ThreadLocal<>();

    private RequestHook() {}

    interface Response {
        InputStream read(InputStream body) throws IOException;
    }

    static final class Rewrite {
        final String url;
        final boolean sendsForm;
        final Response response;

        Rewrite(String url, boolean sendsForm, Response response) {
            this.url = url;
            this.sendsForm = sendsForm;
            this.response = response;
        }
    }

    public static String request(Object engine, String url, String token, Object[] form) {
        return dispatch(engine, url, token, form, MoreComments.isEnabled(), Galleries.isEnabled());
    }

    static String dispatch(Object engine, String url, String token, Object[] form, boolean comments, boolean galleries) {
        CURRENT.remove();
        try {
            Rewrite rewrite = comments ? MoreComments.rewrite(engine, url, token, form) : null;
            if (rewrite == null && galleries) rewrite = Galleries.rewrite(engine, url);
            if (rewrite == null) return url;
            CURRENT.set(rewrite);
            return rewrite.url;
        } catch (RuntimeException error) {
            Log.w(App.TAG, "Request hook failed", error);
            return url;
        }
    }

    /** Whether the engine adds the app's form to the request it is building. */
    public static boolean sendsForm() {
        Rewrite rewrite = CURRENT.get();
        return rewrite == null || rewrite.sendsForm;
    }

    /** Called with a successful reply's body before rif parses it. */
    public static InputStream response(InputStream body) throws IOException {
        Rewrite rewrite = CURRENT.get();
        CURRENT.remove();
        if (rewrite == null) return body;
        try {
            return rewrite.response.read(body);
        } catch (RuntimeException error) {
            Log.w(App.TAG, "Response hook failed", error);
            throw new IOException("Response hook failed", error);
        }
    }

    /** RequestHookPatch binds this to the engine's renamed cancellation check. */
    static boolean isCancelled(Object engine) {
        return false;
    }
}
