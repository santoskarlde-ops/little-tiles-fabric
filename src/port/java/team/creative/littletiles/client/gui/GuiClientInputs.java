package team.creative.littletiles.client.gui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import team.creative.creativecore.client.gui.GuiClientLayer;
import team.creative.creativecore.client.gui.GuiClientParent;
import team.creative.creativecore.client.gui.control.inventory.GuiClientSlotViewer;
import team.creative.creativecore.client.gui.control.parent.GuiClientPanel;
import team.creative.creativecore.client.gui.registry.GuiClientRegistry;
import team.creative.creativecore.common.gui.style.GuiStyle;
import team.creative.creativecore.common.gui.style.display.StyleDisplay;
import team.creative.littletiles.common.gui.signal.node.GuiSignalNode;
import team.creative.littletiles.common.gui.signal.node.GuiSignalNodeInput.GuiSignalInputNumber;
import team.creative.littletiles.common.gui.structure.GuiBlankOMatic.GuiSlotControlSelect;
import team.creative.littletiles.common.gui.tool.GuiConfigure;
import team.creative.littletiles.common.gui.tool.blueprint.GuiBlueprintAdd.GuiBlueprintAddEntry;

/** Client side of controls which only differ in how they react to input. */
@Environment(EnvType.CLIENT)
public final class GuiClientInputs {
    
    private GuiClientInputs() {}
    
    public static void registerConfigure() {
        GuiClientRegistry.register(GuiConfigure.class, Configure::new);
    }
    
    public static void registerBlueprintAddEntry() {
        GuiClientRegistry.register(GuiBlueprintAddEntry.class, BlueprintAddEntry::new);
    }
    
    public static void registerSignalNode() {
        GuiClientRegistry.register(GuiSignalNode.class, SignalNode::new);
        GuiClientRegistry.register(GuiSignalInputNumber.class, SignalInputNumber::new);
    }
    
    public static void registerSlotSelect() {
        GuiClientRegistry.register(GuiSlotControlSelect.class, SlotSelect::new);
    }
    
    static class Configure extends GuiClientLayer {
        
        Configure(GuiConfigure control) {
            super(control);
        }
        
        @Override
        public boolean keyPressed(KeyEvent key) {
            return super.keyPressed(key) || ((GuiConfigure) control).keyPressed(key);
        }
    }
    
    private static class BlueprintAddEntry extends GuiClientPanel<GuiBlueprintAddEntry> {
        
        BlueprintAddEntry(GuiBlueprintAddEntry control) {
            super(control);
        }
        
        @Override
        public boolean mouseClicked(double x, double y, MouseButtonInfo info) {
            return control.mouseClicked(x, y, info.button());
        }
    }
    
    private static class SignalNode extends GuiClientParent<GuiSignalNode> {
        
        SignalNode(GuiSignalNode control) {
            super(control);
        }
        
        @Override
        public boolean testForDoubleClick(double x, double y, MouseButtonInfo info) {
            return control.testForDoubleClick(x, y, info.button());
        }
        
        @Override
        public boolean mouseDoubleClicked(double x, double y, MouseButtonInfo info) {
            return control.mouseDoubleClicked(x, y, info.button()) || super.mouseDoubleClicked(x, y, info);
        }
    }
    
    private static class SignalInputNumber extends GuiClientParent<GuiSignalInputNumber> {
        
        SignalInputNumber(GuiSignalInputNumber control) {
            super(control);
        }
        
        @Override
        public void looseFocus() {
            super.looseFocus();
            control.looseFocus();
        }
    }
    
    private static class SlotSelect extends GuiClientSlotViewer<GuiSlotControlSelect> {
        
        SlotSelect(GuiSlotControlSelect control) {
            super(control);
        }
        
        @Override
        public StyleDisplay getBorder(GuiStyle style, StyleDisplay display) {
            return control.getBorder(style, display);
        }
        
        @Override
        public boolean mouseClicked(double x, double y, MouseButtonInfo info) {
            return control.mouseClicked(x, y, info.button());
        }
    }
    
}
