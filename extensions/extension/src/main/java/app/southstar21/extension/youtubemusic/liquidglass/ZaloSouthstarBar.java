// Ours, not southstar21's: hands Zalo's tab row to their unchanged LiquidGlassController.
package app.southstar21.extension.youtubemusic.liquidglass;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

public final class ZaloSouthstarBar {
    private ZaloSouthstarBar() { }

    /** Returns the view now holding the bar, placed at the bottom of {@code frame}. */
    public static View attach(FrameLayout frame, ViewGroup tabBar, View[] tabs, View pager, Runnable hold)
            throws ReflectiveOperationException {
        java.lang.reflect.Method current = pager.getClass().getMethod("getCurrentItem");
        ViewGroup strip = (ViewGroup) tabs[0].getParent();
        ViewGroup bar;
        if (strip != tabBar && strip.getParent() == tabBar && tabBar.indexOfChild(strip) == 0) {
            bar = tabBar;
            ((ViewGroup) tabBar.getParent()).removeView(tabBar);
        } else {
            // Their controller wants the row of tabs as the first child of the bar.
            ((ViewGroup) strip.getParent()).removeView(strip);
            bar = new FrameLayout(tabBar.getContext());
            bar.addView(strip, new FrameLayout.LayoutParams(-1, -1));
        }
        float density = frame.getResources().getDisplayMetrics().density;
        frame.addView(bar, new FrameLayout.LayoutParams(-1, Math.round(64 * density), android.view.Gravity.BOTTOM));
        frame.getViewTreeObserver().addOnPreDrawListener(() -> {
            try {
                int page = (Integer) current.invoke(pager);
                // Any other child of the row must not claim the selection either.
                for (int i = 0; i < strip.getChildCount(); i++) {
                    View child = strip.getChildAt(i);
                    if (java.util.Arrays.asList(tabs).indexOf(child) >= 0) continue;
                    if (child.isSelected()) child.setSelected(false);
                    if (child.isActivated()) child.setActivated(false);
                }
                for (int i = 0; i < tabs.length; i++) {
                    if (tabs[i].isSelected() != (i == page)) tabs[i].setSelected(i == page);
                    if (i != page && tabs[i].isActivated()) tabs[i].setActivated(false);
                }
            } catch (ReflectiveOperationException ignored) {
                // The pager was proven to have this method above.
            }
            return true;
        });
        LiquidGlassController controller = new LiquidGlassController(bar, null, true);
        controller.install();
        View lens = controller.lens();
        float[] start = new float[2];
        Runnable held = hold::run;
        lens.setOnTouchListener((view, event) -> {
            int what = event.getActionMasked();
            if (what == MotionEvent.ACTION_DOWN && event.getX() > view.getWidth() * (tabs.length - 1f) / tabs.length) {
                start[0] = event.getX();
                view.postDelayed(held, 600);
            } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL
                    || what == MotionEvent.ACTION_MOVE && Math.abs(event.getX() - start[0]) > 16 * density) {
                view.removeCallbacks(held);
            }
            return false;
        });
        return bar;
    }
}
