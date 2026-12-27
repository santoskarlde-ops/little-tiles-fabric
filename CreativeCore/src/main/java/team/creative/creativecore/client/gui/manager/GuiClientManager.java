package team.creative.creativecore.client.gui.manager;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonInfo;
import team.creative.creativecore.client.gui.GuiClientLayer;
import team.creative.creativecore.common.gui.manager.GuiManager;
import team.creative.creativecore.common.gui.manager.GuiManagerDist;

public class GuiClientManager<T extends GuiManager> implements GuiManagerDist {
    
    public final T manager;
    
    public GuiClientManager(T manager) {
        this.manager = manager;
    }
    
    public void renderOverlay(GuiGraphicsExtractor graphics, GuiClientLayer layer, int mouseX, int mouseY) {}
    
    public void mouseReleased(double x, double y, MouseButtonInfo info) {}
    
    public void mouseClickedOutside(double x, double y) {}
    
}
