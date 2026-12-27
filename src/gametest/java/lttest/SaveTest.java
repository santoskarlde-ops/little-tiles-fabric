package lttest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.box.BoxCorner;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.box.LittleTransformableBox;

/** Closes the world (or leaves the chunk) while it is still unsaved and checks that it arrives on disk */
public class SaveTest implements FabricClientGameTest {
    static final BlockPos TILE = new BlockPos(100, TilesTest.Y, 2), STONE = new BlockPos(106, TilesTest.Y, 6);

    static String state(MinecraftServer m) {
        return m.overworld().getBlockState(TILE).getBlock().getDescriptionId() + " " + m.overworld().getBlockState(STONE).getBlock().getDescriptionId();
    }

    static LittleTransformableBox slope() {
        LittleTransformableBox box = new LittleTransformableBox(new LittleBox(0, 8, 0, 16, 16, 16), new int[1]);
        LittleTransformableBox.CornerCache cache = box.new CornerCache(false);
        Axis axis = Axis.third(Facing.DOWN.axis, Facing.NORTH.axis);
        BoxCorner corner = BoxCorner.getCornerUnsorted(axis.facing(false), Facing.DOWN, Facing.NORTH);
        cache.setAbsolute(corner, Facing.DOWN.axis, box.get(Facing.UP));
        cache.setAbsolute(corner.mirror(axis), Facing.DOWN.axis, box.get(Facing.UP));
        box.setData(cache.getData());
        return box;
    }

    /** @param leave whether the player walks away first, which unloads the chunk while the game goes on */
    void round(ClientGameTestContext c, String command, boolean leave) {
        TestWorldSave save;
        String before;
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            save = w.getWorldSave();
            TestServerContext s = w.getServer();
            s.runCommand("gamemode creative @a");
            s.runCommand("tp @a 104 " + TilesTest.Y + " 10");
            c.waitTicks(40);
            new TilesTest().step("save setup", () -> s.runOnServer(m -> {
                LittleGroup tile = new LittleGroup();
                tile.add(LittleGrid.get(16), TilesTest.el(Blocks.STONE, -1), new LittleBox(0, 0, 0, 16, 8, 16));
                tile.add(LittleGrid.get(16), TilesTest.el(Blocks.OAK_PLANKS, -1), slope());
                TilesTest.place(m.overworld(), TILE, tile);
                m.overworld().setBlockAndUpdate(STONE, Blocks.STONE.defaultBlockState());
            }));
            c.waitTicks(2);
            s.runCommand(command);
            c.waitTicks(5);
            before = s.computeOnServer(SaveTest::state);
            if (leave) {
                s.runCommand("tp @a 2000 " + TilesTest.Y + " 2000");
                c.waitTicks(200);
            }
        }
        try (TestSingleplayerContext w = save.open()) {
            w.getServer().runCommand("tp @a 101.5 " + TilesTest.Y + " 4.5 180 35");
            c.waitTicks(20);
            w.getConnection().waitForChunksRender();
            c.takeScreenshot("40-saved-" + command.replace(' ', '-') + (leave ? "-left" : ""));
            String after = w.getServer().computeOnServer(SaveTest::state);
            new TilesTest().step((leave ? "leaving the chunk" : "world closed") + " after " + command + " keeps the chunk", () -> TilesTest.check(before.equals(after), before + " -> " + after));
        }
    }

    public void runTest(ClientGameTestContext c) {
        round(c, "time set day", false);
        round(c, "lt-optimize", false);
        round(c, "lt-optimize", true);
    }
}
