package app.template.extension.zalo.navigation.liquidglass;

import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;

/** A floating glass capsule behind a header, refracting the list that scrolls beneath it. */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
public final class GlassHeaderDrawable extends Drawable {
    private final View header;
    private final View source;
    private final int baseColor;
    private final int tint;
    private final RenderNode node = new RenderNode("GlassHeader");
    private final RuntimeShader lens = new RuntimeShader(KyantShaders.REFRACTION);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final int[] here = new int[2];
    private final int[] there = new int[2];

    public GlassHeaderDrawable(View header, View source, boolean dark) {
        this.header = header;
        this.source = source;
        this.baseColor = dark ? 0xFF000000 : 0xFFFFFFFF;
        this.tint = dark ? 0x30202020 : 0x40FFFFFF;
    }

    @Override
    public void draw(Canvas canvas) {
        float density = header.getResources().getDisplayMetrics().density;
        int side = Math.round(8 * density);
        int top = Math.max(header.getPaddingTop(), Math.round(3 * density));
        int width = header.getWidth() - 2 * side;
        int height = header.getHeight() - top - Math.round(3 * density);
        if (width <= 0 || height <= 0 || !canvas.isHardwareAccelerated()) return;
        float radius = height / 2f;
        lens.setFloatUniform("size", width, height);
        lens.setFloatUniform("offset", 0f, 0f);
        lens.setFloatUniform("cornerRadii", radius, radius, radius, radius);
        lens.setFloatUniform("refractionHeight", Math.min(radius, 16 * density));
        lens.setFloatUniform("refractionAmount", -24 * density);
        lens.setFloatUniform("depthEffect", 0f);
        node.setRenderEffect(RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(lens, "content"),
            RenderEffect.createBlurEffect(2 * density, 2 * density, Shader.TileMode.CLAMP)));
        node.setPosition(0, 0, width, height);
        header.getLocationInWindow(here);
        source.getLocationInWindow(there);
        Canvas recording = node.beginRecording(width, height);
        try {
            recording.drawColor(baseColor);
            recording.translate(there[0] - here[0] - side - source.getScrollX(), there[1] - here[1] - top - source.getScrollY());
            source.draw(recording);
        } finally {
            node.endRecording();
        }
        shape.reset();
        shape.addRoundRect(0, 0, width, height, radius, radius, Path.Direction.CW);
        int save = canvas.save();
        canvas.translate(side, top);
        canvas.clipPath(shape);
        canvas.drawRenderNode(node);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(tint);
        canvas.drawPath(shape, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * density);
        paint.setColor(0x55FFFFFF);
        canvas.drawPath(shape, paint);
        canvas.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha) { }

    @Override public void setColorFilter(ColorFilter filter) { }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
