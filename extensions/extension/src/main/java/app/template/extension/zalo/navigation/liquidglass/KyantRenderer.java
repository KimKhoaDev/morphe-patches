package app.template.extension.zalo.navigation.liquidglass;

import android.annotation.TargetApi;
import android.graphics.BlendMode;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/** Draws a LiquidGlassView with the AndroidLiquidGlass shaders (see {@link KyantShaders}). */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
final class KyantRenderer {
    private final RenderNode node = new RenderNode("KyantGlass");
    private final BackdropCapture capture = new BackdropCapture();
    private final int[] here = new int[2];
    private final int[] there = new int[2];
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RuntimeShader lens;
    private RuntimeShader highlight;
    private boolean broken;

    boolean draw(Canvas canvas, LiquidGlassView glass, Path clip, float radius, float blur,
            float refraction, boolean dispersion, float saturation, int tint) {
        View source = glass.backdropView();
        int width = glass.getWidth();
        int height = glass.getHeight();
        if (broken || source == null || !canvas.isHardwareAccelerated()) return false;
        int margin = (int) Math.ceil(blur * 2f);
        try {
            if (lens == null) {
                lens = new RuntimeShader(dispersion ? KyantShaders.DISPERSION : KyantShaders.REFRACTION);
                highlight = new RuntimeShader(KyantShaders.HIGHLIGHT);
                lensDispersion = dispersion;
            } else if (lensDispersion != dispersion) {
                lens = new RuntimeShader(dispersion ? KyantShaders.DISPERSION : KyantShaders.REFRACTION);
                lensDispersion = dispersion;
            }
            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(saturation);
            RenderEffect effect = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(matrix));
            if (blur > 0f) effect = RenderEffect.createBlurEffect(blur, blur, effect, Shader.TileMode.CLAMP);
            float band = Math.min(refraction, Math.min(width, height) / 2f);
            if (band > 0f) {
                lens.setFloatUniform("size", width, height);
                lens.setFloatUniform("offset", -margin, -margin);
                lens.setFloatUniform("cornerRadii", radius, radius, radius, radius);
                lens.setFloatUniform("refractionHeight", band);
                lens.setFloatUniform("refractionAmount", -refraction);
                lens.setFloatUniform("depthEffect", 0f);
                if (dispersion) lens.setFloatUniform("chromaticAberration", 1f);
                effect = RenderEffect.createChainEffect(
                    RenderEffect.createRuntimeShaderEffect(lens, "content"), effect);
            }
            node.setRenderEffect(effect);
        } catch (RuntimeException failure) {
            broken = true;
            return false;
        }
        glass.getLocationInWindow(here);
        source.getLocationInWindow(there);
        node.setPosition(-margin, -margin, width + margin, height + margin);
        Canvas recording = node.beginRecording(width + 2 * margin, height + 2 * margin);
        try {
            if (glass.backdropBaseColor() != 0) recording.drawColor(glass.backdropBaseColor());
            recording.translate(margin - (here[0] - there[0]), margin - (here[1] - there[1]));
            glass.setCapturingBackdrop(true);
            try {
                capture.draw(recording, source, glass);
            } finally {
                glass.setCapturingBackdrop(false);
            }
        } finally {
            node.endRecording();
        }
        int save = canvas.save();
        canvas.clipPath(clip);
        canvas.drawRenderNode(node);
        surface.setColor(tint);
        canvas.drawPath(clip, surface);
        canvas.restoreToCount(save);
        return true;
    }

    private boolean lensDispersion;

    /** Highlight.Default: 0.5dp blurred rim, white at 50%, 45 degrees, additive. */
    void highlight(Canvas canvas, View view, Path clip, float radius, float strength) {
        if (highlight == null || strength <= 0f) return;
        float density = view.getResources().getDisplayMetrics().density;
        highlight.setFloatUniform("size", view.getWidth(), view.getHeight());
        highlight.setFloatUniform("cornerRadii", radius, radius, radius, radius);
        highlight.setColorUniform("color", 0xFFFFFFFF);
        highlight.setFloatUniform("angle", (float) (Math.PI / 4));
        highlight.setFloatUniform("falloff", 1f);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth((float) Math.ceil(0.5f * density) * 2f);
        rim.setMaskFilter(new BlurMaskFilter(0.25f * density, BlurMaskFilter.Blur.NORMAL));
        rim.setShader(highlight);
        rim.setAlpha(Math.min(255, Math.round(127 * strength)));
        rim.setBlendMode(BlendMode.PLUS);
        int save = canvas.save();
        canvas.clipPath(clip);
        canvas.drawPath(clip, rim);
        canvas.restoreToCount(save);
    }

    /** The additive glow that follows the finger (InteractiveHighlight). */
    void glow(Canvas canvas, View view, Path clip, float x, float y, float progress) {
        if (progress <= 0.01f) return;
        float p = Math.min(1f, progress);
        light.setBlendMode(BlendMode.PLUS);
        light.setShader(null);
        light.setColor(Math.round(20 * p) << 24 | 0xFFFFFF);
        canvas.drawPath(clip, light);
        float r = Math.min(view.getWidth(), view.getHeight()) * 1.5f;
        light.setColor(0xFFFFFFFF);
        light.setShader(new RadialGradient(x, y, r, new int[] {Math.round(38 * p) << 24 | 0xFFFFFF,
            Math.round(38 * p) << 24 | 0xFFFFFF, 0x00FFFFFF}, new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(clip, light);
    }

    void release() {
        node.discardDisplayList();
        lens = null;
        highlight = null;
    }
}
