package lttest;
import java.util.*;
import java.util.function.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import team.creative.littletiles.common.structure.type.premade.signal.LittleSignalInput;
import team.creative.littletiles.common.structure.signal.SignalState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.creative.creativecore.common.util.math.base.Axis;
import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.common.block.entity.BESignalConverter;
import team.creative.littletiles.common.block.entity.BETiles;
import team.creative.littletiles.common.block.little.element.LittleElement;
import team.creative.littletiles.common.block.little.tile.group.*;
import team.creative.littletiles.common.entity.EntitySit;
import team.creative.littletiles.common.entity.LittleEntity;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.item.ItemMultiTiles;
import team.creative.littletiles.common.item.ItemPremadeStructure;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.placement.*;
import team.creative.littletiles.common.placement.mode.PlacementMode;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.animation.*;
import team.creative.littletiles.common.structure.animation.curve.ValueInterpolation;
import team.creative.littletiles.common.structure.animation.event.ChildDoorEvent;
import team.creative.littletiles.common.structure.connection.children.StructureChildConnection;
import team.creative.littletiles.common.structure.registry.LittleStructureRegistry;
import team.creative.littletiles.common.structure.registry.premade.LittlePremadeRegistry;
import team.creative.littletiles.common.structure.relative.StructureRelative;
import team.creative.littletiles.common.structure.type.*;
import team.creative.littletiles.common.structure.type.animation.*;
import team.creative.littletiles.common.structure.type.animation.LittleAxisDoor.LittleAxisDoorRotationDirection;
import team.creative.littletiles.common.structure.type.bed.LittleBed;
import team.creative.littletiles.common.structure.type.premade.LittleStructureBuilder;
import team.creative.littletiles.common.structure.type.premade.LittleStructurePremade.LittlePremadeType;

/** Places every structure type, uses it through the client like a player would, checks both sides and save/reload. */
public class StructureTest implements FabricClientGameTest {
    static final int Y = -60;
    static final List<String> MESSAGES = new ArrayList<>();
    int fails = 0;
    ClientGameTestContext c;
    TestSingleplayerContext w;
    TestServerContext s;

    interface Step { void run() throws Throwable; }
    void step(String name, Step step) {
        try { step.run(); System.out.println("LTTEST ok   " + name); }
        catch (Throwable t) { fails++; System.out.println("LTTEST FAIL " + name + ": " + t); t.printStackTrace(System.out); }
        finally { release(); }
    }
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    void release() {
        c.runOnClient(m -> { if (m.gui.screen() != null) m.gui.setScreen(null); });
        c.getInput().releaseKey(o -> o.keyUp);
        c.getInput().releaseKey(o -> o.keyShift);
    }

    // ---------------- building ----------------
    static LittleElement el(Block b) { return new LittleElement(b.defaultBlockState(), -1); }
    static LittleElement colored(Block b, int color) { return new LittleElement(b.defaultBlockState(), color); }
    static LittleGroup group(CompoundTag structure, List<LittleGroup> children, int grid, Block block, int... b) {
        LittleGroup g = new LittleGroup(structure, children);
        for (int i = 0; i < b.length; i += 6)
            g.add(LittleGrid.get(grid), el(block), new LittleBox(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5]));
        return g;
    }
    /** Saves a structure the way the blueprint GUI does */
    static <T extends LittleStructure> CompoundTag tag(HolderLookup.Provider p, String id, Consumer<T> setup) {
        @SuppressWarnings("unchecked")
        T structure = (T) LittleStructureRegistry.REGISTRY.get(id).createStructure(null);
        setup.accept(structure);
        CompoundTag nbt = new CompoundTag();
        structure.save(nbt, p);
        return nbt;
    }
    static CompoundTag id(String id) { CompoundTag n = new CompoundTag(); n.putString("id", id); return n; }
    static CompoundTag output(CompoundTag nbt, String name, String con) {
        CompoundTag o = new CompoundTag();
        o.putString("mode", "EQUAL");
        o.putString("con", con);
        o.putInt("delay", 1);
        nbt.put(name, o);
        return nbt;
    }
    static void external(CompoundTag nbt, int child, String con) {
        ListTag list = new ListTag();
        CompoundTag e = new CompoundTag();
        e.putInt("index", child);
        e.putString("con", con);
        e.putString("mode", "EQUAL");
        e.putInt("delay", 1);
        list.add(e);
        nbt.put("ex", list);
    }
    /** A signal input or output as child of a structure, one pixel (1/32) on the floor */
    static LittleGroup port(String id, Facing facing) {
        CompoundTag nbt = id(id);
        nbt.putInt("facing", facing.ordinal());
        return group(nbt, Collections.emptyList(), 32, LittleTilesRegistry.CLEAN.value(), 16, 0, 16, 17, 1, 17);
    }
    static void place(ServerLevel l, BlockPos p, LittleGroup g) throws Exception {
        check(new Placement(null, l, PlacementPreview.load(null, PlacementMode.ALL, new LittleGroupAbsolute(p, g))).place() != null, "placement returned null at " + p);
    }
    interface Builder { LittleGroup build(HolderLookup.Provider p) throws Exception; }
    void build(BlockPos pos, Builder builder) {
        s.runOnServer(m -> {
            try {
                place(m.overworld(), pos, builder.build(m.registryAccess()));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    // ---------------- finding ----------------
    static void collect(LittleStructure structure, List<LittleStructure> out) {
        if (structure == null || out.contains(structure))
            return;
        out.add(structure);
        for (StructureChildConnection child : structure.children.all())
            try { collect(child.getStructure(), out); } catch (Exception e) {}
    }
    /** All structures (in blocks or animated) in a station: x-3..x+4, z-3..z+4 */
    static List<LittleStructure> all(Level l, BlockPos station) {
        List<LittleStructure> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(station.offset(-3, 0, -3), station.offset(4, 6, 4)))
            if (l.getBlockEntity(p) instanceof BETiles be)
                for (LittleStructure structure : be.loadedStructures())
                    collect(structure, out);
        AABB box = new AABB(station).inflate(4, 6, 4);
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(l);
        if (handler != null)
            for (LittleEntity e : handler.entities)
                if (e instanceof LittleAnimationEntity a && !a.isRemoved() && a.getBoundingBox().intersects(box))
                    collect(a.getStructureOrNull(), out);
        return out;
    }
    static <T> T find(Level l, BlockPos station, Class<T> type) {
        for (LittleStructure structure : all(l, station))
            if (type.isInstance(structure))
                return type.cast(structure);
        return null;
    }
    static <T> T get(Level l, BlockPos station, Class<T> type) {
        T t = find(l, station, type);
        check(t != null, "no " + type.getSimpleName() + " at " + station + " got " + all(l, station));
        return t;
    }
    static int animations(Level l, BlockPos station) {
        int n = 0;
        AABB box = new AABB(station).inflate(4, 6, 4);
        var handler = LittleTiles.ANIMATION_HANDLERS.getWithoutCreate(l);
        if (handler != null)
            for (LittleEntity e : handler.entities)
                if (e instanceof LittleAnimationEntity a && !a.isRemoved() && a.getBoundingBox().intersects(box))
                    n++;
        return n;
    }
    static int tiles(Level l, BlockPos station) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(station.offset(-3, 0, -3), station.offset(4, 6, 4)))
            if (l.getBlockEntity(p) instanceof BETiles be)
                n += be.tilesCount();
        return n;
    }

    <T> T server(Function<ServerLevel, T> f) { return s.computeOnServer(m -> f.apply(m.overworld())); }
    <T> T client(Function<Level, T> f) { return c.computeOnClient(m -> f.apply(m.level)); }
    <T> void both(String what, Function<Level, T> f, T expected) {
        T a = server(f::apply), b = client(f);
        check(Objects.equals(a, expected), what + " server=" + a + " expected " + expected);
        check(Objects.equals(b, expected), what + " client=" + b + " expected " + expected);
    }
    <T> T onPlayer(Function<ServerPlayer, T> f) { return s.computeOnServer(m -> f.apply(m.getPlayerList().getPlayers().get(0))); }
    void doPlayer(Consumer<ServerPlayer> f) { s.runOnServer(m -> f.accept(m.getPlayerList().getPlayers().get(0))); }

    // ---------------- playing ----------------
    void tp(Vec3 feet, Vec3 target) {
        Vec3 d = target.subtract(feet.add(0, 1.62, 0));
        double yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
        double pitch = -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        s.runCommand(String.format(Locale.ROOT, "tp @a %f %f %f %f %f", feet.x, feet.y, feet.z, yaw, pitch));
    }
    void go(Vec3 feet, Vec3 target) {
        tp(feet, target);
        c.waitTicks(8);
        w.getConnection().waitForChunksRender();
    }
    void use(Vec3 feet, Vec3 target) {
        go(feet, target);
        c.getInput().pressKey(o -> o.keyUse);
        c.waitTicks(8);
    }
    /** Right clicks the point (in pixels of 1/16 within the station) standing north of it */
    void click(BlockPos st, double x, double y, double z) {
        Vec3 t = new Vec3(st.getX() + x / 16, st.getY() + y / 16, st.getZ() + z / 16);
        use(new Vec3(t.x, Y, st.getZ() - 1.5), t);
    }
    void hold(ItemStack stack) {
        doPlayer(p -> { p.getInventory().clearContent(); p.getInventory().setItem(0, stack.copy()); p.inventoryMenu.broadcastChanges(); });
        c.getInput().pressKey(o -> o.keyHotbarSlots[0]);
        c.waitTicks(3);
    }
    boolean screenOpen() { return c.computeOnClient(m -> m.gui.screen() != null); }
    void escape() { c.getInput().pressKey(InputConstants.KEY_ESCAPE); c.waitTicks(8); }

    static BlockPos station(int i) { return new BlockPos((i % 8) * 10, Y, 2 + (i / 8) * 12); }
    static final BlockPos AXIS = station(0), SLIDING = station(1), ADVANCED = station(2), ACTIVATOR = station(3), LADDER = station(4), CHAIR = station(5), BED = station(6),
            STORAGE = station(7), HOLDER = station(8), LIGHT = station(9), NOCLIP = station(10), MESSAGE = station(11), EXAMPLE_DOOR = station(12), EXAMPLE_LEVER = station(13),
            CIRCUIT = station(14), CIRCUIT2 = station(16), REDSTONE_IN = station(18), REDSTONE_OUT = station(20), SENSORS = station(22), SIGNAL_DOOR = station(23),
            DISPLAY = station(24), ITEM_CIRCUIT = station(25), KEPT_OUT = station(19); // out of reach of its light to the other stations

    // ---------------- doors ----------------
    static CompoundTag axisDoor(HolderLookup.Provider p, boolean activateParent) {
        return StructureTest.<LittleAxisDoor>tag(p, "axis", d -> {
            door(d, activateParent);
            d.rotation = new LittleAxisDoorRotationDirection(Axis.Y, true);
            d.putState(new AnimationState("closed"));
            AnimationState opened = new AnimationState("opened");
            d.rotation.apply(opened);
            d.putState(opened);
        });
    }
    static void door(LittleDoor d, boolean activateParent) {
        d.duration = 10;
        d.interpolation = ValueInterpolation.LINEAR;
        d.rightClick = true;
        d.playPlaceSounds = true;
        d.activateParent = activateParent;
        d.center = new StructureRelative(new LittleBox(0, 0, 0, 1, 1, 1), LittleGrid.get(16));
    }
    static LittleGroup panel(CompoundTag structure, int x, int width) {
        return group(structure, Collections.emptyList(), 16, Blocks.OAK_PLANKS, x, 0, 0, x + width, 32, 3);
    }
    String doorState(Level l, BlockPos st) {
        List<String> parts = new ArrayList<>();
        for (LittleStructure structure : all(l, st))
            if (structure instanceof LittleDoor d)
                parts.add(structure.type.id + ':' + d.currentIndex() + (d.isChanging() ? "changing" : ""));
        Collections.sort(parts);
        return String.join(" ", parts);
    }
    /** Clicks the middle of the animation closest to the station, from the side of the player spawn */
    void clickAnimation(BlockPos st) {
        AABB box = client(l -> {
            for (LittleEntity e : LittleTiles.ANIMATION_HANDLERS.get(l).entities)
                if (e instanceof LittleAnimationEntity a && !a.isRemoved() && a.getBoundingBox().intersects(new AABB(st).inflate(4, 6, 4)))
                    return a.getBoundingBox();
            return null;
        });
        check(box != null, "no animation on the client");
        Vec3 t = box.getCenter();
        use(new Vec3(t.x, Y, box.minZ - 1.8), t);
    }

    /** closed -> click -> open -> click -> closed */
    void doorCycle(String name, BlockPos st, String closed, String open, boolean animatedWhenOpen, double cx, double cy, double cz) {
        step(name + " opens by right click", () -> {
            int before = server(l -> tiles(l, st));
            both("closed", l -> doorState(l, st), closed);
            click(st, cx, cy, cz);
            c.waitTicks(30);
            c.takeScreenshot("st-" + name + "-open");
            both("open", l -> doorState(l, st), open);
            if (animatedWhenOpen) {
                both("animations", l -> animations(l, st) > 0, true);
                check(server(l -> tiles(l, st)) < before, "tiles of the open door are still in the world");
            } else
                both("animations", l -> animations(l, st), 0);
        });
        step(name + " closes by right click", () -> {
            if (animatedWhenOpen)
                clickAnimation(st);
            else
                click(st, cx, cy, cz);
            c.waitTicks(30);
            both("closed again", l -> doorState(l, st), closed);
            both("animations", l -> animations(l, st), 0);
            int a = server(l -> tiles(l, st)), b = client(l -> tiles(l, st));
            check(a == b && a > 0, "tiles server=" + a + " client=" + b);
        });
    }

    void doors() {
        step("place doors", () -> {
            build(AXIS, p -> panel(axisDoor(p, false), 0, 16));
            build(SLIDING, p -> panel(StructureTest.<LittleSlidingDoor>tag(p, "sliding", d -> {
                door(d, false);
                d.direction = Facing.UP;
                d.distance = 32;
                d.grid = LittleGrid.get(16);
                d.putState(new AnimationState("closed"));
                AnimationState opened = new AnimationState("opened");
                opened.set(PhysicalPart.OFFY, 2);
                d.putState(opened);
            }), 0, 16));
            build(ADVANCED, p -> panel(StructureTest.<LittleAdvancedDoor>tag(p, "door", d -> {
                door(d, false);
                d.putState(new AnimationState("closed", new PhysicalState(), true));
                PhysicalState opened = new PhysicalState();
                opened.set(PhysicalPart.OFFX, 1);
                opened.set(PhysicalPart.ROTY, 180);
                d.putState(new AnimationState("opened", opened, true));
                d.putTransition("closed", "opened", "opening", new AnimationTimeline(10));
                d.putTransition("opened", "closed", "closing", new AnimationTimeline(10));
            }), 0, 16));
            build(ACTIVATOR, p -> {
                List<LittleGroup> children = List.of(panel(axisDoor(p, true), 0, 8), panel(axisDoor(p, true), 24, 8));
                return group(StructureTest.<LittleActivatorDoor>tag(p, "activator", d -> {
                    door(d, false);
                    d.toActivate = new int[] { 0, 1 };
                    d.putState(new AnimationState("closed"));
                    d.putState(new AnimationState("opened"));
                    AnimationTimeline timeline = new AnimationTimeline(10, List.of(new AnimationTimeline.AnimationEventEntry(0, new ChildDoorEvent(0)),
                        new AnimationTimeline.AnimationEventEntry(0, new ChildDoorEvent(1))));
                    d.putTransition("closed", "opened", "opening", timeline);
                    d.putTransition("opened", "closed", "closing", timeline.copy());
                }), children, 16, Blocks.STONE, 0, 32, 0, 32, 34, 3);
            });
            c.waitTicks(10);
        });
        doorCycle("axis", AXIS, "axis:0", "axis:1", true, 8, 8, 0);
        doorCycle("sliding", SLIDING, "sliding:0", "sliding:1", true, 8, 8, 0);
        doorCycle("advanced", ADVANCED, "door:0", "door:1", true, 8, 8, 0);
        step("activator opens both children", () -> {
            both("closed", l -> doorState(l, ACTIVATOR), "activator:0 axis:0 axis:0");
            click(ACTIVATOR, 16, 33, 0);
            c.waitTicks(50);
            c.takeScreenshot("st-activator-open");
            both("open", l -> doorState(l, ACTIVATOR), "activator:1 axis:1 axis:1");
        });
        step("activator closes both children", () -> {
            click(ACTIVATOR, 16, 33, 0);
            c.waitTicks(50);
            both("closed", l -> doorState(l, ACTIVATOR), "activator:0 axis:0 axis:0");
        });
        step("activator by clicking a child", () -> {
            click(ACTIVATOR, 4, 8, 0);
            c.waitTicks(50);
            both("open", l -> doorState(l, ACTIVATOR), "activator:1 axis:1 axis:1");
            click(ACTIVATOR, 16, 33, 0);
            c.waitTicks(50);
            both("closed", l -> doorState(l, ACTIVATOR), "activator:0 axis:0 axis:0");
        });
    }

    // ---------------- examples shipped with the mod ----------------
    static LittleGroup exampleByName(String name) {
        for (ItemStack stack : TilesTest.examples()) {
            LittleGroup g = ((ItemMultiTiles) stack.getItem()).getTiles(stack);
            if (g.hasStructure() && name.equals(g.getStructureTag().getStringOr("n", "")))
                return g;
        }
        throw new AssertionError("no example " + name);
    }
    void examples() {
        step("place example double door and light switch", () -> {
            LittleGroup[] groups = c.computeOnClient(m -> new LittleGroup[] { exampleByName("Double Door"), exampleByName("Light Switch") });
            build(EXAMPLE_DOOR, p -> groups[0]);
            build(EXAMPLE_LEVER, p -> groups[1]);
            c.waitTicks(10);
        });
        step("example double door", () -> {
            System.out.println("LTTEST double door: " + server(l -> doorState(l, EXAMPLE_DOOR)));
            go(new Vec3(EXAMPLE_DOOR.getX() + 0.7, Y, EXAMPLE_DOOR.getZ() - 2.5), Vec3.atCenterOf(EXAMPLE_DOOR.above()));
            c.takeScreenshot("st-doubledoor-closed");
            String closed = server(l -> doorState(l, EXAMPLE_DOOR));
            s.runOnServer(m -> get(m.overworld(), EXAMPLE_DOOR, LittleSignalInput.class).updateState(SignalState.of(true)));
            c.waitTicks(40);
            c.takeScreenshot("st-doubledoor-open");
            both("open", l -> doorState(l, EXAMPLE_DOOR), closed.replace(":0", ":1"));
            s.runOnServer(m -> get(m.overworld(), EXAMPLE_DOOR, LittleSignalInput.class).updateState(SignalState.of(false)));
            c.waitTicks(40);
            both("closed", l -> doorState(l, EXAMPLE_DOOR), closed);
        });
    }

    // ---------------- ladder, chair, bed ----------------
    void ladder() {
        step("ladder", () -> {
            build(LADDER, p -> group(tag(p, "ladder", x -> {}), Collections.emptyList(), 16, Blocks.OAK_PLANKS, 0, 0, 14, 16, 64, 16));
            c.waitTicks(5);
            go(new Vec3(LADDER.getX() + 0.5, Y, LADDER.getZ() + 0.4), new Vec3(LADDER.getX() + 0.5, Y + 1.6, LADDER.getZ() + 1));
            c.getInput().holdKey(o -> o.keyUp);
            c.waitTicks(30);
            double client = c.computeOnClient(m -> m.player.getY()), server = onPlayer(p -> p.getY());
            boolean climbing = c.computeOnClient(m -> m.player.onClimbable());
            c.getInput().releaseKey(o -> o.keyUp);
            System.out.println("LTTEST ladder y client=" + client + " server=" + server + " climbable=" + climbing);
            check(client > Y + 2 && server > Y + 2, "did not climb");
        });
    }
    void chair() {
        step("chair: sit", () -> {
            build(CHAIR, p -> group(tag(p, "chair", x -> {}), Collections.emptyList(), 16, Blocks.OAK_PLANKS, 0, 0, 0, 16, 8, 16));
            c.waitTicks(5);
            hold(ItemStack.EMPTY);
            click(CHAIR, 8, 4, 0);
            c.takeScreenshot("st-chair");
            boolean server = onPlayer(p -> p.getVehicle() instanceof EntitySit), client = c.computeOnClient(m -> m.player.getVehicle() instanceof EntitySit);
            check(server && client, "riding server=" + server + " client=" + client);
            check(server(l -> get(l, CHAIR, LittleChair.class).getInput(0).getState().any()), "occupied input off");
        });
        step("chair: stand up", () -> {
            c.getInput().holdKey(o -> o.keyShift);
            c.waitTicks(10);
            c.getInput().releaseKey(o -> o.keyShift);
            c.waitTicks(10);
            check(!onPlayer(p -> p.isPassenger()) && !c.computeOnClient(m -> m.player.isPassenger()), "still riding");
            check(!server(l -> get(l, CHAIR, LittleChair.class).getInput(0).getState().any()), "occupied input still on");
            check(server(l -> l.getEntitiesOfClass(EntitySit.class, new AABB(CHAIR).inflate(3)).isEmpty()), "sit entity left over");
        });
        step("chair: breaking it removes the seat", () -> {
            build(CHAIR.offset(0, 0, -3), p -> group(tag(p, "chair", x -> {}), Collections.emptyList(), 16, Blocks.OAK_PLANKS, 0, 0, 0, 16, 8, 16));
            BlockPos spot = CHAIR.offset(0, 0, -3);
            c.waitTicks(5);
            click(spot, 8, 4, 0);
            check(onPlayer(p -> p.isPassenger()), "not riding");
            c.runOnClient(m -> m.player.setXRot(90));
            c.waitTicks(3);
            c.getInput().pressKey(o -> o.keyAttack);
            c.waitTicks(10);
            check(server(l -> l.getBlockState(spot).isAir()), "chair not broken");
            check(!onPlayer(p -> p.isPassenger()) && !c.computeOnClient(m -> m.player.isPassenger()), "still riding a removed chair");
        });
    }
    void bedSleep(String when) {
        step("bed: sleep and wake " + when, () -> {
            s.runCommand("time set midnight");
            c.waitTicks(10);
            hold(ItemStack.EMPTY);
            click(BED, 8, 4, 0);
            c.waitTicks(10);
            boolean server = onPlayer(p -> p.isSleeping()), client = c.computeOnClient(m -> m.player.isSleeping());
            c.takeScreenshot("st-bed");
            check(server && client, "sleeping server=" + server + " client=" + client);
            check(server(l -> get(l, BED, LittleBed.class).getInput(0).getState().any()), "occupied input off");
            escape();
            check(!onPlayer(p -> p.isSleeping()) && !c.computeOnClient(m -> m.player.isSleeping()), "did not wake up");
            check(!server(l -> get(l, BED, LittleBed.class).getInput(0).getState().any()), "occupied input still on");
            check(server(l -> get(l, BED, LittleBed.class).getSleepingPlayer() == null), "bed still occupied");
        });
        s.runCommand("time set noon");
    }
    void bed() {
        step("place bed", () -> build(BED, p -> group(StructureTest.<LittleBed>tag(p, "bed", b -> b.direction = Facing.SOUTH), Collections.emptyList(), 16, Blocks.WOOL.red(), 0, 0, 0, 16, 8, 32)));
        c.waitTicks(5);
        bedSleep("first");
        bedRespawn("first");
    }
    void bedRespawn(String when) {
        step("bed: respawn at the bed " + when, () -> {
            s.runCommand("tp @a 0 " + Y + " -10");
            s.runCommand("gamemode survival @a");
            c.waitTicks(10);
            s.runCommand("kill @a");
            c.waitTicks(30);
            c.clickScreenButton("deathScreen.respawn");
            c.waitTicks(40);
            Vec3 pos = onPlayer(p -> p.position());
            s.runCommand("gamemode creative @a");
            check(pos.distanceTo(Vec3.atCenterOf(BED)) < 4, "respawned at " + pos + " bed at " + BED);
        });
    }

    // ---------------- storage, item holder ----------------
    static CompoundTag storageTag(HolderLookup.Provider p, LittleGroup tiles) {
        return StructureTest.<LittleStorage>tag(p, "storage", st -> {
            st.inventorySize = LittleStorage.getSizeOfInventory(tiles);
            st.stackSizeLimit = LittleStorage.MAX_SLOT_STACK_SIZE;
            st.updateNumberOfSlots();
            st.inventory = new net.minecraft.world.SimpleContainer(st.numberOfSlots);
        });
    }
    static int stored(Level l, BlockPos st, Item item) {
        var inv = get(l, st, LittleStorage.class).inventory;
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(item))
                n += inv.getItem(i).getCount();
        return n;
    }
    void storage() {
        step("place storage", () -> build(STORAGE, p -> {
            LittleGroup tiles = group(id("storage"), Collections.emptyList(), 16, LittleTilesRegistry.STORAGE_BLOCK.value(), 0, 0, 0, 16, 16, 16);
            return new LittleGroup(storageTag(p, tiles), tiles, Collections.emptyList());
        }));
        c.waitTicks(5);
        step("storage: open, shift click items in, close", () -> {
            hold(new ItemStack(Items.DIAMOND, 10));
            click(STORAGE, 8, 8, 0);
            c.takeScreenshot("st-storage-open");
            check(screenOpen(), "no screen");
            check(server(l -> get(l, STORAGE, LittleStorage.class).getInput(0).getState().any()), "accessed input off");
            System.out.println("LTTEST storage slots=" + server(l -> get(l, STORAGE, LittleStorage.class).inventory.getContainerSize()) + " screen=" + c.computeOnClient(m -> m.gui.screen().getClass()
                    .getSimpleName() + " " + m.getWindow().getGuiScaledWidth() + "x" + m.getWindow().getGuiScaledHeight()));
            clickSlot(true);
            clickSlot(false);
            c.takeScreenshot("st-storage-moved");
            int server = server(l -> stored(l, STORAGE, Items.DIAMOND));
            int left = onPlayer(p -> p.getInventory().getItem(0).getCount()), clientLeft = c.computeOnClient(m -> m.player.getInventory().getItem(0).getCount());
            check(server == 10 && left == 0 && clientLeft == 0, "stored=" + server + " left server=" + left + " client=" + clientLeft);
            shiftClickStorage();
            int back = onPlayer(p -> p.getInventory().countItem(Items.DIAMOND)), after = server(l -> stored(l, STORAGE, Items.DIAMOND));
            check(back == 10 && after == 0, "shift click back: player=" + back + " stored=" + after);
            clickSlot(true);
            clickSlot(false);
            escape();
            check(!screenOpen(), "screen still open");
            check(!server(l -> get(l, STORAGE, LittleStorage.class).getInput(0).getState().any()), "accessed input still on");
            check(server(l -> get(l, STORAGE, LittleStorage.class).getInput(1).getState().number() > 0), "filled input off");
        });
        step("storage: item transfer API (hoppers)", () -> s.runOnServer(m -> {
            var storage = ItemStorage.SIDED.find(m.overworld(), STORAGE, Direction.UP);
            check(storage != null, "no storage found");
            try (Transaction t = Transaction.openOuter()) {
                check(storage.insert(ItemVariant.of(Items.EMERALD), 5, t) == 5, "insert failed");
                t.commit();
            }
            check(stored(m.overworld(), STORAGE, Items.EMERALD) == 5, "not stored");
        }));
    }
    /** shift + left click on the first hotbar slot of the open screen */
    void clickSlot(boolean hotbar) {
        double[] pos = c.computeOnClient(m -> findSlot(m.gui.screen(), hotbar));
        check(pos != null, "slot not found in the screen");
        double scale = c.computeOnClient(m -> (double) m.getWindow().getGuiScale());
        c.getInput().setCursorPos(pos[0] * scale, pos[1] * scale);
        c.waitTicks(3);
        c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        c.waitTicks(8);
    }
    void shiftClickStorage() {
        double[] pos = c.computeOnClient(m -> findSlot(m.gui.screen(), false));
        c.runOnClient(m -> m.gui.screen().mouseClicked(new MouseButtonEvent(pos[0], pos[1], new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT)), false));
        c.waitTicks(10);
    }
    /** gui scaled position of slot 0 of the player inventory (hotbar) or of the storage */
    static double[] findSlot(net.minecraft.client.gui.screens.Screen screen, boolean hotbar) {
        if (!(screen instanceof team.creative.creativecore.common.gui.integration.IGuiIntegratedParent parent))
            return null;
        return walk(parent.getTopLayer(), hotbar);
    }
    static double[] walk(team.creative.creativecore.common.gui.GuiParent parent, boolean hotbar) {
        for (team.creative.creativecore.common.gui.GuiControl control : parent) {
            if (control instanceof team.creative.creativecore.common.gui.control.inventory.GuiSlot slot && (slot.slot.container instanceof net.minecraft.world.entity.player.Inventory) == hotbar && slot.slot
                    .getContainerSlot() == 0) {
                var rect = slot.toScreenRect(new team.creative.creativecore.common.util.math.geo.Rect(0, 0, 16, 16));
                return new double[] { (rect.minX + rect.maxX) / 2, (rect.minY + rect.maxY) / 2 };
            }
            if (control instanceof team.creative.creativecore.common.gui.GuiParent p) {
                double[] r = walk(p, hotbar);
                if (r != null)
                    return r;
            }
        }
        return null;
    }

    static String held(Level l, BlockPos st) {
        ItemStack stack = get(l, st, LittleItemHolder.class).stack;
        return stack.isEmpty() ? "empty" : stack.getItem() + " x" + stack.getCount();
    }
    void holderClick() {
        use(new Vec3(HOLDER.getX() + 2, Y, HOLDER.getZ() + 0.5), new Vec3(HOLDER.getX() + 2 / 16D, Y + 0.5, HOLDER.getZ() + 0.5));
    }
    void itemHolder() {
        step("place item holder", () -> build(HOLDER, p -> {
            var grid = LittleGrid.get(16);
            LittleGroup g = LittleStructureBuilder.REGISTRY.get("item_holder").construct(grid, 16, 16, 2, Blocks.OAK_PLANKS.defaultBlockState());
            g.getStructureTag().putInt("facing", Facing.EAST.ordinal());
            return g;
        }));
        c.waitTicks(5);
        step("item holder: put in (survival)", () -> {
            s.runCommand("gamemode survival @a");
            hold(new ItemStack(Items.DIAMOND, 3));
            holderClick();
            c.waitTicks(10);
            c.takeScreenshot("st-holder");
            both("held", l -> held(l, HOLDER), "minecraft:diamond x1");
            check(onPlayer(p -> p.getInventory().getItem(0).getCount()) == 2, "stack not shrunk");
            check(server(l -> get(l, HOLDER, LittleItemHolder.class).getInput(0).getState().any()), "filled input off");
        });
        step("item holder: take out", () -> {
            hold(ItemStack.EMPTY);
            holderClick();
            c.waitTicks(10);
            both("held", l -> held(l, HOLDER), "empty");
            check(onPlayer(p -> p.getInventory().getItem(0).is(Items.DIAMOND)), "diamond not returned");
            check(!server(l -> get(l, HOLDER, LittleItemHolder.class).getInput(0).getState().any()), "filled input still on");
        });
        s.runCommand("gamemode creative @a");
    }

    // ---------------- light, noclip, message ----------------
    static boolean lit(Level l, BlockPos st) { return get(l, st, LittleLight.class).getOutput(0).getState().any(); }
    void lightToggle(String when) {
        step("light: on and off " + when, () -> {
            hold(ItemStack.EMPTY);
            both("off", l -> lit(l, LIGHT), false);
            click(LIGHT, 8, 4, 0);
            c.waitTicks(15);
            c.takeScreenshot("st-light-on");
            both("on", l -> lit(l, LIGHT), true);
            both("block light", l -> l.getBrightness(LightLayer.BLOCK, LIGHT), 15);
            click(LIGHT, 8, 4, 0);
            c.waitTicks(15);
            both("off again", l -> lit(l, LIGHT), false);
            both("block light off", l -> l.getBrightness(LightLayer.BLOCK, LIGHT), 0);
        });
    }
    void light() {
        step("place light", () -> build(LIGHT, p -> group(StructureTest.<LittleLight>tag(p, "light", x -> x.level = 15), Collections.emptyList(), 16, Blocks.WOOL.white(), 0, 0, 0, 16, 8, 16)));
        c.waitTicks(5);
        lightToggle("first");
    }
    static String noclipState(Level l) {
        var n = get(l, NOCLIP, LittleNoClipStructure.class);
        return n.getInput(0).getState().number() + "/" + n.getInput(1).getState().number();
    }
    void noclip() {
        step("noclip: walk through and count", () -> {
            build(NOCLIP, p -> group(StructureTest.<LittleNoClipStructure>tag(p, "noclip", x -> x.web = false), Collections.emptyList(), 16, Blocks.GLASS, 0, 0, 0, 16, 32, 16));
            c.waitTicks(5);
            go(new Vec3(NOCLIP.getX() + 0.5, Y, NOCLIP.getZ() + 0.5), new Vec3(NOCLIP.getX() + 0.5, Y + 1.6, NOCLIP.getZ() + 3));
            check(server(StructureTest::noclipState).equals("1/1"), "inside: " + server(StructureTest::noclipState));
            go(new Vec3(NOCLIP.getX() + 0.5, Y, NOCLIP.getZ() - 1), new Vec3(NOCLIP.getX() + 0.5, Y + 1.6, NOCLIP.getZ() + 3));
            check(server(StructureTest::noclipState).equals("0/0"), "outside: " + server(StructureTest::noclipState));
            c.getInput().holdKey(o -> o.keyUp);
            c.waitTicks(25);
            c.getInput().releaseKey(o -> o.keyUp);
            double z = onPlayer(p -> p.getZ());
            check(z > NOCLIP.getZ() + 1.3, "blocked at z=" + z);
        });
    }
    void message() {
        step("message: right click", () -> {
            build(MESSAGE, p -> group(StructureTest.<LittleStructureMessage>tag(p, "message", x -> x.text = List.of("lttest hello")), Collections.emptyList(), 16, Blocks.STONE, 0, 0, 0, 16, 8,
                16));
            c.waitTicks(5);
            hold(ItemStack.EMPTY);
            MESSAGES.clear();
            click(MESSAGE, 8, 4, 0);
            check(MESSAGES.contains("lttest hello"), "messages: " + MESSAGES);
        });
    }

    // ---------------- signals ----------------
    static LittleGroup premade(String id) { return LittlePremadeRegistry.getLittleGroup(id).copy(); }
    /** chair (output) - cable - cable - light (input) */
    void circuit(BlockPos st) {
        build(st, p -> {
            CompoundTag chair = tag(p, "chair", x -> {});
            external(chair, 0, "a0");
            return group(chair, List.of(port("single_output1", Facing.EAST)), 32, Blocks.OAK_PLANKS, 0, 8, 0, 32, 16, 32);
        });
        build(st.offset(3, 0, 0), p -> {
            CompoundTag light = StructureTest.<LittleLight>tag(p, "light", x -> x.level = 15);
            output(light, "enabled", "i0");
            return group(light, List.of(port("single_input1", Facing.WEST)), 32, Blocks.WOOL.white(), 0, 8, 0, 32, 16, 32);
        });
        build(st.offset(1, 0, 0), p -> cable());
        build(st.offset(2, 0, 0), p -> cable());
    }
    static LittleGroup cable() {
        CompoundTag nbt = id("single_cable1");
        return group(nbt, Collections.emptyList(), 32, LittleTilesRegistry.CLEAN.value(), 16, 0, 16, 17, 1, 17);
    }
    static boolean litAt(Level l, BlockPos p) {
        check(l.getBlockEntity(p) instanceof BETiles, "no tiles at " + p);
        for (LittleStructure structure : ((BETiles) l.getBlockEntity(p)).loadedStructures())
            if (structure instanceof LittleLight light)
                return light.getOutput(0).getState().any();
        throw new AssertionError("no light at " + p);
    }
    static boolean outputOn(LittleStructure x) {
        try {
            return ((team.creative.littletiles.common.structure.signal.component.ISignalStructureComponent) x).getState().any();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    void sit(BlockPos st) {
        hold(ItemStack.EMPTY);
        click(st, 8, 6, 0);
        c.waitTicks(20);
        check(onPlayer(p -> p.isPassenger()), "not sitting");
    }
    void stand() {
        c.getInput().holdKey(o -> o.keyShift);
        c.waitTicks(10);
        c.getInput().releaseKey(o -> o.keyShift);
        c.waitTicks(20);
        check(!onPlayer(p -> p.isPassenger()), "still sitting");
    }
    void circuitCycle(String when, BlockPos st) {
        step("circuit: chair -> cables -> light " + when, () -> {
            sit(st);
            c.takeScreenshot("st-circuit-on");
            BlockPos light = st.offset(3, 0, 0);
            both("lamp on", l -> litAt(l, light), true);
            both("block light", l -> l.getBrightness(LightLayer.BLOCK, light) > 10, true);
            stand();
            both("lamp off", l -> litAt(l, light), false);
        });
    }
    void circuits() {
        step("place circuit", () -> { circuit(CIRCUIT); c.waitTicks(20); });
        circuitCycle("first", CIRCUIT);
        step("circuit: breaking a cable cuts the signal, replacing restores it", () -> {
            BlockPos cable = CIRCUIT.offset(1, 0, 0);
            s.runCommand("setblock " + cable.getX() + " " + cable.getY() + " " + cable.getZ() + " air");
            c.waitTicks(20);
            sit(CIRCUIT);
            both("lamp off with a broken line", l -> litAt(l, CIRCUIT.offset(3, 0, 0)), false);
            build(cable, p -> cable());
            c.waitTicks(30);
            both("lamp on after repair", l -> litAt(l, CIRCUIT.offset(3, 0, 0)), true);
            stand();
            both("lamp off", l -> litAt(l, CIRCUIT.offset(3, 0, 0)), false);
        });
        step("circuit: signal opens a door", () -> {
            build(SIGNAL_DOOR, p -> {
                CompoundTag chair = tag(p, "chair", x -> {});
                external(chair, 0, "a0");
                return group(chair, List.of(port("single_output1", Facing.EAST)), 32, Blocks.OAK_PLANKS, 0, 8, 0, 32, 16, 32);
            });
            build(SIGNAL_DOOR.offset(1, 0, 0), p -> {
                CompoundTag door = axisDoor(p, false);
                output(door, "state", "p.i0");
                return group(tag(p, "fixed", x -> {}), List.of(port("single_input1", Facing.WEST), panel(door, 0, 16)), 16, Blocks.OAK_PLANKS, 0, 0, 15, 1, 1, 16);
            });
            c.waitTicks(20);
            sit(SIGNAL_DOOR);
            c.waitTicks(30);
            c.takeScreenshot("st-signal-door");
            both("door open", l -> doorState(l, SIGNAL_DOOR).contains("axis:1"), true);
            stand();
            c.waitTicks(30);
            both("door closed", l -> doorState(l, SIGNAL_DOOR).contains("axis:0"), true);
        });
        step("circuit: example light switch drives a lamp", () -> {
            BlockPos lamp = EXAMPLE_LEVER.offset(1, 0, 0);
            System.out.println("LTTEST lever structures " + server(l -> all(l, EXAMPLE_LEVER).stream().map(x -> x.type.id + "[" + x.info() + "]").toList().toString()));
            String before = server(l -> doorState(l, EXAMPLE_LEVER));
            s.runOnServer(m -> get(m.overworld(), EXAMPLE_LEVER, LittleDoor.class).toggleState());
            c.waitTicks(20);
            check(!server(l -> doorState(l, EXAMPLE_LEVER)).equals(before), "lever did not move: " + before);
            String info = server(l -> all(l, EXAMPLE_LEVER).stream().map(x -> x.type.id + "[" + x.info() + "]").toList().toString());
            System.out.println("LTTEST lever structures on " + info);
            check(server(l -> all(l, EXAMPLE_LEVER).stream().filter(x -> x.type.id.equals("single_output4")).anyMatch(StructureTest::outputOn)), "the lever output stays off");
        });
        step("circuit: redstone block -> wire -> signal converter -> lamp structure", () -> {
            BlockPos st = REDSTONE_IN;
            s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + st.getZ() + " littletiles:signal_converter[facing=south]");
            build(st.offset(2, 0, 0), p -> {
                CompoundTag light = StructureTest.<LittleLight>tag(p, "light", x -> x.level = 15);
                output(light, "enabled", "i0");
                return group(light, List.of(port("single_input4", Facing.WEST)), 32, Blocks.WOOL.white(), 0, 8, 0, 32, 16, 32);
            });
            build(st.offset(1, 0, 0), p -> premadeAt("single_cable4"));
            c.waitTicks(20);
            s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 1) + " redstone_wire");
            s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 2) + " redstone_block");
            c.waitTicks(30);
            both("lamp on", l -> litAt(l, st.offset(2, 0, 0)), true);
            s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 2) + " air");
            c.waitTicks(30);
            both("lamp off", l -> litAt(l, st.offset(2, 0, 0)), false);
            s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 2) + " redstone_block"); // stays on for the reload
            c.waitTicks(30);
        });
        step("circuit: light -> signal converter -> redstone lamp", () -> {
            BlockPos st = KEPT_OUT;
            s.runCommand("setblock " + (st.getX() + 2) + " " + st.getY() + " " + st.getZ() + " littletiles:signal_converter[facing=south]");
            s.runCommand("setblock " + (st.getX() + 2) + " " + st.getY() + " " + (st.getZ() + 1) + " redstone_lamp");
            build(st, p -> {
                CompoundTag light = StructureTest.<LittleLight>tag(p, "light", x -> x.level = 15);
                external(light, 0, "b0");
                return group(light, List.of(port("single_output4", Facing.EAST)), 32, Blocks.WOOL.white(), 0, 8, 0, 32, 16, 32);
            });
            build(st.offset(1, 0, 0), p -> premadeAt("single_cable4"));
            c.waitTicks(20);
            hold(ItemStack.EMPTY);
            click(st, 8, 6, 0);
            c.waitTicks(20);
            check(server(l -> redstoneLit(l, st)), "redstone lamp stays off"); // stays on for the reload
        });
        step("circuit: chair -> signal converter -> redstone lamp", () -> {
            BlockPos st = REDSTONE_OUT;
            s.runCommand("setblock " + (st.getX() + 2) + " " + st.getY() + " " + st.getZ() + " littletiles:signal_converter[facing=south]");
            s.runCommand("setblock " + (st.getX() + 2) + " " + st.getY() + " " + (st.getZ() + 1) + " redstone_lamp");
            build(st, p -> {
                CompoundTag chair = tag(p, "chair", x -> {});
                external(chair, 0, "a0");
                return group(chair, List.of(port("single_output4", Facing.EAST)), 32, Blocks.OAK_PLANKS, 0, 8, 0, 32, 16, 32);
            });
            build(st.offset(1, 0, 0), p -> premadeAt("single_cable4"));
            c.waitTicks(20);
            sit(st);
            c.waitTicks(20);
            boolean on = server(l -> l.getBlockState(st.offset(2, 0, 1)).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT));
            stand();
            c.waitTicks(20);
            boolean off = server(l -> !l.getBlockState(st.offset(2, 0, 1)).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT));
            check(on && off, "lamp lit=" + on + " unlit=" + off);
        });
        step("circuit: signal display", () -> {
            BlockPos st = DISPLAY;
            build(st, p -> {
                CompoundTag chair = tag(p, "chair", x -> {});
                external(chair, 0, "a0");
                return group(chair, List.of(port("single_output1", Facing.EAST)), 32, Blocks.OAK_PLANKS, 0, 8, 0, 32, 16, 32);
            });
            build(st.offset(1, 0, 0), p -> {
                LittleGroup g = premade("signal_display_1");
                output(g.getStructureTag(), "pixels", "i0");
                return new LittleGroup(g.getStructureTag(), g, List.of(port("single_input1", Facing.WEST)));
            });
            c.waitTicks(20);
            sit(st);
            c.takeScreenshot("st-display-on");
            Function<Level, Boolean> on = l -> all(l, st).stream().filter(x -> x.type.id.equals("signal_display_1")).findFirst().orElseThrow().getOutput(0).getState().any();
            both("display on", on, true);
            stand();
            both("display off", on, false);
        });
    }
    static boolean redstoneLit(Level l, BlockPos st) { return l.getBlockState(st.offset(2, 0, 1)).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT); }
    static LittleGroup premadeAt(String id) {
        CompoundTag nbt = id(id);
        return group(nbt, Collections.emptyList(), 32, LittleTilesRegistry.CLEAN.value(), 16, 0, 16, 17, 1, 17);
    }

    // ---------------- premades placed with their item ----------------
    static BlockPos premadeSpot(int i) { return new BlockPos((i % 12) * 6, Y, 40 + (i / 12) * 8); }
    static LittleStructure byId(Level l, BlockPos st, String id) {
        return all(l, st).stream().filter(x -> x.type.id.equals(id)).findFirst().orElse(null);
    }
    void premades() {
        List<String> ids = s.computeOnServer(m -> LittlePremadeRegistry.types().stream().map(x -> x.id).toList());
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            BlockPos st = premadeSpot(i);
            step("premade " + id + ": place with the item", () -> {
                check(s.computeOnServer(m -> LittlePremadeRegistry.getPreview(id) != null), "no preview loaded on the server");
                Vec3 feet = new Vec3(st.getX() + 0.5, Y, st.getZ() - 1.5);
                go(feet, new Vec3(st.getX() + 0.5, Y, st.getZ() + 0.5));
                hold(ItemPremadeStructure.of(id));
                c.getInput().pressKey(o -> o.keyUse);
                c.waitTicks(15);
                both("placed", l -> byId(l, st, id) != null, true);
            });
        }
        go(new Vec3(premadeSpot(2).getX() + 3, Y + 4, premadeSpot(0).getZ() - 4), new Vec3(premadeSpot(2).getX() + 3, Y, premadeSpot(0).getZ() + 2));
        c.takeScreenshot("st-premades");
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            BlockPos st = premadeSpot(i);
            boolean usable = s.computeOnServer(m -> {
                var structure = byId(m.overworld(), st, id);
                return structure != null && structure.canInteract();
            });
            if (usable)
                step("premade " + id + ": right click opens its screen", () -> {
                    hold(ItemStack.EMPTY);
                    Vec3 eye = new Vec3(st.getX() + 0.5, Y + 1.62, st.getZ() - 1.5);
                    Vec3 target = c.computeOnClient(m -> {
                        try {
                            AABB box = byId(m.level, st, id).getSurroundingBox().getAABB();
                            for (int y = 16; y >= 0; y--)
                                for (int x = 0; x <= 16; x++) {
                                    Vec3 point = new Vec3(box.minX + (box.maxX - box.minX) * (x + 0.5) / 17, box.minY + (box.maxY - box.minY) * (y + 0.5) / 17, box.getCenter().z);
                                    var hit = m.level.clip(new ClipContext(eye, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, m.player));
                                    if (hit.getType() == HitResult.Type.BLOCK && m.level.getBlockEntity(hit.getBlockPos()) instanceof BETiles)
                                        return point;
                                }
                            throw new AssertionError("no visible tile");
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });
                    use(new Vec3(eye.x, Y, eye.z), target);
                    c.takeScreenshot("st-premade-" + id);
                    check(screenOpen(), "no screen");
                    check(onPlayer(p -> p.containerMenu != p.inventoryMenu), "no menu on the server");
                    escape();
                });
        }
        step("premade sensors follow the time of day", () -> {
            for (String id : List.of("daylight_sensor4", "clock_sensor4", "clock_sensor16")) {
                BlockPos st = premadeSpot(ids.indexOf(id));
                s.runCommand("time set 30000");
                c.waitTicks(10);
                int noon = server(l -> byId(l, st, id).getInput(0).getState().number());
                s.runCommand("time set 42000");
                c.waitTicks(10);
                int night = server(l -> byId(l, st, id).getInput(0).getState().number());
                System.out.println("LTTEST sensor " + id + " noon=" + noon + " midnight=" + night);
                check(noon != night, id + " does not change");
            }
            s.runCommand("time set noon");
        });
    }

    // ---------------- save & reload ----------------
    static String premadeSnapshot(Level l) {
        StringBuilder r = new StringBuilder();
        for (int i = 0; i < LittlePremadeRegistry.types().size(); i++)
            for (LittleStructure x : all(l, premadeSpot(i))) {
                r.append(premadeSpot(i).toShortString()).append(' ').append(x.type.id);
                if (x instanceof LittleStructureBuilder builder)
                    r.append(' ').append(builder.inventory.getItem(0));
                r.append('\n');
            }
        return r.toString();
    }
    static String snapshot(Level l) {
        StringBuilder r = new StringBuilder();
        for (BlockPos st : List.of(AXIS, SLIDING, ADVANCED, ACTIVATOR, LADDER, CHAIR, BED, STORAGE, HOLDER, LIGHT, NOCLIP, MESSAGE, EXAMPLE_DOOR, CIRCUIT, SIGNAL_DOOR, DISPLAY)) {
            List<String> parts = new ArrayList<>();
            for (LittleStructure x : all(l, st)) {
                String d = x.type.id;
                if (x instanceof LittleStateStructure<?> door)
                    d += ":" + door.currentIndex();
                if (x instanceof LittleLight light)
                    d += ":" + light.getOutput(0).getState().any();
                if (x instanceof LittleItemHolder holder)
                    d += ":" + holder.stack;
                if (x instanceof LittleStorage storage && storage.inventory != null && !l.isClientSide()) {
                    for (int i = 0; i < storage.inventory.getContainerSize(); i++)
                        if (!storage.inventory.getItem(i).isEmpty())
                            d += ":" + storage.inventory.getItem(i);
                }
                parts.add(d);
            }
            Collections.sort(parts);
            r.append(st.toShortString()).append(" tiles=").append(tiles(l, st)).append(" anim=").append(animations(l, st)).append(' ').append(parts).append('\n');
        }
        return r.toString();
    }

    public void runTest(ClientGameTestContext context) {
        c = context;
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> MESSAGES.add(message.getString()));
        TestWorldSave save;
        String[] before = new String[3];
        try (TestSingleplayerContext world = c.worldBuilder().create()) {
            w = world;
            s = world.getServer();
            save = world.getWorldSave();
            s.runCommand("difficulty peaceful");
            s.runCommand("time set noon");
            s.runCommand("gamerule advance_time false");
            s.runCommand("gamemode creative @a");
            s.runCommand("forceload add -16 -16 95 95");
            c.waitTicks(20);
            doors();
            examples();
            ladder();
            chair();
            bed();
            storage();
            itemHolder();
            light();
            noclip();
            message();
            circuits();
            premades();
            // Everything is on disk now, the following changes have to mark their chunks by themselves
            s.runCommand("save-all flush");
            c.waitTicks(40);
            step("change state before saving", () -> {
                hold(ItemStack.EMPTY);
                click(LIGHT, 8, 4, 0);
                click(AXIS, 8, 8, 0);
                hold(new ItemStack(Items.APPLE));
                holderClick();
                c.waitTicks(30);
                s.runOnServer(m -> get(m.overworld(), STORAGE, LittleStorage.class).inventory.setItem(3, new ItemStack(Items.GOLD_INGOT, 7)));
                s.runOnServer(m -> {
                    for (int i = 0; i < LittlePremadeRegistry.types().size(); i++) {
                        LittleStructureBuilder builder = find(m.overworld(), premadeSpot(i), LittleStructureBuilder.class);
                        if (builder != null) {
                            builder.inventory.setItem(0, new ItemStack(Items.STICK, 3));
                            builder.updateStructure();
                        }
                    }
                });
                c.waitTicks(10);
            });
            step("snapshot", () -> {
                go(new Vec3(30, Y + 8, -8), new Vec3(30, Y, 14));
                c.waitTicks(10);
                before[0] = server(StructureTest::snapshot);
                before[1] = client(StructureTest::snapshot);
                before[2] = server(StructureTest::premadeSnapshot);
                System.out.println("LTTEST before save\n" + before[0] + "LTTEST before save client\n" + before[1] + "LTTEST premades before\n" + before[2]);
                c.takeScreenshot("st-before-save");
            });
        }
        try (TestSingleplayerContext world = save.open()) {
            w = world;
            s = world.getServer();
            c.waitTicks(60);
            world.getConnection().waitForChunksRender();
            step("structures survive reload", () -> {
                go(new Vec3(30, Y + 8, -8), new Vec3(30, Y, 14));
                c.waitTicks(40);
                String server = server(StructureTest::snapshot), client = client(StructureTest::snapshot);
                c.takeScreenshot("st-reloaded");
                System.out.println("LTTEST after reload server\n" + server);
                System.out.println("LTTEST after reload client\n" + client);
                String premade = server(StructureTest::premadeSnapshot);
                System.out.println("LTTEST premades after\n" + premade);
                check(premade.equals(before[2]), "premades differ");
                check(server.equals(before[0]), "server differs");
                check(client.equals(before[1]), "client differs");
            });
            s.runCommand("gamemode creative @a");
            step("after reload: close axis door", () -> {
                hold(ItemStack.EMPTY);
                clickAnimation(AXIS);
                c.waitTicks(30);
                both("closed", l -> doorState(l, AXIS), "axis:0");
                both("animations", l -> animations(l, AXIS), 0);
            });
            step("after reload: light off", () -> {
                hold(ItemStack.EMPTY);
                click(LIGHT, 8, 4, 0);
                c.waitTicks(15);
                both("off", l -> lit(l, LIGHT), false);
                both("block light off", l -> l.getBrightness(LightLayer.BLOCK, LIGHT), 0);
            });
            doorCycle("sliding-reloaded", SLIDING, "sliding:0", "sliding:1", true, 8, 8, 0);
            step("after reload: activator", () -> {
                click(ACTIVATOR, 16, 33, 0);
                c.waitTicks(50);
                both("open", l -> doorState(l, ACTIVATOR), "activator:1 axis:1 axis:1");
            });
            circuitCycle("after reload", CIRCUIT);
            step("after reload: redstone into the signal converter", () -> {
                BlockPos st = REDSTONE_IN;
                both("lamp still on", l -> litAt(l, st.offset(2, 0, 0)), true);
                s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 2) + " air");
                c.waitTicks(30);
                both("lamp off", l -> litAt(l, st.offset(2, 0, 0)), false);
                s.runCommand("setblock " + st.getX() + " " + st.getY() + " " + (st.getZ() - 2) + " redstone_block");
                c.waitTicks(30);
                both("lamp on", l -> litAt(l, st.offset(2, 0, 0)), true);
            });
            step("after reload: signal converter into redstone", () -> {
                BlockPos st = KEPT_OUT;
                go(new Vec3(st.getX() + 0.5, Y, st.getZ() - 1.5), Vec3.atCenterOf(st));
                c.waitTicks(10);
                // a block update next to the lamp makes it ask the converter for its power again
                String above = (st.getX() + 2) + " " + (st.getY() + 1) + " " + (st.getZ() + 1);
                s.runCommand("setblock " + above + " stone");
                c.waitTicks(10);
                s.runCommand("setblock " + above + " air");
                c.waitTicks(10);
                check(server(l -> redstoneLit(l, st)), "the converter lost its power");
                hold(ItemStack.EMPTY);
                click(st, 8, 6, 0);
                c.waitTicks(20);
                check(server(l -> !redstoneLit(l, st)), "redstone lamp stays on");
                click(st, 8, 6, 0);
                c.waitTicks(20);
                check(server(l -> redstoneLit(l, st)), "redstone lamp stays off");
            });
            step("after reload: storage opens with its content", () -> {
                hold(ItemStack.EMPTY);
                click(STORAGE, 8, 8, 0);
                check(screenOpen(), "no screen");
                escape();
            });
            bedSleep("after reload");
            bedRespawn("after reload");
        }
        System.out.println("LTTEST structures done, failures: " + fails);
    }
}
