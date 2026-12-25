package app.template.extension.zalo.navigation;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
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
 * A "Demo" button on the login screen that opens an offline preview of the glass design. Every chat
 * in it is made up; it never signs in, reads an account or uses the network.
 */
public final class DemoScreen {
    private DemoScreen() { }

    private static final String TAG = "nezumi-demo";

    /** Shows the button while the login screen is up and removes it afterwards. */
    public static void scan(Activity activity, View decor) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        int[] found = new int[1];
        find(content, found, 0);
        View button = content.findViewWithTag(TAG);
        boolean login = found[0] == 3;
        if (login && button == null) content.addView(button(activity), params(activity));
        if (!login && button != null) content.removeView(button);
    }

    /** Sets bit 1 for a sign-in label and bit 2 for a create-account label. */
    private static void find(View view, int[] found, int depth) {
        if (view.getVisibility() != View.VISIBLE || TAG.equals(view.getTag())) return;
        CharSequence text = view instanceof TextView ? ((TextView) view).getText() : view.getContentDescription();
        if (text != null && text.length() < 40) {
            String label = text.toString().trim().toLowerCase(Locale.ROOT);
            if (label.equals("đăng nhập") || label.equals("log in") || label.equals("login")
                    || label.equals("sign in")) found[0] |= 1;
            if (label.startsWith("tạo tài khoản") || label.startsWith("đăng ký") || label.startsWith("create")
                    || label.startsWith("register") || label.startsWith("sign up")) found[0] |= 2;
        }
        if (depth > 20 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) find(group.getChildAt(i), found, depth + 1);
    }

    private static int px(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static TextView text(Context context, String value, int sp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private static FrameLayout.LayoutParams params(Context context) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        params.setMargins(0, px(context, 48), px(context, 16), 0);
        return params;
    }

    private static View button(Activity activity) {
        TextView button = text(activity, "Demo", 15, 0xFFFFFFFF);
        button.setTag(TAG);
        button.setPadding(px(activity, 20), px(activity, 10), px(activity, 20), px(activity, 10));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xFF0A84FF);
        shape.setCornerRadius(px(activity, 24));
        button.setBackground(shape);
        button.setElevation(px(activity, 8));
        button.setOnClickListener(view -> open(activity));
        return button;
    }

    /** Stands in for Zalo's pager, which the tab bar asks for the current page. */
    public static final class Pager extends FrameLayout {
        private int current;

        public Pager(Context context) {
            super(context);
        }

        public int getCurrentItem() {
            return current;
        }
    }

    private static void open(Activity activity) {
        Dialog page = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        FrameLayout root = new FrameLayout(activity);
        Pager pager = new Pager(activity);
        pager.setBackgroundColor(0xFF000000);
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(activity, 16), px(activity, 40), px(activity, 16), px(activity, 120));
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        pager.addView(scroll);

        LinearLayout tabs = new LinearLayout(activity);
        String[] names = {"Chats", "Contacts", "Timeline", "Me"};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView tab = text(activity, names[i], 13, 0xFFFFFFFF);
            tab.setGravity(Gravity.CENTER);
            tab.setOnClickListener(view -> {
                pager.current = index;
                fill(list, names[index]);
            });
            tabs.addView(tab, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        root.addView(tabs, new FrameLayout.LayoutParams(-1, px(activity, 64), Gravity.BOTTOM));
        fill(list, names[0]);
        page.setContentView(root);
        page.show();
        page.getWindow().setLayout(-1, -1);

        // The glass bar draws the plain tabs, so they must be laid out first.
        tabs.post(() -> {
            View bar = KyantTabs.create(tabs, pager, 0xFF000000);
            if (bar == null) return;
            tabs.setAlpha(0f);
            root.addView(bar, new FrameLayout.LayoutParams(-1, px(activity, 96), Gravity.BOTTOM));
        });
    }

    private static void fill(LinearLayout list, String title) {
        Context context = list.getContext();
        list.removeAllViews();
        TextView heading = text(context, title + " · Demo", 28, 0xFF4C8DFF);
        heading.setPadding(0, 0, 0, px(context, 12));
        list.addView(heading);
        int[] colors = {0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFBF5AF2, 0xFFFF375F, 0xFF40C8E0};
        for (int i = 1; i <= 20; i++) {
            TextView row = text(context, "Sample contact " + i + "\nThis is a made-up demo message.", 16,
                0xFFFFFFFF);
            GradientDrawable card = new GradientDrawable();
            card.setColor(colors[i % colors.length] & 0x66FFFFFF);
            card.setCornerRadius(px(context, 20));
            row.setBackground(card);
            row.setPadding(px(context, 18), px(context, 14), px(context, 18), px(context, 14));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = px(context, 8);
            list.addView(row, params);
        }
    }
}
