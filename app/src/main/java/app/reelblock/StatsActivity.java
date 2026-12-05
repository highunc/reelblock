package app.reelblock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class StatsActivity extends Activity {
    private static final int[] RANGES = {7, 14, 30, 90};
    private static final String RANGE = "stats_range";
    private static final int[] COLORS = {
            R.color.cat_tab, R.color.cat_opened, R.color.cat_home, R.color.cat_stories};
    private static final int[] NAMES = {
            R.string.cat_reels_tab, R.string.cat_reel_opened, R.string.cat_home, R.string.cat_stories};
    private static final int[] SHORT = {
            R.string.col_tab, R.string.col_opened, R.string.col_home, R.string.col_stories};

    private SharedPreferences prefs;
    private int range;
    private float dp;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.stats);
        dp = getResources().getDisplayMetrics().density;
        prefs = Prefs.get(this);
        range = prefs.getInt(RANGE, 7);

        LinearLayout tabs = findViewById(R.id.range);
        for (int r : RANGES) {
            TextView t = new TextView(this);
            t.setText(getString(R.string.range_days, r));
            t.setTextSize(15);
            t.setGravity(Gravity.CENTER);
            t.setTag(r);
            t.setOnClickListener(v -> {
                range = r;
                prefs.edit().putInt(RANGE, r).apply();
                render();
            });
            tabs.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }

        findViewById(R.id.clear).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(R.string.clear_confirm)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    Stats.clear(this);
                    render();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        LinearLayout tabs = findViewById(R.id.range);
        for (int i = 0; i < tabs.getChildCount(); i++) {
            TextView t = (TextView) tabs.getChildAt(i);
            boolean on = (int) t.getTag() == range;
            t.setTextColor(getColor(on ? R.color.accent : R.color.text_secondary));
            t.setTypeface(Typeface.create(on ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        }

        // Twice the range, so each period can be compared with the one before it.
        int[][] days = Stats.lastDays(this, Math.max(range * 2, 2));
        int[] now = new int[Stats.CATEGORIES], before = new int[Stats.CATEGORIES];
        int[] totals = new int[days.length];
        int nowTotal = 0, beforeTotal = 0;
        for (int d = 0; d < days.length; d++) {
            for (int cat = 0; cat < Stats.CATEGORIES; cat++) {
                int n = days[d][cat];
                totals[d] += n;
                if (d < range) now[cat] += n;
                else before[cat] += n;
            }
            if (d < range) nowTotal += totals[d];
            else beforeTotal += totals[d];
        }

        text(R.id.total, String.valueOf(nowTotal));
        text(R.id.total_caption, getString(R.string.total_caption, range));
        TextView compare = findViewById(R.id.compare);
        int pct = beforeTotal == 0 ? 0 : Math.round(Math.abs(nowTotal - beforeTotal) * 100f / beforeTotal);
        if (beforeTotal == 0) {
            compare.setText(getString(R.string.compare_none_before, range));
            compare.setTextColor(getColor(R.color.text_secondary));
        } else if (nowTotal == beforeTotal) {
            compare.setText(getString(R.string.compare_same, range));
            compare.setTextColor(getColor(R.color.text_secondary));
        } else {
            boolean fewer = nowTotal < beforeTotal;
            compare.setText(getString(fewer ? R.string.compare_fewer : R.string.compare_more,
                    pct, range, beforeTotal));
            compare.setTextColor(getColor(fewer ? R.color.accent : R.color.bad));
        }
        text(R.id.today, getString(R.string.stats_today, totals[0], totals[1]));

        LinearLayout categories = findViewById(R.id.categories);
        categories.removeAllViews();
        for (int cat = 0; cat < Stats.CATEGORIES; cat++) {
            if (cat > 0) categories.addView(divider());
            categories.addView(categoryRow(cat, now[cat], before[cat]));
        }

        int[][] shown = new int[range][];
        System.arraycopy(days, 0, shown, 0, range);
        int[] colors = new int[Stats.CATEGORIES];
        for (int cat = 0; cat < colors.length; cat++) colors[cat] = getColor(COLORS[cat]);
        ((Chart) findViewById(R.id.chart)).set(shown, colors, getColor(R.color.divider));
        LocalDate today = LocalDate.now();
        text(R.id.chart_from, today.minusDays(range - 1).format(DateTimeFormatter.ofPattern("d MMM")));

        TableLayout table = findViewById(R.id.table);
        table.removeAllViews();
        TableRow head = new TableRow(this);
        head.addView(cell(getString(R.string.col_day), R.color.text_secondary, false, false));
        for (int cat = 0; cat < Stats.CATEGORIES; cat++) {
            head.addView(cell(getString(SHORT[cat]), R.color.text_secondary, false, true));
        }
        head.addView(cell(getString(R.string.col_total), R.color.text_secondary, false, true));
        table.addView(head);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEE d MMM");
        for (int d = 0; d < range; d++) {
            TableRow row = new TableRow(this);
            row.addView(cell(today.minusDays(d).format(fmt), R.color.text, false, false));
            for (int n : days[d]) {
                row.addView(cell(n == 0 ? "\u2013" : String.valueOf(n),
                        n == 0 ? R.color.off : R.color.text, false, true));
            }
            row.addView(cell(String.valueOf(totals[d]), R.color.text, true, true));
            table.addView(row);
        }
    }

    private View categoryRow(int cat, int now, int before) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(48));

        View swatch = new View(this);
        swatch.setBackgroundColor(getColor(COLORS[cat]));
        row.addView(swatch, new LinearLayout.LayoutParams(px(10), px(10)));

        TextView name = label(getString(NAMES[cat]), R.color.text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginStart(px(12));
        row.addView(name, lp);

        TextView trend = label("", R.color.text_secondary);
        trend.setTextSize(14);
        if (before == 0 && now > 0) {
            trend.setText(R.string.trend_new);
        } else if (before > 0 && now == before) {
            trend.setText(R.string.trend_same);
        } else if (before > 0) {
            int pct = Math.round(Math.abs(now - before) * 100f / before);
            trend.setText(getString(now < before ? R.string.trend_down : R.string.trend_up, pct));
            trend.setTextColor(getColor(now < before ? R.color.accent : R.color.bad));
        }
        row.addView(trend);

        TextView count = label(String.valueOf(now), R.color.text);
        count.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        count.setGravity(Gravity.END);
        count.setMinWidth(px(48));
        row.addView(count);
        return row;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(getColor(R.color.divider));
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, px(1))));
        return v;
    }

    private TextView label(String s, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setTextColor(getColor(color));
        return t;
    }

    private TextView cell(String s, int color, boolean medium, boolean end) {
        TextView t = label(s, color);
        t.setTextSize(14);
        t.setPadding(end ? px(14) : 0, px(8), 0, px(8));
        t.setGravity(end ? Gravity.END : Gravity.START);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private void text(int id, String s) {
        ((TextView) findViewById(id)).setText(s);
    }

    private int px(float value) {
        return Math.round(value * dp);
    }

    /** Stacked bars, oldest day on the left, today on the right. */
    public static class Chart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int[][] days = new int[0][];
        private int[] colors = new int[0];
        private int axis;

        public Chart(Context c, AttributeSet a) {
            super(c, a);
        }

        void set(int[][] days, int[] colors, int axis) {
            this.days = days;
            this.colors = colors;
            this.axis = axis;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int n = days.length;
            if (n == 0) return;
            int max = 1;
            for (int[] day : days) {
                int sum = 0;
                for (int v : day) sum += v;
                max = Math.max(max, sum);
            }
            float line = Math.max(1, getResources().getDisplayMetrics().density);
            float w = getWidth() / (float) n, h = getHeight() - line;
            float gap = Math.min(w * 0.25f, 6 * line);
            for (int d = 0; d < n; d++) {
                float x = (n - 1 - d) * w, y = h;
                for (int cat = 0; cat < days[d].length; cat++) {
                    float part = days[d][cat] * h / max;
                    paint.setColor(colors[cat]);
                    canvas.drawRect(x + gap / 2, y - part, x + w - gap / 2, y, paint);
                    y -= part;
                }
            }
            paint.setColor(axis);
            canvas.drawRect(0, h, getWidth(), h + line, paint);
        }
    }
}
