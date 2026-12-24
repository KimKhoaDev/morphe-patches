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
        toggle(list, context, dark, vi ? "Tiêu đề kính nổi" : "Floating glass headers", GlassEverywhere.HEADERS, true);
        toggle(list, context, dark, vi ? "Nút và công tắc kính" : "Glass buttons and switches", GlassEverywhere.CONTROLS, true);
        toggle(list, context, dark, vi ? "Nút đàn hồi" : "Springy buttons", GlassEverywhere.PHYSICS, true);
        slider(list, context, dark, vi ? "Độ mờ nền" : "Background blur (Android 12+)", GlassEverywhere.BLUR, 24, 0, 60);
        slider(list, context, dark, vi ? "Độ đục" : "Surface opacity %", GlassEverywhere.OPACITY, 72, 40, 100);
        slider(list, context, dark, vi ? "Bo góc" : "Corner radius", GlassEverywhere.CORNER, 28, 0, 48);
        slider(list, context, dark, vi ? "Độ nảy" : "Bounciness %", GlassEverywhere.BOUNCE, 50, 0, 100);
        open(page);
    }

    public static void showScreen(Context context, boolean dark, boolean vi) {
        Dialog page = ZaloUi.page(context, vi ? "Màn hình" : "Screen extras", dark);
        LinearLayout list = page.findViewById(android.R.id.content).findViewWithTag("nezumi-list");
        toggle(list, context, dark, vi ? "Chặn chụp màn hình" : "Privacy screen (blocks screenshots)", ScreenExtras.PRIVACY, false);
        toggle(list, context, dark, vi ? "Giữ màn hình sáng" : "Keep screen on", ScreenExtras.AWAKE, false);
        toggle(list, context, dark, vi ? "Tần số quét cao nhất" : "Highest refresh rate", ScreenExtras.SMOOTH, false);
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
