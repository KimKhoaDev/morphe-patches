package app.template.extension.zalo.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import app.template.extension.zalo.ui.ZaloUi;

/** The "Liquid glass & motion" page of Nezumi's Settings. */
final class LiquidRows {
    private LiquidRows() { }

    private static final String[] STYLES = {"Kyant liquid", "Southstar", "Clear float"};
    private static final String[] EFFECTS = {"Off", "Fade", "Slide up", "Slide down", "Slide left", "Slide right",
        "Zoom in", "Zoom out", "Pop", "Flip X", "Flip Y", "Rotate", "Swing", "Blur", "Blur zoom",
        "Blur slide", "Liquid stretch", "Jelly", "Drop"};
    private static final String[] CURVES = {"Spring", "Bouncy", "Smooth", "Overshoot", "Decelerate", "Anticipate"};
    private static final String[] SPEEDS = {"Normal", "Slow"};

    static void add(LinearLayout list, Context context, boolean dark, boolean vi, long features) {
        if ((features & NezumiSettingsPage.FEATURE_LIQUID_GLASS_NAV) != 0) {
            ZaloUi.addGroup(list, context, vi ? "Thanh tab" : "Tab bar", dark);
            choice(list, context, dark, vi, "glass_tab_style", "glass_tab_style", STYLES, 0,
                () -> android.widget.Toast.makeText(context,
                    vi ? "Đóng hẳn Zalo rồi mở lại" : "Close Zalo completely and reopen it",
                    android.widget.Toast.LENGTH_LONG).show());
            toggle(list, context, dark, "glass_tab_labels", "glass_tab_always_labels", false);
        }
        if ((features & NezumiSettingsPage.FEATURE_GLASS_EVERYWHERE) != 0) {
            ZaloUi.addGroup(list, context, vi ? "Kính" : "Glass", dark);
            toggle(list, context, dark, "glass_dialogs", "glass_all_dialogs", true);
            number(list, context, dark, vi, "glass_blur", "glass_all_blur", 24, 0, 60);
            number(list, context, dark, vi, "glass_opacity", "glass_all_opacity", 72, 40, 100);
            number(list, context, dark, vi, "glass_corner", "glass_all_corner", 28, 0, 48);
            ZaloUi.addGroup(list, context, vi ? "Chuyển động" : "Motion", dark);
            toggle(list, context, dark, "glass_send", "glass_send_morph", true);
            motion(list, context, dark, vi, "motion_rows", 16);
            motion(list, context, dark, vi, "motion_dialog", 8);
            motion(list, context, dark, vi, "motion_screen", 14);
        }
        if ((features & NezumiSettingsPage.FEATURE_SCREEN_EXTRAS) != 0) {
            ZaloUi.addGroup(list, context, vi ? "Màn hình (mở lại Zalo)" : "Screen (reopen Zalo)", dark);
            for (String key : new String[] {"screen_privacy", "screen_awake", "screen_high_refresh", "screen_gray",
                    "screen_warm", "screen_immersive"}) {
                toggle(list, context, dark, key, key, false);
            }
        }
    }

    private static void toggle(LinearLayout list, Context context, boolean dark, String entry, String key,
            boolean fallback) {
        SearchIndex.toggleRow(list, context, SearchIndex.of(entry), NezumiPrefs.bool(context, key, fallback), dark,
            (button, checked) -> NezumiPrefs.of(context).edit().putBoolean(key, checked).apply());
    }

    private static View row(LinearLayout list, Context context, boolean dark, String entry) {
        View row = SearchIndex.row(context, SearchIndex.of(entry), true, dark);
        list.addView(row);
        return row;
    }

    private static AlertDialog.Builder dialog(Context context, boolean dark) {
        return new AlertDialog.Builder(context, dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
            : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }

    private static void choice(LinearLayout list, Context context, boolean dark, boolean vi, String entry,
            String key, String[] names, int fallback, Runnable changed) {
        row(list, context, dark, entry).setOnClickListener(view -> dialog(context, dark)
            .setTitle(SearchIndex.of(entry).title(vi))
            .setSingleChoiceItems(names, Math.max(0, Math.min(names.length - 1,
                NezumiPrefs.integer(context, key, fallback))), (shown, which) -> {
                    NezumiPrefs.of(context).edit().putInt(key, which).apply();
                    shown.dismiss();
                    if (changed != null) changed.run();
                })
            .show());
    }

    /** Effect, then curve, then speed, each in its own list. */
    private static void motion(LinearLayout list, Context context, boolean dark, boolean vi, String target,
            int effect) {
        row(list, context, dark, target).setOnClickListener(view -> pick(context, dark, target + "_effect",
            EFFECTS, effect, () -> pick(context, dark, target + "_curve", CURVES, 0,
                () -> pick(context, dark, target + "_speed", SPEEDS, 0, null))));
    }

    private static void pick(Context context, boolean dark, String key, String[] names, int fallback,
            Runnable next) {
        dialog(context, dark)
            .setSingleChoiceItems(names, Math.max(0, Math.min(names.length - 1,
                NezumiPrefs.integer(context, key, fallback))), (shown, which) -> {
                    NezumiPrefs.of(context).edit().putInt(key, which).apply();
                    shown.dismiss();
                    if (next != null) next.run();
                })
            .show();
    }

    private static void number(LinearLayout list, Context context, boolean dark, boolean vi, String entry,
            String key, int fallback, int min, int max) {
        row(list, context, dark, entry).setOnClickListener(view -> {
            SeekBar bar = new SeekBar(context);
            bar.setMax(max - min);
            bar.setProgress(Math.max(min, Math.min(max, NezumiPrefs.integer(context, key, fallback))) - min);
            int pad = Math.round(24 * context.getResources().getDisplayMetrics().density);
            bar.setPadding(pad, pad, pad, pad);
            AlertDialog shown = dialog(context, dark).setTitle(SearchIndex.of(entry).title(vi)).setView(bar)
                .setPositiveButton("OK", (d, which) ->
                    NezumiPrefs.of(context).edit().putInt(key, bar.getProgress() + min).apply())
                .show();
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                    shown.setTitle(SearchIndex.of(entry).title(vi) + ": " + (progress + min));
                }
                @Override public void onStartTrackingTouch(SeekBar seek) { }
                @Override public void onStopTrackingTouch(SeekBar seek) { }
            });
        });
    }
}
