// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun.morecomments;

import android.net.Uri;
import app.edbfi.runtime.rifisfun.api.CommentRequest;
import app.reseam.runtime.Export;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Called by rif's more-comments loader, which keeps its {@link CommentRequest} in a field the patch adds. */
public final class MoreCommentsLoader {
    private MoreCommentsLoader() {}

    @Export
    public static Object request(List<?> form) {
        return new CommentRequest(form);
    }

    @Export
    public static Uri uri(Object request, Uri endpoint) {
        return ((CommentRequest) request).uri(endpoint);
    }

    @Export
    public static List<?> form(Object request) {
        return ((CommentRequest) request).form();
    }

    @Export
    public static void sending(Object request, String token, Uri uri) {
        ((CommentRequest) request).sending(token, uri);
    }

    @Export
    public static InputStream answer(Object request, Object loader, InputStream body, String userAgent)
            throws IOException {
        return ((CommentRequest) request).answer(body, userAgent, () -> isLoadCanceled(loader));
    }

    /** Bound at patch time to rif's renamed AsyncTaskLoader.isLoadInBackgroundCanceled(). */
    @Export
    public static boolean isLoadCanceled(Object loader) {
        throw new AssertionError();
    }
}
