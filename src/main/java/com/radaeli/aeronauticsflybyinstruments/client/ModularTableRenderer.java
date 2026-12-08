package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleRotation;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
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

import java.util.List;
import java.util.function.Consumer;

public final class ModularTableRenderer implements BlockEntityRenderer<ModularTableBlockEntity> {
    public static final ModelResourceLocation SWITCH_OFF = standalone("switch_module_1x1_off");
    public static final ModelResourceLocation SWITCH_ON = standalone("switch_module_1x1_on");
    public static final ModelResourceLocation SWITCH_LEVER = standalone("switch_module_1x1_lever");
    public static final ModelResourceLocation SWITCH_INDICATOR = standalone("switch_module_1x1_indicator");
    public static final ModelResourceLocation BUTTON_HOUSING = standalone("button_module_1x1_housing");
    public static final ModelResourceLocation BUTTON_CAP_OFF = standalone("button_module_1x1_cap_off");
    public static final ModelResourceLocation BUTTON_CAP_ON = standalone("button_module_1x1_cap_on");
    public static final ModelResourceLocation DIAL_HOUSING = standalone("dial_module_1x1_housing");
    public static final ModelResourceLocation DIAL_KNOB = standalone("dial_module_1x1_knob");
    public static final ModelResourceLocation GAUGE_HOUSING = standalone("gauge_module_2x1");

    private static final double SURFACE = PanelCoordinates.SURFACE;
    private static final double CELL = 1.0 / PanelGrid.SIZE;
    private static final double GHOST_LIFT = 0.012;
    private static final float GHOST_ALPHA = 0.6f;

    private static ModelResourceLocation standalone(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "block/" + name));
    }
    private final BlockRenderDispatcher blocks;
    private final LampModuleRenderer lamps1x1 = new LampModuleRenderer(ModBlocks.LAMP_MODULE.get());
    private final LampModuleRenderer lamps2x1 = new LampModuleRenderer(ModBlocks.LAMP_MODULE_2X1.get());
    private final ItemStack buzzerStack = new ItemStack(ModBlocks.BUZZER_MODULE.get());
    private final ItemStack fmsStack = new ItemStack(ModBlocks.FMS_MODULE.get());
    /**
     * Attitude indicator: the item's own model is the pocket gauge, so the table asks for its models through custom
     * model data: 2 = the wedge for tables facing up, 1 = the flat plate for the others.
     */
    private final ItemStack attitudeWedgeStack = new ItemStack(ModBlocks.ATTITUDE_INDICATOR_MODULE.get());
    private final ItemStack attitudePlateStack = new ItemStack(ModBlocks.ATTITUDE_INDICATOR_MODULE.get());
    /** The 3x3 attitude indicator asks its own item the same way. */
    private final ItemStack attitudeWedge3x3Stack = new ItemStack(ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get());
    private final ItemStack attitudePlate3x3Stack = new ItemStack(ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get());
    {
        for (var stack : List.of(attitudeWedgeStack, attitudeWedge3x3Stack)) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                    new net.minecraft.world.item.component.CustomModelData(2));
        }
        for (var stack : List.of(attitudePlateStack, attitudePlate3x3Stack)) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                    new net.minecraft.world.item.component.CustomModelData(1));
        }
    }

    /** Housing model of an attitude indicator of this type: wedge on floor tables, plate on the others. */
    private ItemStack attitudeStack(String type, boolean wedge) {
        boolean large = PanelCoordinates.ATTITUDE_INDICATOR_3X3.equals(type);
        return wedge ? (large ? attitudeWedge3x3Stack : attitudeWedgeStack)
                : (large ? attitudePlate3x3Stack : attitudePlateStack);
    }
    /** Per table and FMS origin cell: when the lock was first drawn, for the compass boot-in. */
    private final java.util.Map<ModularTableBlockEntity, java.util.Map<Integer, Double>> compassLocks =
            new java.util.WeakHashMap<>();

    public ModularTableRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    /** Modules may run up to one table past this one, so do not cull them with the block. */
    @Override
    public AABB getRenderBoundingBox(ModularTableBlockEntity table) {
        return new AABB(table.getBlockPos()).inflate(1);
    }

    @Override
    public void render(ModularTableBlockEntity table, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        poses.pushPose();
        orient(poses, facing);
        for (var module : table.grid().modules()) {
            if (ModularTableBlockEntity.isLampModule(module)) {
                renderLamp(table, module, facing, poses, buffers, light, overlay);
            } else if (module.type().equals("buzzer")) {
                renderBuzzer(table, module, facing, poses, buffers, light, overlay);
            } else if (module.type().equals("fms")) {
                renderFms(table, module, partialTick, facing, poses, buffers, light, overlay);
            } else if (PanelCoordinates.isAttitudeIndicator(module.type())) {
                renderAttitudeIndicator(table, module, partialTick, facing, poses, buffers, light, overlay);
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
                    var preview = new PanelGrid.Module(held.type(), column, row, width, height, "test", 0.5, "test",
                            "gpws.any", 2, 100, view, held.rotation());
                    renderGhost(preview, facing, valid, poses, buffers, overlay);
                }
            }
        }
        poses.popPose();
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

    private static void tiltLever(PoseStack poses, boolean on) {
        poses.translate(0.5, 2.0 / 16.0, 0.5);
        poses.mulPose(Axis.XP.rotationDegrees(on ? -28f : 28f));
        poses.translate(-0.5, -2.0 / 16.0, -0.5);
    }

    private static void turnKnob(PoseStack poses, PanelInputData data) {
        float angle = -135f + 270f * (data.dialValue() / (float) Math.max(1, data.effectiveDialSteps()));
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(-angle));
        poses.translate(-0.5, 0, -0.5);
    }

    private void renderLamp(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing, PoseStack poses,
                            MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        var renderer = module.type().equals("lamp_2x1") ? lamps2x1 : lamps1x1;
        renderer.render(table.lampRenderIntensity(module), table.lampColor(module), table.getLevel(), poses, buffers,
                light, overlay);
        poses.popPose();
    }

    private void renderBuzzer(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        // Render raw model quads: item display transforms must not shift mounted modules.
        mount(poses, module, facing);
        var items = Minecraft.getInstance().getItemRenderer();
        var model = items.getModel(buzzerStack, table.getLevel(), null, 0);
        items.renderModelLists(model, buzzerStack, light, overlay, poses,
                buffers.getBuffer(Sheets.cutoutBlockSheet()));
        poses.popPose();
    }

    private void renderFms(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick,
                           Direction facing, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        fitFms(poses, module);
        var items = Minecraft.getInstance().getItemRenderer();
        var model = items.getModel(fmsStack, table.getLevel(), null, 0);
        items.renderModelLists(model, fmsStack, light, overlay, poses,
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
        var stack = attitudeStack(module.type(), wedge);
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

    private void renderSwitch(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(data.switchOn() ? SWITCH_ON : SWITCH_OFF, poses, buffers, light, overlay);
        if (data.switchOn()) {
            poses.pushPose();
            // The glow sits on both the north and south lips (z 6 and z 10): stretch it 0.002 outwards on Z
            // around the module centre, and lift it 0.002, so both copies float just off the housing faces.
            poses.translate(0.5f, 0.002f, 0.5f);
            poses.scale(1, 1, 1 + 0.002f / (2 / 16f));
            poses.translate(-0.5f, 0, -0.5f);
            renderEmissive(SWITCH_INDICATOR, poses, buffers, overlay);
            poses.popPose();
        }
        poses.pushPose();
        tiltLever(poses, data.switchOn());
        renderStandalone(SWITCH_LEVER, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    private void renderButton(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                              PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        boolean pressed = table.isButtonPressed(module);
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(BUTTON_HOUSING, poses, buffers, light, overlay);
        poses.pushPose();
        if (pressed) poses.translate(0, -1.0 / 16.0, 0);
        renderStandalone(pressed ? BUTTON_CAP_ON : BUTTON_CAP_OFF, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    private void renderDial(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(DIAL_HOUSING, poses, buffers, light, overlay);
        poses.pushPose();
        turnKnob(poses, data);
        renderStandalone(DIAL_KNOB, poses, buffers, light, overlay);
        poses.popPose();
        poses.popPose();
    }

    /** Gauge Module: the housing model and the fill bar the server last sent for it. */
    private void renderGauge(ModularTableBlockEntity table, PanelGrid.Module module, Direction facing,
                             PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        mount(poses, module, facing);
        renderStandalone(GAUGE_HOUSING, poses, buffers, light, overlay);
        GaugeModuleRenderer.render(poses, buffers, table.gaugeDisplayAt(module.column(), module.row()));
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
        switch (module.type()) {
            case "lamp" -> ghost.item(new ItemStack(ModBlocks.LAMP_MODULE.get()));
            case "lamp_2x1" -> ghost.item(new ItemStack(ModBlocks.LAMP_MODULE_2X1.get()));
            case "buzzer" -> ghost.item(buzzerStack);
            case "fms" -> {
                fitFms(poses, module);
                ghost.item(fmsStack);
            }
            case PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.ATTITUDE_INDICATOR_3X3 -> {
                boolean wedge = facing == Direction.UP;
                ghost.item(attitudeStack(module.type(), wedge));
                // The flat plate looks the same any way up: its screen shows which way it is turned.
                AttitudeDisplayRenderer.render(poses, buffers, AttitudeDisplayRenderer.Lens.of(module.type()), wedge,
                        AttitudeDisplayFeed.NO_DATA, 0);
            }
            case PanelInputData.SWITCH -> {
                ghost.standalone(SWITCH_OFF);
                poses.pushPose();
                tiltLever(poses, false);
                ghost.standalone(SWITCH_LEVER);
                poses.popPose();
            }
            case PanelInputData.BUTTON -> {
                ghost.standalone(BUTTON_HOUSING);
                ghost.standalone(BUTTON_CAP_OFF);
            }
            case ModularTableBlockEntity.GAUGE -> ghost.standalone(GAUGE_HOUSING);
            case PanelInputData.DIAL -> {
                ghost.standalone(DIAL_HOUSING);
                poses.pushPose();
                turnKnob(poses, new PanelInputData());
                ghost.standalone(DIAL_KNOB);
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

        void standalone(ModelResourceLocation id) {
            model(Minecraft.getInstance().getModelManager().getModel(id));
        }

        private void model(BakedModel model) {
            // Full bright, so the preview reads on an unlit panel too.
            forEachQuad(model, quad -> out.putBulkData(poses.last(), quad, red, green, blue, GHOST_ALPHA,
                    LightTexture.FULL_BRIGHT, overlay));
        }
    }

    private static void forEachQuad(BakedModel model, Consumer<BakedQuad> action) {
        var random = RandomSource.create(42);
        for (var direction : Direction.values()) {
            random.setSeed(42);
            model.getQuads(null, direction, random, ModelData.EMPTY, null).forEach(action);
        }
        random.setSeed(42);
        model.getQuads(null, null, random, ModelData.EMPTY, null).forEach(action);
    }

    private void renderStandalone(ModelResourceLocation id, PoseStack poses, MultiBufferSource buffers,
                                  int light, int overlay) {
        var model = Minecraft.getInstance().getModelManager().getModel(id);
        blocks.getModelRenderer().renderModel(poses.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, model, 1f, 1f, 1f, light, overlay);
    }

    private void renderEmissive(ModelResourceLocation id, PoseStack poses, MultiBufferSource buffers, int overlay) {
        var model = Minecraft.getInstance().getModelManager().getModel(id);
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
