package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The passes the instrument displays (Attitude Indicator, Navigation Display, Altimeter, VSI, FMS compass, gauge bar)
 * draw their geometry in, and the one place that picks between them ({@link DisplayPass}). All draw colour over the
 * lens, alpha blended, without depth write and offset over the lens to avoid z-fighting; they differ in the shader,
 * which decides the shader pack program Iris uses:
 *
 * <ul>
 *   <li>{@link #FLAT}: {@code position_color}, Iris's {@code gbuffers_basic}. Unlit without a pack; under a pack it
 *       is lit like terrain (washed out by day, tinted by coloured light).</li>
 *   <li>{@link #LIGHTNING}: the lightning shader, same vertex format, Iris's {@code gbuffers_lightning} in any phase
 *       and with no forced blending. Complementary draws it as plain colour, unlit (except in the End); packs
 *       without that program fall back to their lit entity program.</li>
 *   <li>{@link #BEACON}: the beacon beam shader, Iris's {@code gbuffers_beaconbeam}, which every tested pack has;
 *       packs give it their own glow curve.</li>
 * </ul>
 *
 * <p>Not the emissive entity shader: Iris sends it to the lit {@code gbuffers_block} inside block entity rendering,
 * and its {@code gbuffers_spidereyes} is forced to additive blending, which adds the layers of a display together.
 *
 * <p>The displays write no depth, so they must be drawn after the housings, whose sheets the level renderer only draws
 * once every block entity is done. Each pass therefore has its own buffer ({@link #registerBuffers}), drawn right after
 * those sheets ({@link #onRenderLevel}). In the shared buffer, the next block entity asking for another type would draw
 * the displays early and the housings would cover them. Sodium draws the blocks of the world after those of a Sable
 * contraption, so any such block in view blanked the screens of an aircraft.
 */
final class DisplayRenderTypes extends RenderType {
    static final RenderType FLAT = create("aeronautics_fly_by_instruments_display",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 8192, false, false,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));

    static final RenderType LIGHTNING = create("aeronautics_fly_by_instruments_display_lightning",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 8192, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));

    static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
            "textures/misc/display_white.png");

    static final RenderType BEACON = create("aeronautics_fly_by_instruments_display_beacon",
            DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 8192, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                    .setTextureState(new TextureStateShard(WHITE, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));

    /** Set while a GUI preview draws: there no shader pack applies, so the flat pass is kept. */
    private static boolean guiPreview;

    /** Gives each pass its own buffer, so that no other render type draws the displays early. */
    static void registerBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(FLAT);
        event.registerRenderBuffer(LIGHTNING);
        event.registerRenderBuffer(BEACON);
    }

    /** Draws the displays once the housings are drawn, and before water and glass. */
    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        buffers.endBatch(FLAT);
        buffers.endBatch(LIGHTNING);
        buffers.endBatch(BEACON);
    }

    private DisplayRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                               boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    /**
     * Where a display writes its geometry: {@code addVertex(...).setColor(...)} on the result, whatever the pass,
     * then {@link Sink#end()} once the display is drawn. Ponder's buffer never shows the custom types, so it gets the
     * stock GUI one (same {@code position_color} format).
     */
    static Sink begin(MultiBufferSource buffers) {
        if (buffers instanceof SuperRenderTypeBuffer) return new Plain(buffers.getBuffer(RenderType.gui()), null);
        if (guiPreview) return new Plain(buffers.getBuffer(FLAT), null);
        var level = Minecraft.getInstance().level;
        boolean end = level != null && level.dimension() == Level.END;
        // Below Iris's block entity wrapper: the pass draws in its own program, not in the block entity phase.
        return switch (DisplayPass.resolve(DisplayPass.mode(), ShaderCompat.packInUse(), end)) {
            case FLAT -> new Plain(buffers.getBuffer(FLAT), null);
            case LIGHTNING -> new Plain(ShaderCompat.unwrap(buffers).getBuffer(LIGHTNING),
                    DisplayPass.curve(daylight()));
            case BEACON -> new Block(ShaderCompat.unwrap(buffers).getBuffer(BEACON), DisplayPass.curve(daylight()));
        };
    }

    /** Daylight 0..1 of the world now ({@link DisplayPass#daylight(float)}); day when there is no world. */
    static float daylight() {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null) return 1;
        return DisplayPass.daylight(level.getSkyDarken(minecraft.getTimer().getGameTimeDeltaPartialTick(false)));
    }

    /** Whether to draw no display at all now: the shader pack's shadow pass (the lens itself already casts one). */
    static boolean skip() {
        return ShaderCompat.shadowPass();
    }

    /** Runs a GUI preview draw in the flat pass. */
    static void guiPreview(Runnable draw) {
        boolean previous = guiPreview;
        guiPreview = true;
        try {
            draw.run();
        } finally {
            guiPreview = previous;
        }
    }

    /** A display's vertex sink: {@code position_color} calls, then {@link #end()}. */
    interface Sink extends VertexConsumer {
        /** Finishes the display. */
        default void end() {}
    }

    /** A colour channel through a curve ({@link DisplayPass#curve(float)}); null leaves it as is. */
    private static int map(int[] curve, int channel) {
        return curve == null ? channel : curve[Math.max(0, Math.min(255, channel))];
    }

    /** Position and colour straight through, the colour through a curve (null leaves it as is). */
    private record Plain(VertexConsumer out, int[] curve) implements Sink {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            out.setColor(map(curve, red), map(curve, green), map(curve, blue), alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }

    /** Fills the block format from the {@code position_color} calls: curved colour, a white texel, full light. */
    private record Block(VertexConsumer out, int[] curve) implements Sink {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            out.setColor(map(curve, red), map(curve, green), map(curve, blue), alpha);
            out.setUv(0.5f, 0.5f);
            out.setLight(LightTexture.FULL_BRIGHT);
            out.setNormal(0, 1, 0);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }
}
