package team.creative.littletiles.client;

import team.creative.littletiles.client.render.block.LittleBlockClientRegistry;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import team.creative.littletiles.client.gui.GuiAnimationPipRenderer;
import team.creative.littletiles.client.render.item.LittleItemModels;
import team.creative.littletiles.common.item.ItemMultiTiles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.Command;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.neoforged.neoforge.client.settings.KeyModifier;
import team.creative.creativecore.client.CreativeCoreClient;
import team.creative.creativecore.common.config.holder.ConfigHolderDynamic;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.matrix.IntMatrix3c;
import team.creative.creativecore.common.util.math.transformation.Rotation;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.client.action.interact.LittleInteractionHandlerClient;
import team.creative.littletiles.client.level.LevelHandlersClient;
import team.creative.littletiles.client.level.LittleAnimationHandlerClient;
import team.creative.littletiles.client.level.LittleVanillaInteractionHandlerClient;
import team.creative.littletiles.client.player.LittleClientPlayerConnection;
import team.creative.littletiles.client.render.entity.LittleEntityRenderer;
import team.creative.littletiles.client.render.entity.LittleSitRenderer;
import team.creative.littletiles.client.render.entity.RenderSizedTNTPrimed;
import team.creative.littletiles.client.render.level.LittleClientEventHandler;
import team.creative.littletiles.client.render.overlay.LittleTilesProfilerOverlay;
import team.creative.littletiles.client.render.overlay.OverlayRenderer;
import team.creative.littletiles.client.render.overlay.PreviewManager;
import team.creative.littletiles.client.tool.mode.BuildingModeFeature;
import team.creative.littletiles.client.tool.mode.BuildingModeFeatures;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.placement.mode.PlacementMode;

@Environment(EnvType.CLIENT)
public class LittleTilesClient {
    
    public static final Minecraft MC = Minecraft.getInstance();
    
    public static final LevelHandlersClient LEVEL_HANDLERS = new LevelHandlersClient();
    public static LittleActionHandlerClient ACTION_HANDLER;
    public static LittleAnimationHandlerClient ANIMATION_HANDLER;
    public static LittleVanillaInteractionHandlerClient INTERACTION_HANDLER;
    public static LittleInteractionHandlerClient INTERACTION;
    public static PreviewManager PREVIEW_RENDERER;
    public static LittleClientPlayerConnection PLAYER_CONNECTION;
    public static OverlayRenderer OVERLAY_RENDERER;
    
    public static KeyMapping KEY_MIRROR;
    public static KeyMapping KEY_MARK;
    public static KeyMapping KEY_CONFIGURE;
    public static KeyMapping KEY_CONFIGURE_SECONDARY;
    public static KeyMapping KEY_UP;
    public static KeyMapping KEY_DOWN;
    public static KeyMapping KEY_RIGHT;
    public static KeyMapping KEY_LEFT;
    public static KeyMapping KEY_BUILDING_MODE;
    
    public static KeyMapping[] TOOL_KEYS;
    
    public static KeyMapping KEY_UNDO;
    public static KeyMapping KEY_REDO;
    
    public static void grid(LittleGrid grid) {
        ACTION_HANDLER.setting.grid(grid);
    }
    
    public static void placementMode(PlacementMode mode) {
        ACTION_HANDLER.setting.placementMode(mode);
    }
    
    public static void setPlace(LittleGrid grid, PlacementMode mode) {
        ACTION_HANDLER.setting.set(grid, mode);
    }
    
    public static Component arrowKeysTooltip() {
        if (KEY_UP.isDefault() && KEY_DOWN.isDefault() && KEY_RIGHT.isDefault() && KEY_LEFT.isDefault())
            return Component.translatable("gui.tooltip.arrow_keys");
        return Component.empty().append(KEY_UP.getTranslatedKeyMessage()).append(", ").append(KEY_DOWN.getTranslatedKeyMessage()).append(", ").append(KEY_RIGHT
                .getTranslatedKeyMessage()).append(", ").append(KEY_LEFT.getTranslatedKeyMessage());
    }
    
    public static void displayActionMessage(List<Component> message) {
        OVERLAY_RENDERER.displayActionMessage(message);
    }
    
    public static Facing facingFromKeybind(Player player, int keyCode, int scanCode) {
        for (int i = 0; i < TOOL_KEYS.length; i++)
            if (TOOL_KEYS[i].matches(new KeyEvent(keyCode, scanCode, 0)))
                return facingFromKeybind(player, TOOL_KEYS[i]);
        return null;
    }
    
    public static Facing facingFromKeybind(Player player, KeyMapping key) {
        if (key == LittleTilesClient.KEY_UP)
            return LittleActionHandlerClient.isUsingSecondMode() ? Facing.UP : Facing.EAST;
        if (key == LittleTilesClient.KEY_DOWN)
            return LittleActionHandlerClient.isUsingSecondMode() ? Facing.DOWN : Facing.WEST;
        if (key == LittleTilesClient.KEY_RIGHT)
            return Facing.SOUTH;
        if (key == LittleTilesClient.KEY_LEFT)
            return Facing.NORTH;
        return null;
    }
    
    public static IntMatrix3c fromKeybind(Player player, KeyMapping key) {
        if (key == LittleTilesClient.KEY_UP)
            return Rotation.Z_CLOCKWISE.getMatrix();
        if (key == LittleTilesClient.KEY_DOWN)
            return Rotation.Z_COUNTER_CLOCKWISE.getMatrix();
        if (key == LittleTilesClient.KEY_RIGHT)
            return Rotation.Y_COUNTER_CLOCKWISE.getMatrix();
        if (key == LittleTilesClient.KEY_LEFT)
            return Rotation.Y_CLOCKWISE.getMatrix();
        if (key == LittleTilesClient.KEY_MIRROR)
            return Facing.of(player).axis.getMatrix();
        return null;
    }
    
    /** Called once by the Fabric client entrypoint, before the resources are loaded for the first time */
    public static void init() {
        registerKeys();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(ClientCommands.literal("lt-debug").executes(x -> {
            if (LittleTilesProfilerOverlay.isActive())
                LittleTilesProfilerOverlay.stop();
            else
                LittleTilesProfilerOverlay.start();
            return Command.SINGLE_SUCCESS;
        })));
        
        LittleItemModels.register();
        GuiAnimationPipRenderer.register();
        LittleBlockClientRegistry.register();
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath(LittleTiles.MODID, "examples"),
            (ResourceManagerReloadListener) ItemMultiTiles::reloadExampleStructures);
        
        // overlay.add(new OverlayControl(new GuiAxisIndicatorControl("axis"), OverlayPositionType.CENTER).setShouldRender(() -> PreviewRenderer.marked != null));
        LittleClientEventHandler.register();
        
        LEVEL_HANDLERS.register(LittleActionHandlerClient::new, x -> ACTION_HANDLER = x);
        LEVEL_HANDLERS.register(LittleVanillaInteractionHandlerClient::new, x -> INTERACTION_HANDLER = x);
        LEVEL_HANDLERS.register(LittleTiles.ANIMATION_HANDLERS::get, x -> ANIMATION_HANDLER = (LittleAnimationHandlerClient) x);
        LEVEL_HANDLERS.register(PREVIEW_RENDERER = new PreviewManager());
        LEVEL_HANDLERS.register(PLAYER_CONNECTION = new LittleClientPlayerConnection());
        LEVEL_HANDLERS.register(INTERACTION = new LittleInteractionHandlerClient());
        LEVEL_HANDLERS.register(OVERLAY_RENDERER = new OverlayRenderer());
        LittleTilesProfilerOverlay.register();
        
        CreativeCoreClient.registerClientConfig(LittleTiles.MODID);
        
        EntityRenderers.register(LittleTilesRegistry.SIZED_TNT_TYPE.get(), RenderSizedTNTPrimed::new);
        EntityRenderers.register(LittleTilesRegistry.ENTITY_LEVEL.get(), LittleEntityRenderer::new);
        EntityRenderers.register(LittleTilesRegistry.ENTITY_ANIMATION.get(), LittleEntityRenderer::new);
        EntityRenderers.register(LittleTilesRegistry.SIT_TYPE.get(), LittleSitRenderer::new);
        
        // Register feature configuration
        ConfigHolderDynamic holder = LittleTiles.CONFIG.building.buildingMode;
        
        holder.clear();
        for (Entry<String, BuildingModeFeature> entry : BuildingModeFeatures.REGISTRY.entrySet())
            holder.registerValue(entry.getKey(), entry.getValue());
    }
    
    private static void registerKeys() {
        KEY_UP = new LittleKeyMapping("key.rotateup", InputConstants.KEY_UP).ignoreModifier();
        KEY_DOWN = new LittleKeyMapping("key.rotatedown", InputConstants.KEY_DOWN).ignoreModifier();
        KEY_RIGHT = new LittleKeyMapping("key.rotateright", InputConstants.KEY_RIGHT).ignoreModifier();
        KEY_LEFT = new LittleKeyMapping("key.rotateleft", InputConstants.KEY_LEFT).ignoreModifier();
        
        KEY_MIRROR = new LittleKeyMapping("key.little.mirror", InputConstants.KEY_G);
        KEY_MARK = new LittleKeyMapping("key.little.mark", InputConstants.KEY_M).ignoreModifier();
        KEY_CONFIGURE = new LittleKeyMapping("key.little.config.item", InputConstants.KEY_C);
        KEY_CONFIGURE_SECONDARY = new LittleKeyMapping("key.little.config_secondary.item", KeyModifier.SHIFT, InputConstants.KEY_C);
        KEY_BUILDING_MODE = new LittleKeyMapping("key.little.building_mode", KeyModifier.NONE, InputConstants.KEY_B);
        
        KEY_UNDO = new LittleKeyMapping("key.little.undo", KeyModifier.CONTROL, InputConstants.KEY_Z);
        KEY_REDO = new LittleKeyMapping("key.little.redo", KeyModifier.CONTROL, InputConstants.KEY_Y);
        
        TOOL_KEYS = new KeyMapping[] { KEY_UP, KEY_DOWN, KEY_RIGHT, KEY_LEFT, KEY_MIRROR, KEY_MARK, KEY_CONFIGURE, KEY_CONFIGURE_SECONDARY, KEY_BUILDING_MODE };
        
        for (KeyMapping key : TOOL_KEYS)
            KeyMappingHelper.registerKeyMapping(key);
        KeyMappingHelper.registerKeyMapping(KEY_UNDO);
        KeyMappingHelper.registerKeyMapping(KEY_REDO);
    }
    
    /** Vanilla key mappings know nothing about modifiers, but every mapping bound to a key receives its clicks. So the modifier can be checked here. */
    public static class LittleKeyMapping extends KeyMapping {
        
        private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(LittleTiles.MODID, "main"));
        private static final List<LittleKeyMapping> MAPPINGS = new ArrayList<>();
        
        private final KeyModifier modifier;
        private boolean ignoreModifier = false;
        
        public LittleKeyMapping(String description, int keyCode) {
            this(description, KeyModifier.NONE, keyCode);
        }
        
        public LittleKeyMapping(String description, KeyModifier modifier, int keyCode) {
            super(description, InputConstants.Type.KEYBOARD, keyCode, CATEGORY);
            this.modifier = modifier;
            MAPPINGS.add(this);
        }
        
        public LittleKeyMapping ignoreModifier() {
            ignoreModifier = true;
            return this;
        }
        
        /** The fixed modifier belongs to the default key; a key the player chose works as it is. */
        private KeyModifier modifier() {
            return isDefault() ? modifier : KeyModifier.NONE;
        }
        
        private boolean modifierMatches() {
            if (ignoreModifier)
                return true;
            if (modifier() != KeyModifier.NONE)
                return isHeld(modifier());
            // Without a modifier the key works as long as the click does not belong to another mapping, e.g. while crouching
            for (LittleKeyMapping other : MAPPINGS)
                if (other.modifier() != KeyModifier.NONE && other.saveString().equals(saveString()) && isHeld(other.modifier()))
                    return false;
            return true;
        }
        
        private static boolean isHeld(KeyModifier modifier) {
            return switch (modifier) {
                case NONE -> true;
                case SHIFT -> MC.hasShiftDown();
                case CONTROL -> MC.hasControlDown();
                case ALT -> MC.hasAltDown();
            };
        }
        
        @Override
        public boolean consumeClick() {
            while (super.consumeClick())
                if (modifierMatches())
                    return true;
            return false;
        }
        
        /** Used to find conflicts. The keys of LittleTiles only do something while one of its tools is used, so they do not conflict with those of others. */
        @Override
        public boolean same(KeyMapping other) {
            return other instanceof LittleKeyMapping mapping && mapping.modifier() == modifier() && super.same(other);
        }
        
        @Override
        public Component getTranslatedKeyMessage() {
            Component key = super.getTranslatedKeyMessage();
            return switch (modifier()) {
                case NONE -> key;
                case SHIFT -> Component.literal("Shift + ").append(key);
                case CONTROL -> Component.literal("Ctrl + ").append(key);
                case ALT -> Component.literal("Alt + ").append(key);
            };
        }
    }
    
}
