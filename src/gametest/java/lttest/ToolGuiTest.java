package lttest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.nbt.CompoundTag;
import team.creative.creativecore.common.gui.integration.ContainerIntegration;
import team.creative.littletiles.LittleTilesGuiRegistry;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.gui.tool.blueprint.GuiBlueprint;

/** Opens every tool GUI, screenshots it, closes it with the configure key and prints what got saved. */
public class ToolGuiTest {

    static void run(TilesTest t, ClientGameTestContext c, TestServerContext s) {
        String[][] guis = {{"chisel", "GuiChisel", "20-gui-chisel"}, {"blueprint", "GuiBlueprintSelection", "21-gui-blueprint"}, {"paint_brush", "GuiPaintBrush", "22-gui-brush"},
                {"hammer", "GuiHammer", "23-gui-hammer"}, {"glove", "GuiGlove", "24-gui-glove"}, {"screwdriver", "GuiScrewdriver", "25-gui-screwdriver"},
                {"bag", "GuiBag", "26-gui-bag"}, {"measure_tape", "GuiMesaurementTape", "27-gui-tape"}};
        for (String[] g : guis)
            t.step("gui " + g[0], () -> {
                if (g[0].equals("bag")) {
                    give(c, s, "littletiles:bag");
                    c.getInput().pressKey(o -> o.keyUse);
                    c.waitTicks(15);
                } else
                    open(c, s, "littletiles:" + g[0]);
                checkAndClose(c, s, g[1], g[2]);
            });
        t.step("gui blueprint with content", () -> {
            give(c, s, "littletiles:blueprint");
            s.runOnServer(m -> {
                var stack = m.getPlayerList().getPlayers().get(0).getMainHandItem();
                ((team.creative.littletiles.common.item.ItemLittleBlueprint) stack.getItem()).saveTiles(stack, TilesTest.examples().stream().map(x -> ((team.creative.littletiles.common.item.ItemMultiTiles) x.getItem()).getTiles(x)).filter(x -> x.hasStructure()).findFirst().orElseThrow());
            });
            c.waitTicks(5);
            c.getInput().pressKey(LittleTilesClient.KEY_CONFIGURE);
            c.waitTicks(30);
            subDialogs(c);
            checkAndClose(c, s, "GuiBlueprint", "28-gui-blueprint-content");
        });
        t.step("gui blueprint secondary", () -> {
            give(c, s, "littletiles:blueprint");
            c.runOnClient(m -> {
                CompoundTag nbt = new CompoundTag();
                nbt.putBoolean("second", true);
                LittleTilesGuiRegistry.OPEN_CONFIG.open(nbt, m.player);
            });
            c.waitTicks(15);
            checkAndClose(c, s, "GuiBlueprintSecondary", "29-gui-blueprint-secondary");
        });
        t.step("gui mode selector", () -> {
            s.runOnServer(m -> {
                var p = m.getPlayerList().getPlayers().get(0);
                p.getInventory().setItem(0, team.creative.littletiles.common.item.ItemMultiTiles.of(TilesTest.el(net.minecraft.world.level.block.Blocks.STONE, -1)));
                p.inventoryMenu.broadcastChanges();
            });
            c.getInput().pressKey(o -> o.keyHotbarSlots[0]);
            c.waitTicks(5);
            c.getInput().pressKey(LittleTilesClient.KEY_CONFIGURE);
            c.waitTicks(15);
            checkAndClose(c, s, "", "29b-gui-mode"); // anonymous GuiModeSelector
        });
        wrench(t, c, s);
    }

    /** opens the dialogs behind the blueprint buttons the same way the buttons do */
    static void subDialogs(ClientGameTestContext c) {
        for (String name : new String[] {"add", "move", "merge", "test"}) {
            c.runOnClient(m -> {
                var gui = (GuiBlueprint) ((ContainerIntegration) m.player.containerMenu).getTopLayer();
                var tag = new CompoundTag();
                switch (name) {
                    case "add" -> {
                        var add = gui.OPEN_ADD.open(tag);
                        add.init(gui);
                        add.select(m.player.getMainHandItem());
                    }
                    case "move" -> gui.OPEN_MOVE.open(tag).init(gui);
                    case "merge" -> gui.OPEN_MERGE.open(tag).init(gui);
                    default -> gui.OPEN_TEST.open(tag).init(gui);
                }
            });
            c.waitTicks(15);
            c.takeScreenshot("28b-blueprint-" + name);
            c.runOnClient(m -> ((ContainerIntegration) m.player.containerMenu).getTopLayer().closeThisLayer());
            c.waitTicks(5);
        }
    }

    /** the wrench has no configure GUI, right clicking a structure with it opens the signal GUI */
    static void wrench(TilesTest t, ClientGameTestContext c, TestServerContext s) {
        t.step("gui wrench signal", () -> {
            give(c, s, "littletiles:wrench");
            boolean found = c.computeOnClient(m -> {
                for (var p : net.minecraft.core.BlockPos.betweenClosed(-8, TilesTest.Y, -8, 12, TilesTest.Y + 6, 16))
                    if (m.level.getBlockEntity(p) instanceof team.creative.littletiles.common.block.entity.BETiles be)
                        for (var structure : be.loadedStructures())
                            if (structure instanceof team.creative.littletiles.common.structure.type.animation.LittleDoor) {
                                LittleTilesGuiRegistry.STRUCTURE_SIGNAL.open(m.player, structure);
                                return true;
                            }
                return false;
            });
            TilesTest.check(found, "no door to use the wrench on");
            c.waitTicks(15);
            c.takeScreenshot("29c-gui-wrench-signal");
            String layer = c.computeOnClient(m -> m.gui.screen() != null && m.player.containerMenu instanceof ContainerIntegration i ? i.getTopLayer().getClass().getSimpleName() : null);
            c.setScreen(() -> null);
            c.waitTicks(5);
            TilesTest.check("GuiDialogSignalEvents".equals(layer), "expected the signal GUI, got " + layer);
        });
    }

    static void give(ClientGameTestContext c, TestServerContext s, String id) {
        s.runCommand("item replace entity @a hotbar.0 with " + id);
        c.getInput().pressKey(o -> o.keyHotbarSlots[0]);
        c.waitTicks(5);
    }

    static void open(ClientGameTestContext c, TestServerContext s, String id) {
        give(c, s, id);
        c.getInput().pressKey(LittleTilesClient.KEY_CONFIGURE);
        c.waitTicks(15);
    }

    static void checkAndClose(ClientGameTestContext c, TestServerContext s, String expected, String shot) {
        c.takeScreenshot(shot);
        String layer = c.computeOnClient(m -> m.gui.screen() != null && m.player.containerMenu instanceof ContainerIntegration i ? i.getTopLayer().getClass().getSimpleName() : null);
        c.getInput().pressKey(LittleTilesClient.KEY_CONFIGURE);
        c.waitTicks(10);
        boolean closed = c.computeOnClient(m -> m.gui.screen() == null);
        // the blueprint with content asks to save before closing, even unedited
        boolean asked = !closed && c.computeOnClient(m -> m.player.containerMenu instanceof ContainerIntegration i && i.getTopLayer() instanceof team.creative.creativecore.common.gui.dialog.DialogGuiLayer);
        if (!closed) {
            c.takeScreenshot(shot + "-after-close");
            c.setScreen(() -> null);
            c.waitTicks(5);
        }
        System.out.println("LTTEST saved " + shot + " " + s.computeOnServer(m -> m.getPlayerList().getPlayers().get(0).getMainHandItem().getComponentsPatch().toString()));
        TilesTest.check(expected.equals(layer), "expected layer " + expected + " got " + layer);
        TilesTest.check(closed || asked, "configure key did not close the screen");
    }
}
