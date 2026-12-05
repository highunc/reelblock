package app.reelblock;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String BLOCK_REELS = "block_reels";
    static final String STRICT = "strict";
    static final String BLOCK_HOME = "block_home";
    static final String START_MESSAGES = "start_messages";
    static final String BLOCK_STORIES = "block_stories";

    private Prefs() {}

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }
}
