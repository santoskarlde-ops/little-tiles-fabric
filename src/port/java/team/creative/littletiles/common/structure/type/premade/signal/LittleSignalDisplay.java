package team.creative.littletiles.common.structure.type.premade.signal;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.box.AlignedBox;
import team.creative.creativecore.common.util.math.box.BoxCorner;
import team.creative.creativecore.common.util.math.box.BoxFace;
import team.creative.creativecore.common.util.math.vec.Vec3f;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.box.SurroundingBox;
import team.creative.littletiles.common.math.vec.LittleVec;
import team.creative.littletiles.common.structure.directional.StructureDirectional;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.common.structure.relative.StructureRelative;
import team.creative.littletiles.common.structure.signal.SignalState;
import team.creative.littletiles.common.structure.signal.output.InternalSignalOutput;
import team.creative.littletiles.common.structure.type.premade.LittleStructurePremade;

public class LittleSignalDisplay extends LittleStructurePremade {
    
    public static final int RENDER_DISTANCE = 64;
    
    @StructureDirectional(color = ColorUtils.CYAN)
    public StructureRelative frame;
    
    @StructureDirectional
    public Facing facing;
    
    @StructureDirectional
    public Vec3f topRight;
    
    public int color = ColorUtils.WHITE;
    
    public LittleSignalDisplay(LittlePremadeType type, IStructureParentCollection mainBlock) {
        super(type, mainBlock);
    }
    
    @Override
    protected void loadExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        if (nbt.contains("color"))
            color = nbt.getInt("color").orElse(0);
        else
            color = ColorUtils.WHITE;
    }
    
    @Override
    protected void saveExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        if (color != -1)
            nbt.putInt("color", color);
        else
            nbt.remove("color");
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public void renderTick(PoseStack pose, SubmitNodeCollector collector, BlockPos pos, int light, float partialTickTime) {
        super.renderTick(pose, collector, pos, light, partialTickTime);
        
        InternalSignalOutput output = getOutput(0);
        SignalState state = output.getState();
        int size = (int) Math.sqrt(output.getBandwidth());
        int on = color;
        int off = color & 0xFF000000;
        
        AlignedBox box = frame.getBox().getBox(frame.getGrid());
        BoxFace face = BoxFace.get(facing);
        if (facing.positive)
            box.setMax(facing.axis, box.getMin(facing.axis) + 0.005F);
        else
            box.setMin(facing.axis, box.getMax(facing.axis) - 0.005F);
        Axis uAxis = face.getTexUAxis();
        Axis vAxis = face.getTexVAxis();
        boolean flipU = topRight.get(uAxis) > 0;
        boolean flipV = topRight.get(vAxis) > 0;
        float uMin = box.getMin(uAxis);
        float uSize = (box.getMax(uAxis) - uMin) / size;
        float vMin = box.getMin(vAxis);
        float vSize = (box.getMax(vAxis) - vMin) / size;
        float depth = facing.positive ? box.getMax(facing.axis) : box.getMin(facing.axis);
        
        // Screens glow, one untextured quad per pixel (at most 4x4)
        collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, consumer) -> {
            Vec3f vec = new Vec3f();
            vec.set(facing.axis, depth);
            for (int y = 0; y < size; y++)
                for (int x = 0; x < size; x++) {
                    int pixel = state.is(y * size + x) ? on : off;
                    int u = flipU ? size - 1 - x : x;
                    int v = flipV ? size - 1 - y : y;
                    for (BoxCorner corner : face.corners) {
                        vec.set(uAxis, uMin + (corner.isFacingPositive(uAxis) ? u + 1 : u) * uSize);
                        vec.set(vAxis, vMin + (corner.isFacingPositive(vAxis) ? v + 1 : v) * vSize);
                        consumer.addVertex(last, vec.x, vec.y, vec.z).setColor(pixel);
                    }
                }
        });
    }
    
    @Override
    public boolean hasStructureColor() {
        return true;
    }
    
    @Override
    public int getStructureColor() {
        return color;
    }
    
    @Override
    public int getDefaultColor() {
        return ColorUtils.WHITE;
    }
    
    @Override
    public void paint(int color) {
        this.color = color;
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public double getMaxRenderDistance() {
        return RENDER_DISTANCE;
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public AABB getRenderBoundingBox() {
        return frame.getBox().getBB(frame.getGrid());
    }
    
    @Override
    @Environment(EnvType.CLIENT)
    public void getRenderingBoxes(BlockPos pos, List<LittleRenderBox> cubes) {
        if (ColorUtils.isInvisible(color))
            return;
        
        int color = this.color == ColorUtils.WHITE ? LittleSignalCableBase.DEFAULT_CABLE_COLOR : this.color;
        
        try {
            SurroundingBox box = getSurroundingBox();
            LittleVec min = box.getMinPosOffset();
            LittleVec max = box.getSize();
            max.add(min);
            LittleBox overallBox = new LittleBox(min, max);
            BlockPos difference = pos.subtract(box.getMinPos());
            overallBox.sub(box.getGrid().toGrid(difference.getX()), box.getGrid().toGrid(difference.getY()), box.getGrid().toGrid(difference.getZ()));
            
            LittleRenderBox block = new LittleRenderBox(box.getGrid(), overallBox, LittleTilesRegistry.CLEAN.value().defaultBlockState()).setColor(color);
            block.allowOverlap = true;
            cubes.add(block);
        } catch (CorruptedConnectionException | NotYetConnectedException e) {}
    }
    
}
