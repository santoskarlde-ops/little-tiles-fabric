package lttest;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.action.LittleActionPlace;
import team.creative.littletiles.common.action.LittleActionPlace.PlaceAction;
import team.creative.littletiles.common.action.source.LittleActionSource;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.element.LittleElement;
import team.creative.littletiles.common.block.little.registry.LittleBlockRegistry;
import team.creative.littletiles.common.block.little.tile.group.*;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.ingredient.*;
import team.creative.littletiles.common.item.ItemLittleBag;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.placement.PlacementPreview;
import team.creative.littletiles.common.placement.mode.PlacementMode;

/** Survival placement has to take exactly the needed ingredients out of bags and shulker boxes. */
public class SurvivalIngredientTest implements FabricClientGameTest {
    static final int Y = -60;
    static final double E = 1.0E-6;
    int fails = 0;
    interface Step { void run() throws Throwable; }
    void step(String name, Step s) {
        try { s.run(); System.out.println("LTTEST ok   " + name); }
        catch (Throwable t) { fails++; System.out.println("LTTEST FAIL " + name + ": " + t); t.printStackTrace(System.out); }
    }
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }

    static ItemStack shulker(ItemStack... content) {
        ItemStack s = new ItemStack(Blocks.SHULKER_BOX);
        s.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(content)));
        return s;
    }
    static ItemStack bag(Block block, double blocks) {
        ItemStack s = new ItemStack(LittleTilesRegistry.BAG.value());
        ItemLittleBag item = (ItemLittleBag) s.getItem();
        LittleIngredients i = item.getInventory(s);
        i.get(BlockIngredient.class).add(IngredientUtils.getBlockIngredient(LittleBlockRegistry.get(block), blocks));
        item.setInventory(s, i, null);
        return s;
    }
    static List<ItemStack> content(ItemStack s) {
        return s.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
    }
    /** All of this block the player owns, in blocks: loose items, bags and shulker boxes */
    static double owned(Iterable<ItemStack> stacks, Block block) {
        double n = 0;
        for (ItemStack s : stacks) {
            if (s.getItem() == block.asItem()) n += s.getCount();
            else if (s.getItem() instanceof ItemLittleBag b) {
                for (BlockIngredientEntry e : b.getInventory(s).get(BlockIngredient.class))
                    if (e.getBlockStack().getItem() == block.asItem()) n += e.value;
            } else n += owned(content(s), block);
        }
        return n;
    }
    static double owned(ServerPlayer p, Block block) { return owned(p.getInventory().getNonEquipmentItems(), block); }

    static void give(ServerPlayer p, ItemStack... stacks) {
        p.getInventory().clearContent();
        for (int i = 0; i < stacks.length; i++) p.getInventory().setItem(i + 1, stacks[i]); // slot 0 (main hand) stays empty
        p.inventoryMenu.broadcastChanges();
    }
    /** Places a cube of size/16 the way the chisel does */
    static boolean place(ServerPlayer p, BlockPos pos, Block block, int size) throws Exception {
        LittleGroup g = new LittleGroup();
        g.add(LittleGrid.get(16), new LittleElement(block.defaultBlockState(), -1), new LittleBox(0, 0, 0, size, size, size));
        return new LittleActionPlace(PlaceAction.ABSOLUTE, PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(pos, g))).action((LittleActionSource) p);
    }

    public void runTest(ClientGameTestContext c) {
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            TestServerContext s = w.getServer();
            s.runCommand("gamemode survival @a"); s.runCommand("tp @a 0.5 " + Y + " -1.5 0 30");
            c.waitTicks(10);
            step("survival: from a shulker box", () -> s.runOnServer(m -> {
                ServerPlayer p = m.getPlayerList().getPlayers().get(0);
                give(p, shulker(new ItemStack(Blocks.GOLD_BLOCK, 3)));
                check(place(p, new BlockPos(0, Y, 1), Blocks.GOLD_BLOCK, 16), "not placed");
                check(owned(p, Blocks.GOLD_BLOCK) == 2, "gold left " + owned(p, Blocks.GOLD_BLOCK));
                check(content(p.getInventory().getItem(1)).size() == 1 && content(p.getInventory().getItem(1)).get(0).getCount() == 2, "shulker " + content(p.getInventory().getItem(1)));
            }));
            step("survival: from a bag", () -> s.runOnServer(m -> {
                ServerPlayer p = m.getPlayerList().getPlayers().get(0);
                give(p, bag(Blocks.IRON_BLOCK, 2));
                check(place(p, new BlockPos(2, Y, 1), Blocks.IRON_BLOCK, 16), "not placed");
                check(Math.abs(owned(p, Blocks.IRON_BLOCK) - 1) < E, "iron left " + owned(p, Blocks.IRON_BLOCK));
            }));
            step("survival: from a bag inside a shulker box", () -> s.runOnServer(m -> {
                ServerPlayer p = m.getPlayerList().getPlayers().get(0);
                give(p, shulker(bag(Blocks.LAPIS_BLOCK, 2)));
                check(place(p, new BlockPos(4, Y, 1), Blocks.LAPIS_BLOCK, 8), "not placed");
                double left = owned(p, Blocks.LAPIS_BLOCK);
                check(Math.abs(left - 1.875) < E, "lapis left " + left);
            }));
            step("survival: left over goes into the bag", () -> s.runOnServer(m -> {
                ServerPlayer p = m.getPlayerList().getPlayers().get(0);
                give(p, shulker(new ItemStack(Blocks.GOLD_BLOCK, 2)), bag(Blocks.IRON_BLOCK, 1));
                check(place(p, new BlockPos(-2, Y, 1), Blocks.GOLD_BLOCK, 8), "not placed");
                check(Math.abs(owned(p, Blocks.GOLD_BLOCK) - 1.875) < E, "gold left " + owned(p, Blocks.GOLD_BLOCK));
                check(Math.abs(owned(p, Blocks.IRON_BLOCK) - 1) < E, "iron changed " + owned(p, Blocks.IRON_BLOCK));
            }));
            step("survival: not enough takes nothing", () -> s.runOnServer(m -> {
                ServerPlayer p = m.getPlayerList().getPlayers().get(0);
                give(p, shulker(new ItemStack(Blocks.DIAMOND_BLOCK, 1)), bag(Blocks.IRON_BLOCK, 1));
                BlockPos pos = new BlockPos(-4, Y, 1);
                LittleGroup g = new LittleGroup(); // needs two diamond blocks, only one is there
                g.add(LittleGrid.get(16), new LittleElement(Blocks.DIAMOND_BLOCK.defaultBlockState(), -1), new LittleBox(0, 0, 0, 16, 32, 16));
                boolean refused = false;
                try { new LittleActionPlace(PlaceAction.ABSOLUTE, PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(pos, g))).action((LittleActionSource) p); }
                catch (NotEnoughIngredientsException e) { refused = true; }
                check(refused && !(m.overworld().getBlockEntity(pos) instanceof BETiles), "was placed");
                check(owned(p, Blocks.DIAMOND_BLOCK) == 1 && Math.abs(owned(p, Blocks.IRON_BLOCK) - 1) < E, "ingredients changed");
            }));
            step("survival: nothing dropped", () -> s.runOnServer(m -> { for (var e : m.overworld().getAllEntities()) check(!(e instanceof ItemEntity), "dropped " + e); }));
            step("key modifiers", () -> {
                check(clicks(c).equals("undo=false configure=true secondary=false"), "plain: " + clicks(c));
                c.getInput().holdShift(); c.waitTicks(1);
                String shift = clicks(c); c.getInput().releaseShift();
                check(shift.equals("undo=false configure=false secondary=true"), "shift: " + shift);
                c.getInput().holdControl(); c.waitTicks(1);
                String control = clicks(c); c.getInput().releaseControl();
                check(control.startsWith("undo=true "), "control: " + control);
            });
            step("rebound undo needs no modifier", () -> {
                rebindUndo(c, InputConstants.KEY_U);
                String rebound = c.computeOnClient(m -> {
                    KeyMapping.click(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_U));
                    return "" + LittleTilesClient.KEY_UNDO.consumeClick();
                });
                rebindUndo(c, InputConstants.KEY_Z);
                check(rebound.equals("true"), "plain U: " + rebound);
            });
            step("undo on the redo key", () -> {
                rebindUndo(c, InputConstants.KEY_Y);
                String plain = undoRedo(c);
                c.getInput().holdControl(); c.waitTicks(1);
                String control = undoRedo(c); c.getInput().releaseControl();
                rebindUndo(c, InputConstants.KEY_Z);
                check(plain.equals("true false") && control.equals("false true"), "plain " + plain + ", control " + control);
            });
        }
        System.out.println("LTTEST survival done, failures: " + fails);
    }
    static String undoRedo(ClientGameTestContext c) {
        return c.computeOnClient(m -> {
            KeyMapping.click(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_Y));
            return LittleTilesClient.KEY_UNDO.consumeClick() + " " + LittleTilesClient.KEY_REDO.consumeClick();
        });
    }
    static void rebindUndo(ClientGameTestContext c, int key) {
        c.runOnClient(m -> {
            LittleTilesClient.KEY_UNDO.setKey(InputConstants.Type.KEYBOARD.getOrCreate(key));
            KeyMapping.resetMapping();
        });
    }
    /** Presses Z and C once. Runs in one client task so the mod's tick handler cannot take the clicks first. */
    static String clicks(ClientGameTestContext c) {
        return c.computeOnClient(m -> {
            KeyMapping.click(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_Z));
            KeyMapping.click(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_C));
            return "undo=" + LittleTilesClient.KEY_UNDO.consumeClick() + " configure=" + LittleTilesClient.KEY_CONFIGURE.consumeClick() + " secondary="
                    + LittleTilesClient.KEY_CONFIGURE_SECONDARY.consumeClick();
        });
    }
}
