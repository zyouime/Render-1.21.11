package me.zyouime.mre.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.GuiDraw;
import me.zyouime.mre.utils.MainPass;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
    @Shadow @Final private List<?> draws;
    @Shadow private RenderPipeline previousPipeline;
    @Unique private final Map<Object, GuiDraw> mre$bindings = new IdentityHashMap<>();

    @Inject(method = "addElementToMesh", at = @At("HEAD"))
    private void mre$separateUniforms(GuiElementRenderState element, CallbackInfo ci) {
        // Vanilla's batching key does not include per-element MRE uniforms.
        if (element instanceof GuiDraw) previousPipeline = null;
    }

    @Inject(method = "addElementToMesh", at = @At("RETURN"))
    private void mre$rememberDraw(GuiElementRenderState element, CallbackInfo ci) {
        if (element instanceof GuiDraw draw) mre$bindings.put(draws.getLast(), draw);
    }

    @ModifyExpressionValue(method = "executeDrawRange", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass("
                    + "Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass mre$guiPass(RenderPass pass, Supplier<String> label, RenderTarget target,
                                   GpuBufferSlice transforms, int start, int end) {
        return mre$bindings.isEmpty() ? pass : new MainPass(pass, target, transforms);
    }

    @Inject(method = "executeDraw", at = @At("HEAD"))
    private void mre$bind(@Coerce Object key, RenderPass pass, CallbackInfo ci) {
        GuiDraw draw = mre$bindings.get(key);
        if (draw != null) draw.bind(pass);
    }

    @Inject(method = "draw", at = @At("RETURN"))
    private void mre$drawOverlay(CallbackInfo ci) {
        mre$bindings.clear();
        BufferRenderer.flush();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void mre$releaseResources(CallbackInfo ci) {
        BufferRenderer.close();
    }
}
