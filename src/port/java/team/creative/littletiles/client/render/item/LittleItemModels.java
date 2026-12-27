package team.creative.littletiles.client.render.item;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import team.creative.creativecore.client.render.box.RenderBox;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.tool.ILittlePlacer;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.client.render.tile.LittleMesh;
import team.creative.littletiles.common.block.little.element.LittleElement;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.ingredient.BlockIngredientEntry;
import team.creative.littletiles.common.ingredient.ColorIngredient;
import team.creative.littletiles.common.item.ItemBlockIngredient;
import team.creative.littletiles.common.item.ItemColorIngredient;
import team.creative.littletiles.common.item.ItemPremadeStructure;
import team.creative.littletiles.common.structure.registry.premade.LittlePremadeRegistry;
import team.creative.littletiles.common.structure.type.premade.LittleStructurePremade.LittlePremadeType;

/** Everything the json files in assets/littletiles/items refer to. */
@Environment(EnvType.CLIENT)
public class LittleItemModels {
    
    private static final Vector3fc IN_FRONT = new Vector3f(0, 0, 1);
    
    /** The content of an item. Keyed by identity, because hashing the data of a large blueprint every frame is expensive (it never changes in place). */
    private static final BoxModelType TILES = new BoxModelType(true, LittleItemModels::data, LittleItemModels::tileBoxes, IN_FRONT, 1);
    private static final BoxModelType PREMADE = new BoxModelType(true, LittleItemModels::data, LittleItemModels::premadeBoxes, IN_FRONT, 1);
    /** Preview of the selected block in front of the icon of a tool */
    private static final BoxModelType ELEMENT = new BoxModelType(false, LittleElement::getOrDefault, LittleItemModels::elementBoxes, new Vector3f(0.1F, 0.1F, 1), 0.7F);
    private static final BoxModelType BLOCK_INGREDIENT = new BoxModelType(false, BlockVolume::of, LittleItemModels::ingredientBoxes, IN_FRONT, 1);
    
    /** Has to be called before resources are loaded for the first time. */
    public static void register() {
        ItemModels.ID_MAPPER.put(id("tiles"), TILES.codec);
        ItemModels.ID_MAPPER.put(id("element"), ELEMENT.codec);
        ItemModels.ID_MAPPER.put(id("block_ingredient"), BLOCK_INGREDIENT.codec);
        ItemModels.ID_MAPPER.put(id("premade"), UnbakedPremade.CODEC);
        ItemTintSources.ID_MAPPER.put(id("color"), ComponentColor.CODEC);
        RangeSelectItemModelProperties.ID_MAPPER.put(id("filled"), Filled.CODEC);
        ConditionalItemModelProperties.ID_MAPPER.put(id("renders_tiles"), RendersTiles.CODEC);
    }
    
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LittleTiles.MODID, path);
    }
    
    @Nullable
    private static CustomData data(ItemStack stack) {
        CustomData data = stack.get(LittleTilesRegistry.DATA.value());
        if (data == null && ILittleTool.hasData(stack)) { // Converts the data of older versions
            ILittleTool.getData(stack);
            data = stack.get(LittleTilesRegistry.DATA.value());
        }
        return data;
    }
    
    private static boolean rendersTiles(ItemStack stack) {
        return stack.getItem() instanceof ILittlePlacer placer && placer.hasTiles(stack) && placer.shouldRenderInHand(stack);
    }
    
    private static List<RenderBox> tileBoxes(ItemStack stack) {
        return rendersTiles(stack) ? groupBoxes(((ILittlePlacer) stack.getItem()).getTiles(stack)) : List.of();
    }
    
    private static List<RenderBox> groupBoxes(LittleGroup group) {
        List<RenderBox> boxes = new ArrayList<>(group.getRenderingBoxes(false));
        if (group.hasTranslucentBlocksInGui())
            boxes.addAll(group.getRenderingBoxes(true));
        LittleGroup.shrinkCubesToOneBlock(boxes);
        return boxes;
    }
    
    private static List<RenderBox> premadeBoxes(ItemStack stack) {
        LittlePremadeType premade = ItemPremadeStructure.get(stack);
        LittleGroup group = premade == null ? null : ((ItemPremadeStructure) stack.getItem()).getTiles(stack);
        if (group == null)
            return List.of();
        List<RenderBox> boxes = premade.getItemPreview(group, false);
        return boxes != null ? boxes : groupBoxes(group);
    }
    
    private static List<RenderBox> elementBoxes(ItemStack stack) {
        LittleElement element = LittleElement.getOrDefault(stack);
        return List.of(new RenderBox(0, 0, 0, 1, 1, 1, element.getState()).setColor(element.color));
    }
    
    private static List<RenderBox> ingredientBoxes(ItemStack stack) {
        BlockVolume volume = BlockVolume.of(stack);
        LittleGrid grid = LittleGrid.overallDefault();
        if (volume.pixels < grid.count2d)
            return List.of(new RenderBox(0.4F, 0.4F, 0.4F, 0.6F, 0.6F, 0.6F, volume.state));
        
        List<RenderBox> boxes = new ArrayList<>();
        long planes = volume.pixels / grid.count2d;
        long remaining = volume.pixels - planes * grid.count2d;
        long rows = remaining / grid.count;
        remaining -= rows * grid.count;
        
        float pixel = (float) grid.pixelLength;
        float height = planes * pixel;
        float width = rows * pixel;
        boxes.add(new RenderBox(0, 0, 0, 1, height, 1, volume.state));
        if (rows > 0)
            boxes.add(new RenderBox(0, height, 0, 1, height + pixel, width, volume.state));
        if (remaining > 0)
            boxes.add(new RenderBox(0, height, width, 1, height + pixel, width + pixel, volume.state));
        return boxes;
    }
    
    /** What a block ingredient looks like, the entry itself is mutable. */
    private static record BlockVolume(BlockState state, long pixels) {
        
        @Nullable
        static BlockVolume of(ItemStack stack) {
            BlockIngredientEntry entry = ItemBlockIngredient.loadIngredient(stack);
            return entry == null ? null : new BlockVolume(entry.getState(), (long) (Math.min(1, entry.value) * LittleGrid.overallDefault().count3d));
        }
    }
    
    private static class BoxModelType {
        
        final boolean identityKeys;
        final Function<ItemStack, @Nullable Object> key;
        final Function<ItemStack, List<RenderBox>> boxes;
        final Vector3fc guiOffset;
        final float guiScale;
        final MapCodec<UnbakedBoxes> codec = Identifier.CODEC.fieldOf("base").xmap(x -> new UnbakedBoxes(this, x), UnbakedBoxes::base);
        
        BoxModelType(boolean identityKeys, Function<ItemStack, @Nullable Object> key, Function<ItemStack, List<RenderBox>> boxes, Vector3fc guiOffset, float guiScale) {
            this.identityKeys = identityKeys;
            this.key = key;
            this.boxes = boxes;
            this.guiOffset = guiOffset;
            this.guiScale = guiScale;
        }
    }
    
    /** @param base
     *            model to take the display transforms, gui light and particle from */
    private static record UnbakedBoxes(BoxModelType boxes, Identifier base) implements ItemModel.Unbaked {
        
        @Override
        public MapCodec<UnbakedBoxes> type() {
            return boxes.codec;
        }
        
        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(base);
        }
        
        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ResolvedModel model = context.blockModelBaker().getModel(base);
            return new BoxItemModel(boxes, ModelRenderProperties.fromResolvedModel(context.blockModelBaker(), model, model.getTopTextureSlots()), transformation);
        }
    }
    
    private static record BakedBoxes(Mesh mesh, boolean animated) {}
    
    /** Lives as long as the loaded resources, the same applies to the cached meshes. */
    private static class BoxItemModel implements ItemModel {
        
        private final BoxModelType type;
        private final ModelRenderProperties properties;
        private final Matrix4fc transformation;
        private final Cache<Object, BakedBoxes> cache;
        
        BoxItemModel(BoxModelType type, ModelRenderProperties properties, Matrix4fc transformation) {
            this.type = type;
            this.properties = properties;
            this.transformation = transformation;
            CacheBuilder<Object, Object> builder = CacheBuilder.newBuilder().expireAfterAccess(LittleTiles.CONFIG.rendering.itemCacheDuration, TimeUnit.MILLISECONDS);
            this.cache = type.identityKeys ? builder.weakKeys().build() : builder.build();
        }
        
        // shortcut: large items are baked on the render thread (itemLowResolutionBoxCount is the upper limit), move it to a worker if opening an inventory stutters
        private BakedBoxes bake(ItemStack stack) {
            Mesh mesh = LittleMesh.bake(type.boxes.apply(stack), null, null);
            boolean[] animated = new boolean[1];
            mesh.forEach(quad -> animated[0] |= quad.animated());
            return new BakedBoxes(mesh, animated[0]);
        }
        
        @Override
        public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext context, @Nullable ClientLevel level, @Nullable ItemOwner owner,
                int seed) {
            Object key = type.key.apply(stack);
            if (key == null)
                return;
            
            BakedBoxes baked = cache.getIfPresent(key);
            if (baked == null)
                cache.put(key, baked = bake(stack));
            if (baked.mesh.size() == 0)
                return;
            
            output.appendModelIdentityElement(this);
            output.appendModelIdentityElement(baked.mesh);
            if (baked.animated)
                output.setAnimated();
            
            ItemStackRenderState.LayerRenderState layer = output.newLayer();
            properties.applyToLayer(layer, context);
            layer.setLocalTransform(transformation);
            if (context == ItemDisplayContext.GUI) {
                ItemTransform transform = properties.transforms().getTransform(context);
                layer.setItemTransform(new ItemTransform(transform.rotation(), transform.translation().add(type.guiOffset, new Vector3f()), transform.scale().mul(type.guiScale,
                    new Vector3f())));
            }
            baked.mesh.outputTo(layer.emitter());
        }
    }
    
    /** Some premade structures have their own model, all others show their boxes. */
    private static record UnbakedPremade(Identifier base) implements ItemModel.Unbaked {
        
        static final MapCodec<UnbakedPremade> CODEC = Identifier.CODEC.fieldOf("base").xmap(UnbakedPremade::new, UnbakedPremade::base);
        
        @Override
        public MapCodec<UnbakedPremade> type() {
            return CODEC;
        }
        
        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(base);
            for (LittlePremadeType type : LittlePremadeRegistry.types())
                if (type.itemTexture)
                    resolver.markDependency(type.getItemTexture());
        }
        
        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            Map<LittlePremadeType, ItemModel> models = new HashMap<>();
            for (LittlePremadeType type : LittlePremadeRegistry.types())
                if (type.itemTexture)
                    models.put(type, new CuboidItemModelWrapper.Unbaked(type.getItemTexture(), Optional.empty(), List.of()).bake(context, transformation));
            ItemModel boxes = new UnbakedBoxes(PREMADE, base).bake(context, transformation);
            return (output, stack, resolver, display, level, owner, seed) -> models.getOrDefault(ItemPremadeStructure.get(stack), boxes).update(output, stack, resolver, display, level,
                owner, seed);
        }
    }
    
    /** Color stored in an integer component of the stack. */
    private static record ComponentColor(DataComponentType<?> component, int defaultColor) implements ItemTintSource {
        
        static final MapCodec<ComponentColor> CODEC = RecordCodecBuilder.mapCodec(x -> x.group(BuiltInRegistries.DATA_COMPONENT_TYPE.byNameCodec().fieldOf("component").forGetter(
            ComponentColor::component), Codec.INT.fieldOf("default").forGetter(ComponentColor::defaultColor)).apply(x, ComponentColor::new));
        
        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            return stack.get(component) instanceof Integer color ? color : defaultColor;
        }
        
        @Override
        public MapCodec<ComponentColor> type() {
            return CODEC;
        }
    }
    
    /** How full a color bottle is, from 0 to 1. */
    private static record Filled() implements RangeSelectItemModelProperty {
        
        static final MapCodec<Filled> CODEC = MapCodec.unit(new Filled());
        
        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            return stack.getItem() instanceof ItemColorIngredient bottle ? bottle.getColor(stack) / (float) ColorIngredient.BOTTLE_SIZE : 0;
        }
        
        @Override
        public MapCodec<Filled> type() {
            return CODEC;
        }
    }
    
    /** If the content of a blueprint is shown instead of the blueprint itself. */
    private static record RendersTiles() implements ConditionalItemModelProperty {
        
        static final MapCodec<RendersTiles> CODEC = MapCodec.unit(new RendersTiles());
        /** Checking it requires to copy the data of the stack, see {@link LittleItemModels#TILES} */
        private static final Cache<CustomData, Boolean> CACHE = CacheBuilder.newBuilder().weakKeys().build();
        
        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            CustomData data = data(stack);
            if (data == null)
                return false;
            Boolean result = CACHE.getIfPresent(data);
            if (result == null)
                CACHE.put(data, result = rendersTiles(stack));
            return result;
        }
        
        @Override
        public MapCodec<RendersTiles> type() {
            return CODEC;
        }
    }
    
}
