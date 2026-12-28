package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Other mods' stores after the fall ({@link Stores}). {@link #everyStoreThatIsInstalledComesDownWithWhatItHeld} tries every
 * one there is in this run: with a pack's jars in the run's {@code mods} folder, all of that pack's.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StoresGameTests {
    private static CompoundTag tag(String snbt) {
        try { return TagParser.parseTag(snbt); } catch (CommandSyntaxException bad) { throw new IllegalArgumentException(snbt, bad); }
    }

    private static CompoundTag burnt(String snbt, double share, NewWorldGen.Rules rules, long seed, Stores.Left left, GameTestHelper h) {
        CompoundTag t = tag(snbt);
        Stores.Left was = Stores.burn(List.of(t), share, rules, RandomSource.create(seed));
        h.assertTrue(was.equals(left), snbt + ": " + was + ", not " + left);
        return t;
    }

    /** What other mods save in ways of their own: a cell's hundred kinds of item burn by halves, and a drawer's three sizes of one lot together. */
    @GameTest(template = "rewind_empty", batch = "builds_stores")
    public static void aCellBurnsByHalvesAndACompactingDrawerAsOne(GameTestHelper h) {
        NewWorldGen.Rules none = NewWorldGen.Rules.NONE, noGuns = new NewWorldGen.Rules(Set.of("tacz"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), true);
        // AE2: the cell itself always comes; relics are taken out, a radio and a left-out mod's things are ash, fluids are let be.
        String cell = "{inv:{item0:{},item1:{id:\"minecraft:stick\",count:1,components:{\"ae2:storage_cell_inv\":[" + String.join(",", List.of(
                "{\"#\":5000000000L,\"#t\":\"ae2:i\",id:\"minecraft:stone\"}", "{\"#\":3L,\"#t\":\"ae2:i\",id:\"minecraft:dirt\"}", "{\"#\":1L,\"#t\":\"ae2:i\",id:\"minecraft:apple\"}",
                "{\"#\":1L,\"#t\":\"ae2:i\",id:\"heroesevolved:hiro_sword\"}", "{\"#\":1L,\"#t\":\"ae2:i\",id:\"tacz:modern_kinetic_gun\"}", "{\"#\":1000L,\"#t\":\"ae2:f\",id:\"minecraft:water\"}")) + "]}}}}";
        for (long seed = 1; seed < 9; seed++) {
            String in = burnt(cell, .5, noGuns, seed, new Stores.Left(4, 2), h).toString();
            h.assertTrue(in.contains("minecraft:stick") && in.contains("minecraft:water") && !in.contains("hiro_sword") && !in.contains("tacz") && in.split("heroesevolved:ash", -1).length == 3, in);
        }
        CompoundTag all = burnt(cell, 1, none, 1, new Stores.Left(4, 4), h).getCompound("inv").getCompound("item1").getCompound("components");
        h.assertTrue(all.getList("ae2:storage_cell_inv", 10).getCompound(0).getLong("#") == 64 && !all.toString().contains("minecraft:stone"), "Five billion stone leave a stack of ash: " + all);

        String storage = "{Drawers:{Count:200,Items:[{Conv:81,Item:{id:\"%1$s\",count:1},Slot:0b},{Conv:9,Item:{id:\"minecraft:iron_ingot\",count:7},Slot:1b},{Conv:1,Item:{id:\"minecraft:iron_nugget\",count:1},Slot:2b}]},Upgrades:[]}",
                functional = "{handler:{Amount:200,BigItems:{0:{Amount:81,Stack:{id:\"%1$s\",count:1}},1:{Amount:9,Stack:{id:\"minecraft:iron_ingot\",count:1}},2:{Amount:1,Stack:{id:\"minecraft:iron_nugget\",count:1}}},Parent:{id:\"%1$s\",count:1}},isVoid:0b}";
        for (String drawer : List.of(storage, functional)) {
            String iron = drawer.formatted("minecraft:iron_block");
            h.assertTrue(burnt(iron, .5, none, 1, new Stores.Left(1, 0), h).equals(tag(iron)), "One lot, and half of one is none: " + drawer);
            for (CompoundTag gone : List.of(burnt(iron, 1, none, 1, new Stores.Left(1, 1), h), burnt(drawer.formatted("tacz:modern_kinetic_gun"), 0, noGuns, 1, new Stores.Left(1, 1), h)))
                h.assertTrue(gone.toString().contains("heroesevolved:ash") && !gone.toString().contains("iron") && !gone.toString().contains("tacz") && !gone.toString().contains("81"), "All sizes of it: " + gone);
            String none2 = burnt(drawer.formatted("heroesevolved:hiro_sword"), .5, none, 1, new Stores.Left(0, 0), h).toString();
            h.assertTrue(!none2.contains("hiro_sword") && !none2.contains("iron") && !none2.contains("ash"), "No second sword: " + none2);
        }
        h.assertTrue(burnt(storage.formatted("minecraft:iron_block"), 1, none, 1, new Stores.Left(1, 1), h).equals(tag("{Drawers:{Count:64,Items:[{Conv:1,Item:{id:\"heroesevolved:ash\",count:1},Slot:0b}]},Upgrades:[]}")), "Storage Drawers' as it saves one lot itself");

        // Mekanism's QIO drives: three numbers for each kind.
        String drive = "{items:[{item:{id:\"minecraft:stick\",count:1,components:{\"mekanism:drive_contents\":[L;1L,2L,100L,3L,4L,50L,5L,6L,7L,8L,9L,1L],\"mekanism:drive_metadata\":{count:158L,types:4}}},slot:0b}]}";
        CompoundTag half = burnt(drive, .5, none, 3, new Stores.Left(4, 2), h).getList("items", 10).getCompound(0).getCompound("item").getCompound("components");
        long[] left = half.getLongArray("mekanism:drive_contents");
        h.assertTrue(left.length == 6 && half.getCompound("mekanism:drive_metadata").getInt("types") == 2 && half.getCompound("mekanism:drive_metadata").getLong("count") == left[2] + left[5], "Two of four are gone: " + half);
        h.assertTrue(!burnt(drive, 1, none, 3, new Stores.Left(4, 4), h).toString().contains("mekanism"), "An empty one is as good as new");
        h.succeed();
    }

    /** Stores with no way in from outside, filled as they save themselves. */
    private static final Map<String, String> SAVED = Map.of(
            "tacz:statue", "{Item:{id:\"minecraft:iron_pickaxe\",count:1}}",
            "tacz:gun_pegboard", "{Items:[{Slot:0b,Item:{id:\"minecraft:iron_pickaxe\",count:1}}]}",
            "tacz:glow_gun_pegboard", "{Items:[{Slot:0b,Item:{id:\"minecraft:iron_pickaxe\",count:1}}]}",
            "tacz:ammo_storage", "{Entries:[{Slot:0b,Count:500L,Stack:{id:\"tacz:ammo\",count:1,components:{\"minecraft:custom_data\":{AmmoId:\"tacz:9mm\"}}}}]}",
            "tacz:gun_display_case", "{Items:[{Slot:0b,Item:{id:\"minecraft:iron_pickaxe\",count:1}}]}",
            "functionalstorage:compacting_drawer", "{handler:{Amount:200,BigItems:{0:{Amount:81,Stack:{id:\"minecraft:iron_block\",count:1}},1:{Amount:9,Stack:{id:\"minecraft:iron_ingot\",count:1}},2:{Amount:1,Stack:{id:\"minecraft:iron_nugget\",count:1}}},Parent:{id:\"minecraft:iron_block\",count:1}}}",
            "ae2:drive", "{inv:{item0:{id:\"ae2:item_storage_cell_1k\",count:1,components:{\"ae2:storage_cell_inv\":[{\"#\":500L,\"#t\":\"ae2:i\",id:\"minecraft:stone\"},{\"#\":3L,\"#t\":\"ae2:i\",id:\"minecraft:dirt\"}]}}}}",
            "extendedae:ex_drive", "{inv:{item19:{id:\"ae2:item_storage_cell_1k\",count:1,components:{\"ae2:storage_cell_inv\":[{\"#\":500L,\"#t\":\"ae2:i\",id:\"minecraft:stone\"},{\"#\":3L,\"#t\":\"ae2:i\",id:\"minecraft:dirt\"}]}}}}",
            "refinedstorage:disk_drive", "{inv:{i3:{id:\"refinedstorage:1k_storage_disk\",count:1,components:{\"refinedstorage:storage_reference\":[I;1,2,3,4]}}}}");

    /** Set down with anything at all round them, every store there is stands, and has in it all that didn't burn. */
    @GameTest(template = "rewind_empty", batch = "builds_stores_hall", timeoutTicks = 400)
    public static void everyStoreThatIsInstalledComesDownWithWhatItHeld(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<BlockState> all = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) if (Salvage.fate(b.defaultBlockState(), NewWorldGen.Rules.NONE) == Salvage.Fate.KEPT && Stores.is(b.defaultBlockState())) all.add(b.defaultBlockState());
        for (String block : SAVED.keySet()) BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(block)).ifPresent(b -> h.assertTrue(all.contains(b.defaultBlockState()), block + " is a store"));
        // (30 by 30 of them to a hall.)
        for (int from = 0, hall = 0; from < all.size(); from += 900, hall++) hall(h, level, new BlockPos(9000 + 256 * hall, 80, 13000), all.subList(from, Math.min(all.size(), from + 900)));
        h.succeed();
    }

    private static void hall(GameTestHelper h, ServerLevel level, BlockPos at, List<BlockState> stores) {
        for (int x = -100; x <= 200; x += 16) for (int z = -100; z <= 200; z += 16) level.getChunk(at.offset(x, 0, z));
        BlockPos min = at.offset(-1, 0, -1), max = at.offset(60, 6, 60);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            int y = p.getY() - at.getY();
            level.setBlock(p, (y == 0 || y == 6 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        Map<String, Integer> had = new TreeMap<>(), came = new TreeMap<>();
        int stacks = 0;
        for (int i = 0; i < stores.size(); i++) {
            BlockState s = stores.get(i);
            BlockPos p = at.offset(2 * (i % 30), 1 + 2 * (i / 30 % 2), 2 * (i / 30));
            level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            BlockEntity be = level.getBlockEntity(p);
            if (be == null) { level.setBlock(p, Blocks.AIR.defaultBlockState(), 2); continue; }
            String name = name(s);
            fill(level, p, be, name);
            h.assertTrue(!SAVED.containsKey(name) || Stores.stacks(Stores.read(be, level.registryAccess()), NewWorldGen.Rules.NONE) > 0, name + " took what it was given");
            stacks += Stores.stacks(Stores.read(be, level.registryAccess()), NewWorldGen.Rules.NONE);
            had.merge(name, 1, Integer::sum);
        }
        Wreck w = Wreck.of(BuildCopy.take(level, min, max), NewWorldGen.Rules.NONE, 5, 1);
        h.assertTrue(w.inside.stacks() == stacks && w.inside.ash() == stacks / 2, "Half of " + stacks + " stacks burn: " + w.inside);
        List<Wreck.Cell> cells = new ArrayList<>(w.big);
        w.small.forEach(p -> cells.addAll(p.cells()));
        w.loose.forEach(l -> cells.add(new Wreck.Cell(BlockPos.ZERO, l.state(), l.data())));
        Map<String, Integer> kept = new TreeMap<>(), left = new TreeMap<>();
        for (Wreck.Cell c : cells) if (c.data() != null && Stores.is(c.state())) kept.merge(name(c.state()), Stores.stacks(c.data(), NewWorldGen.Rules.NONE), Integer::sum);

        BlockPos spot = at.offset(30, 0, 30);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-90, -4, -90), at.offset(150, 7, 150)))
            level.setBlock(p, (p.getY() < at.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        Set<BlockPos> stood = new HashSet<>();
        SetDown down = new SetDown(level, w, spot, new ArrayList<>(), stood);
        while (!down.step(1_000_000_000L)) { }
        List<String> empty = new ArrayList<>();
        for (BlockPos p : stood) {
            BlockEntity be = level.getBlockEntity(p);
            if (be == null) { empty.add(level.getBlockState(p) + " at " + p.toShortString()); continue; }
            came.merge(name(be.getBlockState()), 1, Integer::sum);
            left.merge(name(be.getBlockState()), Stores.stacks(Stores.read(be, level.registryAccess()), NewWorldGen.Rules.NONE), Integer::sum);
        }
        h.assertTrue(empty.isEmpty(), "Every one stands: " + empty);
        h.assertTrue(came.equals(had), "Every one came. Before: " + had + ". After: " + came);
        h.assertTrue(kept.values().stream().mapToInt(i -> i).sum() == stacks - w.inside.ash(), "Half of it came: " + kept);
        List<String> wrong = kept.keySet().stream().filter(n -> !kept.get(n).equals(left.get(n))).map(n -> n + ": " + left.get(n) + " of " + kept.get(n)).toList();
        h.assertTrue(wrong.isEmpty(), "All that didn't burn is in them, and nothing else: " + wrong);
    }

    /**
     * What is thrown furthest comes down where it will, now and then where somebody's sign has: a piece with a chest on it finds itself a place
     * beside it, a loose chest stands on top of it, and all of them are kept.
     */
    @GameTest(template = "rewind_empty", batch = "builds_stores_sign", timeoutTicks = 100)
    public static void aChestThatComesDownOnASignIsNotLost(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos spot = new BlockPos(12000, 80, 13000);
        for (BlockPos p : BlockPos.betweenClosed(spot.offset(-12, -4, -12), spot.offset(12, 7, 12)))
            level.setBlock(p, (p.getY() < spot.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        Wreck w = new Wreck();
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        String apple = "{id:\"minecraft:barrel\",Items:[{Slot:0b,id:\"minecraft:apple\",count:7}]}";
        for (int x : new int[] {-5, 5}) w.small.add(new Wreck.Piece(List.of(new Wreck.Cell(BlockPos.ZERO, Blocks.OAK_SIGN.defaultBlockState(), null)), x, 0));
        // One on a piece of its own, and one that lies loose; and a loose block, which doesn't fall over either.
        w.small.add(new Wreck.Piece(List.of(new Wreck.Cell(BlockPos.ZERO, barrel, tag(apple))), -5, 0));
        w.loose.add(new Wreck.Loose(barrel, 5, 0, tag(apple)));
        w.loose.add(new Wreck.Loose(Blocks.COBBLESTONE.defaultBlockState(), 5, 0, null));
        Set<BlockPos> stood = new HashSet<>();
        SetDown down = new SetDown(level, w, spot, new ArrayList<>(), stood);
        while (!down.step(1_000_000_000L)) { }
        for (int x : new int[] {-5, 5}) h.assertTrue(level.getBlockState(spot.offset(x, 0, 0)).is(Blocks.OAK_SIGN), "The sign stands: " + level.getBlockState(spot.offset(x, 0, 0)));
        BlockPos on = spot.offset(5, 1, 0);
        h.assertTrue(stood.contains(on) && apples(level, on), "and what was in the loose chest is on it: " + level.getBlockState(on));
        h.assertTrue(stood.stream().anyMatch(p -> !p.equals(on) && p.closerThan(spot.offset(-5, 0, 0), 5) && level.getBlockState(p.below()).is(Blocks.STONE) && apples(level, p)), "and the other's stands on the ground beside the other: " + stood);
        h.succeed();
    }
    private static boolean apples(ServerLevel level, BlockPos at) { return level.getBlockEntity(at) instanceof Container c && c.getItem(0).is(Items.APPLE) && c.getItem(0).getCount() == 7; }

    private static String name(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    private static void fill(ServerLevel level, BlockPos at, BlockEntity be, String name) {
        if (SAVED.get(name) instanceof String saved) { be.loadWithComponents(tag(saved), level.registryAccess()); return; }
        List<ItemStack> in = List.of(new ItemStack(Items.IRON_INGOT, 7), new ItemStack(Items.COBBLESTONE, 7), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.APPLE, 7));
        if (be instanceof Container c) { for (int i = 0; i < c.getContainerSize() && i < in.size(); i++) if (c.canPlaceItem(i, in.get(i))) c.setItem(i, in.get(i)); return; }
        for (ItemStack stack : in) for (Direction d : new Direction[]{null, Direction.UP, Direction.NORTH}) {
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, be.getBlockState(), be, d);
            for (int i = 0; handler != null && i < handler.getSlots() && !stack.isEmpty(); i++) stack = handler.insertItem(i, stack, false);
        }
    }
}
