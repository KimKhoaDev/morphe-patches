// Stand-in for a YouTube Music only class that the unchanged southstar21 files call.
package app.southstar21.extension.youtubemusic.player;

public final class PlayerTweaksPatch {
    public static boolean miniCoverHidden() { return false; }
    public static boolean longPressSeek(android.view.View button, boolean forward) { return false; }
}
