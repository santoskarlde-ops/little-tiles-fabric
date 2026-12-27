package team.creative.littletiles.client.render.block;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.common.block.entity.BETilesRendered;
import team.creative.littletiles.common.structure.LittleStructure;

/** Structures which are drawn every frame. The tiles themselves are part of the chunk mesh, see {@link LittleTilesBlockModel}. */
@Environment(EnvType.CLIENT)
public class BETilesRenderer implements BlockEntityRenderer<BETilesRendered, BETilesRenderer.TilesRenderState> {
    
    @Override
    public TilesRenderState createRenderState() {
        return new TilesRenderState();
    }
    
    @Override
    public void extractRenderState(BETilesRendered be, TilesRenderState state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.partialTicks = partialTicks;
        for (LittleStructure structure : be.rendering())
            state.structures.add(structure);
    }
    
    @Override
    public void submit(TilesRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (LittleStructure structure : state.structures) {
            pose.pushPose();
            structure.renderTick(pose, collector, state.blockPos, state.lightCoords, state.partialTicks);
            pose.popPose();
        }
    }
    
    /** Structures can be much bigger than the block, so they have to be drawn even if the section of the main block cannot be seen */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
    
    @Override
    public boolean shouldRender(BETilesRendered be, Vec3 cameraPosition) {
        return Vec3.atCenterOf(be.getBlockPos()).closerThan(cameraPosition, be.render.getMaxRenderDistance());
    }
    
    @Environment(EnvType.CLIENT)
    public static class TilesRenderState extends BlockEntityRenderState {
        
        private final List<LittleStructure> structures = new ArrayList<>();
        private float partialTicks;
        
    }
    
}
