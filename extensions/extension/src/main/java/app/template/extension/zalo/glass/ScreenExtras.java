package app.template.extension.zalo.glass;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/** Opt-in window options: privacy screen, keep awake and the display's highest refresh rate. */
public final class ScreenExtras {
    private ScreenExtras() { }

    public static final String PRIVACY = "screen_privacy";
    public static final String AWAKE = "screen_awake";
    public static final String GRAY = "screen_gray";
    public static final String WARM = "screen_warm";
    public static final String IMMERSIVE = "screen_immersive";
    public static final String SMOOTH = "screen_high_refresh";

    public static void install(Context context) {
        try {
            if (!(context instanceof Application)) return;
            ((Application) context).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityResumed(Activity activity) { apply(activity); }
                @Override public void onActivityCreated(Activity activity, Bundle state) { }
                @Override public void onActivityStarted(Activity activity) { }
                @Override public void onActivityPaused(Activity activity) { }
                @Override public void onActivityStopped(Activity activity) { }
                @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
                @Override public void onActivityDestroyed(Activity activity) { }
            });
            app.template.extension.zalo.buglog.Hits.screenExtras();
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.e(Patch.SCREEN_EXTRAS, "ScreenExtras", "install failed", failure);
        }
    }

    @SuppressWarnings("deprecation")
    private static void apply(Activity activity) {
        try {
            Window window = activity.getWindow();
            // Only added when enabled, so flags Zalo sets itself are never cleared.
            if (NezumiPrefs.bool(activity, PRIVACY, false)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (NezumiPrefs.bool(activity, AWAKE, false)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            boolean gray = NezumiPrefs.bool(activity, GRAY, false);
            boolean warm = NezumiPrefs.bool(activity, WARM, false);
            if (gray || warm) {
                android.graphics.ColorMatrix matrix = new android.graphics.ColorMatrix();
                if (gray) matrix.setSaturation(0f);
                if (warm) {
                    android.graphics.ColorMatrix tint = new android.graphics.ColorMatrix();
                    tint.setScale(1f, 0.88f, 0.68f, 1f);
                    matrix.postConcat(tint);
                }
                android.graphics.Paint paint = new android.graphics.Paint();
                paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(matrix));
                window.getDecorView().setLayerType(android.view.View.LAYER_TYPE_HARDWARE, paint);
            }
            if (NezumiPrefs.bool(activity, IMMERSIVE, false)
                    && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R
                    && window.getInsetsController() != null) {
                window.getInsetsController().setSystemBarsBehavior(
                    android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                window.getInsetsController().hide(android.view.WindowInsets.Type.navigationBars());
            }
            if (NezumiPrefs.bool(activity, SMOOTH, false)) {
                Display display = window.getWindowManager().getDefaultDisplay();
                float best = 0f;
                for (Display.Mode mode : display.getSupportedModes()) best = Math.max(best, mode.getRefreshRate());
                WindowManager.LayoutParams params = window.getAttributes();
                params.preferredRefreshRate = best;
                window.setAttributes(params);
            }
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.SCREEN_EXTRAS, "ScreenExtras", "apply failed", failure);
        }
    }
}
