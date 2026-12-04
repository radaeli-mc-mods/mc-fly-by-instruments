package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Locale;
import java.util.Optional;

/**
 * State of a lamp module driven from CC:Tweaked in {@link LampIndication#LUA} mode.
 * Blink timing matches the GPWS buzzer cadence (20 ticks slow / caution, 10 ticks fast / warning)
 * and is evaluated on the client from game time without per-tick network packets.
 */
public record LuaLampState(boolean lit, LampIndication.Color color, int intensity, BlinkMode blink) {
    public enum BlinkMode {
        SOLID,
        SLOW,
        FAST;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean visibleAt(long gameTime) {
            return switch (this) {
                case SOLID -> true;
                case SLOW -> Math.floorMod(gameTime, 20L) < 10L;
                case FAST -> Math.floorMod(gameTime, 10L) < 5L;
            };
        }

        public static Optional<BlinkMode> parse(String value) {
            if (value == null) return Optional.empty();
            return switch (value.toLowerCase(Locale.ROOT)) {
                case "solid" -> Optional.of(SOLID);
                case "slow" -> Optional.of(SLOW);
                case "fast" -> Optional.of(FAST);
                default -> Optional.empty();
            };
        }
    }

    public static final LuaLampState OFF =
            new LuaLampState(false, LampIndication.Color.AMBER, 0, BlinkMode.SOLID);

    public LuaLampState {
        color = color == null ? LampIndication.Color.AMBER : color;
        blink = blink == null ? BlinkMode.SOLID : blink;
        intensity = Math.clamp(intensity, 0, 15);
        lit = lit && intensity > 0;
        if (!lit) {
            intensity = 0;
            blink = BlinkMode.SOLID;
        }
    }

    /** Visual emissive intensity (0-15) for the given game time, applying blink cadence. */
    public int renderIntensity(long gameTime) {
        if (!lit || intensity <= 0) return 0;
        return blink.visibleAt(gameTime) ? intensity : 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Lit", lit);
        tag.putString("Color", color.name());
        tag.putInt("Intensity", intensity);
        tag.putString("Blink", blink.name());
        return tag;
    }

    public static LuaLampState load(CompoundTag tag) {
        boolean lit = tag.getBoolean("Lit");
        LampIndication.Color color = LampIndication.Color.AMBER;
        if (tag.contains("Color", Tag.TAG_STRING)) {
            try {
                color = LampIndication.Color.valueOf(tag.getString("Color"));
            } catch (IllegalArgumentException ignored) {}
        }
        int intensity = tag.contains("Intensity", Tag.TAG_INT) ? tag.getInt("Intensity") : (lit ? 15 : 0);
        BlinkMode blink = BlinkMode.SOLID;
        if (tag.contains("Blink", Tag.TAG_STRING)) {
            try {
                blink = BlinkMode.valueOf(tag.getString("Blink"));
            } catch (IllegalArgumentException ignored) {}
        }
        return new LuaLampState(lit, color, intensity, blink);
    }
}
