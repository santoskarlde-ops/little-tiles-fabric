package team.creative.littletiles.client.render.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;

import javax.annotation.Nullable;

import org.joml.Matrix4f;

import com.google.common.collect.Sets;
import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.client.render.tile.LittleMesh;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.compat.creativecore.IOriginPose;
import team.creative.littletiles.common.compat.creativecore.VecOriginPose;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.level.little.LittleSubLevel;

/** Draws the sub level of an entity. Keeps one mesh per block until the block changes, light and position are looked up every frame.
 * Only used by the render thread, which is also the one that changes the blocks of a client level. */
@Environment(EnvType.CLIENT)
public class LittleEntityRenderManager {
    
    private static final Minecraft mc = Minecraft.getInstance();
    private static final Direction[] DIRECTIONS = Direction.values();
    
    public final LittleEntity entity;
    
    /** Whether the entity has been added to the current frame, see {@link team.creative.littletiles.client.level.LittleAnimationHandlerClient#extract}. */
    public boolean extracted;
    
    private final Long2ObjectMap<Mesh> meshes = new Long2ObjectOpenHashMap<>();
    private final LongSet dirtyBlocks = new LongOpenHashSet();
    private final LongSet dirtySections = new LongOpenHashSet();
    private boolean allDirty = true;
    
    /** Block entities which have a renderer */
    private final List<BlockEntity> blockEntities = new ArrayList<>();
    /** Encloses all blocks, null if there is nothing to render */
    private AABB blockBounds;
    
    private final Int2ObjectMap<BlockDestructionProgress> destroyingBlocks = new Int2ObjectOpenHashMap<>();
    private final Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress = new Long2ObjectOpenHashMap<>();
    private int ticks;
    
    public LittleEntityRenderManager(LittleEntity entity) {
        this.entity = entity;
    }
    
    public LittleSubLevel getLevel() {
        return entity.getSubLevel();
    }
    
    // ================Meshes================
    
    private void updateMeshes() {
        if (!allDirty && dirtyBlocks.isEmpty() && dirtySections.isEmpty())
            return;
        
        Level level = (Level) getLevel();
        if (allDirty) {
            allDirty = false;
            meshes.clear();
            for (ChunkAccess chunk : getLevel().chunks()) {
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++)
                    if (!sections[i].hasOnlyAir())
                        dirtySections.add(SectionPos.asLong(chunk.getPos().x(), chunk.getSectionYFromSectionIndex(i), chunk.getPos().z()));
            }
        }
        
        long[] sections = dirtySections.toLongArray();
        dirtySections.clear();
        long[] blocks = dirtyBlocks.toLongArray();
        dirtyBlocks.clear();
        
        BlockAndTintGetter view = new SubLevelView(level, entity.getRealLevel(), VecOriginPose.of(entity.getOrigin()));
        for (long section : sections) {
            SectionPos pos = SectionPos.of(section);
            for (BlockPos block : BlockPos.betweenClosed(pos.minBlockX(), pos.minBlockY(), pos.minBlockZ(), pos.maxBlockX(), pos.maxBlockY(), pos.maxBlockZ()))
                updateMesh(level, view, block.immutable());
        }
        for (long pos : blocks)
            updateMesh(level, view, BlockPos.of(pos));
        
        blockEntities.clear();
        for (ChunkAccess chunk : getLevel().chunks())
            if (chunk instanceof LevelChunk c)
                for (BlockEntity be : c.getBlockEntities().values())
                    if (mc.getBlockEntityRenderDispatcher().getRenderer(be) != null)
                        blockEntities.add(be);
                    
        blockBounds = null;
        for (LongIterator iterator = meshes.keySet().iterator(); iterator.hasNext();) {
            AABB box = new AABB(BlockPos.of(iterator.nextLong()));
            blockBounds = blockBounds == null ? box : blockBounds.minmax(box);
        }
    }
    
    private void updateMesh(Level level, BlockAndTintGetter view, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // shortcut: vanilla fluids of a sub level are not drawn (fluid tiles are), needed once LittleLevelEntity can be created outside of debugging
        Mesh mesh = state.getRenderShape() == RenderShape.MODEL ? bake(level, view, pos, state) : null;
        if (mesh == null || mesh.size() == 0)
            meshes.remove(pos.asLong());
        else
            meshes.put(pos.asLong(), mesh);
    }
    
    private static Mesh bake(Level level, BlockAndTintGetter view, BlockPos pos, BlockState state) {
        MutableMesh mesh = Renderer.get().mutableMesh();
        mc.getModelManager().getBlockStateModelSet().get(state).emitQuads(mesh.emitter(), view, pos, state, RandomSource.createThreadLocalInstance(state.getSeed(pos)),
            x -> x != null && !Block.shouldRenderFace(state, level.getBlockState(pos.relative(x)), x));
        if (state.getBlock() instanceof BlockTile)
            return mesh.immutableCopy();
        
        // Tint and offset are usually applied by the chunk builder
        MutableMesh result = Renderer.get().mutableMesh();
        QuadEmitter out = result.emitter();
        var tints = mc.getBlockColors().getTintSources(state);
        Vec3 offset = state.getOffset(pos);
        mesh.forEach(quad -> {
            out.copyFrom(quad);
            if (quad.tintIndex() >= 0 && quad.tintIndex() < tints.size())
                out.multiplyColor(ARGB.opaque(tints.get(quad.tintIndex()).colorInWorld(state, view, pos)));
            out.tintIndex(-1);
            for (int i = 0; i < 4; i++)
                out.pos(i, quad.x(i) + (float) offset.x, quad.y(i) + (float) offset.y, quad.z(i) + (float) offset.z);
            out.emit();
        });
        return result.immutableCopy();
    }
    
    public void unload() {
        meshes.clear();
        blockEntities.clear();
        blockBounds = null;
        allDirty = true;
    }
    
    /** Models or textures have been reloaded */
    public void allChanged() {
        allDirty = true;
    }
    
    /** Always rebuilds, because tiles can change without changing the state of the block. */
    private void setBlockDirty(BlockPos pos) {
        dirtyBlocks.add(pos.asLong());
        for (Direction direction : DIRECTIONS)
            dirtyBlocks.add(pos.relative(direction).asLong());
    }
    
    public void blockChanged(BlockGetter level, BlockPos pos, BlockState actualState, BlockState setState, int updateType) {
        setBlockDirty(pos);
    }
    
    public void setBlockDirty(BlockPos pos, BlockState actualState, BlockState setState) {
        setBlockDirty(pos);
    }
    
    public void setSectionDirtyWithNeighbors(int x, int y, int z) {
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++)
                for (int k = -1; k <= 1; k++)
                    setSectionDirty(x + i, y + j, z + k);
    }
    
    public void setSectionDirty(int x, int y, int z) {
        dirtySections.add(SectionPos.asLong(x, y, z));
    }
    
    // ================Destruction================
    
    public void clientTick() {
        this.ticks++;
        if (this.ticks % 20 == 0) {
            Iterator<BlockDestructionProgress> iterator = this.destroyingBlocks.values().iterator();
            
            while (iterator.hasNext()) {
                BlockDestructionProgress destruction = iterator.next();
                int i = (int) destruction.getUpdatedRenderTick();
                if (this.ticks - i > 400) {
                    iterator.remove();
                    this.removeProgress(destruction);
                }
            }
            
        }
    }
    
    public void destroyBlockProgress(int id, BlockPos pos, int progress) {
        if (progress >= 0 && progress < 10) {
            BlockDestructionProgress destruction = this.destroyingBlocks.get(id);
            if (destruction != null)
                this.removeProgress(destruction);
            
            if (destruction == null || !destruction.getPos().equals(pos)) {
                destruction = new BlockDestructionProgress(id, pos);
                this.destroyingBlocks.put(id, destruction);
            }
            
            destruction.setProgress(progress);
            destruction.updateTick(this.ticks);
            this.destructionProgress.computeIfAbsent(destruction.getPos().asLong(), (x) -> Sets.newTreeSet()).add(destruction);
        } else {
            BlockDestructionProgress destruction = this.destroyingBlocks.remove(id);
            if (destruction != null)
                this.removeProgress(destruction);
        }
        
    }
    
    private void removeProgress(BlockDestructionProgress destruction) {
        long i = destruction.getPos().asLong();
        Set<BlockDestructionProgress> set = this.destructionProgress.get(i);
        set.remove(destruction);
        if (set.isEmpty())
            this.destructionProgress.remove(i);
    }
    
    // ================Rendering================
    
    /** @return the box in the real level which contains everything that is drawn, including child animations */
    public AABB getRenderBounds(float partialTick) {
        updateMeshes();
        AABB box = blockBounds;
        for (BlockEntity be : blockEntities)
            if (be instanceof BETiles tiles && !be.isRemoved()) {
                AABB beBox = tiles.render.getRenderBoundingBox();
                box = box == null ? beBox : box.minmax(beBox);
            }
        
        box = box == null ? entity.getBoundingBox() : VecOriginPose.of(entity.getOrigin(), partialTick).transform(box).toVanilla();
        for (Entity child : getLevel().entities())
            if (child instanceof LittleEntity little && little.hasLoaded())
                box = box.minmax(little.getRenderManager().getRenderBounds(partialTick));
        return box;
    }
    
    /** Collects everything to draw the current state of the sub level.
     * 
     * @param base
     *            the pose used for {@link State#submit} has to have its origin at this position, keeps the numbers small far away from the center of the world
     * @param camera
     *            position in the real level, null if there is no camera and nothing should be skipped because of the distance
     * @param light
     *            used for everything, null to use the light of the real level */
    public State extract(Vec3 base, @Nullable Vec3 camera, @Nullable Integer light, float partialTick) {
        updateMeshes();
        
        State state = new State(base);
        Level realLevel = entity.getRealLevel();
        IOriginPose pose = VecOriginPose.of(entity.getOrigin(), partialTick);
        
        for (Long2ObjectMap.Entry<Mesh> entry : meshes.long2ObjectEntrySet()) {
            BlockPos pos = BlockPos.of(entry.getLongKey());
            SortedSet<BlockDestructionProgress> progress = destructionProgress.get(entry.getLongKey());
            state.blocks.add(new BlockMesh(pos, entry.getValue(), light != null ? light : lightAt(realLevel, pose, pos), progress == null || progress.isEmpty() ? -1 : progress.last()
                    .getProgress()));
        }
        
        Vec3 localCamera = camera != null ? pose.transformInverse(camera) : null;
        for (BlockEntity be : blockEntities)
            if (!be.isRemoved()) {
                BlockEntityRenderState beState = extract(be, localCamera != null ? localCamera : Vec3.atCenterOf(be.getBlockPos()), light != null ? light : lightAt(realLevel, pose, be
                        .getBlockPos()), partialTick);
                if (beState != null)
                    state.blockEntities.add(beState);
            }
        
        for (Entity child : getLevel().entities())
            if (child instanceof LittleEntity little && little.hasLoaded())
                state.children.add(new Child(VecOriginPose.of(little.getOrigin(), partialTick).transform(base.x, base.y, base.z), little.getRenderManager().extract(base, camera, light,
                    partialTick)));
        return state;
    }
    
    @Nullable
    private static <E extends BlockEntity, S extends BlockEntityRenderState> S extract(E be, Vec3 camera, int light, float partialTick) {
        BlockEntityRenderer<E, S> renderer = mc.getBlockEntityRenderDispatcher().getRenderer(be);
        if (renderer == null || !renderer.shouldRender(be, camera))
            return null;
        S state = renderer.createRenderState();
        renderer.extractRenderState(be, state, partialTick, camera, null);
        state.lightCoords = light; // The sub level itself has no light
        return state;
    }
    
    private static int lightAt(Level level, IOriginPose pose, BlockPos pos) {
        BlockPos realPos = BlockPos.containing(pose.transform(Vec3.atCenterOf(pos)));
        if (!level.getBlockState(realPos).isSolidRender())
            return LightCoordsUtil.getLightCoords(level, realPos);
        
        int light = 0; // It moved into a wall, which would make it completely dark
        for (Direction direction : DIRECTIONS)
            light = LightCoordsUtil.max(light, LightCoordsUtil.getLightCoords(level, realPos.relative(direction)));
        return light;
    }
    
    /** Draws the sub level in its own coordinates. The transformation of the entity (see {@link VecOriginPose}) has to be applied by the caller.
     * Does not need a camera, so it can be used in a gui. */
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, float partialTick) {
        extract(Vec3.ZERO, null, light, partialTick).submit(pose, collector, 0, new CameraRenderState());
    }
    
    private record BlockMesh(BlockPos pos, Mesh mesh, int light, int progress) {}
    
    private record Child(Matrix4f transform, State state) {}
    
    /** Everything required to draw a sub level, independent of the level itself. */
    public static class State {
        
        private final Vec3 base;
        private final List<BlockMesh> blocks = new ArrayList<>();
        private final List<BlockEntityRenderState> blockEntities = new ArrayList<>();
        private final List<Child> children = new ArrayList<>();
        
        private State(Vec3 base) {
            this.base = base;
        }
        
        public void submit(PoseStack pose, SubmitNodeCollector collector, int outlineColor, CameraRenderState camera) {
            for (BlockMesh block : blocks) {
                pose.pushPose();
                translate(pose, block.pos);
                LittleMesh.submit(pose, collector, block.mesh, block.light, OverlayTexture.NO_OVERLAY, outlineColor);
                if (block.progress >= 0) {
                    boolean[] translucent = new boolean[1];
                    block.mesh.forEach(quad -> translucent[0] |= quad.chunkLayer().translucent());
                    collector.submitBreakingBlockModel(pose, List.of(), block.mesh, block.progress, translucent[0]);
                }
                pose.popPose();
            }
            
            for (BlockEntityRenderState be : blockEntities) {
                pose.pushPose();
                translate(pose, be.blockPos);
                mc.getBlockEntityRenderDispatcher().submit(be, pose, collector, camera);
                pose.popPose();
            }
            
            for (Child child : children) {
                pose.pushPose();
                pose.mulPose(child.transform);
                child.state.submit(pose, collector, outlineColor, camera);
                pose.popPose();
            }
        }
        
        private void translate(PoseStack pose, BlockPos pos) {
            pose.translate(pos.getX() - base.x, pos.getY() - base.y, pos.getZ() - base.z);
        }
        
    }
    
    /** The blocks of the sub level with the light and the biomes of the place it is located at. */
    private record SubLevelView(Level level, Level realLevel, IOriginPose pose) implements BlockAndTintGetter {
        
        @Override
        public CardinalLighting cardinalLighting() {
            return realLevel instanceof BlockAndTintGetter getter ? getter.cardinalLighting() : CardinalLighting.DEFAULT;
        }
        
        @Override
        public LevelLightEngine getLightEngine() {
            return realLevel.getLightEngine();
        }
        
        @Override
        public int getBlockTint(BlockPos pos, ColorResolver color) {
            return realLevel instanceof BlockAndTintGetter getter ? getter.getBlockTint(BlockPos.containing(pose.transform(Vec3.atCenterOf(pos))), color) : -1;
        }
        
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return level.getBlockEntity(pos);
        }
        
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return level.getBlockState(pos);
        }
        
        @Override
        public FluidState getFluidState(BlockPos pos) {
            return level.getFluidState(pos);
        }
        
        @Override
        public int getHeight() {
            return level.getHeight();
        }
        
        @Override
        public int getMinY() {
            return level.getMinY();
        }
        
    }
    
}
