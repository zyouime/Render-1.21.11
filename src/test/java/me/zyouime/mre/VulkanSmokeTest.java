package me.zyouime.mre;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import me.zyouime.mre.builders.Builder;
import me.zyouime.mre.builders.states.QuadColorState;
import me.zyouime.mre.builders.states.QuadRadiusState;
import me.zyouime.mre.builders.states.SizeState;
import me.zyouime.mre.msdf.MsdfFont;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Locale;

public final class VulkanSmokeTest implements ClientModInitializer {
    private MsdfFont font;
    private int frames;
    private int ticks;
    private boolean captured;
    private boolean createWorld;
    private boolean stopping;
    private int worldTicks;
    private boolean worldCaptured;

    @Override
    public void onInitializeClient() {
        worldTest();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenEvents.afterExtract(screen).register((current, graphics, x, y, delta) -> {
                    if (client.gui.overlay() != null || captured) return;
                    if (font == null) font = MsdfFont.builder().atlas("biko").data("biko").build();
                    var logo = client.getTextureManager().getTexture(Identifier.fromNamespaceAndPath("mre", "logo.png"));
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(16, 16);
                    graphics.fill(112, 20, 160, 32, 0xffff0000);
                    Builder.rectangle().size(new SizeState(280, 120)).radius(new QuadRadiusState(14))
                            .color(new QuadColorState(0xff102039)).build().render(graphics, 0, 0);
                    Builder.rectangle().size(new SizeState(80, 80)).radius(new QuadRadiusState(18, 4, 18, 4))
                            .color(new QuadColorState(0xff49e4cb, 0xff3089ff, 0xff805bff, 0xffff92b2))
                            .build().render(graphics, 20, 20);
                    Builder.texture().texture(0, 0, 1, 1, logo).size(new SizeState(48, 48))
                            .radius(new QuadRadiusState(8)).build().render(graphics, 36, 36);
                    Builder.blur().size(new SizeState(112, 32)).blurRadius(12)
                            .radius(new QuadRadiusState(6)).build().render(graphics, 8, 60);
                    Builder.border().size(new SizeState(280, 120)).thickness(2)
                            .color(new QuadColorState(0xff56ccee)).radius(new QuadRadiusState(14))
                            .build().render(graphics, 0, 0);
                    Builder.text().font(font).size(26).text("Vulkan").build().render(graphics, 130, 34);
                    Builder.text().font(font).size(16).text("MRE 26.3").color(0xff49e4cb)
                            .outline(0xff285b8c, 0.1f).build().render(146, 86);
                    graphics.enableScissor(208, 74, 254, 80);
                    Builder.rectangle().size(new SizeState(100, 20)).color(new QuadColorState(0xff49e4cb))
                            .build().render(graphics, 175, 66);
                    graphics.disableScissor();
                    graphics.fill(229, 74, 234, 80, 0xffffffff);
                    graphics.pose().popMatrix();
                    frames++;
                }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks > 2400) throw new AssertionError("MRE test timed out");
            if (stopping) {
                client.stop();
                return;
            }
            if (createWorld) {
                createWorld = false;
                client.createWorldOpenFlows().createFreshLevel("MRE-test-" + System.currentTimeMillis(),
                        new LevelSettings("MRE", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT,
                                true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(42, false, false), WorldPresets::createTestWorldDimensions, client.gui.screen());
            }
            if (client.player != null && client.gui.screen() == null && ++worldTicks == 10) {
                var player = client.player;
                Vec3 front = player.getLookAngle().multiply(1, 0, 1).normalize();
                Vec3 right = front.cross(new Vec3(0, 1, 0));
                Vec3 origin = player.position();
                var server = client.getSingleplayerServer();
                server.execute(() -> {
                    var level = server.overworld();
                    for (int side : new int[]{-1, 1}) {
                        double distance = side == -1 ? 3 : 6;
                        var cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
                        cow.snapTo(origin.add(front.scale(distance)).add(right.scale(distance * side / 3)), 90, 0);
                        cow.setNoAi(true);
                        level.addFreshEntity(cow);
                    }
                });
            }
            if (frames < 10 || captured) return;
            captured = true;
            var info = RenderSystem.getDevice().getDeviceInfo();
            System.out.println("MRE backend " + info.backendName() + " on " + info.name());
            if (!info.backendName().toLowerCase(Locale.ROOT).contains("vulkan")) {
                throw new AssertionError("Vulkan unavailable");
            }
            int scale = client.gameRenderer.gameRenderState().windowRenderState.guiScale;
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
                try (image) {
                    image.writeToFile(Path.of("mre-vulkan.png"));
                    verify(image, scale);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                createWorld = true;
            });
        });
    }

    private Matrix4f plane(MreRender.World world, float distance) {
        var offset = new Matrix4f(world.viewRotation()).invert().transformPosition(0, 0, -distance, new org.joml.Vector3f());
        return world.billboard(world.cameraPosition().add(offset.x, offset.y, offset.z), distance / 360);
    }

    private void worldTest() {
        LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register(context -> MreRender.world(MreRender.Depth.WRITE, world -> {
            Matrix4f pose = plane(world, 3);
            Builder.rectangle().size(new SizeState(260, 76)).radius(new QuadRadiusState(12))
                    .color(new QuadColorState(0xff102039)).build().render(pose, -130, -115);
            Builder.text().font(font).size(20).text("Terrain + MSDF").build().render(pose, -110, -94);
            Builder.blur().size(new SizeState(40, 40)).blurRadius(5).radius(new QuadRadiusState(6))
                    .build().render(pose, 100, -96);
            // This bar must be occluded by the near cow but hide the far one.
            Builder.rectangle().size(new SizeState(440, 34)).radius(new QuadRadiusState(8))
                    .color(new QuadColorState(0xffffaf38)).build().render(plane(world, 4.5f), -220, 68);
        }));
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(context -> MreRender.world(MreRender.Depth.TEST, world -> {
            // The far red quad should only be visible beyond the right edge of the nearer panel.
            Builder.rectangle().size(new SizeState(155, 18)).color(new QuadColorState(0xffff3355))
                    .build().render(plane(world, 5), 12, -65);
            Builder.rectangle().size(new SizeState(155, 6)).color(new QuadColorState(0xff49e4cb))
                    .build().render(plane(world, 2), -110, -62);
        }));
        LevelRenderEvents.END_MAIN.register(context -> {
            var client = Minecraft.getInstance();
            if (worldTicks < 55 || worldCaptured) return;
            worldCaptured = true;
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
                try (image) {
                    image.writeToFile(Path.of("mre-world.png"));
                    int red = 0, green = 0, left = 0, right = 0;
                    for (int y = 0; y < image.getHeight(); y++) {
                        for (int x = 0; x < image.getWidth(); x++) {
                            int color = image.getPixel(x, y) & 0xffffff;
                            if (color == 0xff3355) red++;
                            if (color == 0x49e4cb) green++;
                            if (color == 0xffaf38) {
                                if (x < image.getWidth() / 2) left++;
                                else right++;
                            }
                        }
                    }
                    if (red < 25 || green < 25 || red >= green * 1.5) {
                        throw new AssertionError("Unexpected world depth coverage: red=" + red + ", green=" + green);
                    }
                    if (right < 100 || left < 50 || left > right * 0.8) {
                        throw new AssertionError("Unexpected entity occlusion: " + left + " / " + right);
                    }
                    System.out.println("MRE depth coverage " + red + " / " + green + ", entity coverage " + left + " / " + right);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                stopping = true;
            });
        });
    }

    private static void verify(NativeImage image, int scale) {
        // Sample inside the panel, on its border and across a blurred vertical edge.
        checkColor(image, scale, 124, 30, 0x102039, 3);
        checkColor(image, scale, 140, 1, 0x56ccee, 12);
        checkColor(image, scale, 215, 77, 0x49e4cb, 3);
        checkColor(image, scale, 231, 77, 0xffffff, 3);
        checkColor(image, scale, 258, 77, 0x102039, 3);
        checkColor(image, scale, 23, 23, 0x102039, 3);
        if ((pixel(image, scale, 96, 23) & 255) < 100) throw new AssertionError("Wrong quad corner");
        int sharp = pixel(image, scale, 19, 50);
        int blurred = pixel(image, scale, 19, 75);
        if ((blurred & 255) <= (sharp & 255) + 5) throw new AssertionError("No blur across the edge");
        if ((pixel(image, scale, 30, 32) & 255) < 120) throw new AssertionError("Missing gradient");
        if ((pixel(image, scale, 60, 50) & 255) > 145) throw new AssertionError("Missing logo");
        int white = 0;
        for (int y = 34; y < 62; y++) {
            for (int x = 130; x < 265; x++) {
                if ((pixel(image, scale, x, y) & 0xffffff) == 0xffffff) white++;
            }
        }
        if (white < 50) throw new AssertionError("Missing MSDF glyphs");
    }

    private static int pixel(NativeImage image, int scale, int x, int y) {
        return image.getPixel((16 + x) * scale + scale / 2, (16 + y) * scale + scale / 2);
    }

    private static void checkColor(NativeImage image, int scale, int x, int y, int expected, int tolerance) {
        int actual = pixel(image, scale, x, y);
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((actual >> shift & 255) - (expected >> shift & 255)) > tolerance) {
                throw new AssertionError("Unexpected color at " + x + ", " + y + " = " + Integer.toHexString(actual));
            }
        }
    }
}
