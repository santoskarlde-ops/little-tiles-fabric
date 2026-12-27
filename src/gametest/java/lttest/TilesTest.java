package lttest;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.element.LittleElement;
import team.creative.littletiles.common.block.little.tile.group.*;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.placement.*;
import team.creative.littletiles.common.placement.mode.PlacementMode;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.type.animation.LittleDoor;

/** End to end check in a throwaway world. Every step logs LTTEST ok/FAIL and carries on, so one run shows all failures. */
public class TilesTest implements FabricClientGameTest {
    static final int Y = -60;
    int fails = 0;
    interface Step { void run() throws Throwable; }
    void step(String name, Step s) {
        try { s.run(); System.out.println("LTTEST ok   " + name); }
        catch (Throwable t) { fails++; System.out.println("LTTEST FAIL " + name + ": " + t); t.printStackTrace(System.out); }
    }
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }

    static LittleGroup shapes() {
        LittleGrid g = LittleGrid.get(16);
        LittleGroup o = new LittleGroup();
        o.add(g, el(Blocks.STONE, -1), new LittleBox(0, 0, 0, 16, 4, 16));
        o.add(g, el(Blocks.OAK_PLANKS, -1), new LittleBox(0, 4, 0, 4, 16, 4));
        o.add(g, el(Blocks.CONCRETE.white(), 0xFFFF2020), new LittleBox(6, 4, 0, 10, 10, 4));
        o.add(g, el(Blocks.GLASS, -1), new LittleBox(12, 4, 0, 16, 16, 4));
        o.add(g, el(Blocks.GRASS_BLOCK, -1), new LittleBox(0, 4, 10, 6, 8, 16));
        o.add(g, el(Blocks.GLOWSTONE, -1), new LittleBox(10, 4, 10, 16, 8, 16));
        return o;
    }
    static LittleElement el(Block b, int c) { return new LittleElement(b.defaultBlockState(), c); }
    static void place(ServerLevel l, BlockPos p, LittleGroup g) throws Exception {
        check(new Placement(null, l, PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(p, g))).place() != null, "placement returned null");
    }
    static List<ItemStack> examples() {
        List<ItemStack> l = new ArrayList<>();
        ItemMultiTiles.collectExamples((s, v) -> l.add(s));
        return l;
    }
    static LittleGroup example(String id) {
        for (ItemStack s : examples()) { LittleGroup g = ((ItemMultiTiles) s.getItem()).getTiles(s); if (g.hasStructure() && id.equals(g.getStructureTag().getStringOr("id", ""))) return g; }
        throw new AssertionError("no example with structure " + id + " in " + examples().size() + " examples");
    }
    static List<LittleDoor> doors(ServerLevel l) {
        List<LittleDoor> r = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-8, Y, -8, 12, Y + 6, 16))
            if (l.getBlockEntity(p) instanceof BETiles be) for (LittleStructure s : be.loadedStructures()) if (s instanceof LittleDoor d && !r.contains(d)) r.add(d);
        return r;
    }
    static int count(net.minecraft.world.level.Level l) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(-8, Y, -8, 12, Y + 6, 16)) if (l.getBlockEntity(p) instanceof BETiles be) n += be.tilesCount();
        return n;
    }

    public void runTest(ClientGameTestContext c) {
        int[] before = new int[1];
        TestWorldSaveHolder save = new TestWorldSaveHolder();
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            save.s = w.getWorldSave();
            TestServerContext s = w.getServer();
            s.runCommand("time set noon"); s.runCommand("gamemode creative @a"); s.runCommand("tp @a 0.5 " + (Y + 1) + " -3.5 0 15");
            step("items registered", () -> { long n = BuiltInRegistries.ITEM.keySet().stream().filter(i -> i.getNamespace().equals("littletiles")).count(); System.out.println("LTTEST items=" + n); check(n >= 18, "only " + n); });
            step("place shapes", () -> s.runOnServer(m -> place(m.overworld(), new BlockPos(0, Y, 0), shapes())));
            step("place examples", () -> s.runOnServer(m -> { int x = -6; for (ItemStack e : examples()) { place(m.overworld(), new BlockPos(x, Y, 5), ((ItemMultiTiles) e.getItem()).getTiles(e)); x += 3; } }));
            c.waitTicks(20); w.getConnection().waitForChunksRender();
            c.takeScreenshot("10-shapes");
            step("tiles block motion", () -> s.runOnServer(m -> check(m.overworld().getBlockState(new BlockPos(0, Y, 0)).is(net.minecraft.tags.BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP), "not in heightmap tag")));
            step("sized tnt has owner", () -> s.runOnServer(m -> { var p = m.getPlayerList().getPlayers().get(0); var tnt = new team.creative.littletiles.common.entity.PrimedSizedTnt(m.overworld(), 0, 0, 0, p, LittleGrid.get(16), new team.creative.littletiles.common.math.vec.LittleVec(4, 4, 4)); check(tnt.getOwner() == p, "owner " + tnt.getOwner()); }));
            step("client has same tiles", () -> { int a = s.computeOnServer(m -> count(m.overworld())), b = c.computeOnClient(m -> count(m.level)); System.out.println("LTTEST tiles server=" + a + " client=" + b); check(a > 5 && a == b, a + " vs " + b); before[0] = a; });
            s.runCommand("tp @a 0.5 " + (Y + 3) + " 0.5 0 30"); c.waitTicks(10); w.getConnection().waitForChunksRender(); c.takeScreenshot("11-examples");
            step("toggle doors", () -> { int n = s.computeOnServer(m -> { var d = doors(m.overworld()); d.forEach(LittleDoor::toggleState); return d.size(); }); System.out.println("LTTEST doors=" + n); check(n > 0, "no door"); });
            c.waitTicks(6); c.takeScreenshot("12-door-moving");
            c.waitTicks(80); c.takeScreenshot("13-door-open");
            step("tiles after door", () -> { int a = s.computeOnServer(m -> count(m.overworld())), b = c.computeOnClient(m -> count(m.level)); System.out.println("LTTEST after door server=" + a + " client=" + b); before[0] = a; check(a == b, a + " vs " + b); });
            step("hotbar items", () -> { String[] ids = {"hammer", "blueprint", "saw", "wrench", "chisel", "paint_brush", "glove", "bag", "bottle_cyan"}; for (int i = 0; i < 9; i++) s.runCommand("item replace entity @a hotbar." + i + " with littletiles:" + ids[i]); });
            c.waitTicks(5); c.takeScreenshot("14-hotbar");
            step("creative inventory", () -> { c.getInput().pressKey(o -> o.keyInventory); c.waitTicks(10); c.takeScreenshot("15-inventory"); c.setScreen(() -> null); });
            step("place through the item", () -> {
                s.runCommand("tp @a -4.5 " + (Y + 1) + " -6.14 180 50");
                s.runOnServer(m -> { var p = m.getPlayerList().getPlayers().get(0); p.getInventory().setItem(0, ItemMultiTiles.of(el(Blocks.GOLD_BLOCK, -1), LittleGrid.get(16), new LittleBox(0, 0, 0, 8, 8, 8))); p.inventoryMenu.broadcastChanges(); });
                c.getInput().pressKey(o -> o.keyHotbarSlots[0]); c.waitTicks(10); c.takeScreenshot("16-preview");
                int a = s.computeOnServer(m -> { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-12, Y, -16, 4, Y + 3, -5)) if (m.overworld().getBlockEntity(p) instanceof BETiles) n++; return n; });
                c.getInput().pressKey(o -> o.keyUse); c.waitTicks(10); c.takeScreenshot("17-placed");
                int b = s.computeOnServer(m -> { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-12, Y, -16, 4, Y + 3, -5)) if (m.overworld().getBlockEntity(p) instanceof BETiles) n++; return n; });
                check(b == a + 1, "tile blocks before " + a + " after " + b);
            });
            step("break it", () -> {
                c.getInput().pressKey(o -> o.keyHotbarSlots[8]); c.waitTicks(3); c.getInput().pressKey(o -> o.keyAttack); c.waitTicks(10); c.takeScreenshot("18-broken");
                int b = s.computeOnServer(m -> { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-12, Y, -16, 4, Y + 3, -5)) if (m.overworld().getBlockEntity(p) instanceof BETiles) n++; return n; });
                check(b == 0, b + " tile blocks left");
            });
            new ToolsTest(c, s, this).run();
            ToolGuiTest.run(this, c, s);
            step("lt-optimize", () -> s.runCommand("lt-optimize"));
            step("count before save", () -> before[0] = s.computeOnServer(m -> count(m.overworld())));
            c.waitTicks(5);
            // leave a GUI open while the world closes, this used to crash the client
            step("disconnect with gui open", () -> ToolGuiTest.open(c, s, "littletiles:chisel"));
        }
        try (TestSingleplayerContext w = save.s.open()) {
            c.waitTicks(40); w.getConnection().waitForChunksRender();
            step("tiles survive reload", () -> { int a = w.getServer().computeOnServer(m -> count(m.overworld())); System.out.println("LTTEST reload before=" + before[0] + " after=" + a); check(a == before[0] && a > 0, before[0] + " vs " + a); });
            c.takeScreenshot("30-reloaded");
        }
        System.out.println("LTTEST done, failures: " + fails);
    }
    static class TestWorldSaveHolder { net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave s; }
}
