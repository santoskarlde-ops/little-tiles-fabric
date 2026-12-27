package team.creative.littletiles.mixin.common.level;

import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.creativecore.common.util.math.box.ABB;
import team.creative.creativecore.common.util.math.box.BoxesVoxelShape;

/** The shapes of animations are only roughly checked against the box, so they need a precise test */
@Mixin(Level.class)
public abstract class LevelMixin implements LevelAccessor {
    
    @Override
    public boolean noBlockCollision(@Nullable Entity entity, AABB bb, boolean alwaysCollideWithFluids) {
        for (VoxelShape shape : alwaysCollideWithFluids ? this.getBlockAndLiquidCollisions(entity, bb) : this.getBlockCollisions(entity, bb))
            if (shape instanceof BoxesVoxelShape boxes ? boxes.intersectsWith(bb) : !shape.isEmpty())
                return false;
        return true;
    }
    
    @Override
    public Optional<Vec3> findFreePosition(@Nullable Entity entity, VoxelShape allowedCenters, Vec3 preferredCenter, double sizeX, double sizeY, double sizeZ) {
        if (allowedCenters.isEmpty())
            return Optional.empty();
        
        AABB area = allowedCenters.bounds().inflate(sizeX, sizeY, sizeZ);
        VoxelShape collisions = StreamSupport.stream(this.getBlockCollisions(entity, area).spliterator(), false).filter(shape -> this.getWorldBorder() == null || this
                .getWorldBorder().isWithinBounds(shape.bounds())).flatMap(shape -> littletiles$boxes(shape, area)).map(bb -> bb.inflate(sizeX / 2.0, sizeY / 2.0, sizeZ / 2.0))
                .map(Shapes::create).reduce(Shapes.empty(), Shapes::or);
        return Shapes.join(allowedCenters, collisions, BooleanOp.ONLY_FIRST).closestPointTo(preferredCenter);
    }
    
    private static Stream<AABB> littletiles$boxes(VoxelShape shape, AABB area) {
        if (shape instanceof BoxesVoxelShape boxes)
            return boxes.boxes.stream().filter(x -> x.intersectsPrecise(area)).map(ABB::toVanilla);
        return shape.toAabbs().stream();
    }
    
}
