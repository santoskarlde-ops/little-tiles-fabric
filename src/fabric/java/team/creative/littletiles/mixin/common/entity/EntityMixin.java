package team.creative.littletiles.mixin.common.entity;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import it.unimi.dsi.fastutil.floats.FloatArraySet;
import it.unimi.dsi.fastutil.floats.FloatArrays;
import it.unimi.dsi.fastutil.floats.FloatSet;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.creativecore.common.util.math.box.BoxesVoxelShape;
import team.creative.creativecore.common.util.math.box.OBB;
import team.creative.creativecore.common.util.type.list.SingletonList;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.compat.creativecore.VecOriginPose;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.math.vec.LittleHitResult;
import team.creative.littletiles.fabric.common.CollidedShapes;

@Mixin(Entity.class)
public abstract class EntityMixin {
    
    @Unique
    private Entity asEntity() {
        return (Entity) (Object) this;
    }
    
    /** An animation which moved this tick has already set its old position */
    @Inject(method = "setOldPosAndRot()V", require = 1, cancellable = true, at = @At("HEAD"))
    private void littletiles$setOldPosAndRot(CallbackInfo info) {
        if (asEntity() instanceof LittleEntity e && e.tickedAlready)
            info.cancel();
    }
    
    /** An entity standing on or pushed by an animation keeps the speed of the animation instead of being stopped */
    @WrapOperation(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;restituteMovementAfterCollisions(Lnet/minecraft/world/level/block/state/BlockState;ZZLnet/minecraft/world/phys/Vec3;)V"))
    private void littletiles$keepAnimationSpeed(Entity entity, BlockState effectState, boolean xCollision, boolean zCollision, Vec3 movement, Operation<Void> original) {
        Vec3 before = entity.getDeltaMovement();
        original.call(entity, effectState, xCollision, zCollision, movement);
        if (xCollision)
            littletiles$applyAnimationSpeed(Direction.Axis.X, before);
        if (entity.verticalCollision)
            littletiles$applyAnimationSpeed(Direction.Axis.Y, before);
        if (zCollision)
            littletiles$applyAnimationSpeed(Direction.Axis.Z, before);
    }
    
    @Unique
    private void littletiles$applyAnimationSpeed(Direction.Axis axis, Vec3 before) {
        LittleEntity animation = littletiles$collidedAnimation(axis);
        if (animation == null)
            return;
        double speed = animation.position().get(axis) - new Vec3(animation.xo, animation.yo, animation.zo).get(axis);
        double old = before.get(axis);
        if (speed != 0 && (old < 0 ? old < speed : old > speed))
            asEntity().setDeltaMovement(asEntity().getDeltaMovement().with(axis, speed));
    }
    
    @Unique
    @Nullable
    private LittleEntity littletiles$collidedAnimation(Direction.Axis axis) {
        if (!(CollidedShapes.get(axis) instanceof BoxesVoxelShape shape) || !(shape.boxes.getFirst() instanceof OBB obb))
            return null;
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(asEntity().level());
        if (handler != null)
            for (LittleEntity animation : handler.entities)
                if (animation.getOrigin() == obb.origin)
                    return animation;
        return null;
    }
    
    @Inject(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V", require = 1, at = @At("RETURN"))
    private void littletiles$moveEnd(MoverType type, Vec3 motion, CallbackInfo info) {
        CollidedShapes.clear();
    }
    
    @Inject(method = "pick(DFZ)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"), cancellable = true, require = 1)
    private void littletiles$pick(double range, float partialTicks, boolean withLiquids, CallbackInfoReturnable<HitResult> info) {
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(asEntity().level());
        if (handler == null)
            return;
        Vec3 pos = asEntity().getEyePosition(partialTicks);
        Vec3 look = pos.add(asEntity().getViewVector(partialTicks).scale(range));
        LittleHitResult hit = handler.getHit(pos, look, pos.distanceTo(info.getReturnValue().getLocation()), partialTicks);
        if (hit != null)
            info.setReturnValue(hit);
    }
    
    @WrapOperation(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;collectCandidateStepUpHeights(Lnet/minecraft/world/phys/AABB;Ljava/util/List;FF)[F"), require = 1)
    private float[] littletiles$collectCandidateStepUpHeights(AABB bb, List<VoxelShape> list, float maxStepHeight, float yMotion, Operation<float[]> original, @Local(
            argsOnly = true) Vec3 motion) {
        List<VoxelShape> remaining = null;
        boolean found = false;
        int i = 0;
        FloatSet floatset = new FloatArraySet(4);
        SingletonList<VoxelShape> temp = null;
        double maxStepUp = -1;
        
        while (i < list.size()) {
            if (list.get(i) instanceof BoxesVoxelShape b && b.requiresAdvancedEntityStep()) {
                if (temp == null)
                    temp = new SingletonList<>(null);
                temp.setElement(b);
                
                // Implement the old way to check how high a step should be. This is done by moving the player box up the maximum step height, then moving it horizontal.
                // At the end the box is moved down again, the remaining height is the optimal step height. If it is zero it will be ignored (because in that case a step up has no effect).
                AABB stepBB = bb.move(0, maxStepHeight, 0);
                double movedX = motion.x;
                double movedZ = motion.z;
                
                boolean zFirst = Math.abs(movedX) < Math.abs(movedZ);
                if (zFirst && movedZ != 0) {
                    movedZ = Shapes.collide(Direction.Axis.Z, stepBB, temp, movedZ);
                    if (movedZ != 0)
                        stepBB = stepBB.move(0, 0, movedZ);
                }
                
                if (movedX != 0) {
                    movedX = Shapes.collide(Direction.Axis.X, stepBB, temp, movedX);
                    if (movedX != 0)
                        stepBB = stepBB.move(movedX, 0, 0);
                }
                
                if (!zFirst && movedZ != 0) {
                    movedZ = Shapes.collide(Direction.Axis.Z, stepBB, temp, movedZ);
                    if (movedZ != 0)
                        stepBB = stepBB.move(0, 0, movedZ);
                }
                
                if (movedX != 0 || movedZ != 0) {
                    double movedY = Shapes.collide(Direction.Axis.Y, stepBB, temp, -maxStepHeight) + maxStepHeight;
                    if (movedY > 0)
                        maxStepUp = Math.max(maxStepUp, movedY);
                }
                
                if (!found && remaining == null && i > 0) {
                    remaining = new ArrayList<>();
                    for (int j = 0; j < i; j++)
                        remaining.add(list.get(j));
                }
                
                found = true;
            } else if (found) {
                if (remaining == null)
                    remaining = new ArrayList<>();
                remaining.add(list.get(i));
            }
            i++;
        }
        
        if (!found || remaining != null) {
            float[] result = original.call(bb, remaining == null ? list : remaining, maxStepHeight, yMotion);
            for (int j = 0; j < result.length; j++)
                floatset.add(result[j]);
        }
        
        if (found && maxStepUp != -1)
            floatset.add((float) maxStepUp);
        float[] afloat = floatset.toFloatArray();
        FloatArrays.unstableSort(afloat);
        return afloat;
    }
    
    @Shadow
    protected abstract void onInsideBlock(BlockState state);
    
    @Shadow
    protected abstract boolean isAffectedByBlocks();
    
    @Inject(method = "checkInsideBlocks(Ljava/util/List;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;)V", require = 1, at = @At("HEAD"))
    private void littletiles$checkInsideAnimations(CallbackInfo info, @Local(argsOnly = true) InsideBlockEffectApplier.StepBasedCollector effectCollector) {
        if (!LittleTiles.CONFIG.general.checkCollisionListenerForAnimations || !isAffectedByBlocks())
            return;
        
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(asEntity().level());
        if (handler == null)
            return;
        
        for (LittleEntity animation : handler.find(asEntity().getBoundingBox())) {
            if (animation == asEntity() || !animation.checkEntityInside(asEntity()))
                continue;
            
            var bb = VecOriginPose.of(animation.getOrigin()).transformInverse(asEntity().getBoundingBox());
            Level level = (Level) animation.getSubLevel();
            BlockPos min = BlockPos.containing(bb.minX + 1.0E-7, bb.minY + 1.0E-7, bb.minZ + 1.0E-7);
            BlockPos max = BlockPos.containing(bb.maxX - 1.0E-7, bb.maxY - 1.0E-7, bb.maxZ - 1.0E-7);
            if (!level.hasChunksAt(min, max))
                continue;
            
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (!asEntity().isAlive())
                    return;
                
                BlockState state = level.getBlockState(pos);
                if (state.isAir())
                    continue;
                try {
                    effectCollector.advanceStep(0);
                    state.entityInside(level, pos, asEntity(), effectCollector, true);
                    this.onInsideBlock(state);
                } catch (Throwable throwable) {
                    CrashReport report = CrashReport.forThrowable(throwable, "Colliding entity with block");
                    CrashReportCategory.populateBlockDetails(report.addCategory("Block being collided with"), level, pos, state);
                    throw new ReportedException(report);
                }
            }
        }
    }
    
}
