package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Steps on a tile block sound and look like steps on its highest tile */
@Mixin(Entity.class)
public class TilesEntityMixin {
    
    @ModifyVariable(method = "walkingStepSound", at = @At("HEAD"), argsOnly = true, require = 1)
    private BlockState littletiles$walkingStepSound(BlockState state, @Local(argsOnly = true) BlockPos pos) {
        return BlockTile.getTopState(((Entity) (Object) this).level(), pos, state);
    }
    
    @WrapOperation(method = "spawnSprintParticle", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState littletiles$spawnSprintParticle(Level level, BlockPos pos, Operation<BlockState> original) {
        return BlockTile.getTopState(level, pos, original.call(level, pos));
    }
    
}
