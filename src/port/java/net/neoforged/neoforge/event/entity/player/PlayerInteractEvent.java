package net.neoforged.neoforge.event.entity.player;

import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.common.util.TriState;

/** Outcome of a Fabric interaction callback in the shape LittleTiles' own click handling reads. */
public class PlayerInteractEvent {
    
    private InteractionResult result = InteractionResult.PASS;
    
    /** Fabric callbacks stop vanilla processing with any result other than PASS */
    public void cancelUnlessPass(InteractionResult result) {
        this.result = result;
    }
    
    public boolean isCanceled() {
        return result != InteractionResult.PASS;
    }
    
    public InteractionResult getCancellationResult() {
        return result;
    }
    
    /** Fabric has no way to allow or deny only the block or only the item, a denied click is denied entirely. */
    public TriState getUseBlock() {
        return isCanceled() ? TriState.FALSE : TriState.DEFAULT;
    }
    
    public TriState getUseItem() {
        return isCanceled() ? TriState.FALSE : TriState.DEFAULT;
    }
    
    public static class RightClickBlock extends PlayerInteractEvent {}
    
    public static class LeftClickBlock extends PlayerInteractEvent {}
}
