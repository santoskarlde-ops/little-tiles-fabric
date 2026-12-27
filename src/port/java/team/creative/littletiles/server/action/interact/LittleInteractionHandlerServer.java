package team.creative.littletiles.server.action.interact;

import java.util.HashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.action.LittleInteraction;

public class LittleInteractionHandlerServer {
    
    /** Runs before the listeners of other mods, so that they never see a click LittleTiles already handled */
    private static final Identifier FIRST = Identifier.fromNamespaceAndPath(LittleTiles.MODID, "first");
    
    /** Set while protection mods are asked through the callbacks, LittleTiles' own listener must not answer in their place */
    public static boolean checkingProtection;
    
    public LittleInteractionHandlerServer() {
        first(UseEntityCallback.EVENT, (player, level, hand, entity, hit) -> cancelIfInteracting(player));
        first(UseBlockCallback.EVENT, (player, level, hand, hit) -> cancelIfInteracting(player));
        first(UseItemCallback.EVENT, (player, level, hand) -> cancelIfInteracting(player));
        first(AttackBlockCallback.EVENT, (player, level, hand, pos, direction) -> cancelIfInteracting(player));
        ServerPlayerEvents.LEAVE.register(interactions::remove);
    }
    
    private static <T> void first(Event<T> event, T listener) {
        event.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        event.register(FIRST, listener);
    }
    
    protected final HashMap<Player, LittleInteraction> interactions = new HashMap<>();
    
    public void start(Player player, int index, boolean rightclick) {
        interactions.put(player, new LittleInteraction(index, rightclick));
    }
    
    public void end(Player player, int index) {
        LittleInteraction interaction = interactions.get(player);
        if (interaction != null && interaction.index <= index)
            interactions.remove(player);
    }
    
    /** The callbacks are called on both sides, only the server keeps track of interactions */
    private InteractionResult cancelIfInteracting(Player player) {
        return !checkingProtection && !player.level().isClientSide() && interactions.containsKey(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
    
}
