// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.reddit.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.json.JSONObject;
import org.junit.Test;

public class RedditVideosTest {
    @Test
    public void namesThePlaylists() throws Exception {
        String[] links = {
            "https://v.redd.it/38pfkygj7t8i1",
            "http://v.redd.it/38pfkygj7t8i1/",
            "https://v.redd.it/38pfkygj7t8i1/DASHPlaylist.mpd?a=1",
            "https://www.reddit.com/video/38pfkygj7t8i1",
            "https://reddit.com/link/19ufld69v60sl/video/38pfkygj7t8i1/player",
            "https://old.reddit.com/link/1ypsg3x/video/38pfkygj7t8i1",
        };
        for (String link : links) {
            JSONObject metadata = new JSONObject(RedditVideos.metadata(link));
            assertEquals(link, "https://v.redd.it/38pfkygj7t8i1/DASHPlaylist.mpd", metadata.getString("dash_url"));
            assertEquals(link, "https://v.redd.it/38pfkygj7t8i1/HLSPlaylist.m3u8", metadata.getString("hls_url"));
            assertFalse(link, metadata.getBoolean("is_gif"));
        }
    }

    @Test
    public void rejectsOtherLinks() {
        String[] others = {
            null,
            "",
            "not a url",
            "https://v.redd.it/",
            "ftp://v.redd.it/38pfkygj7t8i1",
            "https://v.redd.it/38pf%22kygj",
            "https://v.redd.it.example.com/38pfkygj7t8i1",
            "https://cdn.example.com/video/123/clip.mp4",
            "https://cdn.example.com/link/1/video/123/clip.mp4",
            "https://www.reddit.com/r/videos/comments/abc/video/",
            "https://www.reddit.com/link/19ufld69v60sl/image/38pfkygj7t8i1",
        };
        for (String other : others) assertNull(other, RedditVideos.metadata(other));
    }
}
