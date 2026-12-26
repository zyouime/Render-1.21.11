package me.zyouime.mre.renderers.impl;

import lombok.Data;
import me.zyouime.mre.builders.states.QuadColorState;
import me.zyouime.mre.builders.states.QuadRadiusState;
import me.zyouime.mre.builders.states.SizeState;
import me.zyouime.mre.renderers.IRenderer;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.CRenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix4f;

@Data
public final class BuiltTexture implements IRenderer {
    private SizeState size;
    private QuadRadiusState radius;
    private QuadColorState color;
    private float smoothness;
    private float u;
    private float v;
    private float texWidth;
    private float texHeight;
    private AbstractTexture glTexture;

    public BuiltTexture(SizeState size, QuadRadiusState radius, QuadColorState color, float smoothness,
            float u, float v, float texWidth, float texHeight, AbstractTexture glTexture) {
        this.size = size;
        this.radius = radius;
        this.color = color;
        this.smoothness = smoothness;
        this.u = u;
        this.v = v;
        this.texWidth = texWidth;
        this.texHeight = texHeight;
        this.glTexture = glTexture;
    }

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        BufferRenderer.submit(CRenderPipelines.TEXTURE_PIPLINE, glTexture,
                BufferRenderer.quad(matrix, x, y, z, size, color),
                BufferRenderer.shape(size, radius, smoothness, 0, u, v, texWidth, texHeight));
    }
}
