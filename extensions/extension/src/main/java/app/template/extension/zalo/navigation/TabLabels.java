package app.template.extension.zalo.navigation;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import app.template.extension.zalo.settings.NezumiPrefs;
import app.template.extension.zalo.ui.ZaloUi;

/**
 * Keeps text labels visible under every tab icon when "Always show tab labels" is turned on.
 * <p>
 * In Zalo 26.12.01, {@code CustomMainTab$TabMainView} may either inflate {@code tab_item.xml}
 * (which has {@code txtContent}) or {@code main_tab_new_stencils_bg.xml} (which only has
 * {@code icon}, {@code iconActive}, {@code numnotification}, {@code badge_dot}, and
 * {@code badge_warning}). When no label TextView exists inside a tab, we attach a compact
 * synthetic caption at the bottom of the tab using its content description or tab order name.
 */
public final class TabLabels {
    private TabLabels() { }

    public static final String ALWAYS_LABELS = "glass_tab_always_labels";
    private static final int ATTACHED_TAG = 0x7E4E5A91;
    private static final String SYNTHETIC_TAG = "nezumi-tab-label";

    public static boolean alwaysShown(Context context) {
        return NezumiPrefs.bool(context, ALWAYS_LABELS, false);
    }

    /**
     * Watches {@code host} and keeps non-badge TextViews (or synthetic captions) inside
     * {@code tabs} visible while the setting is enabled. Safe to call more than once.
     */
    public static void attach(View host, View[] tabs) {
        if (host == null || tabs == null || tabs.length == 0) return;
        if (Boolean.TRUE.equals(host.getTag(ATTACHED_TAG))) {
            apply(host.getContext(), tabs);
            return;
        }
        host.setTag(ATTACHED_TAG, Boolean.TRUE);
        Context context = host.getContext();
        List<TextView> nativeLabels = new ArrayList<>();
        List<TextView> syntheticLabels = new ArrayList<>();
        prepareLabels(context, tabs, nativeLabels, syntheticLabels);

        ViewTreeObserver.OnPreDrawListener listener = () -> {
            boolean show = alwaysShown(context);
            for (TextView label : nativeLabels) {
                if (show) ensureVisible(label);
            }
            for (TextView label : syntheticLabels) {
                int want = show ? View.VISIBLE : View.GONE;
                if (label.getVisibility() != want) label.setVisibility(want);
                if (show) {
                    int color = ZaloUi.isDarkMode(context) ? 0xD9FFFFFF : 0xCC1C1C1E;
                    if (label.getCurrentTextColor() != color) label.setTextColor(color);
                }
            }
            return true;
        };
        host.getViewTreeObserver().addOnPreDrawListener(listener);
        host.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnPreDrawListener(listener);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(listener);
            }
        });
        apply(context, tabs);
    }

    /** One-shot apply for when the setting is toggled or tabs are laid out. */
    public static void apply(Context context, View[] tabs) {
        if (context == null || tabs == null) return;
        boolean show = alwaysShown(context);
        for (View tab : tabs) {
            if (tab == null) continue;
            List<TextView> found = new ArrayList<>();
            collectLabels(tab, found, 0);
            for (TextView label : found) {
                if (SYNTHETIC_TAG.equals(label.getTag())) {
                    label.setVisibility(show ? View.VISIBLE : View.GONE);
                } else if (show) {
                    ensureVisible(label);
                }
            }
        }
    }

    private static void prepareLabels(Context context, View[] tabs,
            List<TextView> nativeLabels, List<TextView> syntheticLabels) {
        boolean vi = Locale.getDefault().getLanguage().equals("vi");
        List<String> order = visibleTabNames(context, vi);
        int density = Math.round(context.getResources().getDisplayMetrics().density);
        for (int i = 0; i < tabs.length; i++) {
            View tab = tabs[i];
            if (tab == null) continue;
            List<TextView> found = new ArrayList<>();
            collectLabels(tab, found, 0);
            if (!found.isEmpty()) {
                nativeLabels.addAll(found);
                continue;
            }
            if (!(tab instanceof FrameLayout)) continue;
            ViewGroup group = (ViewGroup) tab;
            View existing = group.findViewWithTag(SYNTHETIC_TAG);
            if (existing instanceof TextView) {
                syntheticLabels.add((TextView) existing);
                continue;
            }
            String caption = captionFor(tab, i, order);
            if (caption == null || caption.isEmpty()) continue;
            TextView tv = new TextView(context);
            tv.setTag(SYNTHETIC_TAG);
            tv.setText(caption);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER_HORIZONTAL);
            tv.setIncludeFontPadding(false);
            tv.setTextColor(ZaloUi.isDarkMode(context) ? 0xD9FFFFFF : 0xCC1C1C1E);
            tv.setVisibility(alwaysShown(context) ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            lp.bottomMargin = Math.max(1, density * 3);
            group.addView(tv, lp);
            syntheticLabels.add(tv);
        }
    }

    private static List<String> visibleTabNames(Context context, boolean vi) {
        List<String> names = new ArrayList<>();
        try {
            for (String key : NavigationTabs.order(context)) {
                if (!NavigationTabs.isHidden(context, key)) {
                    names.add(NavigationTabsPage.label(key, vi));
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back to content descriptions only.
        }
        return names;
    }

    private static String captionFor(View tab, int index, List<String> order) {
        CharSequence desc = tab.getContentDescription();
        if (desc != null) {
            String trimmed = desc.toString().trim();
            if (!trimmed.isEmpty() && trimmed.length() <= 20) return trimmed;
        }
        return index >= 0 && index < order.size() ? order.get(index) : null;
    }

    private static void ensureVisible(TextView label) {
        if (label.getVisibility() != View.VISIBLE) label.setVisibility(View.VISIBLE);
        if (label.getAlpha() != 1f) label.setAlpha(1f);
        ViewGroup.LayoutParams params = label.getLayoutParams();
        if (params != null && params.height == 0) {
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            label.setLayoutParams(params);
        }
    }

    private static void collectLabels(View view, List<TextView> out, int depth) {
        if (view == null || depth > 5) return;
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (SYNTHETIC_TAG.equals(tv.getTag()) || isTabLabel(tv)) out.add(tv);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectLabels(group.getChildAt(i), out, depth + 1);
            }
        }
    }

    private static boolean isTabLabel(TextView tv) {
        CharSequence raw = tv.getText();
        if (raw == null) return false;
        String text = raw.toString().trim();
        if (text.isEmpty() || text.length() > 24) return false;
        if (isBadgeText(text)) return false;
        int id = tv.getId();
        if (id != View.NO_ID) {
            try {
                String name = tv.getResources().getResourceEntryName(id).toLowerCase(Locale.ROOT);
                // Exact Zalo 26.12.01 label id.
                if (name.equals("txtcontent")) return true;
                if (name.contains("badge") || name.contains("count") || name.contains("dot")
                        || name.contains("unread") || name.contains("num") || name.contains("noti")) {
                    return false;
                }
            } catch (RuntimeException ignored) {
                // Unknown resource id; fall back to text check above.
            }
        }
        return true;
    }

    private static boolean isBadgeText(String text) {
        if (text.equals("•") || text.equals(".") || text.equals("N")) return true;
        boolean allDigitsOrPlus = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!(c >= '0' && c <= '9') && c != '+') {
                allDigitsOrPlus = false;
                break;
            }
        }
        return allDigitsOrPlus;
    }
}
