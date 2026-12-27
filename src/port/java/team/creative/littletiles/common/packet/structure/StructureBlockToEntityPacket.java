package team.creative.littletiles.common.packet.structure;

import java.util.UUID;

import net.minecraft.world.entity.player.Player;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;
import team.creative.littletiles.common.math.location.StructureLocation;
import team.creative.littletiles.common.structure.LittleStructure;

/** Used to move the vertex data of the blocks to the animation. Obsolete, because the animation bakes its own meshes once it is drawn for the first time. */
public class StructureBlockToEntityPacket extends StructurePacket {
    
    public UUID uuid;
    
    public StructureBlockToEntityPacket() {}
    
    public StructureBlockToEntityPacket(StructureLocation location, LittleAnimationEntity entity) {
        super(location);
        this.uuid = entity.getUUID();
    }
    
    @Override
    public void execute(Player player, LittleStructure structure) {}
    
}
