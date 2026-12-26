package app.template.extension.zalo.glass;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.text.Editable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.EditText;
import android.widget.TextView;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/** On send, the typed text lifts out of the input, grows a bubble and flies to the new message. */
final class SendMorph {
    private SendMorph() { }

    static final String ENABLED = "glass_send_morph";
    private static final WeakHashMap<EditText, Boolean> WATCHED = new WeakHashMap<>();

    /** Watches every input found on screen, once each. */
    static void scan(View view, int depth) {
        if (view instanceof EditText) {
            EditText input = (EditText) view;
            if (WATCHED.put(input, true) == null) watch(input);
            return;
        }
        if (depth > 24 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) scan(group.getChildAt(i), depth + 1);
    }

    private static void watch(EditText input) {
        input.addTextChangedListener(new TextWatcher() {
            private String before = "";

            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {
                before = text.toString();
            }

            @Override public void onTextChanged(CharSequence text, int start, int removed, int added) { }

            @Override public void afterTextChanged(Editable text) {
                // Sending empties the whole box at once; a new row below confirms it was a send.
                if (text.length() != 0 || before.trim().isEmpty()) return;
                try {
                    sent(input, before.trim());
                } catch (RuntimeException | LinkageError failure) {
                    NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "SendMorph", "send failed", failure);
                }
            }
        });
    }

    private static void sent(EditText input, String text) {
        Context context = input.getContext();
        if (!input.isShown() || !NezumiPrefs.bool(context, ENABLED, true)) return;
        View root = input.getRootView();
        int[] at = new int[2];
        input.getLocationInWindow(at);
        // Only an input in the lower part of the screen is a composer (not a search box).
        if (at[1] < root.getHeight() * 0.4f) return;
        ViewGroup list = findList(root, at[1], 0);
        if (list == null) return;
        Set<View> old = Collections.newSetFromMap(new WeakHashMap<>());
        for (int i = 0; i < list.getChildCount(); i++) old.add(list.getChildAt(i));
        float startX = at[0] + input.getTotalPaddingLeft();
        float startY = at[1] + input.getTotalPaddingTop();
        TextPaint paint = new TextPaint(input.getPaint());
        paint.setColor(input.getCurrentTextColor());
        int[] frames = {0};
        input.postOnAnimation(new Runnable() {
            @Override public void run() {
                View row = null;
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    if (!old.contains(child) && (row == null || child.getBottom() > row.getBottom())) row = child;
                }
                if (row != null && row.getHeight() > 0 && row.getBottom() > list.getHeight() / 2) {
                    fly(input, list, row, text, paint, startX, startY);
                } else if (++frames[0] < 40) {
                    input.postOnAnimation(this);
                }
            }
        });
    }

    private static ViewGroup findList(View view, int inputTop, int depth) {
        if (view.getVisibility() != View.VISIBLE || !(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().endsWith("RecyclerView") || type == android.widget.AbsListView.class) {
                int[] at = new int[2];
                view.getLocationInWindow(at);
                if (view.getHeight() > inputTop / 3 && at[1] < inputTop && at[0] == 0) return group;
            }
        }
        if (depth > 24) return null;
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            ViewGroup found = findList(group.getChildAt(i), inputTop, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    /** The bubble's own TextView, when the row is built from views rather than drawn by hand. */
    private static TextView label(View view, String text) {
        if (view instanceof TextView && ((TextView) view).getText().toString().trim().equals(text)) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = label(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void fly(EditText input, ViewGroup list, View row, String text, TextPaint paint,
            float startX, float startY) {
        ViewGroup decor = (ViewGroup) input.getRootView();
        float d = input.getResources().getDisplayMetrics().density;
        int maxWidth = Math.round(decor.getWidth() * 0.68f);
        int width = Math.min(maxWidth, (int) Math.ceil(Layout.getDesiredWidth(text, paint)) + 1);
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
            .setMaxLines(8).build();
        TextView target = label(row, text);
        float endX;
        float endY;
        int[] at = new int[2];
        if (target != null && target.getWidth() > 0) {
            target.getLocationInWindow(at);
            endX = at[0] + target.getTotalPaddingLeft();
            endY = at[1] + target.getTotalPaddingTop() - row.getTranslationY();
        } else {
            // A hand-drawn row: own messages sit at the right edge, above the time.
            list.getLocationInWindow(at);
            endX = at[0] + list.getWidth() - width - 24 * d;
            endY = at[1] + row.getBottom() - layout.getHeight() - 26 * d;
        }
        boolean dark = (input.getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int bubble = dark ? 0x0B3A5C : 0xD5F1FF;
        float[] p = {0f};
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF box = new RectF();
        PathInterpolator across = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
        float toX = endX;
        float toY = endY;
        View ghost = new View(input.getContext()) {
            @Override protected void onDraw(Canvas canvas) {
                float t = p[0];
                // Sideways eases while height springs, which bends the path into an arc.
                float x = startX + (toX - startX) * across.getInterpolation(t);
                float rise = (float) (1 - Math.exp(-6 * t) * Math.cos(7 * t));
                float y = startY + (toY - startY) * (t >= 1f ? 1f : rise);
                float lift = (float) Math.sin(Math.PI * Math.min(1f, t));
                float padX = 12 * d * Math.min(1f, t * 3f);
                float padY = 8 * d * Math.min(1f, t * 3f);
                box.set(x - padX, y - padY, x + layout.getWidth() + padX, y + layout.getHeight() + padY);
                int save = canvas.save();
                float scale = 1f + 0.05f * lift;
                canvas.scale(scale, scale, box.centerX(), box.centerY());
                fill.setColor(Math.round(255 * Math.min(1f, t * 4f)) << 24 | bubble);
                fill.setShadowLayer(14 * d * lift + 0.1f, 0, 6 * d * lift, 0x55000000);
                float radius = 24 * d + (16 * d - 24 * d) * t;
                canvas.drawRoundRect(box, radius, radius, fill);
                canvas.translate(x, y);
                layout.draw(canvas);
                canvas.restoreToCount(save);
            }
        };
        ghost.layout(0, 0, decor.getWidth(), decor.getHeight());
        decor.getOverlay().add(ghost);
        // Transition alpha leaves the alpha that row animations and Zalo use alone.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) row.setTransitionAlpha(0f);
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(520);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            p[0] = (float) a.getAnimatedValue();
            ghost.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) row.setTransitionAlpha(1f);
                decor.getOverlay().remove(ghost);
            }
        });
        animator.start();
    }
}
