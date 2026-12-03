// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.syncforreddit;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GalleriesTest {
    private static final String URL = "https://oauth.reddit.com/api/info.json?id=t3_";

    @Test
    public void ownsOnlyTheGalleryRequest() {
        assertTrue(Galleries.handles(URL + "1xqmxz2"));
        assertFalse(Galleries.handles("https://oauth.reddit.com/api/info/?id=t1_abc"));
        assertFalse(Galleries.handles("https://oauth.reddit.com/comments/1xqmxz2"));
        assertFalse(Galleries.handles(null));
    }
}
