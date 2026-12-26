package me.zyouime.mre.utils;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import me.zyouime.mre.MREMod;
import me.zyouime.mre.MreRender.Depth;
import me.zyouime.mre.providers.ResourceProvider;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.IdentityHashMap;
import java.util.Map;

public final class CRenderPipelines {
    private record Variants(RenderPipeline test, RenderPipeline write, RenderPipeline peel, RenderPipeline tail) {}

    private static final Map<RenderPipeline, Variants> VARIANTS = new IdentityHashMap<>();
    static final String UNIFORMS = "MreUniforms";

    public static final RenderPipeline RECTANGLE_PIPLINE = pipeline("rectangle", false);
    public static final RenderPipeline BORDER_PIPLINE = pipeline("border", false);
    public static final RenderPipeline TEXTURE_PIPLINE = pipeline("texture", true);
    public static final RenderPipeline MSDF_FONT_PIPLINE = pipeline("msdf_font", true);
    public static final RenderPipeline BLUR_PIPLINE = pipeline("blur", true);
    static final RenderPipeline STORE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(location("store")).withVertexShader("core/screenquad")
            .withFragmentShader(ResourceProvider.getShaderIdentifier("store"))
            .withSampler("ColorSampler").withSampler("DepthSampler")
            .withCull(false).withDepthWrite(true).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES).build());
    static final RenderPipeline RESOLVE = resolve();

    private CRenderPipelines() {}

    public static void register() {
        // Force pipeline registration during client initialization.
    }

    static RenderPipeline variant(RenderPipeline pipeline, Depth depth, boolean peeling, boolean tail) {
        Variants variants = VARIANTS.get(pipeline);
        if (peeling) return tail ? variants.tail : variants.peel;
        return switch (depth) {
            case IGNORE -> pipeline;
            case TEST -> variants.test;
            case WRITE -> variants.write;
        };
    }

    private static Identifier location(String name) {
        return Identifier.of(MREMod.MOD_ID, "pipeline/" + name);
    }

    private static RenderPipeline pipeline(String name, boolean sampler) {
        RenderPipeline.Builder base = RenderPipeline.builder()
                .withVertexShader(ResourceProvider.getShaderIdentifier("rectangle"))
                .withFragmentShader(ResourceProvider.getShaderIdentifier(name))
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform(UNIFORMS, UniformType.UNIFORM_BUFFER)
                .withCull(false).withBlend(BlendFunction.TRANSLUCENT)
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS);
        if (sampler) base.withSampler("Sampler0");
        RenderPipeline overlay = RenderPipelines.register(base.withLocation(location(name))
                .withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build());
        RenderPipeline test = RenderPipelines.register(base.withLocation(location(name + "_test"))
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build());
        RenderPipeline write = RenderPipelines.register(base.withLocation(location(name + "_write"))
                .withDepthWrite(true).build());
        base.withShaderDefine("MRE_PEEL").withUniform("Peel", UniformType.UNIFORM_BUFFER).withSampler("PreviousDepth");
        RenderPipeline tail = RenderPipelines.register(base.withLocation(location(name + "_tail")).build());
        RenderPipeline peel = RenderPipelines.register(base.withLocation(location(name + "_peel"))
                .withoutBlend().withShaderDefine("MRE_PREMULTIPLY").build());
        VARIANTS.put(overlay, new Variants(test, write, peel, tail));
        return overlay;
    }

    private static RenderPipeline resolve() {
        var builder = RenderPipeline.builder().withLocation(location("resolve"))
                .withVertexShader("core/screenquad").withFragmentShader(ResourceProvider.getShaderIdentifier("resolve"))
                .withCull(false).withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
        for (String layer : new String[]{"Translucent", "ItemEntity", "Particles", "Weather", "Clouds", "Mre"}) {
            builder.withSampler(layer + "Sampler").withSampler(layer + "DepthSampler");
        }
        return RenderPipelines.register(builder.build());
    }
}
