package me.zyouime.mre.utils;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.util.Identifier;

/** Preserve separate fragment depths until the vanilla transparency composite. */
public final class Transparency {
    private static final int MAX_LAYERS = 4;
    private static final Identifier VANILLA = Identifier.ofVanilla("post/transparency");
    private static SimpleFramebuffer scratch;
    private static SimpleFramebuffer atlas;
    private static boolean ready;

    private Transparency() {}

    interface Draw {
        void render(Framebuffer layer, GpuBuffer parameters, boolean tail);
    }

    static void reset() {
        ready = false;
    }

    static int layerCount(Framebuffer main, int count) {
        if (net.minecraft.client.MinecraftClient.getInstance().worldRenderer.getTranslucentFramebuffer() == null) return 0;
        int rows = RenderSystem.getDevice().getMaxTextureSize() / main.textureHeight;
        return Math.min(count, Math.min(MAX_LAYERS, rows - 1));
    }

    static void peel(Framebuffer main, int layers, boolean mergeTail, Draw draw) {
        int width = main.textureWidth, height = main.textureHeight;
        if (scratch == null || scratch.textureWidth != width || scratch.textureHeight != height
                || atlas == null || atlas.textureHeight < height * (layers + 1)) {
            close();
            scratch = new SimpleFramebuffer("MRE peel", width, height, true);
            atlas = new SimpleFramebuffer("MRE layers", width, height * (layers + 1), true);
        }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.clearDepthTexture(atlas.getDepthAttachment(), 1.0);
        for (int i = 0; i < layers; i++) {
            encoder.clearColorTexture(scratch.getColorAttachment(), 0);
            scratch.copyDepthFrom(main);
            int previousRow = (i - 1) * height;
            try (var parameters = BufferRenderer.uniform(writer -> writer.putInt(previousRow))) {
                draw.render(scratch, parameters, mergeTail && i == layers - 1);
            }
            // Separate attachments avoid sampling the depth buffer currently being written.
            storeRow(scratch, i * height);
        }
        // A smaller batch can reuse the atlas. Terminate the layer scan at its first unused row.
        if (atlas.textureHeight > height * (layers + 1)) {
            encoder.clearColorAndDepthTextures(atlas.getColorAttachment(), 0, atlas.getDepthAttachment(),
                    1.0, 0, layers * height, width, height);
        }
        ready = true;
    }

    static void bindPrevious(RenderPass pass, GpuBuffer parameters) {
        pass.bindTexture("PreviousDepth", atlas.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
        pass.setUniform("Peel", parameters);
    }

    // The 1.21.11 GL state cache tracks 12 samplers. Store Main in the last
    // atlas row so the composite still uses exactly 12, including MRE.
    public static void captureMain(RenderPipeline pipeline) {
        if (!ready || !VANILLA.equals(pipeline.getFragmentShader())) return;
        var main = net.minecraft.client.MinecraftClient.getInstance().getFramebuffer();
        storeRow(main, atlas.textureHeight - main.textureHeight);
    }

    // In 1.21.11 copyTextureToTexture forwards the same end coordinates for
    // both rectangles. A scissored blit also works for nonzero destination rows.
    private static void storeRow(Framebuffer source, int row) {
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "MRE store layer",
                atlas.getColorAttachmentView(), java.util.OptionalInt.empty(),
                atlas.getDepthAttachmentView(), java.util.OptionalDouble.empty())) {
            pass.setPipeline(CRenderPipelines.STORE);
            pass.enableScissor(0, row, source.textureWidth, source.textureHeight);
            pass.bindTexture("ColorSampler", source.getColorAttachmentView(), nearest);
            pass.bindTexture("DepthSampler", source.getDepthAttachmentView(), nearest);
            pass.draw(0, 3);
        }
    }

    public static boolean bindResolve(RenderPass pass, RenderPipeline pipeline) {
        if (!ready || !VANILLA.equals(pipeline.getFragmentShader())) {
            return false;
        }
        ready = false;
        pass.setPipeline(CRenderPipelines.RESOLVE);
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        pass.bindTexture("MreSampler", atlas.getColorAttachmentView(), nearest);
        pass.bindTexture("MreDepthSampler", atlas.getDepthAttachmentView(), nearest);
        return true;
    }

    static void close() {
        reset();
        if (scratch != null) scratch.delete();
        if (atlas != null) atlas.delete();
        scratch = atlas = null;
    }
}
