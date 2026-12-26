package me.zyouime.mre.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gl.Framebuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import me.zyouime.mre.utils.BufferRenderer;
import me.zyouime.mre.utils.GuiDraw;
import me.zyouime.mre.utils.GuiPass;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
    @Unique private final Map<TextureSetup, GuiDraw> mre$bindings = new IdentityHashMap<>();

    @Inject(method = "prepareSimpleElement", at = @At("HEAD"))
    private void mre$remember(SimpleGuiElementRenderState element, CallbackInfo ci) {
        if (element instanceof GuiDraw draw) mre$bindings.put(draw.textureSetup(), draw);
    }

    @ModifyExpressionValue(method = "prepareSimpleElement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/texture/TextureSetup;equals(Ljava/lang/Object;)Z"))
    private boolean mre$separateUniforms(boolean equal, SimpleGuiElementRenderState element) {
        return equal && !(element instanceof GuiDraw);
    }

    @ModifyExpressionValue(method = "render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;"
            + "Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
            + "Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;createRenderPass("
                    + "Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;"
                    + "Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;"))
    private RenderPass mre$guiPass(RenderPass pass, Supplier<String> label, Framebuffer target,
                                   GpuBufferSlice fog, GpuBufferSlice transforms) {
        return mre$bindings.isEmpty() ? pass : new GuiPass(pass, target, fog, transforms);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;"
            + "Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V", at = @At("HEAD"))
    private void mre$bind(GuiRenderer.Draw key, RenderPass pass, com.mojang.blaze3d.buffers.GpuBuffer indices,
                          com.mojang.blaze3d.vertex.VertexFormat.IndexType type, CallbackInfo ci) {
        GuiDraw draw = mre$bindings.get(key.textureSetup());
        if (draw != null) draw.bind((GuiPass) pass);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("RETURN"))
    private void mre$drawOverlay(CallbackInfo ci) {
        mre$bindings.clear();
        BufferRenderer.flush();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void mre$releaseResources(CallbackInfo ci) {
        BufferRenderer.close();
    }
}
