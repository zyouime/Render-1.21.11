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
public final class BuiltBorder implements IRenderer {
    private SizeState size;
    private QuadRadiusState radius;
    private QuadColorState color;
    private float thickness;
    private float internalSmoothness;
    private float externalSmoothness;

    public BuiltBorder(SizeState size, QuadRadiusState radius, QuadColorState color, float thickness,
            float internalSmoothness, float externalSmoothness) {
        this.size = size;
        this.radius = radius;
        this.color = color;
        this.thickness = thickness;
        this.internalSmoothness = internalSmoothness;
        this.externalSmoothness = externalSmoothness;
    }

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        BufferRenderer.submit(CRenderPipelines.BORDER_PIPLINE, null,
                BufferRenderer.quad(matrix, x, y, z, size, color),
                BufferRenderer.shape(size, radius, internalSmoothness, externalSmoothness, thickness));
    }
}
