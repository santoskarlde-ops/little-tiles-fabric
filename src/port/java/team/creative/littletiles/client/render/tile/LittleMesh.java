package team.creative.littletiles.client.render.tile;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.client.renderer.v1.render.ChunkSectionLayerHelper;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.creativecore.client.render.box.RenderBox;
import team.creative.creativecore.client.render.face.RenderBoxFace;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.geo.VectorFan;
import team.creative.creativecore.common.util.math.vec.Vec3f;
import team.creative.creativecore.common.util.mc.ColorUtils;

/** Turns render boxes into quads. The only place tiles become geometry: chunk meshing, items, animations and previews all use it. */
@Environment(EnvType.CLIENT)
public final class LittleMesh {
    
    /** Water color where no biome is known (items, gui). */
    public static final int DEFAULT_WATER_COLOR = 0xFF3F76E4;
    
    private static final float EPSILON = 0.0001F;
    /** Corners of the box faces as min (0) or max (1) of x, y and z. Same order as vanilla's FaceInfo, indexed by {@link Facing#ordinal()}. */
    private static final int[][][] CORNERS = { { { 0, 0, 1 }, { 0, 0, 0 }, { 1, 0, 0 }, { 1, 0, 1 } }, { { 0, 1, 0 }, { 0, 1, 1 }, { 1, 1, 1 }, { 1, 1, 0 } }, { { 1, 1, 0 }, { 1, 0,
            0 }, { 0, 0, 0 }, { 0, 1, 0 } }, { { 0, 1, 1 }, { 0, 0, 1 }, { 1, 0, 1 }, { 1, 1, 1 } }, { { 0, 1, 0 }, { 0, 0, 0 }, { 0, 0, 1 }, { 0, 1, 1 } }, { { 1, 1, 1 }, { 1, 0,
                    1 }, { 1, 0, 0 }, { 1, 1, 0 } } };
    
    private static final Mesh[] ONE_LAYER = {};
    /** Meshes with solid and translucent quads, split because a submit is sorted into one render phase as a whole. */
    private static final Map<Mesh, Mesh[]> SPLIT = Collections.synchronizedMap(new WeakHashMap<>());
    
    private LittleMesh() {}
    
    /** Emits all visible faces with the block's texture and the box color/biome tint already in the vertex colors. Block-local coordinates. Safe to call from meshing threads. */
    public static void emit(QuadEmitter out, Iterable<? extends RenderBox> boxes, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        Map<BlockState, StateQuads> states = new IdentityHashMap<>();
        for (RenderBox box : boxes) {
            if (box.state == null || ColorUtils.isInvisible(box.color))
                continue;
            StateQuads quads = states.computeIfAbsent(box.state, x -> new StateQuads(x, pos != null ? level : null, pos));
            quads.mesh.forEach(quad -> {
                Facing facing = quads.facing(quad);
                if (facing != null && box.shouldRenderFace(facing))
                    emitFace(out, box, facing, quads, quad);
            });
        }
    }
    
    /** Same quads as {@link #emit}, baked for reuse. */
    public static Mesh bake(Iterable<? extends RenderBox> boxes, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        MutableMesh mesh = Renderer.get().mutableMesh();
        emit(mesh.emitter(), boxes, level, pos);
        return mesh.immutableCopy();
    }
    
    /** Draws a baked mesh outside of chunk meshing (entities, block entities, gui picture-in-picture). */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, Mesh mesh, int light, int overlay, int outlineColor) {
        if (mesh.size() == 0)
            return;
        Mesh[] split = SPLIT.get(mesh);
        if (split == null)
            SPLIT.put(mesh, split = split(mesh));
        if (split == ONE_LAYER)
            submitLayer(pose, collector, mesh, light, overlay, outlineColor);
        else
            for (Mesh layer : split)
                submitLayer(pose, collector, layer, light, overlay, outlineColor);
    }
    
    private static void submitLayer(PoseStack pose, SubmitNodeCollector collector, Mesh mesh, int light, int overlay, int outlineColor) {
        boolean[] translucent = new boolean[1];
        mesh.forEach(quad -> translucent[0] |= quad.chunkLayer().translucent());
        collector.submitBlockModel(pose, layer -> ChunkSectionLayerHelper.getRenderType(layer.translucent()), translucent[0], List.of(), mesh, BlockModelRenderState.EMPTY_TINTS, light,
            overlay, outlineColor);
    }
    
    private static Mesh[] split(Mesh mesh) {
        MutableMesh solid = Renderer.get().mutableMesh();
        MutableMesh translucent = Renderer.get().mutableMesh();
        QuadEmitter solidOut = solid.emitter();
        QuadEmitter translucentOut = translucent.emitter();
        mesh.forEach(quad -> (quad.chunkLayer().translucent() ? translucentOut : solidOut).copyFrom(quad).emit());
        if (solid.size() == 0 || translucent.size() == 0)
            return ONE_LAYER;
        return new Mesh[] { solid.immutableCopy(), translucent.immutableCopy() };
    }
    
    private static void emitFace(QuadEmitter out, RenderBox box, Facing facing, StateQuads state, QuadView quad) {
        FaceTexture texture = FaceTexture.of(quad, facing);
        if (texture == null)
            return;
        
        List<VectorFan> fans = null;
        float scale = 1;
        RenderBoxFace face = box.getFace(facing);
        if (face.hasCachedFans()) {
            fans = face.getCachedFans();
            scale = face.getScale();
        } else if (box instanceof LittleRenderBoxTransformable transformable) {
            Object renderQuads = transformable.getRenderQuads(facing);
            if (renderQuads == null)
                return;
            fans = renderQuads instanceof VectorFan fan ? List.of(fan) : (List<VectorFan>) renderQuads;
            scale = transformable.getOverallScale(facing);
        }
        
        if (fans == null) {
            float[] polygon = new float[12];
            for (int i = 0; i < 4; i++) {
                int[] corner = CORNERS[facing.ordinal()][i];
                polygon[i * 3] = corner[0] == 0 ? box.minX : box.maxX;
                polygon[i * 3 + 1] = corner[1] == 0 ? box.minY : box.maxY;
                polygon[i * 3 + 2] = corner[2] == 0 ? box.minZ : box.maxZ;
            }
            emitPolygon(out, box, facing, state, quad, texture, polygon);
            return;
        }
        
        for (VectorFan fan : fans) {
            float[] polygon = new float[fan.count() * 3];
            for (int i = 0; i < fan.count(); i++) {
                Vec3f vec = fan.get(i);
                polygon[i * 3] = vec.x * scale;
                polygon[i * 3 + 1] = vec.y * scale;
                polygon[i * 3 + 2] = vec.z * scale;
            }
            emitPolygon(out, box, facing, state, quad, texture, polygon);
        }
    }
    
    private static void emitPolygon(QuadEmitter out, RenderBox box, Facing facing, StateQuads state, QuadView quad, FaceTexture texture, float[] polygon) {
        int one = texture.one;
        int two = texture.two;
        
        if (box.keepVU) { // The whole texture of the block face is stretched over the box
            float minOne = min(box, one);
            float minTwo = min(box, two);
            if (max(box, one) - minOne < EPSILON || max(box, two) - minTwo < EPSILON)
                return;
            float scaleOne = (texture.maxOne - texture.minOne) / (max(box, one) - minOne);
            float scaleTwo = (texture.maxTwo - texture.minTwo) / (max(box, two) - minTwo);
            emitQuads(out, box, facing, state, quad, texture, polygon, texture.minOne - minOne * scaleOne, scaleOne, texture.minTwo - minTwo * scaleTwo, scaleTwo);
            return;
        }
        
        // Boxes can be larger than a block, the texture repeats every block. Usually there is exactly one tile, which covers the polygon completely.
        float boundMinOne = box.allowOverlap ? 0 : texture.minOne;
        float boundMinTwo = box.allowOverlap ? 0 : texture.minTwo;
        float boundMaxOne = box.allowOverlap ? 1 : texture.maxOne;
        float boundMaxTwo = box.allowOverlap ? 1 : texture.maxTwo;
        int startOne = (int) Math.floor(min(polygon, one) + EPSILON);
        int startTwo = (int) Math.floor(min(polygon, two) + EPSILON);
        int endOne = Math.max(startOne + 1, (int) Math.ceil(max(polygon, one) - EPSILON));
        int endTwo = Math.max(startTwo + 1, (int) Math.ceil(max(polygon, two) - EPSILON));
        for (int tileOne = startOne; tileOne < endOne; tileOne++)
            for (int tileTwo = startTwo; tileTwo < endTwo; tileTwo++) {
                float[] part = clip(polygon, one, tileOne + boundMinOne, false);
                part = clip(part, one, tileOne + boundMaxOne, true);
                part = clip(part, two, tileTwo + boundMinTwo, false);
                part = clip(part, two, tileTwo + boundMaxTwo, true);
                if (part != null)
                    emitQuads(out, box, facing, state, quad, texture, part, -tileOne, 1, -tileTwo, 1);
            }
    }
    
    /** The position on the texture is offset + position * scale, for both axes of the face. */
    private static void emitQuads(QuadEmitter out, RenderBox box, Facing facing, StateQuads state, QuadView quad, FaceTexture texture, float[] polygon, float offsetOne, float scaleOne,
            float offsetTwo, float scaleTwo) {
        boolean translucent = ColorUtils.isTransparent(box.color) || quad.chunkLayer().translucent();
        int light = state.state.getLightEmission();
        int tint = box.color == ColorUtils.WHITE ? state.tint(quad.tintIndex()) : ColorUtils.WHITE; // Paint replaces the biome color, it is not mixed with it
        int last = polygon.length / 3 - 1;
        for (int i = 1; i < last; i += 2) {
            out.copyFrom(quad);
            for (int k = 0; k < 4; k++) {
                int index = (k == 0 ? 0 : Math.min(i + k - 1, last)) * 3;
                float posOne = offsetOne + polygon[index + texture.one] * scaleOne;
                float posTwo = offsetTwo + polygon[index + texture.two] * scaleTwo;
                out.pos(k, polygon[index], polygon[index + 1], polygon[index + 2]);
                out.uv(k, texture.u(posOne, posTwo), texture.v(posOne, posTwo));
            }
            if (quad.hasNormal(0)) { // Belongs to the face of the model, not to the one of the box, which might be a slope
                Vector3fc normal = out.faceNormal();
                for (int k = 0; k < 4; k++)
                    out.normal(k, normal);
            }
            
            out.multiplyColor(box.color);
            out.multiplyColor(tint);
            out.tintIndex(-1);
            
            if (translucent)
                out.chunkLayer(ChunkSectionLayer.TRANSLUCENT);
            out.itemRenderType(translucent ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet());
            out.itemGlintRenderType(translucent ? Sheets.translucentBlockItemGlintSheet() : Sheets.cutoutBlockItemGlintSheet());
            out.itemGlintSpecialRenderType(translucent ? Sheets.translucentBlockItemGlintSpecialSheet() : Sheets.cutoutBlockItemGlintSpecialSheet());
            
            if (box.emissive || state.state.emissiveRendering())
                out.emissive(true);
            else if (light > 0)
                out.minLightmap(LightCoordsUtil.pack(light, 0));
            if (quad.ambientOcclusion() == TriState.DEFAULT) // Depends on the block of the tile and not on the light of the whole block entity
                out.ambientOcclusion(light > 0 || out.emissive() ? TriState.FALSE : TriState.TRUE);
            out.shadeMode(ShadeMode.ENHANCED);
            
            // Covered faces are sorted out before, see BERenderManager
            out.cullFace(null);
            out.nominalFace(facing.toVanilla());
            out.emit();
        }
    }
    
    /** Cuts off everything above (or below) the limit. Keeps the order of the corners.
     * 
     * @return null if nothing is left */
    @Nullable
    private static float[] clip(@Nullable float[] polygon, int axis, float limit, boolean above) {
        if (polygon == null)
            return null;
        float sign = above ? 1 : -1;
        if (above ? max(polygon, axis) <= limit + EPSILON : min(polygon, axis) >= limit - EPSILON)
            return polygon;
        if (above ? min(polygon, axis) >= limit - EPSILON : max(polygon, axis) <= limit + EPSILON)
            return null;
        
        float[] result = new float[polygon.length + 3];
        int size = 0;
        int before = polygon.length - 3;
        for (int i = 0; i < polygon.length; i += 3) {
            float distBefore = (polygon[before + axis] - limit) * sign;
            float dist = (polygon[i + axis] - limit) * sign;
            if (distBefore < 0 && dist > 0 || distBefore > 0 && dist < 0) {
                if (size + 3 > result.length)
                    result = Arrays.copyOf(result, size + 3);
                float ratio = distBefore / (distBefore - dist);
                for (int j = 0; j < 3; j++)
                    result[size + j] = polygon[before + j] + (polygon[i + j] - polygon[before + j]) * ratio;
                result[size + axis] = limit;
                size += 3;
            }
            if (dist <= 0) {
                if (size + 3 > result.length)
                    result = Arrays.copyOf(result, size + 3);
                System.arraycopy(polygon, i, result, size, 3);
                size += 3;
            }
            before = i;
        }
        return size < 9 ? null : Arrays.copyOf(result, size);
    }
    
    private static float min(float[] polygon, int axis) {
        float min = polygon[axis];
        for (int i = axis + 3; i < polygon.length; i += 3)
            min = Math.min(min, polygon[i]);
        return min;
    }
    
    private static float max(float[] polygon, int axis) {
        float max = polygon[axis];
        for (int i = axis + 3; i < polygon.length; i += 3)
            max = Math.max(max, polygon[i]);
        return max;
    }
    
    private static float min(RenderBox box, int axis) {
        return axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ;
    }
    
    private static float max(RenderBox box, int axis) {
        return axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ;
    }
    
    /** Quads and tint of one block state, looked up once per {@link LittleMesh#emit}. */
    private static class StateQuads {
        
        final BlockState state;
        final MutableMesh mesh = Renderer.get().mutableMesh();
        private final BlockAndTintGetter level;
        private final BlockPos pos;
        private int facesOfBlock;
        private IntList tints;
        
        StateQuads(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            this.state = state;
            this.level = level;
            this.pos = pos != null ? pos : BlockPos.ZERO;
            
            if (state.getBlock() instanceof LiquidBlock)
                addFluid(Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state.getFluidState()));
            else
                Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).emitQuads(mesh.emitter(), view(), this.pos, state, RandomSource.createThreadLocalInstance(state
                        .getSeed(this.pos)), x -> false);
            
            mesh.forEach(quad -> {
                if (quad.cullFace() != null)
                    facesOfBlock |= 1 << quad.cullFace().ordinal();
            });
        }
        
        private BlockAndTintGetter view() {
            return level != null ? level : BlockAndTintGetter.EMPTY;
        }
        
        /** Vanilla draws fluids without a block model, tiles use a full block out of the same sprites. */
        private void addFluid(FluidModel model) {
            QuadEmitter emitter = mesh.emitter();
            for (Direction direction : Direction.values()) {
                emitter.square(direction, 0, 0, 1, 1, 0);
                emitter.cullFace(direction);
                if (direction.getAxis().isVertical()) {
                    emitter.uvUnitSquare();
                    emitter.materialBake(model.stillMaterial(), MutableQuadView.BAKE_NORMALIZED);
                } else { // Only a quarter of the flowing sprite is used per block
                    emitter.uv(0, 0, 0).uv(1, 0, 0.5F).uv(2, 0.5F, 0.5F).uv(3, 0.5F, 0);
                    emitter.materialBake(model.flowingMaterial(), MutableQuadView.BAKE_NORMALIZED);
                }
                emitter.chunkLayer(model.layer());
                if (model.tintSource() != null) {
                    int color = level != null ? model.tintSource().colorInWorld(state, level, pos) : DEFAULT_WATER_COLOR;
                    emitter.color(color, color, color, color);
                }
                emitter.emit();
            }
        }
        
        /** @return null if the quad is not used. Quads without a cull face are inside of the block, they only count if the model has nothing else to offer for this side. */
        @Nullable
        Facing facing(QuadView quad) {
            if (quad.cullFace() != null)
                return Facing.get(quad.cullFace());
            return (facesOfBlock & 1 << quad.lightFace().ordinal()) == 0 ? Facing.get(quad.lightFace()) : null;
        }
        
        int tint(int index) {
            if (index < 0)
                return ColorUtils.WHITE;
            if (tints == null) {
                tints = new IntArrayList();
                var sources = Minecraft.getInstance().getBlockColors().getTintSources(state);
                for (var source : sources)
                    tints.add(level != null ? source.colorInWorld(state, level, pos) : source.color(state));
                var factory = sources.isEmpty() ? BlockColorRegistry.getFactory(state) : null;
                if (factory != null)
                    factory.collect(state, view(), pos, tints);
            }
            return index < tints.size() ? tints.getInt(index) : ColorUtils.WHITE;
        }
    }
    
    /** Texture coordinates of a quad as a linear function of the position on the block face. */
    private record FaceTexture(int one, int two, float minOne, float minTwo, float maxOne, float maxTwo, float u, float uOne, float uTwo, float v, float vOne, float vTwo) {
        
        @Nullable
        static FaceTexture of(QuadView quad, Facing facing) {
            int one = facing.getUAxis().ordinal();
            int two = facing.getVAxis().ordinal();
            float startOne = quad.posByIndex(0, one);
            float startTwo = quad.posByIndex(0, two);
            float edge1One = quad.posByIndex(1, one) - startOne;
            float edge1Two = quad.posByIndex(1, two) - startTwo;
            float edge3One = quad.posByIndex(3, one) - startOne;
            float edge3Two = quad.posByIndex(3, two) - startTwo;
            float det = edge1One * edge3Two - edge3One * edge1Two;
            if (Math.abs(det) < 1.0E-6F) // Not visible from this side
                return null;
            
            float u1 = quad.u(1) - quad.u(0);
            float u3 = quad.u(3) - quad.u(0);
            float v1 = quad.v(1) - quad.v(0);
            float v3 = quad.v(3) - quad.v(0);
            float uOne = (u1 * edge3Two - u3 * edge1Two) / det;
            float uTwo = (u3 * edge1One - u1 * edge3One) / det;
            float vOne = (v1 * edge3Two - v3 * edge1Two) / det;
            float vTwo = (v3 * edge1One - v1 * edge3One) / det;
            
            float minOne = startOne;
            float minTwo = startTwo;
            float maxOne = startOne;
            float maxTwo = startTwo;
            for (int i = 1; i < 4; i++) {
                minOne = Math.min(minOne, quad.posByIndex(i, one));
                minTwo = Math.min(minTwo, quad.posByIndex(i, two));
                maxOne = Math.max(maxOne, quad.posByIndex(i, one));
                maxTwo = Math.max(maxTwo, quad.posByIndex(i, two));
            }
            return new FaceTexture(one, two, minOne, minTwo, maxOne, maxTwo, quad.u(0) - startOne * uOne - startTwo * uTwo, uOne, uTwo, quad.v(0) - startOne * vOne - startTwo * vTwo,
                    vOne, vTwo);
        }
        
        float u(float posOne, float posTwo) {
            return u + posOne * uOne + posTwo * uTwo;
        }
        
        float v(float posOne, float posTwo) {
            return v + posOne * vOne + posTwo * vTwo;
        }
    }
}
