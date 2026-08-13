package me.zyouime.mre.renderers.impl;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import me.zyouime.mre.utils.UniformBuffer;
import lombok.Data;
import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import me.zyouime.mre.msdf.MsdfFont;
import me.zyouime.mre.providers.ColorProvider;
import me.zyouime.mre.renderers.IRenderer;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.CRenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import org.joml.Vector4f;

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
    private static final UniformBuffer TEXT_BUFFER = new UniformBuffer("text_buffer", new Std140SizeCalculator()
            .putVec4()
            .putFloat()
            .putFloat()
            .putFloat()
            .putFloat()
            .putInt()
            .get());

    public BuiltText(MsdfFont font, String text, float size, float thickness, int color, float smoothness, float spacing, int outlineColor, float outlineThickness) {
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
		BufferBuilder builder = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
		this.font.applyGlyphs(matrix, builder, this.text, this.size,
			(this.thickness + this.outlineThickness * 0.5f) * 0.5f * this.size, this.spacing,
				x, y + this.font.getMetrics().baselineHeight() * this.size, z, this.color);
		
		BuiltBuffer buffer = builder.end();
        boolean outlineEnabled = (this.outlineThickness > 0.0f);
        GpuBufferSlice uniforms = TEXT_BUFFER.write(writer -> {
            float[] outlineComponents = ColorProvider.normalize(this.outlineColor);
            writer.putVec4(new Vector4f(outlineComponents[0], outlineComponents[1], outlineComponents[2], outlineComponents[3]));
            writer.putFloat(this.font.getAtlas().range());
            writer.putFloat(this.thickness);
            writer.putFloat(this.smoothness);
            writer.putFloat(this.outlineThickness);
            writer.putInt(outlineEnabled ? 1 : 0);
        });
        RenderPass renderPass = BufferRenderer.uploadBuffer(buffer);
		renderPass.setPipeline(CRenderPipelines.MSDF_FONT_PIPLINE);
        renderPass.setUniform("TextUniforms", uniforms);
		renderPass.bindTexture("Sampler0", this.font.getTexture().getGlTextureView(), this.font.getTexture().getSampler());
		BufferRenderer.renderBuffer(buffer, renderPass);
	}

}