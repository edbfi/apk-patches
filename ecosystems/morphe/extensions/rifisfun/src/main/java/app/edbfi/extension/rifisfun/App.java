// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.extension.rifisfun;

import android.app.Application;
import android.content.Context;

/** The app's context, which the extension patch hands over first thing in {@code Application.onCreate}. */
public final class App {
    static final String TAG = "edbfi";

    private static volatile Context context;

    private App() {}

    public static void init(Application application) {
        context = application.getApplicationContext();
    }

    /**
     * The User-Agent the app sends Reddit, for requests the extension sends Reddit itself: ExtensionPatch.kt makes this
     * ask the app's own method for it, which Spoof client sets.
     */
    static native String redditUserAgent();

    /** rif's application context, or null before it started. */
    static Context context() {
        return context;
    }
}
