// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun.morecomments;

import android.net.Uri;
import app.edbfi.behaviour.reddit.api.MoreComments.Wanted;
import app.edbfi.runtime.rifisfun.api.CommentRequest;
import app.reseam.runtime.Export;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** The loader keeps the parsed form and the URI and token that rif used to send the first page. */
public final class MoreCommentsLoader {
    private MoreCommentsLoader() {}

    @Export
    public static Object wanted(List<?> form) {
        return CommentRequest.wanted(form);
    }

    @Export
    public static Uri pageUri(Uri endpoint, Object wanted) {
        return Uri.parse(CommentRequest.firstPage(origin(endpoint), (Wanted) wanted));
    }

    @Export
    public static InputStream answer(InputStream body, Object loader, Object wanted, String token, Uri uri,
            String userAgent) throws IOException {
        if (!(wanted instanceof Wanted)) return body;
        if (uri == null || uri.getHost() == null) throw new IOException("No request URI for more comments");
        return CommentRequest.answer(body, (Wanted) wanted, origin(uri), token, userAgent, () -> isLoadCanceled(loader));
    }

    private static String origin(Uri uri) {
        return uri.getScheme() + "://" + uri.getEncodedAuthority();
    }

    /** Bound at patch time to rif's renamed AsyncTaskLoader.isLoadInBackgroundCanceled(). */
    @Export
    public static boolean isLoadCanceled(Object loader) {
        throw new AssertionError();
    }
}
