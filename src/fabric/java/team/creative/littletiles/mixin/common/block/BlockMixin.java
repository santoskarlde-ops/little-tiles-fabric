package team.creative.littletiles.mixin.common.block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.world.level.block.Block;
import team.creative.littletiles.api.common.block.LittleBlock;
import team.creative.littletiles.common.block.little.registry.LittleBlockProvider;
import team.creative.littletiles.common.block.little.registry.LittleBlockRegistry;

@Mixin(Block.class)
public class BlockMixin implements LittleBlockProvider {
    
    @Unique
    private boolean littletiles$special;
    
    @Unique
    private LittleBlock littletiles$block;
    
    @Unique
    private void littletiles$checkCache() {
        if (littletiles$block == null)
            LittleBlockRegistry.calculateCache((Block) (Object) this);
    }
    
    @Override
    public LittleBlock getLittleBlock() {
        littletiles$checkCache();
        return littletiles$block;
    }
    
    @Override
    public boolean isSpecialBlock() {
        littletiles$checkCache();
        return littletiles$special;
    }
    
    @Override
    public void setCache(LittleBlock block, boolean special) {
        this.littletiles$block = block;
        this.littletiles$special = special;
    }
    
}
