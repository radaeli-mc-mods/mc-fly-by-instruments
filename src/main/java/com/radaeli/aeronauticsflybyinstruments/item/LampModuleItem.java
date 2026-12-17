package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public final class LampModuleItem extends Item {
    public LampModuleItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return place(context, "lamp");
    }

    static InteractionResult place(UseOnContext context, String type) {
        if (!com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.validPlacement(context, type))
            return InteractionResult.FAIL;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof ModularTableBlockEntity table)) return InteractionResult.PASS;
        var target = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.target(table,
                context.getClickedFace(), context.getClickLocation());
        if (!target.exposed()) return InteractionResult.FAIL;
        var held = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.heldModule(context.getPlayer()).orElse(null);
        if (held == null || !held.type().equals(type)) return InteractionResult.FAIL;
        int column = target.column();
        int row = target.row();
        // The clicked cell is the top-left one; the footprint may run on into the joined tables.
        if (!TablePanel.canFit(table, column, row, held.width(), held.height())) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            boolean placed = table.placeRotated(type, column, row, held.rotation(),
                    type.equals("fms") ? FmsModuleItem.load(context.getItemInHand()) : null,
                    context.getHorizontalDirection(),
                    com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks.read(context.getItemInHand(), type));
            if (!placed) return InteractionResult.FAIL;
            if (com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.isEicasTile(type)) {
                table.adoptEicasLayout(column, row,
                        context.getItemInHand().get(com.radaeli.aeronauticsflybyinstruments.block.ModBlocks.EICAS_LAYOUT.get()));
                // A fused screen faces the player who placed its last tile.
                com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.faceScreenOf(table, column, row,
                        context.getHorizontalDirection());
            }
            context.getItemInHand().consume(1, context.getPlayer());
            context.getPlayer().getInventory().setChanged();
            context.getPlayer().containerMenu.broadcastChanges();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
