package team.creative.littletiles.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import team.creative.creativecore.client.gui.GuiClientControl;
import team.creative.creativecore.client.gui.registry.GuiClientRegistry;
import team.creative.creativecore.common.gui.style.ControlFormatting;
import team.creative.littletiles.common.gui.control.animation.GuiAnimationViewer;

@Environment(EnvType.CLIENT)
public final class GuiClientAnimationViewer extends GuiClientControl<GuiAnimationViewer> {
    
    public static void register() {
        GuiClientRegistry.register(GuiAnimationViewer.class, GuiClientAnimationViewer::new);
    }
    
    public GuiClientAnimationViewer(GuiAnimationViewer control) {
        super(control);
    }
    
    @Override
    protected ControlFormatting defaultFormatting() {
        return ControlFormatting.NESTED_NO_PADDING;
    }
    
    @Override
    protected void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!control.storage.isReady())
            return;
        control.updateView();
        
        int width = rect.getContentWidth();
        int height = rect.getContentHeight();
        PoseStack view = new PoseStack();
        control.setupView(view);
        GuiAnimationPipRenderer.add(graphics, width, height, GuiAnimationPipRenderer.perspective(70, width, height, 0.05F, 4096), view.last().pose(), control.storage::renderAll);
    }
    
    @Override
    protected void flowX(int width, int preferred) {}
    
    @Override
    protected void flowY(int width, int height, int preferred) {}
    
    @Override
    protected int preferredWidth(int availableWidth) {
        return 10;
    }
    
    @Override
    protected int preferredHeight(int width, int availableHeight) {
        return 10;
    }
    
    @Override
    public void mouseMoved(double x, double y) {
        control.mouseMoved(x, y);
    }
    
    @Override
    public boolean mouseClicked(double x, double y, MouseButtonInfo info) {
        return control.mouseClicked(x, y, info.button());
    }
    
    @Override
    public void mouseReleased(double x, double y, MouseButtonInfo info) {
        control.mouseReleased(x, y, info.button());
    }
    
    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        return control.mouseScrolled(x, y, delta);
    }
    
    @Override
    public boolean keyPressed(KeyEvent key) {
        return control.keyPressed(key);
    }
    
    @Override
    public boolean keyReleased(KeyEvent key) {
        return control.keyReleased(key);
    }
    
}
