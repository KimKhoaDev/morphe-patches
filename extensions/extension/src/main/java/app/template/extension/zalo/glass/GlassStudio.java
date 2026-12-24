package app.template.extension.zalo.glass;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import app.template.extension.zalo.settings.NezumiPrefs;
import app.template.extension.zalo.ui.ZaloUi;

/** The settings pages of the two patches in this package. */
public final class GlassStudio {
    private GlassStudio() { }

    public static void showGlass(Context context, boolean dark, boolean vi) {
        Dialog page = ZaloUi.page(context, vi ? "Kính lỏng toàn ứng dụng" : "Liquid glass everywhere", dark);
        LinearLayout list = page.findViewById(android.R.id.content).findViewWithTag("nezumi-list");
        toggle(list, context, dark, vi ? "Hộp thoại kính" : "Glass dialogs", GlassEverywhere.DIALOGS, true);
        slider(list, context, dark, vi ? "Độ mờ nền" : "Background blur (Android 12+)", GlassEverywhere.BLUR, 24, 0, 60);
        slider(list, context, dark, vi ? "Độ đục" : "Surface opacity %", GlassEverywhere.OPACITY, 72, 40, 100);
        slider(list, context, dark, vi ? "Bo góc" : "Corner radius", GlassEverywhere.CORNER, 28, 0, 48);
        animation(list, context, dark, vi ? "Dòng danh sách" : "List rows", Motion.ROWS);
        animation(list, context, dark, vi ? "Hộp thoại" : "Dialogs", Motion.DIALOG);
        animation(list, context, dark, vi ? "Màn hình mới" : "Screens", Motion.SCREEN);
        open(page);
    }

    public static void showScreen(Context context, boolean dark, boolean vi) {
        Dialog page = ZaloUi.page(context, vi ? "Màn hình" : "Screen extras", dark);
        LinearLayout list = page.findViewById(android.R.id.content).findViewWithTag("nezumi-list");
        toggle(list, context, dark, vi ? "Chặn chụp màn hình" : "Privacy screen (blocks screenshots)", ScreenExtras.PRIVACY, false);
        toggle(list, context, dark, vi ? "Giữ màn hình sáng" : "Keep screen on", ScreenExtras.AWAKE, false);
        toggle(list, context, dark, vi ? "Tần số quét cao nhất" : "Highest refresh rate", ScreenExtras.SMOOTH, false);
        toggle(list, context, dark, vi ? "Đen trắng" : "Grayscale", ScreenExtras.GRAY, false);
        toggle(list, context, dark, vi ? "Lọc ánh sáng xanh" : "Warm night filter", ScreenExtras.WARM, false);
        toggle(list, context, dark, vi ? "Ẩn thanh điều hướng" : "Hide navigation bar", ScreenExtras.IMMERSIVE, false);
        open(page);
    }

    private static void open(Dialog page) {
        page.show();
        page.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static void toggle(LinearLayout list, Context context, boolean dark, String title, String key, boolean fallback) {
        ZaloUi.toggleRow(list, context, title, "glass", NezumiPrefs.bool(context, key, fallback), dark,
            (button, checked) -> NezumiPrefs.of(context).edit().putBoolean(key, checked).apply());
    }

    /** Effect, curve and speed pickers with a live preview on their own heading. */
    private static void animation(LinearLayout list, Context context, boolean dark, String title, String target) {
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        TextView heading = ZaloUi.text(context, title, dark);
        heading.setPadding(pad, pad * 2, pad, pad);
        heading.setOnClickListener(view -> Motion.play(view, target));
        list.addView(heading);
        choice(list, context, dark, target + "_effect", Motion.EFFECTS, Motion.defaultEffect(target), heading, target);
        choice(list, context, dark, target + "_curve", Motion.CURVES, 0, heading, target);
        choice(list, context, dark, target + "_speed", Motion.SPEEDS, 0, heading, target);
    }

    private static void choice(LinearLayout list, Context context, boolean dark, String key, String[] names,
            int fallback, TextView preview, String target) {
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        int current = Math.max(0, Math.min(names.length - 1, NezumiPrefs.integer(context, key, fallback)));
        TextView label = ZaloUi.text(context, names[current], dark);
        label.setPadding(pad, 0, pad, 0);
        SeekBar bar = new SeekBar(context);
        bar.setMax(names.length - 1);
        bar.setProgress(current);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                label.setText(names[progress]);
                if (fromUser) NezumiPrefs.of(context).edit().putInt(key, progress).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seek) { }
            @Override public void onStopTrackingTouch(SeekBar seek) { Motion.play(preview, target); }
        });
        list.addView(label);
        list.addView(bar);
    }

    private static void slider(LinearLayout list, Context context, boolean dark, String title, String key,
            int fallback, int min, int max) {
        SharedPreferences prefs = NezumiPrefs.of(context);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        TextView label = ZaloUi.text(context, title + ": " + NezumiPrefs.integer(context, key, fallback), dark);
        label.setPadding(pad, pad, pad, 0);
        SeekBar bar = new SeekBar(context);
        bar.setMax(max - min);
        bar.setProgress(NezumiPrefs.integer(context, key, fallback) - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                label.setText(title + ": " + (progress + min));
                if (fromUser) prefs.edit().putInt(key, progress + min).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seek) { }
            @Override public void onStopTrackingTouch(SeekBar seek) { }
        });
        list.addView(label);
        list.addView(bar);
    }
}
