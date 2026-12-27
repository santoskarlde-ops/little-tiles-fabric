package team.creative.littletiles.mixin.common.entity;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.structure.type.bed.ILittleBedPlayerExtension;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    
    @Shadow
    private Optional<BlockPos> lastClimbablePos;
    
    @Inject(at = @At("HEAD"), method = "setPosToBed(Lnet/minecraft/core/BlockPos;)Z", cancellable = true, require = 1)
    private void littletiles$setPosToBed(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (this instanceof ILittleBedPlayerExtension b && b.setPositionToBed())
            info.setReturnValue(true);
    }
    
    /** Ladder tiles do not have to fill the block the feet are in, so every block the entity touches is checked */
    @Inject(at = @At("RETURN"), method = "onClimbable()Z", cancellable = true, require = 1)
    private void littletiles$onClimbable(CallbackInfoReturnable<Boolean> info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (info.getReturnValueZ() || entity.isSpectator())
            return;
        
        Level level = entity.level();
        AABB bb = entity.getBoundingBox().inflate(0.0001);
        MutableBlockPos pos = new MutableBlockPos();
        for (int y = Mth.floor(bb.minY); y < bb.maxY; y++)
            for (int x = Mth.floor(bb.minX); x < bb.maxX; x++)
                for (int z = Mth.floor(bb.minZ); z < bb.maxZ; z++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.getBlock() instanceof BlockTile block && block.isLadder(state, level, pos, entity)) {
                        this.lastClimbablePos = Optional.of(pos.immutable());
                        info.setReturnValue(true);
                        return;
                    }
                }
    }
    
}
