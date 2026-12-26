package me.zyouime.mre;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import me.zyouime.mre.utils.BufferRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.function.Consumer;

/** World rendering and explicit Blaze3D pass integration. */
public final class MreRender {
    public enum Depth { WRITE, TEST, IGNORE }

    private MreRender() {}

    /** Draw a group in GUI units at the current render stage. */
    public static void screen(Runnable draw) {
        BufferRenderer.immediate(null, Depth.IGNORE, draw);
    }

    /** Draw in view space using Minecraft's current world projection, including camera bobbing. */
    public static void world(Depth depth, Consumer<World> draw) {
        World world = currentWorld();
        BufferRenderer.immediate(RenderSystem.getProjectionMatrixBuffer(), depth, () -> draw.accept(world));
    }

    /**
     * Collect once during the solid part of the main world pass, for example in
     * WorldRenderEvents.AFTER_ENTITIES. Minecraft composites the group with
     * translucent terrain and entities. Classic graphics use sorted alpha blending.
     */
    public static void translucent(Consumer<World> draw) {
        BufferRenderer.translucent(() -> draw.accept(currentWorld()));
    }

    private static World currentWorld() {
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        return new World(camera.getCameraPos(), new Matrix4f().rotation(
                new org.joml.Quaternionf(camera.getRotation()).conjugate()), camera.getLastTickProgress());
    }

    /**
     * Submit to an existing single-color Blaze3D pass at a draw-group boundary.
     * Supply a separate color snapshot for blur in a caller-owned pass. The caller
     * retains ownership and must rebind its own pipeline, textures and geometry.
     */
    public static void inPass(RenderPass pass, GpuBufferSlice projection, Depth depth,
                              GpuTextureView colorSnapshot, Runnable draw) {
        BufferRenderer.inPass(pass, projection, depth, colorSnapshot, draw);
    }

    public record World(Vec3d cameraPosition, Matrix4fc viewRotation, float partialTick) {
        /** Camera-facing plane with positive Y pointing down, in blocks per local unit. */
        public Matrix4f billboard(Vec3d position, float scale) {
            Vec3d relative = position.subtract(cameraPosition);
            Vector3f center = viewRotation.transformPosition(relative.toVector3f());
            return new Matrix4f().translation(center).scale(scale, -scale, scale);
        }

        /** Local axes aligned to the world. Rotate and scale the result for a fixed surface. */
        public Matrix4f at(Vec3d position) {
            Vec3d relative = position.subtract(cameraPosition);
            return new Matrix4f(viewRotation).translate(relative.toVector3f());
        }
    }
}
