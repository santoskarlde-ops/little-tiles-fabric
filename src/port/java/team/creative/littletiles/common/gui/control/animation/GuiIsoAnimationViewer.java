package team.creative.littletiles.common.gui.control.animation;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import team.creative.creativecore.common.gui.GuiControl;
import team.creative.creativecore.common.gui.IGuiParent;
import team.creative.creativecore.common.gui.event.GuiControlChangedEvent;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.vec.SmoothValue;
import team.creative.creativecore.common.util.math.vec.Vec3d;
import team.creative.littletiles.client.gui.GuiClientCompat;
import team.creative.littletiles.client.gui.GuiClientIsoAnimationViewer;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.gui.tool.blueprint.GuiBlueprintAnimationStorage;
import team.creative.littletiles.common.gui.tool.blueprint.GuiTreeItemStructure;
import team.creative.littletiles.common.math.box.LittleBox;

public class GuiIsoAnimationViewer extends GuiControl {
    static {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT)
            GuiClientIsoAnimationViewer.register();
    }
    
    private static final float MAXIMUM_ZOOM = 1F / (float) LittleGrid.OVERALL_DEFAULT_PIXEL_LENGTH;
    
    protected SmoothValue rotX = new SmoothValue(200);
    protected SmoothValue rotY = new SmoothValue(200);
    protected SmoothValue rotZ = new SmoothValue(200);
    protected SmoothValue scale = new SmoothValue(200, 1);
    
    protected SmoothValue offX = new SmoothValue(200);
    protected SmoothValue offY = new SmoothValue(200);
    
    private GuiIsoView view;
    
    private boolean initialized = false;
    private boolean grabbed = false;
    public double grabX;
    public double grabY;
    public final GuiTreeItemStructure item;
    
    private LittleBox box;
    private LittleGrid grid;
    private boolean even;
    
    public boolean visibleAxis = true;
    
    public GuiIsoAnimationViewer(IGuiParent parent, String name, GuiTreeItemStructure item, LittleBox box, LittleGrid grid, boolean even) {
        super(parent, name);
        this.item = item;
        this.setView(GuiIsoView.UP);
        this.box = box.copy();
        this.grid = grid;
        this.even = even;
    }
    
    public LittleBox getBox() {
        return box;
    }
    
    public LittleGrid getGrid() {
        return grid;
    }
    
    public void setAxis(LittleBox box, LittleGrid grid) {
        this.box = box.copy();
        this.grid = grid;
        raiseEvent(new GuiAnimationAxisChangedEvent(this));
    }
    
    public boolean isEven() {
        return even;
    }
    
    public void setEven(boolean even) {
        boolean changed = this.even != even;
        this.even = even;
        
        if (!changed || box == null)
            return;
        
        box = box.copy();
        if (even) {
            box.minX -= 1;
            box.minY -= 1;
            box.minZ -= 1;
        } else {
            box.minX += 1;
            box.minY += 1;
            box.minZ += 1;
        }
        raiseEvent(new GuiAnimationAxisChangedEvent(this));
    }
    
    public void setView(GuiIsoView view) {
        this.view = view;
        this.rotX.set(view.rotX);
        this.rotY.set(view.rotY);
        this.rotZ.set(view.rotZ);
        if (getParent() != null)
            raiseEvent(new GuiAnimationViewChangedEvent(this));
    }
    public void mouseMoved(double x, double y) {
        if (!grabbed)
            return;
        double scale = calculateScale();
        offX.add((x - grabX) / scale);
        offY.add((y - grabY) / scale);
        grabX = x;
        grabY = y;
    }
    public boolean mouseClicked(double x, double y, int button) {
        switch (button) {
            case 0 -> {
                grabX = x;
                grabY = y;
                grabbed = true;
            }
            case 1 -> clickToSetAxis(x, y);
            case 2 -> resetView();
        }
        return true;
    }
    public void mouseReleased(double x, double y, int button) {
        grabbed = false;
    }
    public boolean mouseScrolled(double x, double y, double delta) {
        scale.add(0.05 * delta * (Minecraft.getInstance().hasControlDown() ? 5 : 1));
        if (Math.pow(scale.aimed(), 2) > MAXIMUM_ZOOM)
            scale.set(Math.sqrt(MAXIMUM_ZOOM));
        if (scale.aimed() < 0)
            scale.set(0);
        return true;
    }
    
    public void clickToSetAxis(double x, double y) {
        GuiBlueprintAnimationStorage storage = item.blueprint.storage;
        if (!storage.isReady() || !storage.isReady(item))
            return;
        
        float scale = calculateScale();
        Vec3d center = storage.center();
        
        team.creative.creativecore.common.util.math.base.Axis one = view.xAxis.axis;
        int posOne = grid.toGrid(-offX.current() * view.xAxis.offset() + ((x - GuiClientCompat.rect(this).getWidth() / 2) / scale) * view.xAxis.offset() + center.get(one));
        int sizeOne = box.getSize(one);
        box.setMax(one, posOne + sizeOne);
        box.setMin(one, posOne);
        
        team.creative.creativecore.common.util.math.base.Axis two = view.yAxis.axis;
        int posTwo = grid.toGrid((-offY.current() + (y - GuiClientCompat.rect(this).getHeight() / 2) / scale) * -view.yAxis.offset() + center.get(two));
        int sizeTwo = box.getSize(two);
        box.setMax(two, posTwo + sizeTwo);
        box.setMin(two, posTwo);
        
        raiseEvent(new GuiAnimationAxisChangedEvent(this));
        
        if (dist() != null)
            dist().playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON);
    }
    
    public void resetView() {
        offX.set(0);
        offY.set(0);
        
        scale.set(Math.sqrt(0.9 / item.blueprint.storage.longestSide()));
    }
    
    public void nextAxis() {
        setView(team.creative.creativecore.common.util.math.base.Axis.values()[(view.zAxis.axis.ordinal() + 1) % team.creative.creativecore.common.util.math.base.Axis
                .values().length].facing(true));
    }
    
    public void mirrorView() {
        setView(view.zAxis.opposite());
    }
    
    public void setView(Facing facing) {
        setView(switch (facing) {
            case EAST -> GuiIsoView.EAST;
            case WEST -> GuiIsoView.WEST;
            case UP -> GuiIsoView.UP;
            case DOWN -> GuiIsoView.DOWN;
            case SOUTH -> GuiIsoView.SOUTH;
            case NORTH -> GuiIsoView.NORTH;
        });
    }
    
    protected float calculateScale() {
        float dimensionScale = Math.min(GuiClientCompat.rect(this).getContentWidth(), (float) GuiClientCompat.rect(this).getContentHeight());
        return (float) (dimensionScale * Math.pow(this.scale.current(), 2));
    }
    
    /** Updates everything that changes over time, has to be called once per frame. */
    @Environment(EnvType.CLIENT)
    public void updateView() {
        if (!initialized) {
            resetView();
            initialized = true;
        }
        
        rotX.tick();
        rotY.tick();
        rotZ.tick();
        scale.tick();
        offX.tick();
        offY.tick();
    }
    
    /** @param distance
     *            between the camera and the center in blocks
     * @return size of a block in gui pixels */
    @Environment(EnvType.CLIENT)
    public float setupView(PoseStack pose, float distance) {
        float scale = calculateScale();
        pose.scale(scale, scale, scale);
        pose.translate(offX.current(), -offY.current(), -distance);
        
        pose.mulPose(new Matrix4f().rotation(Axis.XP.rotationDegrees((float) rotX.current())));
        pose.mulPose(new Matrix4f().rotation(Axis.YP.rotationDegrees((float) rotY.current())));
        pose.mulPose(new Matrix4f().rotation(Axis.ZP.rotationDegrees((float) rotZ.current())));
        
        Vec3d center = item.blueprint.storage.center();
        pose.translate(-center.x, -center.y, -center.z);
        return scale;
    }
    
    public void closed() {}
    public void init() {}
    public void tick() {}
    
    public team.creative.creativecore.common.util.math.base.Axis axis() {
        return view.zAxis.axis;
    }
    
    public Facing getXFacing() {
        return view.xAxis;
    }
    
    public Facing getYFacing() {
        return view.yAxis;
    }
    
    public Facing getZFacing() {
        return view.zAxis;
    }
    
    public static class GuiAnimationAxisChangedEvent extends GuiControlChangedEvent {
        
        public GuiAnimationAxisChangedEvent(GuiIsoAnimationViewer viewer) {
            super(viewer);
        }
        
    }
    
    public static class GuiAnimationViewChangedEvent extends GuiControlChangedEvent {
        
        public GuiAnimationViewChangedEvent(GuiIsoAnimationViewer viewer) {
            super(viewer);
        }
        
    }
    
    static enum GuiIsoView {
        
        UP(90, 90, 0, Facing.SOUTH, Facing.EAST, Facing.UP),
        DOWN(-90, 90, 0, Facing.SOUTH, Facing.WEST, Facing.DOWN),
        EAST(0, -90, 0, Facing.NORTH, Facing.UP, Facing.EAST),
        WEST(0, 90, 0, Facing.SOUTH, Facing.UP, Facing.WEST),
        SOUTH(0, 0, 0, Facing.EAST, Facing.UP, Facing.SOUTH),
        NORTH(0, 180, 0, Facing.WEST, Facing.UP, Facing.NORTH);
        
        public final float rotX;
        public final float rotY;
        public final float rotZ;
        
        public final Facing xAxis;
        public final Facing yAxis;
        public final Facing zAxis;
        
        private GuiIsoView(float rotX, float rotY, float rotZ, Facing xAxis, Facing yAxis, Facing zAxis) {
            this.rotX = rotX;
            this.rotY = rotY;
            this.rotZ = rotZ;
            this.xAxis = xAxis;
            this.yAxis = yAxis;
            this.zAxis = zAxis;
        }
    }
    
}
