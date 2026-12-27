package team.creative.littletiles.common.math.vec;

import team.creative.littletiles.common.compat.creativecore.VecOriginPose;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import team.creative.creativecore.common.level.ISubLevel;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.level.little.LittleSubLevel;

public class LittleHitResult extends EntityHitResult {
    
    public final HitResult hit;
    public final LittleSubLevel level;
    
    public LittleHitResult(Entity entity, HitResult result, LittleSubLevel level) {
        super(entity, VecOriginPose.of(level.getOrigin()).transform(result.getLocation())); // Vanilla uses the location to check the reach of the player
        this.hit = result;
        this.level = level;
    }
    
    public boolean isBlock() {
        return hit instanceof BlockHitResult;
    }
    
    public boolean isEntity() {
        return hit instanceof EntityHitResult;
    }
    
    public BlockHitResult asBlockHit() {
        return (BlockHitResult) hit;
    }
    
    public EntityHitResult asEntityHit() {
        return (EntityHitResult) hit;
    }
    
    public LittleEntity getHolder() {
        if (level instanceof ISubLevel)
            return (LittleEntity) level.getHolder();
        return null;
    }
    
    public Vec3 getRealLocation(float partialTick) {
        return VecOriginPose.of(level.getOrigin(), partialTick).transform(hit.getLocation());
    }
    
}
