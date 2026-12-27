package team.creative.littletiles.common.structure.type;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import team.creative.creativecore.common.util.ingredient.CreativeIngredient;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.box.AlignedBox;
import team.creative.creativecore.common.util.math.vec.Vec3f;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.LittleTilesGuiRegistry;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.item.ItemLittleWrench;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.LittleStructureType;
import team.creative.littletiles.common.structure.directional.StructureDirectional;
import team.creative.littletiles.common.structure.relative.StructureRelative;
import team.creative.littletiles.common.structure.signal.SignalState;

public class LittleItemHolder extends LittleStructure {
    
    public static final int RENDER_DISTANCE = 64;
    
    @StructureDirectional(color = ColorUtils.CYAN)
    public StructureRelative frame;
    
    @StructureDirectional
    public Facing facing;
    
    @StructureDirectional
    public Vec3f topRight;
    
    public ItemStack stack;
    public boolean locked;
    public boolean whitelist;
    public List<CreativeIngredient> filter;
    
    public LittleItemHolder(LittleStructureType type, IStructureParentCollection mainBlock) {
        super(type, mainBlock);
    }
    
    public void loadSettings(CompoundTag nbt, HolderLookup.Provider provider) {
        locked = nbt.getBoolean("locked").orElse(false);
        whitelist = nbt.getBoolean("f_white").orElse(false);
        if (nbt.contains("filter")) {
            ListTag list = nbt.getListOrEmpty("filter");
            filter = new ArrayList<>();
            for (int i = 0; i < list.size(); i++)
                filter.add(CreativeIngredient.load(provider, list.getCompound(i).orElse(new CompoundTag())));
        } else
            filter = null;
    }
    
    @Override
    protected void loadExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        stack = nbt.read("stack", ItemStack.OPTIONAL_CODEC, provider.createSerializationContext(NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
        loadSettings(nbt, provider);
    }
    
    @Override
    protected void saveExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        nbt.store("stack", ItemStack.OPTIONAL_CODEC, provider.createSerializationContext(NbtOps.INSTANCE), stack);
        nbt.putBoolean("locked", locked);
        nbt.putBoolean("f_white", whitelist);
        if (filter != null) {
            ListTag list = new ListTag();
            for (int i = 0; i < filter.size(); i++)
                list.add(filter.get(i).save(provider));
            nbt.put("filter", list);
        } else
            nbt.remove("filter");
    }
    
    @Override
    public boolean canInteract() {
        return true;
    }
    
    @Override
    public boolean wrenchInteract(Player player) {
        if (!player.level().isClientSide())
            LittleTilesGuiRegistry.ITEM_HOLDER.open(player, this);
        return true;
    }
    
    public boolean canBeFoundInFilterList(ItemStack stack) {
        if (filter == null)
            return false;
        for (CreativeIngredient ingredient : filter)
            if (ingredient.is(getStructureLevel(), stack))
                return true;
        return false;
    }
    
    @Override
    public InteractionResult use(Level level, LittleTileContext context, BlockPos pos, Player player, BlockHitResult result) {
        if (level.isClientSide() || (locked && !(player.getMainHandItem().getItem() instanceof ItemLittleWrench)))
            return InteractionResult.SUCCESS;
        ItemStack mainStack = player.getMainHandItem();
        if (mainStack.isEmpty() && !stack.isEmpty()) {
            if (player.getInventory().add(player.getInventory().getSelectedSlot(), stack))
                stack = ItemStack.EMPTY;
            updateInput();
            updateStructure(true);
        } else if (stack.isEmpty()) {
            if (canBeFoundInFilterList(mainStack) == whitelist) {
                stack = mainStack.copyWithCount(1);
                if (!player.getAbilities().instabuild)
                    mainStack.shrink(1);
                updateInput();
                updateStructure(true);
            }
        }
        return InteractionResult.SUCCESS;
    }
    
    public void updateInput() {
        getInput(0).updateState(SignalState.of(!stack.isEmpty()));
    }
    
    /** Fits the stack onto the frame, facing outwards with its top right corner at {@link #topRight}. */
    @Override
    @Environment(EnvType.CLIENT)
    public void renderTick(PoseStack pose, SubmitNodeCollector collector, BlockPos pos, int light, float partialTickTime) {
        super.renderTick(pose, collector, pos, light, partialTickTime);
        if (stack.isEmpty())
            return;
        
        Axis rightAxis = facing.axis == Axis.X ? Axis.Z : Axis.X;
        Axis upAxis = facing.axis == Axis.Y ? Axis.Z : Axis.Y;
        Vector3f right = new Vector3f().setComponent(rightAxis.ordinal(), topRight.get(rightAxis) > 0 ? -1 : 1);
        Vector3f up = new Vector3f().setComponent(upAxis.ordinal(), (topRight.get(upAxis) > 0) == (facing.axis != Axis.Y) ? 1 : -1);
        Vector3f out = right.cross(up, new Vector3f());
        
        AlignedBox box = frame.getBox().getBox(frame.getGrid());
        float scale = Math.min(box.getSize(rightAxis), box.getSize(upAxis));
        
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, getStructureLevel(), null, 0);
        
        pose.pushPose();
        pose.translate((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2);
        pose.mulPose(new Matrix4f(new Matrix3f(right, up, out)));
        pose.scale(scale, scale, scale);
        state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public double getMaxRenderDistance() {
        return RENDER_DISTANCE;
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public AABB getRenderBoundingBox() {
        return frame.getBox().getBB(frame.getGrid());
    }
    
}
