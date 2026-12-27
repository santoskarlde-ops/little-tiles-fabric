package team.creative.littletiles.common.gui.control.animation;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import team.creative.creativecore.common.util.math.vec.Vec3d;
import team.creative.littletiles.common.gui.AnimationPreview;

public interface GuiAnimationViewerStorage {
    
    public boolean isReady();
    
    public double longestSide();
    
    public AABB overall();
    
    public Vec3d center();
    
    public boolean highlightSelected();
    
    public void highlightSelected(boolean value);
    
    @Environment(EnvType.CLIENT)
    public void renderAll(PoseStack pose, SubmitNodeCollector collector);
    
    /** Leaves the transformation of the preview in the pose, so it is also applied to its children. */
    @Environment(EnvType.CLIENT)
    public default void renderPreview(PoseStack pose, SubmitNodeCollector collector, AnimationPreview preview) {
        preview.setupRendering(pose);
        preview.animation.getRenderManager().submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
    
}
