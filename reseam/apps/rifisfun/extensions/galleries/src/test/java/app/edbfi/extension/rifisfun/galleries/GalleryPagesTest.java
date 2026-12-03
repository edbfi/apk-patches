// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.galleries;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;

public final class GalleryPagesTest {
    private static final String URL = "https://www.reddit.com/comments/abc.json?limit=1&raw_json=1";

    private static byte[] page(String id, String padding) {
        return ("[{\"kind\":\"Listing\",\"data\":{\"children\":[{\"kind\":\"t3\",\"data\":{\"id\":\"" + id
                + "\",\"selftext\":\"" + padding + "\"}}]}},{\"kind\":\"Listing\",\"data\":{\"children\":[]}}]")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void readsTheListingOfThePostItAskedForWhateverItsSize() throws Exception {
        String padding = "x".repeat(3 * 1024 * 1024);
        byte[] body = GalleryPages.readAll(new ByteArrayInputStream(page("abc", padding)));
        JSONObject post = new JSONObject(new String(GalleryPages.listing(body, URL), StandardCharsets.UTF_8))
                .getJSONObject("data").getJSONArray("children").getJSONObject(0).getJSONObject("data");
        assertEquals("abc", post.getString("id"));
        assertEquals(padding, post.getString("selftext"));
    }

    @Test
    public void failsForAnotherRequestPostOrBody() {
        String[][] cases = {
            {"https://www.reddit.com/api/info.json?raw_json=1&id=t3_abc", "abc"},
            {URL, "other"},
            {null, "abc"},
        };
        for (String[] each : cases) {
            try {
                GalleryPages.listing(page(each[1], ""), each[0]);
                fail("Answered " + each[0] + " with " + each[1]);
            } catch (IOException expected) {
                // rif reports the gallery or video as failed instead of showing the page.
            }
        }
        try {
            GalleryPages.listing("<html>".getBytes(StandardCharsets.UTF_8), URL);
            fail("Answered with a page that isn't JSON");
        } catch (IOException expected) {
            // As above.
        }
    }
}
