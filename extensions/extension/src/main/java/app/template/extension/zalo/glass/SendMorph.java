package app.template.extension.zalo.glass;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.EditText;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;

/** On send, the new message slides up out of the input bar. */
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
        int inputTop = at[1];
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
                if (found) slide(list, row, inputTop);
                if (found || android.os.SystemClock.uptimeMillis() > until) {
                    input.getViewTreeObserver().removeOnPreDrawListener(this);
                }
                return true;
            }
        };
        input.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    /** The message rises out from behind the input bar into its place. */
    private static void slide(ViewGroup list, View row, int inputTop) {
        Motion.cancel(row);
        int[] at = new int[2];
        list.getLocationInWindow(at);
        float distance = Math.max(row.getHeight(), inputTop - (at[1] + row.getTop()));
        row.setTranslationY(distance);
        row.animate().translationY(0f).setStartDelay(0).setDuration(340)
            .setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f)).start();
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
