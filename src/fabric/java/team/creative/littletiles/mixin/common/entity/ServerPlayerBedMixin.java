package team.creative.littletiles.mixin.common.entity;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.common.structure.type.bed.LittleBed;

/** Vanilla only respawns players at bed blocks and anchors, NeoForge asked the block */
@Mixin(ServerPlayer.class)
public class ServerPlayerBedMixin {

    @Inject(method = "findRespawnAndUseSpawnBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private static void littletiles$respawnAtBed(ServerLevel level, ServerPlayer.RespawnConfig config, boolean consume, CallbackInfoReturnable<Optional<Object>> info) {
        BlockPos pos = config.respawnData().pos();
        if (!LittleBed.isBedAt(level, pos))
            return;
        Optional<Vec3> stand = RespawnAnchorBlock.findStandUpPosition(EntityTypes.PLAYER, level, pos);
        if (stand.isPresent())
            info.setReturnValue(Optional.of(LittleBed.respawnPosition(stand.get(), pos)));
    }

}
