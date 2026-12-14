package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.network.TableTiltRequestPayload;
import com.radaeli.aeronauticsflybyinstruments.network.TableTiltScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltCheck;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Divider;
import com.radaeli.ruilib.ui.Insets;
import com.radaeli.ruilib.ui.Panel;
import com.radaeli.ruilib.ui.Spacer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantPickerLayout.Rect;

/**
 * Table Holder ball joint (plan v0.6 beta.2 §5): a circular disc and a live 3D preview of the whole panel with all its
 * holders. The centre of the disc is level; dragging the dot anywhere around it turns the face of the panel that way,
 * up to the server's limit, in 5-degree steps. The preview follows the dot at once (animated) and the status line
 * says whether the server would take it (holders, rods, blocks in the way, shown in the preview); Apply sends it, and
 * every holder of the panel follows.
 */
public final class TableTiltScreen extends Screen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.table_tilt.";
    /** How fast the preview catches up with the dot, per second. */
    private static final double PREVIEW_RATE = 12;
    private static final float FILL = 0.86f;
    private static final float MIN_ANGLE = -70, MAX_ANGLE = 70, DEFAULT_PITCH = -24, DEFAULT_YAW = -28;

    private final BlockPos holder;
    private int max;
    private final Consumer<TableTiltRequestPayload> sender;
    private PanelTilt candidate;
    private double shownX, shownY;
    private PanelTiltCheck.Outcome outcome = new PanelTiltCheck.Outcome(PanelTiltCheck.Result.OK, null);
    /** The server's last verdict, shown until the dot moves again. */
    private String serverOutcome = "";
    private boolean draggingDot, orbiting;
    private float pitch = DEFAULT_PITCH, yaw = DEFAULT_YAW;
    private long lastFrame;
    private int ticks;
    private TableTiltLayout.Frame frame = TableTiltLayout.frame(0, 0);

    TableTiltScreen(TableTiltScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    TableTiltScreen(TableTiltScreenPayload payload, Consumer<TableTiltRequestPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.holder = payload.holder();
        this.max = payload.maxDegrees();
        this.sender = sender;
        this.candidate = current();
        this.shownX = candidate.x();
        this.shownY = candidate.y();
    }

    /** Opens the screen, or hands the server's verdict to the one already open for this holder. */
    public static void openOrUpdate(TableTiltScreenPayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TableTiltScreen open && open.holder.equals(payload.holder())) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new TableTiltScreen(payload));
        }
    }

    void accept(TableTiltScreenPayload payload) {
        max = payload.maxDegrees();
        serverOutcome = payload.outcome();
    }

    PanelTilt candidate() { return candidate; }

    // --- The panel ---------------------------------------------------------------------------

    @Nullable
    private ModularTableBlockEntity table() {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.isLoaded(holder)) return null;
        var tablePos = TableHolderBlock.resolveMountedTable(level, holder);
        return tablePos != null && level.getBlockEntity(tablePos) instanceof ModularTableBlockEntity table ? table : null;
    }

    private PanelTilt current() {
        var table = table();
        return table == null ? PanelTilt.ZERO : table.tiltState().tilt();
    }

    /** Moves the dot; the preview follows and the check runs again. */
    void choose(PanelTilt tilt) {
        if (tilt.equals(candidate)) return;
        candidate = tilt;
        serverOutcome = "";
        recheck();
    }

    private void recheck() {
        var table = table();
        var level = Minecraft.getInstance().level;
        outcome = table == null || level == null
                ? new PanelTiltCheck.Outcome(PanelTiltCheck.Result.NO_HOLDER, null)
                : PanelTiltCheck.check(level, TablePanel.of(table), candidate, max);
    }

    void apply() {
        if (!outcome.ok() || candidate.equals(current())) return;
        sender.accept(new TableTiltRequestPayload(holder, candidate.x(), candidate.y()));
    }

    @Override
    protected void init() {
        recheck();
    }

    @Override
    public void tick() {
        if (table() == null) {
            onClose();
            return;
        }
        // The world may change under an open screen: a block placed in the way, a holder removed.
        if (++ticks % 10 == 0) recheck();
    }

    // --- Drawing -----------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        frame = TableTiltLayout.frame(width, height);
        long now = System.nanoTime();
        double seconds = lastFrame == 0 ? 0 : Math.min(0.25, (now - lastFrame) / 1.0e9);
        lastFrame = now;
        double follow = 1 - Math.exp(-PREVIEW_RATE * seconds);
        shownX += (candidate.x() - shownX) * follow;
        shownY += (candidate.y() - shownY) * follow;

        Rect panel = frame.panel();
        var shell = new Panel(Spacer.fixed(0, 0));
        shell.layout(font, FbiTheme.THEME, new Bounds(panel.x0(), panel.y0(), panel.width(), panel.height()));
        shell.render(context(g, mouseX, mouseY));
        HudView.paintHeader(g, font, new Bounds(panel.x0() + HudPanel.PAD, panel.y0() + HudPanel.PAD,
                        panel.width() - 2 * HudPanel.PAD, TableTiltLayout.HEADER), getTitle().getString(),
                tr("meta"), HudPanel.palette().accent());
        var rule = new Divider(Divider.Orientation.VERTICAL, 1, null, Insets.symmetric(3, 0));
        Rect line = frame.divider();
        rule.layout(font, FbiTheme.THEME, new Bounds(line.x0() - 3, line.y0(), 7, line.height()));
        rule.render(context(g, mouseX, mouseY));

        drawDisc(g);
        drawViewport(g, partialTick);
        drawStatus(g);
        boolean canApply = outcome.ok() && !candidate.equals(current());
        button(g, frame.level(), tr("level"), mouseX, mouseY, false, !candidate.isZero() || !current().isZero());
        button(g, frame.apply(), tr("apply"), mouseX, mouseY, canApply, canApply);
        button(g, frame.done(), tr("done"), mouseX, mouseY, false, true);
        if (frame.viewport().contains(mouseX, mouseY) && !orbiting) {
            g.renderTooltip(font, Component.translatable(KEY + "drag_tooltip"), mouseX, mouseY);
        }
    }

    private UiContext context(GuiGraphics g, double mouseX, double mouseY) {
        return new UiContext(g, font, FbiTheme.THEME, mouseX, mouseY, width, height);
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(KEY + key, args).getString();
    }

    private void drawDisc(GuiGraphics g) {
        int cx = frame.centreX(), cy = frame.centreY(), radius = frame.radius();
        fillCircle(g, cx, cy, radius + 1, FbiTheme.BRASS_DARK);
        fillCircle(g, cx, cy, radius, FbiTheme.METAL_DEEP);
        // A ring every 15 degrees, the rim at the limit.
        for (int degrees = 15; degrees < max; degrees += 15) ring(g, cx, cy, radius * degrees / (double) max, FbiTheme.METAL_LIGHT);
        ring(g, cx, cy, radius, FbiTheme.BRASS_SHADE);
        g.fill(cx - radius + 2, cy, cx + radius - 1, cy + 1, FbiTheme.METAL_MID);
        g.fill(cx, cy - radius + 2, cx + 1, cy + radius - 1, FbiTheme.METAL_MID);
        // The 5-degree steps the dot snaps to.
        if (max > 0 && radius / (max / (double) PanelTilt.STEP) >= 4) {
            for (int x = -max; x <= max; x += PanelTilt.STEP) {
                for (int y = -max; y <= max; y += PanelTilt.STEP) {
                    if (Math.hypot(x, y) > max + 1e-9 || (x == 0 && y == 0)) continue;
                    double[] point = TableTiltLayout.pointOf(frame, x, y, max);
                    g.fill((int) Math.round(point[0]), (int) Math.round(point[1]), (int) Math.round(point[0]) + 1,
                            (int) Math.round(point[1]) + 1, FbiTheme.METAL_EDGE);
                }
            }
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, FbiTheme.IRON_PALE);
        String top = tr("up");
        g.drawString(font, top, cx - font.width(top) / 2, frame.disc().y0() - 1, HudPanel.palette().mutedText(), false);

        // The tilt the panel holds now (hollow), then the dot.
        var held = current();
        double[] heldPoint = TableTiltLayout.pointOf(frame, held.x(), held.y(), max);
        int hx = (int) Math.round(heldPoint[0]), hy = (int) Math.round(heldPoint[1]);
        g.renderOutline(hx - 3, hy - 3, 7, 7, FbiTheme.BRASS_SHADE);
        double[] dot = TableTiltLayout.pointOf(frame, candidate.x(), candidate.y(), max);
        int dx = (int) Math.round(dot[0]), dy = (int) Math.round(dot[1]);
        if (dx != cx || dy != cy) g.fill(cx, cy, cx + 1, cy + 1, FbiTheme.BRASS);
        int color = outcome.ok() ? FbiTheme.BRASS_BRIGHT : FbiTheme.REDSTONE;
        g.fill(dx - 3, dy - 3, dx + 4, dy + 4, FbiTheme.METAL_DEEP);
        g.fill(dx - 2, dy - 2, dx + 3, dy + 3, color);
        g.fill(dx - 1, dy - 2, dx + 2, dy - 1, 0x55FFFFFF);

        Rect readout = frame.readout();
        String angle = tr("readout", Math.round(candidate.angle()), candidate.x(), candidate.y());
        g.drawString(font, HudPanel.fit(font, angle, readout.width()), readout.x0() + (readout.width()
                - Math.min(readout.width(), font.width(angle))) / 2, readout.y0() + 1, HudPanel.palette().text(), false);
    }

    private static void fillCircle(GuiGraphics g, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.floor(Math.sqrt(radius * radius - dy * dy));
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private static void ring(GuiGraphics g, int cx, int cy, double radius, int color) {
        int steps = Math.max(24, (int) (radius * 6));
        for (int step = 0; step < steps; step++) {
            double angle = step * 2 * Math.PI / steps;
            int x = cx + (int) Math.round(Math.cos(angle) * radius), y = cy + (int) Math.round(Math.sin(angle) * radius);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private void drawStatus(GuiGraphics g) {
        var palette = HudPanel.palette();
        Rect status = frame.status();
        String id = !serverOutcome.isEmpty() ? serverOutcome : outcome.result().id();
        boolean ok = id.equals(PanelTiltCheck.Result.OK.id());
        String text;
        if (ok) {
            text = !serverOutcome.isEmpty() ? tr("status.applied")
                    : candidate.equals(current()) ? tr("status.held") : tr("status.ok");
        } else {
            text = tr("status." + id);
        }
        int color = ok ? palette.success() : palette.error();
        g.fill(status.x0(), status.y0() + 2, status.x0() + 2, status.y1() - 2, color);
        g.drawString(font, HudPanel.fit(font, text, status.width() - 6), status.x0() + 5, status.y0() + 2,
                palette.text(), false);
    }

    private void button(GuiGraphics g, Rect key, String text, int mouseX, int mouseY, boolean lit, boolean enabled) {
        Bounds bounds = new Bounds(key.x0(), key.y0(), key.width(), key.height());
        UiPaint.button(context(g, mouseX, mouseY), bounds, enabled && key.contains(mouseX, mouseY), lit, enabled, lit);
        String label = HudPanel.fit(font, text, key.width() - 6);
        int color = !enabled ? HudPanel.palette().mutedText() : lit ? FbiTheme.BRASS_BRIGHT : HudPanel.palette().text();
        g.drawString(font, label, key.x0() + (key.width() - font.width(label)) / 2, key.y0() + (key.height() - 8) / 2,
                color, false);
    }

    // --- Preview -----------------------------------------------------------------------------

    private void drawViewport(GuiGraphics g, float partialTick) {
        Rect view = frame.viewport();
        g.fill(view.x0() - 1, view.y0() - 1, view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_DARK);
        g.fill(view.x1(), view.y0() - 1, view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_SHADE);
        g.fill(view.x0() - 1, view.y1(), view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_SHADE);
        g.fill(view.x0(), view.y0(), view.x1(), view.y1(), FbiTheme.METAL_DEEP);
        g.fill(view.x0(), view.y0(), view.x1(), view.y0() + 1, FbiTheme.METAL_DARK);
        var table = table();
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (table == null || level == null || view.width() <= 2 || view.height() <= 2) return;
        var panel = TablePanel.of(table);
        var tilt = PanelTiltCheck.frame(level, panel, shownX, shownY);
        var target = PanelTiltCheck.frame(level, panel, candidate.x(), candidate.y());
        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);

        // Fit the resting and the chosen panel, holders included.
        AABB bounds = null;
        var cells = new ArrayList<BlockPos>();
        for (var member : panel.members()) cells.add(member.getBlockPos());
        cells.addAll(tilt.holders());
        for (var cell : cells) {
            var box = new AABB(cell);
            bounds = bounds == null ? box : bounds.minmax(box);
            for (int corner = 0; corner < 8; corner++) {
                var point = target.apply(new Vec3((corner & 1) == 0 ? box.minX : box.maxX,
                        (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ));
                bounds = bounds.minmax(new AABB(point, point));
            }
        }
        if (bounds == null) return;
        Vec3 centre = bounds.getCenter();
        double radius = Math.max(0.75, Math.sqrt(bounds.getXsize() * bounds.getXsize()
                + bounds.getYsize() * bounds.getYsize() + bounds.getZsize() * bounds.getZsize()) / 2);
        float scale = (float) (FILL * Math.min(view.width(), view.height()) / 2f / radius);

        g.flush();
        g.enableScissor(view.x0(), view.y0(), view.x1(), view.y1());
        PoseStack poses = g.pose();
        poses.pushPose();
        poses.translate((view.x0() + view.x1()) / 2f, (view.y0() + view.y1()) / 2f, 150);
        poses.scale(scale, -scale, scale);
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.mulPose(faceOn(facing));
        // Everything is placed relative to the leader table, in doubles first: a panel on a Sable sub-level lives at
        // plot coordinates in the millions, where a float pose cannot tell one block from the next.
        BlockPos origin = panel.leader().getBlockPos();
        poses.translate((float) (origin.getX() - centre.x), (float) (origin.getY() - centre.y),
                (float) (origin.getZ() - centre.z));

        Lighting.setupFor3DItems();
        RenderSystem.enableDepthTest();
        var buffers = minecraft.renderBuffers().bufferSource();
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
        var dispatcher = minecraft.getBlockEntityRenderDispatcher();
        for (var member : panel.members()) {
            if (!(dispatcher.getRenderer(member) instanceof ModularTableRenderer renderer)) continue;
            var pos = member.getBlockPos();
            poses.pushPose();
            relative(poses, pos, origin);
            renderer.renderPreview(member, tilt, partialTick, poses, buffers, light, overlay);
            poses.popPose();
        }
        var blocks = minecraft.getBlockRenderer();
        for (var holderPos : tilt.holders()) {
            var state = level.getBlockState(holderPos);
            if (!(state.getBlock() instanceof TableHolderBlock)) continue;
            poses.pushPose();
            relative(poses, holderPos, origin);
            blocks.renderSingleBlock(state.setValue(TableHolderBlock.TILTED, true), poses, buffers, light, overlay);
            poses.popPose();
        }
        var blocker = outcome.blocker();
        if (blocker != null && outcome.result() == PanelTiltCheck.Result.BLOCKED) {
            var state = level.getBlockState(blocker);
            poses.pushPose();
            relative(poses, blocker, origin);
            blocks.renderSingleBlock(state, poses, buffers, light, overlay);
            outline(poses, buffers, state.getShape(level, blocker).isEmpty() ? Shapes.block()
                    : state.getShape(level, blocker));
            poses.popPose();
        }
        buffers.endBatch();
        RenderSystem.clear(com.mojang.blaze3d.platform.GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        poses.popPose();
        Lighting.setupForFlatItems();
        g.disableScissor();
        RenderSystem.enableDepthTest();
    }

    private static void relative(PoseStack poses, BlockPos pos, BlockPos origin) {
        poses.translate(pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ());
    }

    /**
     * How far above a floor panel (below a ceiling panel) the preview's viewer stands, in degrees, before the orbit's
     * default pitch: 0 puts the viewer level with the panel, the pitch alone giving the view from above or below.
     */
    static final double ELEVATION = 0;

    /**
     * Turns the level for the preview, the disc's up on top and its right to the right. A wall panel faces the viewer;
     * a floor panel lies as it does in the level, seen from above its south edge, and a ceiling panel hangs, seen from
     * below its north edge: the sky stays up on screen, so the three never look alike.
     */
    static Matrix4f faceOn(net.minecraft.core.Direction facing) {
        Vec3 right = PanelTiltFrame.right(facing), up = PanelTiltFrame.up(facing), out = PanelTiltFrame.normal(facing);
        if (facing.getAxis() == net.minecraft.core.Direction.Axis.Y) {
            double s = Math.sin(Math.toRadians(ELEVATION)), c = Math.cos(Math.toRadians(ELEVATION));
            boolean floor = facing == net.minecraft.core.Direction.UP;
            up = new Vec3(0, c, -s);
            out = floor ? new Vec3(0, s, c) : new Vec3(0, -s, -c);
        }
        var matrix = new Matrix4f();
        matrix.m00((float) right.x).m10((float) right.y).m20((float) right.z);
        matrix.m01((float) up.x).m11((float) up.y).m21((float) up.z);
        matrix.m02((float) out.x).m12((float) out.y).m22((float) out.z);
        return matrix;
    }

    private static void outline(PoseStack poses, MultiBufferSource buffers, net.minecraft.world.phys.shapes.VoxelShape shape) {
        var lines = buffers.getBuffer(RenderType.lines());
        var pose = poses.last();
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            lines.addVertex(pose, (float) x0, (float) y0, (float) z0).setColor(0.9f, 0.33f, 0.3f, 1f)
                    .setNormal(pose, dx / length, dy / length, dz / length);
            lines.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(0.9f, 0.33f, 0.3f, 1f)
                    .setNormal(pose, dx / length, dy / length, dz / length);
        });
    }

    // --- Input -------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (TableTiltLayout.onDisc(frame, mouseX, mouseY)) {
                draggingDot = true;
                choose(TableTiltLayout.tiltAt(frame, mouseX, mouseY, max));
                return true;
            }
            if (frame.viewport().contains(mouseX, mouseY)) {
                orbiting = true;
                return true;
            }
            if (frame.level().contains(mouseX, mouseY)) {
                playClick();
                choose(PanelTilt.ZERO);
                apply();
                return true;
            }
            if (frame.apply().contains(mouseX, mouseY)) {
                playClick();
                apply();
                return true;
            }
            if (frame.done().contains(mouseX, mouseY)) {
                playClick();
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && draggingDot) {
            choose(TableTiltLayout.tiltAt(frame, mouseX, mouseY, max));
            return true;
        }
        if (button == 0 && orbiting) {
            yaw = Math.clamp(yaw + (float) dragX * 0.8f, MIN_ANGLE, MAX_ANGLE);
            pitch = Math.clamp(pitch - (float) dragY * 0.8f, MIN_ANGLE, MAX_ANGLE);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingDot || orbiting)) {
            draggingDot = false;
            orbiting = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        int dx = key == GLFW.GLFW_KEY_RIGHT ? 1 : key == GLFW.GLFW_KEY_LEFT ? -1 : 0;
        int dy = key == GLFW.GLFW_KEY_UP ? 1 : key == GLFW.GLFW_KEY_DOWN ? -1 : 0;
        if (dx != 0 || dy != 0) {
            var next = new PanelTilt(candidate.x() + dx * PanelTilt.STEP, candidate.y() + dy * PanelTilt.STEP);
            if (next.valid(max)) choose(next);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            apply();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    /** For the tests: the outcome the status line shows. */
    PanelTiltCheck.Outcome outcome() { return outcome; }

    static List<String> statusKeys() {
        var keys = new ArrayList<String>();
        for (var result : PanelTiltCheck.Result.values()) {
            if (result != PanelTiltCheck.Result.OK) keys.add(KEY + "status." + result.id());
        }
        for (String key : new String[]{"applied", "held", "ok"}) keys.add(KEY + "status." + key);
        for (String key : new String[]{"title", "meta", "level", "apply", "done", "up", "readout", "drag_tooltip"}) {
            keys.add(KEY + key);
        }
        return keys.stream().map(key -> key.toLowerCase(Locale.ROOT)).toList();
    }
}
