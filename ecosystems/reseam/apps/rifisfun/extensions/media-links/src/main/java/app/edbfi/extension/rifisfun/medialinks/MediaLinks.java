// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.extension.rifisfun.medialinks;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import app.edbfi.behaviour.reddit.media.RedditVideos;
import app.reseam.runtime.Export;
import com.andrewshu.android.reddit.things.objects.ThreadMediaRedditVideo;
import com.bluelinelabs.logansquare.LoganSquare;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Unwraps Reddit's media viewer links ({@code reddit.com/media?url=<image or video URL>}) and video player links
 * ({@code reddit.com/link/<id>/video/<media ID>/player}), which rif opens as a post or can't play.
 * {@code app.edbfi.behaviour.reddit.links.MediaLinks} and {@code app.edbfi.behaviour.reddit.media.RedditVideos} hold
 * the rules.
 *
 * <p>rif plays a Reddit video from the metadata Reddit's API gives for its post, which no video embedded in a comment
 * has. The cache answers such a video with metadata naming its playlists. Before rif's player first sets up such a
 * video, the extension reads the video's DASH playlist off the main thread: a video without sound is a GIF to rif,
 * which loops it. All else runs on the main thread, as rif's cache does.
 */
public final class MediaLinks {
    private static final String TAG = "edbfi";
    // Each of connecting and reading; the player waits for the playlist.
    private static final int TIMEOUT_MS = 4_000;
    // The longest a player waits in all, DNS and slow answers included: it then plays the video as before.
    private static final int DEADLINE_MS = 6_000;
    // DASH playlists of Reddit videos are a few KB.
    private static final int MAX_PLAYLIST_BYTES = 256 * 1024;
    // As many as rif's own cache keeps.
    private static final int DESCRIBED_VIDEOS = 20;

    /** Videos described from their playlist, by rif's cache key, most recent last. */
    private static final Map<String, ThreadMediaRedditVideo> DESCRIBED =
            new LinkedHashMap<String, ThreadMediaRedditVideo>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ThreadMediaRedditVideo> eldest) {
                    return size() > DESCRIBED_VIDEOS;
                }
            };
    /** Videos whose playlist couldn't be read, kept only while their players set up again, so a later open retries. */
    private static final Map<String, ThreadMediaRedditVideo> UNREAD = new HashMap<>();
    /** Metadata the cache made up without reading the video's playlist, with rif's cache key and the link. */
    private static final Map<ThreadMediaRedditVideo, String[]> UNCHECKED = new WeakHashMap<>();
    /** The players waiting for a playlist being read, by rif's cache key. */
    private static final Map<String, List<WeakReference<Object>>> WAITING = new HashMap<>();
    /** The cache keys of playlists being read, until the read ends, its deadline passed or not. */
    private static final Set<String> READING = new HashSet<>();

    private MediaLinks() {}

    /**
     * Called first by rif's in-app link opener. Returns the image or video URL, or the link unchanged. Never throws.
     */
    @Export
    public static String unwrap(String url) {
        try {
            return app.edbfi.behaviour.reddit.links.MediaLinks.unwrap(url);
        } catch (RuntimeException error) {
            Log.w(TAG, "Fix media links failed", error);
            return url;
        }
    }

    /**
     * Called by rif's Reddit video cache in place of its lookup, with the cache, the link's key and the link.
     * Returns the cached metadata, which a listing's post leaves. For a link to a Reddit-hosted video, it returns
     * otherwise the video described from its playlist, or else metadata naming the video's playlists. Without it, rif
     * asks Reddit's API, which finds no video embedded in a comment. The link decides, not the key: rif keys any link
     * with a {@code /video/<n>} path. Never throws.
     */
    @Export
    public static ThreadMediaRedditVideo cachedVideo(HashMap<?, ?> cache, String key, String link) {
        try {
            Object cached = cache.get(key);
            if (cached != null) return (ThreadMediaRedditVideo) cached;
            if (RedditVideos.playlist(link) == null) return null;
            ThreadMediaRedditVideo described = DESCRIBED.get(key);
            if (described == null) described = UNREAD.get(key);
            if (described != null) return described;
            ThreadMediaRedditVideo video = parse(RedditVideos.metadata(link));
            if (video != null) UNCHECKED.put(video, new String[] {key, link});
            return video;
        } catch (IOException | RuntimeException | LinkageError error) {
            // A LinkageError if rif lost LoganSquare or the video's mapper: rif then asks its API as before.
            Log.w(TAG, "Could not describe " + link, error);
            return null;
        }
    }

    /**
     * Called by rif's Reddit video players with the video the cache gave them, before they keep it. Returns true when
     * the video's metadata came from {@link #cachedVideo} without its playlist: the player then waits, as for rif's
     * own lookup, while the playlist loads off the main thread, and sets up again with the described video. A player
     * that sets up again meanwhile, after a rotation or on resuming, waits for the same read. Never throws.
     */
    @Export
    public static boolean describe(ThreadMediaRedditVideo video, Object player) {
        try {
            String[] origin = video == null ? null : UNCHECKED.remove(video);
            if (origin == null || player == null) return false;
            String key = origin[0];
            String link = origin[1];
            List<WeakReference<Object>> waiting = WAITING.get(key);
            if (waiting != null) {
                if (!isWaiting(waiting, player)) waiting.add(new WeakReference<>(player));
                return true;
            }
            // A read past its deadline: the video plays as before, and the read still describes it for the next open.
            if (READING.contains(key)) return false;
            List<WeakReference<Object>> players = new ArrayList<>();
            players.add(new WeakReference<>(player));
            String playlist = RedditVideos.playlist(link);
            Handler main = new Handler(Looper.getMainLooper());
            new Thread(() -> {
                ThreadMediaRedditVideo checked = null;
                try {
                    String text = get(playlist);
                    if (!RedditVideos.isPlaylist(text)) throw new IOException("Not a DASH playlist");
                    checked = parse(RedditVideos.metadata(link, !RedditVideos.hasAudio(text)));
                } catch (IOException | RuntimeException | LinkageError error) {
                    Log.w(TAG, "Could not read " + playlist, error);
                }
                ThreadMediaRedditVideo read = checked;
                main.post(() -> {
                    READING.remove(key);
                    described(key, players, read != null ? read : video, read != null);
                });
            }, "edbfi-reddit-video").start();
            // Once the read has started, so that a read that never starts leaves no players waiting.
            WAITING.put(key, players);
            READING.add(key);
            main.postDelayed(() -> described(key, players, video, false), DEADLINE_MS);
            return true;
        } catch (RuntimeException | OutOfMemoryError error) {
            // An OutOfMemoryError if the read's thread can't start.
            Log.w(TAG, "Could not describe a Reddit video", error);
            return false;
        }
    }

    /**
     * Calls back each player waiting for a read of a video's playlist, once: when the read ends or its deadline passes,
     * whichever comes first. An unread playlist leaves the made-up video, which plays as before, for these players
     * alone: their lookup finds it while they set up again, which rif does at once. A read that ends after its deadline
     * still describes the video for the next open.
     */
    private static void described(
            String key, List<WeakReference<Object>> players, ThreadMediaRedditVideo video, boolean read) {
        if (read) DESCRIBED.put(key, video);
        if (WAITING.get(key) != players) return;
        WAITING.remove(key);
        if (!read) UNREAD.put(key, video);
        try {
            for (WeakReference<Object> reference : players) {
                Object player = reference.get();
                if (player == null) continue;
                try {
                    reload(player);
                } catch (RuntimeException error) {
                    Log.w(TAG, "Could not set up a Reddit video again", error);
                }
            }
        } finally {
            UNREAD.remove(key);
        }
    }

    private static boolean isWaiting(List<WeakReference<Object>> waiting, Object player) {
        for (WeakReference<Object> reference : waiting) {
            if (reference.get() == player) return true;
        }
        return false;
    }

    /** rif's player's own call once its video's metadata is in: FixMediaLinksPatch.kt makes it call rif's. */
    @Export
    private static native void reload(Object player);

    private static ThreadMediaRedditVideo parse(String metadata) throws IOException {
        return metadata == null ? null : LoganSquare.parse(metadata, ThreadMediaRedditVideo.class);
    }

    /** The playlist's text: one GET through the system's proxy. */
    private static String get(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + status);
            try (InputStream body = connection.getInputStream()) {
                ByteArrayOutputStream text = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int read; (read = body.read(buffer)) != -1; ) {
                    if (text.size() + read > MAX_PLAYLIST_BYTES) throw new IOException("Playlist too large");
                    text.write(buffer, 0, read);
                }
                return text.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }
}
