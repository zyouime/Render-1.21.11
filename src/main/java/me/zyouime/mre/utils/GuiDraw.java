package me.zyouime.mre.utils;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;

import java.util.function.Consumer;

/** Vanilla owns vertex staging, scissoring and layer order. MRE supplies the additional bindings. */
public record GuiDraw(RenderPipeline pipeline, TextureSetup textureSetup, ScreenRectangle scissorArea,
                      ScreenRectangle bounds, Consumer<VertexConsumer> emit,
                      Consumer<Std140Builder> parameters) implements GuiElementRenderState {
    static TextureSetup texture(RenderPipeline pipeline, AbstractTexture texture) {
        if (texture == null) return TextureSetup.noTexture();
        var sampler = pipeline == CRenderPipelines.MSDF_FONT_PIPLINE
                ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR) : texture.getSampler();
        return TextureSetup.singleTexture(texture.getTextureView(), sampler);
    }

    @Override
    public void buildVertices(VertexConsumer builder) {
        emit.accept(builder);
    }

    public void bind(RenderPass pass) {
        if (pipeline == CRenderPipelines.BLUR_PIPLINE) {
            ((MainPass) pass).copyBackground();
            BufferRenderer.bindBackground(pass, null);
        }
        var device = RenderSystem.getDevice();
        var memory = device.createCommandEncoder().transientMemory();
        pass.setUniform(CRenderPipelines.UNIFORMS,
                BufferRenderer.uniform(memory, device.getDeviceInfo().limits().minUniformOffsetAlignment(), parameters));
    }
}
