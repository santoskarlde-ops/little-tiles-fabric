package team.creative.littletiles.fabric.client;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleUnaryOperator;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public final class ClientInputEvents {
    private ClientInputEvents() {}

    @FunctionalInterface
    public interface WorldScroll {
        /** Return true to consume a scroll before vanilla changes the selected slot. */
        boolean onScroll(double horizontal, double vertical);
    }

    @FunctionalInterface
    public interface MousePress {
        /** Return true to consume the click before it reaches the key mappings. */
        boolean onPress(int button);
    }

    @FunctionalInterface
    public interface Key {
        /** Return true to consume the key before it reaches the key mappings.
         * 
         * @param keyCode
         *            {@link net.minecraft.client.input.KeyEvent#key()}, the value of the KEY constants in InputConstants
         * @param scanCode
         *            {@link net.minecraft.client.input.KeyEvent#keycode()} */
        boolean onKey(int keyCode, int scanCode, int action, int modifiers);
    }

    /** Modify the raw sensitivity option before vanilla applies its turn calculation. */
    public static final Event<DoubleUnaryOperator> MOUSE_SENSITIVITY = EventFactory.createArrayBacked(DoubleUnaryOperator.class, listeners -> sensitivity -> {
        for (DoubleUnaryOperator listener : listeners)
            sensitivity = listener.applyAsDouble(sensitivity);
        return sensitivity;
    });

    public static final Event<WorldScroll> WORLD_SCROLL = EventFactory.createArrayBacked(WorldScroll.class, listeners -> (horizontal, vertical) -> {
        for (WorldScroll listener : listeners)
            if (listener.onScroll(horizontal, vertical))
                return true;
        return false;
    });

    /** Mouse button pressed while no screen is open. */
    public static final Event<MousePress> MOUSE_PRESS = EventFactory.createArrayBacked(MousePress.class, listeners -> button -> {
        for (MousePress listener : listeners)
            if (listener.onPress(button))
                return true;
        return false;
    });

    /** Key pressed or repeated while no screen is open. Releases are always reported. */
    public static final Event<Key> KEY = EventFactory.createArrayBacked(Key.class, listeners -> (keyCode, scanCode, action, modifiers) -> {
        for (Key listener : listeners)
            if (listener.onKey(keyCode, scanCode, action, modifiers))
                return true;
        return false;
    });

    /** Return true to consume the pick block key before vanilla picks anything. */
    public static final Event<BooleanSupplier> PICK_BLOCK = EventFactory.createArrayBacked(BooleanSupplier.class, listeners -> () -> {
        for (BooleanSupplier listener : listeners)
            if (listener.getAsBoolean())
                return true;
        return false;
    });
}
