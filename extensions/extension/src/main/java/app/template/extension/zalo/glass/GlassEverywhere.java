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
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/** Glass dialogs, plus entrance animations for list rows, dialogs and screens. */
public final class GlassEverywhere {
    private GlassEverywhere() { }

    public static final String DIALOGS = "glass_all_dialogs";
    public static final String BLUR = "glass_all_blur";
    public static final String OPACITY = "glass_all_opacity";
    public static final String CORNER = "glass_all_corner";

    private static final Map<View, Boolean> DONE = new WeakHashMap<>();
    private static final Map<Activity, Boolean> HOOKED = new WeakHashMap<>();
    /** Each list's rows as of the previous frame; a row not in it has just appeared. */
    private static final Map<ViewGroup, Set<View>> LISTS = new WeakHashMap<>();

    public static void install(Context context) {
        try {
            if (!(context instanceof Application)) return;
            ((Application) context).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityResumed(Activity activity) { resumed(activity); }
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

    private static void resumed(Activity activity) {
        try {
            View decor = activity.getWindow().getDecorView();
            boolean first = HOOKED.put(activity, true) == null;
            if (first) {
                View content = activity.findViewById(android.R.id.content);
                if (content != null) content.post(() -> Motion.play(content, Motion.SCREEN));
                Runnable scan = () -> scan(activity, decor);
                ViewTreeObserver observer = decor.getViewTreeObserver();
                observer.addOnGlobalLayoutListener(() -> {
                    decor.removeCallbacks(scan);
                    decor.postDelayed(scan, 120);
                });
                observer.addOnWindowFocusChangeListener(focused -> {
                    if (!focused) decor.postDelayed(scan, 16);
                });
                observer.addOnPreDrawListener(() -> {
                    animateRows();
                    return true;
                });
            }
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "hook failed", failure);
        }
    }

    private static void animateRows() {
        try {
            for (Map.Entry<ViewGroup, Set<View>> entry : LISTS.entrySet()) {
                ViewGroup list = entry.getKey();
                if (list == null || !list.isShown()) continue;
                Set<View> before = entry.getValue();
                Set<View> now = Collections.newSetFromMap(new WeakHashMap<>());
                for (int i = 0; i < list.getChildCount(); i++) {
                    View row = list.getChildAt(i);
                    now.add(row);
                    // Tall children are pages, not rows.
                    if (!before.contains(row) && row.getHeight() < list.getHeight() / 2) Motion.play(row, Motion.ROWS);
                }
                entry.setValue(now);
            }
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassEverywhere", "rows failed", failure);
        }
    }

    private static boolean isList(View view) {
        for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().endsWith(".RecyclerView") || type == android.widget.AbsListView.class) return true;
        }
        return false;
    }

    private static void findLists(View view, int depth) {
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        if (isList(group) && !group.canScrollHorizontally(1) && !group.canScrollHorizontally(-1)) {
            if (!LISTS.containsKey(group)) LISTS.put(group, Collections.newSetFromMap(new WeakHashMap<>()));
            return;
        }
        if (depth > 18) return;
        for (int i = 0; i < group.getChildCount(); i++) findLists(group.getChildAt(i), depth + 1);
    }

    private static void scan(Activity activity, View decor) {
        try {
            findLists(decor, 0);
            SendMorph.scan(decor, 0);
            app.template.extension.zalo.navigation.DemoScreen.scan(activity, decor);
            DemoMode.scan(activity, decor);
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
        Motion.play(panel, Motion.DIALOG);
    }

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
}
