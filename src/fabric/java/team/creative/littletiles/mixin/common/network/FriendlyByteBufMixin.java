package team.creative.littletiles.mixin.common.network;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;

/** Large structures exceed the default nbt quota */
@Mixin(FriendlyByteBuf.class)
public class FriendlyByteBufMixin {
    
    @WrapOperation(method = "readNbt(Lio/netty/buffer/ByteBuf;)Lnet/minecraft/nbt/CompoundTag;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/NbtAccounter;defaultQuota()Lnet/minecraft/nbt/NbtAccounter;"), require = 1)
    private static NbtAccounter littletiles$removeQuota(Operation<NbtAccounter> original) {
        return NbtAccounter.unlimitedHeap();
    }
    
}
