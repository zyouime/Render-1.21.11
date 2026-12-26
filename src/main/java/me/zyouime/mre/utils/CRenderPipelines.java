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
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.resources.Identifier;

import java.util.IdentityHashMap;
import java.util.Map;

public final class CRenderPipelines {
    private record Variants(RenderPipeline test, RenderPipeline write, OitPipelineSet oit) {}

    private static final Map<RenderPipeline, Variants> VARIANTS = new IdentityHashMap<>();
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
        VARIANTS.forEach((overlay, variants) -> {
            RenderPipelines.register(overlay);
            RenderPipelines.register(variants.test);
            RenderPipelines.register(variants.write);
            RenderPipelines.register(variants.oit);
        });
    }

    static RenderPipeline withDepth(RenderPipeline pipeline, Depth depth) {
        return switch (depth) {
            case IGNORE -> pipeline;
            case TEST -> VARIANTS.get(pipeline).test;
            case WRITE -> VARIANTS.get(pipeline).write;
        };
    }

    static RenderPipeline forStage(RenderPipeline pipeline, OitStage stage) {
        return VARIANTS.get(pipeline).oit.getPipeline(stage);
    }

    private static Identifier location(String name) {
        return Identifier.fromNamespaceAndPath(MREMod.MOD_ID, "pipeline/" + name);
    }

    private static RenderPipeline pipeline(String name, boolean sampler) {
        RenderPipeline.Builder base = RenderPipeline.builder()
                .withVertexShader(ResourceProvider.getShaderIdentifier("rectangle"))
                .withFragmentShader(ResourceProvider.getShaderIdentifier(name))
                .withBindGroupLayout(PARAMETERS)
                .withCull(false)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS);
        if (sampler) base.withBindGroupLayout(BindGroupLayouts.SAMPLER0);

        // Vanilla supplies the projection, depth test, attachment formats and blend equations for each stage.
        OitPipelineSet oit = OitPipelineSet.builder("mre_" + name, base)
                .withDepthBoundsModifier(b -> b.withLocation(location(name + "_depth_bounds")))
                .withTransmittanceModifier(b -> b.withLocation(location(name + "_transmittance")))
                .withAccumulateModifier(b -> b.withLocation(location(name + "_accumulate")))
                .build();

        RenderPipeline.Builder direct = base.withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
        RenderPipeline overlay = direct.withLocation(location(name)).build();
        RenderPipeline test = direct.withLocation(location(name + "_test"))
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)).build();
        RenderPipeline write = direct.withLocation(location(name + "_write"))
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true)).build();
        VARIANTS.put(overlay, new Variants(test, write, oit));
        return overlay;
    }
}
