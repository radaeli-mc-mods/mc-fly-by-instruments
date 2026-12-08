package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPartition;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.TableConnections;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.simibubi.create.AllBlocks;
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
import net.neoforged.neoforge.client.model.QuadTransformers;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Copycat Modular Table baked into the chunk mesh: the static model of the empty table, cut into the parts of
 * {@link CopycatPartition} and each part re-textured from the material block of its part. A bare part takes Create's
 * copycat base block ({@code create:copycat_base}) as its material, as Create's copycats and Aeroworks' copycat desk
 * do, so the empty table shows Create's own copycat texture, cut out. Everything it needs comes
 * through {@link ModelData}: the joined neighbours ({@link #MASK}, computed like the base table's), the two materials
 * of {@link CopycatModelData} and each material's own model data, gathered against {@link CopycatMaterialView} so
 * connected textures (Create casings, glass) join across joined tables; it reads no level after that, so it draws the
 * same in a Sable sub-level.
 *
 * <p>Re-texturing follows Create's copycats: each part takes the material's quad for the same world direction, and
 * the texel under every point of the table is the material's texel at that point of the plane. The top of an oak log
 * on the 12x12 centre shows the middle of the log's top. The 4 px sides are two 2 px bands, as Create's copycat panel
 * builds its thin sides: the half next to the front shows the material's top edge (rows 0-2), the half next to the
 * back its bottom edge (rows 14-16), so the frame of a framed texture wraps over the slab. Tint indices of the
 * material are kept for the rim and shifted by {@link #TOP_TINT} for the top, and {@link #tint} splits them back, so a
 * grass rim and a leaves top are each tinted for their own block.</p>
 */
public final class CopycatTableModel extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<Integer> MASK = new ModelProperty<>();
    /** Each part's material's own model data (connected textures), gathered in {@link #getModelData}. */
    static final ModelProperty<ModelData> RIM_DATA = new ModelProperty<>(), TOP_DATA = new ModelProperty<>();
    /** Each part's material draws at full brightness (glowstone, sea lantern), as the block would. */
    static final ModelProperty<Boolean> RIM_EMISSIVE = new ModelProperty<>(), TOP_EMISSIVE = new ModelProperty<>();
    /** How far the front half of a side samples the material: from the cube's slice next to the front face. */
    private static final float FRONT_BAND_SHIFT = 12 / 16f;
    /** Added to the tint indices of the top material's quads: the rim keeps its own, below this. */
    public static final int TOP_TINT = 1 << 8;

    private final Direction front;

    CopycatTableModel(BakedModel original, Direction front) {
        super(original);
        this.front = front;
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
        int mask = TableConnections.mask(level, pos, state);
        var builder = data.derive().with(MASK, mask);
        for (var part : CopycatPart.values()) {
            var material = data.get(materialProperty(part));
            if (material == null) continue;
            var view = new CopycatMaterialView(level, pos, part, material, mask);
            builder.with(part == CopycatPart.RIM ? RIM_DATA : TOP_DATA,
                    model(material).getModelData(view, pos, material, ModelData.EMPTY));
            builder.with(part == CopycatPart.RIM ? RIM_EMISSIVE : TOP_EMISSIVE, material.emissiveRendering(level, pos));
        }
        return builder.build();
    }

    private static ModelProperty<BlockState> materialProperty(CopycatPart part) {
        return part == CopycatPart.RIM ? CopycatModelData.RIM_MATERIAL : CopycatModelData.TOP_MATERIAL;
    }

    /** What a bare part wears: Create's copycat base block, so the texture is Create's own. */
    static BlockState bare() {
        return AllBlocks.COPYCAT_BASE.getDefaultState();
    }

    /** The types of both parts' materials (the copycat base's cutout when bare): every kind of block draws. */
    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        var sets = new ArrayList<ChunkRenderTypeSet>(2);
        for (var part : CopycatPart.values()) {
            var material = data.get(materialProperty(part));
            var donor = material == null ? bare() : material;
            var donorData = material == null ? null : data.get(part == CopycatPart.RIM ? RIM_DATA : TOP_DATA);
            sets.add(model(donor).getRenderTypes(donor, random, donorData == null ? ModelData.EMPTY : donorData));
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
    private record Material(BlockState state, BakedModel model, ModelData data, ChunkRenderTypeSet types,
                            int tintOffset, boolean emissive) {
        /** The part's material, or the copycat base when the part is bare. */
        static Material of(ModelData table, CopycatPart part, RandomSource random) {
            var material = table.get(materialProperty(part));
            boolean rim = part == CopycatPart.RIM;
            var state = material == null ? bare() : material;
            var data = material == null ? null : table.get(rim ? RIM_DATA : TOP_DATA);
            if (data == null) data = ModelData.EMPTY;
            var model = CopycatTableModel.model(state);
            return new Material(state, model, data, model.getRenderTypes(state, random, data),
                    material == null ? 0 : rim ? 0 : TOP_TINT,
                    material != null && Boolean.TRUE.equals(table.get(rim ? RIM_EMISSIVE : TOP_EMISSIVE)));
        }

        /** The material's quads on the face of {@code direction}, with the map from plane position to their UV. */
        List<Retexture> face(Direction direction, RandomSource random, @Nullable RenderType renderType) {
            if (renderType != null && !types.contains(renderType)) return List.of();
            var quads = new ArrayList<>(model.getQuads(state, direction, random, data, renderType));
            for (var quad : model.getQuads(state, null, random, data, renderType)) {
                if (quad.getDirection() == direction) quads.add(quad);
            }
            var maps = new ArrayList<Retexture>(quads.size());
            int axis = direction.getAxis().ordinal();
            for (var quad : quads) {
                var map = uvMap(quad, axis);
                if (map != null) maps.add(new Retexture(quad, map, tintOffset, emissive));
            }
            return maps;
        }
    }

    /** A quad of a material and where on its face each texel lies. */
    private record Retexture(BakedQuad quad, CopycatQuadMath.UvMap map, int tintOffset, boolean emissive) {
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
        Integer joinedMask = data.get(MASK);
        int mask = joinedMask == null ? 0 : joinedMask;
        // The static quads only give the geometry; a quad that cannot be re-textured is kept only in its own pass.
        boolean own = renderType == null || state == null || super.getRenderTypes(state, random, data).contains(renderType);
        var rim = Material.of(data, CopycatPart.RIM, random);
        var top = Material.of(data, CopycatPart.TOP, random);
        var result = new ArrayList<BakedQuad>(quads.size() + 12);
        for (var quad : quads) {
            Direction direction = quad.getDirection();
            if (direction == front) {
                frontFace(quad, mask, rim, top, own, random, renderType, result);
            } else if (direction == front.getOpposite()) {
                rimWhole(quad, rim, null, random, renderType, result);
            } else if (!TableConnections.joined(mask, direction)) {
                // Free sides: rim. Sides toward a joined table are dropped.
                rimWhole(quad, rim, sideShift(quad), random, renderType, result);
            }
        }
        return result;
    }

    /**
     * Where a side quad samples the material, as Create's copycat panel: the band next to the front reads the cube's
     * slice next to the front face (the texture's top edge), so it is moved there; the band next to the back stays.
     */
    @Nullable
    private float[] sideShift(BakedQuad quad) {
        int[] data = quad.getVertices();
        var normal = front.getNormal();
        float along = 0;
        for (int i = 0; i < 4; i++) {
            float[] p = position(data, i * IQuadTransformer.STRIDE);
            along += (p[0] - 0.5f) * normal.getX() + (p[1] - 0.5f) * normal.getY() + (p[2] - 0.5f) * normal.getZ();
        }
        // The slab spans -8/16 (back) to -4/16 (front) along the normal: the front band's centre is above -6/16.
        if (along / 4 < -6 / 16f) return null;
        return new float[]{normal.getX() * FRONT_BAND_SHIFT, normal.getY() * FRONT_BAND_SHIFT,
                normal.getZ() * FRONT_BAND_SHIFT};
    }

    private static void rimWhole(BakedQuad quad, Material rim, @Nullable float[] shift, RandomSource random,
                                 @Nullable RenderType renderType, List<BakedQuad> output) {
        int[] data = quad.getVertices();
        float[][] positions = new float[4][];
        for (int i = 0; i < 4; i++) positions[i] = position(data, i * IQuadTransformer.STRIDE);
        int axis = quad.getDirection().getAxis().ordinal();
        for (var retexture : rim.face(quad.getDirection(), random, renderType)) {
            output.add(retextured(quad, positions, shift, retexture, axis));
        }
    }

    private void frontFace(BakedQuad quad, int mask, Material rim, Material top, boolean own,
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
        List<Retexture> rimFaces = rim.face(quad.getDirection(), random, renderType);
        List<Retexture> topFaces = top.face(quad.getDirection(), random, renderType);
        for (var region : CopycatPartition.front(joined)) {
            float[][] positions = new float[4][];
            for (int i = 0; i < 4; i++) {
                float fs = (s[i] == 0 ? region.u0() : region.u1()) / (float) CopycatPartition.SIZE;
                float ft = (t[i] == 0 ? region.v0() : region.v1()) / (float) CopycatPartition.SIZE;
                positions[i] = CopycatQuadMath.bilinear(corner, fs, ft);
            }
            for (var retexture : region.part() == CopycatPart.RIM ? rimFaces : topFaces) {
                output.add(retextured(quad, positions, null, retexture, axis));
            }
        }
    }

    /**
     * {@code template}'s shape at {@code positions}, showing the material quad's texels at those points (moved by
     * {@code shift} first, when the texels come from another slice of the material's cube).
     */
    private static BakedQuad retextured(BakedQuad template, float[][] positions, @Nullable float[] shift,
                                        Retexture material, int axis) {
        float[][] uvs = new float[4][];
        for (int i = 0; i < 4; i++) {
            float[] at = positions[i];
            if (shift != null) at = new float[]{at[0] + shift[0], at[1] + shift[1], at[2] + shift[2]};
            float[] plane = CopycatQuadMath.project(at, axis);
            uvs[i] = material.map().at(plane[0], plane[1]);
        }
        var quad = build(template, positions, uvs, material.quad().getSprite(), material.tint(),
                material.quad().isShade(), material.quad().hasAmbientOcclusion());
        if (material.emissive()) QuadTransformers.settingMaxEmissivity().processInPlace(quad);
        return quad;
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
