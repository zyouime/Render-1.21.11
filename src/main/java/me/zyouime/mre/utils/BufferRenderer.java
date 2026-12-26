package me.zyouime.mre.utils;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import me.zyouime.mre.MreRender.Depth;
import me.zyouime.mre.builders.states.QuadColorState;
import me.zyouime.mre.builders.states.QuadRadiusState;
import me.zyouime.mre.builders.states.SizeState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

import static me.zyouime.mre.utils.CRenderPipelines.*;

public final class BufferRenderer {
    private static final BufferRenderer GUI = new BufferRenderer();
    private static final BufferRenderer IMMEDIATE = new BufferRenderer();
    private static final BufferRenderer TRANSLUCENT = new BufferRenderer();
    private static final List<PreparedDraw> OIT_DRAWS = new ArrayList<>();
    private static Indices oitIndices;
    private static boolean collecting;
    private static BufferRenderer active = GUI;
    private static GuiGraphicsExtractor extractor;
    private final List<Draw> draws = new ArrayList<>();
    private ByteBufferBuilder vertices;
    private static GpuTexture background;
    private static GpuTextureView backgroundView;

    private BufferRenderer() {}

    private record Draw(RenderPipeline pipeline, MeshData mesh, AbstractTexture texture,
                        Consumer<Std140Builder> parameters) {
        float viewZ() {
            // Every MRE vertex format starts with float3 position. View-space forward is -Z.
            var data = mesh.vertexBuffer();
            int stride = pipeline.getVertexFormatBinding(0).getVertexSize();
            float z = 0;
            for (int i = 0; i < mesh.drawState().vertexCount(); i++) z += data.getFloat(i * stride + 8);
            return z / mesh.drawState().vertexCount();
        }

        PreparedDraw upload(TransientMemory memory, int alignment) {
            return new PreparedDraw(pipeline, texture, mesh.drawState().indexCount(),
                    memory.uploadStaging(mesh.vertexBuffer(), 4, GpuBuffer.USAGE_VERTEX),
                    uniform(memory, alignment, parameters));
        }
    }

    private record PreparedDraw(RenderPipeline pipeline, AbstractTexture texture, int count,
                                GpuBufferSlice vertices, GpuBufferSlice parameters) {
        void execute(RenderPass pass, RenderPipeline variant, GpuBufferSlice projection,
                     Indices indices, GpuTextureView snapshot) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(variant));
            pass.setUniform("Projection", projection);
            pass.setUniform(UNIFORMS, parameters);
            if (pipeline == BLUR_PIPLINE) {
                bindBackground(pass, snapshot);
            } else if (texture != null) {
                var sampler = pipeline == MSDF_FONT_PIPLINE
                        ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
                        : texture.getSampler();
                pass.setUniform("Sampler0", texture.getTextureView(), sampler);
            }
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices.buffer, indices.type);
            pass.drawIndexed(count, 1, indices.first, 0, 0);
        }
    }

    public static void beginWorld() {
        collecting = true;
    }

    public static void translucent(Runnable draw) {
        RenderSystem.assertOnRenderThread();
        if (!collecting) throw new IllegalStateException("Submit translucent geometry before world transparency, e.g. AFTER_SOLID_FEATURES");
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        active = TRANSLUCENT;
        try {
            draw.run();
        } finally {
            active = GUI;
        }
    }

    public static void prepareOit() {
        collecting = false;
        if (TRANSLUCENT.draws.isEmpty()) return;
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        var memory = encoder.transientMemory();
        int alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        boolean blur = false;
        int maxCount = 0;
        for (Draw draw : TRANSLUCENT.draws) {
            PreparedDraw prepared = draw.upload(memory, alignment);
            OIT_DRAWS.add(prepared);
            maxCount = Math.max(maxCount, prepared.count);
            blur |= draw.pipeline == BLUR_PIPLINE;
        }
        oitIndices = indices(memory, maxCount, false);
        if (blur) copyBackground(encoder, Minecraft.getInstance().gameRenderer.mainRenderTarget());
    }

    public static void drawOit(OitStage stage, RenderPass pass) {
        // Vanilla has bound the depth bounds and wavelet coefficients for this exact pass.
        for (PreparedDraw draw : OIT_DRAWS) {
            draw.execute(pass, forStage(draw.pipeline, stage), RenderSystem.getProjectionMatrixBuffer(),
                    oitIndices, backgroundView);
        }
    }

    public static void drawClassic() {
        collecting = false;
        if (TRANSLUCENT.draws.isEmpty()) return;
        TRANSLUCENT.draws.sort(Comparator.comparingDouble(Draw::viewZ));
        TRANSLUCENT.render(RenderSystem.getProjectionMatrixBuffer(), Depth.TEST, MainPass.current(), null);
    }

    public static void endWorld() {
        collecting = false;
        OIT_DRAWS.clear();
        oitIndices = null;
        TRANSLUCENT.clearDraws();
    }

    public static Consumer<VertexConsumer> quad(Matrix4f matrix, float x, float y, float z,
                                                SizeState size, QuadColorState color) {
        float w = size.width(), h = size.height();
        return builder -> {
            builder.addVertex(matrix, x, y, z).setColor(color.color1()).setUv(0, 0);
            builder.addVertex(matrix, x, y + h, z).setColor(color.color2()).setUv(0, 1);
            builder.addVertex(matrix, x + w, y + h, z).setColor(color.color3()).setUv(1, 1);
            builder.addVertex(matrix, x + w, y, z).setColor(color.color4()).setUv(1, 0);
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
            var clip = extractor.scissorStack.peek();
            // Conservatively reserve the visible region for arbitrary transforms and text.
            var bounds = clip != null ? clip : new ScreenRectangle(0, 0, extractor.guiWidth(), extractor.guiHeight());
            extractor.guiRenderState.addGuiElement(new GuiDraw(pipeline, GuiDraw.texture(pipeline, texture),
                    clip, bounds, emit, parameters));
            return;
        }
        if (active.vertices == null) active.vertices = new ByteBufferBuilder(16384);
        BufferBuilder builder = new BufferBuilder(active.vertices, PrimitiveTopology.QUADS, pipeline.getVertexFormatBinding(0));
        emit.accept(builder);
        MeshData mesh = builder.build();
        if (mesh != null) active.draws.add(new Draw(pipeline, mesh, texture, parameters));
    }

    public static void gui(GuiGraphicsExtractor graphics, Runnable draw) {
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        extractor = graphics;
        try {
            draw.run();
        } finally {
            extractor = null;
        }
    }

    public static void immediate(GpuBufferSlice projection, Depth depth, Runnable draw) {
        inPass(MainPass.current(), projection, depth, null, draw);
    }

    public static void inPass(RenderPass pass, GpuBufferSlice projection, Depth depth,
                              GpuTextureView snapshot, Runnable draw) {
        RenderSystem.assertOnRenderThread();
        if (extractor != null || active != GUI) throw new IllegalStateException("Nested MRE render stages");
        active = IMMEDIATE;
        try {
            draw.run();
            IMMEDIATE.render(projection, depth, pass, snapshot);
        } finally {
            active = GUI;
            IMMEDIATE.clearDraws();
        }
    }

    public static void flush() {
        try {
            GUI.render(null, Depth.IGNORE, null, null);
        } finally {
            GUI.clearDraws();
        }
    }

    private static GpuBufferSlice guiProjection(TransientMemory memory, int alignment) {
        var window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
        Projection projection = new Projection();
        projection.setupOrtho(1000, 11000, (float) window.width / window.guiScale,
                (float) window.height / window.guiScale, true);
        Matrix4f matrix = projection.getMatrix(new Matrix4f()).translate(0, 0, -11000);
        return uniform(memory, alignment, writer -> writer.putMat4f(matrix));
    }

    private void render(GpuBufferSlice projection, Depth depth, RenderPass borrowed, GpuTextureView snapshot) {
        if (draws.isEmpty()) return;
        var device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        TransientMemory memory = encoder.transientMemory();
        int alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        if (projection == null) projection = guiProjection(memory, alignment);

        int maxIndices = 0;
        for (Draw draw : draws) maxIndices = Math.max(maxIndices, draw.mesh.drawState().indexCount());
        Indices indices = indices(memory, maxIndices, borrowed != null);
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        RenderPass pass = borrowed;
        try {
            for (Draw draw : draws) {
                if (draw.pipeline == BLUR_PIPLINE && snapshot == null) {
                    if (borrowed instanceof MainPass main) {
                        main.copyBackground();
                    } else if (borrowed != null) {
                        throw new IllegalArgumentException("Blur in a caller-owned pass requires a color snapshot");
                    } else {
                        if (pass != null) pass.close();
                        pass = null;
                        copyBackground(encoder, target);
                    }
                }
                if (pass == null) {
                    pass = depth == Depth.IGNORE
                            ? encoder.createRenderPass(() -> "MRE", target.getColorTextureView(), Optional.empty())
                            : encoder.createRenderPass(() -> "MRE world", target.getColorTextureView(), Optional.empty(),
                                    target.getDepthTextureView(), OptionalDouble.empty());
                }

                // Staging allocations are host-visible. No transfer commands inside vanilla's active pass.
                draw.upload(memory, alignment).execute(pass, withDepth(draw.pipeline, depth),
                        projection, indices, snapshot);
            }
        } finally {
            if (borrowed != null) RenderSystem.bindDefaultUniforms(borrowed);
            else if (pass != null) pass.close();
        }
    }

    private record Indices(GpuBuffer buffer, IndexType type, int first) {}

    private static Indices indices(TransientMemory memory, int count, boolean inPass) {
        var shared = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        if (!inPass || shared.hasStorage(count)) {
            return new Indices(shared.getBuffer(count), shared.type(), 0);
        }
        // Growing the shared buffer would issue a copy inside the world's render pass.
        shared.requestIndexCount(count);
        try (var mapped = memory.allocateStaging((long) count * Integer.BYTES, Integer.BYTES, GpuBuffer.USAGE_INDEX)) {
            var out = mapped.data().asIntBuffer();
            for (int v = 0; out.hasRemaining(); v += 4) {
                out.put(v).put(v + 1).put(v + 2).put(v + 2).put(v + 3).put(v);
            }
            return new Indices(mapped.slice().buffer(), IndexType.INT, Math.toIntExact(mapped.slice().offset() / Integer.BYTES));
        }
    }

    static void bindBackground(RenderPass pass, GpuTextureView snapshot) {
        pass.setUniform("Sampler0", snapshot != null ? snapshot : backgroundView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
    }

    static GpuBufferSlice uniform(TransientMemory memory, int alignment, Consumer<Std140Builder> write) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder writer = Std140Builder.onStack(stack, 64);
            write.accept(writer);
            return memory.uploadStaging(writer.align(16).get(), alignment, GpuBuffer.USAGE_UNIFORM);
        }
    }

    static void copyBackground(CommandEncoder encoder, RenderTarget target) {
        GpuTexture source = target.getColorTexture();
        if (background == null || background.getWidth(0) != target.width || background.getHeight(0) != target.height
                || background.getFormat() != source.getFormat()) {
            releaseBackground();
            var device = RenderSystem.getDevice();
            background = device.createTexture("MRE blur", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
                    source.getFormat(), target.width, target.height, 1, 1);
            backgroundView = device.createTextureView(background);
        }
        encoder.copyTextureToTexture(source, background, 0, 0, 0, 0, 0, target.width, target.height);
    }

    private static void releaseBackground() {
        if (backgroundView != null) backgroundView.close();
        if (background != null) background.close();
        backgroundView = null;
        background = null;
    }

    private void clearDraws() {
        for (Draw draw : draws) draw.mesh.close();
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
        releaseBackground();
    }
}
