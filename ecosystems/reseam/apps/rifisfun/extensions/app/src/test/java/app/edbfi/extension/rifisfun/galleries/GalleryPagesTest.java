// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.galleries;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import app.edbfi.runtime.net.http.Http;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;

public final class GalleryPagesTest {
    private static byte[] page(String id, String padding) {
        return ("[{\"kind\":\"Listing\",\"data\":{\"children\":[{\"kind\":\"t3\",\"data\":{\"id\":\"" + id
                + "\",\"selftext\":\"" + padding + "\"}}]}},{\"kind\":\"Listing\",\"data\":{\"children\":[]}}]")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void readsThePostALookupAskedForAndLeavesOtherLookupsAlone() throws Exception {
        InputStream answer = GalleryPages.things(new ByteArrayInputStream(page("abc", "")),
                "https://www.reddit.com/comments/abc.json?limit=1");
        assertEquals("abc", new JSONObject(new String(Http.read(answer, 4096), StandardCharsets.UTF_8))
                .getJSONObject("data").getJSONArray("children").getJSONObject(0).getJSONObject("data").getString("id"));
        for (String other : new String[] {"https://www.reddit.com/api/info.json?id=t3_abc,t1_def", null}) {
            InputStream body = new ByteArrayInputStream(page("abc", ""));
            assertSame(body, GalleryPages.things(body, other));
        }
    }
}
