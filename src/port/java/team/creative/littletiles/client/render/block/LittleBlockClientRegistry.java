package team.creative.littletiles.client.render.block;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.block.LittleBlock;
import team.creative.littletiles.client.render.tile.LittleMesh;

@Environment(EnvType.CLIENT)
public class LittleBlockClientRegistry {
    
    private static final Map<LittleBlock, Boolean> GUI_TRANSLUCENT = Collections.synchronizedMap(new HashMap<>());
    
    private static final BlockTintSource WATER_TINT = new BlockTintSource() {
        
        @Override
        public int color(BlockState state) {
            return LittleMesh.DEFAULT_WATER_COLOR;
        }
        
        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            return ColorUtils.setAlpha(BiomeColors.getAverageWaterColor(level, pos), 255);
        }
    };
    
    /** Models, renderers and colors of all blocks. Has to be called once when the client starts. */
    public static void register() {
        ModelLoadingPlugin.register(context -> {
            clearCache();
            LittleTilesBlockModel model = new LittleTilesBlockModel();
            for (Block block : List.of(LittleTilesRegistry.BLOCK_TILES.value(), LittleTilesRegistry.BLOCK_TILES_TICKING.value(), LittleTilesRegistry.BLOCK_TILES_RENDERED.value(),
                LittleTilesRegistry.BLOCK_TILES_TICKING_RENDERED.value()))
                context.registerBlockStateResolver(block, x -> block.getStateDefinition().getPossibleStates().forEach(state -> x.setModel(state, model)));
        });
        BlockEntityRenderers.register(LittleTilesRegistry.BE_TILES_TYPE_RENDERED.value(), x -> new BETilesRenderer());
        BlockColorRegistry.register(List.of(WATER_TINT), LittleTilesRegistry.WATER.value(), LittleTilesRegistry.FLOWING_WATER.value());
    }
    
    /** @return whether the texture itself is translucent */
    public static boolean isTranslucent(BlockState state) {
        var models = Minecraft.getInstance().getModelManager();
        if (state.getBlock() instanceof LiquidBlock)
            return models.getFluidStateModelSet().get(state.getFluidState()).layer().translucent();
        return models.getBlockStateModelSet().get(state).hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT);
    }
    
    public static boolean isTranslucentInGui(LittleBlock block) {
        return GUI_TRANSLUCENT.computeIfAbsent(block, x -> !x.shouldUseStateForRenderType() || isTranslucent(x.getState()));
    }
    
    public static void clearCache() {
        GUI_TRANSLUCENT.clear();
    }
    
}
