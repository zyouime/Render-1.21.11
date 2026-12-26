package me.zyouime.mre.renderers.impl;

import lombok.Data;
import me.zyouime.mre.msdf.MsdfFont;
import me.zyouime.mre.providers.ColorProvider;
import me.zyouime.mre.renderers.IRenderer;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.CRenderPipelines;
import org.joml.Matrix4f;

@Data
public final class BuiltText implements IRenderer {
    private MsdfFont font;
    private String text;
    private float size;
    private float thickness;
    private int color;
    private float smoothness;
    private float spacing;
    private int outlineColor;
    private float outlineThickness;

    public BuiltText(MsdfFont font, String text, float size, float thickness,
            int color, float smoothness, float spacing, int outlineColor, float outlineThickness) {
        this.font = font;
        this.text = text;
        this.size = size;
        this.thickness = thickness;
        this.color = color;
        this.smoothness = smoothness;
        this.spacing = spacing;
        this.outlineColor = outlineColor;
        this.outlineThickness = outlineThickness;
    }

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        String text = this.text;
        if (text.isEmpty() || !this.font.hasVisibleGlyph(text)) return;
        MsdfFont font = this.font;
        float size = this.size, spacing = this.spacing;
        int color = this.color;
        float range = font.getAtlas().range();
        float weight = thickness, smoothing = smoothness, outline = outlineThickness;
        float[] rgba = ColorProvider.normalize(outlineColor);
        BufferRenderer.submit(CRenderPipelines.MSDF_FONT_PIPLINE, font.getTexture(),
                consumer -> font.applyGlyphs(matrix, consumer, text, size,
                        (weight + outline * 0.5f) * 0.5f * size, spacing,
                        x, y + font.getMetrics().baselineHeight() * size, z, color),
                writer -> writer.putVec4(rgba[0], rgba[1], rgba[2], rgba[3])
                        .putFloat(range).putFloat(weight).putFloat(smoothing).putFloat(outline));
    }
}
