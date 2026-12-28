// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.reddit.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import app.edbfi.behaviour.net.http.Http;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public final class PopularSubredditsTest {
    private static final String ORIGIN = "https://oauth.reddit.com";
    private static final String FIRST = ORIGIN + "/subreddits/popular.json?limit=100&raw_json=1";
    private static final Map<String, String> HEADERS = Collections.singletonMap("Authorization", "bearer one");

    private final List<String> asked = new ArrayList<>();
    private final List<Http.Reply> replies = new ArrayList<>();
    private final PopularSubreddits popular = new PopularSubreddits(new Random(1));

    /** Answers with the prepared replies in turn; without one, the connection is lost. */
    private Http.Reply send(String method, String url, Map<String, String> headers, byte[] body, int timeoutMs, int maxBytes)
            throws IOException {
        assertEquals("GET", method);
        asked.add(url);
        if (replies.isEmpty()) throw new IOException("Connection lost");
        return replies.remove(0);
    }

    private String pick() throws IOException {
        return popular.pick(this::send, ORIGIN, HEADERS);
    }

    private static Http.Reply reply(int status, String body) {
        return new Http.Reply(status, body.getBytes(StandardCharsets.UTF_8), Collections.emptyMap());
    }

    private static String subreddit(String name, String type, String over18) {
        return "{\"kind\":\"t5\",\"data\":{\"display_name\":\"" + name + "\",\"subreddit_type\":\"" + type + "\",\"over18\":" + over18 + "}}";
    }

    private static Http.Reply page(String after, String... children) {
        return reply(200, "{\"kind\":\"Listing\",\"data\":{\"after\":" + (after == null ? "null" : "\"" + after + "\"")
                + ",\"children\":[" + String.join(",", children) + "]}}");
    }

    private static Http.Reply names(String after, String... names) {
        return page(after, Arrays.stream(names).map(name -> subreddit(name, "public", "false")).toArray(String[]::new));
    }

    @Test
    public void readsOneMorePageWithEachPickUntilTheListEnds() throws IOException {
        replies.addAll(Arrays.asList(names("t5_a", "one", "two", "three"), names("t5_b", "four"), names(null, "five")));
        Set<String> picked = new HashSet<>();
        for (int i = 0; i < 5; i++) picked.add(pick());
        assertEquals(new HashSet<>(Arrays.asList("one", "two", "three", "four", "five")), picked);
        assertEquals(Arrays.asList(FIRST, FIRST + "&after=t5_a", FIRST + "&after=t5_b"), asked);
    }

    @Test
    public void picksOnlyPublicSubredditsNotMarkedOver18() throws IOException {
        replies.add(page(null, subreddit("adult", "public", "true"), subreddit("unknown", "public", "null"),
                subreddit("closed", "private", "false"), subreddit("limited", "restricted", "false"),
                subreddit("old", "archived", "false"), subreddit("../x", "public", "false"), subreddit("good", "public", "false")));
        assertEquals("good", pick());
        assertNull(pick());
    }

    @Test
    public void readsOnWhenAPageHasNothingToPick() throws IOException {
        replies.addAll(Arrays.asList(page("t5_a", subreddit("closed", "private", "false")), names(null, "good")));
        assertEquals("good", pick());
    }

    /** Sync asks again as long as it filters the pick out: a list it filters out whole must end. */
    @Test
    public void endsOnceEveryNameHasComeAndThenStartsOver() throws IOException {
        replies.add(names(null, "one", "two", "three"));
        String last = null;
        for (int round = 0; round < 20; round++) {
            Set<String> picked = new HashSet<>();
            for (String pick; (pick = pick()) != null; last = pick) {
                assertTrue(picked.add(pick));
                assertNotEquals(last, pick);
            }
            assertEquals(3, picked.size());
        }
        assertEquals(1, asked.size());
    }

    @Test
    public void stopsReadingAListThatNeverEnds() throws IOException {
        for (int i = 0; i < PopularSubreddits.MAX_PAGES + 5; i++) replies.add(names("t5_a", "same"));
        assertEquals("same", pick());
        assertNull(pick());
        assertEquals(PopularSubreddits.MAX_PAGES, asked.size());
    }

    @Test
    public void asksForAFailedPageAgainOnlyAfterSomePicks() throws IOException {
        String[] first = new String[50];
        for (int i = 0; i < first.length; i++) first[i] = "name" + i;
        replies.addAll(Arrays.asList(names("t5_a", first), reply(429, ""), names(null, "more")));
        for (int i = 0; i < 2 + PopularSubreddits.PICKS_WITHOUT_PAGE; i++) assertNotNull(pick());
        assertEquals(Arrays.asList(FIRST, FIRST + "&after=t5_a"), asked);
        assertNotNull(pick());
        assertEquals(3, asked.size());
    }

    @Test
    public void startsOverWithWhatItHasWhenTheNextPageKeepsFailing() throws IOException {
        replies.add(names("t5_a", "one", "two"));
        for (int round = 0; round < 3; round++) {
            assertNotEquals(pick(), pick());
            assertNull(pick());
        }
    }

    @Test
    public void failsWithoutNamesAndAsksAgainNextTime() throws IOException {
        assertThrows(IOException.class, this::pick);
        for (Http.Reply bad : Arrays.asList(reply(403, ""), reply(200, "<html>"), reply(200, "{}"), page(null))) {
            replies.add(bad);
            assertThrows(IOException.class, this::pick);
        }
        replies.add(names(null, "good"));
        assertEquals("good", pick());
    }

    @Test
    public void keepsNothingForAnotherAccount() throws IOException {
        replies.addAll(Arrays.asList(names("t5_a", "one", "two"), names(null, "other")));
        pick();
        assertEquals("other", popular.pick(this::send, ORIGIN, Collections.singletonMap("Authorization", "bearer two")));
        assertEquals(Arrays.asList(FIRST, FIRST), asked);
    }
}
