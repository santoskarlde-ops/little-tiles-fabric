package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Breaking a tile block never removes the entire block, the client sends an action which removes the tile, see {@link BlockTile#destroyClient} */
@Mixin(ServerPlayerGameMode.class)
public class TilesServerBreakMixin {
    
    @WrapOperation(method = "destroyBlock", require = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean littletiles$removeBlock(ServerLevel level, BlockPos pos, boolean movedByPiston, Operation<Boolean> original) {
        return !(level.getBlockState(pos).getBlock() instanceof BlockTile) && original.call(level, pos, movedByPiston);
    }
    
}
