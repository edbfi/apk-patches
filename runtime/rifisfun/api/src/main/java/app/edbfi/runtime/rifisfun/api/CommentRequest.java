// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.rifisfun.api;

import android.util.Log;
import androidx.core.util.c;
import app.edbfi.behaviour.reddit.api.MoreComments;
import app.edbfi.behaviour.reddit.api.MoreComments.Wanted;
import app.edbfi.runtime.net.http.Http;
import app.edbfi.runtime.reddit.api.CommentPages;
import app.edbfi.runtime.reddit.api.RedditApi;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;

/** rif sends the first comment page through its own engine, then reads the other pages with the same headers. */
public final class CommentRequest {
    private static final String TAG = "edbfi";

    private CommentRequest() {}

    /** AndroidX Pair and its fields are renamed in rif. Leave an unexpected form to rif. */
    public static Wanted wanted(Iterable<?> form) {
        if (form == null) return null;
        try {
            Map<String, String> fields = new LinkedHashMap<>();
            for (Object entry : form) {
                c pair = (c) entry;
                fields.put((String) pair.a, (String) pair.b);
            }
            return MoreComments.wanted(fields);
        } catch (RuntimeException error) {
            // The exception message can contain the entire form.
            Log.w(TAG, "Unexpected more comments form (" + error.getClass().getSimpleName() + ")");
            return null;
        }
    }

    public static String firstPage(String origin, Wanted wanted) {
        return MoreComments.pageUrl(origin, null, wanted.post, wanted.ids.get(0), false, wanted.sort);
    }

    public static InputStream answer(InputStream body, Wanted wanted, String origin, String token,
            String userAgent, MoreComments.Canceled canceled) throws IOException {
        final Thread caller = Thread.currentThread();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("User-Agent", userAgent);
        if (token != null && !token.isEmpty()) headers.put("Authorization", "bearer " + token);
        try {
            return new ByteArrayInputStream(CommentPages.answer(Http.NETWORK, wanted, origin, null,
                    Http.read(body, RedditApi.MAX_BYTES), headers, () -> canceled.canceled() || caller.isInterrupted()));
        } catch (InterruptedException error) {
            caller.interrupt();
            throw new IOException("More comments canceled", error);
        } catch (CancellationException error) {
            throw new IOException("More comments canceled", error);
        } catch (IOException error) {
            Log.w(TAG, "More comments failed", error);
            throw error;
        } catch (Exception error) {
            Log.w(TAG, "More comments failed", error);
            throw new IOException("More comments failed", error);
        }
    }
}
