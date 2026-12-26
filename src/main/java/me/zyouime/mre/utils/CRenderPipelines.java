package me.zyouime.mre.utils;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import me.zyouime.mre.MREMod;
import me.zyouime.mre.MreRender.Depth;
import me.zyouime.mre.providers.ResourceProvider;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

public final class CRenderPipelines {
    private static final Map<RenderPipeline, EnumMap<Depth, RenderPipeline>> VARIANTS = new IdentityHashMap<>();
    static final String UNIFORMS = "MreUniforms";
    private static final BindGroupLayout PARAMETERS = BindGroupLayout.builder()
            .withUniform(UNIFORMS, UniformType.UNIFORM_BUFFER).build();

    public static final RenderPipeline RECTANGLE_PIPLINE = pipeline("rectangle", false);
    public static final RenderPipeline BORDER_PIPLINE = pipeline("border", false);
    public static final RenderPipeline TEXTURE_PIPLINE = pipeline("texture", true);
    public static final RenderPipeline MSDF_FONT_PIPLINE = pipeline("msdf_font", true);
    public static final RenderPipeline BLUR_PIPLINE = pipeline("blur", true);

    private CRenderPipelines() {}

    public static void register() {
        VARIANTS.values().forEach(variants -> variants.values().forEach(RenderPipelines::register));
    }

    static RenderPipeline withDepth(RenderPipeline pipeline, Depth depth) {
        return VARIANTS.get(pipeline).get(depth);
    }

    private static RenderPipeline pipeline(String name, boolean sampler) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath(MREMod.MOD_ID, "pipeline/" + name))
                .withVertexShader(ResourceProvider.getShaderIdentifier("rectangle"))
                .withFragmentShader(ResourceProvider.getShaderIdentifier(name))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(PARAMETERS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withCull(false)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS);
        if (sampler) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        RenderPipeline overlay = builder.build();
        EnumMap<Depth, RenderPipeline> variants = new EnumMap<>(Depth.class);
        variants.put(Depth.IGNORE, overlay);
        for (Depth depth : new Depth[]{Depth.TEST, Depth.WRITE}) {
            String path = "pipeline/" + name + (depth == Depth.WRITE ? "_write" : "_test");
            variants.put(depth, builder.withLocation(Identifier.fromNamespaceAndPath(MREMod.MOD_ID, path))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, depth == Depth.WRITE))
                    .build());
        }
        VARIANTS.put(overlay, variants);
        return overlay;
    }
}
