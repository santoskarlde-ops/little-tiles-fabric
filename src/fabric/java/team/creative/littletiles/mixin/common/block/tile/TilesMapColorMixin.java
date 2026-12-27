package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.level.material.MapColor;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Maps show the biggest tile of a block */
@Mixin(BlockStateBase.class)
public class TilesMapColorMixin {
    
    @Inject(method = "getMapColor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/MapColor;", at = @At("HEAD"),
            cancellable = true, require = 1)
    private void littletiles$getMapColor(BlockGetter level, BlockPos pos, CallbackInfoReturnable<MapColor> info) {
        if (((BlockStateBase) (Object) this).getBlock() instanceof BlockTile block)
            info.setReturnValue(block.getMapColor(level, pos));
    }
    
}
