package lttest;
import java.util.*;
import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.recipe.v1.ingredient.FabricIngredient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import team.creative.littletiles.common.item.ItemPremadeStructure;
import team.creative.littletiles.common.recipe.BlankOMaticRecipeRegistry;
import team.creative.littletiles.common.recipe.StructureIngredient;
import team.creative.littletiles.common.structure.registry.premade.LittlePremadeRegistry;
import team.creative.littletiles.common.structure.type.premade.LittleStructurePremade.LittlePremadeType;

/** Recipes, loot, creative tab and lang of the loaded game. */
public class DataTest implements FabricClientGameTest {
    int fails = 0;
    interface Step { void run() throws Throwable; }
    void step(String name, Step s) {
        try { s.run(); System.out.println("LTTEST ok   " + name); }
        catch (Throwable t) { fails++; System.out.println("LTTEST FAIL " + name + ": " + t); t.printStackTrace(System.out); }
    }
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static boolean ours(Identifier id) { return id.getNamespace().equals("littletiles"); }
    /** Item id, with the structure for premade stacks */
    static String name(ItemStack s) {
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return s.getItem() instanceof ItemPremadeStructure ? id + "/" + ItemPremadeStructure.getPremadeId(s) : id;
    }
    static ItemStack example(Ingredient i) {
        if (((FabricIngredient) (Object) i).getCustomIngredient() instanceof StructureIngredient s)
            return ItemPremadeStructure.of(s.structureType);
        return new ItemStack(i.items().findFirst().orElseThrow(() -> new AssertionError("empty ingredient")));
    }

    public void runTest(ClientGameTestContext c) {
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            TestServerContext s = w.getServer();
            c.waitTicks(10);
            Set<String> crafted = new TreeSet<>();
            step("recipes craft in a grid", () -> s.runOnServer(m -> {
                List<String> bad = new ArrayList<>();
                int n = 0;
                for (RecipeHolder<?> h : m.getRecipeManager().getRecipes()) {
                    if (!ours(h.id().identifier())) continue;
                    n++;
                    try {
                        int width = 3, height = 3;
                        List<ItemStack> grid = new ArrayList<>();
                        if (h.value() instanceof ShapedRecipe r) {
                            width = r.getWidth(); height = r.getHeight();
                            for (Optional<Ingredient> i : r.getIngredients()) grid.add(i.map(DataTest::example).orElse(ItemStack.EMPTY));
                        } else {
                            for (Ingredient i : ((CraftingRecipe) h.value()).placementInfo().ingredients()) grid.add(example(i));
                            while (grid.size() < 9) grid.add(ItemStack.EMPTY);
                        }
                        CraftingInput input = CraftingInput.of(width, height, grid);
                        var found = m.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, m.overworld());
                        check(found.isPresent(), "grid matches nothing");
                        check(found.get().id().equals(h.id()), "grid matches " + found.get().id().identifier());
                        ItemStack result = found.get().value().assemble(input);
                        crafted.add(name(result));
                        System.out.println("LTTEST recipe " + h.id().identifier().getPath() + " -> " + result.getCount() + "x " + name(result) + " " + result.getComponentsPatch());
                    } catch (Throwable t) { bad.add(h.id().identifier().getPath() + ": " + t.getMessage()); }
                }
                System.out.println("LTTEST recipes=" + n);
                check(n == 38 && bad.isEmpty(), n + " loaded, broken " + bad);
            }));
            step("blocks drop themselves", () -> s.runOnServer(m -> {
                List<String> none = new ArrayList<>();
                for (Block b : BuiltInRegistries.BLOCK) {
                    if (!ours(BuiltInRegistries.BLOCK.getKey(b))) continue;
                    var drops = Block.getDrops(b.defaultBlockState(), m.overworld(), new BlockPos(0, -60, 0), null);
                    if (drops.isEmpty()) none.add(BuiltInRegistries.BLOCK.getKey(b).getPath());
                }
                System.out.println("LTTEST blocks without drops: " + none);
                Collections.sort(none); // exactly the blocks the original ships no loot table for
                check(none.equals(List.of("arrow_input", "arrow_output", "cable_single", "missing", "tiles", "tiles_rendered", "tiles_ticking", "tiles_ticking_rendered")), none.toString());
            }));
            // the coloured blocks have no crafting recipe, the Blank-O-Matic makes them
            step("Blank-O-Matic makes the coloured blocks", () -> s.runOnServer(m -> {
                Set<Block> results = new HashSet<>();
                for (var r : BlankOMaticRecipeRegistry.all()) Collections.addAll(results, r.results);
                for (Block b : BuiltInRegistries.BLOCK) {
                    Identifier id = BuiltInRegistries.BLOCK.getKey(b);
                    if (ours(id) && id.getPath().startsWith("colored_") && b.asItem() != Items.AIR && !crafted.contains(id.getPath()))
                        check(results.contains(b), "no way to get " + id);
                }
                for (Block in : new Block[] { Blocks.COBBLESTONE, Blocks.STONE, Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.ANDESITE })
                    check(!BlankOMaticRecipeRegistry.getRecipe(new ItemStack(in)).isEmpty(), "nothing from " + in);
                check(BlankOMaticRecipeRegistry.getVolume(m.overworld(), new ItemStack(Items.BONE_MEAL)) == 4, "bone meal does not whiten");
                check(BlankOMaticRecipeRegistry.getVolume(m.overworld(), new ItemStack(Blocks.WOOL.white())) == 8, "wool does not whiten");
            }));
            step("creative tab and names", () -> c.runOnClient(m -> {
                CreativeModeTabs.tryRebuildTabContents(m.level.enabledFeatures(), true, m.level.registryAccess());
                CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.fromNamespaceAndPath("littletiles", "items"));
                List<String> untranslated = new ArrayList<>();
                Set<String> shown = new TreeSet<>();
                List<ItemStack> stacks = new ArrayList<>(tab.getDisplayItems());
                for (ItemStack i : stacks) shown.add(name(i));
                for (Item i : BuiltInRegistries.ITEM) if (ours(BuiltInRegistries.ITEM.getKey(i))) stacks.add(new ItemStack(i));
                for (LittlePremadeType t : LittlePremadeRegistry.types()) stacks.add(t.createItemStack());
                for (ItemStack i : stacks) {
                    if (name(i).equals("premade/")) continue; // a premade without a structure does not occur in game
                    String n = i.getHoverName().getString();
                    if (n.contains("littletiles.") || n.startsWith("item.") || n.startsWith("block.") || n.startsWith("structure.")) untranslated.add(name(i) + "=" + n);
                }
                if (tab.getDisplayName().getString().contains("littletiles")) untranslated.add("tab title");
                for (var k : m.options.keyMappings) if (k.getName().contains("little") || k.getName().startsWith("key.rotate")) {
                    if (!net.minecraft.locale.Language.getInstance().has(k.getName())) untranslated.add(k.getName());
                    if (k.getCategory().label().getString().startsWith("key.")) untranslated.add(k.getCategory().label().getString());
                }
                Set<String> all = new TreeSet<>();
                for (Item i : BuiltInRegistries.ITEM) if (ours(BuiltInRegistries.ITEM.getKey(i))) all.add(BuiltInRegistries.ITEM.getKey(i).getPath());
                Set<String> noRecipe = new TreeSet<>(all); noRecipe.removeAll(crafted);
                Set<String> notShown = new TreeSet<>(all); notShown.removeAll(shown);
                System.out.println("LTTEST tab=" + shown);
                System.out.println("LTTEST items without recipe: " + noRecipe);
                System.out.println("LTTEST items not in tab: " + notShown);
                System.out.println("LTTEST untranslated: " + new TreeSet<>(untranslated));
                check(shown.size() > 30, "tab has only " + shown);
                check(untranslated.isEmpty(), "untranslated " + new TreeSet<>(untranslated));
            }));
            step("tab screenshot", () -> {
                s.runCommand("gamemode creative @a"); c.waitTicks(5);
                c.getInput().pressKey(o -> o.keyInventory); c.waitTicks(10);
                c.runOnClient(m -> check(((FabricCreativeModeInventoryScreen) m.gui.screen()).setSelectedTab(
                        BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.fromNamespaceAndPath("littletiles", "items"))), "tab not selectable"));
                c.waitTicks(10); c.takeScreenshot("40-littletiles-tab"); c.setScreen(() -> null);
            });
        }
        System.out.println("LTTEST data done, failures: " + fails);
    }
}
