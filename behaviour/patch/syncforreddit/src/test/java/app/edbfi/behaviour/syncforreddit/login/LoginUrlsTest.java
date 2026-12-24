// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.syncforreddit.login;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class LoginUrlsTest {
    private static final String TOKEN = LoginUrls.STOCK + "access_token";
    private static final String AUTHORIZE = LoginUrls.STOCK + "authorize.compact?client_id=stock&response_type=code";
    private static final String PAGE = LoginUrls.STOCK + "authorize";

    @Test
    public void takesOnlyTheLoginsUrls() {
        LoginUrls.check(Arrays.asList(TOKEN, TOKEN, AUTHORIZE, TOKEN, TOKEN, PAGE));
        List<List<String>> changed = new ArrayList<>();
        changed.add(Arrays.asList(TOKEN, TOKEN, AUTHORIZE, TOKEN, PAGE));
        changed.add(Arrays.asList(TOKEN, TOKEN, AUTHORIZE, AUTHORIZE, TOKEN, PAGE));
        changed.add(Arrays.asList(TOKEN, TOKEN, TOKEN, TOKEN, TOKEN, PAGE));
        changed.add(Arrays.asList(TOKEN, TOKEN, TOKEN + "?client_id=stock", TOKEN, TOKEN, PAGE));
        for (List<String> urls : changed) assertThrows(IllegalStateException.class, () -> LoginUrls.check(urls));
    }

    @Test
    public void movesTheUrlsToWwwWithTheClientId() {
        assertEquals("https://www.reddit.com/api/v1/access_token", LoginUrls.onWww(TOKEN, "ours"));
        assertEquals("https://www.reddit.com/api/v1/authorize.compact?client_id=ours&response_type=code", LoginUrls.onWww(AUTHORIZE, "ours"));
        assertNull(LoginUrls.onWww("https://www.reddit.com/api/v1/access_token", "ours"));
    }
}
