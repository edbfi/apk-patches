// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.runtime.rifisfun.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import app.edbfi.runtime.net.http.Http;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;

public final class PostListingsTest {
    private static byte[] page(String id, String padding) {
        return ("[{\"kind\":\"Listing\",\"data\":{\"children\":[{\"kind\":\"t3\",\"data\":{\"id\":\"" + id
                + "\",\"selftext\":\"" + padding + "\"}}]}},{\"kind\":\"Listing\",\"data\":{\"children\":[]}}]")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void readsTheListingOfThePostItAskedForWhateverItsSize() throws Exception {
        String padding = "x".repeat(3 * 1024 * 1024);
        InputStream body = PostListings.read(new ByteArrayInputStream(page("abc", padding)), "abc", false);
        JSONObject post = new JSONObject(new String(Http.read(body, Integer.MAX_VALUE), StandardCharsets.UTF_8))
                .getJSONObject("data").getJSONArray("children").getJSONObject(0).getJSONObject("data");
        assertEquals("abc", post.getString("id"));
        assertEquals(padding, post.getString("selftext"));
    }

    @Test
    public void rejectsUnknownRequestsBeforeReadingAndReportsBadPagesAsIoFailures() {
        ByteArrayInputStream body = new ByteArrayInputStream(page("other", ""));
        int size = body.available();
        assertThrows(IOException.class, () -> PostListings.read(body, null, false));
        assertEquals(size, body.available());
        assertThrows(IOException.class, () -> PostListings.read(body, "abc", false));
        assertThrows(IOException.class, () -> PostListings.read(new ByteArrayInputStream(new byte[0]), "abc", false));
    }
}
