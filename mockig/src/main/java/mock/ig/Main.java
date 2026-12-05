package mock.ig;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class Main extends Activity {
    private FrameLayout content;
    private Button feed, clips, direct;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout tabs = new LinearLayout(this);
        feed = tab(tabs, R.id.feed_tab, "Home");
        clips = tab(tabs, R.id.clips_tab, "Reels");
        direct = tab(tabs, R.id.direct_tab, "DMs");
        root.addView(tabs);
        setContentView(root);
        show(feed);
    }

    private Button tab(LinearLayout tabs, int id, String text) {
        Button t = new Button(this);
        t.setId(id);
        t.setText(text);
        t.setOnClickListener(this::show);
        tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return t;
    }

    private int reloads;

    private void show(View tab) {
        if (tab == feed && feed.isSelected()) reloads++;
        feed.setSelected(tab == feed);
        clips.setSelected(tab == clips);
        direct.setSelected(tab == direct);
        content.removeAllViews();
        if (tab == clips) {
            content.addView(Viewer.pager(this, "REEL"));
        } else if (tab == direct) {
            content.addView(dms());
        } else {
            content.addView(home());
        }
    }

    private View home() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        android.widget.HorizontalScrollView tray = new android.widget.HorizontalScrollView(this);
        LinearLayout stories = new LinearLayout(this);
        for (int i = 0; i < 20; i++) {
            Button story = new Button(this);
            if (i == 0) story.setId(R.id.open_story);
            story.setText("story " + i);
            story.setOnClickListener(v -> startActivity(new Intent(this, Viewer.class).putExtra("story", true)));
            stories.addView(story);
        }
        tray.addView(stories);
        l.addView(tray);
        ScrollView feed = new ScrollView(this);
        LinearLayout posts = new LinearLayout(this);
        posts.setOrientation(LinearLayout.VERTICAL);
        posts.addView(label(reloads == 0 ? "HOME FEED" : "HOME FEED RELOADED"));
        TextView inlineReel = new TextView(this);
        inlineReel.setId(R.id.clips_video_container);
        inlineReel.setText("reel shown in feed");
        inlineReel.setPadding(40, 200, 40, 200);
        posts.addView(inlineReel);
        for (int i = 0; i < 60; i++) {
            TextView m = new TextView(this);
            m.setText("post " + i);
            m.setPadding(40, 60, 40, 60);
            posts.addView(m);
        }
        feed.addView(posts);
        l.addView(feed, new LinearLayout.LayoutParams(-1, 0, 1));
        return l;
    }

    private View dms() {
        ScrollView sv = new ScrollView(this);
        sv.setId(R.id.message_list);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(label("DM SCREEN"));
        Button open = new Button(this);
        open.setId(R.id.open_shared_reel);
        open.setText("Open reel a friend sent");
        open.setOnClickListener(v -> startActivity(new Intent(this, Viewer.class)));
        l.addView(open);
        for (int i = 0; i < 60; i++) {
            TextView m = new TextView(this);
            m.setText("message " + i);
            m.setPadding(40, 40, 40, 40);
            l.addView(m);
        }
        sv.addView(l);
        return sv;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setId(R.id.screen_label);
        t.setText(s);
        t.setTextSize(28);
        t.setPadding(40, 40, 40, 40);
        return t;
    }
}
