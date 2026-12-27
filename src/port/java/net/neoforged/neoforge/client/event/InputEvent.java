package net.neoforged.neoforge.client.event;

import net.neoforged.bus.api.Event;
import net.minecraft.world.InteractionHand;

public class InputEvent extends Event {
    public static class InteractionKeyMappingTriggered extends InputEvent implements net.neoforged.bus.api.ICancellableEvent {
        public boolean isPickBlock() { return false; }
    }
    public static class MouseButton extends InputEvent {
        public static class Pre extends MouseButton {
            public int getButton() { return 0; }
            public int getAction() { return 0; }
        }
    }
}
