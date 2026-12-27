package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * Builds from the old world (docs/falling-builds.md), tried on the towns' own buildings: marking and copying one, copying
 * it again when anybody goes to the End, what is left of each after the fall, and it coming down once for its owner.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BuildGameTests {
    private BuildGameTests() {}

    private static final List<String> TOWN = List.of("houses/bungalow_brick", "houses/foursquare_tan", "houses/porch_house_blue", "houses/rowhouse_red", "houses/walkup_tan",
            "shops/diner", "shops/hotel", "shops/books", "shops/garage", "civic/church", "civic/town_hall", "civic/police_station",
            "landmarks/observatory", "landmarks/water_tower", "landmarks/radio_telescope");
    private static int plot;

    /** A town building stood on a lawn of its own, five blocks of land under it. */
    record Stood(ServerLevel level, BlockPos min, BlockPos max) {
        BuildCopy copy() { return BuildCopy.take(level, min, max); }
    }

    static Stood stand(ServerLevel level, String name, BlockPos at) {
        Blueprint print = Blueprint.load("town/" + name);
        int w = print.width(), d = print.depth(), h = print.height();
        BlockPos min = at.offset(-2, -5, -2), max = at.offset(Math.min(w + 1, 61), Math.min(h, 58), Math.min(d + 1, 61));
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) level.getChunk(x, z);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            int y = p.getY() - at.getY();
            level.setBlock(p, (y >= 0 ? Blocks.AIR : y == -1 ? Blocks.GRASS_BLOCK : y > -4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        print.place(level, at, Rotation.NONE);
        return new Stood(level, min, max);
    }

    private static BlockPos plot() { return new BlockPos(9000 + 128 * plot++, 80, 9000); }

    private static void clean(GameTestHelper h) {
        var server = h.getLevel().getServer();
        for (Builds.Build b : Builds.get(server).all()) BuildAdmin.remove(server, b.name);
        BuildFalls.cancel();
    }

    /** {@code p} (whom the End's tests make in the End) stands by it. */
    private static void there(ServerPlayer p, Stood s) {
        p.teleportTo(s.level, s.min.getX() + .5, s.min.getY() + 5, s.min.getZ() + .5, 0, 0);
        // (A fake player's connection never moves it.)
        p.setPos(s.min.getX() + .5, s.min.getY() + 5, s.min.getZ() + .5);
    }

    private static Builds.Build keep(Stood s, String name, ServerPlayer... owners) {
        Builds.Build b = new Builds.Build(name, s.level.dimension(), s.min, s.max);
        for (ServerPlayer p : owners) b.owners.put(p.getUUID(), p.getGameProfile().getName());
        Builds.get(s.level.getServer()).put(b);
        BuildKeeper.read(s.level.getServer(), s.level, b, "test");
        return b;
    }

    // ------------------------------------------------------------------

    /** A copy is the build: every block of it, what its signs say, what is in its chests; and it reads back from its file the same. */
    @GameTest(template = "rewind_empty", batch = "builds_copy", timeoutTicks = 200)
    public static void aCopyHasEveryBlockAndWhatIsInThem(GameTestHelper h) {
        clean(h);
        Stood s = stand(h.getLevel(), "houses/porch_house_blue", plot());
        BlockPos chest = s.min.offset(1, 5, 1), sign = s.min.offset(3, 5, 1), wall = s.max.offset(-1, 0, -1).atY(s.min.getY() + 5);
        s.level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
        ((ChestBlockEntity) s.level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.NETHERITE_INGOT, 64));
        // Loot nobody has opened stays loot, where it is.
        s.level.setBlock(chest.above(2), Blocks.BARREL.defaultBlockState(), 2);
        ((RandomizableContainerBlockEntity) s.level.getBlockEntity(chest.above(2))).setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON, 5);
        s.level.setBlock(sign, Blocks.OAK_SIGN.defaultBlockState(), 2);
        SignBlockEntity written = (SignBlockEntity) s.level.getBlockEntity(sign);
        written.setText(written.getFrontText().setMessage(1, Component.literal("Sunday lunch")), true);
        // A stone wall somebody built on the grass is theirs, not the hill's.
        for (int y = 0; y < 3; y++) s.level.setBlock(wall.above(y), Blocks.STONE.defaultBlockState(), 2);
        BuildCopy copy = s.copy();
        int same = 0;
        for (BlockPos p : BlockPos.betweenClosed(s.min, s.max)) {
            BlockPos o = p.subtract(s.min);
            BlockState is = s.level.getBlockState(p), was = copy.state(o.getX(), o.getY(), o.getZ());
            h.assertTrue(is == was || is.isAir() && was.isAir(), "The copy has " + was + " where " + is + " stands");
            same++;
        }
        BlockPos w = wall.subtract(s.min), g = s.min.offset(0, 4, 0).subtract(s.min);
        for (int y = 0; y < 3; y++) h.assertTrue(copy.built(copy.index(w.getX(), w.getY() + y, w.getZ())), "A stone wall on the grass is part of the build");
        h.assertTrue(copy.ground.get(copy.index(g.getX(), g.getY(), g.getZ())) && copy.ground.get(copy.index(0, 0, 0)), "The lawn and the rock under it are only ground");
        String saved = copy.save().toString();
        h.assertTrue(saved.contains("netherite_ingot") && saved.contains("Sunday lunch"), "What is in the chest and what the sign says are in the copy");
        h.assertTrue(!saved.contains("simple_dungeon") && ((RandomizableContainerBlockEntity) s.level.getBlockEntity(chest.above(2))).getLootTable() != null, "Unopened loot isn't, and is still unopened");
        BuildCopy back = BuildCopy.load(copy.save());
        h.assertTrue(back != null && back.save().equals(copy.save()), "It reads back the same");
        // A block of a mod taken out since: air.
        CompoundTag gone = copy.save();
        for (var t : gone.getList("palette", 10)) if (((CompoundTag) t).getString("Name").equals("minecraft:chest")) ((CompoundTag) t).putString("Name", "nosuchmod:machine");
        BuildCopy without = BuildCopy.load(gone);
        BlockPos c = chest.subtract(s.min);
        h.assertTrue(without != null && !without.built(without.index(c.getX(), c.getY(), c.getZ())) && without.blocks() == copy.blocks() - countOf(copy, Blocks.CHEST), "A missing mod's block isn't there any more");
        // How long the server stops for the biggest box that is read all at once.
        long[] took = new long[5];
        for (int i = 0; i < took.length; i++) { long from = System.nanoTime(); BuildCopy.take(s.level, s.min, s.min.offset(63, 63, 63)); took[i] = System.nanoTime() - from; }
        java.util.Arrays.sort(took);
        // And with a storage room in it: 1,000 full barrels.
        BlockPos room = plot();
        for (int i = 0; i < 1000; i++) {
            BlockPos at = room.offset(i % 10, i / 100, i / 10 % 10);
            s.level.setBlock(at, Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (int k = 0; k < 27; k++) ((Container) s.level.getBlockEntity(at)).setItem(k, new ItemStack(Items.COBBLESTONE, 64));
        }
        BuildCopy.take(s.level, room, room.offset(9, 9, 9));
        long from = System.nanoTime();
        BuildCopy full = BuildCopy.take(s.level, room, room.offset(9, 9, 9));
        long copied = System.nanoTime() - from;
        from = System.nanoTime();
        Wreck heap = Wreck.of(full, NewWorldGen.Rules.NONE, 1, 1);
        HeroesEvolved.LOGGER.info("BUILDS copied {} cells the same; a box 64 a side takes {} ms; 1,000 full barrels {} ms, their wreck {} ms, {} of {} stacks ash", same, took[2] / 100_000 / 10F,
                copied / 1_000_000, (System.nanoTime() - from) / 1_000_000, heap.inside.ash(), heap.inside.stacks());
        h.assertTrue(heap.inside.stacks() == 27_000 && heap.inside.ash() == 13_500, "Every barrel of a storage room comes: " + heap.inside);
        h.succeed();
    }

    private static int countOf(BuildCopy copy, Block block) { int n = 0; for (int i = 0; i < copy.size(); i++) if (copy.state(i).is(block)) n++; return n; }

    /** One player going to the End is enough: every build is copied as it stands then, wherever it is, loaded or not; another world doesn't count. */
    @GameTest(template = "rewind_empty", batch = "builds_end", timeoutTicks = 600)
    public static void onePlayerGoingToTheEndCopiesEveryBuildAgain(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        Stood near = stand(h.getLevel(), "houses/bungalow_brick", plot()), away = stand(h.getLevel(), "houses/rowhouse_red", plot().offset(4000, 0, 0));
        Builds.Build a = keep(near, "near", p), b = keep(away, "away");
        int blocks = a.blocks();
        // Built on since: a tower on one, and the other's roof is off.
        for (int y = 0; y < 5; y++) h.getLevel().setBlock(near.min.offset(1, 5 + y, 1), Blocks.BRICKS.defaultBlockState(), 2);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.NETHER));
        h.assertTrue(!BuildKeeper.busy() && BuildKeeper.get(server, "near").blocks() == blocks, "The Nether doesn't matter");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.END));
        h.assertTrue(BuildKeeper.busy(), "One player going to the End starts it");
        h.succeedWhen(() -> {
            h.assertTrue(!BuildKeeper.busy(), "Copying");
            BuildKeeper.unload();
            h.assertTrue(BuildKeeper.get(server, "near").blocks() == blocks + 5 && a.blocks() == blocks + 5, "The copy on disk has the new tower: " + BuildKeeper.get(server, "near").blocks() + " of " + (blocks + 5));
            h.assertTrue(b.line().contains("went to the End") && BuildKeeper.get(server, "away").blocks() == b.blocks(), "And so was the far one: " + b.line());
            clean(h);
            EndBattleGameTests.clean(h);
        });
    }

    /** If nothing is left of a build when it is copied again, the last copy stands. */
    @GameTest(template = "rewind_empty", batch = "builds_razed", timeoutTicks = 200)
    public static void aBuildRazedToTheGroundKeepsItsLastCopy(GameTestHelper h) {
        clean(h);
        Stood s = stand(h.getLevel(), "houses/bungalow_clay", plot());
        Builds.Build b = keep(s, "razed");
        int blocks = b.blocks();
        for (BlockPos p : BlockPos.betweenClosed(s.min.above(5), s.max)) s.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        // (Its floor may be sunk in the lawn: that goes too.)
        for (BlockPos p : BlockPos.betweenClosed(s.min, s.max.atY(s.min.getY() + 4))) s.level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        h.assertTrue(!BuildKeeper.read(s.level.getServer(), s.level, b, "test") && BuildKeeper.get(s.level.getServer(), "razed").blocks() == blocks, "The last copy stands");
        clean(h);
        h.succeed();
    }

    /** Every kind of town building breaks as it should: a little over half of it comes, most of that one piece, and nothing that mustn't. */
    @GameTest(template = "rewind_empty", batch = "builds_wreck", timeoutTicks = 400)
    public static void overHalfOfEveryTownBuildingComesThroughInPieces(GameTestHelper h) {
        clean(h);
        List<String> wrong = new java.util.ArrayList<>();
        for (String name : TOWN) {
            Stood s = stand(h.getLevel(), name, plot());
            BuildCopy copy = s.copy();
            Salvage.Count count = Salvage.count(copy, NewWorldGen.Rules.NONE);
            for (long seed = 1; seed <= 3; seed++) {
                Wreck w = Wreck.of(copy, NewWorldGen.Rules.NONE, seed, 1);
                float share = w.came() / (float) copy.blocks();
                int whole = connected(w), kept = keepsakes(w), had = 0;
                for (int i = 0; i < copy.size(); i++) if (copy.built(i) && Salvage.fate(copy.state(i), NewWorldGen.Rules.NONE) == Salvage.Fate.KEPT) had++;
                if (seed == 1) HeroesEvolved.LOGGER.info("BUILDS {}: {} | came {} of {} that could ({}% of it all), big {} (reach {}), small {}, loose {}, kept {} of {}", name, count.words(), w.came(), w.could,
                        Math.round(share * 100), w.big.size(), w.reach, w.small.size(), w.loose.size(), kept, had);
                String at = name + " (" + seed + "): ";
                if (share < .57F || share > .7F) wrong.add(at + "a little over half comes, not " + share);
                if (w.big.size() < w.came() * .4F || whole < w.big.size() * .85F) wrong.add(at + "one big piece holds together (" + whole + " of " + w.big.size() + " joined, of " + w.came() + ")");
                if (w.small.size() < 2 || w.loose.isEmpty()) wrong.add(at + "pieces and loose blocks lie round it: " + w.small.size() + " and " + w.loose.size());
                if (kept != had) wrong.add(at + "every sign, bed, banner and head comes: " + kept + " of " + had);
                for (BlockState b : all(w)) {
                    Salvage.Fate fate = Salvage.fate(b, NewWorldGen.Rules.NONE);
                    if (fate != Salvage.Fate.MAY && fate != Salvage.Fate.KEPT) wrong.add(at + b + " mustn't come (" + fate + ")");
                }
            }
        }
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    private static List<BlockState> all(Wreck w) {
        List<BlockState> out = new java.util.ArrayList<>();
        w.big.forEach(c -> out.add(c.state()));
        w.small.forEach(p -> p.cells().forEach(c -> out.add(c.state())));
        w.loose.forEach(l -> out.add(l.state()));
        return out;
    }

    private static int keepsakes(Wreck w) { return (int) all(w).stream().filter(b -> Salvage.fate(b, NewWorldGen.Rules.NONE) == Salvage.Fate.KEPT).count(); }

    /** The most of the big piece that hangs together (corners count: it broke, and its end dropped by a block). */
    private static int connected(Wreck w) {
        Set<BlockPos> left = new java.util.HashSet<>();
        w.big.forEach(c -> left.add(c.at()));
        int best = 0;
        while (!left.isEmpty()) {
            java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>(List.of(left.iterator().next()));
            left.remove(queue.peek());
            int n = 0;
            while (!queue.isEmpty()) {
                BlockPos p = queue.poll();
                n++;
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -2, -1), p.offset(1, 2, 1))) if (left.remove(q)) queue.add(q.immutable());
            }
            best = Math.max(best, n);
        }
        return best;
    }

    /** Fills a build with every kind of thing to keep things in; how many stacks of iron there are (each named, so none is like another). */
    private static int furnish(Stood s) {
        int iron = 0;
        BlockPos at = s.min.offset(0, 5, 0);
        for (int i = 0; i < 30; i++) {
            s.level.setBlock(at.offset(i % 2, i / 2 % 5, 0), (i % 3 == 0 ? Blocks.BARREL : i % 3 == 1 ? Blocks.TRAPPED_CHEST : Blocks.BLUE_SHULKER_BOX).defaultBlockState(), 2);
            for (int k = 0; k < 8; k++) ((Container) s.level.getBlockEntity(at.offset(i % 2, i / 2 % 5, 0))).setItem(k * 3, iron(iron++));
            if (i % 10 == 9) at = at.offset(0, 0, 1);
        }
        // A double chest, with a box in it that has things of its own; a relic; a gun.
        BlockPos two = s.max.offset(-3, 0, 0).atY(s.min.getY() + 5);
        s.level.setBlock(two, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
        s.level.setBlock(two.east(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
        List<ItemStack> held = new java.util.ArrayList<>();
        for (int k = 0; k < 10; k++) held.add(iron(iron++));
        held.add(new ItemStack(ModItems.HAITIAN_NECKLACE.get()));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(held));
        Container left = (Container) s.level.getBlockEntity(two), right = (Container) s.level.getBlockEntity(two.east());
        left.setItem(4, box);
        left.setItem(5, new ItemStack(ModItems.HIRO_SWORD.get()));
        right.setItem(0, new ItemStack(gun()));
        right.setItem(1, iron(iron++));
        right.setItem(2, EmergencyBand.radio());
        s.level.setBlock(two.west(), Blocks.FURNACE.defaultBlockState(), 2);
        ((Container) s.level.getBlockEntity(two.west())).setItem(1, iron(iron++));
        return iron;
    }

    private static ItemStack iron(int n) {
        ItemStack stack = new ItemStack(Items.IRON_INGOT, 1 + n % 64);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Iron " + n));
        return stack;
    }

    private static Item gun() { return BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("tacz")).findFirst().orElseThrow(); }

    private static final NewWorldGen.Rules NO_GUNS = new NewWorldGen.Rules(Set.of("tacz"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), true);

    private static int count(String in, String what) { return in.split(java.util.regex.Pattern.quote(what), -1).length - 1; }

    /** Every chest comes down, and half of all the stacks in them are ash, never more: a left-out mod's and a radio always, a box's by what is in it, and never a relic's copy. */
    @GameTest(template = "rewind_empty", batch = "builds_chests", timeoutTicks = 200)
    public static void everyChestComesWithHalfOfWhatItHeld(GameTestHelper h) {
        clean(h);
        for (String name : List.of("houses/bungalow_brick", "shops/hotel")) {
            Stood s = stand(h.getLevel(), name, plot());
            int iron = furnish(s), had = 0, all = iron + (EmergencyBand.radio().isEmpty() ? 1 : 2);
            BuildCopy copy = s.copy();
            String before = copy.save().toString();
            for (int i = 0; i < copy.size(); i++) if (copy.built(i) && Stores.is(copy.state(i))) had++;
            Salvage.Count count = Salvage.count(copy, NO_GUNS);
            h.assertTrue(count.stores() == had && count.stacks() == all && count.words().contains("50% of those turned to ash"), had + " stores: " + count.words());
            Set<String> lucky = new java.util.HashSet<>();
            for (long seed = 1; seed <= 4; seed++) {
                Wreck w = Wreck.of(copy, NO_GUNS, seed, 1);
                StringBuilder held = new StringBuilder();
                int[] came = new int[1];
                java.util.function.BiConsumer<BlockState, CompoundTag> see = (b, data) -> { if (Stores.is(b)) came[0]++; if (data != null) held.append(data); };
                w.big.forEach(c -> see.accept(c.state(), c.data()));
                w.small.forEach(p -> p.cells().forEach(c -> see.accept(c.state(), c.data())));
                w.loose.forEach(l -> see.accept(l.state(), l.data()));
                String in = held.toString();
                int kept = count(in, "minecraft:iron_ingot"), ash = count(in, "heroesevolved:ash");
                String at = name + " (" + seed + "): ";
                h.assertTrue(came[0] == had, at + "every one comes: " + came[0] + " of " + had);
                h.assertTrue(w.inside.stacks() == all && ash == all / 2 && ash == w.inside.ash() && kept == all - ash, at + "Half is ash: " + ash + " ash and " + kept + " iron of " + iron + ", a gun and a radio");
                h.assertTrue(!in.contains("tacz:") && !in.contains("simpleradio:") && !in.contains("hiro_sword") && !in.contains("haitian_necklace") && in.contains("minecraft:shulker_box"), at + "no gun, no radio, no second relic, and the box itself comes");
                lucky.add(in);
            }
            h.assertTrue(lucky.size() == 4 && copy.save().toString().equals(before), "Which ones is luck, and the copy itself is as it was");
        }
        h.succeed();
    }

    /** What the new world leaves out, does something, or is worth too much is never in it. */
    @GameTest(template = "rewind_empty", batch = "builds_salvage", timeoutTicks = 100)
    public static void whatTheNewWorldLeavesOutNeverComes(GameTestHelper h) {
        NewWorldGen.Rules none = NewWorldGen.Rules.NONE, some = new NewWorldGen.Rules(Set.of("tacz"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), true);
        Block gun = BuiltInRegistries.BLOCK.stream().filter(b -> BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("tacz")).findFirst().orElseThrow();
        h.assertTrue(Salvage.fate(gun.defaultBlockState(), some) == Salvage.Fate.LEFT_OUT, "A left-out mod's block");
        for (Block b : List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.FURNACE, Blocks.BARREL, Blocks.HOPPER, Blocks.SHULKER_BOX, Blocks.CHISELED_BOOKSHELF, Blocks.DECORATED_POT, Blocks.LECTERN))
            h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.KEPT, b + " comes with what is in it");
        for (Block b : List.of(Blocks.SPAWNER, Blocks.BEACON, Blocks.ENCHANTING_TABLE, Blocks.TRIAL_SPAWNER, Blocks.VAULT))
            h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.WORKS, b + " does something");
        for (Block b : List.of(Blocks.DIAMOND_BLOCK, Blocks.IRON_BLOCK, Blocks.GOLD_ORE, Blocks.ANCIENT_DEBRIS, Blocks.NETHERITE_BLOCK, Blocks.LODESTONE, Blocks.ENDER_CHEST, com.jayptucker.heroesevolved.registry.ModBlocks.CENTRIFUGE.get()))
            h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.ASH, b + " is worth too much");
        for (Block b : List.of(Blocks.BEDROCK, Blocks.BARRIER, Blocks.END_PORTAL_FRAME)) h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.LEFT_OUT, b + " can't be moved");
        for (Block b : List.of(Blocks.OAK_LEAVES, Blocks.WATER, Blocks.POPPY, Blocks.FIRE, Blocks.VINE)) h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.BURNT, b + " burns away");
        for (Block b : List.of(Blocks.OAK_SIGN, Blocks.OAK_WALL_HANGING_SIGN, Blocks.RED_BED, Blocks.BLUE_WALL_BANNER, Blocks.PLAYER_HEAD)) h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.KEPT, b + " always comes");
        for (Block b : List.of(Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.BELL, Blocks.LANTERN, Blocks.OAK_DOOR)) h.assertTrue(Salvage.fate(b.defaultBlockState(), none) == Salvage.Fate.MAY, b + " may come");
        h.succeed();
    }

    /** An empty hand marks corners only while marking; the box is saved for a player or for everyone, however big, and never empty. */
    @GameTest(template = "rewind_empty", batch = "builds_mark", timeoutTicks = 200)
    public static void anAdminMarksABuildWithAnEmptyHand(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        // (The test server gives operators no permissions of its own accord.)
        server.getPlayerList().getOps().add(new net.minecraft.server.players.ServerOpListEntry(p.getGameProfile(), 2, false));
        try {
            Stood s = stand(h.getLevel(), "shops/books", plot());
            there(p, s);
            h.assertTrue(!click(p, s.min, false), "Not marking: a click is a click");
            h.assertTrue(BuildMarking.toggle(p).contains("on"), "Marking");
            h.assertTrue(click(p, s.min, false) && click(p, s.max, true), "Both clicks only mark");
            BuildMarking.Marks m = BuildMarking.marks(p);
            h.assertTrue(s.min.equals(m.a) && s.max.equals(m.b), "The corners are where it was clicked");
            p.getInventory().setItem(p.getInventory().selected, new ItemStack(Items.STICK));
            h.assertTrue(!click(p, s.min.above(), false), "Something in hand works as ever");
            p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
            String said = BuildAdmin.save(p, "Books", List.of(p.getGameProfile()), false);
            Builds.Build b = Builds.get(server).get("books");
            h.assertTrue(b != null && b.owned(p.getUUID()) && b.blocks() > 100, said);
            h.assertTrue(BuildAdmin.save(p, "books", null, true).contains("everyone") && Builds.get(server).get("books").owners().isEmpty(), "Or everyone's");
            int blocks = Builds.get(server).get("books").blocks();
            BuildMarking.corner(p, s.min, false);
            BuildMarking.corner(p, s.min.offset(0, 1, 0), true);
            h.assertTrue(BuildAdmin.save(p, "books", null, false).contains("nothing but ground") && BuildKeeper.get(server, "books").blocks() == blocks, "An empty box changes nothing");
            // However far apart: only a box that can't even be counted is refused.
            BuildMarking.corner(p, s.min.offset(900, 60, -700), true);
            h.assertTrue(BuildMarking.wrong(BuildMarking.marks(p)) == null, "A box 900 long is a box");
            BuildMarking.corner(p, s.min.offset(40_000, 200, 40_000), true);
            h.assertTrue(BuildAdmin.save(p, "books", null, false).contains("can't be counted") && BuildKeeper.get(server, "books").blocks() == blocks, "Nor one as big as the world");
            h.assertTrue(BuildAdmin.save(p, "../evil", null, false).contains("letters"), "A name is a plain name");
        } finally {
            server.getPlayerList().deop(p.getGameProfile());
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** The commands an admin types: each does what it says, and one for a build there isn't says so. */
    @GameTest(template = "rewind_empty", batch = "builds_commands", timeoutTicks = 200)
    public static void theCommandsWork(GameTestHelper h) {
        clean(h);
        var server = h.getLevel().getServer();
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        Stood s = stand(h.getLevel(), "shops/diner", plot());
        there(p, s);
        try {
            BuildMarking.corner(p, s.min, false);
            BuildMarking.corner(p, s.max, true);
            h.assertTrue(run(p, "save diner everyone").contains("everyone"), "Saved for everyone");
            h.assertTrue(run(p, "save diner2 everyone").contains("overlaps diner") && run(p, "remove diner2").contains("Forgot"), "Told of two boxes over each other");
            h.assertTrue(run(p, "list").contains("diner"), "Listed");
            h.assertTrue(run(p, "show diner").contains("diner") && BuildMarking.marks(p).on, "Shown");
            h.assertTrue(run(p, "refresh").contains("Copying 1") && run(p, "refresh diner").contains("diner"), "Copied again");
            h.assertTrue(run(p, "again diner").contains("hasn't come down") && run(p, "refresh nothing").contains("no build called"), "What can't be done says so");
            // (Going to the End copies them again, so this one is forgotten while it waits to be.)
            p.teleportTo(server.getLevel(Level.END), 12.5, 66, .5, 0, 0);
            h.assertTrue(run(p, "tp diner").contains("diner") && p.level() == s.level, "Visited, from another world");
            h.assertTrue(run(p, "remove diner").contains("Forgot") && Builds.get(server).all().isEmpty() && BuildKeeper.get(server, "diner") == null, "Forgotten");
        } finally {
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** What {@code /heroesevolved builds <command>} says back to {@code p}, as an operator. */
    private static String run(ServerPlayer p, String command) {
        StringBuilder said = new StringBuilder();
        var listener = new net.minecraft.commands.CommandSource() {
            @Override public void sendSystemMessage(Component m) { said.append(m.getString()).append(' '); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        p.getServer().getCommands().performPrefixedCommand(new net.minecraft.commands.CommandSourceStack(listener, p.position(), p.getRotationVector(), p.serverLevel(), 2,
                p.getName().getString(), p.getDisplayName(), p.getServer(), p), "heroesevolved builds " + command);
        return said.toString();
    }

    /** Whether the click was taken as marking a corner. */
    private static boolean click(ServerPlayer p, BlockPos at, boolean second) {
        if (second) {
            var e = new PlayerInteractEvent.RightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, at, new net.minecraft.world.phys.BlockHitResult(at.getCenter(), Direction.UP, at, false));
            BuildMarking.right(e);
            return e.isCanceled();
        }
        var e = new PlayerInteractEvent.LeftClickBlock(p, at, Direction.UP, PlayerInteractEvent.LeftClickBlock.Action.START);
        BuildMarking.left(e);
        return e.isCanceled();
    }

    /** It comes down in the new world for whoever built it, once; never for someone who hasn't crossed, and never one that is everyone's. */
    // (The test server runs its ticks as fast as it can, and the new world's ground takes real seconds to make.)
    @GameTest(template = "rewind_empty", batch = "builds_fall", timeoutTicks = 40000)
    public static void aBuildComesDownOnceForWhoeverBuiltIt(GameTestHelper h) {
        clean(h);
        NewWorldGameTests.clean(h);
        var server = h.getLevel().getServer();
        ServerLevel world = NewWorld.world(server);
        ServerPlayer p = EndBattleGameTests.player(h, 5), stays = EndBattleGameTests.player(h, 5);
        Stood s = stand(h.getLevel(), "houses/porch_house_cream", plot()), hall = stand(h.getLevel(), "civic/church", plot());
        BlockPos sign = s.min.offset(1, 5, 1);
        s.level.setBlock(sign, Blocks.OAK_SIGN.defaultBlockState(), 2);
        Builds.Build b = keep(s, "home", p), shared = keep(hall, "church"), other = keep(hall, "theirs", stays);
        long now = server.overworld().getGameTime();
        BuildFalls.hurry(p);
        BuildFalls.hurry(stays);
        h.assertTrue(!BuildFalls.due(p, now), "Not while they are in the old world");
        NewWorldTestHelp.land(p, new BlockPos(300, 0, 300));
        BuildFalls.hurry(p);
        h.assertTrue(BuildFalls.due(p, now), "Theirs comes once they are there");
        h.assertTrue(!BuildFalls.due(stays, now) && !BuildFalls.due(p, now + 100_000), "Not for who stayed, and one at a time");
        boolean[] seen = new boolean[1];
        h.succeedWhen(() -> {
            // (The new world has nobody the server counts as online: its own clock still runs.)
            BuildFalls.Fall f = BuildFalls.last();
            h.assertTrue(f != null && f.build == b, "Looking for somewhere");
            if (!seen[0]) {
                seen[0] = true;
                double off = f.land.subtract(p.position()).horizontalDistance();
                h.assertTrue(f.level == world && off >= BuildFalls.NEAR - 2, "In the new world, some way off: " + off);
            }
            h.assertTrue(b.fell(), "Falling");
            h.assertTrue(b.landed() != null && !shared.fell() && !other.fell(), "Only theirs came");
            int standing = 0, signs = 0;
            for (BlockPos q : f.set) { BlockState is = world.getBlockState(q); if (!is.isAir() && PlayerBuilt.is(world, q)) standing++; if (is.is(BlockTags.ALL_SIGNS)) signs++; }
            HeroesEvolved.LOGGER.info("BUILDS came down at {}: {} of {} set stand, {} came of {}, {} tries", b.landed(), standing, f.set.size(), f.wreck.came(), f.wreck.could, f.tries);
            h.assertTrue(standing >= f.wreck.came() * .8, "The wreck stands, marked as a player's: " + standing + " of " + f.wreck.came());
            h.assertTrue(signs == 1, "The sign came with it");
            BuildFalls.hurry(p);
            h.assertTrue(!BuildFalls.due(p, now + 200_000), "And it comes only once");
            clean(h);
            NewWorldGameTests.clean(h);
            EndBattleGameTests.clean(h);
        });
    }

    /** Five houses on one lawn: a build that is several, with nothing but ground between them. */
    private static Stood hamlet(ServerLevel level, BlockPos at) {
        BlockPos min = at.offset(0, -5, 0), max = at.offset(63, 40, 63);
        lawn(level, min, max, at.getY());
        for (int[] o : new int[][]{{2, 2}, {34, 2}, {2, 34}, {34, 34}}) {
            Blueprint print = Blueprint.load("town/houses/" + (o[0] == o[1] ? "porch_house_blue" : "foursquare_tan"));
            print.place(level, at.offset(o[0], 0, o[1]), Rotation.NONE);
        }
        return new Stood(level, min, max);
    }

    /** A keep as big as a box may be, four floors of it, on its lawn. */
    private static Stood keepOf(ServerLevel level, BlockPos at) {
        BlockPos min = at.offset(0, -4, 0), max = at.offset(63, 59, 63);
        lawn(level, min, max, at.getY());
        for (BlockPos p : BlockPos.betweenClosed(at.offset(4, 0, 4), at.offset(59, 55, 59))) {
            int x = p.getX() - at.getX(), y = p.getY() - at.getY(), z = p.getZ() - at.getZ();
            boolean wall = x < 6 || z < 6 || x > 57 || z > 57 || x == 31 || z == 31, floor = y % 9 == 0, door = y % 9 > 0 && y % 9 < 4 && (x % 14 == 9 || z % 14 == 9);
            if (floor || wall && !door) level.setBlock(p, (floor ? Blocks.OAK_PLANKS : (x + y + z) % 5 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return new Stood(level, min, max);
    }

    /** A flyer's home: six floors in the air with nothing between them, no two as high. */
    private static Stood islands(ServerLevel level, BlockPos at) {
        BlockPos min = at.offset(0, -4, 0), max = at.offset(47, 50, 31);
        lawn(level, min, max, at.getY());
        for (int i = 0; i < 6; i++) for (BlockPos p : BlockPos.betweenClosed(at.offset(i % 3 * 16, 12 + i * 5, i / 3 * 16), at.offset(i % 3 * 16 + 11, 15 + i * 5, i / 3 * 16 + 11)))
            level.setBlock(p, (p.getY() == at.getY() + 12 + i * 5 ? Blocks.QUARTZ_BLOCK : Blocks.GLASS).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return new Stood(level, min, max);
    }

    /** Those, copied: as much glass as anybody builds with. */
    static BuildCopy glassy(ServerLevel level) { return islands(level, plot()).copy(); }

    /** Somebody's garden house: as many leaves, flowers, machines and metal blocks as walls. */
    private static Stood garden(ServerLevel level, BlockPos at) {
        BlockPos min = at.offset(0, -4, 0), max = at.offset(31, 16, 31);
        lawn(level, min, max, at.getY());
        for (BlockPos p : BlockPos.betweenClosed(at.offset(4, 0, 4), at.offset(24, 7, 24))) {
            int x = p.getX() - at.getX(), y = p.getY() - at.getY(), z = p.getZ() - at.getZ();
            boolean wall = x == 4 || z == 4 || x == 24 || z == 24, floor = y == 0 || y == 7;
            BlockState s = floor ? Blocks.SPRUCE_PLANKS.defaultBlockState() : wall ? Blocks.BRICKS.defaultBlockState()
                    : y == 1 && x % 3 == 0 ? Blocks.ENCHANTING_TABLE.defaultBlockState() : y == 1 && z % 5 == 0 ? Blocks.IRON_BLOCK.defaultBlockState() : null;
            if (s != null) level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(2, 8, 2), at.offset(26, 9, 26))) level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return new Stood(level, min, max);
    }

    private static void lawn(ServerLevel level, BlockPos min, BlockPos max, int ground) {
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) level.getChunk(x, z);
        for (BlockPos p : BlockPos.betweenClosed(min, max))
            level.setBlock(p, (p.getY() >= ground ? Blocks.AIR : p.getY() == ground - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /**
     * What stands once each has really come down in the new world: at least half of every block it had, not counting the
     * charred ones. Only a build that is mostly what never comes keeps less, and then all of the rest of it comes.
     */
    @GameTest(template = "rewind_empty", batch = "builds_half", timeoutTicks = 200000)
    public static void atLeastHalfOfEveryBuildStandsAfterTheFall(GameTestHelper h) {
        clean(h);
        NewWorldGameTests.clean(h);
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        java.util.LinkedHashMap<String, BuildCopy> builds = new java.util.LinkedHashMap<>();
        builds.put("a house", stand(h.getLevel(), "houses/porch_house_blue", plot()).copy());
        builds.put("four houses", hamlet(h.getLevel(), plot()).copy());
        builds.put("a keep", keepOf(h.getLevel(), plot()).copy());
        builds.put("islands", islands(h.getLevel(), plot()).copy());
        builds.put("a garden house", garden(h.getLevel(), plot()).copy());
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(builds.keySet());
        NewWorldTestHelp.land(p, new BlockPos(300, 0, 300));
        BuildFalls.Fall[] now = new BuildFalls.Fall[1];
        String[] name = new String[1];
        List<String> wrong = new java.util.ArrayList<>();
        h.startSequence().thenWaitUntil(() -> {
            if (now[0] == null) {
                name[0] = todo.poll();
                BuildFalls.drop(p, builds.get(name[0]));
                now[0] = BuildFalls.newest();
            }
            h.assertTrue(BuildFalls.down(now[0]), name[0] + " is coming down");
            BuildCopy copy = now[0].copy;
            int stands = 0, burnt = 0;
            Set<Block> its = copy.palette.stream().map(BlockState::getBlock).collect(java.util.stream.Collectors.toSet());
            for (BlockPos q : now[0].set) { BlockState is = world.getBlockState(q); if (!is.isAir() && !is.is(Blocks.COARSE_DIRT) && !is.is(Blocks.GRAVEL)) { stands++; if (!its.contains(is.getBlock())) burnt++; } }
            Wreck w = now[0].wreck;
            HeroesEvolved.LOGGER.info("BUILDS HALF {}: {} blocks, {} could come, {} came (big {}, small {}, loose {}, reach {}), {} stand ({} charred, {} parts of ground): {}% of all of it", name[0], copy.blocks(), w.could, w.came(),
                    w.big.size(), w.small.stream().mapToInt(s -> s.cells().size()).sum(), w.loose.size(), w.reach, stands, burnt, now[0].set.size() - stands, Math.round(stands * 1000F / copy.blocks()) / 10F);
            if (stands - burnt < copy.blocks() * .5 && stands < w.could * .97) wrong.add(name[0] + ": " + stands + " of " + copy.blocks() + " stand, " + burnt + " of them charred");
            LandingGroundGameTests.Hang hang = LandingGroundGameTests.Hang.of(world, now[0]);
            HeroesEvolved.LOGGER.info("BUILDS HALF {} at {}, {} blocks off: {}", name[0], BlockPos.containing(now[0].land).toShortString(), Math.round(now[0].land.subtract(p.position()).horizontalDistance()), hang);
            if (hang.hangs() > hang.columns() / 100 || hang.loose() > 0) wrong.add(name[0] + " hangs in the air: " + hang);
            for (BlockPos q : now[0].set) if (!q.closerThan(BlockPos.containing(now[0].land).atY(q.getY()), now[0].round() + 4)) { wrong.add(name[0] + ": thrown past the ground it looked over, " + q); break; }
            now[0] = null;
            h.assertTrue(todo.isEmpty(), "More to come");
        }).thenExecute(() -> {
            clean(h);
            NewWorldGameTests.clean(h);
            EndBattleGameTests.clean(h);
            h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    /** A server stopping as one strikes finishes it, so nobody finds a hole and nothing in it. */
    @GameTest(template = "rewind_empty", batch = "builds_stop", timeoutTicks = 800)
    public static void aServerStoppingFinishesOneThatHasStruck(GameTestHelper h) {
        clean(h);
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        Stood s = stand(h.getLevel(), "houses/walkup_red", plot());
        furnish(s);
        BuildCopy copy = s.copy();
        Stood lawn = stand(h.getLevel(), "houses/bungalow_pine", plot().offset(0, 0, 600));
        there(p, lawn);
        h.getLevel().getChunk(lawn.min.offset(30, 0, -30));
        BuildFalls.Fall f = BuildFalls.dropAt(p, copy, Vec3.atBottomCenterOf(lawn.min.offset(30, 5, -30).atY(h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, lawn.min.getX() + 30, lawn.min.getZ() - 30))));
        h.succeedWhen(() -> {
            h.assertTrue(f.struck > 0, "In the sky");
            BuildFalls.stopping(null);
            h.assertTrue(BuildFalls.down(f) && f.set.size() > f.wreck.came() * .7, "All of it is set down at once: " + f.set.size() + " of " + f.wreck.came());
            int whole = 0, ash = 0, stores = 0;
            for (BlockPos q : f.stores) if (h.getLevel().getBlockEntity(q) instanceof Container c) {
                stores++;
                for (int k = 0; k < c.getContainerSize(); k++) {
                    ItemStack in = c.getItem(k);
                    if (in.is(ModItems.ASH.get())) ash++;
                    // (A box is counted by what is in it. The gun is a stack like any other here: the server's own rules keep guns.)
                    else if (!in.isEmpty() && !in.has(DataComponents.CONTAINER)) { whole++; if (!in.is(Items.IRON_INGOT)) HeroesEvolved.LOGGER.info("BUILDS a whole {} in {}", in, h.getLevel().getBlockState(q)); }
                    for (ItemStack boxed : in.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()) if (boxed.is(ModItems.ASH.get())) ash++; else whole++;
                }
            }
            HeroesEvolved.LOGGER.info("BUILDS {} chests and the like stand, {} stacks whole and {} ash in them, of {}", stores, whole, ash, f.wreck.inside);
            h.assertTrue(stores == f.stores.size() && stores >= 33, "The chests stand: " + stores + " of " + f.stores.size());
            h.assertTrue(ash == f.wreck.inside.ash() && whole + ash == f.wreck.inside.stacks(), "With what was in them: " + whole + " and " + ash + " ash of " + f.wreck.inside);
            clean(h);
            EndBattleGameTests.clean(h);
        });
    }

    /** The Halcyon Drift has her place long before she is built, and until then nothing in the land shows it: a build came down there, and she was built on top of it. */
    @GameTest(template = "rewind_empty", batch = "builds_ship", timeoutTicks = 200)
    public static void noBuildComesDownWhereTheShipWillLie(GameTestHelper h) {
        clean(h);
        ServerLevel world = com.jayptucker.heroesevolved.newworld.NewWorld.world(h.getLevel().getServer());
        BlockPos ship = new BlockPos(-7000, 70, 7000), clear = ship.offset(68, 0, 400);
        Runnable undo = com.jayptucker.heroesevolved.dungeon.SitingGameTests.given(h.getLevel().getServer(), ship);
        ServerPlayer p = EndBattleGameTests.player(h, 5);
        try {
            Stood s = stand(h.getLevel(), "houses/bungalow_pine", plot());
            there(p, new Stood(world, ship.offset(68, 0, 800), ship.offset(68, 0, 800)));
            BuildFalls.Fall f = BuildFalls.dropAt(p, s.copy(), Vec3.atBottomCenterOf(clear.offset(0, 0, 200)));
            h.assertTrue(f.level == world && BuildFalls.free(f, clear), "There is room for it, well clear of her");
            for (BlockPos at : new BlockPos[] {ship.offset(68, 0, 11), ship.offset(4, 0, 4), ship.offset(-10, 0, 11), ship.offset(68, 0, 30)})
                h.assertTrue(!BuildFalls.free(f, at), "Not on her, nor right beside her: " + at.subtract(ship));
        } finally {
            undo.run();
            clean(h);
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }
}
