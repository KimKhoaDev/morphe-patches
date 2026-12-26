package app.template.extension.zalo.glass;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/** On send, the new message flies out of the input bar. */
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
        float fromX = at[0] + input.getTotalPaddingLeft();
        float fromY = at[1] + input.getHeight() / 2f;
        // Pre-draw runs after the new row is laid out and before it is ever shown, so it never flashes
        // at its final place first.
        android.view.ViewTreeObserver.OnPreDrawListener listener = new android.view.ViewTreeObserver.OnPreDrawListener() {
            private final long until = android.os.SystemClock.uptimeMillis() + 900;

            @Override public boolean onPreDraw() {
                View row = null;
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    if (!old.contains(child) && (row == null || child.getBottom() > row.getBottom())) row = child;
                }
                boolean found = row != null && row.getHeight() > 0 && row.getBottom() > list.getHeight() / 2;
                if (found) fly(input, row, fromX, fromY);
                if (found || android.os.SystemClock.uptimeMillis() > until) {
                    input.getViewTreeObserver().removeOnPreDrawListener(this);
                }
                return true;
            }
        };
        input.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    /** The real message takes off from the typed text and flies over the input bar into its place. */
    private static void fly(EditText input, View row, float fromX, float fromY) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return;
        Motion.cancel(row);
        ViewGroup decor = (ViewGroup) input.getRootView();
        int[] to = new int[2];
        row.getLocationInWindow(to);
        android.graphics.Rect bubble = bubble(row);
        float dx = fromX - (to[0] + bubble.left);
        float dy = fromY - (to[1] + bubble.exactCenterY());
        float[] p = {0f};
        View flight = new View(input.getContext()) {
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float t = p[0];
                // Height leads and sideways follows, so the path curves up and across.
                float up = 1f - (float) Math.pow(1f - t, 3);
                float across = t * t * (3f - 2f * t);
                float scale = 0.85f + 0.15f * up;
                int save = canvas.save();
                canvas.translate(to[0] + dx * (1f - across), to[1] + dy * (1f - up));
                canvas.scale(scale, scale, bubble.left, bubble.exactCenterY());
                row.draw(canvas);
                canvas.restoreToCount(save);
            }
        };
        flight.layout(0, 0, decor.getWidth(), decor.getHeight());
        decor.getOverlay().add(flight);
        // Hides only the copy in the list; drawing it by hand above is unaffected.
        row.setTransitionAlpha(0f);
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(460);
        animator.setInterpolator(new android.view.animation.LinearInterpolator());
        animator.addUpdateListener(a -> {
            p[0] = (float) a.getAnimatedValue();
            flight.invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                row.setTransitionAlpha(1f);
                decor.getOverlay().remove(flight);
            }
        });
        animator.start();
    }

    /** Where the row actually paints something: the bubble, without the row's empty width. */
    private static android.graphics.Rect bubble(View row) {
        android.graphics.Rect whole = new android.graphics.Rect(0, 0, row.getWidth(), row.getHeight());
        try {
            android.graphics.Bitmap copy = android.graphics.Bitmap.createBitmap(row.getWidth(), row.getHeight(),
                android.graphics.Bitmap.Config.ARGB_8888);
            row.draw(new android.graphics.Canvas(copy));
            int[] line = new int[copy.getWidth()];
            android.graphics.Rect found = new android.graphics.Rect(copy.getWidth(), copy.getHeight(), 0, 0);
            for (int y = 0; y < copy.getHeight(); y += 3) {
                copy.getPixels(line, 0, line.length, 0, y, line.length, 1);
                for (int x = 0; x < line.length; x += 3) {
                    if (line[x] >>> 24 < 40) continue;
                    found.left = Math.min(found.left, x);
                    found.top = Math.min(found.top, y);
                    found.right = Math.max(found.right, x + 1);
                    found.bottom = Math.max(found.bottom, y + 1);
                }
            }
            copy.recycle();
            return found.right > found.left ? found : whole;
        } catch (RuntimeException unreadable) {
            // A row with a GPU-only picture cannot be copied; fly it from its left edge instead.
            return whole;
        }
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
}
