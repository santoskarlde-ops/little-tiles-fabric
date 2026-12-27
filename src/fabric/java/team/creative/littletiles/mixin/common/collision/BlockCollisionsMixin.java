package team.creative.littletiles.mixin.common.collision;

import java.util.Iterator;
import java.util.function.BiFunction;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.littletiles.LittleTiles;

/** Adds the shapes of animations to the collisions of a level */
@Mixin(BlockCollisions.class)
public class BlockCollisionsMixin<T> {
    
    @Shadow
    @Final
    private BlockPos.MutableBlockPos pos;
    
    @Shadow
    @Final
    private BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider;
    
    @Unique
    private Iterator<VoxelShape> littletiles$extraShapes;
    
    @Inject(method = "computeNext", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Cursor3D;advance()Z"), cancellable = true, require = 1)
    private void littletiles$computeNext(CallbackInfoReturnable<T> info) {
        if (littletiles$extraShapes == null)
            return;
        if (littletiles$extraShapes.hasNext())
            info.setReturnValue(resultProvider.apply(this.pos, littletiles$extraShapes.next()));
        else
            littletiles$extraShapes = null;
    }
    
    @Inject(method = "<init>(Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/AABB;ZLjava/util/function/BiFunction;)V",
            at = @At("RETURN"), require = 1)
    private void littletiles$init(CollisionGetter getter, CollisionContext context, AABB box, boolean onlySuffocatingBlocks, BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider, CallbackInfo info) {
        if (onlySuffocatingBlocks || !(getter instanceof Level level))
            return;
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(level);
        if (handler == null)
            return;
        Entity entity = context instanceof EntityCollisionContext e ? e.getEntity() : null;
        Iterable<VoxelShape> shapes = handler.collisionExcept(entity, box, level);
        if (shapes == null)
            return;
        littletiles$extraShapes = shapes.iterator();
        // There is no block belonging to these shapes, callers asking for one get the block below the box
        this.pos.set(Mth.floor((box.minX + box.maxX) / 2), Mth.floor(box.minY), Mth.floor((box.minZ + box.maxZ) / 2));
    }
    
}
