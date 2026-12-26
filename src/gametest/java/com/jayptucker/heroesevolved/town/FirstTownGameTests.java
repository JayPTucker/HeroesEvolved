package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.newworld.LoadingGeometry;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.Noonday;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The town everyone lands round ({@link FirstTown}): that there always is one, with everything in it, and what is under its lab. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FirstTownGameTests {
    private FirstTownGameTests() {}

    private static ServerLevel world(GameTestHelper h) { return NewWorld.world(h.getLevel().getServer()); }

    /** What a search would ask of the new world if it had been made with {@code seed}. */
    private static FirstTown.Search search(ServerLevel world, long seed) {
        var access = world.registryAccess();
        NoiseBasedChunkGenerator generator = (NoiseBasedChunkGenerator) world.getChunkSource().getGenerator();
        RandomState random = RandomState.create(generator.generatorSettings().value(), access.lookupOrThrow(Registries.NOISE), seed);
        var state = generator.createState(access.lookupOrThrow(Registries.STRUCTURE_SET), random, seed);
        var town = access.registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(TownStructure.TOWN);
        return new FirstTown.Search(new TownStructure.Ground(generator, random, world), state, (RandomSpreadStructurePlacement) state.getPlacementsForStructure(town).getFirst(),
                town.value().biomes()::contains, generator.getSeaLevel(), Set.of());
    }

    /**
     * Many different worlds: each has a first town with everything the story needs, a clear straight way out past its last
     * lamp, and Peter's barn past that. {@code HEROES_SEEDS=100} tries more.
     */
    @GameTest(template = "rewind_empty", batch = "firsttown.seeds", timeoutTicks = 12000)
    public static void everyWorldHasAFirstTownWithEverythingInIt(GameTestHelper h) {
        ServerLevel world = world(h);
        String many = System.getenv("HEROES_SEEDS");
        int seeds = many == null ? 12 : Integer.parseInt(many), barns = 0;
        long slowest = 0, all = 0;
        for (int i = 0; i < seeds; i++) {
            long seed = i * 7_046_029_254_386_353_131L + 12_345, t = System.nanoTime();
            FirstTown.Found f = search(world, seed).run(() -> false);
            long ms = (System.nanoTime() - t) / 1_000_000;
            slowest = Math.max(slowest, ms); all += ms;
            System.out.println("FIRST TOWN seed " + i + ": " + ms + " ms, " + (f == null ? "NONE" : "bell " + f.plan().bell().toShortString() + ", " + f.plan().lots().size() + " lots, barn "
                    + (f.barn() == null ? "NONE" : Math.round(Math.sqrt(f.barn().door().atY(0).distSqr(f.barn().lamp().atY(0)))) + " out")));
            h.assertTrue(f != null, "Seed " + i + " has a first town");
            whole(h, "Seed " + i, f.plan());
            if (f.barn() != null) barns++;
        }
        System.out.println("FIRST TOWN " + seeds + " seeds, " + barns + " barns, " + all / seeds + " ms each, " + slowest + " at most");
        h.assertTrue(barns >= seeds * 9 / 10, "Nearly all have a field for the barn: " + barns + " of " + seeds);
        h.succeed();
    }

    /** Everything the story needs is in {@code p}, and the street where the girders fall is as it must be. */
    private static void whole(GameTestHelper h, String what, TownPlan p) {
        for (TownPlan.Design d : TownPlan.STORY) h.assertTrue(p.lots().stream().filter(l -> l.design() == d).count() == 1, what + ": one " + d.id());
        h.assertTrue(!p.vacant().isEmpty(), what + ": an empty lot to build on");
        TownPlan.Lot store = p.lot(TownPlan.STORE), site = p.lots().stream().filter(l -> l.held() != null).findFirst().orElseThrow();
        // As drawn his door is at the east end: the lot is the next thing past it, on his side of the street.
        boolean south = store.rect().midV() > 0;
        int steps = south ? site.rect().u0() - store.rect().u1() - 1 : store.rect().u0() - site.rect().u1() - 1;
        h.assertTrue(steps == TownPlan.STEPS && south == site.rect().midV() > 0, what + ": the building site is " + steps + " steps past his door");
        h.assertTrue(p.vacant().stream().noneMatch(v -> v.box().equals(p.held(TownPlan.SITE).box())), what + ": nobody else builds on the held lot");
        TownPlan.Edge edge = p.edge();
        BlockPos in = p.in(edge.at().getX(), edge.at().getZ());
        h.assertTrue(in.getZ() == 0 && Math.abs(in.getX()) >= 48, what + ": main street runs straight out to its edge from there");
        for (BlockPos at = edge.at().relative(edge.out(), 3); at.distManhattan(edge.at()) < 30; at = at.relative(edge.out())) {
            BlockPos c = p.in(at.getX(), at.getZ());
            for (int v = -2; v <= 2; v++) for (TownPlan.Lot l : p.lots()) h.assertTrue(!l.rect().holds(c.getX(), c.getZ() + v), what + ": nothing stands past its end");
        }
        // And it can be saved and read back.
        TownPlan again = TownPlan.load(p.save());
        h.assertTrue(again.save().equals(p.save()) && again.complete(), what + ": saved whole");
    }

    /** One, three, six and twelve come down close round a town: clear of its houses, everyone on a side of their own, nobody on top of anybody. */
    @GameTest(template = "rewind_empty", batch = "firsttown.landings", timeoutTicks = 1200)
    public static void everyoneComesDownRoundTheTown(GameTestHelper h) {
        ServerLevel world = world(h);
        FirstTown.Found f = FirstTown.Search.of(world, Set.of()).run(() -> false);
        h.assertTrue(f != null, "The test world has a first town");
        BlockPos bell = f.plan().bell();
        int all = 0, few = 0, near = 0, open = 0, farthest = 0;
        for (int players : new int[] {1, 3, 6, 12}) for (int time = 0; time < 4; time++) {
            List<BlockPos> down = new ArrayList<>();
            RandomSource random = RandomSource.create(players * 31L + time);
            for (int i = 0; i < players; i++) down.add(LandingSpots.round(world, bell, at -> by(f, at, NewWorldGeometry.TOWN_CLEAR), down, random));
            String what = players + " players, try " + time + ": " + down.stream().map(BlockPos::toShortString).toList();
            for (int i = 0; i < players; i++) {
                BlockPos at = down.get(i);
                all++;
                farthest = Math.max(farthest, (int) flat(bell, at));
                // Twelve have no room to all be so near and so far apart; six have.
                if (players <= 6) { few++; if (flat(bell, at) <= NewWorldGeometry.TOWN_MOST + 2) near++; }
                if (LandingSpots.open(world, at.getX(), at.getY(), at.getZ())) open++;
                h.assertTrue(LandingSpots.land(world, at.getX(), at.getY(), at.getZ()), what + ": on land");
                h.assertTrue(flat(bell, at) >= NewWorldGeometry.TOWN_LEAST - 2 && flat(bell, at) <= NewWorldGeometry.TOWN_MOST * 1.5, what + ": close to the town, " + (int) flat(bell, at));
                h.assertTrue(!by(f, at, NewWorldGeometry.TOWN_CLEAR), what + ": and clear of its houses and its barn");
                for (int j = 0; j < i; j++) h.assertTrue(flat(at, down.get(j)) >= NewWorldGeometry.TOWN_NEVER_NEARER - 2, what + ": apart");
            }
        }
        System.out.println("FIRST TOWN landings: " + all + ", " + open + " on open ground, the farthest " + farthest + " off; with six or fewer " + near + " of " + few + " as close as is asked");
        h.assertTrue(near >= few * 3 / 4, "Most within " + NewWorldGeometry.TOWN_MOST + " blocks of the bell: " + near + " of " + few);
        h.succeed();
    }
    private static boolean by(FirstTown.Found f, BlockPos at, int r) { return FirstTown.in(f.plan(), at, r) || f.barn() != null && f.barn().near(at, r); }
    private static double flat(BlockPos a, BlockPos b) { return Math.sqrt(a.atY(0).distSqr(b.atY(0))); }

    /**
     * The loading fall, while their game loads the land ({@link LoadingGeometry}): about five seconds when it is there at
     * once, their eyes open by then; and it lets go of everybody, nothing drawn at all, before the server gives up on
     * holding them in the sky. Their lids never shut in between, however long it takes: that blink means it is over.
     */
    @GameTest(template = "rewind_empty", batch = "firsttown.loading", timeoutTicks = 40)
    public static void theLoadingFallAlwaysLetsGo(GameTestHelper h) {
        int fast = 0, never = 0, blink = LoadingGeometry.SHUT + LoadingGeometry.DARK;
        while (!LoadingGeometry.over(fast, 1)) fast++;
        while (!LoadingGeometry.over(never, 0)) h.assertTrue(++never < 20 * 90, "It let go with nothing drawn");
        h.assertTrue(fast >= LoadingGeometry.OPENED + 20 && fast + blink <= 120, "On a fast computer it lasts " + (fast + blink) / 20F + " s");
        h.assertTrue(never >= 20 * 40 && never + blink + 20 < NewWorldGeometry.HANG_MOST, "and at most " + (never + blink) / 20F + " s, before the server lets them drop");
        h.assertTrue(LoadingGeometry.open(LoadingGeometry.IN) == 0 && LoadingGeometry.open(LoadingGeometry.LOST) == 0, "Their eyes open after the first light has gone, and fall shut once");
        for (int t = LoadingGeometry.OPENED; t <= never; t++) h.assertTrue(LoadingGeometry.open(t) > .4F, "and never again until the land is there: at " + t);
        h.assertTrue(LoadingGeometry.shutting(0) == 1 && LoadingGeometry.shutting(LoadingGeometry.SHUT) == 0, "Then they shut on it");
        // They leave their own eyes as low as whoever had no loading fall.
        double fallen = LoadingGeometry.FALL * (NewWorldGeometry.EYES - LoadingGeometry.EYES_FROM);
        h.assertTrue(Math.abs(fallen - NewWorldGeometry.EYES_DROP) < .01 && LoadingGeometry.FALL <= NewWorldGeometry.THROWN, "They fall " + fallen + " in their own eyes, no faster than they are thrown after");
        h.assertTrue(LoadingGeometry.EYES_FROM + LoadingGeometry.CLEAR + 20 <= NewWorldGeometry.EYES_TURN, "with a second of clear sky before they roll over");
        // The longer it takes, the less of the land is asked for: a slow computer isn't held for what it can hardly draw.
        for (int t = 1; t < never; t++) h.assertTrue(LoadingGeometry.round(t) <= LoadingGeometry.round(t - 1) && LoadingGeometry.round(t) >= 2, "Never more is asked for at " + t);
        h.succeed();
    }

    /** A world where somebody has landed, or Guynorman has a home already, never chooses one, and nobody waits for it. */
    @GameTest(template = "rewind_empty", batch = "firsttown.older", timeoutTicks = 200)
    public static void anOlderWorldKeepsWhatItHas(GameTestHelper h) {
        ServerLevel world = world(h);
        TurningData turning = TurningData.get(world.getServer());
        var home = turning.home; var hint = turning.hint; var town = turning.town;
        TownGameTests.structures(world, true);
        try {
            turning.home = new Observatory.Dome(new BlockPos(9000, 70, 9000), net.minecraft.world.level.block.Rotation.NONE);
            h.assertTrue(!FirstTown.wanted(world) && FirstTown.ready(world) && FirstTown.plan(world) == null && FirstTown.bell(world) == null, "His home stays where it was");
            FirstTown.await(world);
            h.assertTrue(FirstTown.plan(world) == null && FirstTown.sealed(world) == null && FirstTown.marked(world, "table_middle").isEmpty() && !LabWall.set(world, LabWall.State.HOLE), "and nothing of a first town is there");
            h.assertTrue(turning.home.origin().getX() == 9000, "and it is still his");
            // Saved before there was such a thing: read as a world without one.
            FirstTown.Data old = FirstTown.Data.load(new CompoundTag(), world.registryAccess());
            h.assertTrue(old.plan == null && old.barn == null && !old.found && old.arrived.isEmpty(), "Nothing saved is no town");
        } finally {
            turning.home = home; turning.hint = hint; turning.town = town;
            TownGameTests.structures(world, false);
        }
        h.succeed();
    }

    /**
     * The whole of it, for real: chosen once and kept, made by the world as it was planned, walked from end to end, with its
     * rooms downstairs sealed, unseen and shut to anyone who gets in, its kitchen wall blown out and patched, and the barn.
     */
    @GameTest(template = "rewind_empty", batch = "firsttown.real", timeoutTicks = 12000)
    public static void theFirstTownStandsAsItWasChosen(GameTestHelper h) {
        ServerLevel world = world(h);
        TurningData turning = TurningData.get(world.getServer());
        var home = turning.home; var hint = turning.hint; var town = turning.town;
        TicketType<ChunkPos> ticket = TicketType.FORCED;
        List<ChunkPos> held = new ArrayList<>();
        TownGameTests.structures(world, true);
        try {
            FirstTown.forget(world);
            // Other tests of a full run have been in this world too: ground they made is passed over, as the game itself does (FirstTown.ready). The story's tests
            // alone make five towns of it (FirstTownTestSupport), and in some orders every one of them has been before this.
            Set<ChunkPos> spoilt = new java.util.HashSet<>();
            FirstTown.Found f;
            do f = FirstTown.Search.of(world, Set.copyOf(spoilt)).run(() -> false);
            while (f != null && !FirstTown.chosen(world, f) && spoilt.add(f.chunk()) && spoilt.size() < 16);
            h.assertTrue(f != null && FirstTown.plan(world) == f.plan(), "It is chosen, on ground nobody has made: passed over " + spoilt);
            // Asked for once the land they come down on was being made, it stood a server still for 36 seconds, and everyone was timed out.
            h.assertTrue(Noonday.known(), "The story's Noonday is found with it, before any land is made");
            TownPlan plan = FirstTown.plan(world);
            h.assertTrue(turning.home != null && turning.home.equals(Observatory.in(plan)), "His lab is his home");
            h.assertTrue(FirstTown.ready(world) && FirstTown.plan(world) == plan && !FirstTown.wanted(world), "and it is never chosen again");
            FirstTown.Data saved = FirstTown.Data.load(FirstTown.Data.of(world).save(new CompoundTag(), world.registryAccess()), world.registryAccess());
            h.assertTrue(saved.plan.save().equals(plan.save()) && saved.chunk.equals(f.chunk()) && java.util.Objects.equals(saved.barn, f.barn()), "It is saved whole");

            BoundingBox box = null;
            for (TownPlan.Lot l : plan.lots()) { BoundingBox b = plan.box(l.rect(), 0, 0); box = box == null ? b : BoundingBox.encapsulatingBoxes(List.of(box, b)).orElseThrow(); }
            for (TownPlan.Street s : plan.streets()) box = BoundingBox.encapsulatingBoxes(List.of(box, plan.box(s.rect(), 0, 0))).orElseThrow();
            ChunkPos.rangeClosed(new ChunkPos(new BlockPos(box.minX() - 16, 0, box.minZ() - 16)), new ChunkPos(new BlockPos(box.maxX() + 16, 0, box.maxZ() + 16))).forEach(held::add);
            held.forEach(c -> world.getChunkSource().addRegionTicket(ticket, c, 0, c));
            held.forEach(c -> world.getChunk(c.x, c.z));
            var found = TownAudit.of(world, plan);
            found.forEach((kind, places) -> places.stream().limit(12).forEach(p -> System.out.println("FIRST TOWN AUDIT " + kind + ": " + p)));
            h.assertTrue(found.isEmpty(), "Nothing wrong with it: " + found.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue().size() + ": " + e.getValue().getFirst()).toList());
            wayOutIsClear(h, world, plan);
            theWayThere(h, world, plan);
            downstairs(h, world, plan);
            wall(h, world, plan);
            kept(h, world, plan, held);
            barn(h, world, held);
            for (String marker : List.of("table_middle", "table_guynorman", "table_peter", "beam_wall", "photograph", "lily_waits", "shop_counter", "shop_doorway", "shop_note", "shop_lily",
                    "downstairs_chair", "downstairs_dish")) h.assertTrue(FirstTown.marked(world, marker).size() == 1, "One place marked " + marker + ": " + FirstTown.marked(world, marker));
            h.assertTrue(FirstTown.marked(world, "table_player").size() == 7 && FirstTown.marked(world, "shop_player").size() == 7, "Room for seven at the table and in the shop");
        } finally {
            held.forEach(c -> world.getChunkSource().removeRegionTicket(ticket, c, 0, c));
            FirstTown.forget(world);
            Noonday.forget();
            turning.home = home; turning.hint = hint; turning.town = town;
            TownGameTests.structures(world, false);
        }
        h.succeed();
    }

    /** Main street from the held lot to the last lamp, its whole road wide: nothing a running body would catch on. */
    private static void wayOutIsClear(GameTestHelper h, ServerLevel world, TownPlan plan) {
        TownPlan.Street main = plan.streets().getFirst();
        int way = plan.stageSide(), steps = 0;
        for (int along = main.from(); along <= main.to(); along++) {
            if (!plan.wayOut(main, along)) continue;
            steps++;
            for (int v = -TownPlan.MAIN + 1; v <= TownPlan.MAIN - 1; v++) for (int up = 1; up <= 3; up++) {
                BlockPos at = plan.at(along, v).atY(Math.floorDiv(main.height(along), 2) + up);
                h.assertTrue(world.getBlockState(at).getCollisionShape(world, at).isEmpty(), "Clear to run at " + at.toShortString() + ": " + world.getBlockState(at));
            }
        }
        h.assertTrue(way != 0 && steps >= 17, "It is as long as the lot at least: " + steps);
    }

    /** What each is told as they get up, their own way to it, and that it is over once they are there; and that no old build crashes on it. */
    private static void theWayThere(GameTestHelper h, ServerLevel world, TownPlan plan) {
        BlockPos bell = FirstTown.bell(world);
        TownPeople.Visitor p = new TownPeople.Visitor(world, net.minecraft.world.phys.Vec3.atBottomCenterOf(bell.offset(-600, 0, 0)));
        try {
            for (var way : Map.of("east", new BlockPos(-600, 0, 0), "southwest", new BlockPos(400, 0, -400), "north", new BlockPos(0, 0, 500)).entrySet()) {
                String said = String.valueOf(TownAhead.remembered(p, world, net.minecraft.world.phys.Vec3.atBottomCenterOf(bell.offset(way.getValue()))));
                h.assertTrue(said.contains("newworld.heroesevolved.town") && said.contains("way." + way.getKey() + "'"), "From " + way.getValue().toShortString() + " it is " + way.getKey() + ": " + said);
            }
            TownAhead.arrivals(world);
            TownAheadPayload told = TownAhead.of(world, p);
            h.assertTrue(!told.arrived() && told.town().isPresent() && told.town().get().bell().equals(bell) && told.town().get().hidden(), "Their game knows where it is: " + told);
            BlockPos lamp = told.town().get().lamp();
            // Its street lamps are where their lights are drawn from far off.
        List<BlockPos> lamps = TownGround.lamps(plan);
        List<BlockPos> dark = lamps.stream().filter(at -> !world.getBlockState(at).is(Blocks.LANTERN)).toList();
        h.assertTrue(lamps.size() >= 12 && lamps.size() <= TownAheadPayload.Place.MOST_LIGHTS && dark.isEmpty(), lamps.size() + " street lamps, but no lantern at " + dark);
        h.assertTrue(world.canSeeSky(lamp.above(2)) && !world.getBlockState(lamp).isAir(), "The lamp stands on the dome under the open sky: " + world.getBlockState(lamp));
            p.absMoveTo(bell.getX() + 3.5, bell.getY(), bell.getZ() + 3.5);
            TownAhead.arrivals(world);
            h.assertTrue(FirstTown.arrived(world, p.getUUID()) && TownAhead.of(world, p).arrived() && TownAhead.remembered(p, world, p.position()) == null, "They are there, and nobody tells them the way any more");
            h.assertTrue(FirstTownAdmin.status(world.getServer()).contains("1 player(s) have been there"), "The console says so: " + FirstTownAdmin.status(world.getServer()));
            FirstTownAdmin.start(world.getServer(), p, 7);
            h.assertTrue(!FirstTown.arrived(world, p.getUUID()), "and can send them there again");
        } finally { p.leave(); }
        h.assertTrue(FirstTown.near(world, bell, 0) && FirstTown.near(world, bell.offset(0, 0, 0), 20) && !FirstTown.near(world, bell.offset(0, 0, 3000), 60), "No build from the old world comes down on the town");
        Barn.Spot barn = FirstTown.barn(world);
        if (barn != null) h.assertTrue(FirstTown.near(world, barn.door(), 0) && FirstTown.near(world, barn.lamp(), 4), "nor on the barn");
        // Nor any piece of the End, from wherever round it somebody struck.
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            var struck = net.minecraft.world.phys.Vec3.atBottomCenterOf(bell).add(Math.cos(a) * 190, 0, Math.sin(a) * 190);
            for (int n = 0; n < NewWorldGeometry.DEBRIS; n++) {
                BlockPos piece = com.jayptucker.heroesevolved.newworld.Landfall.piece(world, struck, n);
                h.assertTrue(piece != null && !FirstTown.near(world, piece, NewWorldGeometry.DEBRIS_CLEAR), "A piece of the End comes down at " + piece);
                h.assertTrue(Math.hypot(piece.getX() - struck.x, piece.getZ() - struck.z) >= NewWorldGeometry.DEBRIS_NEAR - 2, "and not on them");
            }
        }
    }

    /** Nobody in town sleeps or works in the lab or the shop, the shop is locked until it is opened, and no tree stands behind the kitchen. */
    private static void kept(GameTestHelper h, ServerLevel world, TownPlan plan, List<ChunkPos> held) {
        // Land made this very tick has its beds and workplaces written down at the end of it: here, now.
        for (TownPlan.Design d : List.of(TownPlan.LAB, TownPlan.STORE)) {
            BoundingBox box = Kept.box(plan, plan.lot(d));
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(world.getBlockState(at)).ifPresent(type -> { if (!world.getPoiManager().existsAtPosition(type.unwrapKey().orElseThrow(), at)) world.getPoiManager().add(at.immutable(), type); });
        }
        Kept.keep(world, plan);
        for (TownPlan.Design d : List.of(TownPlan.LAB, TownPlan.STORE)) {
            BoundingBox box = Kept.box(plan, plan.lot(d));
            var all = world.getPoiManager().getInRange(t -> true, box.getCenter(), 40, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY).filter(r -> box.isInside(r.getPos())).toList();
            h.assertTrue(!all.isEmpty() && all.stream().noneMatch(net.minecraft.world.entity.ai.village.poi.PoiRecord::hasSpace), "Nobody can have a bed or a job in " + d.id() + ": " + all.size());
        }
        BlockPos shop = null;
        for (BlockPos at : BlockPos.withinManhattan(FirstTown.marked(world, "shop_doorway").getFirst(), 1, 0, 1)) if (world.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.DoorBlock) shop = at.immutable();
        h.assertTrue(shop != null && Kept.shut(world, shop) && Kept.shut(world, shop.above()), "The shop's door is locked: " + shop);
        FirstTown.openShop(world, true);
        h.assertTrue(!Kept.shut(world, shop), "until it is opened");
        FirstTown.openShop(world, false);
        BlockPos wall = FirstTown.marked(world, "beam_wall").getFirst(), middle = FirstTown.marked(world, "table_middle").getFirst();
        hold(world, held, ChunkPos.rangeClosed(new ChunkPos(wall), 4).toList());
        h.assertTrue(Kept.yard(world, plan), "Its yard is there to be cleared");
        var out = net.minecraft.core.Direction.getNearest(wall.getX() - middle.getX(), 0, wall.getZ() - middle.getZ());
        for (int i = 3; i < Kept.YARD; i++) for (int side = -3; side <= 3; side++) {
            BlockPos at = wall.relative(out, i).relative(out.getClockWise(), side);
            BlockPos top = world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at).below();
            h.assertTrue(!world.getBlockState(top).is(net.minecraft.tags.BlockTags.LEAVES) && !world.getBlockState(top).is(net.minecraft.tags.BlockTags.LOGS), "No tree behind the kitchen at " + top.toShortString());
        }
    }

    /** The barn in its wheat, and a way to it from the last lamp that nobody has to jump on. */
    private static void barn(GameTestHelper h, ServerLevel world, List<ChunkPos> held) {
        Barn.Spot s = FirstTown.barn(world);
        if (s == null) { System.out.println("FIRST TOWN no barn in the test world: not checked"); return; }
        List<ChunkPos> more = new ArrayList<>();
        BlockPos field = s.door().relative(s.facing(), 16);
        ChunkPos.rangeClosed(new ChunkPos(field), 7).forEach(more::add);
        for (long c : Barn.round(s)) more.add(new ChunkPos(c));
        hold(world, held, more);
        Barn.raise(world, s);
        int wheat = 0;
        for (BlockPos at : BlockPos.betweenClosed(s.door().offset(-90, -12, -90), s.door().offset(90, 12, 90))) if (world.hasChunkAt(at) && world.getBlockState(at).is(Blocks.WHEAT)) wheat++;
        h.assertTrue(wheat > 1500, "It stands in wheat: " + wheat);
        h.assertTrue(FirstTown.marked(world, "barn_arrive").size() == 8 && FirstTown.marked(world, "wheat_look_back").size() == 1, "with a place for eight outside it");
        for (String marker : List.of("barn_arrive", "barn_peter")) for (BlockPos at : FirstTown.marked(world, marker))
            h.assertTrue(world.getBlockState(at).getCollisionShape(world, at).isEmpty() && world.getBlockState(at.above()).getCollisionShape(world, at.above()).isEmpty(), "Room to stand at " + marker + " " + at.toShortString());
        // From the last of the road to its door, a step at a time, none of them higher than anyone walks up.
        Map<BlockPos, Double> seen = new HashMap<>();
        java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>();
        BlockPos start = s.lamp().atY(0), end = s.door().relative(s.facing(), 3).atY(0);
        seen.put(start, floor(world, start)); next.add(start);
        double nearest = 1000;
        BlockPos stuck = start;
        while (!next.isEmpty() && !seen.containsKey(end)) {
            BlockPos at = next.poll();
            double d = flat(at, end);
            if (d < nearest) { nearest = d; stuck = at; }
            for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos to = at.relative(way);
                if (seen.containsKey(to) || s.off(to.getX(), to.getZ()) > 4) continue;
                double up = floor(world, to);
                if (up - seen.get(at) > .6 || seen.get(at) - up > 1.1) continue;
                seen.put(to, up); next.add(to);
            }
        }
        if (!seen.containsKey(end)) for (int dx = -5; dx <= 5; dx++) {
            StringBuilder row = new StringBuilder("FIRST TOWN barn step x " + (end.getX() + dx) + ":");
            for (int dz = -5; dz <= 5; dz++) {
                BlockPos c = end.offset(dx, 0, dz), top = BlockPos.containing(c.getX(), floor(world, c) - .01, c.getZ());
                row.append(String.format(java.util.Locale.ROOT, " %s%.2f %s", seen.containsKey(c) ? "" : "!", floor(world, c), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(world.getBlockState(top).getBlock()).getPath()));
            }
            System.out.println(row);
        }
        h.assertTrue(seen.containsKey(end), "Everyone can run to it from the last lamp without a jump: stuck at " + stuck.toShortString() + ", " + (int) nearest + " blocks off it");
        System.out.println("FIRST TOWN barn at " + s.door().toShortString() + ", " + wheat + " wheat, " + (int) flat(s.lamp(), s.door()) + " past the lamp at " + s.lamp().toShortString());
    }
    private static void hold(ServerLevel world, List<ChunkPos> held, List<ChunkPos> more) {
        var set = new HashSet<>(more);
        set.removeAll(held);
        held.addAll(set);
        set.forEach(c -> world.getChunkSource().addRegionTicket(TicketType.FORCED, c, 0, c));
        set.forEach(c -> world.getChunk(c.x, c.z));
    }
    /** How high somebody stands in the column of {@code at}. */
    private static double floor(ServerLevel world, BlockPos at) {
        BlockPos.MutableBlockPos y = world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at).mutable();
        while (world.getBlockState(y).getCollisionShape(world, y).isEmpty()) y.move(0, -1, 0);
        return y.getY() + world.getBlockState(y).getCollisionShape(world, y).max(net.minecraft.core.Direction.Axis.Y);
    }

    private static void downstairs(GameTestHelper h, ServerLevel world, TownPlan plan) {
        Downstairs.Rooms rooms = FirstTown.sealed(world);
        h.assertTrue(rooms != null && rooms.area().equals(Sealed.at(world, rooms.cell(5, 2, 10))), "The rooms under the lab are sealed");
        int wrong = 0;
        BlockPos first = null;
        Map<BlockPos, BlockState> drawn = new HashMap<>();
        for (Blueprint.Cell cell : Blueprint.load(Downstairs.DRAWING).cells()) {
            BlockPos at = rooms.cell(cell.offset().getX(), cell.offset().getY(), cell.offset().getZ());
            drawn.put(at, cell.state());
            if (!world.getBlockState(at).is(cell.state().getBlock())) { wrong++; if (first == null) first = at; }
            h.assertTrue(rooms.area().covers(at.getX(), at.getY(), at.getZ()), "Its own ground at " + at.toShortString());
            // Digging, blasts and powers all come down to these.
            h.assertTrue(Sealed.refuses(world, at, Blocks.AIR.defaultBlockState()) || cell.state().isAir(), "Nothing takes it out at " + at.toShortString());
        }
        h.assertTrue(wrong == 0, wrong + " blocks of it aren't as drawn, first at " + first);
        BlockPos wall = rooms.cell(2, 2, 10);
        world.setBlock(wall, Blocks.AIR.defaultBlockState(), 3);
        world.destroyBlock(wall, true);
        h.assertTrue(!world.getBlockState(wall).isAir(), "A wall of it stands whoever breaks it");
        // Above it is the lab's own floor, and nobody can see through that: what is sent says there is only ground.
        for (ChunkPos c : chunks(rooms)) sentAsGround(h, world, world.getChunk(c.x, c.z), drawn, true);
        h.assertTrue(Downstairs.sent(world, wall, world.getBlockState(wall)).is(Blocks.STONE) || Downstairs.sent(world, wall, world.getBlockState(wall)).is(Blocks.DEEPSLATE), "One block of it is told of as stone");
        // Whoever gets in, by any power, is put back where they were.
        TownPeople.Visitor p = new TownPeople.Visitor(world, net.minecraft.world.phys.Vec3.atBottomCenterOf(turningHall(world)));
        try {
            Downstairs.keepOut(world, rooms, p);
            var was = p.position();
            p.absMoveTo(rooms.cell(10, 1, 14).getX() + .5, rooms.cell(10, 1, 14).getY(), rooms.cell(10, 1, 14).getZ() + .5);
            Downstairs.keepOut(world, rooms, p);
            h.assertTrue(p.position().distanceTo(was) < 1, "They are back where they stood: " + p.position() + ", from " + was);
        } finally { p.leave(); }
        // Its pictures are there, and told to nobody; the lab's own, over them, are.
        // (The land was made in this tick: what hangs on it is let in after that.)
        java.util.function.Function<BoundingBox, List<net.minecraft.world.entity.decoration.HangingEntity>> hung = b -> world.getEntitiesOfClass(net.minecraft.world.entity.decoration.HangingEntity.class, net.minecraft.world.phys.AABB.of(b));
        BoundingBox over = rooms.box().moved(0, Downstairs.DEEP + 1, 0);
        com.jayptucker.heroesevolved.harness.LoadedGround.until(world, () -> hung.apply(rooms.box()).size() >= 10 && hung.apply(over).size() >= 15);
        var pictures = hung.apply(rooms.box());
        var above = hung.apply(over);
        h.assertTrue(pictures.size() >= 10 && pictures.stream().allMatch(Downstairs::secret), "Pictures on its walls, all kept quiet: " + pictures.size());
        h.assertTrue(above.size() >= 15 && above.stream().noneMatch(Downstairs::secret), "and clocks and drawings over it that aren't: " + above.size());
        // Chapter Two finds it.
        FirstTown.found(world, true);
        h.assertTrue(pictures.stream().noneMatch(Downstairs::secret), "Found, they are shown");
        h.assertTrue(FirstTown.sealed(world) == null && Sealed.at(world, wall) == null && Downstairs.sent(world, wall, world.getBlockState(wall)) == world.getBlockState(wall), "Found, it is open and seen");
        for (ChunkPos c : chunks(rooms)) sentAsGround(h, world, world.getChunk(c.x, c.z), drawn, false);
        FirstTown.found(world, false);
        h.assertTrue(FirstTown.sealed(world) != null && Sealed.refuses(world, wall, Blocks.AIR.defaultBlockState()), "and hidden again it is as it was");
    }
    private static BlockPos turningHall(ServerLevel world) {
        int[] hall = LabGeometry.HALL;
        return TurningData.get(world.getServer()).home.cell(hall[0], hall[1], hall[2]);
    }
    private static List<ChunkPos> chunks(Downstairs.Rooms rooms) {
        BoundingBox b = rooms.box();
        return ChunkPos.rangeClosed(new ChunkPos(new BlockPos(b.minX(), 0, b.minZ())), new ChunkPos(new BlockPos(b.maxX(), 0, b.maxZ()))).toList();
    }

    /** Reads {@code chunk} as a player's game would from what it is sent. */
    private static void sentAsGround(GameTestHelper h, ServerLevel world, LevelChunk chunk, Map<BlockPos, BlockState> drawn, boolean hidden) {
        FriendlyByteBuf wire = new ClientboundLevelChunkPacketData(chunk).getReadBuffer();
        LevelChunkSection[] got = new LevelChunkSection[chunk.getSectionsCount()];
        for (int i = 0; i < got.length; i++) { got[i] = new LevelChunkSection(world.registryAccess().registryOrThrow(Registries.BIOME)); got[i].read(wire); }
        h.assertTrue(wire.readableBytes() == 0, "The chunk is read whole");
        int seen = 0;
        for (Map.Entry<BlockPos, BlockState> e : drawn.entrySet()) {
            BlockPos at = e.getKey();
            if (at.getX() >> 4 != chunk.getPos().x || at.getZ() >> 4 != chunk.getPos().z) continue;
            BlockState told = got[chunk.getSectionIndex(at.getY())].getBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15);
            boolean ground = told.is(Blocks.STONE) || told.is(Blocks.DEEPSLATE) || told.is(Blocks.DIRT);
            if (hidden) h.assertTrue(ground, "Told of as ground at " + at.toShortString() + ": " + told);
            else if (told == world.getBlockState(at)) seen++;
            else h.fail("Told as it is at " + at.toShortString() + ": " + told);
        }
        if (!hidden) h.assertTrue(seen > 0 || drawn.keySet().stream().noneMatch(at -> at.getX() >> 4 == chunk.getPos().x && at.getZ() >> 4 == chunk.getPos().z), "It is all told of");
    }

    /** The kitchen wall blown out, patched and whole again, with the rooms underneath as shut as before. */
    private static void wall(GameTestHelper h, ServerLevel world, TownPlan plan) {
        BlockPos middle = FirstTown.marked(world, "table_middle").getFirst(), wall = FirstTown.marked(world, "beam_wall").getFirst();
        var out = net.minecraft.core.Direction.getNearest(wall.getX() - middle.getX(), 0, wall.getZ() - middle.getZ());
        BlockPos hit = wall.relative(out);
        h.assertTrue(!world.isEmptyBlock(hit), "A wall behind his chair at " + hit.toShortString());
        for (BlockPos at = middle; !at.equals(hit.atY(middle.getY())); at = at.relative(out)) h.assertTrue(world.isEmptyBlock(at), "Nothing between the table and it at " + at.toShortString());
        // Past it, open sky: nothing of the town for as far as the town goes.
        for (int i = 2; i < 60; i++) {
            BlockPos c = plan.in(hit.relative(out, i).getX(), hit.relative(out, i).getZ());
            for (TownPlan.Lot l : plan.lots()) h.assertTrue(l.design() == TownPlan.LAB || !l.rect().holds(c.getX(), c.getZ()), "Only sky behind the wall, not " + l);
        }
        h.assertTrue(LabWall.set(world, LabWall.State.HOLE) && world.isEmptyBlock(hit) && world.isEmptyBlock(hit.relative(out)), "A hole through to the sky");
        h.assertTrue(LabWall.set(world, LabWall.State.PATCHED) && world.isEmptyBlock(hit) && !world.isEmptyBlock(hit.relative(out)), "with a tarpaulin over it");
        h.assertTrue(FirstTown.sealed(world) != null && Sealed.refuses(world, FirstTown.sealed(world).cell(2, 2, 25), Blocks.AIR.defaultBlockState()), "and no way down from there");
        h.assertTrue(LabWall.set(world, LabWall.State.WHOLE) && !world.isEmptyBlock(hit) && world.isEmptyBlock(hit.relative(out)), "and whole again");
        var found = TownAudit.of(world, plan);
        h.assertTrue(found.isEmpty(), "as it was built: " + found);
    }

    /**
     * The barn, its wheat and the way there are no part of the town's structure, so the sets' own distances don't keep anything off them: a
     * relay station could stand in the wheat (December 2026).
     */
    @GameTest(template = "rewind_empty", batch = "firsttown.wheat", timeoutTicks = 400)
    public static void nothingIsBegunInPetersWheatNorOnTheWayThere(GameTestHelper h) {
        ServerLevel world = world(h);
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            FirstTown.Data d = FirstTown.Data.of(world);
            Barn.Spot was = d.barn;
            try {
                for (var which : List.of(OutpostStructure.RELAY, OutpostStructure.NOONDAY, TownStructure.TOWN)) {
                    d.barn = null;
                    FirstTown.publish(world, d);
                    ChunkPos chunk = null;
                    BoundingBox stood = null;
                    for (ChunkPos c : Starts.places(world, new BoundingBox(town.plan.bell()), 3000)) {
                        if (c.equals(d.chunk) || (stood = begun(world, which, c)) == null) continue;
                        chunk = c;
                        break;
                    }
                    h.assertTrue(stood != null, "One stands somewhere: " + which.location());
                    BlockPos middle = stood.getCenter().atY(70);
                    // In the wheat; and across the way, the barn itself far off.
                    for (Barn.Spot barn : List.of(new Barn.Spot(middle, net.minecraft.world.level.block.Rotation.NONE, middle.offset(0, 0, -300), middle.offset(0, 0, -280)),
                            new Barn.Spot(middle.offset(0, 0, 400), net.minecraft.world.level.block.Rotation.NONE, middle.offset(0, 0, -300), middle.offset(0, 0, -280)))) {
                        h.assertTrue(barn.meets(stood, 0) && !barn.meets(stood.moved(1000, 0, 0), FirstTown.BARN_CLEAR), "It would have stood in the way");
                        d.barn = barn;
                        FirstTown.publish(world, d);
                        BoundingBox now = begun(world, which, chunk);
                        h.assertTrue(now == null || !barn.meets(now, 0), which.location() + " isn't begun there: " + now + " by the barn at " + barn.origin());
                    }
                }
            } finally {
                d.barn = was;
                FirstTown.publish(world, d);
            }
        }
        h.succeed();
    }
    /** What {@code which} would take up if it were begun in {@code c}, or null: asked of the generator, no chunk is told. */
    private static BoundingBox begun(ServerLevel world, net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.structure.Structure> which, ChunkPos c) {
        var structure = world.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(which);
        var chunks = world.getChunkSource();
        var start = structure.generate(world.registryAccess(), chunks.getGenerator(), chunks.getGenerator().getBiomeSource(), chunks.randomState(), world.getStructureManager(),
                chunks.getGeneratorState().getLevelSeed(), c, 0, world, structure.biomes()::contains);
        return start.isValid() ? start.getBoundingBox() : null;
    }
}
