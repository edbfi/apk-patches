// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.syncforreddit.imageserver;

import java.io.IOException;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * The last of what patches add to Sync's image client. Sync loads some previews from its developer's image server,
 * {@code https://ap.syncforreddit.com/image?url=<link>}, which refuses links it hasn't cached (401). Fix Tenor previews,
 * website previews and, in Morphe, Fix Imgur's album previews answer theirs before this; any other image server link
 * fails here on the phone, so nothing sends the links people scroll past to that server. Reseam's Fix Imgur sends an
 * album preview without a cover here instead, and remembers its own failed lookups. Failing here costs nothing to
 * repeat, so nothing here remembers it.
 */
public final class ImageServer implements Interceptor {
    /**
     * The start of every link Sync sends its image server. Also the start of Reseam's no-cover link for Fix Imgur,
     * Imgur.NO_COVER (shared/imgur) and COVER_PROXY in its FixImgurPatch.kt: keep the three in step.
     */
    public static final String PREFIX = "https://ap.syncforreddit.com/image?url=";

    private ImageServer() {}

    /** Adds this to Sync's image client as it is built, after every other part. */
    public static void addTo(OkHttpClient.Builder builder) {
        builder.addInterceptor(new ImageServer());
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String url = request.url().toString();
        if (url.startsWith(PREFIX)) throw new IOException("Sync's image server is gone: " + url);
        return chain.proceed(request);
    }
}
