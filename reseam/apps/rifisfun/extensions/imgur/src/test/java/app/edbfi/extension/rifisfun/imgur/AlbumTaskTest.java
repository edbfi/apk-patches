// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.imgur;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import app.edbfi.behaviour.imgur.api.ImgurAlbums;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public final class AlbumTaskTest {
    private static final String PROXY = "https://api.redditisfun.com/api/imgur/3/";
    private static final String ALBUM = "{\"data\":{\"id\":\"AbC1234\",\"images\":[{\"id\":\"XyZ9876\"}]}}";
    private static final ImgurAlbums.Api IMGUR =
            path -> new ImgurAlbums.Reply(200, ALBUM.getBytes(StandardCharsets.UTF_8));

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
    public void givesTheAlbumToTheTasksParser() {
        AlbumParser task = album -> new String(album.readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(ALBUM, AlbumTask.load(task, PROXY + "album/AbC1234", IMGUR));
    }

    @Test
    public void neverThrowsForAnAlbumItCantLoad() {
        // Each is a failed load, never a crash on the task's thread.
        AlbumParser task = album -> "parsed";
        AlbumParser failing = album -> {
            throw new IllegalStateException("unreadable");
        };
        assertNull(AlbumTask.load(failing, PROXY + "album/AbC1234", IMGUR));
        assertNull(AlbumTask.load(new Object(), PROXY + "album/AbC1234", IMGUR));
        assertNull(AlbumTask.load(task, "null", IMGUR));
        assertNull(AlbumTask.load(task, PROXY + "album/AbC1234", path -> new ImgurAlbums.Reply(500, new byte[0])));
        assertNull(AlbumTask.load(task, PROXY + "album/AbC1234", path -> {
            throw new IOException("offline");
        }));
        assertNull(AlbumTask.cover("https://imgur.com/AbC1234", "FixtureOnly"));
    }
}
