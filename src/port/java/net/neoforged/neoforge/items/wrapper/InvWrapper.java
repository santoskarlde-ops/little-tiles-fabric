package net.neoforged.neoforge.items.wrapper;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

public class InvWrapper implements IItemHandlerModifiable {
    
    protected final Container container;
    
    public InvWrapper(Container container) {
        this.container = container;
    }
    
    @Override
    public int getSlots() {
        return container.getContainerSize();
    }
    
    @Override
    public ItemStack getStackInSlot(int slot) {
        return container.getItem(slot);
    }
    
    /** Only fills empty slots, merging is done by the callers */
    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !container.getItem(slot).isEmpty() || !container.canPlaceItem(slot, stack))
            return stack;
        if (!simulate)
            container.setItem(slot, stack.copy());
        return ItemStack.EMPTY;
    }
    
    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        container.setItem(slot, stack);
    }
}
