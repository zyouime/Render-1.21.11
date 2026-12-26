package me.zyouime.mre.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import me.zyouime.mre.utils.MainPass;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @ModifyExpressionValue(method = "lambda$addMainPass$0", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass("
                    + "Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;"
                    + "Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass mre$trackMainPass(RenderPass pass, @Local RenderTarget target) {
        return new MainPass(pass, target);
    }
}
