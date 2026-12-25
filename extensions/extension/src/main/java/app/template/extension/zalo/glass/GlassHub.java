package app.template.extension.zalo.glass;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    public static void show(Context context) {
        try {
            boolean dark = ZaloUi.isDarkMode(context);
            boolean vi = java.util.Locale.getDefault().getLanguage().equals("vi");
            float d = context.getResources().getDisplayMetrics().density;
            Dialog page = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
            LinearLayout list = new LinearLayout(context);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(px(d, 16), px(d, 56), px(d, 16), px(d, 40));
            ScrollView scroll = new ScrollView(context);
            scroll.setBackgroundColor(dark ? 0xFF000000 : 0xFFF2F2F7);
            scroll.addView(list);

            TextView title = text(context, "Nezumi", 34, dark ? 0xFFFFFFFF : 0xFF000000);
            title.getPaint().setFakeBoldText(true);
            list.addView(title);

            caption(list, context, d, vi ? "THANH TAB" : "TAB BAR");
            list.addView(segments(context, d, dark), new LinearLayout.LayoutParams(-1, px(d, 52)));

            caption(list, context, d, vi ? "TÙY CHỈNH" : "CUSTOMIZE");
            LinearLayout group = new LinearLayout(context);
            group.setOrientation(LinearLayout.VERTICAL);
            group.setBackground(round(d, 26, dark ? 0xFF1C1C1E : 0xFFFFFFFF));
            row(group, context, d, dark, 0xFF0A84FF, "\u2728", vi ? "Hoạt ảnh và kính" : "Animations and glass",
                () -> GlassStudio.showGlass(context, dark, vi));
            row(group, context, d, dark, 0xFF30D158, "\u25D0", vi ? "Màn hình" : "Screen",
                () -> GlassStudio.showScreen(context, dark, vi));
            row(group, context, d, dark, 0xFFFF9F0A, "\u2699", vi ? "Tất cả cài đặt" : "All settings",
                () -> NezumiSettingsPage.open(context, "glass_everywhere"));
            list.addView(group);

            page.setContentView(scroll);
            page.setOnShowListener(shown -> {
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    child.setAlpha(0f);
                    child.setTranslationY(px(d, 36));
                    child.setScaleX(0.92f);
                    child.setScaleY(0.92f);
                    child.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(i * 40L)
                        .setDuration(460).setInterpolator(SETTLE).start();
                }
            });
            page.show();
            page.getWindow().setLayout(-1, -1);
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassHub", "open failed", failure);
        }
    }

    private static final PathInterpolator SETTLE = new PathInterpolator(0.25f, 1f, 0.35f, 1f);

    private static int px(float density, int dp) {
        return Math.round(density * dp);
    }

    private static GradientDrawable round(float density, int radius, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(radius * density);
        shape.setColor(color);
        return shape;
    }

    private static TextView text(Context context, String value, int sp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private static void caption(LinearLayout list, Context context, float d, String value) {
        TextView view = text(context, value, 13, 0xFF8E8E93);
        view.setPadding(px(d, 16), px(d, 26), 0, px(d, 8));
        list.addView(view);
    }

    /** Dips under the finger and settles back, the motion of southstar21's controls. */
    private static void squish(View view) {
        view.setOnTouchListener((touched, event) -> {
            int what = event.getActionMasked();
            if (what == MotionEvent.ACTION_MOVE) return false;
            boolean down = what == MotionEvent.ACTION_DOWN;
            touched.animate().scaleX(down ? 0.94f : 1f).scaleY(down ? 0.9f : 1f).setStartDelay(0)
                .setDuration(down ? 120 : 420).setInterpolator(SETTLE).start();
            return false;
        });
    }

    /** A segmented control whose thumb swells, glides and settles. */
    private static View segments(Context context, float d, boolean dark) {
        FrameLayout box = new FrameLayout(context);
        box.setBackground(round(d, 26, dark ? 0xFF1C1C1E : 0xFFE3E3E8));
        box.setClipChildren(false);
        View thumb = new View(context);
        thumb.setBackground(round(d, 22, dark ? 0xFF48484A : 0xFFFFFFFF));
        box.addView(thumb, new FrameLayout.LayoutParams(0, -1));
        LinearLayout labels = new LinearLayout(context);
        box.addView(labels, new FrameLayout.LayoutParams(-1, -1));
        String[] names = {"Kyant", "Southstar", "Clear"};
        for (int i = 0; i < names.length; i++) {
            int style = i;
            TextView label = text(context, names[i], 15, dark ? 0xFFFFFFFF : 0xFF000000);
            label.setGravity(android.view.Gravity.CENTER);
            squish(label);
            label.setOnClickListener(view -> {
                NezumiPrefs.of(context).edit().putInt(STYLE, style).apply();
                thumb.animate().translationX(style * thumb.getWidth()).setDuration(460).setInterpolator(SETTLE)
                    .start();
                thumb.setScaleX(1.18f);
                thumb.setScaleY(1.18f);
                thumb.animate().scaleX(1f).scaleY(1f);
            });
            labels.addView(label, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        box.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            int width = (r - l) / names.length;
            if (thumb.getLayoutParams().width == width) return;
            box.post(() -> {
                thumb.getLayoutParams().width = width;
                thumb.requestLayout();
                thumb.setTranslationX(width * NezumiPrefs.integer(context, STYLE, 0));
            });
        });
        box.setPadding(px(d, 4), px(d, 4), px(d, 4), px(d, 4));
        return box;
    }

    private static void row(LinearLayout group, Context context, float d, boolean dark, int tint, String glyph,
            String name, Runnable action) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(px(d, 16), px(d, 14), px(d, 16), px(d, 14));
        TextView icon = text(context, glyph, 17, 0xFFFFFFFF);
        icon.setGravity(android.view.Gravity.CENTER);
        icon.setBackground(round(d, 10, tint));
        row.addView(icon, new LinearLayout.LayoutParams(px(d, 32), px(d, 32)));
        TextView label = text(context, name, 17, dark ? 0xFFFFFFFF : 0xFF000000);
        label.setPadding(px(d, 14), 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(text(context, "\u203A", 22, 0xFF8E8E93));
        squish(row);
        row.setOnClickListener(view -> action.run());
        group.addView(row);
    }
}
