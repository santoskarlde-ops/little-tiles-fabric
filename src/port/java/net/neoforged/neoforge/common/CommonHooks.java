package net.neoforged.neoforge.common;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import team.creative.littletiles.server.action.interact.LittleInteractionHandlerServer;

/**
 * Fires Fabric's interaction callbacks for blocks inside animations. These clicks do not go through vanilla's game modes, where Fabric fires them itself.
 * As on NeoForge the callbacks receive the level the player is in, not the level of the animation.
 */
public final class CommonHooks {
    
    private CommonHooks() {}
    
    public static PlayerInteractEvent.LeftClickBlock onLeftClickBlock(Player player, BlockPos pos, Direction direction, Action action) {
        PlayerInteractEvent.LeftClickBlock event = new PlayerInteractEvent.LeftClickBlock();
        if (action == Action.START_DESTROY_BLOCK)
            event.cancelUnlessPass(AttackBlockCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, pos, direction));
        return event;
    }
    
    /** Fabric has no callback for keeping the attack key pressed, so nothing can stop it. */
    public static PlayerInteractEvent.LeftClickBlock onClientMineHold(Player player, BlockPos pos, Direction direction) {
        return new PlayerInteractEvent.LeftClickBlock();
    }
    
    public static PlayerInteractEvent.RightClickBlock onRightClickBlock(Player player, InteractionHand hand, BlockPos pos, BlockHitResult hit) {
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock();
        event.cancelUnlessPass(UseBlockCallback.EVENT.invoker().interact(player, player.level(), hand, hit));
        return event;
    }
    
    /** @return the result a listener decided on or null if the item should be used as usual */
    @Nullable
    public static InteractionResult onItemRightClick(Player player, InteractionHand hand) {
        InteractionResult result = UseItemCallback.EVENT.invoker().interact(player, player.level(), hand);
        return result == InteractionResult.PASS ? null : result;
    }
    
    /**
     * Fabric has no block place event, protection mods refuse placing through {@link UseBlockCallback}. So the callback is asked for every block
     * tiles are placed into. Only FAIL counts, any other result means a listener handled the "click", not that the area is protected.
     */
    public static boolean canPlaceBlock(Player player, BlockPos pos, Direction side) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false);
        LittleInteractionHandlerServer.checkingProtection = true;
        try {
            return UseBlockCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, hit) != InteractionResult.FAIL;
        } finally {
            LittleInteractionHandlerServer.checkingProtection = false;
        }
    }
    
    /** @return whether the block may be broken */
    public static boolean canBreakBlock(Level level, Player player, BlockPos pos, BlockState state) {
        var be = level.getBlockEntity(pos);
        if (PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, be))
            return true;
        PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(level, player, pos, state, be);
        return false;
    }
}
