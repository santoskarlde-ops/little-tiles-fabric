package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Plants can grow on tiles if they fill the top of the block */
@Mixin(VegetationBlock.class)
public class TilesVegetationMixin {
    
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true, require = 1)
    private void littletiles$canSurvive(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).getBlock() instanceof BlockTile block)
            info.setReturnValue(block.canSustainPlant(level, below));
    }
    
}
