package team.creative.littletiles.mixin.client.block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Breaking a tile block only removes the tile the player is looking at */
@Mixin(MultiPlayerGameMode.class)
public class TilesClientBreakMixin {
    
    @WrapOperation(method = "destroyBlock", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean littletiles$setBlock(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (level.getBlockState(pos).getBlock() instanceof BlockTile)
            return BlockTile.destroyClient(level, pos, Minecraft.getInstance().player);
        return original.call(level, pos, state, flags);
    }
    
}
