package team.creative.littletiles.common.ingredient;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import javax.annotation.Nullable;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Replaces NeoForge's item-handler capability lookups, which do not exist on Fabric. */
public final class ItemHandlerBridge {
    
    /** Hotbar plus main inventory; armor and offhand slots are not part of it (as with NeoForge's player main-inventory handler). */
    public static final int PLAYER_MAIN_SLOTS = 36;
    
    private ItemHandlerBridge() {}
    
    public static IItemHandler ofPlayer(Player player) {
        return new PlayerMainHandler(player.getInventory());
    }
    
    /** Handler for items carrying an inventory in their container component (e.g. shulker boxes) or null if there is none.
     * Changes have to be written back to the stack with {@link StackContainerHandler#save()}. */
    @Nullable
    public static StackContainerHandler ofStack(ItemStack stack) {
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        // The component is shared by all items of a stack, changing it would duplicate or delete items
        if (contents == null || stack.getCount() != 1)
            return null;
        // The component does not know its capacity, so only existing slots of other containers are used
        int slots = (int) contents.itemCopies().count();
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock)
            slots = Math.max(slots, ShulkerBoxBlockEntity.CONTAINER_SIZE); // never cut off items when saving
        return slots == 0 ? null : new StackContainerHandler(stack, contents, slots);
    }
    
    public static class StackContainerHandler implements IItemHandler {
        
        private final ItemStack stack;
        private final NonNullList<ItemStack> items;
        
        private StackContainerHandler(ItemStack stack, ItemContainerContents contents, int slots) {
            this.stack = stack;
            this.items = NonNullList.withSize(slots, ItemStack.EMPTY);
            contents.copyInto(items);
        }
        
        @Override
        public int getSlots() {
            return items.size();
        }
        
        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.get(slot);
        }
        
        @Override
        public ItemStack insertItem(int slot, ItemStack toInsert, boolean simulate) {
            if (toInsert.isEmpty() || !items.get(slot).isEmpty() || !toInsert.getItem().canFitInsideContainerItems())
                return toInsert;
            if (!simulate)
                items.set(slot, toInsert.copy());
            return ItemStack.EMPTY;
        }
        
        public void save() {
            stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }
    }
    
    private static class PlayerMainHandler implements IItemHandler {
        
        private final Container container;
        
        private PlayerMainHandler(Container container) {
            this.container = container;
        }
        
        private boolean valid(int slot) {
            return slot >= 0 && slot < getSlots();
        }
        
        @Override
        public int getSlots() {
            return Math.min(PLAYER_MAIN_SLOTS, container.getContainerSize());
        }
        
        @Override
        public ItemStack getStackInSlot(int slot) {
            return valid(slot) ? container.getItem(slot) : ItemStack.EMPTY;
        }
        
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !valid(slot) || !container.getItem(slot).isEmpty())
                return stack;
            if (!simulate)
                container.setItem(slot, stack.copy());
            return ItemStack.EMPTY;
        }
        
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || !valid(slot))
                return ItemStack.EMPTY;
            ItemStack existing = container.getItem(slot);
            if (existing.isEmpty())
                return ItemStack.EMPTY;
            int count = Math.min(amount, existing.getCount());
            if (simulate) {
                ItemStack copy = existing.copy();
                copy.setCount(count);
                return copy;
            }
            return existing.split(count);
        }
    }
}
