package me.zyouime.mre.mixin;

import me.zyouime.mre.utils.BufferRenderer;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderer.class, priority = 900)
abstract class WorldRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void mre$begin(CallbackInfo ci) {
        BufferRenderer.beginWorld();
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/render/SectionRenderState;renderSection("
                    + "Lnet/minecraft/client/render/BlockRenderLayerGroup;Lnet/minecraft/client/gl/GpuSampler;)V"))
    private void mre$peel(CallbackInfo ci) {
        BufferRenderer.finishWorld();
    }
}
