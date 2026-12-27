package lttest;

import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.box.BoxCorner;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.tool.ILittlePlacer;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.item.tooltip.IItemTooltip;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.box.LittleTransformableBox;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.registry.premade.LittlePremadeRegistry;
import team.creative.littletiles.common.structure.signal.SignalState;
import team.creative.littletiles.common.structure.type.animation.LittleDoor;
import team.creative.littletiles.common.structure.type.premade.LittleParticleEmitter;
import team.creative.littletiles.common.structure.type.premade.signal.LittleSignalCable;
import team.creative.littletiles.common.structure.type.premade.signal.LittleSignalDisplay;

/** Screenshots of everything the mod draws. The pictures have to be looked at, the steps only check that the scene was set up. */
public class RenderTest implements FabricClientGameTest {

    static final int Y = TilesTest.Y;

    private ClientGameTestContext c;
    private TestSingleplayerContext w;
    private TestServerContext s;
    private final TilesTest steps = new TilesTest();

    private void shot(String name) {
        c.takeScreenshot("r-" + name);
    }

    private void settle(int ticks) {
        c.waitTicks(ticks);
        w.getConnection().waitForChunksRender();
    }

    /** Puts the eyes at the first position, looking at the second one. */
    private void look(double x, double y, double z, double tx, double ty, double tz) {
        aim(x, Y + y - 1.62, z, tx, Y + ty, tz);
    }

    /** "tp ... facing" aims from the feet, this one from the eyes. */
    private void aim(double x, double feet, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - feet - 1.62, dz = tz - z;
        s.runCommand("tp @a " + x + " " + feet + " " + z + " " + Math.toDegrees(Math.atan2(-dx, dz)) + " " + -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        settle(10);
    }

    private static LittleGroup one(net.minecraft.world.level.block.Block block, int color, LittleBox box) {
        LittleGroup group = new LittleGroup();
        group.add(LittleGrid.get(16), TilesTest.el(block, color), box);
        return group;
    }

    private void place(int x, int y, int z, LittleGroup group) throws Exception {
        s.runOnServer(m -> TilesTest.place(m.overworld(), new BlockPos(x, Y + y, z), group));
    }

    /** A box whose corners matching the given sides are moved down (or along x) by some pixels */
    private static LittleTransformableBox tilted(LittleBox box, boolean south, boolean east, int axis, int offset) {
        int indicator = 0;
        int[] data = new int[1 + 4];
        int active = 0;
        for (int i = 0; i < BoxCorner.values().length; i++) {
            BoxCorner corner = BoxCorner.values()[i];
            if (!corner.isFacingPositive(Axis.Y) || (south && !corner.isFacingPositive(Axis.Z)) || (east && !corner.isFacingPositive(Axis.X)))
                continue;
            indicator |= 1 << (i * 3 + axis);
            data[1 + active / 2] |= active % 2 == 0 ? offset << 16 : offset & 0xFFFF;
            active++;
        }
        data[0] = indicator | 0x80000000; // marks transformable boxes
        return new LittleTransformableBox(box, java.util.Arrays.copyOf(data, 1 + (active + 1) / 2));
    }

    static LittleGroup slopes() {
        LittleGrid g = LittleGrid.get(16);
        LittleGroup group = new LittleGroup();
        group.add(g, TilesTest.el(Blocks.OAK_PLANKS, -1), tilted(new LittleBox(0, 0, 0, 16, 16, 16), true, false, 1, -16)); // ramp
        group.add(g, TilesTest.el(Blocks.OAK_LOG, -1), tilted(new LittleBox(24, 0, 0, 40, 16, 16), false, true, 1, -10)); // tilted top
        group.add(g, TilesTest.el(Blocks.BRICKS, -1), tilted(new LittleBox(48, 0, 0, 80, 16, 16), false, false, 0, 8)); // sheared, two blocks wide
        group.add(g, TilesTest.el(Blocks.GLASS, -1), tilted(new LittleBox(88, 0, 0, 104, 16, 16), true, false, 1, -12));
        group.add(g, TilesTest.el(Blocks.STONE, -1), new LittleBox(104, 0, 0, 112, 16, 16)); // neighbour of the glass slope
        return group;
    }

    private static <T extends LittleStructure> T structure(ServerLevel level, BlockPos pos, Class<T> type) {
        if (level.getBlockEntity(pos) instanceof BETiles be)
            for (LittleStructure structure : be.loadedStructures())
                if (type.isInstance(structure))
                    return type.cast(structure);
        throw new AssertionError("no " + type.getSimpleName() + " at " + pos);
    }

    private static ItemStack premade(String id) {
        return LittlePremadeRegistry.createStack(id);
    }

    private static LittleGroup premadeTiles(String id) {
        ItemStack stack = premade(id);
        return ((ILittlePlacer) stack.getItem()).getTiles(stack);
    }

    /** The double glass door, it contains the doors as children */
    static LittleGroup door() {
        for (ItemStack stack : TilesTest.examples()) {
            LittleGroup group = ((ItemMultiTiles) stack.getItem()).getTiles(stack);
            if (ILittleTool.getData(stack).toString().contains("Double Door"))
                return group;
        }
        throw new AssertionError("no double door example");
    }

    private void give(int slot, ItemStack stack) {
        s.runOnServer(m -> {
            var player = m.getPlayerList().getPlayers().get(0);
            player.getInventory().setItem(slot, stack.copy());
            player.inventoryMenu.broadcastChanges();
        });
    }

    private void select(int slot) {
        c.getInput().pressKey(o -> o.keyHotbarSlots[slot]);
        c.waitTicks(10);
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        c = context;
        c.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = c.worldBuilder().create()) {
            w = world;
            s = w.getServer();
            s.runCommand("time set noon");
            s.runCommand("gamerule advance_time false");
            s.runCommand("gamerule send_command_feedback false");
            s.runCommand("gamemode spectator @a");
            settle(10);

            steps.step("colors", () -> {
                var water = LittleTilesRegistry.WATER.value();
                place(0, 0, 0, one(Blocks.CONCRETE.white(), 0xFFFF2020, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(2, 0, 0, one(Blocks.GRASS_BLOCK, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(4, 0, 0, one(Blocks.GRASS_BLOCK, 0xFFFF4040, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(6, 0, 0, one(Blocks.GLASS, 0xFF4040FF, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(8, 0, 0, one(Blocks.STONE, 0x80FFFFFF, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(10, 0, 0, one(water, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(12, 0, 0, one(Blocks.OAK_LEAVES, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                s.runCommand("setblock 14 " + Y + " 0 grass_block");
                s.runCommand("fill -2 " + Y + " -2 15 " + (Y + 3) + " -2 white_concrete"); // background for translucent ones
                look(6.5, 4, 8, 6.5, 0, 0);
                shot("colors");
            });
            steps.step("biome tint", () -> {
                s.runCommand("fillbiome 0 " + Y + " 16 15 " + (Y + 8) + " 31 desert");
                place(6, 0, 22, one(Blocks.GRASS_BLOCK, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                s.runCommand("setblock 8 " + Y + " 22 grass_block");
                look(7.5, 3, 27, 7.5, 0.5, 22);
                shot("biome");
            });
            steps.step("tilted boxes", () -> {
                place(0, 0, 40, slopes());
                look(3.5, 3, 46, 3.5, 0.3, 40);
                shot("tilted");
                look(-2, 2.5, 43, 3, 0.3, 40);
                shot("tilted-side");
            });
            steps.step("glowstone light", () -> {
                place(0, 0, 60, one(Blocks.GLOWSTONE, -1, new LittleBox(4, 0, 4, 12, 16, 12)));
                place(4, 0, 60, one(Blocks.STONE, -1, new LittleBox(4, 0, 4, 12, 16, 12)));
                s.runCommand("time set midnight");
                look(2.5, 5, 66, 2.5, 0, 60);
                shot("night");
                s.runCommand("time set noon");
            });
            steps.step("signal display", () -> {
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    String id = new String[] { "signal_display_1", "signal_display_4", "signal_display_16" }[i];
                    place(0, 0, 80 + i * 2, premadeTiles(id));
                    s.runOnServer(m -> {
                        var display = structure(m.overworld(), new BlockPos(0, Y, 80 + n * 2), LittleSignalDisplay.class);
                        display.paint(n == 0 ? -1 : 0xFFFF3030);
                        display.getOutput(0).updateState(SignalState.of(new int[] { 1, 0b0111, 0b1000_0100_0010_0111 }[n], new int[] { 1, 4, 16 }[n]));
                        display.updateStructure();
                    });
                }
                look(2.6, 0.7, 82.5, 0.5, 0.2, 82.5);
                shot("signal");
            });
            steps.step("item holder", () -> {
                CompoundTag tag = TagParser.parseCompoundFully(
                    "{id:\"item_holder\",facing:5,frame:[I;11,0,3,12,8,11,16],topRight:[I;0,1065353216,1065353216],stack:{id:\"minecraft:diamond_sword\",count:1}}");
                LittleGroup group = new LittleGroup(tag, List.of());
                group.add(LittleGrid.get(16), TilesTest.el(Blocks.OAK_PLANKS, -1), new LittleBox(10, 0, 3, 11, 8, 11));
                place(0, 0, 90, group);
                look(2, 0.8, 90.45, 0.7, 0.25, 90.45);
                shot("itemholder");
            });
            steps.step("particles", () -> {
                place(0, 0, 100, premadeTiles("particle_emitter"));
                s.runOnServer(m -> {
                    var emitter = structure(m.overworld(), new BlockPos(0, Y, 100), LittleParticleEmitter.class);
                    emitter.spread = new LittleParticleEmitter.ParticleSpreadRandom(0.08F, 0, 0, 0.04F);
                    emitter.settings.color = 0xFFFF8000;
                    emitter.settings.startSize = 0.12F;
                    emitter.settings.endSize = 0.2F;
                    emitter.delay = 1;
                    emitter.updateStructure();
                });
                look(2.5, 2, 103, 0.3, 1, 100);
                c.waitTicks(40);
                shot("particles");
            });
            steps.step("door", () -> {
                LittleGroup group = door();
                place(0, 0, 120, group);
                look(5, 2.5, 126, 0.7, 1, 122);
                shot("door0-closed");
                s.runOnServer(m -> {
                    var doors = TilesTest.doors(m.overworld());
                    List<LittleDoor> found = new java.util.ArrayList<>(doors);
                    for (BlockPos pos : BlockPos.betweenClosed(-2, Y, 118, 3, Y + 4, 123))
                        if (m.overworld().getBlockEntity(pos) instanceof BETiles be)
                            for (LittleStructure structure : be.loadedStructures())
                                if (structure instanceof LittleDoor d && !found.contains(d))
                                    found.add(d);
                    TilesTest.check(!found.isEmpty(), "no door");
                    found.get(found.size() - 1).toggleState();
                });
                c.waitTicks(2);
                shot("door1-start");
                c.waitTicks(6);
                shot("door2-mid");
                c.waitTicks(80);
                shot("door3-open");
            });
            steps.step("open door from the player", () -> {
                s.runCommand("gamemode creative @a");
                s.runCommand("fill -6 " + (Y - 1) + " 116 8 " + (Y - 1) + " 128 smooth_stone");
                aim(4, Y, 122, 0.7, Y + 1, 122);
                var target = c.computeOnClient(m -> {
                    for (var entity : m.level.entitiesForRendering())
                        if (entity instanceof LittleEntity little && little.hasLoaded())
                            return little.getRenderManager().getRenderBounds(1).getCenter();
                    throw new AssertionError("no animation entity");
                });
                System.out.println("LTTEST open door at " + target);
                aim(target.x + 2.5, Y, target.z + 1, target.x, target.y, target.z);
                shot("door4-aim");
            });

            steps.step("outline", () -> {
                LittleGroup group = one(Blocks.STONE, -1, new LittleBox(0, 0, 0, 16, 4, 16));
                group.add(LittleGrid.get(16), TilesTest.el(Blocks.GOLD_BLOCK, -1), new LittleBox(4, 4, 4, 12, 14, 12));
                place(0, 0, 140, group);
                aim(0.5, Y, 142.3, 0.5, Y + 0.5, 140.5);
                shot("outline");
            });
            steps.step("cables", () -> {
                String[] ids = { "single_cable1", "single_cable4", "single_cable16", "single_input1", "single_input16", "single_output1", "single_output16" };
                for (int i = 0; i < ids.length; i++)
                    place(i, 0, 150, premadeTiles(ids[i]));
                s.runCommand("gamemode spectator @a");
                place(2, 0, 147, premadeTiles("single_cable4"));
                place(3, 0, 147, premadeTiles("single_cable4"));
                look(3.5, 1.6, 152.2, 3.5, 0.3, 149);
                shot("cables");
                boolean connected = s.computeOnServer(m -> structure(m.overworld(), new BlockPos(2, Y, 147), LittleSignalCable.class).connections().hasNext());
                look(3, 0.8, 148.4, 3, 0, 147.5);
                shot("cable-wire");
                TilesTest.check(connected, "cables in neighbouring blocks did not connect when placed");
            });
            steps.step("tool previews", () -> {
                s.runCommand("gamemode creative @a");
                place(0, 0, 210, one(Blocks.STONE, -1, new LittleBox(0, 0, 0, 16, 8, 16)));
                String[] ids = { "hammer", "chisel", "paint_brush", "saw", "screwdriver", "wrench", "glove" };
                aim(0.5, Y, 212.2, 0.5, Y + 0.5, 210.5);
                for (String id : ids) {
                    s.runCommand("item replace entity @a hotbar.0 with littletiles:" + id);
                    select(0);
                    shot("tool-" + id);
                }
                give(0, ItemStack.EMPTY);
            });
            steps.step("break effects", () -> {
                place(0, 0, 220, one(Blocks.GOLD_BLOCK, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                place(2, 0, 220, one(Blocks.STONE, -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                s.runCommand("gamemode survival @a");
                aim(2.5, Y, 222.5, 2.5, Y + 0.5, 220.5);
                c.getInput().holdKey(o -> o.keyAttack);
                c.waitTicks(30);
                shot("break-hit");
                c.getInput().releaseKey(o -> o.keyAttack);
                s.runCommand("gamemode creative @a");
                aim(0.5, Y, 222.5, 0.5, Y + 0.5, 220.5);
                c.getInput().holdKeyFor(o -> o.keyAttack, 2);
                c.waitTicks(2);
                shot("break-destroyed");
            });
            steps.step("inside water tiles", () -> {
                for (int y = 0; y < 3; y++)
                    place(0, y, 230, one(LittleTilesRegistry.WATER.value(), -1, new LittleBox(0, 0, 0, 16, 16, 16)));
                s.runCommand("tp @a 0.5 " + Y + " 230.5 0 0");
                settle(20);
                System.out.println("LTTEST eyes in water " + c.computeOnClient(m -> m.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)));
                shot("water-inside");
            });
            steps.step("names and tooltips", () -> {
                StringBuilder wrong = new StringBuilder();
                c.runOnClient(m -> {
                    for (var preview : LittlePremadeRegistry.previews()) {
                        ItemStack stack = preview.createStack();
                        String name = stack.getHoverName().getString();
                        if (name.startsWith("item.") || name.startsWith("structure."))
                            wrong.append(" name " + name);
                        if (stack.getItem() instanceof IItemTooltip item) {
                            String text = Component.translatable(item.tooltipTranslateKey(stack, ""), item.tooltipData(stack)).getString();
                            if (text.contains("%s"))
                                wrong.append(" tooltip " + text);
                        }
                    }
                });
                TilesTest.check(wrong.isEmpty(), wrong.toString());
            });
            steps.step("previews", () -> {
                s.runCommand("fill -6 " + (Y - 1) + " 156 6 " + (Y - 1) + " 168 smooth_stone");
                aim(0.5, Y, 163, 0.5, Y, 160.5);
                give(0, ItemMultiTiles.of(slopes()));
                give(1, ItemMultiTiles.of(door()));
                give(2, premade("single_cable4"));
                give(3, ItemMultiTiles.of(one(Blocks.CONCRETE.white(), 0xFFFF2020, new LittleBox(0, 0, 0, 8, 8, 8))));
                select(0);
                shot("preview-slopes");
                select(1);
                shot("preview-door");
                select(2);
                shot("preview-cable");
                select(3);
                shot("preview-box");
            });
            steps.step("items", () -> {
                LittleGroup glass = one(Blocks.GLASS, -1, new LittleBox(0, 0, 0, 16, 16, 8));
                glass.add(LittleGrid.get(16), TilesTest.el(Blocks.GRASS_BLOCK, -1), new LittleBox(0, 0, 8, 16, 8, 16));
                ItemStack blueprint = new ItemStack(LittleTilesRegistry.BLUEPRINT.value());
                ILittleTool.setData(blueprint, LittleGroup.save(door()));
                give(0, ItemMultiTiles.of(glass));
                give(1, ItemMultiTiles.of(slopes()));
                give(2, ItemMultiTiles.of(door()));
                give(3, blueprint);
                give(4, premade("single_cable16"));
                give(5, premade("single_output4"));
                give(6, premade("signal_display_16"));
                give(7, premade("particle_emitter"));
                give(8, premade("workbench"));
                String[] ids = { "hammer", "chisel", "paint_brush", "saw", "screwdriver", "wrench", "glove", "bag", "bottle_cyan" };
                for (int i = 0; i < ids.length; i++)
                    s.runCommand("item replace entity @a inventory." + (18 + i) + " with littletiles:" + ids[i]);
                give(9, premade("importer"));
                give(10, premade("exporter"));
                give(11, premade("blankomatic"));
                give(12, premade("3dprinter"));
                give(13, premade("structure_builder"));
                give(14, premade("daylight_sensor"));
                give(15, premade("clock_sensor4"));
                give(16, new ItemStack(Items.GRASS_BLOCK));
                s.runCommand("gamemode survival @a");
                s.runCommand("tp @a 0.5 " + Y + " 180 0 0");
                settle(10);
                c.getInput().pressKey(o -> o.keyInventory);
                c.waitTicks(10);
                shot("items-inventory");
                c.setScreen(() -> null);
                for (int i = 0; i < 5; i++) {
                    select(i);
                    c.waitTicks(10);
                    shot("hand" + i);
                }
            });
            steps.step("profiler", () -> {
                c.runOnClient(m -> m.player.connection.sendCommand("lt-debug"));
                place(0, 0, 186, one(Blocks.STONE, -1, new LittleBox(0, 0, 0, 8, 8, 8)));
                c.waitTicks(25);
                shot("profiler");
                c.runOnClient(m -> m.player.connection.sendCommand("lt-debug"));
            });
        }
        System.out.println("LTTEST render done, failures: " + steps.fails);
    }
}
