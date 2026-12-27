package team.creative.littletiles.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.PrimedTnt;
import team.creative.littletiles.common.entity.PrimedSizedTnt;

public class RenderSizedTNTPrimed extends TntRenderer {
    
    public RenderSizedTNTPrimed(EntityRendererProvider.Context context) {
        super(context);
    }
    
    @Override
    public TntRenderState createRenderState() {
        return new SizedTntRenderState();
    }
    
    @Override
    public void extractRenderState(PrimedTnt entity, TntRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (entity instanceof PrimedSizedTnt tnt && state instanceof SizedTntRenderState sized) {
            sized.sizeX = (float) tnt.size.getPosX(tnt.grid);
            sized.sizeY = (float) tnt.size.getPosY(tnt.grid);
            sized.sizeZ = (float) tnt.size.getPosZ(tnt.grid);
        }
    }
    
    @Override
    public void submit(TntRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        if (state instanceof SizedTntRenderState sized)
            pose.scale(sized.sizeX, sized.sizeY, sized.sizeZ);
        super.submit(state, pose, collector, camera);
        pose.popPose();
    }
    
    private static class SizedTntRenderState extends TntRenderState {
        
        private float sizeX = 1;
        private float sizeY = 1;
        private float sizeZ = 1;
        
    }
    
}
