package me.zyouime.mre.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import me.zyouime.mre.utils.Transparency;
import net.minecraft.client.gl.PostEffectPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PostEffectPass.class)
abstract class PostEffectPassMixin {
    @Shadow @Final private RenderPipeline pipeline;

    @Inject(method = "method_67884", at = @At("HEAD"))
    private void mre$capture(CallbackInfo ci) {
        Transparency.captureMain(pipeline);
    }

    @WrapWithCondition(method = "method_67884", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private boolean mre$resolve(RenderPass pass, RenderPipeline pipeline) {
        return !Transparency.bindResolve(pass, pipeline);
    }
}
