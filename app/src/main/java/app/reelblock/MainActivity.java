package app.reelblock;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        prefs = Prefs.get(this);

        findViewById(R.id.open_settings).setOnClickListener(
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        findViewById(R.id.view_stats).setOnClickListener(
                v -> startActivity(new Intent(this, StatsActivity.class)));

        Switch strict = findViewById(R.id.strict);
        bind(R.id.block_reels, Prefs.BLOCK_REELS, true);
        bind(R.id.strict, Prefs.STRICT, false);
        bind(R.id.block_home, Prefs.BLOCK_HOME, true);
        bind(R.id.start_messages, Prefs.START_MESSAGES, true);
        bind(R.id.block_stories, Prefs.BLOCK_STORIES, false);
        strict.setEnabled(prefs.getBoolean(Prefs.BLOCK_REELS, true));
        ((Switch) findViewById(R.id.block_reels)).setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean(Prefs.BLOCK_REELS, on).apply();
            strict.setEnabled(on);
        });
    }

    private void bind(int id, String key, boolean def) {
        Switch s = findViewById(id);
        s.setChecked(prefs.getBoolean(key, def));
        s.setOnCheckedChangeListener((b, on) -> prefs.edit().putBoolean(key, on).apply());
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = serviceEnabled();
        ((TextView) findViewById(R.id.status)).setText(on ? R.string.status_on : R.string.status_off);
        findViewById(R.id.status_dot).setBackgroundTintList(
                ColorStateList.valueOf(getColor(on ? R.color.accent : R.color.bad)));
        findViewById(R.id.setup).setVisibility(on ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.count)).setText(String.valueOf(todayTotal()));
        ((TextView) findViewById(R.id.count_caption)).setText(R.string.count_caption);
    }

    private int todayTotal() {
        int sum = 0;
        for (int n : Stats.lastDays(this, 1)[0]) sum += n;
        return sum;
    }

    private boolean serviceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(this, ReelBlockService.class);
        TextUtils.SimpleStringSplitter split = new TextUtils.SimpleStringSplitter(':');
        split.setString(enabled);
        while (split.hasNext()) {
            if (me.equals(ComponentName.unflattenFromString(split.next()))) return true;
        }
        return false;
    }
}
