package team.creative.littletiles.common.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.ingredient.ILittleIngredientInventory;
import team.creative.littletiles.common.ingredient.ColorIngredient;
import team.creative.littletiles.common.ingredient.LittleIngredients;
import team.creative.littletiles.common.ingredient.LittleInventory;

public class ItemColorIngredient extends Item implements ILittleIngredientInventory {
    
    public ColorIngredientType type;
    
    public ItemColorIngredient(Item.Properties properties, ColorIngredientType type) {
        super(properties.stacksTo(1));
        this.type = type;
    }
    
    public static ItemStack generateItemStack(ColorIngredientType type, int value) {
        ItemStack stack;
        switch (type) {
            case black:
                stack = new ItemStack(LittleTilesRegistry.BLACK_COLOR.value());
                break;
            case cyan:
                stack = new ItemStack(LittleTilesRegistry.CYAN_COLOR.value());
                break;
            case magenta:
                stack = new ItemStack(LittleTilesRegistry.MAGENTA_COLOR.value());
                break;
            case yellow:
                stack = new ItemStack(LittleTilesRegistry.YELLOW_COLOR.value());
                break;
            case alpha:
                stack = new ItemStack(LittleTilesRegistry.ALPHA_COLOR.value());
                break;
            default:
                stack = ItemStack.EMPTY;
                break;
        }
        
        if (!stack.isEmpty()) {
            ColorIngredient color = new ColorIngredient();
            type.setIngredient(color, value);
            ((ItemColorIngredient) stack.getItem()).setInventory(stack, new LittleIngredients(color), null);
        }
        
        return stack;
    }
    
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack me, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess otherSlot) {
        if (other.getItem() instanceof ItemColorIngredient i && i.type == type) {
            int amount = slot.getItem().getOrDefault(LittleTilesRegistry.COLOR_AMOUNT.value(), 0);
            int otherAmount = other.getOrDefault(LittleTilesRegistry.COLOR_AMOUNT.value(), 0);
            int toAdd = Math.min(ColorIngredient.BOTTLE_SIZE - amount, otherAmount);
            if (toAdd <= 0)
                return false;
            
            slot.getItem().set(LittleTilesRegistry.COLOR_AMOUNT.value(), amount + toAdd);
            otherAmount -= toAdd;
            if (otherAmount <= 0) {
                other.remove(LittleTilesRegistry.COLOR_AMOUNT.value());
                other.setCount(0);
            } else
                other.set(LittleTilesRegistry.COLOR_AMOUNT.value(), otherAmount);
            return true;
        }
        return false;
    }
    
    public ColorIngredient loadIngredient(ItemStack stack) {
        if (stack.has(LittleTilesRegistry.COLOR_AMOUNT.value())) {
            ColorIngredient ingredient = new ColorIngredient();
            type.setIngredient(ingredient, stack.getOrDefault(LittleTilesRegistry.COLOR_AMOUNT.value(), 0));
            
            switch (type) {
                case black:
                    ingredient.setLimit(ColorIngredient.BOTTLE_SIZE, 0, 0, 0, 0);
                    break;
                case cyan:
                    ingredient.setLimit(0, ColorIngredient.BOTTLE_SIZE, 0, 0, 0);
                    break;
                case magenta:
                    ingredient.setLimit(0, 0, ColorIngredient.BOTTLE_SIZE, 0, 0);
                    break;
                case yellow:
                    ingredient.setLimit(0, 0, 0, ColorIngredient.BOTTLE_SIZE, 0);
                    break;
                case alpha:
                    ingredient.setLimit(0, 0, 0, 0, ColorIngredient.BOTTLE_SIZE);
                    break;
                default:
                    break;
            }
            return ingredient;
        }
        return null;
    }
    
    public int getColor(ItemStack stack) {
        return stack.getOrDefault(LittleTilesRegistry.COLOR_AMOUNT.value(), 0);
    }
    
    public void saveIngredient(ItemStack stack, ColorIngredient color) {
        stack.set(LittleTilesRegistry.COLOR_AMOUNT.value(), type.getIngredient(color));
    }
    
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> out, TooltipFlag flag) {
        List<Component> list = new java.util.ArrayList<>();
        appendLegacyTooltip(stack, context, list, flag);
        list.forEach(out);
    }

    protected void appendLegacyTooltip(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flagIn) {
        ColorIngredient entry = loadIngredient(stack);
        if (entry != null)
            tooltip.add(type.print(entry));
    }
    
    @Override
    public LittleIngredients getInventory(ItemStack stack) {
        ColorIngredient color = loadIngredient(stack);
        if (color != null) {
            return new LittleIngredients(color) {
                @Override
                protected boolean canAddNewIngredients() {
                    return false;
                }
                
                @Override
                protected boolean removeEmptyIngredients() {
                    return false;
                }
            };
        }
        return null;
    }
    
    @Override
    public void setInventory(ItemStack stack, LittleIngredients ingredients, LittleInventory inventory) {
        ColorIngredient color = ingredients.get(ColorIngredient.class);
        if (color != null && type.getIngredient(color) > 0) {
            saveIngredient(stack, color);
            return;
        }
        
        stack.remove(LittleTilesRegistry.COLOR_AMOUNT.value());
        stack.setCount(0);
    }
    
    @Override
    public boolean shouldBeMerged() {
        return true;
    }
    
    public static enum ColorIngredientType {
        
        black {
            
            @Override
            public int getIngredient(ColorIngredient ingredient) {
                return ingredient.black;
            }
            
            @Override
            public void setIngredient(ColorIngredient ingredient, int value) {
                ingredient.black = value;
            }
            
            @Override
            public Component print(ColorIngredient ingredient) {
                return Component.literal(ingredient.getBlackDescription());
            }
        },
        cyan {
            
            @Override
            public int getIngredient(ColorIngredient ingredient) {
                return ingredient.cyan;
            }
            
            @Override
            public void setIngredient(ColorIngredient ingredient, int value) {
                ingredient.cyan = value;
            }
            
            @Override
            public Component print(ColorIngredient ingredient) {
                return Component.literal(ingredient.getCyanDescription());
            }
            
        },
        magenta {
            
            @Override
            public int getIngredient(ColorIngredient ingredient) {
                return ingredient.magenta;
            }
            
            @Override
            public void setIngredient(ColorIngredient ingredient, int value) {
                ingredient.magenta = value;
            }
            
            @Override
            public Component print(ColorIngredient ingredient) {
                return Component.literal(ingredient.getMagentaDescription());
            }
            
        },
        yellow {
            
            @Override
            public int getIngredient(ColorIngredient ingredient) {
                return ingredient.yellow;
            }
            
            @Override
            public void setIngredient(ColorIngredient ingredient, int value) {
                ingredient.yellow = value;
            }
            
            @Override
            public Component print(ColorIngredient ingredient) {
                return Component.literal(ingredient.getYellowDescription());
            }
            
        },
        alpha {
            
            @Override
            public int getIngredient(ColorIngredient ingredient) {
                return ingredient.alpha;
            }
            
            @Override
            public void setIngredient(ColorIngredient ingredient, int value) {
                ingredient.alpha = value;
            }
            
            @Override
            public Component print(ColorIngredient ingredient) {
                return Component.literal(ingredient.getAlphaDescription());
            }
            
        };
        
        public abstract int getIngredient(ColorIngredient ingredient);
        
        public abstract void setIngredient(ColorIngredient ingredient, int value);
        
        public abstract Component print(ColorIngredient ingredient);
        
        public static ColorIngredientType getType(String type) {
            switch (type.toLowerCase()) {
                case "black":
                    return ColorIngredientType.black;
                case "cyan":
                    return ColorIngredientType.cyan;
                case "magenta":
                    return ColorIngredientType.magenta;
                case "yellow":
                    return ColorIngredientType.yellow;
                case "alpha":
                    return ColorIngredientType.alpha;
                default:
                    return null;
            }
        }
    }
}