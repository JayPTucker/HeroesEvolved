package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Who lives in a town (Trello #236): the board's Population and Neighbours signs, someone from elsewhere moving in and
 * taking a free bed, a fallen or empty town living again, a crowded town sending someone to an emptier one (and turning
 * them back), and a far call's extra time.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PopulationGameTests {
    private static final int R = 40;

    private static final class Listener extends FakePlayer {
        final List<String> heard = new ArrayList<>();
        Listener(GameTestHelper h, BlockPos at) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "Bringer"));
            setPos(Vec3.atBottomCenterOf(at));
            setGameMode(GameType.SURVIVAL);
            h.getLevel().addNewPlayer(this);
        }
        @Override public void sendSystemMessage(Component c) { heard.add(c.getString()); }
        boolean heard(String part) { return heard.stream().anyMatch(s -> s.contains(part)); }
    }

    /** Open grass in the sky, {@code R} each way, with a bell at {@code bells} (offsets from the middle). The first bell. */
    private static BlockPos meadow(GameTestHelper h, BlockPos... bells) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(6, 0, 6)).atY(300);
        PlayerBuilt.clear(level, center.offset(-R - 16, -2, -R - 16), center.offset(R + 16, 30, R + 16));
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) level.setBlock(center.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        BlockPos first = null;
        for (BlockPos b : bells.length == 0 ? new BlockPos[]{BlockPos.ZERO} : bells) {
            BlockPos bell = center.above().offset(b);
            level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
            if (first == null) first = bell;
        }
        return first;
    }

    private static BlockPos middle(GameTestHelper h) { return h.absolutePos(new BlockPos(6, 0, 6)).atY(301); }

    /** A bed with its foot at {@code foot}; where its head is (the bed's place to sleep). */
    private static BlockPos bed(ServerLevel level, BlockPos foot) {
        BlockState state = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlock(foot, state, 3);
        level.setBlock(foot.north(), state.setValue(BedBlock.PART, BedPart.HEAD), 3);
        return foot.north();
    }

    /** An ordinary grown villager with no gift, brought in the way the mod brings anyone in. */
    private static Villager villager(ServerLevel level, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(level);
        v.moveTo(Vec3.atBottomCenterOf(at));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        return Villagers.enter(level, v);
    }

    private static void clear(GameTestHelper h, Entity... entities) {
        ServerLevel level = h.getLevel();
        for (Entity e : entities)
            if (e instanceof FakePlayer p) level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else if (e != null && !e.isRemoved()) e.discard();
        BlockPos center = middle(h).below();
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(R + 40, 24, R + 40))) v.discard();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-R - 2, 0, -R - 2), center.offset(R + 2, 20, R + 2)))
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        for (VillageMemory.Village v : List.copyOf(VillageMemory.all(level)))
            if (v.bell().distSqr(center) <= (long) (R + 400) * (R + 400)) VillageMemory.forget(level, v.bell());
    }

    private static String line(ServerLevel level, BlockPos sign, int line) {
        return level.getBlockEntity(sign) instanceof SignBlockEntity s ? s.getFrontText().getMessage(line, false).getString() : "<no sign>";
    }

    /** {@code x} has stayed by their new town long enough: the half minute is behind them. */
    private static void stayedAWhile(ServerLevel level, Villager x) {
        x.getPersistentData().putLong(Settlers.SINCE, level.getGameTime() - Settlers.SETTLE_TICKS);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.board")
    public static void theBoardSaysHowManyLiveThereAndNamesItsNeighbours(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h);
        bed(level, bell.offset(8, 0, 10));
        bed(level, bell.offset(11, 0, 10));
        List<Villager> folk = new ArrayList<>();
        for (int i = 0; i < 3; i++) folk.add(villager(level, bell.offset(-2 + i * 2, 0, -3)));
        // Beds become places to sleep a moment after they're put down.
        h.runAfterDelay(3, () -> {
            try {
                var v = VillageMemory.of(level, bell);
                var east = VillageMemory.rememberApart(level, bell.offset(160, 0, 0));
                h.assertTrue(east != v, "Another town to the east");
                // A short name, so the sign never has to shorten it.
                east.name = "Eastby";
                east.people.people = 9;
                // A villager's own brain can claim a bed within these three ticks (CI caught "2 beds, 1 free"): the
                // count is under test, not vanilla's timing, so any claim is given back first.
                for (Villager x : folk) {
                    var home = x.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
                    if (home.isPresent()) level.getPoiManager().release(home.get().pos());
                    x.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
                }
                Projects.consider(level, v);
                Settlers.consider(level, v);
                Settlers.State s = v.people();
                h.assertTrue(s.people() == 3 && s.beds() == 2 && s.free() == 2, "Counted: " + s.people() + " people, " + s.beds() + " beds, " + s.free() + " free");
                for (Villager x : folk) h.assertTrue(Settlers.homeOf(level, x) == v, "Everyone there at the first count is its own");
                Projects.Board b = v.board();
                h.assertTrue(b != null && Projects.whole(level, v), "The board is up, post signs and all");
                for (int i = 0; i < 2; i++)
                    h.assertTrue(level.getBlockState(b.postSign(i)).getBlock() instanceof WallSignBlock
                            && level.getBlockState(b.postSign(i)).getValue(WallSignBlock.FACING) == b.facing()
                            && level.getBlockState(b.postSign(i)).canSurvive(level, b.postSign(i)), "Post sign " + i + " on its post, facing the reader");
                Projects.signs(level, v);
                BlockPos pop = b.postSign(0), near = b.postSign(1);
                h.assertTrue(line(level, pop, 0).equals("Population") && line(level, pop, 1).equals("3 people")
                        && line(level, pop, 2).equals("2 beds, 2 free") && line(level, pop, 3).equals("Room for 2 more"),
                        "Population: " + line(level, pop, 1) + " / " + line(level, pop, 2) + " / " + line(level, pop, 3));
                boolean named = false;
                for (int j = 1; j < 4; j++) if (line(level, near, j).equals(east.name() + " 9 E")) named = true;
                h.assertTrue(line(level, near, 0).equals("Neighbours") && named,
                        "Neighbours: " + line(level, near, 1) + " / " + line(level, near, 2) + " / " + line(level, near, 3));
                h.assertTrue(level.getBlockEntity(pop) instanceof SignBlockEntity sign && sign.isWaxed(), "Waxed, so nobody rewrites it");
                east.fallen = true;
                Projects.signs(level, v);
                boolean fell = false;
                for (int j = 1; j < 4; j++) if (line(level, near, j).equals(east.name() + " fallen E")) fell = true;
                h.assertTrue(fell, "A fallen neighbour says so");
                h.succeed();
            } finally { clear(h, folk.toArray(Entity[]::new)); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.movein")
    public static void someoneFromElsewhereWhoStaysMovesInAndTakesAFreeBed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h);
        BlockPos[] heads = {bed(level, bell.offset(8, 0, 10)), bed(level, bell.offset(11, 0, 10))};
        Villager local = villager(level, bell.offset(2, 0, -3));
        Listener p = new Listener(h, bell.offset(3, 0, 3));
        h.runAfterDelay(3, () -> {
            Villager comer = null;
            try {
                var v = VillageMemory.of(level, bell);
                Settlers.consider(level, v);
                h.assertTrue(Settlers.homeOf(level, local) == v && v.people().people() == 1, "The one who was there is its own");
                comer = villager(level, bell.offset(-3, 0, 2));
                comer.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bell.offset(400, 0, 0)));
                Settlers.consider(level, v);
                h.assertTrue(Settlers.homeOf(level, comer) == null && v.people().newcomers() == 0, "Just come: not moved in yet");
                int free = Settlers.beds(level, bell, true);
                stayedAWhile(level, comer);
                Settlers.consider(level, v);
                h.assertTrue(Settlers.homeOf(level, comer) == v && v.people().newcomers() == 1, "Half a minute on, they live here");
                GlobalPos home = comer.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
                h.assertTrue(home != null && (home.pos().equals(heads[0]) || home.pos().equals(heads[1])), "In a bed here, not their old one: " + home);
                h.assertTrue(Settlers.beds(level, bell, true) == free - 1, "One fewer bed free");
                h.assertTrue(v.people().people() == 2, "Two live here now: " + v.people().people());
                h.assertTrue(p.heard("has moved into " + v.name()), "Whoever is near hears it: " + p.heard);
                h.assertTrue(v.standing(p.getUUID()) > 0, "and whoever brought them is thanked");
                h.assertTrue(BandChatter.news().stream().anyMatch(n -> n.line().contains(v.name() + " has a new neighbour")), "The radio hears of it");
                // Someone of a town next door who wanders over isn't taken from it.
                var west = VillageMemory.rememberApart(level, bell.offset(-200, 0, 0));
                Villager visitor = villager(level, bell.offset(1, 0, 4));
                visitor.getPersistentData().putLong(Settlers.TOWN, west.bell().asLong());
                Settlers.consider(level, v);
                h.assertTrue(Settlers.homeOf(level, visitor) == west, "A visitor stays theirs while they're only passing");
                h.succeed();
            } finally { clear(h, local, comer, p); }
        });
    }

    /** Trello #276/#280: someone brought in, carried or walked there because they asked, lives there at once. */
    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "population.brought")
    public static void someoneBroughtInOrWhoAskedToComeMovesInAtOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h);
        bed(level, bell.offset(8, 0, 10));
        bed(level, bell.offset(11, 0, 10));
        Villager local = villager(level, bell.offset(2, 0, -3));
        Listener p = new Listener(h, bell.offset(3, 0, 3));
        h.runAfterDelay(3, () -> {
            Villager carried = null, freed = null;
            try {
                var v = VillageMemory.of(level, bell);
                Settlers.consider(level, v);
                carried = villager(level, bell.offset(-3, 0, 2));
                carried.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bell.offset(400, 0, 0)));
                Settlers.broughtIn(carried, p);
                h.assertTrue(Settlers.homeOf(level, carried) == v, "Put down in the town after being carried: they live here now");
                h.assertTrue(v.people().people() == 2, "And the count says so: " + v.people().people());

                // Freed from a camp, they asked to be walked here: inside it, they move in on the next half second.
                freed = villager(level, bell.offset(4, 0, -4));
                freed.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bell.offset(-400, 0, 0)));
                Settlers.escort(level, freed, p, v);
                h.assertTrue(Settlers.escorted(freed) && freed.getTags().contains(Settlers.WANTS_HOME), "Walking with them");
                Villager f = freed;
                h.succeedWhen(() -> {
                    h.assertTrue(Settlers.homeOf(level, f) == v, "Brought where they asked, they move in");
                    h.assertFalse(Settlers.escorted(f) || f.getTags().contains(Settlers.WANTS_HOME), "and are walked no further");
                    h.assertTrue(v.people().people() == 3, "Three live here: " + v.people().people());
                    clear(h, local, p);
                });
            } catch (RuntimeException | AssertionError e) {
                clear(h, local, carried, freed, p);
                throw e;
            }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.revive")
    public static void anEmptyOrFallenTownLivesAgainWhenSomeoneMovesIn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h);
        bed(level, bell.offset(8, 0, 10));
        bed(level, bell.offset(11, 0, 10));
        Listener p = new Listener(h, bell.offset(3, 0, 3));
        h.runAfterDelay(3, () -> {
            Villager first = null, second = null;
            try {
                var v = VillageMemory.of(level, bell);
                Settlers.consider(level, v);
                h.assertTrue(v.people().people() == 0 && Settlers.deserted(v), "Nobody lives here");
                h.assertTrue(Settlers.populationSign(v)[1].equals("Nobody lives here") && Settlers.populationSign(v)[3].equals("Bring people here"),
                        "and the board asks for people");
                // Anyone who comes to an empty town is new to it, wherever they were before.
                first = villager(level, bell.offset(2, 0, 2));
                Settlers.consider(level, v);
                stayedAWhile(level, first);
                Settlers.consider(level, v);
                h.assertTrue(Settlers.homeOf(level, first) == v && v.people().people() == 1, "Someone moved in");
                h.assertTrue(v.people().revived() == Days.today(level) && p.heard(v.name() + " lives again"), "It lives again: " + p.heard);
                // A town that fell comes back the same way, and stops being fallen.
                v.fallen = true;
                h.assertTrue(Settlers.deserted(v), "Fallen is deserted");
                second = villager(level, bell.offset(-2, 0, 2));
                Settlers.consider(level, v);
                stayedAWhile(level, second);
                Settlers.consider(level, v);
                h.assertTrue(!v.fallen() && Settlers.homeOf(level, second) == v, "A fallen town lives again");
                h.assertTrue(p.heard("among the ruins"), "among the ruins: " + p.heard);
                h.assertTrue(BandChatter.news().stream().anyMatch(n -> n.line().contains("living in " + v.name() + " again")), "The radio says so");
                h.succeed();
            } finally { clear(h, first, second, p); }
        });
    }

    /** Keeps the chunks round {@code center} loaded and ticking (a town further out than the test's own ground). */
    private static void force(ServerLevel level, BlockPos center, boolean on) {
        for (int x = (center.getX() - R) >> 4; x <= (center.getX() + R) >> 4; x++)
            for (int z = (center.getZ() - R) >> 4; z <= (center.getZ() + R) >> 4; z++) level.setChunkForced(x, z, on);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.migrate")
    public static void aCrowdedTownSendsSomeoneToHelpAnEmptierOneGrow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // Seventy blocks apart: two towns, never one.
        BlockPos a = meadow(h, new BlockPos(-35, 0, 0), new BlockPos(35, 0, 0)), b = a.offset(70, 0, 0);
        force(level, middle(h), true);
        bed(level, b.offset(4, 0, 6));
        bed(level, b.offset(7, 0, 6));
        List<Villager> crowd = new ArrayList<>();
        // Forced chunks take a moment to start ticking; people come once they have.
        h.runAfterDelay(2, () -> {
            try {
                List<BlockPos> stand = new ArrayList<>();
                for (int i = 0; i < 8; i++) stand.add(a.offset(-3 + i % 4 * 2, 0, i < 4 ? -2 : 2));
                stand.add(b.offset(2, 0, -2));
                // Where each of them stands too: someone two blocks from the bell can be in the next chunk.
                h.assertTrue(LoadedGround.ticking(level, a, b) && LoadedGround.ticking(level, stand.toArray(BlockPos[]::new)), "Both towns are loaded and ticking");
                for (BlockPos at : stand) crowd.add(villager(level, at));
            } catch (RuntimeException | AssertionError e) { force(level, middle(h), false); clear(h); throw e; }
        });
        h.runAfterDelay(5, () -> {
            try {
                var from = VillageMemory.of(level, a);
                var to = VillageMemory.of(level, b);
                Settlers.consider(level, from);
                Settlers.consider(level, to);
                h.assertTrue(from.people().people() == 8 && to.people().people() == 1, "8 and 1: " + from.people().people() + " " + to.people().people());
                h.assertTrue(Settlers.wants(level, to) && !Settlers.wants(level, from), "The small town with a bed free would take someone");
                h.assertTrue(Settlers.donor(level, to, VillageMemory.all(level), false) == from, "and the crowded one near it can spare them");
                Villager goer = Settlers.goer(level, from);
                h.assertTrue(goer != null, "Someone free to go");
                UUID who = goer.getUUID();
                var data = goer.getVillagerData();
                h.assertTrue(Settlers.send(level, from, to, goer), "They set out");
                h.assertTrue(goer.isRemoved() && to.people().incoming().size() == 1 && from.people().people() == 7,
                        "On the road, off the world: removed " + goer.isRemoved() + ", on the way " + to.people().incoming().size() + ", left " + from.people().people());
                h.assertTrue(BandChatter.news().stream().anyMatch(n -> n.line().contains("off down the road from " + from.name() + " to " + to.name())),
                        "The radio says who's on the way");
                h.assertTrue(Settlers.populationSign(to)[3].equals("1 on the way"), "and so does the board: " + Settlers.populationSign(to)[3]);
                Settlers.arrivals(level, to);
                h.assertTrue(to.people().incoming().size() == 1, "Not before they've walked there");
                Settlers.arriveNow(level);
                Entity there = level.getEntity(who);
                h.assertTrue(there instanceof Villager x && x.isAlive() && Settlers.homeOf(level, x) == to, "The same person comes into town: " + there);
                Villager x = (Villager) there;
                h.assertTrue(x.getVillagerData().getType() == data.getType() && x.getVillagerData().getProfession() == data.getProfession(), "Still themselves");
                h.assertTrue(x.position().distanceTo(Vec3.atCenterOf(b)) > 20 && x.getX() < b.getX(), "At the edge of town, on the side they came from");
                GlobalPos home = x.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
                h.assertTrue(home != null && home.pos().distSqr(b) <= (long) Villages.RADIUS * Villages.RADIUS, "In a bed of their new town: " + home);
                h.assertTrue(to.people().incoming().isEmpty() && to.people().newcomers() == 1 && to.people().people() == 2, "Counted there");
                // Turned back on the road, someone goes home.
                Villager second = Settlers.goer(level, from);
                UUID back = second.getUUID();
                h.assertTrue(Settlers.send(level, from, to, second) && Settlers.turnBack(level) == 1, "Sent, then turned back");
                h.assertTrue(to.people().incoming().isEmpty() && from.people().incoming().size() == 1, "Now on their way home");
                Settlers.arriveNow(level);
                h.assertTrue(level.getEntity(back) instanceof Villager y && Settlers.homeOf(level, y) == from, "Home again");
                h.succeed();
            } finally {
                force(level, middle(h), false);
                clear(h, crowd.toArray(Entity[]::new));
            }
        });
    }

    /**
     * A family brought home (December 2026): a bell a player put down makes no town, whoever lives round it and whatever
     * happens there, near or far, until an admin founds one; and an admin can make a home of it again.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.home")
    public static void aFamilyRoundAPlayersOwnBellIsNoTown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h);
        PlayerBuilt.mark(level, bell);
        bed(level, bell.offset(3, 0, 4));
        Villager[] family = {villager(level, bell.offset(2, 0, 2)), villager(level, bell.offset(-2, 0, 2))};
        Listener p = new Listener(h, bell.offset(3, 0, 3));
        h.runAfterDelay(3, () -> {
            try {
                h.assertFalse(Villages.townBell(level, bell) || Villages.hasBell(level, bell.offset(4, 0, 0)), "Their own bell is no village's");
                h.assertTrue(Villages.nearestBell(level, bell, 8).isEmpty(), "and no event finds it");
                Growth.discover(level);
                VillageMemory.record(level, bell, "a meltdown", VillageMemory.Outcome.SAVED, p, List.of(p), 2, 2);
                Growth.kindness(level, bell);
                Growth.sheltered(level, bell);
                h.assertFalse(VillageMemory.remembers(level, bell), "Nothing that happens there makes it a town");
                h.assertTrue(VillageMemory.name(level, bell) == null, "It has no name");
                h.assertTrue(VillageMemory.get(level).isHomeBell(bell), "and it is known for a home from far off, unloaded");
                // The mark is what tells them apart: the same bell unmarked is the world's own.
                PlayerBuilt.clear(level, bell, bell);
                h.assertTrue(Villages.townBell(level, bell) && Villages.hasBell(level, bell.offset(4, 0, 0)), "A bell the world came with is a village's");
                PlayerBuilt.mark(level, bell);

                String said = Towns.found(level, bell.offset(3, 0, 0));
                h.assertTrue(VillageMemory.remembers(level, bell) && Villages.hasBell(level, bell.offset(4, 0, 0)), "An admin can still found one: " + said);
                Settlers.consider(level, VillageMemory.of(level, bell));
                h.assertTrue(VillageMemory.of(level, bell).people().people() == 2, "and its people are counted");
                said = Towns.forget(level, bell.offset(3, 0, 0));
                h.assertFalse(VillageMemory.remembers(level, bell) || Villages.hasBell(level, bell), "or make a home of it again: " + said);
                h.assertTrue(level.getBlockState(bell).is(Blocks.BELL) && family[0].isAlive(), "with the bell and the family left as they were");
                h.succeed();
            } finally { clear(h, family[0], family[1], p); }
        });
    }

    /** A town reaches out to every house in it as it grows, and counts everyone who lives there, near the bell or not, loaded or not. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "population.reach")
    public static void aTownThatGrowsCountsEveryoneInIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h, new BlockPos(-36, 0, 0));
        force(level, middle(h), true);
        BlockPos far = bed(level, bell.offset(70, 0, 8));   // past the 64 blocks every village starts with
        bed(level, bell.offset(8, 0, 8));
        List<Villager> folk = new ArrayList<>();
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(LoadedGround.ticking(level, bell, far, bell.offset(2, 0, 2), bell.offset(-1, 0, 2), bell.offset(3, 0, -2)), "The whole town is loaded and ticking");
                folk.add(villager(level, bell.offset(2, 0, 2)));
                folk.add(villager(level, bell.offset(-1, 0, 2)));
                folk.add(villager(level, bell.offset(3, 0, -2)));
            } catch (RuntimeException | AssertionError e) { force(level, middle(h), false); clear(h); throw e; }
        });
        h.runAfterDelay(5, () -> {
            try {
                var v = VillageMemory.of(level, bell);
                Settlers.consider(level, v);
                h.assertTrue(v.reach() == Villages.RADIUS && v.people().people() == 3 && v.people().beds() == 1,
                        "Three people and the one bed near the bell: " + v.people().people() + ", " + v.people().beds() + " within " + v.reach());
                // One of them moves into the house past the edge.
                Villager mover = folk.getFirst();
                mover.moveTo(Vec3.atBottomCenterOf(far.south(3)));
                mover.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), far));
                Settlers.consider(level, v);
                h.assertTrue(v.reach() > 70 && v.people().people() == 3, "The town reaches their house and still counts them: "
                        + v.people().people() + " within " + v.reach());
                h.assertTrue(v.people().beds() == 2 && Villages.hasBell(level, far) && Villages.bell(level, far).equals(bell)
                        && VillageMemory.near(level, far) == v, "Their bed is the town's, and their street is in it");
                h.assertTrue(Growth.furthest(level, bell) == v.reach() - Villages.EDGE, "and it can build out as far as that");
                // A home it built out there reaches further still, and is never forgotten when it is saved.
                v.homes.add(new Projects.Home(net.minecraft.resources.ResourceLocation.withDefaultNamespace("village/plains/houses/plains_small_house_1"),
                        bell.offset(100, 0, 0), net.minecraft.world.level.block.Rotation.NONE));
                Settlers.consider(level, v);
                int reach = v.reach();
                h.assertTrue(reach >= 116 && reach <= Villages.FURTHEST, "Out past the home it built: " + reach);
                // Someone last seen in a part of town that isn't loaded still lives there; someone gone from a loaded part doesn't.
                UUID away = UUID.randomUUID(), lost = UUID.randomUUID();
                v.people.roll.put(away, bell.offset(100_000, 0, 0).asLong());
                v.people.roll.put(lost, bell.offset(36, 0, 0).asLong());
                Settlers.count(level, v);
                h.assertTrue(v.people.roll.containsKey(away) && !v.people.roll.containsKey(lost) && v.people().people() == 4,
                        "Four with the one out of sight: " + v.people().people());
                var saved = VillageMemory.load(VillageMemory.get(level).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
                var same = saved.villageAt(bell);
                h.assertTrue(same.reach() == reach && same.people.roll.equals(v.people.roll), "Saved with the world");
                // Whoever dies is struck off at once.
                folk.get(1).discard();
                h.assertTrue(v.people.roll.size() == 3, "Struck off: " + v.people.roll.size());
                h.succeed();
            } finally {
                force(level, middle(h), false);
                clear(h, folk.toArray(Entity[]::new));
            }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "population.grace")
    public static void aCallFromFarOffGivesMoreTimeToGetThere(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        Listener p = new Listener(h, at.offset(200, 0, 0));
        try {
            int g = EmergencyBand.grace(level, at);
            int expect = (int) ((200 - EmergencyBand.GRACE_FROM) / EmergencyBand.GRACE_PACE * 20);
            h.assertTrue(Math.abs(g - expect) <= 1, "200 blocks off, a second for every six past 128: " + g + " ticks, not " + expect);
            p.setPos(Vec3.atBottomCenterOf(at.offset(20, 0, 0)));
            h.assertTrue(EmergencyBand.grace(level, at) == 0, "Close by, no more time");
            p.setPos(Vec3.atBottomCenterOf(at.offset(Math.min(EmergencyBand.range() - 1, 100_000), 0, 0)));
            h.assertTrue(EmergencyBand.grace(level, at) <= EmergencyBand.GRACE_MOST, "Never more than four minutes");
            h.assertTrue(EmergencyBand.coords(new BlockPos(412, 70, -96)).equals("X 412, Z -96"), "Coordinates read as X and Z");
            h.succeed();
        } finally { level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    /** Somebody may set out for another town once a day in each world with towns: the old world's roll isn't the new one's. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "population.rolls")
    public static void eachWorldRollsForWhoMoves(GameTestHelper h) {
        List<ServerLevel> worlds = Villages.worlds(h.getLevel().getServer());
        h.assertTrue(worlds.size() == 2, "The old world and the new one");
        ServerLevel old = worlds.getFirst();
        long time = old.getDayTime();
        try {
            for (ServerLevel world : worlds) Settlers.rolls(world);
            for (ServerLevel world : worlds) h.assertTrue(!Settlers.rolls(world), "Once a day: " + world.dimension().location());
            old.setDayTime(time + Days.DAY);
            for (ServerLevel world : worlds) h.assertTrue(Settlers.rolls(world) && !Settlers.rolls(world), "The next day, once each: " + world.dimension().location());
        } finally {
            old.setDayTime(time);
            for (ServerLevel world : worlds) Settlers.rolls(world);
        }
        h.succeed();
    }
}
