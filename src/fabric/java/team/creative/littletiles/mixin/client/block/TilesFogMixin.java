package team.creative.littletiles.mixin.client.block;

import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import team.creative.littletiles.client.render.block.BlockTileRenderProperties;

/** Water and lava tiles color the fog while the camera is inside of them */
@Mixin(FogRenderer.class)
public class TilesFogMixin {
    
    @ModifyExpressionValue(method = "computeFogColor", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;getBaseColor(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/Camera;IF)Lorg/joml/Vector3fc;"))
    private Vector3fc littletiles$getBaseColor(Vector3fc color, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) ClientLevel level, @Local(argsOnly = true,
            ordinal = 0) float partialTicks) {
        return BlockTileRenderProperties.getFogColor(level, camera.blockPosition(), camera.entity(), color, partialTicks);
    }
    
}
