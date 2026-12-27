package team.creative.littletiles.common.ingredient;

import team.creative.littletiles.common.ingredient.ItemHandlerBridge.StackContainerHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

import javax.annotation.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import team.creative.creativecore.common.util.inventory.InventoryUtils;
import team.creative.creativecore.common.util.mc.LevelUtils;
import team.creative.littletiles.api.common.ingredient.ILittleIngredientInventory;
import team.creative.littletiles.api.common.ingredient.ILittleIngredientSupplier;
import team.creative.littletiles.common.ingredient.NotEnoughIngredientsException.NotEnoughSpaceException;

public class LittleInventory implements Iterable<ItemStack> {
    
    protected Player player;
    protected final Level level;
    protected IItemHandler inventory;
    
    private boolean simulate;
    
    protected List<LittleInventory> subInventories;
    protected List<LittleIngredients> inventories;
    protected List<Integer> inventoriesId;
    protected List<ItemStack> cachedInventory;
    
    public boolean allowDrop = true;
    
    public LittleInventory(Player player) {
        this(player, ItemHandlerBridge.ofPlayer(player));
    }
    
    public LittleInventory(Level level, IItemHandler inventory) {
        this(null, level, inventory);
    }
    
    public LittleInventory(Player player, IItemHandler inventory) {
        this(player, Objects.requireNonNull(player, "player").level(), inventory);
    }
    
    private LittleInventory(Player player, Level level, IItemHandler inventory) {
        this.player = player;
        this.level = Objects.requireNonNull(level, "level");
        this.inventory = inventory;
        this.inventories = new ArrayList<>();
        this.inventoriesId = new ArrayList<>();
        this.subInventories = new ArrayList<>();
        reloadInventories(false);
    }
    
    public void reloadInventories(boolean onlyIngredientInventories) {
        inventories.clear();
        inventoriesId.clear();
        if (!onlyIngredientInventories)
            subInventories.clear();
        
        for (int i = 0; i < size(); i++) {
            ItemStack stack = get(i);
            if (stack.getItem() instanceof ILittleIngredientInventory inv) {
                LittleIngredients ingredient = inv.getInventory(stack);
                if (ingredient != null) {
                    inventories.add(ingredient);
                    inventoriesId.add(i);
                }
            } else if (!onlyIngredientInventories) {
                IItemHandler handler = ItemHandlerBridge.ofStack(stack);
                if (handler != null)
                    subInventories.add(new LittleInventory(player, level, handler));
            }
        }
    }
    
    public boolean isSimulation() {
        return simulate;
    }
    
    public void startSimulation() {
        simulate = false;
        cachedInventory = new ArrayList<ItemStack>();
        for (int i = 0; i < size(); i++)
            cachedInventory.add(get(i).copy());
        
        simulate = true;
        reloadInventories(false);
    }
    
    public void stopSimulation() {
        simulate = false;
        cachedInventory = null;
        
        reloadInventories(false);
    }
    
    public boolean addStack(ItemStack stack) {
        return addStack(stack, false);
    }
    
    public boolean addStack(ItemStack stack, boolean onlyMerge) {
        for (int i = 0; i < size(); i++) {
            ItemStack inventoryStack = get(i);
            if (!(inventoryStack.getItem() instanceof ILittleIngredientInventory) && InventoryUtils.isItemStackEqual(inventoryStack, stack)) {
                int amount = Math.min(stack.getMaxStackSize() - inventoryStack.getCount(), stack.getCount());
                if (amount > 0) {
                    inventoryStack.setCount(inventoryStack.getCount() + amount);
                    
                    stack.shrink(amount);
                    if (stack.isEmpty())
                        return true;
                }
            }
        }
        
        if (addStackToSubInventories(stack, true))
            return true;
        
        if (onlyMerge)
            return false;
        
        for (int i = 0; i < size(); i++) {
            if (get(i).isEmpty()) {
                if (simulate)
                    cachedInventory.set(i, stack);
                else if (!inventory.insertItem(i, stack, false).isEmpty())
                    continue;
                return true;
            }
        }
        
        return addStackToSubInventories(stack, false);
    }
    
    private boolean addStackToSubInventories(ItemStack stack, boolean onlyMerge) {
        for (LittleInventory sub : subInventories) {
            int before = stack.getCount();
            boolean added = sub.addStack(stack, onlyMerge);
            if (added || stack.getCount() != before)
                sub.saveContainer();
            if (added)
                return true;
        }
        return false;
    }
    
    /** Writes the content back if this inventory is stored inside of an item */
    private void saveContainer() {
        if (inventory instanceof StackContainerHandler container)
            container.save();
    }
    
    public void addOrDropStacks(List<ItemStack> stacks) throws NotEnoughSpaceException {
        List<ItemStack> toDrop = null;
        for (ItemStack stack : stacks) {
            if (!addStack(stack)) {
                if (toDrop == null)
                    toDrop = new ArrayList<>();
                toDrop.add(stack);
                
            }
        }
        
        if (toDrop != null) {
            if (player == null || !allowDrop)
                throw new NotEnoughSpaceException(new StackIngredient(toDrop));
            
            if (!simulate && !player.level().isClientSide())
                LevelUtils.dropItem(player, toDrop);
        }
    }
    
    public ItemStack get(int index) {
        return simulate ? cachedInventory.get(index) : inventory.getStackInSlot(index);
    }
    
    public int size() {
        if (inventory instanceof Inventory)
            return 36;
        return simulate ? cachedInventory.size() : inventory.getSlots();
    }
    
    @Override
    public Iterator<ItemStack> iterator() {
        if (simulate)
            return cachedInventory.iterator();
        return new Iterator<ItemStack>() {
            
            public int index = 0;
            
            @Override
            public boolean hasNext() {
                return index < inventory.getSlots();
            }
            
            @Override
            public ItemStack next() {
                return inventory.getStackInSlot(index++);
            }
            
        };
    }
    
    protected LittleIngredient take(LittleIngredient ingredient) {
        for (LittleIngredients ingredients : inventories) {
            ingredient = ingredients.sub(ingredient);
            if (ingredient == null)
                return null;
        }
        
        for (int i = 0; i < subInventories.size(); i++) {
            ingredient = subInventories.get(i).take(ingredient);
            if (ingredient == null)
                return null;
        }
        
        return ingredient;
    }
    
    protected boolean takeFromStacks(HolderLookup.Provider provider, LittleIngredients ingredients, LittleIngredients overflow) {
        for (int i = 0; i < size(); i++) {
            
            if (ingredients.isEmpty())
                return true;
            
            ItemStack stack = get(i);
            
            if (stack.isEmpty())
                continue;
            
            LittleIngredients stackIngredients = LittleIngredient.extractWithoutCount(provider, stack, false);
            if (stackIngredients != null) {
                int amount = ingredients.getMinimumCount(stackIngredients, stack.getCount());
                if (amount > -1) {
                    stackIngredients.scale(amount);
                    overflow.add(ingredients.sub(stackIngredients));
                    stack.shrink(amount);
                    continue;
                }
            }
            
            LittleIngredient[] content = ingredients.getContent();
            for (int j = 0; j < content.length; j++)
                if (content[j] != null)
                    if (LittleIngredient.handleExtra(level, content[j], stack, overflow))
                        content[j] = null;
                    
            if (ingredients.isEmpty())
                return true;
            
        }
        
        for (int i = 0; i < subInventories.size(); i++)
            if (subInventories.get(i).takeFromStacks(provider, ingredients, overflow))
                return true;
            
        for (int i = 0; i < size(); i++) {
            
            if (ingredients.isEmpty())
                return true;
            
            ItemStack stack = get(i);
            if (stack.getItem() instanceof ILittleIngredientSupplier)
                ((ILittleIngredientSupplier) stack.getItem()).requestIngredients(stack, ingredients, overflow, this);
        }
        
        return ingredients.isEmpty();
    }
    
    public void take(HolderLookup.Provider provider, LittleIngredients ingredients) throws NotEnoughIngredientsException {
        for (LittleIngredient ingredient : ingredients.getContent())
            if (ingredient != null)
                ingredients.set(ingredient.getClass(), take(ingredient));
            
        if (!ingredients.isEmpty()) { // Try to drain remaining ingredients from inventory
            LittleIngredients overflow = new LittleIngredients();
            takeFromStacks(provider, ingredients, overflow);
            
            if (!ingredients.isEmpty())
                throw new NotEnoughIngredientsException(ingredients);
            
            if (!overflow.isEmpty()) {
                try {
                    give(overflow);
                } catch (NotEnoughSpaceException e) {
                    List<ItemStack> stacks = overflow.handleOverflow();
                    if (stacks != null && !stacks.isEmpty())
                        addOrDropStacks(stacks);
                }
            }
        }
        
        saveInventories();
    }
    
    protected LittleIngredient tryGive(LittleIngredient ingredient) {
        for (LittleIngredients ingredients : inventories) {
            ingredient = ingredients.add(ingredient);
            if (ingredient == null)
                return null;
        }
        
        for (int i = 0; i < subInventories.size(); i++) {
            ingredient = subInventories.get(i).tryGive(ingredient);
            if (ingredient == null)
                return null;
        }
        
        return ingredient;
    }
    
    protected LittleIngredient give(LittleIngredient ingredient) throws NotEnoughSpaceException {
        ingredient = tryGive(ingredient);
        if (ingredient == null)
            return null;
        
        try {
            List<ItemStack> stacks = LittleIngredient.handleOverflow(ingredient);
            if (stacks != null)
                addOrDropStacks(stacks);
            return null;
        } catch (NotEnoughSpaceException e) {
            return ingredient;
        }
    }
    
    public void give(LittleIngredients ingredients) throws NotEnoughSpaceException {
        LittleIngredients remainings = new LittleIngredients();
        for (LittleIngredient ingredient : ingredients.getContent())
            if (ingredient != null)
                remainings.set(ingredient.getClass(), give(ingredient));
            
        if (!remainings.isEmpty())
            throw new NotEnoughSpaceException(remainings);
        
        saveInventories();
    }
    
    public void saveInventories() {
        for (int i = 0; i < inventoriesId.size(); i++) {
            int index = inventoriesId.get(i);
            ItemStack stack = get(index);
            ((ILittleIngredientInventory) stack.getItem()).setInventory(stack, inventories.get(i), this);
        }
        
        for (LittleInventory sub : subInventories)
            sub.saveInventories();
        
        saveContainer();
        reloadInventories(true);
    }
    
    @Nullable
    public Player getPlayer() {
        return player;
    }
    
}
