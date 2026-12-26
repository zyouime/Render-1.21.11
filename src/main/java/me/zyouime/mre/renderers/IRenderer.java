package me.zyouime.mre.renderers;

import me.zyouime.mre.utils.BufferRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix4f;

public interface IRenderer {

    Matrix4f DEFAULT_MATRIX = new Matrix4f();

    /** Insert this element into the current vanilla GUI stratum, respecting the pose and scissor. */
    default void render(GuiGraphicsExtractor graphics, float x, float y) {
        Matrix4f pose = new Matrix4f().translation(0, 0, -11000).mul(graphics.pose());
        BufferRenderer.gui(graphics, () -> render(pose, x, y));
    }

    default void render(double x, double y) {
        this.render((float) x, (float) y);
    }

    default void render(float x, float y) {
        this.render(DEFAULT_MATRIX, x, y);
    }

    default void render(Matrix4f matrix, double x, double y) {
        this.render(matrix, (float) x, (float) y);
    }

    default void render(Matrix4f matrix, float x, float y) {
        this.render(matrix, x, y, 0.0f);
    }

    default void render(double x, double y, double z) {
        this.render((float) x, (float) y, (float) z);
    }

    default void render(float x, float y, float z) {
        this.render(DEFAULT_MATRIX, x, y, z);
    }

    default void render(Matrix4f matrix, double x, double y, double z) {
        this.render(matrix, (float) x, (float) y, (float) z);
    }

    public void render(Matrix4f matrix, float x, float y, float z);

}