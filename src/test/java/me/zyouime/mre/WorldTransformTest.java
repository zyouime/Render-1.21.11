package me.zyouime.mre;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTransformTest {
    @Test
    void preservesSubBlockPositionsAtTheWorldBorder() {
        var camera = new Vec3d(29_999_900, 65, -29_999_900);
        var world = new MreRender.World(camera, new Matrix4f(), 0);
        var pose = world.at(camera.add(0.125, 0.25, -0.5));
        assertEquals(new Vector3f(0.125f, 0.25f, -0.5f), pose.getTranslation(new Vector3f()));
    }

    @Test
    void billboardRotatesTheAnchorButKeepsLocalAxesFacingTheCamera() {
        var rotation = new Matrix4f().rotateY((float) Math.PI / 2);
        var world = new MreRender.World(Vec3d.ZERO, rotation, 0);
        var anchor = new Vec3d(4, 0, 0);
        var pose = world.billboard(anchor, 0.25f);
        var center = pose.getTranslation(new Vector3f());
        assertTrue(center.equals(new Vector3f(0, 0, -4), 0.00001f));
        assertTrue(center.equals(world.at(anchor).getTranslation(new Vector3f()), 0.00001f));
        assertTrue(pose.transformDirection(new Vector3f(4, 8, 0)).equals(new Vector3f(1, -2, 0), 0.00001f));
        assertEquals(0, rotation.m30());
    }
}
