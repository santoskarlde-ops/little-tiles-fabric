package team.creative.littletiles.mixin.client.level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.client.level.BlockStatePredictionHandlerExtender;
import team.creative.littletiles.client.level.ClientLevelExtender;

@Mixin(BlockStatePredictionHandler.class)
public class BlockStatePredictionHandlerMixin implements BlockStatePredictionHandlerExtender {
    
    @Unique
    private ClientLevelExtender littleLevel;
    
    @Shadow
    private boolean isPredicting;
    
    @Override
    public void setLevel(ClientLevelExtender level) {
        this.littleLevel = level;
    }
    
    @Override
    public void setPredicting(boolean predict) {
        isPredicting = predict;
    }
    
    @WrapOperation(method = "endPredictionsUpTo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;syncBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;)V"))
    private void syncBlockState(ClientLevel level, BlockPos pos, BlockState state, Vec3 vec, Operation<Void> original) {
        if (littleLevel != null)
            littleLevel.syncBlockStateExtender(pos, state, vec);
        else
            original.call(level, pos, state, vec);
    }
    
}
