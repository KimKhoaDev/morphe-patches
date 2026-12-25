package app.template.extension.zalo.glass;

import android.content.Context;

/** The settings rows of the two patches in this package; both open the glass settings. */
public final class GlassStudio {
    private GlassStudio() { }

    public static void showGlass(Context context, boolean dark, boolean vi) {
        GlassHub.show(context);
    }

    public static void showScreen(Context context, boolean dark, boolean vi) {
        GlassHub.show(context);
    }
}
