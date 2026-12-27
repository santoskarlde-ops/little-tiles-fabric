package lttest;

import java.util.*;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.action.LittleActionPlace;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.packet.update.BlocksUpdate;
import team.creative.littletiles.common.placement.PlacementPreview;
import team.creative.littletiles.common.placement.mode.PlacementMode;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.type.animation.LittleDoor;
import team.creative.littletiles.common.structure.type.animation.LittleStateStructure;

/** Dedicated server: join, place, door, large packets, sync, rejoin, restart. The server runs in the client JVM, so this does
 * NOT catch client-only classloading; boot a real server for that (runServer). */
public class DedicatedServerTest implements FabricClientGameTest {
    static final int Y = TilesTest.Y;
    int fails;
    void step(String name, TilesTest.Step s) {
        try { s.run(); System.out.println("LTTEST ok   server: " + name); }
        catch (Throwable t) { fails++; System.out.println("LTTEST FAIL server: " + name + ": " + t); t.printStackTrace(System.out); }
    }

    /** Everything that has to match between the two sides: tiles in blocks plus door entities with their state. */
    static List<String> snapshot(Level level, Iterable<Entity> entities) {
        List<String> r = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-12, Y, -16, 12, Y + 6, 16))
            if (level.getBlockEntity(p) instanceof BETiles be)
                for (var pair : be.allTiles()) {
                    String parent = "";
                    if (pair.key.isStructure())
                        parent = describe(((IStructureParentCollection) pair.key));
                    for (LittleBox box : pair.value)
                        r.add(p.toShortString() + " g" + be.getGrid().count + " " + parent + pair.value.getState() + " " + pair.value.color + " " + box);
                }
        for (Entity e : entities)
            if (e instanceof LittleAnimationEntity a) {
                LittleStructure s = a.getStructureOrNull();
                r.add("entity " + (s == null ? "no structure" : s.getClass().getSimpleName() + " " + state(s)));
            }
        Collections.sort(r);
        return r;
    }
    static String describe(IStructureParentCollection parent) {
        try { LittleStructure s = parent.getStructure(); return s.getClass().getSimpleName() + " " + state(s) + " "; }
        catch (Exception e) { return "BROKEN " + e.getClass().getSimpleName() + " "; }
    }
    static String state(LittleStructure s) { return s instanceof LittleStateStructure<?> d ? "state=" + d.currentIndex() : ""; }

    static List<String> server(TestServerContext s) { return s.computeOnServer(m -> snapshot(m.overworld(), m.overworld().getAllEntities())); }
    static List<String> client(ClientGameTestContext c) { return c.computeOnClient(m -> snapshot(m.level, m.level.entitiesForRendering())); }

    static List<String> diff(List<String> a, List<String> b) {
        List<String> r = new ArrayList<>(a);
        b.forEach(r::remove);
        return r.subList(0, Math.min(5, r.size()));
    }
    static void same(List<String> expected, List<String> actual, String what) {
        System.out.println("LTTEST " + what + " expected=" + expected.size() + " actual=" + actual.size() + " entities=" + actual.stream().filter(x -> x.startsWith("entity")).count());
        TilesTest.check(!expected.isEmpty(), "nothing to compare");
        TilesTest.check(expected.equals(actual), what + " missing " + diff(expected, actual) + " extra " + diff(actual, expected));
    }

    /** Point in the middle of the first door tile, searched in blocks and in animated doors. */
    static double[] doorPoint(Level level) {
        for (BlockPos p : BlockPos.betweenClosed(-12, Y, -16, 12, Y + 6, 16))
            if (level.getBlockEntity(p) instanceof BETiles be)
                for (var pair : be.allTiles())
                    if (pair.key.isStructure() && describe((IStructureParentCollection) pair.key).contains("Door"))
                        for (LittleBox b : pair.value) {
                            double g = be.getGrid().count * 2D;
                            return new double[] { p.getX() + (b.minX + b.maxX) / g, p.getY() + (b.minY + b.maxY) / g, p.getZ() + (b.minZ + b.maxZ) / g };
                        }
        throw new AssertionError("no door tile");
    }

    static final BlockPos BIG = new BlockPos(4, Y, -14);

    /** 4 blocks of boxes which cannot be merged */
    static LittleGroup checkerboard() {
        LittleGrid grid = LittleGrid.get(16);
        LittleGroup group = new LittleGroup();
        for (int x = 0; x < 64; x++)
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    if ((x + y + z) % 2 == 0)
                        group.add(grid, TilesTest.el(Blocks.STONE, -1), new LittleBox(x, y, z, x + 1, y + 1, z + 1));
        return group;
    }

    static void settle(ClientGameTestContext c, TestServerConnection con, int ticks) {
        c.waitTicks(ticks);
        con.waitForServerboundPackets();
        con.waitForClientboundPackets();
        con.waitForChunksRender();
    }

    public void runTest(ClientGameTestContext c) {
        Properties props = new Properties();
        props.setProperty("server-port", "25599");
        props.setProperty("server-ip", "127.0.0.1");
        props.setProperty("level-type", "minecraft:flat");
        props.setProperty("gamemode", "creative");
        props.setProperty("generate-structures", "false");
        List<List<String>> saved = new ArrayList<>();
        try (TestDedicatedServerContext s = c.worldBuilder().createServer(props)) {
            try (TestDedicatedServerConnection con = s.connect()) {
                s.runCommand("time set noon"); s.runCommand("gamemode creative @a"); s.runCommand("tp @a 0.5 " + (Y + 1) + " -3.5 0 15");
                settle(c, con, 20);
                step("place shapes and examples", () -> s.runOnServer(m -> {
                    TilesTest.place(m.overworld(), new BlockPos(0, Y, 0), TilesTest.shapes());
                    int x = -6;
                    for (var e : TilesTest.examples()) { TilesTest.place(m.overworld(), new BlockPos(x, Y, 5), ((ItemMultiTiles) e.getItem()).getTiles(e)); x += 3; }
                }));
                settle(c, con, 20);
                c.takeScreenshot("s10-placed");
                step("client has the server's tiles", () -> same(server(s), client(c), "sync"));

                step("right click door", () -> {
                    double[] d = s.computeOnServer(m -> doorPoint(m.overworld()));
                    s.runCommand("item replace entity @a hotbar.0 with air");
                    c.getInput().pressKey(o -> o.keyHotbarSlots[0]);
                    s.runCommand("tp @a " + d[0] + " " + Y + " " + (d[2] - 2.5) + " 0 0");
                    settle(c, con, 20); // lands on the ground, then aim from the eyes (/tp ... facing looks from the feet)
                    double eye = s.computeOnServer(m -> m.getPlayerList().getPlayers().get(0).getEyeY());
                    s.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 " + Math.toDegrees(Math.atan2(eye - d[1], 2.5)));
                    settle(c, con, 10);
                    List<String> closed = server(s);
                    c.takeScreenshot("s11-door-closed");
                    c.getInput().pressKey(o -> o.keyUse);
                    settle(c, con, 100);
                    c.takeScreenshot("s12-door-open");
                    TilesTest.check(!closed.equals(server(s)), "right click changed nothing on the server");
                });
                step("sync with open door", () -> same(server(s), client(c), "open door"));

                step("place through the item", () -> {
                    s.runCommand("tp @a -4.5 " + (Y + 1) + " -6.5 180 50");
                    s.runOnServer(m -> { var p = m.getPlayerList().getPlayers().get(0); p.getInventory().setItem(0, ItemMultiTiles.of(TilesTest.el(Blocks.GOLD_BLOCK, -1), LittleGrid.get(16), new LittleBox(0, 0, 0, 8, 8, 8))); p.inventoryMenu.broadcastChanges(); });
                    settle(c, con, 10);
                    List<String> a = server(s);
                    c.getInput().pressKey(o -> o.keyUse);
                    settle(c, con, 10);
                    c.takeScreenshot("s13-item-placed");
                    TilesTest.check(server(s).size() > a.size(), "tiles before " + a.size() + " after " + server(s).size());
                    same(server(s), client(c), "item placement");
                });
                step("break it", () -> {
                    int a = server(s).size();
                    c.getInput().pressKey(o -> o.keyHotbarSlots[8]); c.waitTicks(3); c.getInput().holdKeyFor(o -> o.keyAttack, 4);
                    settle(c, con, 10);
                    TilesTest.check(server(s).size() == a - 1, "tiles before " + a + " after " + server(s).size());
                    same(server(s), client(c), "break");
                });
                // large packets: a big build first, then packets above the 8 MiB vanilla packet limit in both directions
                step("large placement from the client", () -> {
                    int a = server(s).size();
                    c.runOnClient(m -> LittleTiles.NETWORK.sendToServer(new LittleActionPlace(LittleActionPlace.PlaceAction.ABSOLUTE,
                            PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(BIG, checkerboard())))));
                    settle(c, con, 60);
                    TilesTest.check(c.computeOnClient(m -> m.level != null), "client was disconnected");
                    System.out.println("LTTEST large tiles=" + (server(s).size() - a));
                    TilesTest.check(server(s).size() - a == 4 * 2048, "server placed " + (server(s).size() - a));
                    same(server(s), client(c), "large placement");
                });
                step("huge packet from the client", () -> {
                    int a = server(s).size();
                    c.runOnClient(m -> {
                        LittleGrid grid = LittleGrid.get(16);
                        LittleGroup huge = new LittleGroup();
                        // one bulk add: adding box by box is quadratic
                        huge.add(grid, TilesTest.el(Blocks.STONE, -1), Collections.nCopies(500_000, new LittleBox(0, 0, 0, 1, 1, 1)));
                        // the server decodes it, then rejects it because the player holds no placer item
                        LittleTiles.NETWORK.sendToServer(new LittleActionPlace(LittleActionPlace.PlaceAction.PLACER,
                                PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(BIG, huge))));
                    });
                    settle(c, con, 40);
                    TilesTest.check(c.computeOnClient(m -> m.level != null) && s.computeOnServer(m -> m.getPlayerList().getPlayerCount()) == 1, "client was disconnected");
                    TilesTest.check(server(s).size() == a, "tiles changed");
                });
                step("large update to the client", () -> {
                    // empty the client's copy so that only the update can restore it
                    c.runOnClient(m -> ((BETiles) m.level.getBlockEntity(BIG)).updateTilesSecretly(x -> x.groups().forEach(g -> g.clear())));
                    TilesTest.check(client(c).size() == server(s).size() - 2048, "client block not emptied");
                    s.runOnServer(m -> {
                        List<BlockEntity> blocks = new ArrayList<>();
                        for (int i = 0; i < 200; i++)
                            blocks.add(m.overworld().getBlockEntity(BIG.offset(i % 4, 0, 0)));
                        System.out.println("LTTEST update bytes~" + blocks.stream().mapToLong(b -> b.saveWithoutMetadata(m.registryAccess()).toString().length()).sum());
                        LittleTiles.NETWORK.sendToClient(new BlocksUpdate(m.overworld(), blocks), m.getPlayerList().getPlayers().get(0));
                    });
                    settle(c, con, 20);
                    TilesTest.check(c.computeOnClient(m -> m.level != null), "client was disconnected");
                    same(server(s), client(c), "large update");
                });
                saved.add(server(s));
            }
            c.waitTicks(20);
            try (TestDedicatedServerConnection con = s.connect()) {
                settle(c, con, 40);
                c.takeScreenshot("s20-rejoined");
                step("rejoin: server unchanged", () -> same(saved.get(0), server(s), "rejoin server"));
                step("rejoin: client has the same", () -> same(saved.get(0), client(c), "rejoin client"));
            }
            c.waitTicks(20);
        }

        // createServer() would delete the world, so start the second server on the existing one
        try (TestDedicatedServerContext s = new TestDedicatedServerContextImpl(c, DedicatedServerImplUtil.start(c, props));
                TestDedicatedServerConnection con = s.connect()) {
            settle(c, con, 60);
            c.takeScreenshot("s30-restarted");
            step("restart: server has saved tiles", () -> same(saved.get(0), server(s), "restart server"));
            step("restart: client has the same", () -> same(server(s), client(c), "restart client"));
            step("restart: door closes", () -> {
                List<String> open = server(s);
                s.runOnServer(m -> {
                    for (Entity e : m.overworld().getAllEntities()) // an open door may have stayed animated
                        if (e instanceof LittleAnimationEntity a && a.getStructureOrNull() instanceof LittleDoor d) {
                            d.toggleState();
                            return;
                        }
                    TilesTest.doors(m.overworld()).get(0).toggleState();
                });
                settle(c, con, 100);
                c.takeScreenshot("s31-toggled");
                TilesTest.check(!open.equals(server(s)), "toggle changed nothing");
                same(server(s), client(c), "after toggle");
            });
        }
        System.out.println("LTTEST server done, failures: " + fails);
        if (fails > 0)
            throw new AssertionError(fails + " dedicated server steps failed");
    }
}
