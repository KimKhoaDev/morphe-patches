package app.template.extension.zalo.glass;

import android.content.Context;
import android.view.ViewTreeObserver;
import android.view.Choreographer;
import android.text.TextPaint;
import android.text.StaticLayout;
import android.text.Layout;
import android.os.Build;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.content.res.Configuration;
import android.animation.ArgbEvaluator;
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        if (!input.isShown() || !NezumiPrefs.bool(context, ENABLED, true)) return;
        View root = input.getRootView();
        int[] at = new int[2];
        input.getLocationInWindow(at);
        // Only an input in the lower part of the screen is a composer (not a search box).
        if (at[1] < root.getHeight() * 0.4f) return;
        ViewGroup list = findList(root, at[1], 0);
        if (list == null) return;
        Flight flight = new Flight(input, list, text, at);
        flight.start();
    }

    /**
     * One bubble on the window's overlay, above the list and the input bar. It leaves from the exact
     * box the text was typed in and springs to where the real message was laid out, changing size,
     * colour, padding and corners on the way, then hands over to the real message.
     */
    private static final class Flight implements ViewTreeObserver.OnPreDrawListener, Choreographer.FrameCallback {
        /** Critically damped, launched with speed: fast away, long soft landing. */
        private static final float OMEGA = 17f;
        private static final float SECONDS = 0.5f;

        private final EditText input;
        private final ViewGroup list;
        private final ViewGroup decor;
        private final Set<View> old = Collections.newSetFromMap(new WeakHashMap<>());
        private final View ghost;
        private final float d;
        private final RectF from = new RectF();
        private final RectF to = new RectF();
        private final RectF box = new RectF();
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final StaticLayout layout;
        private final float padLeft;
        private final float padTop;
        private final int fromColor;
        private int toColor;
        private View row;
        private Rect bubble;
        private long began;
        private long landed;
        private float progress;
        private boolean done;

        Flight(EditText input, ViewGroup list, String text, int[] at) {
            this.input = input;
            this.list = list;
            this.decor = (ViewGroup) input.getRootView();
            this.d = input.getResources().getDisplayMetrics().density;
            for (int i = 0; i < list.getChildCount(); i++) old.add(list.getChildAt(i));
            from.set(at[0], at[1], at[0] + input.getWidth(), at[1] + input.getHeight());
            padLeft = input.getTotalPaddingLeft();
            padTop = input.getTotalPaddingTop();
            boolean dark = (input.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            fromColor = dark ? 0xFF262626 : 0xFFF2F2F2;
            // Zalo's own-message blue, until the real bubble's colour can be read.
            toColor = dark ? 0xFF0D3656 : 0xFFD5F1FF;
            TextPaint paint = new TextPaint(input.getPaint());
            paint.setColor(input.getCurrentTextColor());
            int width = Math.max(1, Math.min((int) (input.getWidth() - padLeft - input.getTotalPaddingRight()),
                (int) Math.ceil(Layout.getDesiredWidth(text, paint)) + 1));
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width).setMaxLines(10).build();
            to.set(from);
            ghost = new View(input.getContext()) {
                @Override protected void onDraw(Canvas canvas) {
                    paint(canvas);
                }
            };
        }

        void start() {
            // Added at once, so the text is on screen in every frame: first in the box, then here.
            ghost.layout(0, 0, decor.getWidth(), decor.getHeight());
            decor.getOverlay().add(ghost);
            began = android.os.SystemClock.uptimeMillis();
            input.getViewTreeObserver().addOnPreDrawListener(this);
            // The emptied composer (hint and collapsed height) fades in rather than snapping.
            input.setAlpha(0f);
            input.animate().alpha(1f).setStartDelay(60).setDuration(220).start();
        }

        @Override public boolean onPreDraw() {
            View found = null;
            for (int i = 0; i < list.getChildCount(); i++) {
                View child = list.getChildAt(i);
                if (!old.contains(child) && (found == null || child.getBottom() > found.getBottom())) found = child;
            }
            if (found != null && found.getHeight() > 0 && found.getBottom() > list.getHeight() / 2) {
                input.getViewTreeObserver().removeOnPreDrawListener(this);
                row = found;
                Motion.cancel(row);
                bubble = bubble(row);
                int color = color(row, bubble);
                if (color != 0) toColor = color;
                row.setTransitionAlpha(0f);
                aim();
                landed = 0;
                Choreographer.getInstance().postFrameCallback(this);
            } else if (android.os.SystemClock.uptimeMillis() - began > 700) {
                // Nothing was sent (the text was only erased).
                input.getViewTreeObserver().removeOnPreDrawListener(this);
                finish();
            }
            return true;
        }

        /** The list may still be scrolling to the new message, so the target is read every frame. */
        private void aim() {
            int[] at = new int[2];
            row.getLocationInWindow(at);
            to.set(at[0] + bubble.left, at[1] + bubble.top, at[0] + bubble.right, at[1] + bubble.bottom);
        }

        @Override public void doFrame(long nanos) {
            if (done) return;
            if (!row.isAttachedToWindow()) {
                finish();
                return;
            }
            if (landed == 0) landed = nanos;
            float t = (nanos - landed) / 1e9f;
            progress = 1f - (1f + 0.35f * OMEGA * t) * (float) Math.exp(-OMEGA * t);
            aim();
            ghost.invalidate();
            if (t >= SECONDS) finish();
            else Choreographer.getInstance().postFrameCallback(this);
        }

        private void paint(Canvas canvas) {
            float p = Math.max(0f, Math.min(1f, progress));
            box.set(mix(from.left, to.left, p), mix(from.top, to.top, p), mix(from.right, to.right, p),
                mix(from.bottom, to.bottom, p));
            // The bubble's colour arrives early, so it reads as a bubble from the first moment.
            float tone = row == null ? 0.5f : 0.5f + 0.5f * Math.min(1f, p * 2.5f);
            fill.setColor((int) new ArgbEvaluator().evaluate(tone, fromColor, toColor));
            float radius = mix(Math.min(from.height() / 2f, 24 * d), 18 * d, p);
            canvas.drawRoundRect(box, radius, radius, fill);
            // Near the end the typed copy crossfades into the real message with its time and ticks.
            float real = row == null ? 0f : Math.max(0f, Math.min(1f, (p - 0.75f) / 0.22f));
            int save = canvas.save();
            canvas.clipRect(box);
            canvas.translate(box.left + mix(padLeft, 12 * d, p), box.top + mix(padTop, 8 * d, p));
            canvas.saveLayerAlpha(0, 0, layout.getWidth(), layout.getHeight(), Math.round(255 * (1f - real)));
            layout.draw(canvas);
            canvas.restoreToCount(save);
            if (real <= 0f) return;
            save = canvas.saveLayerAlpha(0, 0, ghost.getWidth(), ghost.getHeight(), Math.round(255 * real));
            canvas.translate(box.left - bubble.left, box.top - bubble.top);
            row.draw(canvas);
            canvas.restoreToCount(save);
        }

        private void finish() {
            done = true;
            if (row != null) row.setTransitionAlpha(1f);
            decor.getOverlay().remove(ghost);
        }

        private static float mix(float a, float b, float p) {
            return a + (b - a) * p;
        }
    }

    /** The most common solid colour inside the bubble, or 0 when the row cannot be copied. */
    private static int color(View row, Rect bubble) {
        try {
            Bitmap copy = Bitmap.createBitmap(row.getWidth(), row.getHeight(), Bitmap.Config.ARGB_8888);
            row.draw(new Canvas(copy));
            android.util.SparseIntArray seen = new android.util.SparseIntArray();
            int best = 0;
            int most = 0;
            for (int y = bubble.top; y < bubble.bottom; y += 4) {
                for (int x = bubble.left; x < bubble.right; x += 4) {
                    int pixel = copy.getPixel(x, y);
                    if (pixel >>> 24 < 250) continue;
                    int count = seen.get(pixel) + 1;
                    seen.put(pixel, count);
                    if (count > most) {
                        most = count;
                        best = pixel;
                    }
                }
            }
            copy.recycle();
            return best;
        } catch (RuntimeException unreadable) {
            return 0;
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
}
