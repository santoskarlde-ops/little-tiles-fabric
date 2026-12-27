package team.creative.littletiles.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import team.creative.littletiles.fabric.client.ClientInputEvents;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerButtonMixin {
    
    // Vanilla reaches the second call only for the active window without a screen or overlay, right before the click is handed to the key mappings.
    @Inject(method = "onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants$Type;getOrCreate(I)Lcom/mojang/blaze3d/platform/InputConstants$Key;", ordinal = 1), cancellable = true)
    private void littletiles$pressInWorld(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == InputConstants.PRESS && ClientInputEvents.MOUSE_PRESS.invoker().onPress(button.button()))
            ci.cancel();
    }
    
}
