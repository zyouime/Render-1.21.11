package me.zyouime.mre.renderers.impl;

import lombok.Data;
import me.zyouime.mre.builders.states.QuadColorState;
import me.zyouime.mre.builders.states.QuadRadiusState;
import me.zyouime.mre.builders.states.SizeState;
import me.zyouime.mre.renderers.IRenderer;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.CRenderPipelines;
import org.joml.Matrix4f;

@Data
public final class BuiltBlur implements IRenderer {
    private SizeState size;
    private QuadRadiusState radius;
    private QuadColorState color;
    private float smoothness;
    private float blurRadius;

    public BuiltBlur(SizeState size, QuadRadiusState radius, QuadColorState color, float smoothness,
            float blurRadius) {
        this.size = size;
        this.radius = radius;
        this.color = color;
        this.smoothness = smoothness;
        this.blurRadius = blurRadius;
    }

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        BufferRenderer.submit(CRenderPipelines.BLUR_PIPLINE, null,
                BufferRenderer.quad(matrix, x, y, z, size, color),
                BufferRenderer.shape(size, radius, smoothness, blurRadius));
    }
}
