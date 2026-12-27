package team.creative.littletiles.client.render.block;

import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import team.creative.creativecore.common.util.type.list.Pair;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.math.box.LittleBox;

/** Effects of tile blocks. Vanilla would use the entire block, but only the tile the player is looking at matters. */
@Environment(EnvType.CLIENT)
public class BlockTileRenderProperties {
    
    public static void addDestroyEffects(ClientLevel level, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        LittleTileContext context = LittleTileContext.selectFocused(level, pos, mc.player);
        if (!context.isComplete())
            return;
        
        BlockState particleState = context.tile.getState();
        AABB bb = context.box.getBB(context.parent.getGrid());
        double sizeX = Math.min(1.0D, bb.maxX - bb.minX);
        double sizeY = Math.min(1.0D, bb.maxY - bb.minY);
        double sizeZ = Math.min(1.0D, bb.maxZ - bb.minZ);
        int countX = Math.max(2, Mth.ceil(sizeX / 0.25D));
        int countY = Math.max(2, Mth.ceil(sizeY / 0.25D));
        int countZ = Math.max(2, Mth.ceil(sizeZ / 0.25D));
        
        for (int x = 0; x < countX; ++x)
            for (int y = 0; y < countY; ++y)
                for (int z = 0; z < countZ; ++z) {
                    double relX = (x + 0.5D) / countX;
                    double relY = (y + 0.5D) / countY;
                    double relZ = (z + 0.5D) / countZ;
                    mc.particleEngine.add(new TerrainParticle(level, pos.getX() + relX * sizeX + bb.minX, pos.getY() + relY * sizeY + bb.minY, pos.getZ() + relZ * sizeZ + bb.minZ,
                            relX - 0.5D, relY - 0.5D, relZ - 0.5D, particleState, pos));
                }
    }
    
    public static void addHitEffects(ClientLevel level, BlockPos pos, Direction direction, boolean playSound) {
        Minecraft mc = Minecraft.getInstance();
        LittleTileContext context = LittleTileContext.selectFocused(level, pos, mc.player);
        if (!context.isComplete())
            return;
        
        if (playSound) {
            SoundType sound = context.tile.getSound();
            mc.getSoundManager().play(new SimpleSoundInstance(sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 8.0F, sound.getPitch() * 0.5F, SoundInstance
                    .createUnseededRandom(), pos));
        }
        
        BlockState state = context.tile.getState();
        if (state.getRenderShape() == RenderShape.INVISIBLE)
            return;
        
        RandomSource random = level.getRandom();
        AABB bb = context.box.getBB(context.parent.getGrid());
        double x = pos.getX() + random.nextDouble() * (bb.maxX - bb.minX - 0.2F) + 0.1F + bb.minX;
        double y = pos.getY() + random.nextDouble() * (bb.maxY - bb.minY - 0.2F) + 0.1F + bb.minY;
        double z = pos.getZ() + random.nextDouble() * (bb.maxZ - bb.minZ - 0.2F) + 0.1F + bb.minZ;
        switch (direction) {
            case DOWN -> y = pos.getY() + bb.minY - 0.1F;
            case UP -> y = pos.getY() + bb.maxY + 0.1F;
            case NORTH -> z = pos.getZ() + bb.minZ - 0.1F;
            case SOUTH -> z = pos.getZ() + bb.maxZ + 0.1F;
            case WEST -> x = pos.getX() + bb.minX - 0.1F;
            case EAST -> x = pos.getX() + bb.maxX + 0.1F;
        }
        mc.particleEngine.add(new TerrainParticle(level, x, y, z, 0.0D, 0.0D, 0.0D, state, pos).setPower(0.2F).scale(0.6F));
    }
    
    /** @param pos
     *            the block the camera is in */
    public static Vector3fc getFogColor(ClientLevel level, BlockPos pos, Entity entity, Vector3fc originalColor, float partialTicks) {
        BETiles be = BlockTile.loadBE(level, pos);
        if (be != null)
            for (Pair<IParentCollection, LittleTile> pair : be.allTiles())
                for (LittleBox box : pair.getValue())
                    if (box.getBB(pair.key.getGrid(), pos).intersects(entity.getBoundingBox()))
                        return new Vector3f(pair.value.getFogColor(pair.key, entity, new Vector3d(originalColor), partialTicks));
        return originalColor;
    }
    
}
