package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import team.creative.littletiles.common.block.mc.BlockTile;

/** The explosion resistance depends on the tiles inside the block */
@Mixin(ExplosionDamageCalculator.class)
public class TilesExplosionMixin {
    
    @WrapOperation(method = "getBlockExplosionResistance", require = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getExplosionResistance()F"))
    private float littletiles$getExplosionResistance(Block block, Operation<Float> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos) {
        return block instanceof BlockTile tiles ? tiles.getExplosionResistance(level, pos) : original.call(block);
    }
    
}
