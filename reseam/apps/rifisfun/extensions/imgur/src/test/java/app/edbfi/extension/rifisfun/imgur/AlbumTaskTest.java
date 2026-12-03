// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.imgur;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public final class AlbumTaskTest {
    private static final String PROXY = "https://api.redditisfun.com/api/imgur/3/";

    @Test
    public void readsTheAlbumIdOfTheViewersProxyUrl() {
        assertEquals("AbC1234", AlbumTask.proxyAlbumId(PROXY + "album/AbC1234"));
        assertEquals("AbC1234", AlbumTask.proxyAlbumId(PROXY + "gallery/album/AbC1234"));
        assertEquals("aBc12", AlbumTask.proxyAlbumId(PROXY + "album/aBc12"));
        // The viewer takes a titled link's whole segment for the ID.
        assertEquals("rIDUyCA", AlbumTask.proxyAlbumId(PROXY + "gallery/album/purrfect-gallery-rIDUyCA"));
    }

    @Test
    public void rejectsOtherProxyUrls() {
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId(PROXY + "album/AbC1234/cover"));
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId(PROXY + "image/AbC1234"));
        assertThrows(IllegalArgumentException.class,
                () -> AlbumTask.proxyAlbumId("https://api.redditisfun.com/album/AbC1234"));
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId(PROXY + "album/"));
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId(PROXY + "album/..%2Fx"));
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId("null"));
        assertThrows(IllegalArgumentException.class, () -> AlbumTask.proxyAlbumId(null));
    }

    @Test
    public void neverThrowsForAnAlbumItCantLoad() {
        // A task that isn't one, a URL it can't read: both are a failed load, never a crash on the task's thread.
        assertEquals(null, AlbumTask.load(new Object(), "null", "FixtureOnly"));
        assertEquals(null, AlbumTask.cover("https://imgur.com/AbC1234", "FixtureOnly"));
    }
}
