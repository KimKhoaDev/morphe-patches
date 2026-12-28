package app.template.extension.zalo.glass;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * A "Demo" button on the sign-in screen that opens an offline preview with made-up chats. It signs
 * nobody in and reaches no account or server.
 */
final class DemoMode {
    private DemoMode() { }

    private static final String TAG = "nezumi-demo";
    private static final String[][] CHATS = {
        {"Demo Friend", "This is a sample message"}, {"Glass Fans", "An: the tabs look liquid"},
        {"Family", "Mom: dinner at 7?"}, {"Study Group", "Bao: notes are ready"},
        {"Weekend Trip", "Chi: photos uploaded"}, {"My Documents", "shopping-list.txt"},
    };

    static void scan(Activity activity, View decor) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        boolean[] found = new boolean[2];
        look(decor, found, 0);
        View button = content.findViewWithTag(TAG);
        if (found[0] && found[1]) {
            if (button == null) add(activity, content);
        } else if (button != null) {
            content.removeView(button);
        }
    }

    /** The sign-in screen offers both signing in and creating an account. */
    private static void look(View view, boolean[] found, int depth) {
        if (view.getVisibility() != View.VISIBLE || depth > 24) return;
        if (view instanceof TextView) {
            String text = ((TextView) view).getText().toString().trim().toLowerCase(Locale.ROOT);
            if (text.equals("đăng nhập") || text.equals("log in") || text.equals("login")) found[0] = true;
            if (text.startsWith("tạo tài khoản") || text.equals("đăng ký") || text.startsWith("create")
                    || text.equals("register") || text.equals("sign up")) {
                found[1] = true;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) look(group.getChildAt(i), found, depth + 1);
        }
    }

    private static int px(Activity activity, int dp) {
        return Math.round(dp * activity.getResources().getDisplayMetrics().density);
    }

    private static TextView pill(Activity activity, String value, int color) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(16);
        view.setTextColor(0xFFFFFFFF);
        view.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(px(activity, 24));
        shape.setColor(color);
        view.setBackground(shape);
        view.setPadding(px(activity, 22), px(activity, 12), px(activity, 22), px(activity, 12));
        return view;
    }

    private static void add(Activity activity, ViewGroup content) {
        TextView button = pill(activity, "Demo", 0xCC0A84FF);
        button.setTag(TAG);
        button.setOnClickListener(view -> open(activity));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        params.setMargins(0, px(activity, 48), px(activity, 16), 0);
        content.addView(button, params);
    }

    private static void open(Activity activity) {
        Dialog page = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(activity, 20), px(activity, 40), px(activity, 20), px(activity, 40));
        TextView title = new TextView(activity);
        title.setText("Demo preview (sample data)");
        title.setTextSize(24);
        title.setTextColor(0xFFFFFFFF);
        list.addView(title);
        for (String[] chat : CHATS) {
            TextView row = new TextView(activity);
            row.setText(chat[0] + "\n" + chat[1]);
            row.setTextSize(17);
            row.setTextColor(0xFFFFFFFF);
            row.setPadding(0, px(activity, 18), 0, px(activity, 18));
            row.setOnClickListener(view -> Motion.play(view, Motion.ROWS));
            list.addView(row);
        }
        TextView settings = pill(activity, "Glass settings", 0xFF2C2C2E);
        settings.setOnClickListener(view -> app.template.extension.zalo.settings.NezumiSettingsPage.open(activity, "glass_tab_style"));
        list.addView(settings);
        TextView close = pill(activity, "Close demo", 0xFF0A84FF);
        close.setOnClickListener(view -> page.dismiss());
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
        gap.topMargin = px(activity, 12);
        list.addView(close, gap);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        page.setContentView(scroll);
        page.show();
        for (int i = 0; i < list.getChildCount(); i++) Motion.play(list.getChildAt(i), Motion.ROWS);
    }
}
