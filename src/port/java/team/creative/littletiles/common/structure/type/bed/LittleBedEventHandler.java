package team.creative.littletiles.common.structure.type.bed;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.util.EventResult;
import net.minecraft.world.entity.LivingEntity;

public class LittleBedEventHandler {
    
    public static void register() {
        // Vanilla wakes everybody up who is not lying on a bed block
        EntitySleepEvents.ALLOW_BED.register((entity, pos, state, vanillaResult) -> getBed(entity) != null ? EventResult.ALLOW : EventResult.PASS);
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, pos, direction) -> {
            LittleBed bed = getBed(entity);
            return bed != null ? bed.getBedDirection() : direction;
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> leaveBed(entity));
        ServerPlayerEvents.LEAVE.register(LittleBedEventHandler::leaveBed);
    }
    
    private static LittleBed getBed(LivingEntity entity) {
        return entity instanceof ILittleBedPlayerExtension player ? player.getBed() : null;
    }
    
    private static void leaveBed(LivingEntity entity) {
        LittleBed bed = getBed(entity);
        if (bed == null)
            return;
        if (bed.getSleepingPlayer() != null)
            bed.wakeUp();
        ((ILittleBedPlayerExtension) entity).setBed(null);
    }
    
}
