// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.net.http;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import org.junit.Test;

public class HttpTest {
    @Test
    public void keepsAPlainAgent() {
        String agent = "Dalvik/2.1.0 (Linux; U; Android 15; Pixel 9 Build/AP3A)";
        assertEquals(agent, Http.headerSafe(agent));
    }

    @Test
    public void replacesWhatAHeaderCantHold() {
        assertEquals("Dalvik/2.1.0 (Linux; U; Android 14; Galaxy? ??? Build/X)?",
                Http.headerSafe("Dalvik/2.1.0 (Linux; U; Android 14; Galaxy™ 樂天版 Build/X)\n"));
    }

    @Test
    public void fallsBackWhenTheSystemHasNone() {
        assertEquals("Dalvik/2.1.0 (Linux; Android)", Http.headerSafe(null));
        assertEquals("Dalvik/2.1.0 (Linux; Android)", Http.headerSafe(""));
    }

    @Test
    public void readsABodyUpToTheLimit() throws Exception {
        byte[] body = new byte[64 * 1024];
        body[body.length - 1] = 7;
        assertArrayEquals(body, Http.read(new ByteArrayInputStream(body), body.length));
    }

    @Test
    public void refusesALargerBody() throws Exception {
        try {
            Http.read(new ByteArrayInputStream(new byte[64 * 1024 + 1]), 64 * 1024);
            fail("Read a body past the limit");
        } catch (Http.TooLarge expected) {
            // Not an IOException: the server answered.
        }
    }
}
