package app.template.extension.zalo.glass;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;
import app.template.extension.zalo.settings.NezumiSettingsPage;
import app.template.extension.zalo.ui.ZaloUi;

/** The glass settings hub, opened by holding the last bottom tab. */
public final class GlassHub {
    private GlassHub() { }

    public static final String STYLE = "glass_tab_style";
    private static final String[] STYLES = {"Kyant liquid", "Southstar frosted", "Clear float"};

    public static void show(Context context) {
        try {
            boolean dark = ZaloUi.isDarkMode(context);
            boolean vi = java.util.Locale.getDefault().getLanguage().equals("vi");
            Dialog page = ZaloUi.page(context, "Nezumi", dark);
            LinearLayout list = page.findViewById(android.R.id.content).findViewWithTag("nezumi-list");
            heading(list, context, dark, vi ? "Kiểu thanh tab" : "Tab style");
            TextView[] cards = new TextView[STYLES.length];
            for (int i = 0; i < STYLES.length; i++) {
                int style = i;
                cards[i] = card(list, context, dark, STYLES[i], () -> {
                    NezumiPrefs.of(context).edit().putInt(STYLE, style).apply();
                    mark(cards, style);
                });
            }
            mark(cards, NezumiPrefs.integer(context, STYLE, 0));
            heading(list, context, dark, vi ? "Cài đặt" : "Settings");
            card(list, context, dark, vi ? "Hoạt ảnh và kính" : "Animations and glass",
                () -> GlassStudio.showGlass(context, dark, vi));
            card(list, context, dark, vi ? "Màn hình" : "Screen extras",
                () -> GlassStudio.showScreen(context, dark, vi));
            card(list, context, dark, vi ? "Tất cả cài đặt Nezumi" : "All Nezumi settings",
                () -> NezumiSettingsPage.open(context, "glass_everywhere"));
            page.show();
            page.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassHub", "open failed", failure);
        }
    }

    private static void mark(TextView[] cards, int chosen) {
        for (int i = 0; i < cards.length; i++) {
            cards[i].setText((i == chosen ? "\u25C9  " : "\u25CB  ") + STYLES[i]);
        }
    }

    private static void heading(LinearLayout list, Context context, boolean dark, String title) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView text = ZaloUi.text(context, title, dark);
        text.setAlpha(0.6f);
        text.setPadding(Math.round(28 * density), Math.round(18 * density), 0, Math.round(4 * density));
        list.addView(text);
    }

    /** A rounded card that dips under the finger and settles back. */
    private static TextView card(LinearLayout list, Context context, boolean dark, String title, Runnable action) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView card = ZaloUi.text(context, title, dark);
        GradientDrawable glass = new GradientDrawable();
        glass.setCornerRadius(22 * density);
        glass.setColor(dark ? 0x22FFFFFF : 0xD9FFFFFF);
        glass.setStroke(Math.max(1, Math.round(density)), dark ? 0x33FFFFFF : 0x22000000);
        card.setBackground(glass);
        int pad = Math.round(18 * density);
        card.setPadding(pad, pad, pad, pad);
        card.setOnClickListener(view -> action.run());
        card.setOnTouchListener((view, event) -> {
            int what = event.getActionMasked();
            float scale = what == MotionEvent.ACTION_DOWN ? 0.97f : 1f;
            if (what != MotionEvent.ACTION_MOVE) {
                view.animate().scaleX(scale).scaleY(scale).setDuration(what == MotionEvent.ACTION_DOWN ? 120 : 280)
                    .setInterpolator(new PathInterpolator(0.25f, 1f, 0.35f, 1f)).start();
            }
            return false;
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(Math.round(14 * density), Math.round(5 * density), Math.round(14 * density), 0);
        list.addView(card, params);
        return card;
    }
}
