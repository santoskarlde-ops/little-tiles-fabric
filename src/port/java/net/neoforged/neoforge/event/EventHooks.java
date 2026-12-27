package net.neoforged.neoforge.event;

import com.mojang.datafixers.util.Either;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class EventHooks {
    
    private EventHooks() {}
    
    public static boolean doPlayerHarvestCheck(Player player, BlockState state, Level level, BlockPos pos) {
        return player.hasCorrectToolForDrops(state);
    }
    
    /** Lets Fabric's sleep listeners forbid sleeping in a LittleTiles bed */
    public static Either<Player.BedSleepingProblem, Unit> canPlayerStartSleeping(Player player, BlockPos pos, Either<Player.BedSleepingProblem, Unit> result) {
        Player.BedSleepingProblem problem = EntitySleepEvents.ALLOW_SLEEPING.invoker().allowSleep(player, pos);
        return problem != null ? Either.left(problem) : result;
    }
    
}
