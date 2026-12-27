package team.creative.littletiles.client.gui;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonInfo;
import team.creative.creativecore.client.gui.GuiClientControl;
import team.creative.creativecore.client.gui.registry.GuiClientRegistry;
import team.creative.creativecore.client.render.gui.CreativeGuiGraphics;
import team.creative.creativecore.common.gui.style.ControlFormatting;
import team.creative.creativecore.common.gui.style.Icon;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.common.gui.control.animation.GuiIsoAnimationViewer;
import team.creative.littletiles.common.gui.tool.blueprint.GuiBlueprintAnimationStorage;

@Environment(EnvType.CLIENT)
public final class GuiClientIsoAnimationViewer extends GuiClientControl<GuiIsoAnimationViewer> {
    
    public static void register() {
        GuiClientRegistry.register(GuiIsoAnimationViewer.class, GuiClientIsoAnimationViewer::new);
    }
    
    public GuiClientIsoAnimationViewer(GuiIsoAnimationViewer control) {
        super(control);
    }
    
    @Override
    protected ControlFormatting defaultFormatting() {
        return ControlFormatting.NESTED_NO_PADDING;
    }
    
    @Override
    protected void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        GuiBlueprintAnimationStorage storage = control.item.blueprint.storage;
        if (!storage.isReady() || !storage.isReady(control.item))
            return;
        control.updateView();
        
        int width = rect.getContentWidth();
        int height = rect.getContentHeight();
        float distance = (float) storage.longestSide() * 2 + 64;
        PoseStack view = new PoseStack();
        float scale = control.setupView(view, distance);
        GuiAnimationPipRenderer.add(graphics, width, height, GuiAnimationPipRenderer.orthographic(width, height, distance * 2 * scale), view.last().pose(), (pose, collector) -> {
            pose.pushPose();
            storage.renderAll(pose, collector);
            pose.popPose();
            if (control.visibleAxis)
                GuiAnimationPipRenderer.submitLines(pose, collector, List.of(control.getBox().getABB(control.getGrid())), 2, ColorUtils.WHITE, true);
        });
        
        Font font = Minecraft.getInstance().font;
        int axisWidth = 20;
        int axisHeight = 16;
        
        int x = width / 2 - axisWidth / 2;
        int y = height - axisHeight;
        graphics.text(font, control.getXFacing().axis.name(), x, y + font.lineHeight / 2, ColorUtils.WHITE);
        renderIcon(graphics, control.getXFacing().positive ? Icon.ARROW_RIGHT : Icon.ARROW_LEFT, x + 8, y, 1, 0);
        
        y = height / 2 - axisHeight / 2;
        graphics.text(font, control.getYFacing().axis.name(), 5, y, ColorUtils.WHITE);
        renderIcon(graphics, control.getYFacing().positive ? Icon.ARROW_UP : Icon.ARROW_DOWN, 0, y - 18, 0, -1);
    }
    
    private static void renderIcon(GuiGraphicsExtractor graphics, Icon icon, int x, int y, int shadowX, int shadowY) {
        CreativeGuiGraphics creative = CreativeGuiGraphics.as(graphics);
        creative.textureRectColor(icon.identifier(), x + shadowX, y + shadowY, icon.width(), icon.height(), icon.minX(), icon.minY(), icon.minX() + icon.width(), icon.minY() + icon.height(),
            ColorUtils.BLACK);
        creative.textureRect(icon.identifier(), x, y, icon.width(), icon.height(), icon.minX(), icon.minY());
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
    
}
