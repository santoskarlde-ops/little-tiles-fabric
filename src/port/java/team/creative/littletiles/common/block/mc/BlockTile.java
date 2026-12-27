package team.creative.littletiles.common.block.mc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

import javax.annotation.Nullable;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.event.player.PlayerPickItemEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.box.ABB;
import team.creative.creativecore.common.util.math.box.BoxesVoxelShape;
import team.creative.creativecore.common.util.mc.PlayerUtils;
import team.creative.creativecore.common.util.mc.TickUtils;
import team.creative.creativecore.common.util.type.list.Pair;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.block.LittlePhysicBlock;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.common.action.LittleActionActivated;
import team.creative.littletiles.common.action.LittleActionDestroy;
import team.creative.littletiles.common.action.source.LittleActionSource;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.entity.BETilesRendered;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.ParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.StructureParentCollection;
import team.creative.littletiles.common.item.ItemLittlePaintBrush;
import team.creative.littletiles.common.item.ItemLittleSaw;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.level.little.LittleLevel;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.structure.attribute.LittleStructureAttribute;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.server.LittleTilesServer;

public class BlockTile extends BaseEntityBlock implements LittlePhysicBlock, SimpleWaterloggedBlock {
    
    public static final SoundType SILENT = SoundType.EMPTY;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** Light emitted by the tiles, see {@link BETiles#updateLighting()}. Vanilla only knows light values of block states. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    
    public static BETiles loadBE(BlockGetter level, BlockPos pos) {
        if (level == null)
            return null;
        if (level.getBlockEntity(pos) instanceof BETiles be && be.hasLoaded())
            return be;
        return null;
    }
    
    public static boolean selectEntireBlock(LittleActionSource source, boolean secondMode) {
        return secondMode && !(source.getActionItem().getItem() instanceof ItemLittleSaw) && !(source.getActionItem().getItem() instanceof ItemLittlePaintBrush);
    }
    
    public static BlockState getStateByAttribute(Level level, BlockPos pos, int attribute) {
        BlockState state = getState(LittleStructureAttribute.ticking(attribute), LittleStructureAttribute.tickRendering(attribute));
        state = state.setValue(BlockTile.WATERLOGGED, Boolean.valueOf(level.getFluidState(pos).getType() == Fluids.WATER));
        return state;
    }
    
    public static BlockState getState(boolean ticking, boolean rendered) {
        return rendered ? (ticking ? LittleTilesRegistry.BLOCK_TILES_TICKING_RENDERED.value().defaultBlockState() : LittleTilesRegistry.BLOCK_TILES_RENDERED.value()
                .defaultBlockState()) : (ticking ? LittleTilesRegistry.BLOCK_TILES_TICKING.value().defaultBlockState() : LittleTilesRegistry.BLOCK_TILES.value()
                        .defaultBlockState());
    }
    
    public static BlockState getState(BlockState previous, boolean ticking, boolean rendered) {
        return getState(ticking, rendered).setValue(WATERLOGGED, previous.getValue(WATERLOGGED)).setValue(LIGHT, previous.getValue(LIGHT));
    }
    
    public static BlockState getState(BETiles te) {
        return getState(te.isTicking(), te.isRendered());
    }
    
    public static boolean isTicking(BlockState state) {
        return state.getBlock() == LittleTilesRegistry.BLOCK_TILES_TICKING.value() || state.getBlock() == LittleTilesRegistry.BLOCK_TILES_TICKING_RENDERED.value();
    }
    
    public static BlockState getState(List<StructureParentCollection> structures) {
        boolean ticking = false;
        boolean rendered = false;
        for (StructureParentCollection structure : structures) {
            if (LittleStructureAttribute.ticking(structure.getAttribute()))
                ticking = true;
            if (LittleStructureAttribute.tickRendering(structure.getAttribute()))
                rendered = true;
            
            if (ticking && rendered)
                break;
        }
        return getState(ticking, rendered);
    }
    
    public final boolean ticking;
    public final boolean rendered;
    
    public BlockTile(BlockBehaviour.Properties properties, boolean ticking, boolean rendered) {
        super(properties.destroyTime(1).explosionResistance(3.0F).sound(SILENT).dynamicShape().noOcclusion().isValidSpawn((a, b, c, d) -> false).lightLevel(x -> x.getValue(LIGHT)));
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false).setValue(LIGHT, 0));
        this.ticking = ticking;
        this.rendered = rendered;
    }
    
    /** Events for things vanilla does not ask the block about. Has to be called on both sides. */
    public static void registerEvents() {
        PlayerPickItemEvents.BLOCK.register((player, pos, state, includeData) -> state.getBlock() instanceof BlockTile ? getPickedStack(player, pos) : null);
    }
    
    private static ItemStack getPickedStack(ServerPlayer player, BlockPos pos) {
        BETiles be = loadBE(player.level(), pos);
        if (be == null)
            return ItemStack.EMPTY;
        Vec3 eye = player.getEyePosition();
        LittleTileContext result = be.getFocusedTile(eye, eye.add(player.getLookAngle().scale(PlayerUtils.getReach(player))));
        if (!result.isComplete())
            return ItemStack.EMPTY;
        // shortcut: the server does not know the alt key, sneaking always selects the entire block. Send the mode with a packet if useALTForEverything has to work here
        if (selectEntireBlock((LittleActionSource) player, player.isCrouching())) {
            ItemStack drop = new ItemStack(LittleTilesRegistry.ITEM_TILES.value());
            LittleGroup group = new LittleGroup();
            for (LittleTile tile : result.parent)
                group.add(result.parent.getGrid(), tile, tile.copy());
            ILittleTool.setData(drop, LittleGroup.save(group));
            return drop;
        }
        if (result.parent.isStructure())
            try {
                return result.parent.getStructure().getStructureDrop();
            } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        return ItemMultiTiles.of(result.tile, result.parent.getGrid(), result.box.copy());
    }
    
    @Override
    public boolean canBeReplaced(BlockState p_60535_, Fluid p_60536_) {
        return p_60535_.canBeReplaced() || !p_60535_.isSolid();
    }
    
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WATERLOGGED, Boolean.valueOf(context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER));
    }
    
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbor, BlockState neighborState,
            RandomSource random) {
        if (state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }
    
    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }
    
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> definition) {
        definition.add(WATERLOGGED, LIGHT);
    }
    
    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BETiles be = loadBE(level, pos);
        List<ABB> boxes = new ArrayList<>();
        
        if (be != null) {
            for (IParentCollection list : be.groups()) {
                if (list.isStructure() && LittleStructureAttribute.noCollision(list.getAttribute()))
                    continue;
                if (list.isStructure() && LittleStructureAttribute.extraCollision(list.getAttribute()))
                    try {
                        list.getStructure().collectExtraBoxes(state, level, pos, context, boxes);
                    } catch (CorruptedConnectionException | NotYetConnectedException e) {}
                
                for (LittleTile tile : list)
                    if (!tile.getBlock().noCollision())
                        tile.collectBoxes(list, boxes);
            }
        }
        return BoxesVoxelShape.create(boxes);
    }
    
    @Override
    @Deprecated
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        BETiles be = loadBE(level, pos);
        if (be != null)
            return be.sideCache.isCollisionFullBlock() ? 0.2F : 1.0F;
        return 1;
    }
    
    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }
    
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return state.getFluidState().isEmpty();
    }
    
    @Override
    public boolean skipRendering(BlockState state, BlockState state2, Direction direction) {
        return false;
    }
    
    @Override
    public boolean isCollisionShapeFullBlock(BlockState state, BlockGetter level, BlockPos pos) {
        BETiles be = loadBE(level, pos);
        if (be != null)
            return be.sideCache.isCollisionFullBlock();
        return false;
    }
    
    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        //Shape for things that block the view of the camera, should exclude water for example
        return this.getCollisionShape(state, level, pos, context);
    }
    
    @Override
    @Deprecated
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getCollisionShape(state, level, pos, CollisionContext.empty());
    }
    
    @Environment(EnvType.CLIENT)
    public VoxelShape getSelectionShape(BlockGetter level, BlockPos pos) {
        LittleTileContext tileContext = LittleTileContext.selectFocused(level, pos, Minecraft.getInstance().player);
        if (tileContext.isComplete()) {
            if (selectEntireBlock((LittleActionSource) Minecraft.getInstance().player, LittleActionHandlerClient.isUsingSecondMode()))
                return tileContext.parent.getBE().getBlockShape();
            if (LittleTiles.CONFIG.rendering.highlightStructureBox && tileContext.parent.isStructure())
                try {
                    return tileContext.parent.getStructure().getSurroundingBox().getShape(pos);
                } catch (CorruptedConnectionException | NotYetConnectedException e) {}
            return tileContext.box.getShape(tileContext.parent.getGrid());
        }
        return Shapes.empty();
    }
    
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BETiles be = loadBE(level, pos);
        List<ABB> boxes = new ArrayList<>();
        
        if (be != null)
            for (Pair<IParentCollection, LittleTile> tile : be.allTiles())
                tile.value.collectBoxes(tile.key, boxes);
        return BoxesVoxelShape.create(boxes);
    }
    
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.LAND && super.isPathfindable(state, type);
    }
    
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        BETiles be = loadBE(level, pos);
        if (be != null && entity != null && entity.getBoundingBox() != null) {
            AABB bb = entity.getBoundingBox().move(-pos.getX(), -pos.getY(), -pos.getZ()).inflate(0.001);
            for (IStructureParentCollection structure : be.structures())
                if (LittleStructureAttribute.ladder(structure.getAttribute()))
                    for (LittleTile tile : structure)
                        if (tile.intersectsWith(bb, structure))
                            return true;
        }
        return false;
    }
    
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!player.level().isClientSide())
            return super.getDestroyProgress(state, player, level, pos);
        LittleTileContext context = LittleTileContext.selectFocused(level, pos, player);
        if (context.isComplete()) {
            state = context.tile.getState();
            
            float f = state.getDestroySpeed(level, pos);
            if (f == -1.0F)
                return 0.0F;
            int i = player.hasCorrectToolForDrops(state) ? 30 : 100;
            return player.getDestroySpeed(state) / f / i;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }
    
    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {}
    
    public boolean canSustainPlant(BlockGetter level, BlockPos pos) {
        BETiles be = loadBE(level, pos);
        if (be != null && be.sideCache.get(Facing.UP).doesBlockCollision()) {
            LittleBox box = new LittleBox(0, be.getGrid().count - 1, 0, be.getGrid().count, be.getGrid().count, be.getGrid().count);
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles())
                if (pair.value.intersectsWith(box) && pair.value.getState().isFaceSturdy(level, pos, Direction.UP))
                    return true;
        }
        return false;
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rand) {
        if (LittleTiles.CONFIG.rendering.enableRandomDisplayTick) {
            BETiles be = loadBE(level, pos);
            if (be != null)
                for (Pair<IParentCollection, LittleTile> pair : be.allTiles())
                    pair.value.randomDisplayTick(pair.key, rand);
        }
    }
    
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult result) {
        if (level.isClientSide())
            return useClient(state, level, pos, player, result);
        return InteractionResult.PASS;
    }
    
    @Environment(EnvType.CLIENT)
    public InteractionResult useClient(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult result) {
        LittleTileContext context = LittleTileContext.selectFocused(level, pos, player);
        if (context.isComplete() && LittleTilesClient.INTERACTION.can()) {
            InteractionResult inter = LittleTilesClient.ACTION_HANDLER.execute(new LittleActionActivated(level, pos, player));
            if (inter != InteractionResult.PASS && LittleTilesClient.INTERACTION.start(true))
                return inter;
        }
        return InteractionResult.PASS;
    }
    
    public float getFriction(BlockGetter level, BlockPos pos, Entity entity) {
        float slipperiness = 1;
        boolean found = false;
        BETiles be = loadBE(level, pos);
        if (be != null) {
            AABB bb = entity.getBoundingBox().move(-pos.getX(), -pos.getY() - 0.001, -pos.getZ());
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles()) {
                if (pair.value.intersectsWith(bb, pair.key)) {
                    slipperiness = Math.min(slipperiness, pair.value.getFriction(pair.key, entity));
                    found = true;
                }
            }
        }
        if (found)
            return slipperiness;
        return super.getFriction();
    }
    
    public MapColor getMapColor(BlockGetter level, BlockPos pos) {
        BETiles be = loadBE(level, pos);
        if (be != null) {
            double biggest = 0;
            LittleTile tile = null;
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles()) {
                double tempVolume = pair.value.getVolume();
                if (tempVolume > biggest) {
                    biggest = tempVolume;
                    tile = pair.value;
                }
            }
            
            if (tile != null)
                return tile.getState().getMapColor(level, pos);
        }
        return defaultMapColor();
    }
    
    /** Only removes the tile the player is looking at. The server does nothing by itself, it receives the action. */
    @Environment(EnvType.CLIENT)
    public static boolean destroyClient(Level level, BlockPos pos, Player player) {
        LittleTileContext result = LittleTileContext.selectFocused(level, pos, player, TickUtils.getFrameTime(level));
        if (result.isComplete())
            return LittleTilesClient.ACTION_HANDLER.execute(new LittleActionDestroy(level, pos, player));
        return false;
    }
    
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        BETiles be = loadBE(context.getLevel(), context.getClickedPos());
        if (be != null)
            return be.isEmpty();
        return true;
    }
    
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        return Collections.emptyList();
    }
    
    /** @return the state of the highest tile, which is used for sounds and particles of entities on top of the block. Other blocks return the given state. */
    public static BlockState getTopState(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BlockTile))
            return state;
        BETiles be = loadBE(level, pos);
        if (be == null)
            return state;
        int highest = 0;
        for (IParentCollection list : be.groups()) {
            if (list.isStructure() && LittleStructureAttribute.noCollision(list.getAttribute()))
                continue;
            
            for (LittleTile tile : list)
                for (LittleBox box : tile)
                    if (box.maxY > highest) {
                        highest = box.maxY;
                        state = tile.getState();
                    }
        }
        return state;
    }
    
    @Override
    public float getProvidedEnchantmentPower(BlockState state, BlockGetter level, BlockPos pos) {
        float bonus = 0F;
        BETiles be = loadBE(level, pos);
        if (be != null)
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles())
                bonus += pair.value.getEnchantPowerBonus(pair.key);
        return bonus;
    }
    
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        BETiles te = loadBE(level, pos);
        if (te != null) {
            te.onNeighbourChanged(null);
            if (!level.isClientSide())
                LittleTilesServer.NEIGHBOR.add(level, pos);
        }
    }
    
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        BETiles te = loadBE(level, pos);
        if (te != null && te.shouldCheckForCollision()) {
            for (IStructureParentCollection list : te.structures())
                if (LittleStructureAttribute.collisionListener(list.getAttribute()))
                    try {
                        list.getStructure().onEntityCollidedWithBlock(level, list, pos, entity);
                    } catch (CorruptedConnectionException | NotYetConnectedException e) {}
            for (Pair<IParentCollection, LittleTile> pair : te.allTiles()) {
                if (pair.value.checkEntityCollision())
                    pair.value.entityCollided(pair.key, entity);
            }
        }
    }
    
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (rendered)
            return new BETilesRendered(pos, state);
        return new BETiles(pos, state);
    }
    
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (ticking)
            return BETiles::tick;
        return null;
    }
    
    @Override
    public boolean dropFromExplosion(Explosion p_49826_) {
        return false;
    }
    
    public float getExplosionResistance(BlockGetter level, BlockPos pos) {
        BETiles be = loadBE(level, pos);
        float calculatedResistance = 0;
        float structureResistance = 0;
        if (be != null)
            for (IParentCollection list : be.groups())
                try {
                    if (list.isStructure() && list.getStructure().getExplosionResistance() > 0)
                        structureResistance = Math.max(structureResistance, list.getStructure().getExplosionResistance());
                    else
                        for (LittleTile tile : list)
                            calculatedResistance += tile.getExplosionResistance();
                } catch (CorruptedConnectionException | NotYetConnectedException e) {
                    
                }
            
        if (calculatedResistance > structureResistance)
            return calculatedResistance;
        return structureResistance;
    }
    
    public boolean isFaceSturdy(BlockGetter level, BlockPos pos, Direction diretion, SupportType support) {
        BETiles be = loadBE(level, pos);
        if (be == null)
            return false;
        
        Facing facing = Facing.get(diretion);
        if (be.sideCache.get(facing).doesBlockCollision())
            return true;
        if (support == SupportType.FULL)
            return false;
        
        LittleBox box = new LittleBox(0, 0, 0, 0, 0, 0);
        if (facing.positive)
            box.setMinMax(facing.axis, be.getGrid().count - 1, be.getGrid().count);
        else
            box.setMinMax(facing.axis, 0, 1);
        double minPrecise = 0;
        double maxPrecise = 1;
        if (support == SupportType.CENTER) {
            minPrecise = 0.4375; // 7 / 16
            maxPrecise = 0.5625; // 9 / 16
        } else if (support == SupportType.RIGID) {
            minPrecise = 0.125; // 2 / 16
            maxPrecise = 0.875; // 14 / 16
        }
        int min = be.getGrid().toGrid(minPrecise);
        int max = be.getGrid().toGridUp(maxPrecise);
        box.setMinMax(facing.axis.one(), min, max, facing.axis.two(), min, max);
        return be.sideCache.calculateState(facing, box).doesBlockCollision();
    }
    
    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
        if (explosion.getBlockInteraction() == Explosion.BlockInteraction.TRIGGER_BLOCK)
            return;
        BETiles be = loadBE(level, pos);
        if (be != null) {
            be.updateTiles((x) -> {
                ParentCollection parent = x.noneStructureTiles();
                for (LittleTile tile : parent)
                    tile.onTileExplodes(parent, explosion);
                parent.clear();
                
                for (StructureParentCollection list : x.structures())
                    try {
                        list.getStructure().tileDestroyed();
                    } catch (CorruptedConnectionException | NotYetConnectedException e) {
                        e.printStackTrace();
                    }
            });
        }
        wasExploded(level, pos, explosion);
    }
    
    @Override
    public double bound(LittleLevel level, BlockPos pos, Facing facing) {
        BETiles te = loadBE(level, pos);
        if (te != null) {
            int value = facing.positive ? Integer.MIN_VALUE : Integer.MAX_VALUE;
            for (Pair<IParentCollection, LittleTile> pair : te.allTiles()) {
                for (LittleBox box : pair.value)
                    value = facing.positive ? Math.max(value, box.get(facing)) : Math.min(value, box.get(facing));
                
                if (facing.positive ? te.getGrid().count == value : value == 0)
                    break;
            }
            return pos.get(facing.axis.toVanilla()) + te.getGrid().toVanillaGrid(value);
        }
        return (facing.positive ? 0 : 1) + pos.get(facing.axis.toVanilla()); // most inward value possible
    }
    
    @Override
    public BlockState getAppearance(BlockState state, BlockAndLightGetter level, BlockPos pos, Direction side, @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        if (queryState == null || queryPos == null || Facing.direction(queryPos, pos).toVanilla() == side)
            return state;
        
        BETiles be = loadBE(level, pos);
        if (be != null)
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles())
                if (pair.value.getState().getBlock() == queryState.getBlock())
                    return queryState;
        return state;
    }
    
}
