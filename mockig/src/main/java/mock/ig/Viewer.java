package mock.ig;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class Viewer extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent().getBooleanExtra("story", false)) {
            FrameLayout f = new FrameLayout(this);
            f.setId(R.id.reel_viewer_root);
            TextView t = new TextView(this);
            t.setId(R.id.screen_label);
            t.setText("STORY VIEWER");
            t.setTextSize(28);
            t.setPadding(40, 200, 40, 40);
            f.addView(t);
            setContentView(f);
        } else {
            setContentView(pager(this, "SHARED REEL"));
        }
    }

    static View pager(Context c, String name) {
        ScrollView sv = new ScrollView(c);
        sv.setId(R.id.clips_viewer_view_pager);
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int h = c.getResources().getDisplayMetrics().heightPixels;
        for (int i = 1; i <= 20; i++) {
            TextView t = new TextView(c);
            if (i == 1) t.setId(R.id.screen_label);
            t.setText(name + " " + i);
            t.setTextSize(28);
            t.setPadding(40, 200, 40, 40);
            l.addView(t, new LinearLayout.LayoutParams(-1, h));
        }
        sv.addView(l);
        return sv;
    }
}
