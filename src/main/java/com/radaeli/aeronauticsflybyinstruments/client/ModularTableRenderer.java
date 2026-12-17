package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatMaterialRules;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatModularTableBlock;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPartition;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.TableConnections;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleRotation;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.function.Consumer;

public final class ModularTableRenderer implements BlockEntityRenderer<ModularTableBlockEntity> {
    // Part names of the standalone models; the variant of each module picks the file (see ModuleVariantModels).
    private static final String SWITCH_OFF = ModuleVariantModels.SWITCH_OFF;
    private static final String SWITCH_ON = ModuleVariantModels.SWITCH_ON;
    private static final String SWITCH_LEVER = ModuleVariantModels.SWITCH_LEVER;
    private static final String SWITCH_INDICATOR = ModuleVariantModels.SWITCH_INDICATOR;
    private static final String BUTTON_HOUSING = ModuleVariantModels.BUTTON_HOUSING;
    private static final String BUTTON_CAP_OFF = ModuleVariantModels.BUTTON_CAP_OFF;
    private static final String BUTTON_CAP_ON = ModuleVariantModels.BUTTON_CAP_ON;
    private static final String DIAL_HOUSING = ModuleVariantModels.DIAL_HOUSING;
    private static final String DIAL_KNOB = ModuleVariantModels.DIAL_KNOB;
    private static final String GAUGE_HOUSING = ModuleVariantModels.GAUGE_HOUSING;

    private static final double SURFACE = PanelCoordinates.SURFACE;
    private static final double CELL = 1.0 / PanelGrid.SIZE;
    private static final double GHOST_LIFT = 0.012;
    private static final float GHOST_ALPHA = 0.6f;

    private final BlockRenderDispatcher blocks;
    private final LampModuleRenderer lamps1x1 = new LampModuleRenderer(ModBlocks.LAMP_MODULE.get());
    private final LampModuleRenderer lamps2x1 = new LampModuleRenderer(ModBlocks.LAMP_MODULE_2X1.get());
    /**
     * Modules drawn through their item model ask for it with the module's variant (the item model files override on
     * the {@code aeronautics_fly_by_instruments:variant} predicate, see ModuleVariantModels).
     */
    private static ItemStack buzzerStack(String variant) {
        return ModuleVariantModels.stack(ModBlocks.BUZZER_MODULE.get(), variant, 0);
    }

    /**
     * Aural Warning Module, like the attitude indicator: the box standing on floor tables, lying down (grille facing
     * out) on wall and ceiling tables, each with its LED lit while the module speaks. Custom model data: 1 flat,
     * 2 floor, 3 flat speaking, 4 floor speaking (models/item/aural_warning_module.json).
     */
    private static ItemStack auralWarningStack(String variant, boolean floor, boolean speaking) {
        return ModuleVariantModels.stack(ModBlocks.AURAL_WARNING_MODULE.get(), variant,
                (floor ? 2 : 1) + (speaking ? 2 : 0));
    }

    /**
     * Altimeter Module and Vertical Speed Indicator, 1x1 and 2x2: the desk wedge on floor tables, the flat housing (1x1)
     * or plate (2x2) on the others; the screen is drawn over the lens. Custom model data (models/item/*.json):
     * 1 flat housing (1x1) or plate (2x2), 2 wedge, the altimeter's 3 flat/plate lit and 4 wedge lit. 0 is the item's
     * own pocket-gauge model (the inventory icon), never drawn on the table.
     */
    static ItemStack altitudeStack(String type, boolean wedge, String variant, boolean alertLit) {
        boolean altimeter = PanelCoordinates.isAltimeter(type);
        boolean lit = altimeter && alertLit;
        var item = PanelCoordinates.isAltitudeModule2x2(type)
                ? (altimeter ? ModBlocks.ALTIMETER_2X2_MODULE.get() : ModBlocks.VERTICAL_SPEED_INDICATOR_2X2_MODULE.get())
                : (altimeter ? ModBlocks.ALTIMETER_MODULE.get() : ModBlocks.VERTICAL_SPEED_INDICATOR_MODULE.get());
        return ModuleVariantModels.stack(item, variant, (wedge ? 2 : 1) + (lit ? 2 : 0));
    }

    /**
     * Turn Coordinator, 1x1 or 2x2: the desk wedge on floor tables, the flat housing (1x1) or plate (2x2) on the
     * others. Custom model data (models/item/turn_coordinator*.json): 1 flat housing / plate, 2 wedge; 0 is the item's
     * own pocket-gauge model (the inventory icon), never drawn on the table. There is no LED, so no lit states.
     */
    static ItemStack turnStack(String type, boolean wedge, String variant) {
        var item = PanelCoordinates.isTurnCoordinator2x2(type)
                ? ModBlocks.TURN_COORDINATOR_2X2_MODULE.get() : ModBlocks.TURN_COORDINATOR_MODULE.get();
        return ModuleVariantModels.stack(item, variant, wedge ? 2 : 1);
    }

    static AltitudeDisplayRenderer.Kind altitudeKind(String type) {
        return PanelCoordinates.isAltimeter(type) ? AltitudeDisplayRenderer.Kind.ALTIMETER
                : AltitudeDisplayRenderer.Kind.VSI;
    }

    private static ItemStack fmsStack(String variant) {
        return ModuleVariantModels.stack(ModBlocks.FMS_MODULE.get(), variant, 0);
    }

    /**
     * Housing model of an attitude indicator of this type: wedge on floor tables, plate on the others. The item's own
     * model is the pocket gauge, so the table asks for its models through custom model data: 2 = the wedge for tables
     * facing up, 1 = the flat plate for the others.
     */
    private static ItemStack attitudeStack(String type, boolean wedge, String variant) {
        var item = PanelCoordinates.ATTITUDE_INDICATOR_3X3.equals(type)
                ? ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get() : ModBlocks.ATTITUDE_INDICATOR_MODULE.get();
        return ModuleVariantModels.stack(item, variant, wedge ? 2 : 1);
    }
    /** As {@link #attitudeStack}: custom model data 2 is the wedge of a floor table, 1 the flat plate. */
    private static ItemStack navDisplayStack(String type, boolean wedge, String variant) {
        var item = PanelCoordinates.NAVIGATION_DISPLAY_3X3.equals(type)
                ? ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE.get() : ModBlocks.NAVIGATION_DISPLAY_MODULE.get();
        return ModuleVariantModels.stack(item, variant, wedge ? 2 : 1);
    }
    /** Per table and FMS origin cell: when the lock was first drawn, for the compass boot-in. */
    private final java.util.Map<ModularTableBlockEntity, java.util.Map<Integer, Double>> compassLocks =
            new java.util.WeakHashMap<>();

    public ModularTableRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    /**
     * Modules may run up to one table past this one, so do not cull them with the block. A tilted table also covers
     * where the tilt puts it and its holder.
     */
    @Override
    public AABB getRenderBoundingBox(ModularTableBlockEntity table) {
        var box = new AABB(table.getBlockPos()).inflate(1);
        var state = table.getBlockState();
        boolean tilted = state.getValue(ModularTableBaseBlock.TILTED);
        var frame = tilted ? table.tiltState().target(state.getValue(ModularTableBaseBlock.FACING), table.getBlockPos())
                : null;
        if (tilted) {
            var cell = new AABB(table.getBlockPos());
            for (int corner = 0; corner < 8; corner++) {
                var point = frame.apply(new Vec3((corner & 1) == 0 ? cell.minX : cell.maxX,
                        (corner & 2) == 0 ? cell.minY : cell.maxY, (corner & 4) == 0 ? cell.minZ : cell.maxZ));
                box = box.minmax(new AABB(point, point).inflate(1));
            }
        }
        return withEicasScreens(table, box, state.getValue(ModularTableBaseBlock.FACING), frame);
    }

    /**
     * The screens this table masters draw as far as their rectangle goes, up to two tables past it (plan §6.4): their
     * corners, on the panel surface and the carcass top, turned by the tilt like the table's own.
     */
    private static AABB withEicasScreens(ModularTableBlockEntity table, AABB box, Direction facing, PanelTiltFrame frame) {
        if (table.getLevel() == null
                || table.grid().modules().stream().noneMatch(module -> PanelCoordinates.isEicasTile(module.type()))) {
            return box;
        }
        var origin = Vec3.atLowerCornerOf(table.getBlockPos());
        for (var screen : EicasPanel.mastered(TablePanel.of(table), table)) {
            double x0 = screen.master().column() * CELL, x1 = (screen.master().column() + screen.width()) * CELL;
            double z0 = screen.master().row() * CELL, z1 = (screen.master().row() + screen.height()) * CELL;
            for (int corner = 0; corner < 8; corner++) {
                var panelPoint = new Vec3((corner & 1) == 0 ? x0 : x1, (corner & 2) == 0 ? 0 : SURFACE + 2.0 / 16,
                        (corner & 4) == 0 ? z0 : z1);
                var point = origin.add(PanelCoordinates.fromPanel(facing, panelPoint));
                if (frame != null) point = frame.apply(point);
                box = box.minmax(new AABB(point, point).inflate(0.25));
            }
        }
        return box;
    }

    /** Set while the tilt screen draws its preview: the frame to draw the table in, body and holder included. */
    private static PanelTiltFrame previewFrame;

    /** Draws {@code table} as the tilt screen shows it: body, modules and the ball joint of its holder in {@code frame}. */
    void renderPreview(ModularTableBlockEntity table, PanelTiltFrame frame, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        previewFrame = frame;
        try {
            render(table, partialTick, poses, buffers, light, overlay);
        } finally {
            previewFrame = null;
        }
    }

    @Override
    public void render(ModularTableBlockEntity table, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var state = table.getBlockState();
        var facing = state.getValue(ModularTableBaseBlock.FACING);
        PanelTiltFrame frame = previewFrame;
        if (frame == null && state.getValue(ModularTableBaseBlock.TILTED) && table.getLevel() != null) {
            frame = table.tiltState().frame(facing, table.getBlockPos(), table.getLevel().getGameTime() + partialTick);
        }
        if (frame != null) {
            poses.pushPose();
            poses.mulPose(frame.local(table.getBlockPos()));
            renderBody(table, state, poses, buffers, light, overlay);
            TiltPicking.outline(table, poses, buffers);
        }
        poses.pushPose();
        orient(poses, facing);
        for (var module : table.grid().modules()) {
            if (ModularTableBlockEntity.isLampModule(module)) {
                renderLamp(table, module, facing, poses, buffers, light, overlay);
            } else if (module.type().equals("buzzer")) {
                renderBuzzer(table, module, facing, poses, buffers, light, overlay);
            } else if (module.type().equals(ModularTableBlockEntity.AURAL_WARNING)) {
                renderItemModule(table, module, facing, auralWarningStack(module.variant(), facing == Direction.UP,
                        CalloutAudio.isSpeaking(table.getBlockPos(), module.column(), module.row())), poses, buffers,
                        light, overlay);
            } else if (module.type().equals("fms")) {
                renderFms(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isAttitudeIndicator(module.type())) {
                renderAttitudeIndicator(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isNavDisplay(module.type())) {
                renderNavDisplay(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isAltitudeModule(module.type())) {
                renderAltitudeInstrument(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isTurnCoordinator(module.type())) {
                renderTurnCoordinator(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isEicasTile(module.type())) {
                renderEicasTile(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelInputData.SWITCH.equals(module.type())) {
                renderSwitch(table, module, facing, poses, buffers, light, overlay);
            } else if (PanelInputData.BUTTON.equals(module.type())) {
                renderButton(table, module, facing, poses, buffers, light, overlay);
            } else if (PanelInputData.DIAL.equals(module.type())) {
                renderDial(table, module, facing, poses, buffers, light, overlay);
            } else if (module.type().equals(ModularTableBlockEntity.GAUGE)) {
                renderGauge(table, module, facing, poses, buffers, light, overlay);
            } else {
                // Keep a fallback for future module types without authored renderers.
                var lampState = Blocks.REDSTONE_LAMP.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, table.isModuleActive(module));
                cube(poses, buffers, lampState,
                        module.column() * CELL + 0.06, SURFACE, module.row() * CELL + 0.06,
                        module.width() * CELL - 0.12, 2.0 / 16, module.height() * CELL - 0.12, light, overlay);
            }
        }

        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var held = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.heldModule(player).orElse(null);
        boolean removing = player != null && ModularTableBaseBlock.isCreateWrench(player.getMainHandItem());
        // Every table of the hovered panel draws its share of the grid; the hovered one adds the outline.
        if (minecraft.screen == null && (held != null || removing) && minecraft.hitResult instanceof BlockHitResult hit
                && table.getLevel() != null
                && table.getLevel().getBlockEntity(hit.getBlockPos()) instanceof ModularTableBlockEntity hovered
                && (hovered == table || TablePanel.of(hovered) == TablePanel.of(table))
                && (hit.getDirection() == facing || removing && com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction
                .target(hovered, hit.getDirection(), hit.getLocation()).module() != null)) {
            for (int i = 0; i <= PanelGrid.SIZE; i++) {
                double line = Math.min(1 - 0.012, Math.max(0, i * CELL - 0.006));
                cube(poses, buffers, Blocks.GRAY_CONCRETE.defaultBlockState(),
                        line, SURFACE + 0.001, 0, 0.012, 0.004, 1, light, overlay);
                cube(poses, buffers, Blocks.GRAY_CONCRETE.defaultBlockState(),
                        0, SURFACE + 0.001, line, 1, 0.004, 0.012, light, overlay);
            }
            var target = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.target(table,
                    hit.getDirection(), hit.getLocation());
            int column = target.column();
            int row = target.row();
            if (hovered == table && column >= 0 && row >= 0) {
                int width = held == null ? 1 : held.width();
                int height = held == null ? 1 : held.height();
                int outlineColumn = column;
                int outlineRow = row;
                boolean valid = false;
                if (removing) {
                    var module = TablePanel.localAt(table, column, row);
                    if (module.isPresent()) {
                        var installed = module.get();
                        outlineColumn = installed.column();
                        outlineRow = installed.row();
                        width = installed.module().width();
                        height = installed.module().height();
                        valid = true;
                    }
                } else {
                    valid = TablePanel.canFit(table, column, row, width, height);
                }
                if (held != null || valid) {
                    var color = (valid ? Blocks.LIME_CONCRETE : Blocks.RED_CONCRETE).defaultBlockState();
                    outline(poses, buffers, color, outlineColumn, outlineRow, width, height, light, overlay);
                }
                if (held != null) {
                    // The module as a click would mount it here: same footprint, rotation and view. The view is
                    // asked the way the click asks it: on a Sable contraption the context answers in the
                    // contraption's own frame, which player.getDirection() (world frame) does not.
                    var view = new UseOnContext(player, InteractionHand.MAIN_HAND, hit).getHorizontalDirection();
                    // The held stack decides the variant the preview shows, as it decides the one a click installs.
                    var heldVariant = com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks.read(
                            player.getMainHandItem(), held.type());
                    var preview = new PanelGrid.Module(held.type(), column, row, width, height, "test", 0.5, "test",
                            "gpws.any", 2, 100, view, held.rotation(), heldVariant);
                    renderGhost(preview, facing, valid, poses, buffers, overlay);
                }
            }
        }
        highlightCopycatPart(table, facing, poses, buffers, light, overlay);
        poses.popPose();
        if (frame != null) {
            poses.popPose();
            renderJoint(table, frame, facing, poses, buffers, light, overlay);
        }
    }

    /** The table's own block model, drawn here while the block is in the tilted state (its chunk model is off). */
    private void renderBody(ModularTableBlockEntity table, BlockState state, PoseStack poses, MultiBufferSource buffers,
                            int light, int overlay) {
        var resting = state.setValue(ModularTableBaseBlock.TILTED, false);
        var model = blocks.getBlockModel(resting);
        var level = table.getLevel();
        var data = level == null ? table.getModelData()
                : model.getModelData(level, table.getBlockPos(), resting, table.getModelData());
        var random = RandomSource.create(42);
        for (var renderType : model.getRenderTypes(resting, random, data)) {
            blocks.getModelRenderer().renderModel(poses.last(),
                    buffers.getBuffer(net.neoforged.neoforge.client.RenderTypeHelper.getEntityRenderType(renderType, false)),
                    resting, model, 1f, 1f, 1f, light, overlay, data, renderType);
        }
    }

    /**
     * The ball joint of the holder carrying this table: the socket cup (collar) and flange turn with the panel about the
     * ball's centre, the ball rides the rod's end, the sleeve and the telescopic rod reach from the foot to the ball.
     */
    private void renderJoint(ModularTableBlockEntity table, PanelTiltFrame frame, Direction facing, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        var tablePos = table.getBlockPos();
        var holder = ModularTableBaseBlock.support(table.getBlockState(), tablePos);
        if (!frame.holders().contains(holder)) return;
        var offset = Vec3.atLowerCornerOf(holder.subtract(tablePos));
        var base = Vec3.atLowerCornerOf(holder);
        var models = Minecraft.getInstance().getModelManager();
        var buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());

        poses.pushPose();
        poses.mulPose(frame.local(tablePos));
        poses.translate(offset.x, offset.y, offset.z);
        orient(poses, facing);
        blocks.getModelRenderer().renderModel(poses.last(), buffer, null, models.getModel(TableHolderModels.HEAD),
                1f, 1f, 1f, light, overlay);
        poses.popPose();

        var ballRest = frame.ballRest(holder).subtract(base);
        var ball = frame.ball(holder).subtract(base);
        var rod = frame.rod(holder);
        var normal = PanelTiltFrame.normal(facing);
        var lean = new org.joml.Quaternionf().rotationTo((float) normal.x, (float) normal.y, (float) normal.z,
                (float) rod.x, (float) rod.y, (float) rod.z);

        // The ball sits on the rod's end: it follows the panel's ball point and leans with the rod. The cup turns
        // about the same centre, its rim there, so the two always overlap.
        poses.pushPose();
        poses.translate(offset.x + ball.x, offset.y + ball.y, offset.z + ball.z);
        poses.mulPose(lean);
        poses.translate(-ballRest.x, -ballRest.y, -ballRest.z);
        orient(poses, facing);
        blocks.getModelRenderer().renderModel(poses.last(), buffer, null, models.getModel(TableHolderModels.BALL),
                1f, 1f, 1f, light, overlay);
        poses.popPose();

        var foot = frame.footTop(holder).subtract(base);
        poses.pushPose();
        poses.translate(offset.x + foot.x, offset.y + foot.y, offset.z + foot.z);
        poses.mulPose(lean);
        poses.translate(-foot.x, -foot.y, -foot.z);
        orient(poses, facing);
        blocks.getModelRenderer().renderModel(poses.last(), buffer, null, models.getModel(TableHolderModels.SLEEVE),
                1f, 1f, 1f, light, overlay);
        poses.popPose();

        poses.pushPose();
        poses.translate(offset.x + ball.x, offset.y + ball.y, offset.z + ball.z);
        poses.mulPose(lean);
        poses.translate(-ballRest.x, -ballRest.y, -ballRest.z);
        orient(poses, facing);
        blocks.getModelRenderer().renderModel(poses.last(), buffer, null, models.getModel(TableHolderModels.ROD),
                1f, 1f, 1f, light, overlay);
        poses.popPose();
    }

    /**
     * Holding a block that would dress the aimed part of a Copycat Modular Table (or the wrench, over a dressed part),
     * outlines the part: its regions of the front face, so the player sees whether rim or top will take the click.
     * Nothing over a module: its click belongs to the module.
     */
    private void highlightCopycatPart(ModularTableBlockEntity table, Direction facing, PoseStack poses,
                                      MultiBufferSource buffers, int light, int overlay) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = table.getLevel();
        if (player == null || level == null || minecraft.screen != null
                || !(table.getBlockState().getBlock() instanceof CopycatModularTableBlock)
                || !(minecraft.hitResult instanceof BlockHitResult hit) || level.getBlockEntity(hit.getBlockPos()) != table) return;
        var held = player.getMainHandItem();
        boolean wrench = ModularTableBaseBlock.isCreateWrench(held);
        if (!wrench && !CopycatMaterialRules.accepts(level, table.getBlockPos(), held)) return;
        if (com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.target(table, hit.getDirection(), hit.getLocation())
                .module() != null) return;
        var part = CopycatModularTableBlock.zone(table, hit);
        if (wrench && table.copycat().material(part) == null) return;
        var color = (wrench ? Blocks.RED_CONCRETE : Blocks.LIME_CONCRETE).defaultBlockState();
        int mask = TableConnections.mask(level, table.getBlockPos(), table.getBlockState());
        for (var region : CopycatPartition.front(CopycatPartition.panelJoined(facing, mask))) {
            if (region.part() != part) continue;
            double x0 = region.u0() / 16.0 + 0.004, z0 = region.v0() / 16.0 + 0.004;
            double x1 = region.u1() / 16.0 - 0.004, z1 = region.v1() / 16.0 - 0.004;
            double y = SURFACE + 0.004, width = 0.008;
            cube(poses, buffers, color, x0, y, z0, x1 - x0, 0.003, width, light, overlay);
            cube(poses, buffers, color, x0, y, z1 - width, x1 - x0, 0.003, width, light, overlay);
            cube(poses, buffers, color, x0, y, z0, width, 0.003, z1 - z0, light, overlay);
            cube(poses, buffers, color, x1 - width, y, z0, width, 0.003, z1 - z0, light, overlay);
        }
    }

    /** Moves to a module's footprint centre on the table and turns it; models are authored unturned. */
    private static void mount(PoseStack poses, PanelGrid.Module module, Direction facing) {
        var offset = PanelCoordinates.modelOffset(module);
        poses.translate(offset.x, offset.y, offset.z);
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees((float) PanelCoordinates.moduleTurn(facing, module)));
        poses.translate(-0.5, 0, -0.5);
    }

    /** Rows an FMS covers before its rotation: 3, or 2 for the old 2 x 2 saves squashed into place. */
    private static int fmsDepth(PanelGrid.Module module) {
        return ModuleRotation.sideways(module.rotation()) ? module.width() : module.height();
    }

    private static void fitFms(PoseStack poses, PanelGrid.Module module) {
        // Old occupied 2x2 saves retain their footprint; fit the visual inside it.
        if (fmsDepth(module) == 3) return;
        poses.translate(0.5, 0, 0.5);
        poses.scale(1, 1, fmsDepth(module) / 3.0f);
        poses.translate(-0.5, 0, -0.5);
    }

    static void tiltLever(PoseStack poses, boolean on) {
        poses.translate(0.5, 2.0 / 16.0, 0.5);
        poses.mulPose(Axis.XP.rotationDegrees(on ? -28f : 28f));
        poses.translate(-0.5, -2.0 / 16.0, -0.5);
    }

    private static void turnKnob(PoseStack poses, PanelInputData data) {
        turnKnob(poses, data.dialValue() / (float) Math.max(1, data.effectiveDialSteps()));
    }

    /** Turns the knob to a position along its 270 degree travel, 0 at the minimum and 1 at the maximum. */
    static void turnKnob(PoseStack poses, float fraction) {
        float angle = -135f + 270f * fraction;
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(-angle));
        poses.translate(-0.5, 0, -0.5);
    }

    private void renderLamp(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing, PoseStack poses,
                            MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        var renderer = module.type().equals("lamp_2x1") ? lamps2x1 : lamps1x1;
        renderer.render(module.variant(), table.lampRenderIntensity(module), table.lampColor(module), table.getLevel(),
                poses, buffers, light, overlay);
        poses.popPose();
    }

    private void renderBuzzer(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        // Render raw model quads: item display transforms must not shift mounted modules.
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = buzzerStack(module.variant());
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses,
                buffers.getBuffer(Sheets.cutoutBlockSheet()));
        poses.popPose();
    }

    /** A 1x1 module drawn from its item model (raw quads: item display transforms must not shift it). */
    private void renderItemModule(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                                  ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses, buffers.getBuffer(Sheets.cutoutBlockSheet()));
        poses.popPose();
    }

    private void renderFms(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                           Direction facing, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        fitFms(poses, module);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = fmsStack(module.variant());
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses,
                buffers.getBuffer(Sheets.solidBlockSheet()));
        poses.popPose();
        renderFmsCompass(table, module, partialTick, poses, buffers);
    }

    /**
     * The attitude indicator: the housing (wedge on floor tables, plate otherwise) and a display drawn from the
     * feed the server sends for this module ({@link AttitudeDisplayClient}); the ATT flag without one.
     */
    private void renderAttitudeIndicator(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                         Direction facing, PoseStack poses, MultiBufferSource buffers, int light,
                                         int overlay) {
        boolean wedge = facing == Direction.UP;
        poses.pushPose();
        // Housing and display turn together about the footprint centre (see PanelCoordinates.moduleTurn).
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = attitudeStack(module.type(), wedge, module.variant());
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses, buffers.getBuffer(Sheets.solidBlockSheet()));
        // The pilot may hold the palette on day or night; auto follows the sky (synced with the table's data).
        var mode = table.attitudeIndicatorAt(module.column(), module.row())
                .map(com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData::displayMode)
                .orElse(com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.DisplayMode.AUTO);
        AttitudeDisplayRenderer.render(poses, buffers, AttitudeDisplayRenderer.Lens.of(module.type()), wedge,
                AttitudeDisplayClient.state(table.getLevel(), table.getBlockPos(), module.column(), module.row()),
                mode.night(AttitudeDisplayRenderer.night(table.getLevel(), partialTick)));
        poses.popPose();
    }

    /**
     * The navigation display: the housing of the attitude indicator's twin and a display drawn from the feed the
     * server sends for this module ({@link NavDisplayClient}); the red HDG flag without one.
     */
    private void renderNavDisplay(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                  Direction facing, PoseStack poses, MultiBufferSource buffers, int light,
                                  int overlay) {
        boolean wedge = facing == Direction.UP;
        poses.pushPose();
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = navDisplayStack(module.type(), wedge, module.variant());
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses, buffers.getBuffer(Sheets.solidBlockSheet()));
        var mode = table.navDisplayAt(module.column(), module.row())
                .map(com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData::displayMode)
                .orElse(com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.DisplayMode.AUTO);
        NavDisplayRenderer.render(poses, buffers, NavDisplayRenderer.Lens.of(module.type()), wedge,
                NavDisplayClient.state(table.getBlockPos(), module.column(), module.row()),
                mode.night(NavDisplayRenderer.night(table.getLevel(), partialTick)));
        poses.popPose();
    }

    /**
     * Altimeter Module or Vertical Speed Indicator (1x1 or 2x2): the housing (desk wedge on floor tables, LED lit with
     * the alert) and its screen.
     */
    private void renderAltitudeInstrument(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                          Direction facing, PoseStack poses, MultiBufferSource buffers, int light,
                                          int overlay) {
        var state = AltitudeDisplayClient.state(table.getBlockPos(), module.column(), module.row());
        boolean alertLit = state.alertLit(System.currentTimeMillis());
        boolean wedge = facing == Direction.UP;
        poses.pushPose();
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = altitudeStack(module.type(), wedge, module.variant(), alertLit);
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses, buffers.getBuffer(Sheets.solidBlockSheet()));
        var mode = table.altitudeModuleAt(module.column(), module.row())
                .map(com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData::displayMode)
                .orElse(com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.DisplayMode.AUTO);
        AltitudeDisplayRenderer.render(poses, buffers, altitudeKind(module.type()),
                AltitudeDisplayRenderer.Lens.of(module.type(), wedge), state,
                mode.night(AltitudeDisplayRenderer.night(table.getLevel(), partialTick)), alertLit);
        poses.popPose();
    }

    /** Turn Coordinator (1x1 or 2x2): the housing (desk wedge on floor tables) and its screen. */
    /**
     * An EICAS tile: only the master of a fused screen draws, the carcass and the display of the whole rectangle
     * (docs/eicas-plan.md §6.3); the other tiles of the screen draw nothing. No {@code mount}: the screen lays itself
     * on the cell rectangle and turns only its display.
     */
    private void renderEicasTile(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                 Direction facing, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var screen = EicasPanel.masteredAt(TablePanel.of(table), table, module.column(), module.row()).orElse(null);
        if (screen == null) return;
        var view = EicasClient.view(table.getBlockPos(), module.column(), module.row());
        var mode = view == null ? com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.DisplayMode.AUTO
                : view.layout().mode();
        EicasScreenRenderer.render(table.getLevel(), poses, buffers, light, overlay, module.column(), module.row(),
                screen.width(), screen.height(), module.variant(), EicasScreenRenderer.quarterTurns(facing, module),
                ModuleVariantModels.stack(ModBlocks.EICAS_SCREEN_TILE_MODULE.get(), module.variant(), 1), view, mode,
                partialTick);
    }

    private void renderTurnCoordinator(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                       Direction facing, PoseStack poses, MultiBufferSource buffers, int light,
                                       int overlay) {
        var state = TurnCoordinatorDisplayClient.state(table.getBlockPos(), module.column(), module.row());
        boolean wedge = facing == Direction.UP;
        poses.pushPose();
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var stack = turnStack(module.type(), wedge, module.variant());
        var model = items.getModel(stack, table.getLevel(), null, 0);
        items.renderModelLists(model, stack, light, overlay, poses, buffers.getBuffer(Sheets.solidBlockSheet()));
        var mode = table.turnCoordinatorAt(module.column(), module.row())
                .map(com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData::displayMode)
                .orElse(com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.DisplayMode.AUTO);
        TurnCoordinatorDisplayRenderer.render(poses, buffers,
                TurnCoordinatorDisplayRenderer.Lens.of(PanelCoordinates.isTurnCoordinator2x2(module.type()), wedge),
                state, mode.night(TurnCoordinatorDisplayRenderer.night(table.getLevel(), partialTick)));
        poses.popPose();
    }

    private void renderSwitch(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        poses.pushPose();
        mount(poses, module, facing);
        String variant = module.variant();
        renderStandalone(variant, data.switchOn() ? SWITCH_ON : SWITCH_OFF, poses, buffers, light, overlay);
        if (data.switchOn()) {
            poses.pushPose();
            // The glow sits on both the north and south lips (z 6 and z 10): stretch it 0.002 outwards on Z
            // around the module centre, and lift it 0.002, so both copies float just off the housing faces.
            poses.translate(0.5f, 0.002f, 0.5f);
            poses.scale(1, 1, 1 + 0.002f / (2 / 16f));
            poses.translate(-0.5f, 0, -0.5f);
            renderEmissive(variant, SWITCH_INDICATOR, poses, buffers, overlay);
            poses.popPose();
        }
        poses.pushPose();
        tiltLever(poses, data.switchOn());
        renderStandalone(variant, SWITCH_LEVER, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    private void renderButton(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        boolean pressed = table.isButtonPressed(module);
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(module.variant(), BUTTON_HOUSING, poses, buffers, light, overlay);
        poses.pushPose();
        if (pressed) poses.translate(0, -1.0 / 16.0, 0);
        renderStandalone(module.variant(), pressed ? BUTTON_CAP_ON : BUTTON_CAP_OFF, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    private void renderDial(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(module.variant(), DIAL_HOUSING, poses, buffers, light, overlay);
        poses.pushPose();
        turnKnob(poses, data);
        renderStandalone(module.variant(), DIAL_KNOB, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    /** Gauge Module: the housing model and the fill bar the server last sent for it. */
    private void renderGauge(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                             PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(module.variant(), GAUGE_HOUSING, poses, buffers, light, overlay);
        GaugeModuleRenderer.render(poses, buffers, table.gaugeDisplayAt(module.column(), module.row()),
                module.variant());
        poses.popPose();
    }

    // --- Placement preview -----------------------------------------------------------------

    /** The held module drawn translucent over the table, tinted by whether it fits. */
    private void renderGhost(PanelGrid.Module module, Direction facing, boolean valid, PoseStack poses,
                             MultiBufferSource buffers, int overlay) {
        var ghost = new Ghost(poses, buffers.getBuffer(Sheets.translucentCullBlockSheet()),
                valid ? 0.55f : 1.0f, valid ? 1.0f : 0.35f, valid ? 0.55f : 0.35f, overlay);
        poses.pushPose();
        // Clear of the grid lines and, when it does not fit, of the module already there.
        poses.translate(0, GHOST_LIFT, 0);
        mount(poses, module, facing);
        String variant = module.variant();
        switch (module.type()) {
            case "lamp" -> ghost.item(ModuleVariantModels.stack(ModBlocks.LAMP_MODULE.get(), variant, 0));
            case "lamp_2x1" -> ghost.item(ModuleVariantModels.stack(ModBlocks.LAMP_MODULE_2X1.get(), variant, 0));
            case "buzzer" -> ghost.item(buzzerStack(variant));
            case ModularTableBlockEntity.AURAL_WARNING -> ghost.item(auralWarningStack(variant, facing == Direction.UP, false));
            case "fms" -> {
                fitFms(poses, module);
                ghost.item(fmsStack(variant));
            }
            case PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.ATTITUDE_INDICATOR_3X3 -> {
                boolean wedge = facing == Direction.UP;
                ghost.item(attitudeStack(module.type(), wedge, variant));
                // The flat plate looks the same any way up: its screen shows which way it is turned.
                AttitudeDisplayRenderer.render(poses, buffers, AttitudeDisplayRenderer.Lens.of(module.type()), wedge,
                        AttitudeDisplayFeed.NO_DATA, 0);
            }
            case PanelCoordinates.NAVIGATION_DISPLAY, PanelCoordinates.NAVIGATION_DISPLAY_3X3 -> {
                boolean wedge = facing == Direction.UP;
                ghost.item(navDisplayStack(module.type(), wedge, variant));
                NavDisplayRenderer.render(poses, buffers, NavDisplayRenderer.Lens.of(module.type()), wedge,
                        NavDisplayState.NO_DATA, 0);
            }
            case PanelCoordinates.ALTIMETER, PanelCoordinates.VERTICAL_SPEED_INDICATOR,
                    PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2 -> {
                boolean wedge = facing == Direction.UP;
                ghost.item(altitudeStack(module.type(), wedge, variant, false));
                // The flat housings look the same any way up: the screen shows which way the instrument is turned.
                AltitudeDisplayRenderer.render(poses, buffers, altitudeKind(module.type()),
                        AltitudeDisplayRenderer.Lens.of(module.type(), wedge), AltitudeDisplayState.NO_DATA, 0, false);
            }
            case PanelCoordinates.TURN_COORDINATOR, PanelCoordinates.TURN_COORDINATOR_2X2 -> {
                boolean wedge = facing == Direction.UP;
                ghost.item(turnStack(module.type(), wedge, variant));
                TurnCoordinatorDisplayRenderer.render(poses, buffers,
                        TurnCoordinatorDisplayRenderer.Lens.of(PanelCoordinates.isTurnCoordinator2x2(module.type()), wedge),
                        TurnCoordinatorDisplayState.NO_DATA, 0);
            }
            case PanelInputData.SWITCH -> {
                ghost.standalone(variant, SWITCH_OFF);
                poses.pushPose();
                tiltLever(poses, false);
                ghost.standalone(variant, SWITCH_LEVER);
                poses.popPose();
            }
            case PanelInputData.BUTTON -> {
                ghost.standalone(variant, BUTTON_HOUSING);
                ghost.standalone(variant, BUTTON_CAP_OFF);
            }
            case ModularTableBlockEntity.GAUGE -> ghost.standalone(variant, GAUGE_HOUSING);
            case PanelInputData.DIAL -> {
                ghost.standalone(variant, DIAL_HOUSING);
                poses.pushPose();
                turnKnob(poses, new PanelInputData());
                ghost.standalone(variant, DIAL_KNOB);
                poses.popPose();
            }
            default -> { }
        }
        poses.popPose();
    }

    private record Ghost(PoseStack poses, VertexConsumer out, float red, float green, float blue, int overlay) {
        void item(ItemStack stack) {
            var minecraft = Minecraft.getInstance();
            model(minecraft.getItemRenderer().getModel(stack, minecraft.level, null, 0));
        }

        void standalone(String variant, String part) {
            model(Minecraft.getInstance().getModelManager().getModel(ModuleVariantModels.model(variant, part)));
        }

        private void model(BakedModel model) {
            // Full bright, so the preview reads on an unlit panel too.
            forEachQuad(model, quad -> out.putBulkData(poses.last(), quad, red, green, blue, GHOST_ALPHA,
                    LightTexture.FULL_BRIGHT, overlay));
        }
    }

    static void forEachQuad(BakedModel model, Consumer<BakedQuad> action) {
        var random = RandomSource.create(42);
        for (var direction : Direction.values()) {
            random.setSeed(42);
            model.getQuads(null, direction, random, ModelData.EMPTY, null).forEach(action);
        }
        random.setSeed(42);
        model.getQuads(null, null, random, ModelData.EMPTY, null).forEach(action);
    }

    private void renderStandalone(String variant, String part, PoseStack poses, MultiBufferSource buffers,
                                  int light, int overlay) {
        var model = Minecraft.getInstance().getModelManager().getModel(ModuleVariantModels.model(variant, part));
        blocks.getModelRenderer().renderModel(poses.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, model, 1f, 1f, 1f, light, overlay);
    }

    private void renderEmissive(String variant, String part, PoseStack poses, MultiBufferSource buffers, int overlay) {
        var model = Minecraft.getInstance().getModelManager().getModel(ModuleVariantModels.model(variant, part));
        var emissive = buffers.getBuffer(LampRenderTypes.EMISSIVE);
        forEachQuad(model, quad -> emissive.putBulkData(poses.last(), quad, 1.0f, 1.0f, 1.0f, 1.0f,
                LightTexture.FULL_BRIGHT, overlay));
    }

    /** Compass rose on the lens while a waypoint is locked (FmsCompass). */
    private void renderFmsCompass(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                                  PoseStack poses, MultiBufferSource buffers) {
        var cells = compassLocks.computeIfAbsent(table, ignored -> new java.util.HashMap<>());
        int cell = module.row() * PanelGrid.SIZE + module.column();
        var level = table.getLevel();
        var waypoint = level == null ? null : table.fmsTarget(module.column(), module.row());
        if (waypoint == null) {
            cells.remove(cell);
            return;
        }
        double seconds = (level.getGameTime() + partialTick) / 20.0;
        double lockedAt = cells.computeIfAbsent(cell, ignored -> seconds);

        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        var pose = FmsPanelPose.of(table, module, partialTick);
        double bearing = waypoint.dimension().equals(level.dimension().location().toString())
                ? FmsCompass.bearing(pose.position().x, pose.position().z, waypoint.x(), waypoint.z()) : Double.NaN;

        poses.pushPose();
        mount(poses, module, facing);
        FmsCompassRenderer.render(poses, buffers, fmsDepth(module) / 3.0f, pose.heading(), bearing,
                FmsCompass.intro(seconds - lockedAt));
        poses.popPose();
    }

    private void outline(PoseStack poses, MultiBufferSource buffers, BlockState color,
                        int column, int row, int width, int height, int light, int overlay) {
        // Not clipped: a footprint may run on over the joined tables.
        double x = column * CELL + 0.012;
        double z = row * CELL + 0.012;
        double w = width * CELL - 0.024;
        double d = height * CELL - 0.024;
        cube(poses, buffers, color, x, SURFACE + 0.005, z, w, 0.006, 0.016, light, overlay);
        cube(poses, buffers, color, x, SURFACE + 0.005, z + d - 0.016, w, 0.006, 0.016, light, overlay);
        cube(poses, buffers, color, x, SURFACE + 0.005, z, 0.016, 0.006, d, light, overlay);
        cube(poses, buffers, color, x + w - 0.016, SURFACE + 0.005, z, 0.016, 0.006, d, light, overlay);
    }

    private void cube(PoseStack poses, MultiBufferSource buffers, BlockState state,
                      double x, double y, double z, double width, double height, double depth, int light, int overlay) {
        poses.pushPose();
        poses.translate(x, y, z);
        poses.scale((float) width, (float) height, (float) depth);
        blocks.renderSingleBlock(state, poses, buffers, light, overlay);
        poses.popPose();
    }

    private static void orient(PoseStack poses, Direction facing) {
        poses.translate(0.5, 0.5, 0.5);
        switch (facing) {
            case UP -> { }
            case DOWN -> poses.mulPose(Axis.XP.rotationDegrees(180));
            case NORTH -> poses.mulPose(Axis.XP.rotationDegrees(-90));
            case SOUTH -> {
                poses.mulPose(Axis.YP.rotationDegrees(180));
                poses.mulPose(Axis.XP.rotationDegrees(-90));
            }
            case WEST -> {
                poses.mulPose(Axis.YP.rotationDegrees(90));
                poses.mulPose(Axis.XP.rotationDegrees(-90));
            }
            case EAST -> {
                poses.mulPose(Axis.YP.rotationDegrees(-90));
                poses.mulPose(Axis.XP.rotationDegrees(-90));
            }
        }
        poses.translate(-0.5, -0.5, -0.5);
    }
}
