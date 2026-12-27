package lttest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.common.action.exception.AreaProtected;
import team.creative.littletiles.common.action.source.LittleActionSource;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.placement.Placement;
import team.creative.littletiles.common.placement.PlacementPreview;
import team.creative.littletiles.common.placement.mode.PlacementMode;

/** Hooks which NeoForge fired as events or block extensions and which have to be wired by hand on Fabric. */
public class EventsTest implements FabricClientGameTest {
    
    @Override
    public void runTest(ClientGameTestContext c) {
        TilesTest t = new TilesTest();
        int y = TilesTest.Y;
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            TestServerContext s = w.getServer();
            s.runCommand("gamemode creative @a");
            s.runCommand("tp @a 0.5 " + (y + 1) + " -3.5 0 15");
            c.waitTicks(20);
            w.getConnection().waitForChunksRender();
            
            t.step("protection mods can refuse placing", () -> s.runOnServer(m -> {
                boolean[] deny = { true };
                UseBlockCallback.EVENT.register((player, level, hand, hit) -> deny[0] ? InteractionResult.FAIL : InteractionResult.PASS);
                BlockPos pos = new BlockPos(8, y, 0);
                var source = (LittleActionSource) m.getPlayerList().getPlayers().get(0);
                var preview = PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(pos, TilesTest.shapes()));
                try {
                    new Placement(source, preview).place();
                    TilesTest.check(false, "placed in a protected area");
                } catch (AreaProtected e) {} finally {
                    deny[0] = false;
                }
                TilesTest.check(!(m.overworld().getBlockEntity(pos) instanceof BETiles), "tiles in protected area");
                TilesTest.check(new Placement(source, preview).place() != null && m.overworld().getBlockEntity(pos) instanceof BETiles, "could not place without protection");
            }));
            
            t.step("redstone wire connects to the front of the signal converter only", () -> s.runOnServer(m -> {
                var state = LittleTilesRegistry.SIGNAL_CONVERTER.value().defaultBlockState();
                var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                TilesTest.check(state.shouldRedstoneWireConnectTo(m.overworld(), BlockPos.ZERO, facing), "front");
                TilesTest.check(!state.shouldRedstoneWireConnectTo(m.overworld(), BlockPos.ZERO, facing.getOpposite()), "back");
            }));
            
            t.step("chunk unload reaches tiles", () -> {
                BlockPos pos = new BlockPos(3000, y, 3000); // Far from the world spawn, whose chunks may stay loaded
                String there = "tp @a 3000.5 " + (y + 3) + " 2997.5 0 30", back = "tp @a 0.5 " + (y + 3) + " 0.5 0 30";
                s.runCommand(there);
                c.waitTicks(40);
                w.getConnection().waitForChunksRender();
                s.runOnServer(m -> TilesTest.place(m.overworld(), pos, TilesTest.shapes()));
                c.waitTicks(10);
                BETiles server = s.computeOnServer(m -> (BETiles) m.overworld().getBlockEntity(pos));
                BETiles client = c.computeOnClient(m -> (BETiles) m.level.getBlockEntity(pos));
                int tiles = server.tilesCount();
                s.runCommand(back);
                c.waitTicks(100);
                // The lockstep test server never has spare time for unloading, saving with flush processes the queue
                s.runOnServer(m -> m.saveEverything(true, true, true));
                for (int i = 0; i < 100 && !(server.unloaded() && client.unloaded()); i++)
                    c.waitTicks(10);
                TilesTest.check(server.unloaded() && client.unloaded(), "not told about the unload, server=" + server.unloaded() + " client=" + client.unloaded());
                s.runCommand(there);
                c.waitTicks(40);
                w.getConnection().waitForChunksRender();
                c.takeScreenshot("events-loaded-again");
                int a = s.computeOnServer(m -> ((BETiles) m.overworld().getBlockEntity(pos)).tilesCount());
                int b = c.computeOnClient(m -> ((BETiles) m.level.getBlockEntity(pos)).tilesCount());
                TilesTest.check(a == tiles && b == tiles, "tiles before " + tiles + " server " + a + " client " + b);
            });
        }
        System.out.println("LTTEST events done, failures: " + t.fails);
    }
}
