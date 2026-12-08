package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPartition;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.TableConnections;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Copycat Modular Table baked into the chunk mesh: the static model of the empty table, cut into the parts of
 * {@link CopycatPartition} and each part re-textured from the material block of its part (or left in the empty
 * table's own sprites). Everything it needs comes through {@link ModelData}: the joined neighbours
 * ({@link #MASK}, computed like the base table's) and the two materials of {@link CopycatModelData}; it reads no level
 * after that, so it draws the same in a Sable sub-level.
 *
 * <p>Re-texturing follows Create's copycats: each part takes the material's quad for the same world direction, and
 * the texel under every point of the table is the material's texel at that point of the plane. The top of an oak log
 * on the 12x12 centre shows the middle of the log's top; the sides show the log's bottom 4 px. Tint indices of the
 * material are kept for the rim and shifted by {@link #TOP_TINT} for the top, and {@link #tint} splits them back, so a
 * grass rim and a leaves top are each tinted for their own block.</p>
 */
public final class CopycatTableModel extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<Integer> MASK = new ModelProperty<>();
    /** Added to the tint indices of the top material's quads: the rim keeps its own, below this. */
    public static final int TOP_TINT = 1 << 8;

    private final Direction front;
    private final TextureAtlasSprite topSprite;

    CopycatTableModel(BakedModel original, Direction front, TextureAtlasSprite topSprite) {
        super(original);
        this.front = front;
        this.topSprite = topSprite;
    }

    // --- Colours -----------------------------------------------------------------------------

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(CopycatTableModel::registerColors);
    }

    private static void registerColors(RegisterColorHandlersEvent.Block event) {
        event.register(CopycatTableModel::tint, ModBlocks.COPYCAT_MODULAR_TABLE.get());
    }

    /** The material's own colour for a tint index: the rim's below {@link #TOP_TINT}, the top's from there up. */
    static int tint(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (level == null || pos == null || tintIndex < 0
                || !(level.getBlockEntity(pos) instanceof ModularTableBlockEntity table)) return -1;
        boolean top = tintIndex >= TOP_TINT;
        var material = table.copycat().material(top ? CopycatPart.TOP : CopycatPart.RIM);
        if (material == null) return -1;
        return Minecraft.getInstance().getBlockColors().getColor(material, level, pos, top ? tintIndex - TOP_TINT : tintIndex);
    }

    // --- Model data and render types ------------------------------------------------------------

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return data.derive().with(MASK, TableConnections.mask(level, pos, state)).build();
    }

    /** The empty table's own types plus those of both materials: opaque, cutout and translucent blocks all draw. */
    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        var sets = new ArrayList<ChunkRenderTypeSet>(3);
        sets.add(super.getRenderTypes(state, random, data));
        for (var property : List.of(CopycatModelData.RIM_MATERIAL, CopycatModelData.TOP_MATERIAL)) {
            var material = data.get(property);
            if (material != null) sets.add(model(material).getRenderTypes(material, random, ModelData.EMPTY));
        }
        return ChunkRenderTypeSet.union(sets);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        var rim = data.get(CopycatModelData.RIM_MATERIAL);
        return rim == null ? super.getParticleIcon(data) : model(rim).getParticleIcon(ModelData.EMPTY);
    }

    static BakedModel model(BlockState material) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(material);
    }

    // --- Quads ---------------------------------------------------------------------------------

    /** A material block, ready to give its quads for a face. */
    private record Material(BlockState state, BakedModel model, ChunkRenderTypeSet types, int tintOffset) {
        @Nullable
        static Material of(@Nullable BlockState state, RandomSource random, int tintOffset) {
            if (state == null) return null;
            var model = CopycatTableModel.model(state);
            return new Material(state, model, model.getRenderTypes(state, random, ModelData.EMPTY), tintOffset);
        }

        /** The material's quads on the face of {@code direction}, with the map from plane position to their UV. */
        List<Retexture> face(Direction direction, RandomSource random, @Nullable RenderType renderType) {
            if (renderType != null && !types.contains(renderType)) return List.of();
            var quads = new ArrayList<>(model.getQuads(state, direction, random, ModelData.EMPTY, renderType));
            for (var quad : model.getQuads(state, null, random, ModelData.EMPTY, renderType)) {
                if (quad.getDirection() == direction) quads.add(quad);
            }
            var maps = new ArrayList<Retexture>(quads.size());
            int axis = direction.getAxis().ordinal();
            for (var quad : quads) {
                var map = uvMap(quad, axis);
                if (map != null) maps.add(new Retexture(quad, map, tintOffset));
            }
            return maps;
        }
    }

    /** A quad of a material and where on its face each texel lies. */
    private record Retexture(BakedQuad quad, CopycatQuadMath.UvMap map, int tintOffset) {
        int tint() {
            return quad.getTintIndex() < 0 ? -1 : quad.getTintIndex() + tintOffset;
        }
    }

    @Nullable
    private static CopycatQuadMath.UvMap uvMap(BakedQuad quad, int axis) {
        int[] data = quad.getVertices();
        float[][] planar = new float[4][], uv = new float[4][];
        for (int i = 0; i < 4; i++) {
            int o = i * IQuadTransformer.STRIDE;
            planar[i] = CopycatQuadMath.project(position(data, o), axis);
            uv[i] = new float[]{Float.intBitsToFloat(data[o + IQuadTransformer.UV0]),
                    Float.intBitsToFloat(data[o + IQuadTransformer.UV0 + 1])};
        }
        return CopycatQuadMath.uvMap(planar, uv);
    }

    private static float[] position(int[] data, int offset) {
        return new float[]{Float.intBitsToFloat(data[offset + IQuadTransformer.POSITION]),
                Float.intBitsToFloat(data[offset + IQuadTransformer.POSITION + 1]),
                Float.intBitsToFloat(data[offset + IQuadTransformer.POSITION + 2])};
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        var quads = super.getQuads(state, side, random, data, renderType);
        var rimState = data.get(CopycatModelData.RIM_MATERIAL);
        var topState = data.get(CopycatModelData.TOP_MATERIAL);
        Integer joinedMask = data.get(MASK);
        int mask = joinedMask == null ? 0 : joinedMask;
        // Bare and alone: the static quads, as baked.
        if (rimState == null && topState == null && mask == 0) return quads;
        // The empty table's own quads belong to its own render types: a pass for a material's type must not repeat them.
        boolean own = renderType == null || state == null || super.getRenderTypes(state, random, data).contains(renderType);
        var rim = Material.of(rimState, random, 0);
        var top = Material.of(topState, random, TOP_TINT);
        var result = new ArrayList<BakedQuad>(quads.size() + 12);
        for (var quad : quads) {
            Direction direction = quad.getDirection();
            if (direction == front) {
                frontFace(quad, mask, rim, top, own, random, renderType, result);
            } else if (direction == front.getOpposite() || !TableConnections.joined(mask, direction)) {
                // Underside and free sides: all rim. Sides toward a joined table are dropped.
                rimWhole(quad, rim, own, random, renderType, result);
            }
        }
        return result;
    }

    private static void rimWhole(BakedQuad quad, @Nullable Material rim, boolean own, RandomSource random,
                                 @Nullable RenderType renderType, List<BakedQuad> output) {
        if (rim == null) {
            if (own) output.add(quad);
            return;
        }
        int[] data = quad.getVertices();
        float[][] positions = new float[4][];
        for (int i = 0; i < 4; i++) positions[i] = position(data, i * IQuadTransformer.STRIDE);
        int axis = quad.getDirection().getAxis().ordinal();
        for (var retexture : rim.face(quad.getDirection(), random, renderType)) {
            output.add(retextured(quad, positions, retexture, axis));
        }
    }

    private void frontFace(BakedQuad quad, int mask, @Nullable Material rim, @Nullable Material top, boolean own,
                           RandomSource random, @Nullable RenderType renderType, List<BakedQuad> output) {
        var sprite = quad.getSprite();
        int[] data = quad.getVertices();
        int[] s = new int[4], t = new int[4];
        float[][][] corner = new float[2][2][];
        for (int i = 0; i < 4; i++) {
            int o = i * IQuadTransformer.STRIDE;
            float u = (Float.intBitsToFloat(data[o + IQuadTransformer.UV0]) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
            float v = (Float.intBitsToFloat(data[o + IQuadTransformer.UV0 + 1]) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
            s[i] = Math.round(u);
            t[i] = Math.round(v);
            // The contract: the front face maps its whole sprite. Anything else is left as baked.
            if (Math.abs(u - s[i]) > 1e-3f || Math.abs(v - t[i]) > 1e-3f) {
                if (own) output.add(quad);
                return;
            }
            corner[s[i]][t[i]] = position(data, o);
        }
        for (var row : corner) for (var point : row) {
            if (point == null) {
                if (own) output.add(quad);
                return;
            }
        }
        // World directions of the texture axes, whatever rotation the blockstate applied.
        var u = Direction.getNearest(corner[1][0][0] - corner[0][0][0], corner[1][0][1] - corner[0][0][1],
                corner[1][0][2] - corner[0][0][2]);
        var v = Direction.getNearest(corner[0][1][0] - corner[0][0][0], corner[0][1][1] - corner[0][0][1],
                corner[0][1][2] - corner[0][0][2]);
        CopycatPartition.Joined joined = (du, dv) -> {
            var a = u.getNormal().multiply(du);
            var b = v.getNormal().multiply(dv);
            var c = a.offset(b);
            return TableConnections.joined(mask, c.getX(), c.getY(), c.getZ());
        };
        int axis = quad.getDirection().getAxis().ordinal();
        List<Retexture> rimFaces = rim == null ? List.of() : rim.face(quad.getDirection(), random, renderType);
        List<Retexture> topFaces = top == null ? List.of() : top.face(quad.getDirection(), random, renderType);
        for (var region : CopycatPartition.front(joined)) {
            boolean isRim = region.part() == CopycatPart.RIM;
            float[][] positions = new float[4][];
            float[] fs = new float[4], ft = new float[4];
            for (int i = 0; i < 4; i++) {
                fs[i] = (s[i] == 0 ? region.u0() : region.u1()) / (float) CopycatPartition.SIZE;
                ft[i] = (t[i] == 0 ? region.v0() : region.v1()) / (float) CopycatPartition.SIZE;
                positions[i] = CopycatQuadMath.bilinear(corner, fs[i], ft[i]);
            }
            if ((isRim ? rim : top) == null) {
                // Bare part: the empty table's sprite (the top's own sprite for a bare top), at the region's texels.
                if (!own) continue;
                var bare = isRim ? sprite : topSprite;
                float[][] uvs = new float[4][];
                for (int i = 0; i < 4; i++) {
                    uvs[i] = new float[]{bare.getU0() + (bare.getU1() - bare.getU0()) * fs[i],
                            bare.getV0() + (bare.getV1() - bare.getV0()) * ft[i]};
                }
                output.add(build(quad, positions, uvs, bare, quad.getTintIndex(), quad.isShade(),
                        quad.hasAmbientOcclusion()));
                continue;
            }
            for (var retexture : isRim ? rimFaces : topFaces) {
                output.add(retextured(quad, positions, retexture, axis));
            }
        }
    }

    /** {@code template}'s shape at {@code positions}, showing the material quad's texels at those points. */
    private static BakedQuad retextured(BakedQuad template, float[][] positions, Retexture material, int axis) {
        float[][] uvs = new float[4][];
        for (int i = 0; i < 4; i++) {
            float[] plane = CopycatQuadMath.project(positions[i], axis);
            uvs[i] = material.map().at(plane[0], plane[1]);
        }
        return build(template, positions, uvs, material.quad().getSprite(), material.tint(),
                material.quad().isShade(), material.quad().hasAmbientOcclusion());
    }

    private static BakedQuad build(BakedQuad template, float[][] positions, float[][] uvs, TextureAtlasSprite sprite,
                                   int tint, boolean shade, boolean ambientOcclusion) {
        int[] vertices = template.getVertices().clone();
        for (int i = 0; i < 4; i++) {
            int o = i * IQuadTransformer.STRIDE;
            for (int axis = 0; axis < 3; axis++) {
                vertices[o + IQuadTransformer.POSITION + axis] = Float.floatToRawIntBits(positions[i][axis]);
            }
            vertices[o + IQuadTransformer.UV0] = Float.floatToRawIntBits(uvs[i][0]);
            vertices[o + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(uvs[i][1]);
        }
        return new BakedQuad(vertices, tint, template.getDirection(), sprite, shade, ambientOcclusion);
    }
}
