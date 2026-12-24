package app.template.extension.zalo.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;

import java.util.WeakHashMap;

/** Switches in LiquidToggle's proportions and filled buttons as lit glass capsules. */
final class GlassControls {
    private GlassControls() { }

    private static final WeakHashMap<View, Boolean> DONE = new WeakHashMap<>();

    static void scan(View view, int depth) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (view instanceof CompoundButton) {
            toggle((CompoundButton) view);
            return;
        }
        button(view);
        if (depth > 22 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) scan(group.getChildAt(i), depth + 1);
    }

    /** 64x28dp track and 40x24dp capsule thumb, with LiquidToggle's colours. */
    private static void toggle(CompoundButton view) {
        if (DONE.containsKey(view)) return;
        try {
            // Framework Switch and SwitchCompat share these names; checkboxes have neither.
            java.lang.reflect.Method thumb = view.getClass().getMethod("setThumbDrawable", Drawable.class);
            java.lang.reflect.Method track = view.getClass().getMethod("setTrackDrawable", Drawable.class);
            float d = view.getResources().getDisplayMetrics().density;
            StateListDrawable tracks = new StateListDrawable();
            tracks.addState(new int[] {android.R.attr.state_checked}, capsule(0xFF34C759, 64 * d, 28 * d, 0));
            tracks.addState(new int[0], capsule(0x5C787880, 64 * d, 28 * d, 0));
            StateListDrawable thumbs = new StateListDrawable();
            // Pressed, the white thumb turns into clear glass with a lit rim.
            thumbs.addState(new int[] {android.R.attr.state_pressed}, capsule(0x33FFFFFF, 36 * d, 24 * d, 2 * d));
            thumbs.addState(new int[0], capsule(0xFFFFFFFF, 36 * d, 24 * d, 2 * d));
            thumb.invoke(view, thumbs);
            track.invoke(view, tracks);
            DONE.put(view, true);
        } catch (ReflectiveOperationException notASwitch) {
            DONE.put(view, true);
        }
    }

    private static Drawable capsule(int color, float width, float height, float inset) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(height);
        shape.setSize(Math.round(width), Math.round(height));
        if (inset == 0) return shape;
        shape.setStroke(Math.max(1, Math.round(inset / 3)), 0x99FFFFFF);
        return new android.graphics.drawable.InsetDrawable(shape, Math.round(inset));
    }

    private static void button(View view) {
        Drawable background = view.getBackground();
        if (background == null || background instanceof Glass || !view.isClickable() || view instanceof EditText
                || DONE.containsKey(view)) return;
        float d = view.getResources().getDisplayMetrics().density;
        int width = view.getWidth();
        int height = view.getHeight();
        if (height < 24 * d || height > 56 * d || width < height
                || width > view.getRootView().getWidth() * 0.95f) return;
        if (view instanceof ViewGroup && ((ViewGroup) view).getChildCount() > 2) return;
        DONE.put(view, true);
        // Only filled buttons: a ripple-only background would get a rim around nothing.
        Bitmap probe = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        android.graphics.Rect bounds = background.copyBounds();
        background.setBounds(0, 0, width, height);
        background.draw(new Canvas(probe));
        background.setBounds(bounds);
        int alpha = probe.getPixel(width / 2, Math.max(0, height / 8)) >>> 24;
        probe.recycle();
        if (alpha < 24) return;
        int left = view.getPaddingLeft(), top = view.getPaddingTop();
        int right = view.getPaddingRight(), bottom = view.getPaddingBottom();
        view.setBackground(new Glass(background, d));
        view.setPadding(left, top, right, bottom);
    }

    /** Keeps Zalo's own fill and states, rounds it to a capsule and adds sheen and rim light. */
    private static final class Glass extends DrawableWrapper {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float density;

        Glass(Drawable inner, float density) {
            super(inner);
            this.density = density;
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.RectF box = new android.graphics.RectF(getBounds());
            if (box.isEmpty()) return;
            float radius = box.height() / 2f;
            path.reset();
            path.addRoundRect(box, radius, radius, Path.Direction.CW);
            int save = canvas.save();
            canvas.clipPath(path);
            super.draw(canvas);
            canvas.restoreToCount(save);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, box.top, 0, box.bottom, new int[] {0x30FFFFFF, 0, 0x14FFFFFF},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            float stroke = density;
            box.inset(stroke / 2f, stroke / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setShader(new LinearGradient(box.left, box.top, box.right, box.bottom,
                new int[] {0x99FFFFFF, 0x14FFFFFF, 0x66FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(box, radius, radius, paint);
        }
    }
}
