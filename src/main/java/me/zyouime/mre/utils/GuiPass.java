package me.zyouime.mre.utils;

import net.minecraft.client.gl.Framebuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import lombok.experimental.Delegate;

import java.util.OptionalInt;
import java.util.OptionalDouble;

public final class GuiPass implements RenderPass {
    private final Framebuffer target;
    private final GpuBufferSlice guiTransforms;

    @Delegate(types = RenderPass.class, excludes = AutoCloseable.class)
    private RenderPass delegate;

    private final GpuBufferSlice fog;
    private com.mojang.blaze3d.buffers.GpuBuffer uniform;

    public GuiPass(RenderPass pass, Framebuffer target, GpuBufferSlice fog, GpuBufferSlice transforms) {
        delegate = pass;
        this.target = target;
        this.fog = fog;
        guiTransforms = transforms;
    }

    void parameters(java.util.function.Consumer<com.mojang.blaze3d.buffers.Std140Builder> parameters) {
        if (uniform != null) uniform.close();
        uniform = BufferRenderer.uniform(parameters);
        delegate.setUniform(CRenderPipelines.UNIFORMS, uniform);
    }

    void copyBackground() {
        delegate.close();
        delegate = null;
        try {
            BufferRenderer.copyBackground(target);
        } finally {
            delegate = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "GUI after MRE", target.getColorAttachmentView(), OptionalInt.empty(),
                    target.useDepthAttachment ? target.getDepthAttachmentView() : null, OptionalDouble.empty());
            RenderSystem.bindDefaultUniforms(delegate);
            delegate.setUniform("Fog", fog);
            delegate.setUniform("DynamicTransforms", guiTransforms);
        }
    }

    @Override
    public void close() {
        if (uniform != null) uniform.close();
        if (delegate != null) delegate.close();
    }
}
