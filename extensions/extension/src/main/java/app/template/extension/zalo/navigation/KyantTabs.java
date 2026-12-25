package app.template.extension.zalo.navigation;

import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import app.template.extension.zalo.buglog.NezumiLog;
import app.template.extension.zalo.buglog.Patch;
import app.template.extension.zalo.settings.NezumiPrefs;
import dalvik.system.InMemoryDexClassLoader;

/** Loads the Compose tab bar (the glasstabs dex in assets) and feeds it Zalo's own tabs. */
final class KyantTabs {
    private KyantTabs() { }

    /** Set while a first draw is unproven, so a crash disables the bar at the next start. */
    private static final String PENDING = "kyant_tabs_pending_2";
    private static Method factory;

    /** The new bar, or null to keep the previous one. */
    static View create(View tabBar, View pager, int baseColor) {
        Context context = tabBar.getContext();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                ) return null;
        if (NezumiPrefs.bool(context, PENDING, false)) return report(context, "off after a crash");
        try {
            View[] tabs = items(tabBar);
            if (tabs == null) return report(context, "tab row not found");
            Method current = pager.getClass().getMethod("getCurrentItem");
            IntSupplier selected = () -> {
                try {
                    return Math.max(0, Math.min(tabs.length - 1, (Integer) current.invoke(pager)));
                } catch (ReflectiveOperationException failure) {
                    return 0;
                }
            };
            IntConsumer select = position -> tabs[position].performClick();
            NezumiPrefs.of(context).edit().putBoolean(PENDING, true).commit();
            View bar = (View) factory(context).invoke(null, context, pager, tabs, selected, select, baseColor,
                (IntSupplier) () -> NezumiPrefs.integer(context, app.template.extension.zalo.glass.GlassHub.STYLE, 0),
                (Runnable) () -> app.template.extension.zalo.glass.GlassHub.show(context, tabs[tabs.length - 1]));
            tabBar.postDelayed(() -> NezumiPrefs.of(context).edit().putBoolean(PENDING, false).apply(), 4000);
            return bar;
        } catch (Exception | LinkageError failure) {
            NezumiPrefs.of(context).edit().putBoolean(PENDING, false).apply();
            NezumiLog.e(Patch.LIQUID_GLASS_NAVIGATION_BAR, "KyantTabs", "Compose tab bar unavailable", failure);
            Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
            return report(context, cause.toString());
        }
    }

    /** Says on screen why the old bar is showing, so it can be reported from a screenshot. */
    private static View report(Context context, String reason) {
        android.widget.Toast.makeText(context, "Kyant tabs: " + reason, android.widget.Toast.LENGTH_LONG).show();
        return null;
    }

    private static synchronized Method factory(Context context) throws IOException, ReflectiveOperationException {
        if (factory != null) return factory;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = context.getAssets().open("nezumi_glasstabs.dex")) {
            byte[] buffer = new byte[65536];
            for (int read; (read = in.read(buffer)) > 0;) bytes.write(buffer, 0, read);
        }
        ClassLoader loader = new InMemoryDexClassLoader(ByteBuffer.wrap(bytes.toByteArray()),
            Context.class.getClassLoader());
        factory = loader.loadClass("app.template.glasstabs.GlassTabsEntry").getMethod("create",
            Context.class, View.class, View[].class, IntSupplier.class, IntConsumer.class, int.class,
            IntSupplier.class, Runnable.class);
        return factory;
    }

    /** The first row of 3 to 6 similarly wide children: the individual tabs. */
    private static View[] items(View root) {
        List<View> queue = new ArrayList<>();
        queue.add(root);
        for (int next = 0; next < queue.size() && next < 60; next++) {
            if (!(queue.get(next) instanceof ViewGroup)) continue;
            ViewGroup group = (ViewGroup) queue.get(next);
            List<View> row = new ArrayList<>();
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                queue.add(child);
                if (child.getVisibility() == View.VISIBLE && child.getWidth() > 0) row.add(child);
            }
            if (row.size() < 3 || row.size() > 6) continue;
            // Widths differ (Zalo widens the selected tab), so only require a side-by-side row.
            boolean sideBySide = true;
            for (int i = 1; i < row.size(); i++) sideBySide &= row.get(i).getLeft() > row.get(i - 1).getLeft();
            if (sideBySide) return row.toArray(new View[0]);
        }
        return null;
    }
}
