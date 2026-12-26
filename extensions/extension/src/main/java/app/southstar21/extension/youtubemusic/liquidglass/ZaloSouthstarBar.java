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
            bar.addView(strip, new FrameLayout.LayoutParams(-1, -2));
        }
        float density = frame.getResources().getDisplayMetrics().density;
        int dimen = frame.getResources().getIdentifier("height_tab_main", "dimen", frame.getContext().getPackageName());
        int tabHeight = dimen != 0 ? frame.getResources().getDimensionPixelSize(dimen) : Math.round(52 * density);
        ViewGroup.LayoutParams stripLp = strip.getLayoutParams();
        if (stripLp != null) {
            stripLp.height = tabHeight;
            strip.setLayoutParams(stripLp);
        } else {
            strip.setLayoutParams(new FrameLayout.LayoutParams(-1, tabHeight));
        }
        // WRAP_CONTENT lets LiquidGlassController's strip padding grow the bar instead of shrinking the tabs.
        frame.addView(bar, new FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM));
        LiquidGlassController controller = new LiquidGlassController(bar, null, true);
        controller.setZaloMode(() -> {
            try {
                int page = (Integer) current.invoke(pager);
                return Math.max(0, Math.min(tabs.length - 1, page));
            } catch (ReflectiveOperationException ignored) {
                return 0;
            }
        });
        controller.install();
        app.template.extension.zalo.navigation.TabLabels.attach(bar, tabs);
        View lens = controller.lens();
        // Their controller re-captures on layout changes and touches, else once a second, and a
        // scrolling list triggers neither. Re-capture on every screen frame while the bar is shown.
        java.lang.reflect.Field glassField = LiquidGlassController.class.getDeclaredField("glass");
        java.lang.reflect.Field blurField = LiquidGlassController.class.getDeclaredField("bottomBlur");
        glassField.setAccessible(true);
        blurField.setAccessible(true);
        android.view.Choreographer.FrameCallback live = new android.view.Choreographer.FrameCallback() {
            @Override public void doFrame(long nanos) {
                if (!bar.isAttachedToWindow()) return;
                try {
                    if (bar.isShown() && bar.getWindowVisibility() == View.VISIBLE) {
                        ((LiquidGlassDrawable) glassField.get(controller)).refreshBackdrop();
                        EdgeBlurView blur = (EdgeBlurView) blurField.get(controller);
                        if (blur != null) blur.refreshBackdrop();
                        lens.invalidate();
                    }
                } catch (IllegalAccessException impossible) {
                    return;
                }
                android.view.Choreographer.getInstance().postFrameCallback(this);
            }
        };
        bar.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                android.view.Choreographer.getInstance().postFrameCallback(live);
            }
            @Override public void onViewDetachedFromWindow(View view) {
                android.view.Choreographer.getInstance().removeFrameCallback(live);
            }
        });
        if (bar.isAttachedToWindow()) android.view.Choreographer.getInstance().postFrameCallback(live);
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
