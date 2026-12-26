package me.zyouime.mre.utils;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.VertexConsumer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.texture.AbstractTexture;

import java.util.function.Consumer;

/** Vanilla owns vertex staging, scissoring and layer order. MRE supplies the additional bindings. */
public record GuiDraw(RenderPipeline pipeline, TextureSetup textureSetup, ScreenRect scissorArea,
                      ScreenRect bounds, Consumer<VertexConsumer> emit,
                      Consumer<Std140Builder> parameters) implements SimpleGuiElementRenderState {
    static TextureSetup texture(RenderPipeline pipeline, AbstractTexture texture) {
        if (texture == null) return new TextureSetup(null, null, null, null, null, null);
        var sampler = pipeline == CRenderPipelines.MSDF_FONT_PIPLINE
                ? RenderSystem.getSamplerCache().get(FilterMode.LINEAR) : texture.getSampler();
        return TextureSetup.of(texture.getGlTextureView(), sampler);
    }

    @Override
    public void setupVertices(VertexConsumer builder) {
        emit.accept(builder);
    }

    public void bind(GuiPass pass) {
        if (pipeline == CRenderPipelines.BLUR_PIPLINE) {
            pass.copyBackground();
            BufferRenderer.bindBackground(pass, null);
        }
        pass.parameters(parameters);
    }
}
