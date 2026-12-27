package team.creative.littletiles.client.render.level.transition;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;

/** The chunk sections are rebuilt asynchronously, so an animation that turned into blocks would be invisible for a few frames. Its last state is drawn until then.
 * There is nothing to do the other way around, the entity is already there when the blocks are removed. */
@Environment(EnvType.CLIENT)
public class LittleLevelTransitionManagerClient {
    
    // shortcut: fixed time instead of waiting for the sections, use the state of the section meshes if the blocks appear too late on slow computers
    private static final int VISIBLE_TICKS = 3;
    
    private static final Minecraft mc = Minecraft.getInstance();
    private static final List<EntityRemains> REMAINS = new ArrayList<>();
    
    public static void queue(LittleAnimationEntity entity) {
        // Sub levels rebuild their meshes before the next frame
        if (entity.level() == mc.level && entity.hasLoaded())
            REMAINS.add(new EntityRemains(mc.getEntityRenderDispatcher().extractEntity(entity, 1)));
    }
    
    public static void tick() {
        REMAINS.removeIf(x -> --x.ticksLeft <= 0);
    }
    
    public static void extract(LevelRenderState state) {
        for (EntityRemains remains : REMAINS)
            state.entityRenderStates.add(remains.state);
    }
    
    public static void unload() {
        REMAINS.clear();
    }
    
    public static Entity findEntity(UUID uuid) {
        Entity target = LittleTiles.ANIMATION_HANDLERS.find(true, uuid);
        if (target != null)
            return target;
        
        target = mc.level.getEntity(uuid);
        if (target != null)
            return target;
        
        for (LittleEntity<?> entity : LittleTilesClient.ANIMATION_HANDLER.entities) {
            if (!entity.hasLoaded())
                continue;
            target = entity.getSubLevel().getEntityGetter().get(uuid);
            if (target != null)
                return target;
        }
        
        return null;
    }
    
    private static class EntityRemains {
        
        private final EntityRenderState state;
        private int ticksLeft = VISIBLE_TICKS;
        
        private EntityRemains(EntityRenderState state) {
            this.state = state;
        }
    }
    
}
