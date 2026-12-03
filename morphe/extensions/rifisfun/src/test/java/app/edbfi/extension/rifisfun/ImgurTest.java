// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class ImgurTest {
    private static final String PROXY = "https://api.redditisfun.com/api/imgur/3/";

    @Test
    public void readsTheAlbumIdOfTheViewersProxyUrl() {
        assertEquals("AbC1234", Imgur.proxyAlbumId(PROXY + "album/AbC1234"));
        assertEquals("AbC1234", Imgur.proxyAlbumId(PROXY + "gallery/album/AbC1234"));
        assertEquals("aBc12", Imgur.proxyAlbumId(PROXY + "album/aBc12"));
        // The viewer takes a titled link's whole segment for the ID.
        assertEquals("rIDUyCA", Imgur.proxyAlbumId(PROXY + "gallery/album/purrfect-gallery-rIDUyCA"));
    }

    @Test
    public void rejectsOtherProxyUrls() {
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId(PROXY + "album/AbC1234/cover"));
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId(PROXY + "image/AbC1234"));
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId("https://api.redditisfun.com/album/AbC1234"));
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId(PROXY + "album/"));
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId(PROXY + "album/..%2Fx"));
        assertThrows(IllegalArgumentException.class, () -> Imgur.proxyAlbumId("null"));
    }
}
