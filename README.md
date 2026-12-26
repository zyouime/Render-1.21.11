# Minecraft Render Enhancer 2D for Fabric 26.3

Client-side rendering of rounded rectangles, borders, textures, MSDF fonts and icons, and framebuffer blur. The library uses Minecraft's RenderPearl pipelines and the selected graphics backend. Select Vulkan in Video Settings and restart the game, or launch with `--graphicsBackend VULKAN`.

## Build and verify

Use JDK 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.3. Run `./gradlew build` (`gradlew.bat build` on Windows). The mod JAR is in `build/libs`. The test mod is excluded from the release.

`./gradlew runSmoke` launches a separate Vulkan client, tests GUI layering and clipping, creates a flat world under `build/smoke/saves` and checks occlusion against entities. It also renders panels in front of and behind water and stained glass, reverses submission order, places a panel on each side of the same surface, and exercises the classic fallback. See `build/smoke/mre-oit-0.png` through `mre-oit-4.png`. The client exits automatically. Inspect `build/smoke/mre-vulkan.png` and `build/smoke/mre-world.png` for the captured frames.

## World rendering

Register a draw callback from your client initializer. Load the atlas before starting a GPU pass. The example places a camera-facing sign at a fixed world position. Replace the coordinates with a point near the player.

```java
private MsdfFont font;

@Override
public void onInitializeClient() {
    ClientLifecycleEvents.CLIENT_STARTED.register(client ->
        font = MsdfFont.builder().atlas("biko").data("biko").build());

    LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register(context ->
        MreRender.world(MreRender.Depth.WRITE, world -> {
            Matrix4f pose = world.billboard(new Vec3(10.5, 65, 20.5), 0.015f);
            Builder.rectangle().size(new SizeState(100, 28))
                .radius(new QuadRadiusState(6))
                .color(new QuadColorState(0xff102039))
                .build().render(pose, -50, -14);
            Builder.text().font(font).size(16).text("Waypoint")
                .build().render(pose, -36, -8, 0.01f);
        }));
}
```

Use `net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents` and `me.zyouime.mre.MreRender`. The same API accepts every builder. `world.billboard(position, scale)` takes blocks per local unit. `world.at(position)` returns a camera-relative matrix with world-aligned axes for custom rotations. The current world projection retains view bobbing. The camera position is subtracted before conversion to floats.

| Stage | Placement |
| --- | --- |
| `AFTER_OPAQUE_TERRAIN` | After opaque terrain, before solid entity and block entity features |
| `AFTER_SOLID_FEATURES` | After solid features, before transparency |
| `END_MAIN` | After the main world passes, before the hand and GUI |

| Depth mode | Behaviour |
| --- | --- |
| `WRITE` | Tests and writes scene depth. Nearer geometry can cover the object. Fully transparent fragments are discarded. |
| `TEST` | Tests scene depth without writing it. Useful for translucent elements. |
| `IGNORE` | Draws without depth testing or writing. Later draws can still cover the object. |

MRE submits each group in call order. In the main terrain pass it uses the existing color and depth attachments. Blur closes the pass to copy the color attachment, then resumes with both attachments loaded. Use this immediate path for a specific draw order. For alpha blending in this mode, submit back to front.

### Order-independent transparency

Submit translucent content during `AFTER_OPAQUE_TERRAIN` or `AFTER_SOLID_FEATURES`. The callback runs once per submission. Minecraft composites these objects later with water, stained glass and other geometry participating in the same transparency passes.

```java
LevelRenderEvents.AFTER_SOLID_FEATURES.register(context ->
    MreRender.translucent(world -> {
        var pose = world.billboard(new Vec3(10.5, 65, 20.5), 0.015f);
        Builder.rectangle().size(new SizeState(100, 28))
            .color(new QuadColorState(0x8033ccff))
            .build().render(pose, -50, -14);
    }));
```

With Improved Transparency enabled, all builders use Minecraft's native depth bounds, wavelet and color accumulation stages. Opaque scene depth still occludes the result. This is an approximation and shares the game's precision limits. Blur samples a snapshot taken before transparency. With Improved Transparency disabled, MRE sorts its draws by average view depth and blends before vanilla transparency. This fallback cannot interleave intersecting surfaces with water. Submitting after transparency has started or nesting groups throws an exception.

Use `MreRender.screen(() -> ...)` for GUI coordinates at a world draw boundary. Use these immediate methods on the render thread at the stages above or between passes. Extraction callbacks only collect data for a later draw.

### Other RenderPearl passes

At a custom draw-group boundary where the caller already owns a compatible single-color pass, use the pass directly. Supply the projection uniform and transform local vertices to view space. The depth modes `WRITE` and `TEST` require a depth attachment.

```java
MreRender.inPass(pass, projection, MreRender.Depth.TEST, null, () ->
    panel.render(viewMatrix, 0, 0));
```

MRE leaves the pass open. Bind the next group's pipeline, geometry, textures and custom uniforms before drawing again. For blur, replace `null` with a separate, same-size snapshot of the color attachment made before opening the pass. The built-in main terrain and GUI passes handle this copy automatically. Load fonts and textures before rendering to avoid uploading assets in an active pass.

## GUI rendering

Pass the `GuiGraphicsExtractor` to `render` to use Minecraft's GUI ordering, pose stack and scissor. The following Fabric HUD callback uses the font loaded above.

```java
HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("example", "status"), (graphics, delta) -> {
    Builder.blur().size(new SizeState(150, 42)).radius(new QuadRadiusState(8))
        .blurRadius(10).build().render(graphics, 10, 10);
    Builder.border().size(new SizeState(150, 42)).radius(new QuadRadiusState(8))
        .thickness(1).color(new QuadColorState(0xff49e4cb)).build().render(graphics, 10, 10);
    Builder.text().font(font).text("Status").size(16).build().render(graphics, 22, 22);
});
```

The original `render(x, y)` and `render(matrix, x, y, z)` calls outside an immediate group draw in a final overlay above the GUI. Colors are ARGB. Corner colors and radii run from top left to bottom left, bottom right and top right. Texture regions use normalized UV coordinates.

## MSDF assets

Generate a PNG atlas and JSON metrics with [msdf-atlas-gen](https://github.com/Chlumsky/msdf-atlas-gen) using a bottom-left atlas origin. Put them under `assets/mre/fonts/` alongside the included Biko example. Use `.atlas("name").data("name")` without extensions. Icons use the same text builder with the matching Unicode code point.
