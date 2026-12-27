package team.creative.littletiles.mixin.common.level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import team.creative.littletiles.common.block.entity.BETiles;

/** NeoForge tells block entities that their chunk is unloaded before it removes them, vanilla only removes them. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkUnloadMixin {
    
    @Inject(at = @At("HEAD"), method = "clearAllBlockEntities()V", require = 1)
    private void littletiles$onChunkUnloaded(CallbackInfo info) {
        for (BlockEntity be : ((LevelChunk) (Object) this).getBlockEntities().values())
            if (be instanceof BETiles tiles)
                tiles.onChunkUnloaded();
    }
}
