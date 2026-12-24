package app.template.extension.zalo.glass;

import android.content.res.Configuration;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

import app.template.extension.zalo.navigation.liquidglass.GlassHeaderDrawable;

/** Finds page headers, lets the list below scroll under them and paints them as floating glass. */
final class GlassHeaders {
    private GlassHeaders() { }

    private static final WeakHashMap<View, Boolean> DONE = new WeakHashMap<>();

    static void scan(View decor) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        List<View> headers = new ArrayList<>();
        find(decor, decor, headers, 0);
        for (View header : headers) apply(header);
    }

    private static void find(View view, View decor, List<View> out, int depth) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (!DONE.containsKey(view) && looksLikeHeader(view, decor)) {
            out.add(view);
            return;
        }
        if (depth > 18 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) find(group.getChildAt(i), decor, out, depth + 1);
    }

    private static boolean looksLikeHeader(View view, View decor) {
        float density = view.getResources().getDisplayMetrics().density;
        if (view.getWidth() < decor.getWidth() * 0.95f || view.getHeight() < 40 * density
                || view.getHeight() > 120 * density) return false;
        int[] at = new int[2];
        view.getLocationInWindow(at);
        if (at[1] > 48 * density) return false;
        String name = view.getClass().getSimpleName();
        try {
            if (view.getId() != View.NO_ID) name += " " + view.getResources().getResourceEntryName(view.getId());
        } catch (android.content.res.Resources.NotFoundException generated) {
            // Generated ids have no name.
        }
        name = name.toLowerCase(Locale.ROOT);
        return name.contains("actionbar") || name.contains("action_bar") || name.contains("header");
    }

    private static boolean isList(View view) {
        for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.endsWith(".RecyclerView") || name.equals("android.widget.AbsListView")) return true;
        }
        return false;
    }

    /** The first large list that starts where the header ends. */
    private static View listUnder(View view, int bottom, int minHeight, int depth) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof ViewGroup && view.getHeight() >= minHeight && view.getWidth() > 0 && isList(view)) {
            int[] at = new int[2];
            view.getLocationInWindow(at);
            return at[0] == 0 && Math.abs(at[1] - bottom) < view.getHeight() / 5 ? view : null;
        }
        if (depth > 12 || !(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = listUnder(group.getChildAt(i), bottom, minHeight, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static void apply(View header) {
        int[] at = new int[2];
        header.getLocationInWindow(at);
        int height = header.getHeight();
        View above = header;
        // Walk up until a sibling branch holds the list.
        for (int level = 0; level < 5 && above.getParent() instanceof ViewGroup; level++) {
            ViewGroup parent = (ViewGroup) above.getParent();
            for (int i = 0; i < parent.getChildCount(); i++) {
                View branch = parent.getChildAt(i);
                if (branch == above || !(branch.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) continue;
                View list = listUnder(branch, at[1] + height, header.getRootView().getHeight() / 3, 0);
                if (list != null) {
                    float_(header, above, branch, (ViewGroup) list, height);
                    return;
                }
            }
            above = parent;
        }
    }

    private static void float_(View header, View above, View branch, ViewGroup list, int height) {
        DONE.put(header, true);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) branch.getLayoutParams();
        params.topMargin -= height;
        branch.setLayoutParams(params);
        // Anything pinned to the top of the page (banners, filter chips) stays below the header.
        for (View node = list; node != branch;) {
            ViewParent next = node.getParent();
            if (!(next instanceof ViewGroup)) break;
            ViewGroup group = (ViewGroup) next;
            for (int i = 0; i < group.getChildCount(); i++) {
                View sibling = group.getChildAt(i);
                if (sibling != node && sibling.getTop() <= 4 && sibling.getHeight() < group.getHeight() / 3) {
                    sibling.setTranslationY(height);
                }
            }
            node = group;
        }
        list.setClipToPadding(false);
        list.setPadding(list.getPaddingLeft(), list.getPaddingTop() + height, list.getPaddingRight(),
            list.getPaddingBottom());
        boolean dark = (header.getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        above.setTranslationZ(1f);
        above.setOutlineProvider(null);
        if (above != header) above.setBackground(null);
        header.setBackground(new GlassHeaderDrawable(header, list, dark));
        ViewTreeObserver.OnPreDrawListener redraw = () -> {
            if (list.isDirty()) header.invalidate();
            return true;
        };
        header.getViewTreeObserver().addOnPreDrawListener(redraw);
        header.getViewTreeObserver().addOnScrollChangedListener(header::invalidate);
    }
}
