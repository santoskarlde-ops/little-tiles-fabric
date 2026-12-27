package team.creative.littletiles.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import team.creative.littletiles.fabric.client.ClientInputEvents;

@Mixin(Minecraft.class)
public abstract class MinecraftPickBlockMixin {
    
    @Inject(method = "pickBlockOrEntity()V", at = @At("HEAD"), cancellable = true)
    private void littletiles$pickBlock(CallbackInfo ci) {
        if (ClientInputEvents.PICK_BLOCK.invoker().getAsBoolean())
            ci.cancel();
    }
    
}
