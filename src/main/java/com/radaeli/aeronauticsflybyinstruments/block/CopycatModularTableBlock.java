package com.radaeli.aeronauticsflybyinstruments.block;

import com.mojang.serialization.MapCodec;
import com.radaeli.aeronauticsflybyinstruments.panel.CopycatTableData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

import java.util.Objects;

/**
 * The Modular Table dressed in blocks, like Create's copycats: the rim (the 2 px frame of the edges no table is joined
 * to, the sides and the underside) and the top (the 12x12 centre, plus the strips where tables join) each take their
 * own material block. It is the same table in every other respect: it joins normal tables in one panel, rests on a
 * Table Holder, docks to the Avionics Computer and sits on the network exactly as {@link ModularTableBaseBlock}.
 *
 * <p>Clicks, in priority order (the first that applies wins):</p>
 * <ol>
 *   <li>a <b>module</b> under the cursor is worked as on any table, whatever is held; a copycat part is never touched
 *   while the click belongs to a module;</li>
 *   <li>a <b>block</b> in the main hand on free area dresses the part aimed at ({@link CopycatPartition#zoneAt}): the
 *   previous item is given back and one is spent in survival; the block is not placed;</li>
 *   <li>the <b>Create Wrench</b> on free area strips the part aimed at and hands its item back. The modules stay.
 *   Sneaking with it picks the whole table up; breaking drops the table, its modules and both material items.</li>
 * </ol>
 * Sneaking with a block in hand places it against the table as usual (vanilla skips the block's own use then).
 */
public class CopycatModularTableBlock extends ModularTableBaseBlock {
    public static final MapCodec<CopycatModularTableBlock> CODEC = simpleCodec(CopycatModularTableBlock::new);

    public CopycatModularTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** The part of the table a click lands on, from where it hits (the joined edges have no rim). */
    public static CopycatPart zone(ModularTableBlockEntity table, BlockHitResult hit) {
        var state = table.getBlockState();
        var panel = TableInteraction.panelPoint(table, hit.getLocation());
        int mask = table.getLevel() == null ? 0 : TableConnections.mask(table.getLevel(), table.getBlockPos(), state);
        return CopycatPartition.zoneAt(state.getValue(FACING), hit.getDirection(), panel.x, panel.z, mask);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && level.getBlockEntity(pos) instanceof ModularTableBlockEntity table
                && TableInteraction.target(table, hit.getDirection(), hit.getLocation()).module() == null) {
            var result = dress(stack, level, pos, player, table, hit);
            if (result != null) return result;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** A click on free area: dress or strip the part aimed at. Null when the click is not about the materials. */
    private static ItemInteractionResult dress(ItemStack stack, Level level, BlockPos pos, Player player,
                                               ModularTableBlockEntity table, BlockHitResult hit) {
        boolean wrench = isCreateWrench(stack);
        var material = wrench ? null : CopycatMaterialRules.accept(level, pos, stack, hit.getDirection());
        if (!wrench && material == null) return null;
        if (!player.mayBuild()) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        var part = zone(table, hit);
        var current = table.copycat().material(part);
        if (wrench) {
            if (current != null && !level.isClientSide) {
                var returned = table.clearCopycatMaterial(part);
                if (!player.isCreative()) giveBack(player, level, pos, returned);
                level.playSound(null, pos, current.getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.8f, 1f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // The same material again changes nothing and costs nothing.
        if (Objects.equals(current, material)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        if (!level.isClientSide) {
            var previous = table.setCopycatMaterial(part, material, stack.copyWithCount(1));
            if (!player.isCreative()) {
                stack.shrink(1);
                giveBack(player, level, pos, previous);
            }
            level.playSound(null, pos, material.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void giveBack(Player player, Level level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) return;
        var remainder = ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), stack, false);
        if (!remainder.isEmpty()) popResource(level, pos, remainder);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    /** Creative gets no blocks back: what it spent was never real. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative() && !level.isClientSide && level.getBlockEntity(pos) instanceof ModularTableBlockEntity table) {
            table.drainCopycatItems();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The table going (broken, picked up, fallen, exploded) drops the items of both parts besides its modules. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof ModularTableBlockEntity table) {
            for (var stack : table.drainCopycatItems()) popResource(level, pos, stack);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** What a table of this block is dressed in; empty for a bare one. */
    public static CopycatTableData dressing(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ModularTableBlockEntity table ? table.copycat() : CopycatTableData.EMPTY;
    }
}
