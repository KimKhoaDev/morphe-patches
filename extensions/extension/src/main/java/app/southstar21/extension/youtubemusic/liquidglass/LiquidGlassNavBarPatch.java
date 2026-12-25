// Stand-in for southstar21's YouTube Music wiring; their tab bar reads only these values from it.
package app.southstar21.extension.youtubemusic.liquidglass;

public final class LiquidGlassNavBarPatch {
    private LiquidGlassNavBarPatch() { }

    static final String TAG = "southstar21-glass";

    public static int blurRadiusDp() { return 4; }

    public static int refractionPercent() { return 60; }

    public static boolean southstar21Style() { return true; }
}
