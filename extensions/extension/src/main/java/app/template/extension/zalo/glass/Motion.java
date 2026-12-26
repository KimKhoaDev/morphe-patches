package app.template.extension.zalo.glass;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.animation.AnticipateOvershootInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

import app.template.extension.zalo.settings.NezumiPrefs;

/** Entrance animations built from an effect, a motion curve and a speed: 18 x 6 x 2 presets. */
final class Motion {
    private Motion() { }

    static final String[] EFFECTS = {"Off", "Fade", "Slide up", "Slide down", "Slide left", "Slide right",
        "Zoom in", "Zoom out", "Pop", "Flip X", "Flip Y", "Rotate", "Swing", "Blur", "Blur zoom",
        "Blur slide", "Liquid stretch", "Jelly", "Drop"};
    static final String[] CURVES = {"Spring", "Bouncy", "Smooth", "Overshoot", "Decelerate", "Anticipate"};
    static final String[] SPEEDS = {"Normal", "Slow"};

    static final String ROWS = "motion_rows";
    static final String DIALOG = "motion_dialog";
    static final String SCREEN = "motion_screen";
    private static final int RUNNING = 0x7E5A0002;

    static int defaultEffect(String target) {
        return ROWS.equals(target) ? 16 : DIALOG.equals(target) ? 8 : 14;
    }

    private static TimeInterpolator curve(int index) {
        switch (index) {
            case 0: return t -> (float) (1 - Math.exp(-6 * t) * Math.cos(9 * t));
            case 1: return t -> (float) (1 - Math.exp(-4 * t) * Math.cos(16 * t));
            case 2: return new PathInterpolator(0.4f, 0f, 0.2f, 1f);
            case 3: return new OvershootInterpolator(2f);
            case 4: return new DecelerateInterpolator(2f);
            default: return new AnticipateOvershootInterpolator(1.2f);
        }
    }

    /** Finishes any entrance animation on the view so another can take over. */
    static void cancel(View view) {
        Object running = view.getTag(RUNNING);
        if (running instanceof ValueAnimator) ((ValueAnimator) running).end();
    }

    static void play(View view, String target) {
        Context context = view.getContext();
        int effect = NezumiPrefs.integer(context, target + "_effect", defaultEffect(target));
        if (effect <= 0 || effect >= EFFECTS.length) return;
        int curve = NezumiPrefs.integer(context, target + "_curve", 0);
        long duration = NezumiPrefs.integer(context, target + "_speed", 0) == 0 ? 380 : 650;
        Object old = view.getTag(RUNNING);
        if (old instanceof ValueAnimator) ((ValueAnimator) old).end();
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(duration);
        animator.setInterpolator(curve(curve));
        animator.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            boolean end = a.getAnimatedFraction() >= 1f;
            frame(view, effect, end ? 1f : p, end);
        });
        view.setTag(RUNNING, animator);
        frame(view, effect, 0f, false);
        animator.start();
    }

    private static void frame(View view, int effect, float p, boolean end) {
        float density = view.getResources().getDisplayMetrics().density;
        float left = 1f - p;
        float far = 48f * density * left;
        float alpha = Math.max(0f, Math.min(1f, p * 1.5f));
        float x = 0, y = 0, sx = 1, sy = 1, turn = 0, rx = 0, ry = 0, blur = 0;
        switch (effect) {
            case 2: y = far; break;
            case 3: y = -far; break;
            case 4: x = far * 2; break;
            case 5: x = -far * 2; break;
            case 6: sx = sy = 1 - 0.25f * left; break;
            case 7: sx = sy = 1 + 0.2f * left; break;
            case 8: sx = sy = 1 - 0.5f * left; break;
            case 9: rx = 70 * left; break;
            case 10: ry = 70 * left; break;
            case 11: turn = -12 * left; sx = sy = 1 - 0.2f * left; break;
            case 12: turn = 8 * left; x = far; break;
            case 13: blur = 16 * left; break;
            case 14: blur = 16 * left; sx = sy = 1 + 0.12f * left; break;
            case 15: blur = 12 * left; y = far; break;
            case 16: sx = 1 + 0.12f * left; sy = 1 - 0.3f * left; y = far / 2; break;
            case 17: sx = 1 - 0.2f * left; sy = 1 + 0.2f * left; break;
            case 18: y = -far * 2; sy = 1 + 0.15f * left; break;
            default: break;
        }
        view.setAlpha(end ? 1f : alpha);
        view.setTranslationX(x);
        view.setTranslationY(y);
        view.setScaleX(sx);
        view.setScaleY(sy);
        view.setRotation(turn);
        view.setRotationX(rx);
        view.setRotationY(ry);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effect >= 13 && effect <= 15) {
            float radius = Math.max(0f, blur * density);
            view.setRenderEffect(radius < 0.5f || end ? null
                : RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL));
        }
    }
}
