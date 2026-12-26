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
public final class BuiltRectangle implements IRenderer {
    private SizeState size;
    private QuadRadiusState radius;
    private QuadColorState color;
    private float smoothness;

    public BuiltRectangle(SizeState size, QuadRadiusState radius, QuadColorState color, float smoothness) {
        this.size = size;
        this.radius = radius;
        this.color = color;
        this.smoothness = smoothness;
    }

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        BufferRenderer.submit(CRenderPipelines.RECTANGLE_PIPLINE, null,
                BufferRenderer.quad(matrix, x, y, z, size, color),
                BufferRenderer.shape(size, radius, smoothness));
    }
}
