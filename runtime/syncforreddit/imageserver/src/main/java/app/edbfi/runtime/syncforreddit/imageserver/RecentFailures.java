// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.runtime.syncforreddit.imageserver;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The image server links whose previews failed with an answer lately. Glide asks again each time a failed preview
 * scrolls back into view: a part that remembers its failures fails those again without asking for a while.
 */
public final class RecentFailures {
    /** How long a failure is remembered. */
    public static final long RETRY_AFTER_MS = 5 * 60_000;
    private static final int MAX_LINKS = 256;

    private final Map<String, Long> failed = new LinkedHashMap<String, Long>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
            return size() > MAX_LINKS;
        }
    };

    /** Whether the link's preview failed less than {@link #RETRY_AFTER_MS} ago. */
    public synchronized boolean has(String url) {
        Long at = failed.get(url);
        return at != null && System.currentTimeMillis() - at < RETRY_AFTER_MS;
    }

    /** Remembers that the link's preview failed now. */
    public synchronized void add(String url) {
        failed.put(url, System.currentTimeMillis());
    }
}
