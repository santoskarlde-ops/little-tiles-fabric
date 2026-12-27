package team.creative.littletiles.client.render.overlay;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.creativecore.common.gui.IGuiParent;
import team.creative.creativecore.common.util.inventory.ContainerSlotView;
import team.creative.littletiles.LittleTilesGuiRegistry;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.client.level.LevelAwareHandler;
import team.creative.littletiles.client.tool.LittleTool;
import team.creative.littletiles.client.tool.mode.BuildingModeFeature;
import team.creative.littletiles.client.tool.mode.BuildingModeFeatures;
import team.creative.littletiles.common.action.LittleAction;
import team.creative.littletiles.common.action.exception.LittleActionException;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.compat.sable.SableManager;
import team.creative.littletiles.common.gui.tool.GuiConfigure;
import team.creative.littletiles.common.level.context.ILittleLevelContext;
import team.creative.littletiles.common.math.vec.LittleHitResult;
import team.creative.littletiles.fabric.client.ClientInputEvents;

public class PreviewManager implements LevelAwareHandler {
    
    public static final Minecraft MC = Minecraft.getInstance();
    
    public final PreviewRenderer renderer = new PreviewRenderer(this);
    private ItemStack lastHeld = ItemStack.EMPTY;
    private LittleTool tool;
    
    /** Has to be created at client init, see the pipelines in PreviewRenderer. */
    public PreviewManager() {
        LevelExtractionEvents.END_EXTRACTION.register(context -> extract());
        LevelRenderEvents.COLLECT_SUBMITS.register(this::render);
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(this::renderHighlight);
        ClientPreAttackCallback.EVENT.register(this::onLeftClick);
        UseBlockCallback.EVENT.register(this::onRightClickBlock);
        UseItemCallback.EVENT.register(this::onRightClickAir);
        ClientInputEvents.PICK_BLOCK.register(this::onMouseWheelClick);
        ClientInputEvents.MOUSE_PRESS.register(button -> tool != null && tool.mousePressed(button));
        ClientInputEvents.KEY.register(this::keyPressed);
    }
    
    public LittleTool tool() {
        return tool;
    }
    
    public void clearToolPreviews() {
        lastHeld = ItemStack.EMPTY;
        if (tool != null)
            tool.remove();
        tool = null;
    }
    
    @Override
    public void unload() {
        clearToolPreviews();
        for (BuildingModeFeature feature : BuildingModeFeatures.REGISTRY.values())
            feature.unloadLevel();
    }
    
    /** Runs before anything of the frame is rendered. The hud comes afterwards, so labels end up in the same frame. */
    private void extract() {
        if (MC.player == null)
            return;
        
        if (!(MC.gui.screen() instanceof IGuiParent))
            tick(MC.player);
        
        if (shouldRenderTool())
            tool.renderGui(renderer, LittleTilesClient.OVERLAY_RENDERER, MC.gameRenderer.mainCamera().position());
    }
    
    private void tick(Player player) {
        ItemStack stack = player.getMainHandItem();
        
        if (!ItemStack.isSameItem(stack, lastHeld) || (stack.getItem() instanceof ILittleTool tool && !tool.isCorrectTool(stack, this.tool))) {
            boolean buildingMode = tool != null && tool.buildingMode();
            clearToolPreviews();
            if (stack.getItem() instanceof ILittleTool tool)
                this.tool = tool.tool(stack);
            else
                this.tool = null;
            if (tool != null && buildingMode)
                tool.startBuildingMode();
            lastHeld = stack.copy();
        }
        
        if (!LittleAction.canPlace(player) || MC.gui.hud.isHidden()) {
            processKeys(stack, false); // Make sure the actions are not queued and performed once things can be placed
            return;
        }
        
        if (tool != null) {
            tool.stack = stack;
            tool.tick(renderer);
        }
        
        processKeys(stack, true);
    }
    
    private boolean shouldRenderTool() {
        return MC.getCameraEntity() instanceof Player && !MC.gui.hud.isHidden() && tool != null && tool.stack.getItem() instanceof ILittleTool;
    }
    
    private void render(LevelRenderContext context) {
        if (MC.player == null || !shouldRenderTool())
            return;
        
        Vec3 cam = MC.gameRenderer.mainCamera().position();
        renderer.collector(context.submitNodeCollector());
        if (LittleAction.canPlace(MC.player) && !(MC.gui.screen() instanceof IGuiParent))
            tool.render(renderer, new PoseStack(), cam, false);
        tool.render(renderer, new PoseStack(), cam, true);
        renderer.collector(null);
    }
    
    private void processKeys(ItemStack stack, boolean execute) {
        while (LittleTilesClient.KEY_UNDO.consumeClick()) {
            try {
                if (execute && LittleActionHandlerClient.canUseUndoOrRedo())
                    LittleTilesClient.ACTION_HANDLER.undo();
            } catch (LittleActionException e) {
                LittleActionHandlerClient.handleException(e);
            }
        }
        
        while (LittleTilesClient.KEY_REDO.consumeClick()) {
            try {
                if (execute && LittleActionHandlerClient.canUseUndoOrRedo())
                    LittleTilesClient.ACTION_HANDLER.redo();
            } catch (LittleActionException e) {
                LittleActionHandlerClient.handleException(e);
            }
        }
        
        while (LittleTilesClient.KEY_CONFIGURE.consumeClick())
            if (stack.getItem() instanceof ILittleTool t) {
                GuiConfigure gui = t.getConfigure(MC.player, ContainerSlotView.mainHand(MC.player), false);
                if (gui != null)
                    LittleTilesGuiRegistry.OPEN_CONFIG.open(MC.player);
            }
        
        while (LittleTilesClient.KEY_CONFIGURE_SECONDARY.consumeClick())
            if (stack.getItem() instanceof ILittleTool t) {
                GuiConfigure gui = t.getConfigure(MC.player, ContainerSlotView.mainHand(MC.player), true);
                if (gui != null) {
                    CompoundTag nbt = new CompoundTag();
                    nbt.putBoolean("second", true);
                    LittleTilesGuiRegistry.OPEN_CONFIG.open(nbt, MC.player);
                }
            }
        
        for (KeyMapping key : LittleTilesClient.TOOL_KEYS)
            while (key.consumeClick())
                if (execute && tool != null)
                    if (tool.toolKeyPressed(renderer, key))
                        break;
    }
    
    /** Same as the vanilla outline, but only around the tile the player is looking at. */
    private boolean renderHighlight(LevelRenderContext context, BlockOutlineRenderState outline) {
        BlockPos pos = outline.pos();
        if (MC.player == null || !LittleAction.canPlace(MC.player) || !(MC.level.getBlockState(pos).getBlock() instanceof BlockTile block))
            return true;
        
        VoxelShape shape = block.getSelectionShape(MC.level, pos);
        if (shape.isEmpty())
            return false;
        
        PoseStack pose = new PoseStack();
        ILittleLevelContext.of(MC.level, pos).transformPose(pose, pos.getX(), pos.getY(), pos.getZ(), MC.gameRenderer.mainCamera().position(), renderer.partialTickTime());
        var collector = context.submitNodeCollector();
        float width = MC.gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        if (outline.highContrast()) {
            collector.submitShapeOutline(pose, shape, RenderTypes.secondaryBlockOutline(), ARGB.black(255), 7, outline.isTranslucent());
            collector.submitShapeOutline(pose, shape, RenderTypes.linesDepthBias(), 0xFF57FFE1, width, outline.isTranslucent());
        } else {
            RenderType type = MC.gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
            collector.submitShapeOutline(pose, shape, type, ARGB.black(102), width, outline.isTranslucent());
        }
        return false;
    }
    
    public boolean keyPressed(int keyCode, int scanCode, int action, int modifiers) {
        if (tool != null)
            return tool.keyPressed(renderer, keyCode, scanCode, action, modifiers);
        return false;
    }
    
    public Player player() {
        return MC.player;
    }
    
    public Level level() {
        return MC.level;
    }
    
    public BlockHitResult blockHit() {
        if (MC.hitResult instanceof BlockHitResult b)
            return b;
        if (MC.hitResult instanceof LittleHitResult result && result.isBlock())
            return result.asBlockHit();
        return null;
    }
    
    public Level blockHitLevel() {
        if (MC.hitResult instanceof LittleHitResult result && result.isBlock())
            return (Level) result.level;
        return MC.level;
    }
    
    public ILittleLevelContext blockHitContext() {
        if (MC.hitResult instanceof LittleHitResult result && result.isBlock())
            return result.level;
        if (MC.hitResult instanceof BlockHitResult b)
            return SableManager.context(MC.level, b.getBlockPos());
        return ILittleLevelContext.STANDARD;
    }
    
    private boolean onMouseWheelClick() {
        var hit = blockHit();
        return tool != null && hit != null && tool.onMouseWheelClickBlock(renderer, blockHitLevel(), hit);
    }
    
    private boolean onLeftClick(Minecraft client, LocalPlayer player, int clickCount) {
        // Also called while the button is held down, those have no new clicks
        if (clickCount == 0 || tool == null || player.isSpectator() || player.isHandsBusy())
            return false;
        
        var hit = blockHit();
        if (hit != null || MC.hitResult == null)
            tool.onLeftClick(renderer, blockHitLevel(), hit);
        return false; // Items prevent the block from being broken in canDestroyBlock
    }
    
    private InteractionResult onRightClickBlock(Player player, Level level, InteractionHand hand, BlockHitResult result) {
        if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || tool == null || player != MC.player || player.isSpectator())
            return InteractionResult.PASS;
        
        if (tool.onRightClick(renderer, blockHitLevel(), blockHit()))
            return InteractionResult.CONSUME;
        return InteractionResult.PASS;
    }
    
    private InteractionResult onRightClickAir(Player player, Level level, InteractionHand hand) {
        if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || tool == null || player != MC.player || player.isSpectator())
            return InteractionResult.PASS;
        
        if (MC.hitResult == null || MC.hitResult.getType() == Type.MISS)
            tool.onRightClick(renderer, blockHitLevel(), blockHit());
        return InteractionResult.PASS;
    }
    
}
