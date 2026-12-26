package me.zyouime.mre.utils;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.BufferAllocator;
import me.zyouime.mre.MreRender.Depth;
import me.zyouime.mre.builders.states.QuadColorState;
import me.zyouime.mre.builders.states.QuadRadiusState;
import me.zyouime.mre.builders.states.SizeState;

import net.minecraft.client.texture.AbstractTexture;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.OptionalDouble;
import java.util.function.Consumer;

import static me.zyouime.mre.utils.CRenderPipelines.*;

public final class BufferRenderer {
    private static final BufferRenderer GUI = new BufferRenderer();
    private static final BufferRenderer IMMEDIATE = new BufferRenderer();
    private static final BufferRenderer TRANSLUCENT = new BufferRenderer();

    private static boolean collecting;
    private static BufferRenderer active = GUI;
    private static DrawContext extractor;
    private final List<Draw> draws = new ArrayList<>();
    private BufferAllocator vertices;
    private static SimpleFramebuffer background;

    private BufferRenderer() {}

    private static final class Draw implements AutoCloseable {
        final RenderPipeline pipeline;
        final BuiltBuffer mesh;
        final AbstractTexture texture;
        final Consumer<Std140Builder> parameters;
        GpuBuffer vertices;
        GpuBuffer uniforms;

        Draw(RenderPipeline pipeline, BuiltBuffer mesh, AbstractTexture texture, Consumer<Std140Builder> parameters) {
            this.pipeline = pipeline;
            this.mesh = mesh;
            this.texture = texture;
            this.parameters = parameters;
        }

        // Every peel replays the same vertices and material parameters.
        void upload() {
            if (vertices != null) return;
            vertices = RenderSystem.getDevice().createBuffer(() -> "MRE vertices", GpuBuffer.USAGE_VERTEX, mesh.getBuffer());
            uniforms = uniform(parameters);
        }

        @Override
        public void close() {
            if (vertices != null) vertices.close();
            if (uniforms != null) uniforms.close();
            mesh.close();
        }

        float viewZ() {
            // Every MRE vertex format starts with float3 position. View-space forward is -Z.
            var data = mesh.getBuffer();
            int stride = pipeline.getVertexFormat().getVertexSize();
            float z = 0;
            for (int i = 0; i < mesh.getDrawParameters().vertexCount(); i++) z += data.getFloat(i * stride + 8);
            return z / mesh.getDrawParameters().vertexCount();
        }
    }

    public static void beginWorld() {
        TRANSLUCENT.clearDraws();
        Transparency.reset();
        collecting = true;
    }

    public static void translucent(Runnable draw) {
        RenderSystem.assertOnRenderThread();
        if (!collecting) throw new IllegalStateException("Submit translucent geometry before world transparency, e.g. AFTER_ENTITIES");
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        active = TRANSLUCENT;
        try {
            draw.run();
        } finally {
            active = GUI;
        }
    }

    public static void finishWorld() {
        collecting = false;
        if (TRANSLUCENT.draws.isEmpty()) return;
        try {
            var client = MinecraftClient.getInstance();
            var target = client.getFramebuffer();
            var projection = RenderSystem.getProjectionMatrixBuffer();
            int layers = Transparency.layerCount(target, TRANSLUCENT.draws.size());
            if (layers < TRANSLUCENT.draws.size()) TRANSLUCENT.draws.sort(Comparator.comparingDouble(Draw::viewZ));
            if (layers == 0) {
                TRANSLUCENT.render(target, projection, Depth.TEST, null, null, null, false);
                return;
            }
            if (TRANSLUCENT.draws.stream().anyMatch(draw -> draw.pipeline == BLUR_PIPLINE)) copyBackground(target);
            Transparency.peel(target, layers, TRANSLUCENT.draws.size() > layers, (layer, peel, tail) ->
                    TRANSLUCENT.render(layer, projection, Depth.WRITE, null,
                            background == null ? null : background.getColorAttachmentView(), peel, tail));
        } finally {
            TRANSLUCENT.clearDraws();
        }
    }

    public static Consumer<VertexConsumer> quad(Matrix4f matrix, float x, float y, float z,
                                                SizeState size, QuadColorState color) {
        float w = size.width(), h = size.height();
        return builder -> {
            builder.vertex(matrix, x, y, z).color(color.color1()).texture(0, 0);
            builder.vertex(matrix, x, y + h, z).color(color.color2()).texture(0, 1);
            builder.vertex(matrix, x + w, y + h, z).color(color.color3()).texture(1, 1);
            builder.vertex(matrix, x + w, y, z).color(color.color4()).texture(1, 0);
        };
    }

    public static Consumer<Std140Builder> shape(SizeState size, QuadRadiusState radius, float... parameters) {
        return writer -> {
            writer.putVec4(radius.radius1(), radius.radius2(), radius.radius3(), radius.radius4())
                    .putVec2(size.width(), size.height());
            for (float value : parameters) writer.putFloat(value);
        };
    }

    // GUI extraction can reuse the same matrix and mutable builders immediately after render().
    public static void submit(RenderPipeline pipeline, AbstractTexture texture,
                              Consumer<VertexConsumer> emit, Consumer<Std140Builder> parameters) {
        if (extractor != null) {
            var clip = extractor.scissorStack.peekLast();
            // Conservatively reserve the visible region for arbitrary transforms and text.
            var bounds = clip != null ? clip : new ScreenRect(0, 0, extractor.getScaledWindowWidth(), extractor.getScaledWindowHeight());
            extractor.state.addSimpleElement(new GuiDraw(pipeline, GuiDraw.texture(pipeline, texture),
                    clip, bounds, emit, parameters));
            return;
        }
        if (active.vertices == null) active.vertices = new BufferAllocator(16384);
        BufferBuilder builder = new BufferBuilder(active.vertices, VertexFormat.DrawMode.QUADS, pipeline.getVertexFormat());
        emit.accept(builder);
        BuiltBuffer mesh = builder.endNullable();
        if (mesh != null) active.draws.add(new Draw(pipeline, mesh, texture, parameters));
    }

    public static void gui(DrawContext graphics, Runnable draw) {
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        extractor = graphics;
        try {
            draw.run();
        } finally {
            extractor = null;
        }
    }

    public static void immediate(GpuBufferSlice projection, Depth depth, Runnable draw) {
        inPass(null, projection, depth, null, draw);
    }

    public static void inPass(RenderPass pass, GpuBufferSlice projection, Depth depth,
                              GpuTextureView snapshot, Runnable draw) {
        RenderSystem.assertOnRenderThread();
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        active = IMMEDIATE;
        try {
            draw.run();
            IMMEDIATE.render(MinecraftClient.getInstance().getFramebuffer(), projection, depth, pass, snapshot, null, false);
        } finally {
            active = GUI;
            IMMEDIATE.clearDraws();
        }
    }

    public static void flush() {
        try {
            GUI.render(MinecraftClient.getInstance().getFramebuffer(), null, Depth.IGNORE, null, null, null, false);
        } finally {
            GUI.clearDraws();
        }
    }

    private static GpuBuffer guiProjection() {
        var window = MinecraftClient.getInstance().getWindow();
        float scale = window.getScaleFactor();
        return uniform(writer -> writer.putMat4f(new Matrix4f().setOrtho(0, window.getFramebufferWidth() / scale,
                window.getFramebufferHeight() / scale, 0, 1000, 11000).translate(0, 0, -11000)));
    }

    private void render(Framebuffer target, GpuBufferSlice projection, Depth depth, RenderPass borrowed,
                        GpuTextureView snapshot, GpuBuffer peel, boolean tail) {
        if (draws.isEmpty()) return;
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        try (GpuBuffer ortho = projection == null ? guiProjection() : null) {
            for (Draw draw : draws) {
                if (draw.pipeline == BLUR_PIPLINE && snapshot == null) {
                    if (borrowed != null) throw new IllegalArgumentException("Blur requires a color snapshot");
                    copyBackground(target);
                }
                int count = draw.mesh.getDrawParameters().indexCount();
                var index = indices.getIndexBuffer(count);
                draw.upload();
                try (var owned = borrowed != null ? null : encoder.createRenderPass(() -> "MRE",
                             target.getColorAttachmentView(), OptionalInt.empty(),
                             depth == Depth.IGNORE ? null : target.getDepthAttachmentView(), OptionalDouble.empty())) {
                    var pass = borrowed != null ? borrowed : owned;
                    pass.setPipeline(variant(draw.pipeline, depth, peel != null, tail));
                    pass.setUniform("Projection", ortho == null ? projection : ortho.slice());
                    pass.setUniform(UNIFORMS, draw.uniforms);
                    if (peel != null) Transparency.bindPrevious(pass, peel);
                    if (draw.pipeline == BLUR_PIPLINE) bindBackground(pass, snapshot);
                    else if (draw.texture != null) pass.bindTexture("Sampler0", draw.texture.getGlTextureView(),
                            draw.pipeline == MSDF_FONT_PIPLINE ? RenderSystem.getSamplerCache().get(FilterMode.LINEAR)
                                    : draw.texture.getSampler());
                    pass.setVertexBuffer(0, draw.vertices);
                    pass.setIndexBuffer(index, indices.getIndexType());
                    pass.drawIndexed(0, 0, count, 1);
                }
            }
        } finally {
            if (borrowed != null) RenderSystem.bindDefaultUniforms(borrowed);
        }
    }

    static void bindBackground(RenderPass pass, GpuTextureView snapshot) {
        pass.bindTexture("Sampler0", snapshot != null ? snapshot : background.getColorAttachmentView(),
                RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
    }

    static GpuBuffer uniform(Consumer<Std140Builder> write) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder writer = Std140Builder.onStack(stack, 64);
            write.accept(writer);
            return RenderSystem.getDevice().createBuffer(() -> "MRE uniforms", GpuBuffer.USAGE_UNIFORM, writer.align(16).get());
        }
    }

    static void copyBackground(Framebuffer target) {
        int width = target.textureWidth, height = target.textureHeight;
        if (background == null || background.textureWidth != width || background.textureHeight != height) {
            if (background != null) background.delete();
            background = new SimpleFramebuffer("MRE blur", width, height, false);
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(target.getColorAttachment(),
                background.getColorAttachment(), 0, 0, 0, 0, 0, width, height);
    }

    private void clearDraws() {
        for (Draw draw : draws) draw.close();
        draws.clear();
        if (vertices != null) vertices.clear();
    }

    private void release() {
        clearDraws();
        if (vertices != null) vertices.close();
        vertices = null;
    }

    public static void close() {
        GUI.release();
        IMMEDIATE.release();
        TRANSLUCENT.release();
        Transparency.close();
        if (background != null) background.delete();
        background = null;
    }
}
