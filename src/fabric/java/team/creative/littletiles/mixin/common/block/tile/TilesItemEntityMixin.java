package team.creative.littletiles.mixin.common.block.tile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import team.creative.littletiles.common.block.mc.BlockTile;

/** Items slide on slippery tiles */
@Mixin(ItemEntity.class)
public class TilesItemEntityMixin {
    
    @WrapOperation(method = "tick", require = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float littletiles$getFriction(Block block, Operation<Float> original) {
        ItemEntity entity = (ItemEntity) (Object) this;
        return block instanceof BlockTile tiles ? tiles.getFriction(entity.level(), entity.getBlockPosBelowThatAffectsMyMovement(), entity) : original.call(block);
    }
    
}
