package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.PlayerHomesTestSupport;
import com.jayptucker.heroesevolved.village.TownVillage;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The new world's towns (docs/the-new-world.md, "Towns"): their plans, where they may stand, and that one placed in the
 * world is a village like any other, with its board in its hall and its growth on its own empty lots.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TownGameTests {
    private TownGameTests() {}

    /** The plan lays lots out by each design's footprint, so a redrawn building has to change it there too. */
    @GameTest(template = "rewind_empty", batch = "town.designs", timeoutTicks = 100)
    public static void everyBuildingIsTheSizeThePlanLeavesForIt(GameTestHelper h) {
        for (TownPlan.Design d : TownPlan.designs()) {
            var t = h.getLevel().getStructureManager().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "town/" + d.id())).orElse(null);
            h.assertTrue(t != null, "A template for " + d.id());
            h.assertTrue(t.getSize().getX() == d.wide() && t.getSize().getZ() == d.deep(), d.id() + " is " + t.getSize() + ", planned as " + d);
        }
        h.succeed();
    }

    /**
     * Every building, by itself: each room can be walked to from the street, each door opens onto a floor, nothing hangs in
     * the air, and nowhere indoors is dark enough for monsters. Faults are named by their place on the building's drawing.
     */
    @GameTest(template = "rewind_empty", batch = "town.rooms", timeoutTicks = 1200)
    public static void everyRoomCanBeReachedAndIsLit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        java.util.Map<TownPlan.Design, BlockPos> stand = new java.util.LinkedHashMap<>();
        int i = 0;
        for (TownPlan.Design d : TownPlan.designs()) {
            BlockPos at = new BlockPos(12000 + 48 * (i % 6), -61, 12000 + 48 * (i / 6));
            i++;
            ChunkPos.rangeClosed(new ChunkPos(at.offset(-4, 0, -4)), new ChunkPos(at.offset(36, 0, 36))).forEach(c -> level.setChunkForced(c.x, c.z, true));
            Blueprint.load("town/" + d.id()).place(level, at, Rotation.NONE);
            stand.put(d, at);
        }
        h.runAfterDelay(60, () -> {
            List<String> wrong = new ArrayList<>();
            stand.forEach((d, at) -> {
                var found = TownAudit.of(level, d, at);
                found.forEach((kind, places) -> places.forEach(p -> { wrong.add(kind + ": " + p); System.out.println("TOWN ROOMS " + kind + ": " + p); }));
                ChunkPos.rangeClosed(new ChunkPos(at.offset(-4, 0, -4)), new ChunkPos(at.offset(36, 0, 36))).forEach(c -> level.setChunkForced(c.x, c.z, false));
            });
            h.assertTrue(wrong.isEmpty(), wrong.size() + " faults: " + wrong.stream().limit(6).toList());
            h.succeed();
        });
    }

    /** No lot is laid over the WELCOME signs at the ends of main street, nor over the ground they are read across. */
    private static void signsStandClear(GameTestHelper h, String what, TownPlan p) {
        for (TownPlan.Welcome w : p.welcomes()) for (int i = -2; i <= 2; i++) for (int out = 0; out <= 4; out++) {
            BlockPos at = w.foot().relative(w.facing().getClockWise(), i).relative(w.facing(), out), in = p.in(at.getX(), at.getZ());
            for (TownPlan.Lot l : p.lots()) h.assertTrue(!l.rect().holds(in.getX(), in.getZ()), what + ": " + l + " stands where the town's sign does");
        }
    }

    /** On level and on rolling land: nothing overlaps, everything stays in reach of its start, and it has what a town needs. */
    @GameTest(template = "rewind_empty", batch = "town.plans", timeoutTicks = 200)
    public static void plansFitTogetherOnAnyLand(GameTestHelper h) {
        TownPlan.Land flat = (x, z) -> 70, hills = (x, z) -> 80 + (int) Math.round(6 * Math.sin(x / 40.0) + 5 * Math.cos(z / 33.0));
        int drawn = 0, lanes = 0;
        for (int seed = 0; seed < 60; seed++) {
            TownPlan p = TownPlan.draw(seed * 700, -seed * 300, seed % 2 == 0 ? flat : hills, RandomSource.create(seed));
            if (p == null) { h.assertTrue(seed % 2 == 1, "Level land always suits a town (seed " + seed + ")"); continue; }
            drawn++;
            List<TownPlan.Rect> taken = new ArrayList<>(p.streets().stream().map(TownPlan.Street::rect).toList());
            for (TownPlan.Lot l : p.lots()) {
                for (TownPlan.Rect r : taken) {
                    boolean own = p.streets().stream().anyMatch(s -> s.rect() == r);
                    h.assertTrue(!l.rect().meets(r), "Seed " + seed + ": " + l + " overlaps " + (own ? "a street " : "a lot ") + r);
                }
                taken.add(l.rect());
                BoundingBox b = p.box(l.rect(), 0, 0);
                ChunkPos at = new ChunkPos(new BlockPos(seed * 700, 0, -seed * 300));
                for (int x : new int[] {b.minX(), b.maxX()}) for (int z : new int[] {b.minZ(), b.maxZ()})
                    h.assertTrue(at.getChessboardDistance(new ChunkPos(new BlockPos(x, 0, z))) <= 8, "Seed " + seed + ": " + l + " is too far out for its chunks to find it");
            }
            for (TownPlan.Design d : List.of(TownPlan.HALL, TownPlan.GREEN))
                h.assertTrue(p.lots().stream().filter(l -> l.design() == d).count() == 1, "Seed " + seed + ": one " + d.id());
            long homes = p.lots().stream().filter(l -> l.design() != null && l.design().id().startsWith("houses/")).count();
            h.assertTrue(homes >= 5 && !p.vacant().isEmpty(), "Seed " + seed + ": homes to live in (" + homes + ") and lots to build on (" + p.vacant().size() + ")");
            signsStandClear(h, "Seed " + seed, p);
            CompoundTag saved = p.save();
            h.assertTrue(saved.equals(TownPlan.load(saved).save()), "Saved with its structure and read back the same");
            // It can lay lanes when it fills up: each clear of all it has, with lots of its own, and never the same one twice.
            TownPlan big = p;
            for (TownPlan next; (next = big.grown(seed % 2 == 0 ? flat : hills)) != null; big = next, lanes++) {
                TownPlan.Street lane = next.streets().getLast();
                h.assertTrue(next.streets().size() == big.streets().size() + 1 && next.streets().size() <= 9 && next.vacant().size() >= big.vacant().size() + 2, "Seed " + seed + ": one lane more, with lots");
                h.assertTrue(next.streets().stream().anyMatch(lane::opensOff), "Seed " + seed + ": opening off a street it had");
                for (int i = 0; i < next.lots().size(); i++) {
                    TownPlan.Lot l = next.lots().get(i);
                    h.assertTrue(!l.rect().meets(lane.rect()), "Seed " + seed + ": " + l + " in the lane's way");
                    for (int j = Math.max(i + 1, big.lots().size()); j < next.lots().size(); j++) h.assertTrue(!l.rect().meets(next.lots().get(j).rect()), "Seed " + seed + ": lots overlap");
                }
            }
        }
        h.assertTrue(drawn >= 45, "Rolling hills suit most towns: " + drawn + " of 60");
        h.assertTrue(lanes >= drawn, "Most towns have room for a lane or more: " + lanes + " in " + drawn);
        // Main street cut short at both ends, the land beside it open: the side streets' houses reach past its ends.
        for (int seed = 0; seed < 60; seed++) {
            TownPlan p = TownPlan.draw(0, 0, (x, z) -> Math.abs(x) >= 60 && Math.abs(z) <= 3 || Math.abs(z) >= 60 && Math.abs(x) <= 3 ? TownPlan.Land.WATER : 70, RandomSource.create(seed));
            h.assertTrue(p != null, "A short main street is still a town (seed " + seed + ")");
            for (TownPlan next = p; next != null; next = next.grown(flat)) signsStandClear(h, "Short street, seed " + seed, next);
        }
        System.out.println("TOWN PLANS " + drawn + " of 60, " + lanes + " lanes");
        h.assertTrue(TownPlan.draw(0, 0, (x, z) -> x > 10 ? TownPlan.Land.WATER : 70, RandomSource.create(1)) == null, "Never in the water");
        h.succeed();
    }

    /** Towns are planned in the new world and nowhere else; they count as villages for everything that asks. */
    @GameTest(template = "rewind_empty", batch = "town.where", timeoutTicks = 100)
    public static void townsStandOnlyInTheNewWorld(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var sets = server.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        ResourceLocation towns = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "towns");
        h.assertTrue(sets.getHolder(towns).orElseThrow().is(NewWorld.ONLY_HERE), "On the list of the new world's own");
        ServerLevel there = NewWorld.world(server);
        h.assertTrue(there.getChunkSource().getGeneratorState().possibleStructureSets().stream().anyMatch(s -> s.is(towns)), "The new world has towns");
        h.assertTrue(server.overworld().getChunkSource().getGeneratorState().possibleStructureSets().stream().noneMatch(s -> s.is(towns)), "The old world has none");
        h.assertTrue(server.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(TownStructure.TOWN)
                .is(net.minecraft.tags.StructureTags.VILLAGE), "A town is a village to everything that asks");
        h.assertTrue(Villages.worlds(server).equals(List.of(server.overworld(), there)), "Villages live in both worlds");
        h.succeed();
    }

    /** A post office's keeper nobody has met is saved with nothing to sell: made up for them, their goods had a sea chart, and the server stood still while it looked for a monument. */
    @GameTest(template = "rewind_empty", batch = "town.keeper", timeoutTicks = 100)
    public static void aKeeperNobodyHasMetIsSavedWithNothingToSell(GameTestHelper h) {
        Villager who = EntityType.VILLAGER.create(h.getLevel());
        who.setPos(h.absoluteVec(new Vec3(3.5, 2, 3.5)));
        who.setVillagerData(who.getVillagerData().setProfession(Shops.Trade.POST.clothes).setLevel(2));
        who.addTag(Shops.Trade.POST.tag());
        try {
            h.getLevel().addFreshEntity(who);
            h.assertTrue(!who.saveWithoutId(new CompoundTag()).contains("Offers"), "Nothing is made up for them to sell");
        } finally { who.discard(); }
        h.succeed();
    }

    /** One placed on the flat test world: its bell, its people, its board in the hall, and a new house on an empty lot. */
    @GameTest(template = "rewind_empty", batch = "town.placed", timeoutTicks = 400)
    public static void aTownRunsFromItsHallAndBuildsOnItsEmptyLots(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos middle = new BlockPos(9000, 0, 9000);
        ChunkPos.rangeClosed(new ChunkPos(middle), 10).forEach(c -> level.getChunk(c.x, c.z));
        StructureStart town = place(level, middle);
        h.assertTrue(town.isValid(), "The flat world suits a town");
        TownPlan plan = TownGround.plan(town);
        BlockPos bell = plan.bell().atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, plan.bell().getX(), plan.bell().getZ()));
        for (int i = 0; i < 8 && !(level.getBlockState(bell).getBlock() instanceof BellBlock); i++) bell = bell.below();
        h.assertTrue(level.getBlockState(bell).getBlock() instanceof BellBlock, "The bell hangs in the middle of the green");
        h.assertTrue(TownStructure.planAt(level, bell) != null, "Its plan can be asked for at its bell");
        try {
            buildingsStandOnTheirLots(h, level, town, plan);
            treesOfTheNextChunkAreCut(h, level, town, plan);
            com.jayptucker.heroesevolved.compat.mca.McaCompatGameTests.arrive(100);
            TownPeople.check(h, level, bell, plan);
            TownVillage.check(h, level, bell, plan);
            streetsKeepAwayFromHomes(h, level, TownStructure.planAt(level, bell));
            var found = TownAudit.of(level, TownStructure.planAt(level, bell));
            found.keySet().removeIf(k -> k.startsWith("empty lot"));   // the ones it has built on since
            found.values().forEach(places -> places.removeIf(p -> p.startsWith("civic/town_hall: ")
                    && (p.contains("instead of air") || p.contains("dark_oak_planks instead of white_terracotta"))));   // its board, and the panels behind it
            found.values().removeIf(List::isEmpty);
            found.forEach((kind, places) -> places.forEach(p -> System.out.println("TOWN PLACED " + kind + ": " + p)));
            h.assertTrue(found.isEmpty(), "Nothing wrong with it, its new lane included: " + found);
        } finally {
            TownLanes.forget(level, plan);
            TownVillage.clean(level, bell);
        }
        h.succeed();
    }

    /** A new street is not laid by anybody's house, nor a building put on an empty lot by one (the user, December 27, 2026). */
    private static void streetsKeepAwayFromHomes(GameTestHelper h, ServerLevel level, TownPlan plan) {
        TownPlan next = plan.grown(TownLanes.land(level));
        h.assertTrue(next != null, "There is land for another street");
        BoundingBox lot = next.box(next.lots().getLast().rect(), 0, 0);
        BoundingBox home = PlayerHomesTestSupport.house(level, new BlockPos(lot.getCenter().getX(), 200, lot.getCenter().getZ()));
        try {
            TownPlan other = plan.grown(TownLanes.land(level));
            if (other != null) for (TownPlan.Lot l : other.lots().subList(plan.lots().size(), other.lots().size())) {
                BoundingBox box = other.box(l.rect(), 0, 0);
                h.assertTrue(!home.intersects(box.minX() - 23, box.minZ() - 23, box.maxX() + 23, box.maxZ() + 23), "Another street, away from them: " + box + " and " + home);
            }
        } finally { PlayerHomesTestSupport.clear(level, home); }
    }

    /** However the town and the lot are turned, a building fills its lot, and pruning trees took none of its own logs. */
    private static void buildingsStandOnTheirLots(GameTestHelper h, ServerLevel level, StructureStart town, TownPlan plan) {
        for (TownPlan.Lot l : plan.lots()) {
            if (l.design() == null) continue;
            BoundingBox lot = plan.box(l.rect(), l.ground(), l.ground());
            h.assertTrue(town.getPieces().stream().filter(p -> p instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece).map(p -> p.getBoundingBox())
                    .anyMatch(b -> b.minX() == lot.minX() && b.maxX() == lot.maxX() && b.minZ() == lot.minZ() && b.maxZ() == lot.maxZ() && b.minY() == l.ground()), "A building fills " + l);
            for (BlockPos cell : Blueprint.load("town/" + l.design().id()).statesMatching(s -> s.is(BlockTags.LOGS)).keySet()) {
                BlockPos at = cell.rotate(plan.turn(l)).offset(plan.origin(l));
                h.assertTrue(level.getBlockState(at).is(BlockTags.LOGS), l.design().id() + " kept its log at " + cell + ": " + level.getBlockState(at));
            }
        }
    }

    /** A tree planted in a later chunk leans over main street: that chunk's turn cuts it, and leaves the street's own trees. */
    private static void treesOfTheNextChunkAreCut(GameTestHelper h, ServerLevel level, StructureStart town, TownPlan plan) {
        TownPlan.Street main = plan.streets().getFirst();
        int logs = 0;
        for (int along = main.from() + 8; along <= main.to() - 8; along++) {
            BlockPos road = plan.at(along, 0).atY(main.height(along) / 2 + 2);
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                ChunkPos next = new ChunkPos(road.relative(d));
                if (next.equals(new ChunkPos(road))) continue;
                level.setBlock(road, Blocks.DARK_OAK_LOG.defaultBlockState(), 2);
                level.setBlock(road.above(), Blocks.DARK_OAK_LEAVES.defaultBlockState(), 2);
                chunk(level, town, next);
                h.assertTrue(level.isEmptyBlock(road) && level.isEmptyBlock(road.above()), "Cut out of the road at " + road.toShortString());
                logs++;
                break;
            }
            if (logs >= 4) break;
        }
        h.assertTrue(logs > 0, "Main street crosses a chunk's edge");
        int trees = 0;
        for (int along = main.from() + 6; along <= main.to() - 6; along++)
            for (int side : new int[] {-1, 1})
                if (level.getBlockState(plan.at(along, side * (TownPlan.MAIN + 1)).atY(Math.ceilDiv(main.height(along), 2) + 1)).is(BlockTags.LOGS)) trees++;
        h.assertTrue(trees >= 6, "Its own trees still line it: " + trees);
    }

    /**
     * Real towns on the new world's own land, walked from end to end ({@link TownAudit}): every room can be reached from
     * main street, every building stands as it was drawn, no street is blocked, hollow or stepped, no cliff or water is
     * left at the edges and no room is dark. One town in the suite; {@code HEROES_TOWNS=8} walks more, each from a different
     * part of the world, and lists everything it finds in the log ({@code TOWN AUDIT}).
     */
    @GameTest(template = "rewind_empty", batch = "town.audit", timeoutTicks = 12000)
    public static void aRealTownCanBeWalkedFromEndToEnd(GameTestHelper h) {
        ServerLevel level = NewWorld.world(h.getLevel().getServer());
        String many = System.getenv("HEROES_TOWNS");
        int towns = many == null ? 1 : Integer.parseInt(many);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(TownStructure.TOWN);
        List<String> wrong = new ArrayList<>();
        java.util.Set<Long> walked = new java.util.HashSet<>();
        structures(level, true);
        try {
        for (int i = 0; i < towns; i++) {
            long t = System.nanoTime();
            var at = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(structure), new BlockPos(5000 * i, 0, 3000 * (i % 3)), 40, false);
            System.out.println("TOWN AUDIT searched " + (System.nanoTime() - t) / 1_000_000 + " ms: " + (at == null ? "none" : at.getFirst().toShortString()));
            if (at == null || !walked.add(at.getFirst().asLong())) continue;
            ChunkPos middle = new ChunkPos(at.getFirst());
            StructureStart start = level.getChunk(middle.x, middle.z, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure.value());
            TownPlan plan = TownGround.plan(start);
            BoundingBox box = start.getBoundingBox();
            ChunkPos a = new ChunkPos(new BlockPos(box.minX() - 16, 0, box.minZ() - 16)), b = new ChunkPos(new BlockPos(box.maxX() + 16, 0, box.maxZ() + 16));
            var ticket = net.minecraft.server.level.TicketType.FORCED;
            ChunkPos.rangeClosed(a, b).forEach(c -> level.getChunkSource().addRegionTicket(ticket, c, 0, c));
            ChunkPos.rangeClosed(a, b).forEach(c -> level.getChunk(c.x, c.z));
            System.out.println("TOWN AUDIT generated by " + (System.nanoTime() - t) / 1_000_000 + " ms");
            String biome = level.getBiome(plan.bell().atY(plan.lots().getFirst().ground() + 1)).unwrapKey().map(k -> k.location().getPath()).orElse("?");
            var found = TownAudit.of(level, plan);
            System.out.println("TOWN AUDIT " + (i + 1) + " at " + plan.bell().toShortString() + " in " + biome + ": " + plan.lots().size() + " lots, "
                    + found.values().stream().mapToInt(List::size).sum() + " faults, " + (System.nanoTime() - t) / 1_000_000 + " ms");
            int lanes = 0;
            for (TownPlan next = plan; (next = next.grown(TownLanes.land(level))) != null; ) lanes++;
            System.out.println("TOWN AUDIT   " + plan.vacant().size() + " empty lots, room for " + lanes + " lanes; streets " + plan.streets().stream().map(s -> s.line() + ":" + s.from() + ".." + s.to()).toList());
            found.forEach((kind, places) -> {
                System.out.println("TOWN AUDIT   " + kind + ": " + places.size());
                places.stream().limit(many == null ? 4 : 12).forEach(p -> System.out.println("TOWN AUDIT     " + p));
                wrong.add(kind + " x" + places.size() + ": " + places.getFirst());
            });
            ChunkPos.rangeClosed(a, b).forEach(c -> level.getChunkSource().removeRegionTicket(ticket, c, 0, c));
        }
        } finally { structures(level, false); }
        h.assertTrue(!walked.isEmpty(), "There is a town within reach");
        h.assertTrue(wrong.isEmpty(), "Nothing wrong with it: " + wrong);
        h.succeed();
    }

    /**
     * What asks where towns stand looks for their starts no further off than {@link com.jayptucker.heroesevolved.newworld.Starts#TOWN}: one with
     * a landmark at the end of its longest side street reached further than was thought, and wasn't seen (December 2026).
     */
    @GameTest(template = "rewind_empty", batch = "towns.reach", timeoutTicks = 200)
    public static void noTownReachesFurtherThanItIsLookedFor(GameTestHelper h) {
        int furthest = 0, towns = 0;
        for (int i = 0; i < 3000; i++) {
            TownPlan plan = TownPlan.draw(0, 0, (x, z) -> 70, 0, net.minecraft.util.RandomSource.create(i * 6_364_136_223_846_793_005L), i % 2 == 0);
            if (plan == null) continue;
            towns++;
            BoundingBox b = TownGround.over(plan);
            for (int out : new int[] {-b.minX(), b.maxX(), -b.minZ(), b.maxZ()}) furthest = Math.max(furthest, out);
        }
        // It is drawn up to twelve aside of the middle of its chunk, and the game counts twelve more round whatever land is fitted to.
        System.out.println("TOWN REACH " + furthest + " of " + towns);
        h.assertTrue(towns > 1000 && furthest + TownStructure.ASIDE + 12 <= com.jayptucker.heroesevolved.newworld.Starts.TOWN, "The furthest of " + towns + " reaches " + furthest);
        h.succeed();
    }

    /**
     * The test world begins no structure anywhere; {@code on} has it begin them, as a real world does. What was begun while it did is still
     * finished afterwards: other threads go on making land when a test is over, and a chunk they came to once this was off had the town's
     * ground and nothing of its street, so that Peter ran through a hole in it on GitHub and nowhere else (December 2026).
     */
    static void structures(ServerLevel level, boolean on) {
        try {
            var data = level.getServer().getWorldData();
            var now = data.worldGenOptions();
            for (Object holder : new Object[] {data, level.structureManager()}) {
                var field = (holder == data ? net.minecraft.world.level.storage.PrimaryLevelData.class : net.minecraft.world.level.StructureManager.class).getDeclaredField("worldOptions");
                field.setAccessible(true);
                field.set(holder, new net.minecraft.world.level.levelgen.WorldOptions(now.seed(), on || holder != data, now.generateBonusChest()));
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Puts a town down round {@code middle} as world generation would: its start on its chunk, and every chunk of it told. */
    private static StructureStart place(ServerLevel level, BlockPos middle) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(TownStructure.TOWN);
        var source = level.getChunkSource();
        ChunkPos at = new ChunkPos(middle);
        StructureStart start = StructureStart.INVALID_START;
        for (int seed = 0; seed < 10 && !start.isValid(); seed++)
            start = structure.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(), source.randomState(),
                    level.getStructureManager(), seed, at, 0, level, b -> true);
        if (!start.isValid()) return start;
        BoundingBox box = start.getBoundingBox();
        ChunkPos a = new ChunkPos(new BlockPos(box.minX(), 0, box.minZ())), b = new ChunkPos(new BlockPos(box.maxX(), 0, box.maxZ()));
        level.getChunk(at.x, at.z).setStartForStructure(structure, start);
        StructureStart placed = start;
        ChunkPos.rangeClosed(a, b).forEach(c -> level.getChunk(c.x, c.z).addReferenceForStructure(structure, at.toLong()));
        ChunkPos.rangeClosed(a, b).forEach(c -> chunk(level, placed, c));
        return start;
    }

    private static void chunk(ServerLevel level, StructureStart town, ChunkPos c) {
        town.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(c.toLong()),
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c);
    }
}
