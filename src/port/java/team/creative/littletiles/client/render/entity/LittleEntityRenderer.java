package team.creative.littletiles.client.render.entity;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.common.compat.creativecore.VecOriginPose;
import team.creative.littletiles.common.entity.LittleEntity;

@Environment(EnvType.CLIENT)
public class LittleEntityRenderer extends EntityRenderer<LittleEntity, LittleEntityRenderer.LittleEntityRenderState> {
    
    public LittleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }
    
    @Override
    public boolean shouldRender(LittleEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return entity.hasLoaded() && super.shouldRender(entity, frustum, camX, camY, camZ, partialTick);
    }
    
    @Override
    protected AABB getBoundingBoxForCulling(LittleEntity entity, float partialTick) {
        return entity.getRenderManager().getRenderBounds(partialTick);
    }
    
    @Override
    public LittleEntityRenderState createRenderState() {
        return new LittleEntityRenderState();
    }
    
    @Override
    public void extractRenderState(LittleEntity entity, LittleEntityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (!entity.hasLoaded())
            return;
        
        LittleEntityRenderManager manager = entity.getRenderManager();
        manager.extracted = true;
        state.transform = VecOriginPose.of(entity.getOrigin(), partialTick).transform(state.x, state.y, state.z);
        state.level = manager.extract(new Vec3(state.x, state.y, state.z), entityRenderDispatcher.camera != null ? entityRenderDispatcher.camera.position() : null, null, partialTick);
    }
    
    /** The pose is located at the position of the entity, but not rotated */
    @Override
    public void submit(LittleEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            pose.pushPose();
            pose.mulPose(state.transform);
            state.level.submit(pose, collector, state.outlineColor, camera);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
    
    public static class LittleEntityRenderState extends EntityRenderState {
        
        private Matrix4f transform;
        private LittleEntityRenderManager.State level;
        
    }
    
}
