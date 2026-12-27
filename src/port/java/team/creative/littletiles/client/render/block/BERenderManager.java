package team.creative.littletiles.client.render.block;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import team.creative.creativecore.client.render.face.RenderBoxFace;
import team.creative.creativecore.client.render.face.RenderBoxFaceSpecial;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.face.LittleFace;
import team.creative.littletiles.common.math.face.LittleFaceState;
import team.creative.littletiles.common.math.face.LittleServerFace;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.attribute.LittleStructureAttribute;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;

/** Client side of a tiles block entity. Only used on the main thread, meshing threads work with the list returned by {@link #getRenderData()}. */
@Environment(EnvType.CLIENT)
public class BERenderManager {
    
    private BETiles be;
    
    private double cachedRenderDistance = 0;
    private AABB cachedRenderBoundingBox = null;
    
    /** never modified once it has been handed out */
    private List<LittleRenderBox> boxes = null;
    /** replaced with every change, tells neighbours that the tiles are not the same anymore */
    private Object version = new Object();
    /** the block state or tiles version of each neighbour at the time the faces have been calculated */
    private final Object[] neighbours = new Object[Facing.VALUES.length];
    
    public BERenderManager(BETiles be) {
        this.be = be;
    }
    
    public void setBe(BETiles be) {
        this.be = be;
    }
    
    public void tilesChanged() {
        version = new Object();
        boxes = null;
        cachedRenderBoundingBox = null;
        cachedRenderDistance = 0;
        markSectionDirty();
    }
    
    public void onNeighbourChanged() {
        boxes = null;
        markSectionDirty();
    }
    
    private void markSectionDirty() {
        if (be.getLevel() != null)
            be.getLevel().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 3);
    }
    
    public void markRenderBoundingBoxDirty() {
        cachedRenderBoundingBox = null;
    }
    
    public void chunkUnload() {
        boxes = null;
        cachedRenderBoundingBox = null;
    }
    
    public double getMaxRenderDistance() {
        if (cachedRenderDistance == 0) {
            double renderDistance = 64;
            for (LittleStructure structure : be.rendering())
                renderDistance = Math.max(renderDistance, structure.getMaxRenderDistance());
            cachedRenderDistance = renderDistance;
        }
        return cachedRenderDistance;
    }
    
    public AABB getRenderBoundingBox() {
        if (cachedRenderBoundingBox == null) {
            for (LittleStructure structure : be.rendering()) {
                AABB box = structure.getRenderBoundingBox();
                if (box == null)
                    continue;
                box = box.move(be.getBlockPos());
                cachedRenderBoundingBox = cachedRenderBoundingBox == null ? box : cachedRenderBoundingBox.minmax(box);
            }
            if (cachedRenderBoundingBox == null)
                cachedRenderBoundingBox = new AABB(be.getBlockPos());
        }
        return cachedRenderBoundingBox;
    }
    
    /** shortcut: the boxes of a block are calculated on the main thread, move it to the meshing threads if loading areas with very detailed blocks stutters */
    public List<LittleRenderBox> getRenderData() {
        // A section is always rebuilt if a block next to it changes, therefore this is the only place which has to look for changed neighbours
        for (Facing facing : Facing.VALUES) {
            Object neighbour = getNeighbour(facing);
            Object previous = neighbours[facing.ordinal()];
            neighbours[facing.ordinal()] = neighbour;
            if (previous != null && previous != neighbour) {
                be.updateNeighbour(facing);
                boxes = null;
            }
        }
        
        if (boxes != null)
            return boxes;
        
        List<LittleRenderBox> result = new ArrayList<>();
        if (collectBoxes(result))
            boxes = result;
        return result;
    }
    
    private Object getNeighbour(Facing facing) {
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos().relative(facing.toVanilla());
        if (level.getBlockEntity(pos) instanceof BETiles neighbour && neighbour.render != null)
            return neighbour.render.version;
        return level.getBlockState(pos);
    }
    
    /** @return false if a structure is not loaded completely, the result must not be cached then */
    private boolean collectBoxes(List<LittleRenderBox> boxes) {
        boolean complete = true;
        LittleServerFace serverFace = new LittleServerFace(be);
        for (IParentCollection parent : be.groups()) {
            for (LittleTile tile : parent) {
                if (ColorUtils.isInvisible(tile.color))
                    continue;
                
                for (LittleBox box : tile) {
                    box.hasOrCreateFaceState(parent, tile, serverFace);
                    
                    LittleRenderBox cube = parent.getRenderingBox(tile, box, null);
                    if (cube == null)
                        continue;
                    
                    for (Facing facing : Facing.VALUES)
                        cube.setFace(facing, calculateFace(facing, box.getFaceState(facing), tile, box));
                    boxes.add(cube);
                }
            }
            
            if (LittleStructureAttribute.extraRendering(parent.getAttribute()))
                try {
                    LittleStructure structure = parent.getStructure();
                    structure.checkConnections();
                    structure.getRenderingBoxes(be.getBlockPos(), boxes);
                } catch (NotYetConnectedException e) {
                    complete = false;
                } catch (CorruptedConnectionException e) {}
        }
        return complete;
    }
    
    private RenderBoxFace calculateFace(Facing facing, LittleFaceState state, LittleTile tile, LittleBox box) {
        if (state.coveredFully())
            return RenderBoxFace.NOT_RENDER;
        
        if (!tile.isTranslucent() || !state.partially())
            return RenderBoxFace.RENDER;
        
        // Translucent faces must not overlap, so only the part which is not covered will be rendered
        LittleFace face = box.generateFace(be.getGrid(), facing);
        if (face == null)
            return RenderBoxFace.NOT_RENDER;
        BETiles toCheck = be;
        if (state.outside()) {
            toCheck = getNeighbourTiles(facing);
            face.move(facing);
        }
        if (toCheck != null && toCheck.shouldFaceBeRendered(face, tile))
            return new RenderBoxFaceSpecial(face.generateFans(), (float) face.grid.pixelLength);
        return RenderBoxFace.NOT_RENDER;
    }
    
    @Nullable
    private BETiles getNeighbourTiles(Facing facing) {
        return LittleServerFace.checkforBE(be.getLevel(), facing.toVanilla(), be.getBlockPos());
    }
    
}
