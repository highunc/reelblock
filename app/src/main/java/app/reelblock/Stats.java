package app.reelblock;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;

/** Per-day counts of blocked attempts, by category. Kept on the device only. */
final class Stats {
    static final int REELS_TAB = 0, REEL_OPENED = 1, HOME_FEED = 2, STORIES = 3;
    static final int CATEGORIES = 4;
    private static final int KEEP_DAYS = 200;
    private static final String PRUNED = "pruned";

    private Stats() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("stats", Context.MODE_PRIVATE);
    }

    private static String key(LocalDate day, int category) {
        return day + "|" + category;
    }

    static void record(Context c, int category) {
        SharedPreferences p = prefs(c);
        LocalDate today = LocalDate.now();
        String k = key(today, category);
        SharedPreferences.Editor e = p.edit().putInt(k, p.getInt(k, 0) + 1);
        if (!today.toString().equals(p.getString(PRUNED, null))) {
            e.putString(PRUNED, today.toString());
            String cutoff = today.minusDays(KEEP_DAYS).toString();
            for (String old : p.getAll().keySet()) {
                // ISO dates sort as text.
                if (old.contains("|") && old.compareTo(cutoff) < 0) e.remove(old);
            }
        }
        e.apply();
    }

    /** counts[d][category] for the last {@code days} days; index 0 is today. */
    static int[][] lastDays(Context c, int days) {
        SharedPreferences p = prefs(c);
        LocalDate today = LocalDate.now();
        int[][] out = new int[days][CATEGORIES];
        for (int d = 0; d < days; d++) {
            for (int cat = 0; cat < CATEGORIES; cat++) {
                out[d][cat] = p.getInt(key(today.minusDays(d), cat), 0);
            }
        }
        return out;
    }

    static void clear(Context c) {
        prefs(c).edit().clear().apply();
    }
}
