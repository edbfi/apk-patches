// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.net.Uri;
import app.edbfi.runtime.rifisfun.api.CommentRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Called by rif's more-comments loader, which keeps its {@link CommentRequest} in a field the patch adds. */
public final class MoreComments {
    private MoreComments() {}

    public static Object request(List<?> form) {
        return new CommentRequest(form);
    }

    public static Uri uri(Object request, Uri endpoint) {
        return ((CommentRequest) request).uri(endpoint);
    }

    public static List<?> form(Object request) {
        return ((CommentRequest) request).form();
    }

    public static void sending(Object request, String token, Uri uri) {
        ((CommentRequest) request).sending(token, uri);
    }

    public static InputStream answer(Object request, Object loader, InputStream body) throws IOException {
        return ((CommentRequest) request).answer(body, App.redditUserAgent(), () -> isLoadCanceled(loader));
    }

    /** The patch makes this call rif's renamed AsyncTaskLoader.isLoadInBackgroundCanceled(). */
    static boolean isLoadCanceled(Object loader) {
        return false;
    }
}
