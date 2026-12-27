package team.creative.littletiles.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import team.creative.littletiles.fabric.client.ClientInputEvents;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerKeyMixin {
    
    @Shadow
    @Final
    private Minecraft minecraft;
    
    // The third call is the first one after the screen had its chance to handle the key, right before the key mappings (and the pause menu) get it.
    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;getKey(Lnet/minecraft/client/input/KeyEvent;)Lcom/mojang/blaze3d/platform/InputConstants$Key;", ordinal = 2),
            cancellable = true)
    private void littletiles$keyInWorld(long window, int action, KeyEvent event, CallbackInfo ci) {
        if ((minecraft.gui.screen() == null || action == InputConstants.RELEASE) && ClientInputEvents.KEY.invoker().onKey(event.key(), event.keycode(), action, event.modifiers()))
            ci.cancel();
    }
    
}
