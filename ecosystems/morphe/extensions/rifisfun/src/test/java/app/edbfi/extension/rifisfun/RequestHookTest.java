// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import androidx.core.util.c;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.After;
import org.junit.Test;

public class RequestHookTest {
    private static final String INFO = "https://oauth.reddit.com/api/info.json?id=t3_abc";
    private static final String MORE = "https://oauth.reddit.com/api/morechildren.json";
    private final InputStream body = new ByteArrayInputStream(new byte[0]);

    private static c pair(String key, String value) {
        c pair = new c();
        pair.a = key;
        pair.b = value;
        return pair;
    }

    private static String send(String url, boolean comments, boolean galleries) {
        Object[] form = {pair("link_id", "t3_abc"), pair("children", "a,b"), pair("sort", "confidence")};
        return RequestHook.dispatch(null, url, null, form, comments, galleries);
    }

    @After
    public void clearThread() {
        send(INFO, false, false);
    }

    @Test
    public void switchesAreIndependentAndOffAsBuilt() throws IOException {
        assertSame(INFO, RequestHook.request(null, INFO, null, null));
        assertSame(MORE, send(MORE, false, true));
        assertSame(INFO, send(INFO, true, false));
        assertTrue(RequestHook.sendsForm());
        assertSame(body, RequestHook.response(body));
    }

    @Test
    public void aNewRequestDropsAnUnansweredClaim() throws IOException {
        assertEquals("https://oauth.reddit.com/comments/abc/_/a.json?limit=50&sort=confidence", send(MORE, true, true));
        assertFalse(RequestHook.sendsForm());
        String other = "https://oauth.reddit.com/hot.json";
        assertSame(other, send(other, true, true));
        assertTrue(RequestHook.sendsForm());
        assertSame(body, RequestHook.response(body));
    }

    @Test
    public void aFailedReplyAlsoClearsTheRewrite() throws IOException {
        assertEquals("https://oauth.reddit.com/comments/abc.json?limit=1", send(INFO, true, true));
        assertTrue(RequestHook.sendsForm());
        assertThrows(IOException.class, () -> RequestHook.response(body));
        assertSame(body, RequestHook.response(body));
    }

    @Test
    public void leavesUnrecognizedFormsAndUrlsToRif() throws IOException {
        assertSame(MORE, RequestHook.dispatch(null, MORE, null, new Object[]{"Pair{link_id t3_abc}", "Pair{children a}"}, true, true));
        assertSame(MORE, RequestHook.dispatch(null, MORE, null, null, true, true));
        for (String url : new String[]{null, "https://oauth.reddit.com/comments/abc.json?q=/api/morechildren",
                MORE + "x", "http://oauth.reddit.com/api/morechildren.json", "https://example.com/api/morechildren.json",
                "https://reddit.com.example.org/api/morechildren", "bad url/api/morechildren", INFO + ",t3_def"}) {
            assertSame(url, send(url, true, true));
            assertTrue(RequestHook.sendsForm());
            assertSame(body, RequestHook.response(body));
        }
    }
}
