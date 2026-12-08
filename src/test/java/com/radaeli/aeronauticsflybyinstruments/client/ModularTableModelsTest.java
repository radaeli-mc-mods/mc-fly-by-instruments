package com.radaeli.aeronauticsflybyinstruments.client;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Copycat Modular Table's model is wrapped per blockstate variant. The table has FACING and LIGHT, so the variant
 * is "facing=up,light=0": reading it as "facing=" + direction left every variant unwrapped and no material drew.
 */
class ModularTableModelsTest {
    @Test
    void facingIsReadAmongTheOtherProperties() {
        assertEquals(Direction.UP, ModularTableModels.facing("facing=up,light=0"));
        assertEquals(Direction.NORTH, ModularTableModels.facing("facing=north,light=15"));
        assertEquals(Direction.EAST, ModularTableModels.facing("facing=east"));
        assertEquals(Direction.WEST, ModularTableModels.facing("light=3,facing=west"));
    }

    @Test
    void variantsWithoutAFacingAreLeftAlone() {
        assertNull(ModularTableModels.facing("inventory"));
        assertNull(ModularTableModels.facing("light=0"));
        assertNull(ModularTableModels.facing(""));
    }
}
