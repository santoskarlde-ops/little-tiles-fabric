package team.creative.littletiles.mixin.server.level;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import team.creative.littletiles.common.entity.LittleEntity;

/** Animations synchronize their physic state with their own packets */
@Mixin(ServerEntity.class)
public class ServerEntityMixin {
    
    @Shadow
    @Final
    private Entity entity;
    
    @Inject(method = "sendChanges()V", require = 1, cancellable = true, at = @At("HEAD"))
    private void littletiles$sendChanges(CallbackInfo info) {
        if (entity instanceof LittleEntity)
            info.cancel();
    }
    
}
