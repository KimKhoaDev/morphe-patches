package app.template.extension.zalo.glass;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;
import app.template.extension.zalo.settings.NezumiSettingsPage;
import app.template.extension.zalo.ui.ZaloUi;

/** The glass settings: opens out of the Me tab like an app launching and closes back into it. */
public final class GlassHub {
    private GlassHub() { }

    public static final String STYLE = "glass_tab_style";
    public static final String ALWAYS_LABELS = "glass_tab_always_labels";
    private static final PathInterpolator OPEN = new PathInterpolator(0.2f, 0.9f, 0.15f, 1f);
    private static final PathInterpolator CLOSE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
    private static final PathInterpolator SETTLE = new PathInterpolator(0.25f, 1f, 0.35f, 1f);
    private static final int BLUE = 0xFF0A84FF;

    public static void show(Context context) {
        show(context, null);
    }

    /** @param from the Me tab, the spot the screen grows out of; null opens from the bottom right. */
    public static void show(Context context, View from) {
        try {
            new Screen(context, from).open();
        } catch (RuntimeException | LinkageError failure) {
            NezumiLog.swallowedOnce(Patch.LIQUID_GLASS_EVERYWHERE, "GlassHub", "open failed", failure);
        }
    }

    private static final class Screen {
        private final Context context;
        private final View from;
        private final float d;
        private final boolean dark;
        private final boolean vi = java.util.Locale.getDefault().getLanguage().equals("vi");
        private final int ink;
        private final int card;
        private final int[] origin = new int[4];
        private final FrameLayout panel;
        private final Dialog dialog;
        private android.animation.ValueAnimator animator;
        private float progress;
        private View sub;
        private boolean closing;

        Screen(Context context, View from) {
            this.context = context;
            this.from = from;
            d = context.getResources().getDisplayMetrics().density;
            dark = ZaloUi.isDarkMode(context);
            ink = dark ? 0xFFFFFFFF : 0xFF000000;
            card = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
            dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar) {
                @Override public void onBackPressed() { back(); }
            };
            panel = new FrameLayout(context);
        }

        void open() {
            panel.setBackgroundColor(background());
            panel.setClipToOutline(true);
            panel.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    float p = progress;
                    outline.setRoundRect(mix(origin[0], 0, p), mix(origin[1], 0, p),
                        mix(origin[2], view.getWidth(), p), mix(origin[3], view.getHeight(), p),
                        mix((origin[2] - origin[0]) / 2f, p >= 1f ? 0 : 36 * d, Math.min(1f, p)));
                }
            });
            panel.addView(main());
            panel.setAlpha(0f);
            dialog.setContentView(panel);
            dialog.setOnKeyListener((shown, code, event) -> {
                if (code != KeyEvent.KEYCODE_BACK) return false;
                if (event.getAction() == KeyEvent.ACTION_UP) back();
                return true;
            });
            dialog.show();
            dialog.getWindow().setLayout(-1, -1);
            dialog.getWindow().setWindowAnimations(0);
            panel.post(() -> {
                measureOrigin();
                animate(1f, 520, OPEN, null);
            });
        }

        private void measureOrigin() {
            int[] here = new int[2];
            panel.getLocationOnScreen(here);
            int size = px(48);
            int cx = panel.getWidth() - px(40);
            int cy = panel.getHeight() - px(48);
            if (from != null && from.isAttachedToWindow()) {
                int[] at = new int[2];
                from.getLocationOnScreen(at);
                cx = at[0] - here[0] + from.getWidth() / 2;
                cy = at[1] - here[1] + from.getHeight() / 2;
            }
            origin[0] = cx - size / 2;
            origin[1] = cy - size / 2;
            origin[2] = cx + size / 2;
            origin[3] = cy + size / 2;
        }

        private void animate(float target, int millis, PathInterpolator curve, Runnable end) {
            if (animator != null) animator.cancel();
            animator = android.animation.ValueAnimator.ofFloat(progress, target);
            animator.setDuration(millis);
            animator.setInterpolator(curve);
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                panel.setAlpha(Math.min(1f, progress * 4f));
                View page = panel.getChildAt(0);
                page.setPivotX((origin[0] + origin[2]) / 2f);
                page.setPivotY((origin[1] + origin[3]) / 2f);
                page.setScaleX(mix(0.7f, 1f, progress));
                page.setScaleY(mix(0.7f, 1f, progress));
                panel.invalidateOutline();
                if (end != null && a.getAnimatedFraction() >= 1f) end.run();
            });
            animator.start();
        }

        private void back() {
            if (sub != null) {
                View leaving = sub;
                sub = null;
                leaving.animate().translationX(panel.getWidth()).setDuration(380).setInterpolator(SETTLE)
                    .withEndAction(() -> panel.removeView(leaving)).start();
                panel.getChildAt(0).animate().translationX(0f).alpha(1f).setDuration(380)
                    .setInterpolator(SETTLE).start();
            } else if (!closing) {
                closing = true;
                animate(0f, 380, CLOSE, dialog::dismiss);
            }
        }

        private void push(String title, java.util.function.Consumer<LinearLayout> fill) {
            if (sub != null || closing) return;
            LinearLayout list = new LinearLayout(context);
            sub = scroller(list);
            header(list, title);
            fill.accept(list);
            panel.addView(sub);
            sub.setTranslationX(panel.getWidth());
            sub.animate().translationX(0f).setDuration(420).setInterpolator(SETTLE).start();
            panel.getChildAt(0).animate().translationX(-panel.getWidth() / 4f).alpha(0.4f).setDuration(420)
                .setInterpolator(SETTLE).start();
        }

        private View main() {
            LinearLayout list = new LinearLayout(context);
            View page = scroller(list);
            header(list, "Nezumi");
            TextView subtitle = text(vi ? "Thanh tab kính lỏng & giao diện" : "Liquid glass tabs & appearance",
                14, 0xFF8E8E93);
            subtitle.setPadding(px(4), px(4), 0, px(4));
            list.addView(subtitle);
            caption(list, vi ? "PHONG CÁCH THANH TAB" : "TAB BAR STYLE");
            segments(list, STYLE, new String[] {"Kyant", "Southstar", "Clear"}, 0, null);
            caption(list, vi ? "HIỂN THỊ" : "DISPLAY");
            LinearLayout display = group(list);
            toggle(display, vi ? "Luôn hiện tên tab" : "Always show tab labels", ALWAYS_LABELS, false);
            caption(list, vi ? "TÙY CHỈNH" : "CUSTOMIZE");
            LinearLayout group = group(list);
            link(group, 0xFFBF5AF2, "\u2728", vi ? "Hoạt ảnh" : "Animations", this::animations);
            divider(group);
            link(group, BLUE, "\u25C9", vi ? "Kính" : "Glass", this::glass);
            divider(group);
            link(group, 0xFF30D158, "\u25D0", vi ? "Màn hình" : "Screen", this::screen);
            divider(group);
            link(group, 0xFFFF9F0A, "\u2699", vi ? "Tất cả cài đặt" : "All settings",
                () -> NezumiSettingsPage.open(context, "glass_everywhere"));
            return page;
        }

        private void animations() {
            push(vi ? "Hoạt ảnh" : "Animations", list -> {
                caption(list, vi ? "TRÒ CHUYỆN" : "CHAT");
                toggle(group(list), vi ? "Tin nhắn trượt lên khi gửi" : "Slide up on send", SendMorph.ENABLED, true);
                motion(list, vi ? "DÒNG DANH SÁCH" : "LIST ROWS", Motion.ROWS);
                motion(list, vi ? "HỘP THOẠI" : "DIALOGS", Motion.DIALOG);
                motion(list, vi ? "MÀN HÌNH" : "SCREENS", Motion.SCREEN);
            });
        }

        private void motion(LinearLayout list, String title, String target) {
            caption(list, title);
            LinearLayout group = group(list);
            TextView preview = text(vi ? "Chạm để xem thử" : "Tap to preview", 17, BLUE);
            preview.setGravity(Gravity.CENTER);
            preview.setPadding(0, px(16), 0, px(16));
            preview.setOnClickListener(view -> Motion.play(view, target));
            group.addView(preview);
            slider(group, vi ? "Hiệu ứng" : "Effect", target + "_effect", Motion.defaultEffect(target), 0,
                Motion.EFFECTS.length - 1, Motion.EFFECTS, () -> Motion.play(preview, target));
            slider(group, vi ? "Đường cong" : "Curve", target + "_curve", 0, 0, Motion.CURVES.length - 1,
                Motion.CURVES, () -> Motion.play(preview, target));
            slider(group, vi ? "Tốc độ" : "Speed", target + "_speed", 0, 0, 1, Motion.SPEEDS,
                () -> Motion.play(preview, target));
        }

        private void glass() {
            push(vi ? "Kính" : "Glass", list -> {
                caption(list, vi ? "HỘP THOẠI" : "DIALOGS");
                LinearLayout group = group(list);
                toggle(group, vi ? "Hộp thoại kính" : "Glass dialogs", GlassEverywhere.DIALOGS, true);
                slider(group, vi ? "Độ mờ nền" : "Blur", GlassEverywhere.BLUR, 24, 0, 60, null, null);
                slider(group, vi ? "Độ đục" : "Opacity", GlassEverywhere.OPACITY, 72, 40, 100, null, null);
                slider(group, vi ? "Bo góc" : "Corners", GlassEverywhere.CORNER, 28, 0, 48, null, null);
            });
        }

        private void screen() {
            push(vi ? "Màn hình" : "Screen", list -> {
                caption(list, vi ? "ÁP DỤNG KHI MỞ LẠI" : "APPLIES WHEN ZALO IS REOPENED");
                LinearLayout group = group(list);
                toggle(group, vi ? "Chặn chụp màn hình" : "Privacy screen", ScreenExtras.PRIVACY, false);
                toggle(group, vi ? "Giữ màn hình sáng" : "Keep screen on", ScreenExtras.AWAKE, false);
                toggle(group, vi ? "Tần số quét cao nhất" : "Highest refresh rate", ScreenExtras.SMOOTH, false);
                toggle(group, vi ? "Đen trắng" : "Grayscale", ScreenExtras.GRAY, false);
                toggle(group, vi ? "Lọc ánh sáng xanh" : "Warm night filter", ScreenExtras.WARM, false);
                toggle(group, vi ? "Ẩn thanh điều hướng" : "Hide navigation bar", ScreenExtras.IMMERSIVE, false);
            });
        }

        // ---- building blocks ----

        private int background() {
            return dark ? 0xFF000000 : 0xFFF2F2F7;
        }

        private View scroller(LinearLayout list) {
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(px(16), px(48), px(16), px(48));
            ScrollView scroll = new ScrollView(context);
            scroll.setBackgroundColor(background());
            scroll.setClickable(true);
            scroll.addView(list);
            return scroll;
        }

        private void header(LinearLayout list, String title) {
            TextView back = text("\u2039", 30, BLUE);
            back.setGravity(Gravity.CENTER);
            back.setBackground(round(22, card));
            back.setContentDescription("Back");
            squish(back);
            back.setOnClickListener(view -> back());
            list.addView(back, new LinearLayout.LayoutParams(px(44), px(44)));
            TextView heading = text(title, 34, ink);
            heading.getPaint().setFakeBoldText(true);
            heading.setPadding(px(4), px(14), 0, 0);
            list.addView(heading);
        }

        private void caption(LinearLayout list, String value) {
            TextView view = text(value, 13, 0xFF8E8E93);
            view.setPadding(px(16), px(24), 0, px(8));
            list.addView(view);
        }

        private LinearLayout group(LinearLayout list) {
            LinearLayout group = new LinearLayout(context);
            group.setOrientation(LinearLayout.VERTICAL);
            group.setBackground(round(22, card));
            group.setPadding(0, px(2), 0, px(2));
            list.addView(group);
            return group;
        }

        private void divider(LinearLayout group) {
            View line = new View(context);
            line.setBackgroundColor(dark ? 0xFF2C2C2E : 0xFFE5E5EA);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(d * 0.6f)));
            params.leftMargin = px(62);
            params.rightMargin = px(16);
            group.addView(line, params);
        }

        private LinearLayout row(LinearLayout group) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px(16), px(12), px(16), px(12));
            group.addView(row);
            return row;
        }

        private void link(LinearLayout group, int tint, String glyph, String name, Runnable action) {
            LinearLayout row = row(group);
            TextView icon = text(glyph, 17, 0xFFFFFFFF);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(round(10, tint));
            row.addView(icon, new LinearLayout.LayoutParams(px(32), px(32)));
            TextView label = text(name, 17, ink);
            label.setPadding(px(14), 0, 0, 0);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(text("\u203A", 22, 0xFF8E8E93));
            squish(row);
            row.setOnClickListener(view -> action.run());
        }

        private void toggle(LinearLayout group, String name, String key, boolean fallback) {
            LinearLayout row = row(group);
            row.addView(text(name, 17, ink), new LinearLayout.LayoutParams(0, -2, 1f));
            Switch control = new Switch(context);
            control.setChecked(NezumiPrefs.bool(context, key, fallback));
            int[][] states = {{android.R.attr.state_checked}, {}};
            control.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
            control.setTrackTintList(new ColorStateList(states, new int[] {0xFF30D158, 0xFF8E8E93}));
            control.setOnCheckedChangeListener(
                (button, on) -> NezumiPrefs.of(context).edit().putBoolean(key, on).apply());
            row.addView(control);
        }

        private void slider(LinearLayout group, String name, String key, int fallback, int min, int max,
                String[] names, Runnable changed) {
            int current = Math.max(min, Math.min(max, NezumiPrefs.integer(context, key, fallback)));
            LinearLayout top = row(group);
            top.setPadding(px(16), px(10), px(16), 0);
            top.addView(text(name, 17, ink), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView value = text(names == null ? String.valueOf(current) : names[current], 17, 0xFF8E8E93);
            top.addView(value);
            SeekBar bar = new SeekBar(context);
            bar.setMax(max - min);
            bar.setProgress(current - min);
            bar.setProgressTintList(ColorStateList.valueOf(BLUE));
            bar.setThumbTintList(ColorStateList.valueOf(dark ? 0xFFFFFFFF : BLUE));
            bar.setPadding(px(24), px(10), px(24), px(12));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                    value.setText(names == null ? String.valueOf(progress + min) : names[progress + min]);
                    if (fromUser) NezumiPrefs.of(context).edit().putInt(key, progress + min).apply();
                }
                @Override public void onStartTrackingTouch(SeekBar seek) { }
                @Override public void onStopTrackingTouch(SeekBar seek) {
                    if (changed != null) changed.run();
                }
            });
            group.addView(bar);
        }

        private void segments(LinearLayout list, String key, String[] names, int fallback, Runnable changed) {
            FrameLayout box = new FrameLayout(context);
            box.setBackground(round(26, dark ? 0xFF1C1C1E : 0xFFE3E3E8));
            box.setPadding(px(4), px(4), px(4), px(4));
            View thumb = new View(context);
            thumb.setBackground(round(22, dark ? 0xFF48484A : 0xFFFFFFFF));
            box.addView(thumb, new FrameLayout.LayoutParams(0, -1));
            LinearLayout labels = new LinearLayout(context);
            box.addView(labels, new FrameLayout.LayoutParams(-1, -1));
            for (int i = 0; i < names.length; i++) {
                int choice = i;
                TextView label = text(names[i], 15, ink);
                label.setGravity(Gravity.CENTER);
                squish(label);
                label.setOnClickListener(view -> {
                    boolean restart = (choice == 1) != (NezumiPrefs.integer(context, key, fallback) == 1);
                    NezumiPrefs.of(context).edit().putInt(key, choice).apply();
                    if (restart) android.widget.Toast.makeText(context,
                        vi ? "Đóng hẳn Zalo rồi mở lại" : "Close Zalo completely and reopen it",
                        android.widget.Toast.LENGTH_LONG).show();
                    thumb.setScaleX(1.18f);
                    thumb.setScaleY(1.18f);
                    thumb.animate().translationX(choice * thumb.getWidth()).scaleX(1f).scaleY(1f)
                        .setDuration(460).setInterpolator(SETTLE).start();
                });
                labels.addView(label, new LinearLayout.LayoutParams(0, -1, 1f));
            }
            box.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
                int width = (r - l - px(8)) / names.length;
                if (width <= 0 || thumb.getLayoutParams().width == width) return;
                box.post(() -> {
                    thumb.getLayoutParams().width = width;
                    thumb.requestLayout();
                    thumb.setTranslationX(width * NezumiPrefs.integer(context, key, fallback));
                });
            });
            list.addView(box, new LinearLayout.LayoutParams(-1, px(52)));
        }

        private TextView text(String value, int sp, int color) {
            TextView view = new TextView(context);
            view.setText(value);
            view.setTextSize(sp);
            view.setTextColor(color);
            return view;
        }

        private GradientDrawable round(int radius, int color) {
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(radius * d);
            shape.setColor(color);
            return shape;
        }

        private static void squish(View view) {
            view.setOnTouchListener((touched, event) -> {
                int what = event.getActionMasked();
                if (what == MotionEvent.ACTION_MOVE) return false;
                boolean down = what == MotionEvent.ACTION_DOWN;
                touched.animate().scaleX(down ? 0.95f : 1f).scaleY(down ? 0.92f : 1f)
                    .setDuration(down ? 120 : 420).setInterpolator(SETTLE).start();
                return false;
            });
        }

        private int px(int dp) {
            return Math.round(d * dp);
        }

        private static int mix(int a, int b, float p) {
            return Math.round(a + (b - a) * p);
        }

        private static float mix(float a, float b, float p) {
            return a + (b - a) * p;
        }
    }
}
