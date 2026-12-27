package team.creative.littletiles.client.level;

import java.util.HashMap;
import java.util.Iterator;
import java.util.UUID;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.creativecore.common.util.math.matrix.IVecOrigin;
import team.creative.littletiles.client.render.level.transition.LittleLevelTransitionManagerClient;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.compat.creativecore.VecOriginPose;
import team.creative.littletiles.api.client.entity.LevelTransitionListener;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.level.handler.LittleAnimationHandler;
import team.creative.littletiles.common.math.vec.LittleHitResult;
import team.creative.littletiles.mixin.client.render.GameRendererAccessor;
import team.creative.littletiles.mixin.common.entity.EntityAccessor;

@Environment(EnvType.CLIENT)
public class LittleAnimationHandlerClient extends LittleAnimationHandler {
    
    private static final Minecraft mc = Minecraft.getInstance();
    private static final int LONG_TICK_INTERVAL = 40;
    public static final int MAX_INTERVALS_WAITING = 2;
    
    private final HashMap<UUID, EntityTransitionHolder> transitions = new HashMap<>();
    
    private int longTickCounter = LONG_TICK_INTERVAL;
    public int longTickIndex = Integer.MIN_VALUE;
    
    /** Block of an animation the player is looking at, null if there is none */
    private BlockOutline outline;
    
    public LittleAnimationHandlerClient(Level level) {
        super(level);
    }
    
    public boolean checkInTransition(Entity entity) {
        if (transitions.containsKey(entity.getUUID())) {
            ((EntityAccessor) entity).callUnsetRemoved();
            return true;
        }
        return false;
    }
    
    public Entity pollEntityInTransition(ClientboundAddEntityPacket packet) {
        EntityTransitionHolder holder = transitions.get(packet.getUUID());
        if (holder == null)
            return null;
        
        Entity entity = holder.entity;
        Level oldLevel = entity.level();
        if (entity instanceof LevelTransitionListener listener)
            listener.prepareChangeLevel(oldLevel, holder.newLevel);
        
        ((EntityAccessor) entity).callSetLevel(holder.newLevel);
        transitions.remove(packet.getUUID());
        if (entity instanceof LevelTransitionListener listener)
            listener.changedLevel(oldLevel, holder.newLevel);
        return entity;
    }
    
    public void queueEntityForTransition(Entity entity, Level newLevel) {
        transitions.put(entity.getUUID(), new EntityTransitionHolder(entity, newLevel, longTickIndex + MAX_INTERVALS_WAITING));
    }
    
    public void allChanged() {
        for (LittleEntity animation : entities)
            if (animation.hasLoaded())
                animation.getRenderManager().allChanged();
    }
    
    protected void longTick() {
        if (!transitions.isEmpty())
            for (Iterator<EntityTransitionHolder> iterator = transitions.values().iterator(); iterator.hasNext();) {
                EntityTransitionHolder holder = iterator.next();
                if (longTickIndex >= holder.index)
                    iterator.remove();
            }
    }
    
    @Override
    public void tick() {
        super.tick();
        LittleLevelTransitionManagerClient.tick();
        
        longTickCounter--;
        if (longTickCounter <= 0) {
            longTickCounter = LONG_TICK_INTERVAL;
            longTick();
            longTickIndex++;
        }
        
    }
    
    @Override
    public void unload() {
        super.unload();
        transitions.clear();
        LittleLevelTransitionManagerClient.unload();
    }
    
    @Override
    protected void tickEntity(LittleEntity entity) {
        if (!entity.hasLoaded())
            return;
        entity.getRenderManager().clientTick();
        super.tickEntity(entity);
    }
    
    // ================Rendering================
    
    public void extract(LevelExtractionContext context) {
        // Vanilla only considers the chunk section at the center of an entity. The door might still be visible even though its center is not.
        EntityRenderDispatcher dispatcher = context.levelRenderer().entityRenderDispatcher();
        Vec3 cam = context.camera().position();
        for (LittleEntity entity : entities) {
            if (entity.level() != context.level() || !entity.hasLoaded())
                continue;
            float partialTick = context.deltaTracker().getGameTimeDeltaPartialTick(!context.level().tickRateManager().isEntityFrozen(entity));
            if (!entity.getRenderManager().extracted && dispatcher.shouldRender(entity, context.camera().getCullFrustum(), cam.x, cam.y, cam.z, partialTick))
                context.levelState().entityRenderStates.add(dispatcher.extractEntity(entity, partialTick));
            entity.getRenderManager().extracted = false;
        }
        LittleLevelTransitionManagerClient.extract(context.levelState());
        
        outline = extractOutline(context.deltaTracker().getGameTimeDeltaPartialTick(false));
    }
    
    /** Vanilla does not draw it, because it only knows that an entity is hit. */
    private BlockOutline extractOutline(float partialTick) {
        if (!((GameRendererAccessor) mc.gameRenderer).getRenderBlockOutline() || !(mc.hitResult instanceof LittleHitResult result) || !result.isBlock())
            return null;
        if (!(mc.getCameraEntity() instanceof Player player) || mc.gui.hud.isHidden())
            return null;
        
        Level level = result.level.asLevel();
        BlockPos pos = result.asBlockHit().getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir())
            return null;
        
        if (!player.getAbilities().mayBuild) {
            if (mc.gameMode.getPlayerMode() == GameType.SPECTATOR) {
                if (!state.showAsInteractableInSpectatorMode(level, pos, result.asBlockHit()))
                    return null;
            } else {
                ItemStack stack = player.getMainHandItem();
                BlockInWorld block = new BlockInWorld(level, pos, false);
                if (stack.isEmpty() || !stack.canBreakBlockInAdventureMode(block) && !stack.canPlaceOnBlockInAdventureMode(block))
                    return null;
            }
        }
        
        VoxelShape shape = state.getBlock() instanceof BlockTile block ? block.getSelectionShape(level, pos) : state.getShape(level, pos, CollisionContext.of(player));
        if (shape.isEmpty())
            return null;
        
        // Combine all origins, animations can be part of other animations
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Matrix4f transform = new Matrix4f();
        for (IVecOrigin origin = result.level.getOrigin(); origin != null; origin = origin.getParent())
            transform.mulLocal(VecOriginPose.of(origin, partialTick).transform(cam.x, cam.y, cam.z));
        return new BlockOutline(transform, Vec3.atLowerCornerOf(pos).subtract(cam), shape);
    }
    
    public void submitOutline(LevelRenderContext context) {
        if (outline == null)
            return;
        
        PoseStack pose = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        pose.pushPose();
        pose.mulPose(outline.transform);
        pose.translate(outline.offset);
        // Same as LevelRenderer.submitBlockOutline
        float width = mc.gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        if (mc.options.highContrastBlockOutline().get()) {
            collector.submitShapeOutline(pose, outline.shape, RenderTypes.secondaryBlockOutline(), ARGB.black(255), 7, false);
            collector.submitShapeOutline(pose, outline.shape, RenderTypes.linesDepthBias(), 0xFF57FFE1, width, false);
        } else {
            RenderType type = mc.gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
            collector.submitShapeOutline(pose, outline.shape, type, ARGB.black(102), width, false);
        }
        pose.popPose();
    }
    
    private static record BlockOutline(Matrix4f transform, Vec3 offset, VoxelShape shape) {}
    
    public static record EntityTransitionHolder(Entity entity, Level newLevel, int index) {}
}
