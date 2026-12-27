package lttest;

import java.util.Map;
import java.util.TreeMap;

import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.signal.SignalState;
import team.creative.littletiles.common.structure.signal.output.SignalExternalOutputHandler;
import net.minecraft.world.phys.Vec3;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.element.LittleElement;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.math.box.LittleBox;

/** Drives the in world tools with real clicks and keys and compares the tiles on both sides. */
final class ToolsTest {
    static final int RED = 0xFFFF2020;
    static final double SNEAK_EYES = 1.27;
    static final BlockPos B = new BlockPos(-30, TilesTest.Y, -30);
    static final BlockPos W = new BlockPos(-30, TilesTest.Y, -40);

    final ClientGameTestContext c;
    final TestServerContext s;
    final TilesTest t;

    ToolsTest(ClientGameTestContext c, TestServerContext s, TilesTest t) { this.c = c; this.s = s; this.t = t; }

    /** Color to volume in 16th cubes, of one block position */
    static Map<Integer, Integer> content(Level l, BlockPos p) {
        Map<Integer, Double> v = new TreeMap<>();
        if (l.getBlockEntity(p) instanceof BETiles be)
            for (var pair : be.allTiles())
                for (LittleBox box : pair.value)
                    v.merge(pair.value.color, box.getVolume() * Math.pow(16D / be.getGrid().count, 3), Double::sum);
        Map<Integer, Integer> r = new TreeMap<>();
        v.forEach((k, x) -> r.put(k, (int) Math.round(x)));
        return r;
    }

    static int sum(Map<Integer, Integer> m) { return m.values().stream().mapToInt(Integer::intValue).sum(); }

    /** Content of the block on the server, which has to be the same on the client */
    Map<Integer, Integer> both(BlockPos p) {
        c.waitTicks(5);
        Map<Integer, Integer> a = s.computeOnServer(m -> content(m.overworld(), p));
        Map<Integer, Integer> b = c.computeOnClient(m -> content(m.level, p));
        System.out.println("LTTEST content server=" + a + " client=" + b);
        TilesTest.check(a.equals(b), "server " + a + " client " + b);
        return a;
    }

    /** Stands so that the crosshair hits the given point of the plane at the given height above the ground */
    void aim(BlockPos p, double x, double z, double height) {
        double distance = (1.62 - height) / Math.tan(Math.toRadians(50));
        s.runCommand("tp @a " + (p.getX() + x) + " " + p.getY() + " " + (p.getZ() + z + distance) + " 180 50");
        c.waitTicks(10);
    }

    /** Stands south of the target, looking north at it (the facing of /tp would be calculated from the feet) */
    void lookAt(Vec3 target, double distance) {
        double pitch = Math.toDegrees(Math.atan2(TilesTest.Y + SNEAK_EYES - target.y, distance));
        s.runCommand("tp @a " + target.x + " " + TilesTest.Y + " " + (target.z + distance) + " 180 " + pitch);
        c.waitTicks(20);
    }

    static int boxes(Level l, BlockPos p) {
        int n = 0;
        if (l.getBlockEntity(p) instanceof BETiles be)
            for (var pair : be.allTiles())
                for (LittleBox box : pair.value)
                    n++;
        return n;
    }

    void hold(String item) {
        s.runCommand("item replace entity @a hotbar.0 with littletiles:" + item);
        c.getInput().pressKey(o -> o.keyHotbarSlots[8]);
        c.waitTicks(3);
        c.getInput().pressKey(o -> o.keyHotbarSlots[0]);
        c.waitTicks(5);
    }

    void use() { c.getInput().pressKey(o -> o.keyUse); c.waitTicks(8); }
    void attack() { c.getInput().pressKey(o -> o.keyAttack); c.waitTicks(8); }

    void history(net.minecraft.client.KeyMapping key) {
        c.getInput().holdControl();
        c.waitTicks(2);
        c.getInput().pressKey(key);
        c.waitTicks(3);
        c.getInput().releaseControl();
        c.waitTicks(8);
    }

    void run() {
        Map<Integer, Integer> none = Map.of();
        Map<Integer, Integer>[] state = new Map[3];
        s.runCommand("item replace entity @a hotbar.8 with air");
        t.step("chisel place", () -> {
            hold("chisel");
            aim(B, 0.3, 0.3, 0);
            use();
            TilesTest.check(both(B).equals(none), "placed with the first point already");
            aim(B, 0.7, 0.7, 0);
            c.takeScreenshot("40-chisel-preview");
            use();
            state[0] = both(B);
            c.takeScreenshot("41-chisel-placed");
            TilesTest.check(sum(state[0]) == 64, "expected 8x1x8, got " + state[0]);
        });
        t.step("hammer remove", () -> {
            hold("hammer");
            aim(B, 0.35, 0.35, 1 / 16D);
            attack();
            aim(B, 0.45, 0.45, 1 / 16D);
            c.takeScreenshot("42-hammer-preview");
            attack();
            state[1] = both(B);
            c.takeScreenshot("43-hammered");
            TilesTest.check(sum(state[1]) == 64 - 9, "expected 3x1x3 to be gone, got " + state[1]);
        });
        t.step("paint brush", () -> {
            hold("paint_brush");
            s.runOnServer(m -> { var p = m.getPlayerList().getPlayers().get(0); p.getMainHandItem().set(LittleTilesRegistry.COLOR.value(), RED); p.inventoryMenu.broadcastChanges(); });
            aim(B, 0.65, 0.65, 1 / 16D);
            attack();
            state[2] = both(B);
            c.takeScreenshot("44-painted");
            // the tile shape colors only the box looked at, a tile can consist of several
            TilesTest.check(sum(state[2]) == 55 && state[2].getOrDefault(RED, 0) > 0, "nothing painted: " + state[2]);
        });
        t.step("undo paint, hammer, chisel", () -> {
            history(LittleTilesClient.KEY_UNDO);
            TilesTest.check(both(B).equals(state[1]), "paint not undone");
            history(LittleTilesClient.KEY_UNDO);
            TilesTest.check(both(B).equals(state[0]), "hammer not undone");
            history(LittleTilesClient.KEY_UNDO);
            TilesTest.check(both(B).equals(none), "chisel not undone");
        });
        t.step("redo chisel, hammer, paint", () -> {
            for (int i = 0; i < 3; i++) {
                history(LittleTilesClient.KEY_REDO);
                TilesTest.check(both(B).equals(state[i]), "redo " + i + " expected " + state[i]);
            }
        });
        t.step("saw does nothing", () -> {
            hold("saw");
            aim(B, 0.65, 0.65, 1 / 16D);
            attack();
            use();
            TilesTest.check(both(B).equals(state[2]), "saw changed the tiles");
        });
        t.step("wrench combines tiles", () -> {
            s.runOnServer(m -> {
                LittleGroup group = new LittleGroup();
                group.add(LittleGrid.get(16), TilesTest.el(Blocks.STONE, -1), new LittleBox(0, 0, 0, 16, 8, 16));
                TilesTest.place(m.overworld(), W, group);
                // added directly, placing would already combine it with the lower half
                ((BETiles) m.overworld().getBlockEntity(W)).updateTiles(x -> x.noneStructureTiles().add(new LittleTile(TilesTest.el(Blocks.STONE, -1), new LittleBox(0, x.noneStructureTiles().getGrid().count / 2, 0, x.noneStructureTiles().getGrid().count, x.noneStructureTiles().getGrid().count,
                        x.noneStructureTiles().getGrid().count))));
            });
            hold("wrench");
            lookAt(new Vec3(W.getX() + 0.5, W.getY() + 0.75, W.getZ() + 0.5), 2);
            System.out.println("LTTEST before wrench " + s.computeOnServer(m -> m.overworld().getBlockState(W) + " " + content(m.overworld(), W) + " boxes=" + boxes(m.overworld(), W)));
            use();
            TilesTest.check(s.computeOnServer(m -> content(m.overworld(), W).equals(Map.of(-1, 4096)) && boxes(m.overworld(), W) == 2), "used without sneaking");
            sneakUse();
            c.takeScreenshot("45-wrench");
            TilesTest.check(s.computeOnServer(m -> m.overworld().getBlockState(W).is(Blocks.STONE)), "server block is not stone");
            TilesTest.check(c.computeOnClient(m -> m.level.getBlockState(W).is(Blocks.STONE)), "client block is not stone");
        });
        t.step("wrench on structure", () -> {
            BlockPos p = new BlockPos(-30, TilesTest.Y, -50);
            s.runOnServer(m -> TilesTest.place(m.overworld(), p, ((ItemMultiTiles) TilesTest.examples().get(0).getItem()).getTiles(TilesTest.examples().get(0))));
            hold("wrench");
            Vec3 target = s.computeOnServer(m -> {
                BETiles be = (BETiles) m.overworld().getBlockEntity(p);
                for (var pair : be.allTiles())
                    if (pair.key.isStructure())
                        for (LittleBox box : pair.value)
                            return box.getBB(be.getGrid()).move(p).getCenter();
                throw new AssertionError("no structure tile");
            });
            lookAt(target, 1.5);
            c.takeScreenshot("46-wrench-structure");
            sneakUse();
            c.takeScreenshot("47-wrench-signal");
            boolean open = c.computeOnClient(m -> m.gui.screen() != null);
            // closes the menu on the server too, otherwise no other gui can be opened afterwards
            c.runOnClient(m -> m.player.closeContainer());
            c.setScreen(() -> null);
            c.waitTicks(5);
            TilesTest.check(open, "no signal screen");
        });
        // the lever of the structure above, saved while its signal is still on the way, loaded like a chunk does it
        t.step("structure with pending signal loads", () -> s.runOnServer(m -> {
            BlockPos p = new BlockPos(-30, TilesTest.Y, -50);
            BETiles be = (BETiles) m.overworld().getBlockEntity(p);
            SignalExternalOutputHandler output = null;
            for (LittleStructure structure : be.loadedStructures())
                if (structure.getExternalOutput(0) != null)
                    output = structure.getExternalOutput(0);
            TilesTest.check(output != null, "no external output");
            LittleTiles.TICKERS.schedule(output.handler, SignalState.create(output.getBandwidth()), 1000);
            var tag = be.saveWithFullMetadata(m.registryAccess());
            TilesTest.check(tag.toString().contains("tickets"), "no ticket saved");
            TilesTest.check(BlockEntity.loadStatic(p, be.getBlockState(), tag, m.registryAccess()) != null, "block entity failed to load");
        }));
    }

    void sneakUse() {
        c.getInput().holdKey(o -> o.keyShift);
        c.waitTicks(5);
        use();
        c.getInput().releaseKey(o -> o.keyShift);
        c.waitTicks(10);
    }
}
