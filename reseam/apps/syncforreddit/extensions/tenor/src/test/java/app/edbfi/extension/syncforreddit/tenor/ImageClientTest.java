// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.syncforreddit.tenor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import app.edbfi.behaviour.tenor.api.TenorThumbnails;
import app.edbfi.extension.syncforreddit.websitepreviews.WebsitePreviews;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;

/**
 * Sync's image client as the image client hook builds it: Sync's own interceptor, then Fix Tenor previews', then
 * website previews' ({@code ImageClientPart}'s order), then the network. Each image server link reaches its handler.
 */
public final class ImageClientTest {
    private static final String PREFIX = "https://ap.syncforreddit.com/image?url=";
    private static final String STILL = "https://media.tenor.com/AbCdAAAAN/cat.png";
    private static final String PAGE = "https://example.org/story";

    private final List<String> tenorAsked = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();

    private OkHttpClient client(boolean tenor, boolean websites) {
        Interceptor reddit = chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", "Sync for Reddit").build());
        OkHttpClient.Builder builder = new OkHttpClient.Builder().addInterceptor(reddit);
        if (tenor) {
            // TenorImages.addTo(builder), with a Tenor that answers here.
            builder.addInterceptor(new TenorImages((method, url, followRedirects) -> {
                tenorAsked.add(url);
                return new TenorThumbnails.Reply(200,
                        ("{\"thumbnail_url\":\"" + STILL + "\"}").getBytes(StandardCharsets.UTF_8), Collections.emptyMap());
            }));
        }
        if (websites) WebsitePreviews.addTo(builder);
        return builder.addInterceptor(chain -> {
            Request request = chain.request();
            sent.add(request.url().toString());
            boolean page = request.url().toString().equals(PAGE);
            String type = page ? "text/html" : "image/png";
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("")
                    .header("Content-Type", type)
                    .body(ResponseBody.create(page ? "<meta property=og:image content=/card.png>" : "image", MediaType.get(type)))
                    .build();
        }).build();
    }

    private static void get(OkHttpClient client, String url) throws IOException {
        try (Response response = client.newCall(new Request.Builder().url(url).build()).execute()) {
            assertEquals(200, response.code());
        }
    }

    @Test
    public void sendsATenorLinkToTenor() throws IOException {
        get(client(true, true), PREFIX + "https://tenor.com/view/cat-gif-1");
        assertEquals(1, tenorAsked.size());
        assertEquals(Collections.singletonList(STILL), sent);
    }

    @Test
    public void sendsAWebsiteLinkToItsPage() throws IOException {
        get(client(true, true), PREFIX + PAGE);
        assertTrue(tenorAsked.isEmpty());
        assertEquals(List.of(PAGE, "https://example.org/card.png"), sent);
    }

    @Test
    public void leavesAnImgurAlbumToFixImgur() throws IOException {
        // Fix Imgur makes Glide load an album's cover from Imgur instead; this link never reaches the client with it.
        get(client(true, true), PREFIX + "imgur-album-AbC1234");
        assertTrue(tenorAsked.isEmpty());
        assertEquals(Collections.singletonList(PREFIX + "imgur-album-AbC1234"), sent);
    }

    @Test
    public void neverReadsATenorPageAsAWebsite() throws IOException {
        // Without Fix Tenor previews, a Tenor link goes on to the image server as Sync sent it.
        get(client(false, true), PREFIX + "https://tenor.com/view/cat-gif-1");
        assertEquals(Collections.singletonList(PREFIX + "https://tenor.com/view/cat-gif-1"), sent);
    }

    @Test
    public void leavesWebsitesAloneWithoutUltra() throws IOException {
        get(client(true, false), PREFIX + PAGE);
        assertTrue(tenorAsked.isEmpty());
        assertEquals(Collections.singletonList(PREFIX + PAGE), sent);
    }
}
