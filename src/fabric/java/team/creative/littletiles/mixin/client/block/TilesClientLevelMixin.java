package team.creative.littletiles.mixin.client.block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.littletiles.client.render.block.BlockTileRenderProperties;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Particles and sounds of the tile the player is looking at instead of the entire block */
@Mixin(ClientLevel.class)
public class TilesClientLevelMixin {
    
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true, require = 1)
    private void littletiles$addDestroyBlockEffect(BlockPos pos, BlockState state, CallbackInfo info) {
        if (state.getBlock() instanceof BlockTile) {
            BlockTileRenderProperties.addDestroyEffects((ClientLevel) (Object) this, pos);
            info.cancel();
        }
    }
    
    @Inject(method = "addBreakingBlockEffects", at = @At("HEAD"), cancellable = true, require = 1)
    private void littletiles$addBreakingBlockEffects(BlockPos pos, Direction direction, boolean playSound, CallbackInfo info) {
        ClientLevel level = (ClientLevel) (Object) this;
        if (level.getBlockState(pos).getBlock() instanceof BlockTile) {
            BlockTileRenderProperties.addHitEffects(level, pos, direction, playSound);
            info.cancel();
        }
    }
    
}
