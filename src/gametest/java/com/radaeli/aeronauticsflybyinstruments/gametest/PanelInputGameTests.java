package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.GpwsSensitivity;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.network.ModuleVariantNetwork;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/**
 * Cockpit input modules end to end on a server: the Toggle Switch, Pushbutton and Dial Knob transmitting over a real
 * Create Redstone Link to a real receiver, inhibiting and tuning the GPWS of a docked Avionics Computer, and keeping
 * their settings when their look changes.
 */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class PanelInputGameTests {
    private static final BlockPos TABLE = new BlockPos(2, 3, 2);
    private static final BlockPos RECEIVER = new BlockPos(5, 2, 2);

    /** Each test has its own pair: tests run side by side and Redstone Links reach across them. */
    private static SensorOutputConfig.FrequencyPair pair(Item first, Item second) {
        return new SensorOutputConfig.FrequencyPair(new ItemStack(first), new ItemStack(second));
    }

    /** A table facing up, resting on stone or docked on an Avionics Computer. */
    private static ModularTableBlockEntity table(GameTestHelper h, boolean onComputer) {
        BlockPos pos = h.absolutePos(TABLE);
        h.getLevel().setBlockAndUpdate(pos.below(), onComputer
                ? ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState() : Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, Direction.UP));
        return (ModularTableBlockEntity) h.getLevel().getBlockEntity(pos);
    }

    /**
     * A Create Redstone Link receiver tuned to {@code pair}. Create attaches the link behaviour on the
     * block entity's first NBT read, which a block set by a test never gets, so the test gives it an empty one.
     */
    private static RedstoneLinkBlockEntity receiver(GameTestHelper h, SensorOutputConfig.FrequencyPair pair) {
        BlockPos pos = h.absolutePos(RECEIVER);
        h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos, AllBlocks.REDSTONE_LINK.getDefaultState()
                .setValue(RedstoneLinkBlock.RECEIVER, true).setValue(BlockStateProperties.FACING, Direction.UP));
        var link = (RedstoneLinkBlockEntity) h.getLevel().getBlockEntity(pos);
        link.loadWithComponents(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess());
        h.runAfterDelay(2, () -> {
            var behaviour = BlockEntityBehaviour.get(link, LinkBehaviour.TYPE);
            h.assertTrue(behaviour != null, "the receiver has its link");
            behaviour.setFrequency(true, pair.first());
            behaviour.setFrequency(false, pair.second());
        });
        return link;
    }

    private static void configure(GameTestHelper h, ModularTableBlockEntity table, int col, int row,
                                  Consumer<PanelInputData> change) {
        var data = table.inputDataAt(col, row).orElseThrow();
        change.accept(data);
        h.assertTrue(table.configureInputModule(col, row, data), "configured " + col + "," + row);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void switchDrivesARedstoneLinkReceiver(GameTestHelper h) {
        var table = table(h, false);
        h.assertTrue(table.placeSwitch(0, 0), "switch placed");
        configure(h, table, 0, 0, data -> {
            data.setSwitchAction(PanelInputData.SwitchAction.REDSTONE_LINK);
            data.setFrequencies(pair(Items.DIAMOND, Items.EMERALD));
        });
        var receiver = receiver(h, pair(Items.DIAMOND, Items.EMERALD));
        h.runAfterDelay(5, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 0, "off switch sends nothing");
            table.activateInputModule(0, 0, null);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 15, "on switch sends 15, got " + receiver.getReceivedSignal());
            configure(h, table, 0, 0, data -> data.setInverted(true));
        });
        h.runAfterDelay(25, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 0, "inverted on switch sends nothing");
            table.activateInputModule(0, 0, null);
        });
        h.runAfterDelay(35, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 15, "inverted off switch sends 15");
            h.assertTrue(table.removeModuleStack(0, 0).is(ModBlocks.SWITCH_MODULE.get()), "switch removed");
        });
        h.runAfterDelay(45, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 0, "a removed switch leaves the link");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void buttonSendsAPulseOfItsLength(GameTestHelper h) {
        var table = table(h, false);
        h.assertTrue(table.placeButton(1, 1), "button placed");
        configure(h, table, 1, 1, data -> {
            data.setButtonAction(PanelInputData.ButtonAction.REDSTONE_LINK_PULSE);
            data.setPulseTicks(20);
            data.setFrequencies(pair(Items.GOLD_INGOT, Items.IRON_INGOT));
        });
        var receiver = receiver(h, pair(Items.GOLD_INGOT, Items.IRON_INGOT));
        h.runAfterDelay(5, () -> table.activateInputModule(1, 1, null));
        h.runAfterDelay(12, () -> h.assertTrue(receiver.getReceivedSignal() == 15,
                "pressed button sends 15, got " + receiver.getReceivedSignal()));
        h.runAfterDelay(45, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 0, "the pulse ends, got " + receiver.getReceivedSignal());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dialSendsItsStepAsAnalogSignal(GameTestHelper h) {
        var table = table(h, false);
        h.assertTrue(table.placeDial(2, 2), "dial placed");
        configure(h, table, 2, 2, data -> {
            data.setDialAction(PanelInputData.DialAction.REDSTONE_LINK);
            data.setDialSteps(15);
            data.setFrequencies(pair(Items.LAPIS_LAZULI, Items.REDSTONE));
        });
        var receiver = receiver(h, pair(Items.LAPIS_LAZULI, Items.REDSTONE));
        h.runAfterDelay(5, () -> {
            for (int i = 0; i < 7; i++) table.activateInputModule(2, 2, null);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 7, "dial at 7 sends 7, got " + receiver.getReceivedSignal());
            // Scrolling moves one step per notch whatever the delta, and stops at the ends instead of wrapping.
            for (int i = 0; i < 3; i++) h.assertTrue(table.stepDialModule(2, 2, -120), "dial stepped back");
        });
        h.runAfterDelay(25, () -> {
            h.assertTrue(receiver.getReceivedSignal() == 4, "dial at 4 sends 4, got " + receiver.getReceivedSignal());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void switchInhibitsAndDialTunesTheDockedComputer(GameTestHelper h) {
        var table = table(h, true);
        var computer = (AvionicsComputerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(TABLE).below());
        h.assertTrue(table.placeSwitch(0, 0) && table.placeDial(1, 0), "inputs placed");
        configure(h, table, 0, 0, data -> {
            data.setSwitchAction(PanelInputData.SwitchAction.GPWS_INHIBIT);
            data.setGpwsTarget(AlertChannel.TOO_LOW.id());
        });
        configure(h, table, 1, 0, data -> {
            data.setDialAction(PanelInputData.DialAction.GPWS_SENSITIVITY);
            data.setDialValue(1);
        });
        h.runAfterDelay(5, () -> {
            table.activateInputModule(0, 0, null);
            h.assertTrue(computer.configuration().inhibited(AlertChannel.TOO_LOW), "switch on inhibits Too Low");
            h.assertTrue(!computer.configuration().inhibited(AlertChannel.SINK_RATE), "other functions stay armed");
            table.activateInputModule(0, 0, null);
            h.assertTrue(!computer.configuration().inhibited(AlertChannel.TOO_LOW), "switch off arms Too Low again");
            computer.setInhibited(AlertChannel.TOO_LOW, true);
            table.activateInputModule(0, 0, null);
            table.activateInputModule(0, 0, null);
            h.assertTrue(computer.configuration().inhibited(AlertChannel.TOO_LOW), "switch off keeps the manual inhibit");
            // The dial goes 1 -> 2 (HIGH) on the next click, then wraps to 0 (LOW).
            table.activateInputModule(1, 0, null);
            h.assertTrue(computer.configuration().sensitivity() == GpwsSensitivity.HIGH, "dial at 2 is HIGH");
            int steps = table.inputDataAt(1, 0).orElseThrow().effectiveDialSteps();
            for (int i = 2; i < steps + 1; i++) table.activateInputModule(1, 0, null);
            h.assertTrue(table.inputDataAt(1, 0).orElseThrow().dialValue() == 0, "dial wrapped to 0");
            h.assertTrue(computer.configuration().sensitivity() == GpwsSensitivity.LOW, "dial at 0 is LOW");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void changingTheLookKeepsTheSettingsAndTheItemCarriesIt(GameTestHelper h) {
        var table = table(h, false);
        h.assertTrue(table.placeSwitch(0, 0), "switch placed");
        configure(h, table, 0, 0, data -> {
            data.setFrequencies(pair(Items.COAL, Items.QUARTZ));
            data.setInverted(true);
        });
        var before = table.inputDataAt(0, 0).orElseThrow();
        var token = table.moduleToken(0, 0);
        h.assertTrue(ModuleVariantNetwork.target(table, 0, 0, token, "guarded").isPresent(), "the picker may ask for guarded");
        h.assertTrue(ModuleVariantNetwork.target(table, 0, 0, java.util.UUID.randomUUID(), "guarded").isEmpty(),
                "a stale token is refused");
        h.assertTrue(ModuleVariantNetwork.target(table, 0, 0, token, "mushroom").isEmpty(),
                "a variant of another module is refused");
        h.assertTrue(table.setModuleVariant(0, 0, "guarded"), "variant set");
        h.assertTrue(table.grid().at(0, 0).orElseThrow().variant().equals("guarded"), "the module shows guarded");
        h.assertTrue(table.inputDataAt(0, 0).orElseThrow().equals(before), "settings kept across the change");
        h.assertTrue(token.equals(table.moduleToken(0, 0)), "same installation");
        var stack = table.removeModuleStack(0, 0);
        h.assertTrue(ModuleVariantStacks.read(stack).equals("guarded"), "the item carries guarded");
        h.assertTrue(table.grid().modules().isEmpty(), "module removed");
        h.succeed();
    }
}
