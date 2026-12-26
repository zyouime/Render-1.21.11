package me.zyouime.mre.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import lombok.experimental.Delegate;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Terrain and solid features share one vanilla pass. Keep the reference held by
 * Minecraft valid when a Fabric stage needs transfers or a framebuffer copy.
 */
public final class MainPass implements RenderPass {
    private static MainPass current;
    private final RenderTarget target;
    private final GpuBufferSlice guiTransforms;

    @Delegate(types = RenderPass.class, excludes = AutoCloseable.class)
    private RenderPass delegate;

    public MainPass(RenderPass delegate, RenderTarget target) {
        this(delegate, target, null);
    }

    public MainPass(RenderPass delegate, RenderTarget target, GpuBufferSlice guiTransforms) {
        this.guiTransforms = guiTransforms;
        this.delegate = delegate;
        this.target = target;
        current = this;
    }

    static MainPass current() {
        return current;
    }

    void copyBackground() {
        delegate.close();
        delegate = null;
        try {
            BufferRenderer.copyBackground(RenderSystem.getDevice().createCommandEncoder(), target);
        } finally {
            // Load both attachments. The next terrain/feature group binds its own pipeline and geometry.
            delegate = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "Main after MRE", target.getColorTextureView(), Optional.empty(),
                    target.hasDepth() ? target.getDepthTextureView() : null, OptionalDouble.empty());
            RenderSystem.bindDefaultUniforms(delegate);
            if (guiTransforms != null) delegate.setUniform("DynamicTransforms", guiTransforms);
        }
    }

    @Override
    public void close() {
        current = null;
        if (delegate != null) delegate.close();
    }
}
