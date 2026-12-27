package team.creative.littletiles.fabric.common;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Remembers which shape stopped the entity on each axis while it is moved. */
public final class CollidedShapes {
    
    private static final ThreadLocal<VoxelShape[]> COLLIDED = ThreadLocal.withInitial(() -> new VoxelShape[3]);
    
    private CollidedShapes() {}
    
    public static void set(Axis axis, VoxelShape shape) {
        COLLIDED.get()[axis.ordinal()] = shape;
    }
    
    @Nullable
    public static VoxelShape get(Axis axis) {
        return COLLIDED.get()[axis.ordinal()];
    }
    
    /** Has to be called after every move, otherwise the shapes keep an unloaded level in memory */
    public static void clear() {
        VoxelShape[] shapes = COLLIDED.get();
        shapes[0] = shapes[1] = shapes[2] = null;
    }
}
