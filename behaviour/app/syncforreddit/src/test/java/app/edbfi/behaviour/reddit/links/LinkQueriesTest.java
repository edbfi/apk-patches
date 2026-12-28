// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.reddit.links;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

public class LinkQueriesTest {
    @Test
    public void stripsQueriesAndFragments() {
        assertEquals("https://www.reddit.com/r/pics/", LinkQueries.strip("https://www.reddit.com/r/pics/?utm_source=share#a"));
        assertEquals("https://www.reddit.com/r/pics", LinkQueries.strip("https://www.reddit.com/r/pics#a?b"));
        assertEquals("/r/pics", LinkQueries.strip("/r/pics?a=/b"));
        assertEquals("u/spez", LinkQueries.strip("u/spez?"));
    }

    @Test
    public void keepsOtherLinksAndSyncsOwnNames() {
        for (String link : new String[] {"https://www.reddit.com/r/pics/", "pics", "",
                "subs-search######cats", "subs-search######r/pics?", "user###Overview###spez###null"}) {
            assertSame(link, LinkQueries.strip(link));
        }
        assertNull(LinkQueries.strip(null));
    }
}
