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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.core.BlockPos;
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
    private int phase;
    private int phaseFrames;
    private boolean pending;
    private final int[][] samples = new int[5][3];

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
                client.options.improvedTransparency().set(true);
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
            if (phase == 1) {
                phase = 2;
                var server = client.getSingleplayerServer();
                var origin = client.player.blockPosition();
                server.execute(() -> {
                    var level = server.overworld();
                    for (int y = 0; y <= 5; y++) {
                        for (int x = -1; x <= 5; x++) {
                            BlockPos pos = origin.offset(x, y, 5);
                            if (x <= 1) {
                                level.setBlockAndUpdate(pos, Blocks.STAINED_GLASS.pick(DyeColor.RED).defaultBlockState());
                            } else {
                                level.setBlockAndUpdate(pos.north(), Blocks.BARRIER.defaultBlockState());
                                level.setBlockAndUpdate(pos.south(), Blocks.BARRIER.defaultBlockState());
                                level.setBlockAndUpdate(pos, (y == 0 || x == 5 ? Blocks.BARRIER : Blocks.WATER).defaultBlockState());
                            }
                        }
                    }
                });
            }
            if (phase == 6) client.options.improvedTransparency().set(false);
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
            if (phase >= 2) {
                Builder.rectangle().size(new SizeState(680, 180)).color(new QuadColorState(0xffe0e0e0))
                        .build().render(plane(world, 9), -340, -175);
                return;
            }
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
            if (phase >= 2) return;
            // The far red quad should only be visible beyond the right edge of the nearer panel.
            Builder.rectangle().size(new SizeState(155, 18)).color(new QuadColorState(0xffff3355))
                    .build().render(plane(world, 5), 12, -65);
            Builder.rectangle().size(new SizeState(155, 6)).color(new QuadColorState(0xff49e4cb))
                    .build().render(plane(world, 2), -110, -62);
        }));
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(context -> {
            if (phase >= 2) MreRender.translucent(this::transparentScene);
        });
        LevelRenderEvents.END_MAIN.register(context -> {
            if (phase >= 2) {
                checkTransparency();
                return;
            }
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
                phase = 1;
            });
        });
    }

    private void transparentScene(MreRender.World world) {
        float near = phase == 4 ? 6.5f : 2;
        float far = phase == 4 || phase == 5 ? 7.5f : 3;
        for (int i = 0; i < 2; i++) {
            boolean first = (i == 0) != (phase == 3);
            Builder.rectangle().size(new SizeState(620, 84)).radius(new QuadRadiusState(10))
                    .color(new QuadColorState(first ? 0x9920e6a0 : 0x880030ff)).build()
                    .render(plane(world, first ? near : far), -310, -118);
        }
        var matrix = plane(world, 1.8f);
        Builder.border().size(new SizeState(620, 84)).thickness(3).radius(new QuadRadiusState(10))
                .color(new QuadColorState(0x99ffffff)).build().render(matrix, -310, -118);
        Builder.blur().size(new SizeState(80, 32)).blurRadius(8).color(new QuadColorState(0x99ffffff))
                .build().render(matrix, -100, -25);
        Builder.text().font(font).text("OIT").size(20).color(0xbfffffff).build().render(matrix, -16, -155);
        var logo = Minecraft.getInstance().getTextureManager().getTexture(Identifier.fromNamespaceAndPath("mre", "logo.png"));
        Builder.texture().texture(0, 0, 1, 1, logo).size(new SizeState(32, 32))
                .color(new QuadColorState(0xccffffff)).build().render(matrix, 35, -165);
    }

    private void checkTransparency() {
        if (pending || ++phaseFrames < (phase == 2 ? 80 : 8)) return;
        var client = Minecraft.getInstance();
        if (phase == 6 && client.gameRenderer.useImprovedTransparency()) return;
        if (phase < 6 && !client.gameRenderer.useImprovedTransparency()) throw new AssertionError("OIT is disabled");
        int index = phase - 2;
        pending = true;
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(Path.of("mre-oit-" + index + ".png"));
                for (int i = 0; i < 3; i++) {
                    samples[index][i] = image.getPixel(image.getWidth() / 2 + (i - 1) * image.getHeight() * 2 / 5,
                            image.getHeight() * 37 / 100) & 0xffffff;
                }
                System.out.printf("MRE transparency %d: %06x %06x %06x%n", index,
                        samples[index][0], samples[index][1], samples[index][2]);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (index == 4) {
                verifyTransparency();
                stopping = true;
            } else {
                phase++;
                phaseFrames = 0;
                pending = false;
            }
        });
    }

    private void verifyTransparency() {
        for (int i = 0; i < 3; i++) {
            if (difference(samples[0][i], samples[1][i]) > (i == 0 ? 12 : 3))
                throw new AssertionError("OIT changed with draw order in column " + i);
            // One panel on either side of the same vanilla surface must be
            // distinguishable from both panels being on the same side.
            int splitFront = difference(samples[3][i], samples[0][i]);
            int splitBack = difference(samples[3][i], samples[2][i]);
            if (i < 2 ? Math.min(splitFront, splitBack) < 4 : Math.max(splitFront, splitBack) > 5)
                throw new AssertionError("Unexpected interleaved layers in column " + i);
            int change = difference(samples[0][i], samples[2][i]);
            if (i < 2 ? change < 12 : change > 4)
                throw new AssertionError("Unexpected depth response in column " + i + ": " + change);
        }
        for (int i : new int[]{0, 4}) {
            if ((samples[i][2] >> 8 & 255) < 100 || (samples[i][2] & 255) < 90 || (samples[i][2] >> 16) > 110)
                throw new AssertionError("Missing blended layers in frame " + i);
        }
    }

    private static int difference(int a, int b) {
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8)
            result = Math.max(result, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        return result;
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
