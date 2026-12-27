package team.creative.littletiles.common.structure.registry.premade;

import net.minecraft.nbt.CompoundTag;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.common.structure.type.premade.LittleStructurePremade.LittlePremadeType;
import net.minecraft.world.item.ItemStack;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;

public class LittlePremadePreview {
    
    public final LittleGroup previews;
    private final LittlePremadeType type;
    private final CompoundTag data;
    
    public LittlePremadePreview(LittleGroup previews, LittlePremadeType type, CompoundTag data) {
        this.previews = previews;
        this.type = type;
        this.data = data;
    }
    
    /** Created on demand, because premades are loaded together with the config, before item components are bound. */
    public ItemStack createStack() {
        ItemStack stack = type.createItemStackEmpty();
        ILittleTool.setData(stack, data);
        return stack;
    }
    
    public boolean arePreviewsEqual(LittleGroup previews) {
        return this.previews.isVolumeEqual(previews);
    }
}
