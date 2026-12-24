package app.template.extension.zalo.glass;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/**
 * App-wide glass: dialogs get a frosted window with a lit rim, and every small control swells and springs back under the finger.
 */
public final class GlassEverywhere {
    private GlassEverywhere() { }

    public static final String DIALOGS = "glass_all_dialogs";
    public static final String HEADERS = "glass_all_headers";
    public static final String CONTROLS = "glass_all_controls";
    public static final String PHYSICS = "glass_all_physics";
    public static final String BLUR = "glass_all_blur";
    public static final String OPACITY = "glass_all_opacity";
    public static final String CORNER = "glass_all_corner";
    public static final String BOUNCE = "glass_all_bounce";

    private static final Map<View, Boolean> DONE = new WeakHashMap<>();
    private static final Map<Activity, Boolean> HOOKED = new WeakHashMap<>();

    public static void install(Context context) {
        try {
            if (!(context instanceof Application)) return;
            ((Application) context).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityResumed(Activity activity) { hook(activity); }
                @Override public void onActivityCreated(Activity activity, Bundle state) { }
                @Override public void onActivityStarted(Activity activity) { }
                @Override public void onActivityPaused(Activity activity) { }
                @Override public void onActivityStopped(Activity activity) { }
                @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
                @Override public void onActivityDestroyed(Activity activity) { }
            });
            app.template.extension.zalo.buglog.Hits.liquidGlassEverywhere();
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.e(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "install failed", failure);
        }
    }

    private static void hook(Activity activity) {
        if (HOOKED.put(activity, true) != null) return;
        try {
            Window window = activity.getWindow();
            window.setCallback(new TouchCallback(window.getCallback()));
            View decor = window.getDecorView();
            Runnable scan = () -> scan(activity, decor);
            ViewTreeObserver observer = decor.getViewTreeObserver();
            // Debounced: layouts arrive in bursts while lists scroll.
            observer.addOnGlobalLayoutListener(() -> {
                decor.removeCallbacks(scan);
                decor.postDelayed(scan, 120);
            });
            // A dialog window takes focus from the Activity.
            observer.addOnWindowFocusChangeListener(focused -> {
                if (!focused) decor.postDelayed(scan, 16);
            });
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "hook failed", failure);
        }
    }

    private static void scan(Activity activity, View decor) {
        try {
            if (NezumiPrefs.bool(activity, HEADERS, true)) GlassHeaders.scan(decor);
            if (NezumiPrefs.bool(activity, CONTROLS, true)) GlassControls.scan(decor, 0);
            if (NezumiPrefs.bool(activity, DIALOGS, true)) {
                for (View root : windowRoots()) {
                    if (root != decor) styleWindow(root);
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "scan failed", failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<View> windowRoots() {
        try {
            Class<?> type = Class.forName("android.view.WindowManagerGlobal");
            Object global = type.getMethod("getInstance").invoke(null);
            Field views = type.getDeclaredField("mViews");
            views.setAccessible(true);
            return new ArrayList<>((List<View>) views.get(global));
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            return new ArrayList<>();
        }
    }

    private static void styleWindow(View root) {
        if (!(root.getLayoutParams() instanceof WindowManager.LayoutParams) || DONE.containsKey(root)) return;
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) root.getLayoutParams();
        // Dialogs only: toasts, popups and Activities keep their own look.
        if (params.type != WindowManager.LayoutParams.TYPE_APPLICATION) return;
        View panel = firstPanel(root, 0);
        if (panel == null) return;
        DONE.put(root, true);
        Context context = root.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        panel.setBackground(surface(context, NezumiPrefs.integer(context, CORNER, 28) * density));
        panel.setClipToOutline(true);
        boolean fullScreen = params.width == ViewGroup.LayoutParams.MATCH_PARENT
            && params.height == ViewGroup.LayoutParams.MATCH_PARENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !fullScreen) {
            params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            params.setBlurBehindRadius(Math.round(NezumiPrefs.integer(context, BLUR, 24) * density));
            ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(root, params);
        }
        panel.setScaleX(0.9f);
        panel.setScaleY(0.9f);
        springTo(panel, 1f);
    }

    /** The first view below a window root that paints a solid or shaped background. */
    private static View firstPanel(View view, int depth) {
        Drawable background = view.getBackground();
        if (depth > 0 && view.getWidth() > 0 && (background instanceof GradientDrawable
                || background instanceof ColorDrawable && ((ColorDrawable) background).getAlpha() == 255)) {
            return view;
        }
        if (depth > 6 || !(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = firstPanel(group.getChildAt(i), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static Drawable surface(Context context, float radius) {
        boolean dark = (context.getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int alpha = Math.max(40, Math.min(100, NezumiPrefs.integer(context, OPACITY, 72))) * 255 / 100;
        int base = dark ? 0x121212 : 0xFAFAFA;
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {
            alpha << 24 | (dark ? 0x2A2A2A : 0xFFFFFF), alpha << 24 | base, alpha << 24 | base});
        glass.setCornerRadius(radius);
        glass.setStroke(Math.max(1, Math.round(context.getResources().getDisplayMetrics().density * 0.7f)),
            dark ? 0x40FFFFFF : 0x80FFFFFF);
        return glass;
    }

    private static void springTo(View view, float target) {
        app.template.extension.zalo.navigation.liquidglass.Spring spring =
            new app.template.extension.zalo.navigation.liquidglass.Spring(300f,
                1f - NezumiPrefs.integer(view.getContext(), BOUNCE, 50) / 125f);
        spring.value = view.getScaleX();
        Object token = new Object();
        view.setTag(TOKEN, token);
        view.postOnAnimation(new Runnable() {
            @Override public void run() {
                // A newer press or release takes over this view.
                if (view.getTag(TOKEN) != token) return;
                spring.step(target, 1f / 60f);
                boolean done = spring.settled(target);
                view.setScaleX(done ? target : spring.value);
                view.setScaleY(done ? target : spring.value);
                if (!done && view.isAttachedToWindow()) view.postOnAnimation(this);
            }
        });
    }

    /** A view tag key needs an application-style resource id. */
    private static final int TOKEN = 0x7E5A0001;

    private static View clickableAt(View view, float x, float y) {
        if (view.getVisibility() != View.VISIBLE) return null;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        if (x < at[0] || y < at[1] || x >= at[0] + view.getWidth() || y >= at[1] + view.getHeight()) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View found = clickableAt(group.getChildAt(i), x, y);
                if (found != null) return found;
            }
        }
        float density = view.getResources().getDisplayMetrics().density;
        // Small controls only; swelling a whole list row or page reads as a glitch.
        return view.isClickable() && view.getHeight() <= 72 * density && view.getWidth() <= 360 * density
            ? view : null;
    }

    /** LiquidButton's press: 4dp swell, a tanh-damped pull toward the finger and a glow under it. */
    /** Lets a swelling button draw past its containers instead of being cut at their edges. */
    private static void unclip(View view) {
        android.view.ViewParent parent = view.getParent();
        for (int level = 0; level < 3 && parent instanceof ViewGroup; level++) {
            if (((ViewGroup) parent).canScrollVertically(1) || ((ViewGroup) parent).canScrollVertically(-1)) return;
            ((ViewGroup) parent).setClipChildren(false);
            ((ViewGroup) parent).setClipToPadding(false);
            parent = parent.getParent();
        }
    }

    private static final class TouchCallback extends ForwardingCallback {
        private View held;
        private float downX;
        private float downY;
        private float baseX;
        private float baseY;
        private GradientDrawable glow;
        private float startX, startY;

        TouchCallback(Window.Callback target) {
            super(target);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            try {
                press(event);
            } catch (RuntimeException | LinkageError failure) {
                NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "touch failed", failure);
            }
            return super.dispatchTouchEvent(event);
        }

        private void press(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN && target instanceof Activity
                    && NezumiPrefs.bool((Activity) target, PHYSICS, true)) {
                held = clickableAt(((Activity) target).getWindow().getDecorView(), event.getRawX(), event.getRawY());
                if (held == null || held.getHeight() <= 0) return;
                startX = event.getRawX();
                startY = event.getRawY();
                baseX = held.getTranslationX();
                baseY = held.getTranslationY();
                float density = held.getResources().getDisplayMetrics().density;
                int[] at = new int[2];
                held.getLocationOnScreen(at);
                glow = new GradientDrawable();
                glow.setShape(GradientDrawable.RECTANGLE);
                glow.setCornerRadius(held.getHeight() / 2f);
                glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                glow.setColors(new int[] {0x40FFFFFF, 0x10FFFFFF});
                glow.setGradientRadius(Math.max(1f, Math.min(held.getWidth(), held.getHeight()) * 1.5f));
                glow.setGradientCenter((startX - at[0]) / held.getWidth(), (startY - at[1]) / held.getHeight());
                glow.setBounds(0, 0, held.getWidth(), held.getHeight());
                held.getOverlay().add(glow);
                android.view.ViewParent parent = held.getParent();
                for (int level = 0; level < 3 && parent instanceof ViewGroup; level++, parent = parent.getParent()) {
                    if (((ViewGroup) parent).canScrollVertically(1) || ((ViewGroup) parent).canScrollVertically(-1)) return;
            ((ViewGroup) parent).setClipChildren(false);
                }
                unclip(held);
                springTo(held, 1f + Math.min(0.2f, 4f * density / held.getHeight()));
            } else if (held != null && action == MotionEvent.ACTION_MOVE) {
                float max = Math.max(1, Math.min(held.getWidth(), held.getHeight()));
                held.setTranslationX(baseX + max * (float) Math.tanh(0.05f * (event.getRawX() - startX) / max));
                held.setTranslationY(baseY + max * (float) Math.tanh(0.05f * (event.getRawY() - startY) / max));
            } else if (held != null && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
                held.getOverlay().remove(glow);
                held.setTranslationX(baseX);
                held.setTranslationY(baseY);
                springTo(held, 1f);
                held = null;
            }
        }
    }
}
