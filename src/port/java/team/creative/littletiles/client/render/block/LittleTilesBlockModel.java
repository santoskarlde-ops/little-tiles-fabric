package team.creative.littletiles.client.render.block;

import java.util.List;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.client.render.overlay.LittleTilesProfilerOverlay;
import team.creative.littletiles.client.render.tile.LittleMesh;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.common.block.entity.BETiles;

/** Draws the tiles of a block. There is nothing to bake, all it needs are the boxes the block entity provides, see {@link BETiles#getRenderData()}. */
@Environment(EnvType.CLIENT)
public class LittleTilesBlockModel implements BlockStateModel, BlockStateModel.UnbakedRoot {
    
    private static List<LittleRenderBox> boxes(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntityRenderData(pos) instanceof List<?> boxes ? (List<LittleRenderBox>) boxes : List.of();
    }
    
    private static BlockStateModel model(BlockState state) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
    }
    
    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest) {
        if (!LittleTilesProfilerOverlay.isActive()) {
            LittleMesh.emit(emitter, boxes(level, pos), level, pos);
            return;
        }
        long time = System.nanoTime();
        LittleMesh.emit(emitter, boxes(level, pos), level, pos);
        LittleTilesProfilerOverlay.finishBuildingCache(System.nanoTime() - time);
    }
    
    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        LittleRenderBox biggest = null;
        double volume = 0;
        for (LittleRenderBox box : boxes(level, pos)) {
            double boxVolume = (box.maxX - box.minX) * (box.maxY - box.minY) * (box.maxZ - box.minZ);
            if (box.state != null && boxVolume > volume) {
                biggest = box;
                volume = boxVolume;
            }
        }
        return biggest == null ? particleMaterial() : model(biggest.state).particleMaterial();
    }
    
    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        int flags = 0;
        for (LittleRenderBox box : boxes(level, pos))
            if (box.state != null) {
                flags |= model(box.state).materialFlags();
                if (ColorUtils.isTransparent(box.color) || LittleBlockClientRegistry.isTranslucent(box.state))
                    flags |= BakedQuad.FLAG_TRANSLUCENT;
            }
        return flags;
    }
    
    // Without a level there are no tiles
    
    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {}
    
    @Override
    public Material.Baked particleMaterial() {
        return model(Blocks.STONE.defaultBlockState()).particleMaterial();
    }
    
    @Override
    public int materialFlags() {
        return 0;
    }
    
    @Override
    public BlockStateModel bake(BlockState state, ModelBaker baker) {
        return this;
    }
    
    @Override
    public Object visualEqualityGroup(BlockState state) {
        return this;
    }
    
    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {}
    
}
