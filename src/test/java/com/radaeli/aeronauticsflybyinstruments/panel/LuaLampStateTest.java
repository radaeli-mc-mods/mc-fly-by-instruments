package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class LuaLampStateTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    private static ModularTableBlockEntity table() {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
    }

    @Test
    void normalizesIntensityBlinkAndevaluatesCadenceByGameTime() {
        var offWithIntensity = new LuaLampState(false, LampIndication.Color.RED, 12, LuaLampState.BlinkMode.FAST);
        assertFalse(offWithIntensity.lit());
        assertEquals(0, offWithIntensity.intensity());
        assertEquals(LuaLampState.BlinkMode.SOLID, offWithIntensity.blink());
        assertEquals(LampIndication.Color.RED, offWithIntensity.color(), "Lens colour is preserved while unlit");

        var zeroIntensity = new LuaLampState(true, LampIndication.Color.AMBER, 0, LuaLampState.BlinkMode.SLOW);
        assertFalse(zeroIntensity.lit());
        assertEquals(0, zeroIntensity.renderIntensity(0));

        var slow = new LuaLampState(true, LampIndication.Color.AMBER, 10, LuaLampState.BlinkMode.SLOW);
        assertEquals(10, slow.renderIntensity(0));
        assertEquals(10, slow.renderIntensity(9));
        assertEquals(0, slow.renderIntensity(10));
        assertEquals(0, slow.renderIntensity(19));
        assertEquals(10, slow.renderIntensity(20));

        var fast = new LuaLampState(true, LampIndication.Color.RED, 14, LuaLampState.BlinkMode.FAST);
        assertEquals(14, fast.renderIntensity(0));
        assertEquals(14, fast.renderIntensity(4));
        assertEquals(0, fast.renderIntensity(5));
        assertEquals(0, fast.renderIntensity(9));
        assertEquals(14, fast.renderIntensity(10));
    }

    @Test
    void luaLampStatePersistsSyncsEmitsSteadyLightAndClearsWhenModeChangesOrRemoved() {
        var original = table();
        assertTrue(original.placeLamp(0, 0));
        assertFalse(original.setLuaLampState(0, 0,
                new LuaLampState(true, LampIndication.Color.RED, 12, LuaLampState.BlinkMode.FAST)),
                "GPWS lamp rejects Lua state updates");

        assertTrue(original.setIndication(0, 0, LampIndication.LUA));
        var active = new LuaLampState(true, LampIndication.Color.RED, 12, LuaLampState.BlinkMode.FAST);
        assertTrue(original.setLuaLampState(0, 0, active));
        var module = original.grid().at(0, 0).orElseThrow();
        assertTrue(original.isModuleActive(module));
        assertEquals(LampIndication.Color.RED, original.lampColor(module));
        assertEquals(12, original.brightestLampIntensity());

        for (CompoundTag tag : new CompoundTag[]{original.saveWithoutMetadata(REGISTRIES), original.getUpdateTag(REGISTRIES)}) {
            var restored = table();
            restored.loadCustomOnly(tag, REGISTRIES);
            var restoredModule = restored.grid().at(0, 0).orElseThrow();
            assertEquals(LampIndication.LUA, restored.indication(restoredModule));
            assertEquals(active, restored.luaLampStateAt(0, 0));
            assertTrue(restored.isModuleActive(restoredModule));
            assertEquals(LampIndication.Color.RED, restored.lampColor(restoredModule));
        }

        // Switching back to GPWS clears the Lua state.
        assertTrue(original.setIndication(0, 0, LampIndication.WARNING));
        assertEquals(LuaLampState.OFF, original.luaLampStateAt(0, 0));
        assertFalse(original.isModuleActive(original.grid().at(0, 0).orElseThrow()));

        // Removing a Lua lamp cleans up its stored state.
        assertTrue(original.setIndication(0, 0, LampIndication.LUA));
        assertTrue(original.setLuaLampState(0, 0, active));
        assertTrue(original.removeModule(0, 0));
        assertEquals(LuaLampState.OFF, original.luaLampStateAt(0, 0));
    }
}
