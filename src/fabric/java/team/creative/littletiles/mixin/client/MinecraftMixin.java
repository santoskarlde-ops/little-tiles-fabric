package team.creative.littletiles.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.HitResult;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.math.vec.LittleHitResult;

/** Clicks on the blocks and entities inside of an animation. Vanilla would only see the animation, which is an entity. */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    
    @Shadow
    public LocalPlayer player;
    
    @Shadow
    public HitResult hitResult;
    
    @Inject(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getType()Lnet/minecraft/world/phys/HitResult$Type;"),
            cancellable = true)
    private void continueAttack(boolean down, CallbackInfo info, @Local SwingAnimation animation) {
        if (hitResult instanceof LittleHitResult hit && hit.isBlock()) {
            BlockPos pos = hit.asBlockHit().getBlockPos();
            if (!hit.level.asLevel().isEmptyBlock(pos) && LittleTilesClient.INTERACTION_HANDLER.continueDestroyBlock(hit.level.asLevel(), pos, hit.asBlockHit().getDirection())) {
                player.swing(InteractionHand.MAIN_HAND, animation, false);
                player.connection.send(ServerboundPunchPacket.INSTANCE);
            }
            info.cancel();
        }
    }
    
    @Inject(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;stopDestroyBlock()V"))
    private void continueAttackStop(CallbackInfo info) {
        if (LittleTilesClient.INTERACTION_HANDLER != null)
            LittleTilesClient.INTERACTION_HANDLER.stopDestroyBlock();
    }
    
    @Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getType()Lnet/minecraft/world/phys/HitResult$Type;"),
            cancellable = true)
    private void startAttack(CallbackInfoReturnable<Boolean> info, @Local SwingAnimation animation) {
        if (hitResult instanceof LittleHitResult hit) {
            boolean endAttack = false;
            if (hit.isEntity())
                LittleTilesClient.INTERACTION_HANDLER.attack(hit.level.asLevel(), player, hit.asEntityHit().getEntity());
            else {
                BlockPos pos = hit.asBlockHit().getBlockPos();
                if (!hit.level.asLevel().isEmptyBlock(pos)) {
                    LittleTilesClient.INTERACTION_HANDLER.startDestroyBlock(hit.level.asLevel(), pos, hit.asBlockHit().getDirection());
                    endAttack = hit.level.asLevel().isEmptyBlock(pos);
                }
            }
            player.swing(InteractionHand.MAIN_HAND, animation, false);
            player.connection.send(ServerboundPunchPacket.INSTANCE);
            info.setReturnValue(endAttack);
        }
    }
    
    @ModifyExpressionValue(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isDestroying()Z"))
    private boolean isDestroying(boolean original) {
        return original || LittleTilesClient.INTERACTION_HANDLER != null && LittleTilesClient.INTERACTION_HANDLER.isDestroying();
    }
    
    @Inject(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getType()Lnet/minecraft/world/phys/HitResult$Type;"),
            cancellable = true)
    private void startUseItem(CallbackInfo info, @Local InteractionHand hand, @Local ItemStack stack, @Local SwingAnimation animation) {
        if (!(hitResult instanceof LittleHitResult hit))
            return;
        
        int count = stack.getCount();
        InteractionResult result;
        if (hit.isEntity()) {
            if (!hit.level.asLevel().getWorldBorder().isWithinBounds(hit.asEntityHit().getEntity().blockPosition()))
                return;
            result = LittleTilesClient.INTERACTION_HANDLER.interactAt(hit.level.asLevel(), player, hit.asEntityHit().getEntity(), hit.asEntityHit(), hand);
        } else
            result = LittleTilesClient.INTERACTION_HANDLER.useItemOn(hit.level.asLevel(), player, hand, hit.asBlockHit());
        
        if (result instanceof InteractionResult.Success success) {
            if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
                player.swing(hand, animation, false);
                if (hit.isBlock() && !stack.isEmpty() && (stack.getCount() != count || player.hasInfiniteMaterials()))
                    player.itemUsed(hand);
            }
            info.cancel();
        } else if (hit.isBlock() && result instanceof InteractionResult.Fail)
            info.cancel();
    }
    
}
