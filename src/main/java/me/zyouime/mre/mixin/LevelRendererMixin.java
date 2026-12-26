package me.zyouime.mre.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.MainPass;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @WrapMethod(method = "lambda$addMainPass$0")
    private void mre$worldFrame(GpuBufferSlice fog, boolean oit, ChunkSectionsToRender terrain,
                                FeatureRenderDispatcher.PreparedFrame features, boolean clouds, boolean outline,
                                Operation<Void> original) {
        BufferRenderer.beginWorld();
        try {
            original.call(fog, oit, terrain, features, clouds, outline);
        } finally {
            BufferRenderer.endWorld();
        }
    }

    @Inject(method = "executeOit", at = @At("HEAD"))
    private void mre$prepareOit(CallbackInfo ci) {
        BufferRenderer.prepareOit();
    }

    @Inject(method = "executeOit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeOit("
                    + "Lnet/minecraft/client/renderer/oit/OitStage;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void mre$drawOit(CallbackInfo ci, @Local OitStage stage, @Local RenderPass pass) {
        BufferRenderer.drawOit(stage, pass);
    }

    @Inject(method = "executeClassicTransparency", at = @At("HEAD"))
    private void mre$drawClassic(CallbackInfo ci) {
        BufferRenderer.drawClassic();
    }

    @ModifyExpressionValue(method = "lambda$addMainPass$0", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass("
                    + "Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass mre$trackMainPass(RenderPass pass, @Local RenderTarget target) {
        return new MainPass(pass, target);
    }
}
