package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Friction and landing effects depend on the tiles the entity is standing on */
@Mixin(LivingEntity.class)
public class TilesLivingEntityMixin {
    
    @WrapOperation(method = "travelInAir", require = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float littletiles$getFriction(Block block, Operation<Float> original, @Local BlockPos pos) {
        LivingEntity entity = (LivingEntity) (Object) this;
        return block instanceof BlockTile tiles ? tiles.getFriction(entity.level(), pos, entity) : original.call(block);
    }
    
    @WrapOperation(method = "playBlockFallSound", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState littletiles$playBlockFallSound(Level level, BlockPos pos, Operation<BlockState> original) {
        return BlockTile.getTopState(level, pos, original.call(level, pos));
    }
    
    @WrapOperation(method = "checkFallDamage", require = 1, at = @At(value = "NEW",
            target = "(Lnet/minecraft/core/particles/ParticleType;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/particles/BlockParticleOption;"))
    private BlockParticleOption littletiles$landingParticles(ParticleType<BlockParticleOption> type, BlockState state, Operation<BlockParticleOption> original, @Local(
            argsOnly = true) BlockPos pos) {
        return original.call(type, BlockTile.getTopState(((LivingEntity) (Object) this).level(), pos, state));
    }
    
}
