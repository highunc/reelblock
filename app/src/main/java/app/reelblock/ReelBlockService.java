package app.reelblock;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.List;

/**
 * Closes Instagram's Reels viewer and stops home-feed scrolling, sending the user
 * to Messages. Only view IDs, the selected bottom tab and the size and scroll
 * distance of the scrolled list are inspected; no text, descriptions or media are
 * read, and nothing about the screen is stored or logged. Outside Instagram only
 * the package name of the foreground window is looked at, to notice leaving.
 */
public class ReelBlockService extends AccessibilityService {
    private static final String IG = "com.instagram.android";
    private static final String ID = IG + ":id/";

    // The full-screen Reels viewer (Instagram calls Reels "clips" internally).
    private static final String REEL_PAGER = "clips_viewer_view_pager";
    // Also used for reels shown inline in the home feed, so ignored while the Home tab is selected.
    private static final String[] REEL_VIEWER = {
            REEL_PAGER, "clips_video_container", "root_clips_layout", "clips_viewer_container"};
    private static final String[] REEL_PAGER_ONLY = {REEL_PAGER};
    private static final String REELS_TAB = "clips_tab";
    private static final String HOME_TAB = "feed_tab";
    // Messages: a bottom tab in current Instagram, a top-right inbox button in older versions.
    private static final String[] MESSAGES = {"direct_tab", "action_bar_inbox_button"};
    // Instagram calls Stories "reels" internally.
    private static final String[] STORY_VIEWER = {"reel_viewer_root", "reel_viewer_media_container"};

    private static final long CHECK_DELAY_MS = 120;
    private static final long COOLDOWN_MS = 600;
    private static final long HOME_COOLDOWN_MS = 1000;
    private static final long SCROLL_GRACE_MS = 800;
    private static final long SINGLE_REEL_LIMIT_MS = 5 * 60_000;
    private static final long ESCALATE_WINDOW_MS = 2500;
    private static final long SCROLL_WINDOW_MS = 1000;
    private static final long FOREGROUND_POLL_MS = 1000;
    private static final long MIN_AWAY_MS = 2000;
    private static final long OPEN_REDIRECT_WINDOW_MS = 4000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable check = this::check;
    private final Runnable foregroundPoll = this::pollForeground;
    private final Rect bounds = new Rect();
    private boolean checkPending;
    private SharedPreferences prefs;

    private long cooldownUntil;
    private long viewerSince;
    private long lastBlock;
    private int streak;
    private long lastToast;

    private long scrollWindowStart;
    private int scrolledDown;
    private int scrollEvents;

    private boolean igForeground;
    private int foregroundMisses;
    private long awaySince;
    private long openRedirectUntil;

    @Override
    protected void onServiceConnected() {
        prefs = Prefs.get(this);
        // A service (re)started while Instagram is already open must not count as opening it.
        handler.removeCallbacks(foregroundPoll);
        awaySince = SystemClock.uptimeMillis();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        igForeground = root != null && IG.contentEquals(String.valueOf(root.getPackageName()));
        foregroundMisses = 0;
        if (igForeground) handler.postDelayed(foregroundPoll, FOREGROUND_POLL_MS);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (prefs == null || !IG.contentEquals(String.valueOf(event.getPackageName()))) return;
        if (!igForeground) onMaybeOpened();
        if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            onScroll(event);
            return;
        }
        if (!checkPending) {
            checkPending = true;
            handler.postDelayed(check, CHECK_DELAY_MS);
        }
    }

    private void onScroll(AccessibilityEvent event) {
        long now = SystemClock.uptimeMillis();
        if (now < cooldownUntil) return;
        AccessibilityNodeInfo node = event.getSource();
        if (viewerSince == 0) {
            if (prefs.getBoolean(Prefs.BLOCK_HOME, true)) onHomeScroll(event, node);
            return;
        }
        if (now - viewerSince < SCROLL_GRACE_MS) return;
        if (!prefs.getBoolean(Prefs.BLOCK_REELS, true)) return;
        AccessibilityNodeInfo active = getRootInActiveWindow();
        boolean pagerOnly = active != null && homeTabSelected(active);
        for (int depth = 0; node != null && depth < 4; depth++) {
            if (isReelViewerId(node.getViewIdResourceName(), pagerOnly)) {
                block(null, false, Stats.REEL_OPENED);
                return;
            }
            node = node.getParent();
        }
    }

    /** A real downward scroll of the main list while the Home tab is selected: go to Messages. */
    private void onHomeScroll(AccessibilityEvent event, AccessibilityNodeInfo list) {
        if (list == null || !list.isScrollable()) return;
        // The stories row is a short horizontal list; the feed fills most of the screen.
        list.getBoundsInScreen(bounds);
        int screen = getResources().getDisplayMetrics().heightPixels;
        if (bounds.height() < screen / 2) return;
        if (!scrolledDown(event, screen)) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !homeTabSelected(root)) return;
        // Not the Home tab: tapping it makes Instagram reload the feed.
        if (!openMessages(root)) list.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        scrolledDown = 0;
        scrollEvents = 0;
        cooldownUntil = SystemClock.uptimeMillis() + HOME_COOLDOWN_MS;
        Stats.record(this, Stats.HOME_FEED);
        toast(R.string.toast_home);
    }

    /** Ignores the scroll events Instagram sends on its own (refresh, autoplay, layout changes). */
    private boolean scrolledDown(AccessibilityEvent event, int screen) {
        long now = SystemClock.uptimeMillis();
        if (now - scrollWindowStart > SCROLL_WINDOW_MS) {
            scrollWindowStart = now;
            scrolledDown = 0;
            scrollEvents = 0;
        }
        int dx = 0, dy = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            dx = event.getScrollDeltaX();
            dy = event.getScrollDeltaY();
        }
        if (dy != 0 || dx != 0) {
            if (dy > 0) scrolledDown += dy;
            return scrolledDown > screen / 12;
        }
        // No distance reported (Android 8, or a list that does not report it):
        // the first item has scrolled off, or several scroll events arrive in a row.
        if (event.getFromIndex() > 0) return true;
        return event.getFromIndex() < 0 && ++scrollEvents >= 3;
    }

    /** Instagram came to the foreground: if it was away for a moment, start on Messages. */
    private void onMaybeOpened() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !IG.contentEquals(String.valueOf(root.getPackageName()))) return;
        long now = SystemClock.uptimeMillis();
        igForeground = true;
        foregroundMisses = 0;
        handler.postDelayed(foregroundPoll, FOREGROUND_POLL_MS);
        if (now - awaySince >= MIN_AWAY_MS && prefs.getBoolean(Prefs.START_MESSAGES, true)) {
            openRedirectUntil = now + OPEN_REDIRECT_WINDOW_MS;
        }
    }

    private void pollForeground() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && IG.contentEquals(String.valueOf(root.getPackageName()))) {
            foregroundMisses = 0;
        } else if (++foregroundMisses >= 2) {
            igForeground = false;
            awaySince = SystemClock.uptimeMillis();
            openRedirectUntil = 0;
            viewerSince = 0;
            return;
        }
        handler.postDelayed(foregroundPoll, FOREGROUND_POLL_MS);
    }

    private void check() {
        checkPending = false;
        long now = SystemClock.uptimeMillis();
        if (now < cooldownUntil) return;
        boolean blockReels = prefs.getBoolean(Prefs.BLOCK_REELS, true);
        boolean blockStories = prefs.getBoolean(Prefs.BLOCK_STORIES, false);
        boolean opening = now < openRedirectUntil;
        if (!blockReels && !blockStories && !opening) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !IG.contentEquals(String.valueOf(root.getPackageName()))) {
            viewerSince = 0;
            return;
        }
        boolean onHome = homeTabSelected(root);

        if (opening) {
            if (onHome && !anyVisible(root, STORY_VIEWER) && !anyVisible(root, REEL_PAGER_ONLY)) {
                if (openMessages(root)) {
                    openRedirectUntil = 0;
                    cooldownUntil = now + COOLDOWN_MS;
                    return;
                }
            } else if (!onHome && tabSelected(root, MESSAGES[0])) {
                openRedirectUntil = 0;
            }
            recheck(CHECK_DELAY_MS * 3);
        }

        if (blockStories && anyVisible(root, STORY_VIEWER)) {
            block(root, false, Stats.STORIES);
            return;
        }
        if (!blockReels) return;

        boolean tabSelected = reelsTabSelected(root);
        boolean viewer = anyVisible(root, onHome ? REEL_PAGER_ONLY : REEL_VIEWER);
        if (!viewer && !tabSelected) {
            viewerSince = 0;
            return;
        }
        if (viewerSince == 0) viewerSince = now;
        if (tabSelected
                || prefs.getBoolean(Prefs.STRICT, false)
                || now - viewerSince > SINGLE_REEL_LIMIT_MS) {
            block(root, tabSelected, tabSelected ? Stats.REELS_TAB : Stats.REEL_OPENED);
        }
    }

    private void block(AccessibilityNodeInfo root, boolean inReelsTab, int category) {
        long now = SystemClock.uptimeMillis();
        streak = now - lastBlock < ESCALATE_WINDOW_MS ? streak + 1 : 1;
        lastBlock = now;
        cooldownUntil = now + COOLDOWN_MS;
        viewerSince = 0;

        // In the Reels tab switch to Messages (Home if that is missing); elsewhere press Back.
        // If Instagram keeps showing Reels anyway, leave the app.
        if (root == null) root = getRootInActiveWindow();
        if (streak >= 4) {
            performGlobalAction(GLOBAL_ACTION_HOME);
        } else if (!((inReelsTab || streak >= 2) && (openMessages(root) || click(root, HOME_TAB)))) {
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
        openRedirectUntil = 0;

        Stats.record(this, category);
        toast(R.string.toast_blocked);
        recheck(COOLDOWN_MS + CHECK_DELAY_MS);
    }

    private void recheck(long delay) {
        if (!checkPending) {
            checkPending = true;
            handler.postDelayed(check, delay);
        }
    }

    private void toast(int text) {
        long now = SystemClock.uptimeMillis();
        if (now - lastToast > 4000) {
            lastToast = now;
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean openMessages(AccessibilityNodeInfo root) {
        for (String id : MESSAGES) {
            if (click(root, id)) return true;
        }
        return false;
    }

    private static boolean click(AccessibilityNodeInfo root, String id) {
        if (root == null) return false;
        for (AccessibilityNodeInfo n : find(root, id)) {
            if (!n.isVisibleToUser()) continue;
            for (int depth = 0; n != null && depth < 3; depth++) {
                if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                n = n.getParent();
            }
        }
        return false;
    }

    private static boolean reelsTabSelected(AccessibilityNodeInfo root) {
        return tabSelected(root, REELS_TAB);
    }

    private static boolean homeTabSelected(AccessibilityNodeInfo root) {
        return tabSelected(root, HOME_TAB);
    }

    private static boolean tabSelected(AccessibilityNodeInfo root, String tab) {
        for (AccessibilityNodeInfo n : find(root, tab)) {
            if (n.isVisibleToUser() && n.isSelected()) return true;
        }
        return false;
    }

    private static boolean anyVisible(AccessibilityNodeInfo root, String[] ids) {
        for (String id : ids) {
            for (AccessibilityNodeInfo n : find(root, id)) {
                if (n.isVisibleToUser()) return true;
            }
        }
        return false;
    }

    private static List<AccessibilityNodeInfo> find(AccessibilityNodeInfo root, String id) {
        return root.findAccessibilityNodeInfosByViewId(ID + id);
    }

    private static boolean isReelViewerId(String fullId, boolean pagerOnly) {
        if (fullId == null || !fullId.startsWith(ID)) return false;
        String name = fullId.substring(ID.length());
        for (String id : pagerOnly ? REEL_PAGER_ONLY : REEL_VIEWER) {
            if (id.equals(name)) return true;
        }
        return false;
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        handler.removeCallbacks(check);
        handler.removeCallbacks(foregroundPoll);
        super.onDestroy();
    }
}
