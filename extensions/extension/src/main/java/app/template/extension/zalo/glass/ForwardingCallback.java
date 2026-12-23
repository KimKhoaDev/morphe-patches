package app.template.extension.zalo.glass;

import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/** Passes every window callback on unchanged; subclasses override what they observe. */
class ForwardingCallback implements Window.Callback {
    final Window.Callback target;

    ForwardingCallback(Window.Callback target) {
        this.target = target;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return target.dispatchKeyEvent(e); }
    @Override public boolean dispatchKeyShortcutEvent(KeyEvent e) { return target.dispatchKeyShortcutEvent(e); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { return target.dispatchTouchEvent(e); }
    @Override public boolean dispatchTrackballEvent(MotionEvent e) { return target.dispatchTrackballEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return target.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent e) { return target.dispatchPopulateAccessibilityEvent(e); }
    @Override public View onCreatePanelView(int id) { return target.onCreatePanelView(id); }
    @Override public boolean onCreatePanelMenu(int id, Menu m) { return target.onCreatePanelMenu(id, m); }
    @Override public boolean onPreparePanel(int id, View v, Menu m) { return target.onPreparePanel(id, v, m); }
    @Override public boolean onMenuOpened(int id, Menu m) { return target.onMenuOpened(id, m); }
    @Override public boolean onMenuItemSelected(int id, MenuItem m) { return target.onMenuItemSelected(id, m); }
    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams p) { target.onWindowAttributesChanged(p); }
    @Override public void onContentChanged() { target.onContentChanged(); }
    @Override public void onWindowFocusChanged(boolean f) { target.onWindowFocusChanged(f); }
    @Override public void onAttachedToWindow() { target.onAttachedToWindow(); }
    @Override public void onDetachedFromWindow() { target.onDetachedFromWindow(); }
    @Override public void onPanelClosed(int id, Menu m) { target.onPanelClosed(id, m); }
    @Override public boolean onSearchRequested() { return target.onSearchRequested(); }
    @Override public boolean onSearchRequested(SearchEvent e) { return target.onSearchRequested(e); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback c) { return target.onWindowStartingActionMode(c); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback c, int t) { return target.onWindowStartingActionMode(c, t); }
    @Override public void onActionModeStarted(ActionMode m) { target.onActionModeStarted(m); }
    @Override public void onActionModeFinished(ActionMode m) { target.onActionModeFinished(m); }
}
