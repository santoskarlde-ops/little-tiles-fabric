package team.creative.littletiles.mixin.common.collision;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.littletiles.fabric.common.CollidedShapes;

@Mixin(Shapes.class)
public class ShapesMixin {
    
    @WrapOperation(method = "collide(Lnet/minecraft/core/Direction$Axis;Lnet/minecraft/world/phys/AABB;Ljava/lang/Iterable;D)D", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/shapes/VoxelShape;collide(Lnet/minecraft/core/Direction$Axis;Lnet/minecraft/world/phys/AABB;D)D"))
    private static double littletiles$collide(VoxelShape shape, Direction.Axis axis, AABB bb, double value, Operation<Double> original) {
        double result = original.call(shape, axis, bb, value);
        if (Math.abs(value) > Math.abs(result))
            CollidedShapes.set(axis, shape);
        return result;
    }
    
}
