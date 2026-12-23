// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import static org.junit.Assert.assertEquals;

import app.edbfi.runtime.net.http.Http;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;

public class GalleriesTest {
    private static final String INFO = "https://oauth.reddit.com/api/info.json?raw_json=1&id=t3_";

    @Test
    public void repairsOnlyForTheViewer() throws Exception {
        String post = "{\"kind\":\"t3\",\"data\":" + """
                {"id":"1xnx8tw","gallery_data":{"items":[{"media_id":"a"},{"media_id":"b"}]},
                 "media_metadata":{"a":{"status":"valid"},"b":{"status":"failed"}}}
                """ + "}";
        String page = "[{\"kind\":\"Listing\",\"data\":{\"children\":[" + post + "]}}]";
        // Another class of the app asks: the failed image stays, and no request looks for it.
        RequestHook.dispatch(new Object(), INFO + "1xnx8tw", null, null, false, true);
        InputStream answer = RequestHook.response(
                new ByteArrayInputStream(page.getBytes(StandardCharsets.UTF_8)));
        JSONObject data = new JSONObject(new String(Http.read(answer, Integer.MAX_VALUE), StandardCharsets.UTF_8))
                .getJSONObject("data").getJSONArray("children").getJSONObject(0).getJSONObject("data");
        assertEquals("failed", data.getJSONObject("media_metadata").getJSONObject("b").getString("status"));
        assertEquals(2, data.getJSONObject("gallery_data").getJSONArray("items").length());
    }
}
