package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.reborn.NightGeometry.In;
import com.jayptucker.heroesevolved.reborn.NightGeometry.Six;
import com.jayptucker.heroesevolved.town.MainStreet;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Villagers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Volume Two, Chapter Two: the night Guynorman comes to town, in the town. What he does at a door is {@code guynorman/GuyErrandGameTests}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NightCallGameTests {
    private NightCallGameTests() {}

    /** He comes at three in the morning of the night after they have read it, whenever in the day that was. */
    @GameTest(template = "rewind_empty", batch = "reborn.night.words", timeoutTicks = 40)
    public static void heComesTheNightAfterAndItIsAllWrittenDown(GameTestHelper h) {
        long day = 30 * Days.DAY;
        h.assertTrue(NightCall.comes(day + 6_000) == day + NightCall.THREE, "Read by day: that night");
        h.assertTrue(NightCall.comes(day + 18_000) == day + Days.DAY + NightCall.THREE, "Read in the night: the next");
        h.assertTrue(!NightCall.due(day + 6_000, day + 13_000) && NightCall.due(day + 6_000, day + NightCall.THREE) && !NightCall.due(day + 6_000, day + NightCall.LATE), "At that hour, and not at any other");
        h.assertTrue(NightCall.due(day + 6_000, day + 4 * Days.DAY + NightCall.THREE), "and any night after it, if nobody was there");
        List<String> all = new ArrayList<>();
        for (String key : List.of("counts", "lost", "how", "send", "carried", "over", "missing")) {
            h.assertTrue(Language.getInstance().has("reborn.heroesevolved.night." + key), "It is written down: " + key);
            all.add(Language.getInstance().getOrDefault("reborn.heroesevolved.night." + key));
        }
        for (List<NightGeometry.Line> film : List.of(In.lines(), Six.lines())) film.forEach(l -> all.add(l.text()));
        for (Beat b : List.of(Beat.NIGHT, Beat.TAKEN)) all.add(b.lead);
        all.addAll(List.of(NightTown.ASKS, NightTown.SORRY, NightTown.NOT_MINE, NightTown.WHERE, NightTown.LOST, NightTown.NO));
        all.forEach(l -> GuynormanGameTests.said(h, l));
        h.succeed();
    }

    /** All of it, played: asked to Peter's, the street goes dark, doors, somebody woken and sent, a bell rung badly and then well, and dawn. */
    @GameTest(template = "rewind_empty", batch = "reborn.night.played", timeoutTicks = 24000)
    public static void heCallsAndTheBellStrikesSix(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        NightTown[] town = {null};
        Villager[] who = {null};
        long[] next = {0};
        int[] rung = {0, 0};
        List<BlockState> lamps = new ArrayList<>();
        List<BooleanSupplier> steps = List.of(
                () -> {
                    h.assertTrue(++rung[1] < 600, "He never comes: at " + hour(s) + ", shop " + OldPeter.there(s.world) + ", street " + NightTown.of(s.world) + ", team " + Team.enough(s.server, s.both(), Team.Quest.NIGHT) + ", cast " + Reborn.cast(s.server));
                    return NightCall.part() == NightCall.Part.IN && NightCall.ticks() >= 0;
                },
                () -> {
                    town[0] = NightCall.town();
                    for (BlockPos at : town[0].street.view.lamps()) lamps.add(s.world.getBlockState(at));
                    for (ServerPlayer p : s.both()) h.assertTrue(NightCall.watching(p) && NightCall.in(p) && "night".equals(Missions.at(p)), "Both of them watch it, and keep what they carry: " + Missions.at(p));
                    h.assertTrue(three(s), "It is three in the morning: " + hour(s));
                    return true;
                },
                () -> NightCall.ticks() > In.DARKENED + 4,
                () -> {
                    int lit = 0;
                    for (int i = 0; i < lamps.size(); i++) if (s.world.getBlockState(town[0].street.view.lamps().get(i)).equals(lamps.get(i))) lit++;
                    h.assertTrue(lit == 1, "One lamp is left: " + lit + " of " + lamps.size());
                    NightCall.skipped(s.left);
                    h.assertTrue(!NightCall.watching(s.left) && NightCall.watching(s.right), "Skipped by one, and not by the other");
                    NightCall.skipped(s.right);
                    return true;
                },
                () -> NightCall.part() == NightCall.Part.ROUND,
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.NIGHT) && town[0].broken(0) && GuyFight.now() != null && GuyFight.now().errand() != null, "He is in the street, and the first door is off its hinges");
                    h.assertTrue(!(s.world.getBlockState(town[0].doors.getFirst().at()).getBlock() instanceof DoorBlock), "It lies in the road");
                    // Somebody asleep in the third house he goes to.
                    MainStreet.Door d = town[0].doors.get(2);
                    Vec3 in = Supper.ground(s.world, Vec3.atBottomCenterOf(d.at().relative(d.out(), -2)));
                    who[0] = Villagers.actor(s.world);
                    who[0].moveTo(in.x, in.y, in.z);
                    s.world.addFreshEntity(who[0]);
                    h.assertTrue(town[0].people().contains(who[0]), "They live on this street: " + in);
                    s.left.moveTo(in.x, in.y, in.z);
                    return true;
                },
                () -> town[0].woken(who[0]),
                () -> {
                    h.assertTrue(!town[0].sent(who[0]), "Awake, and standing there");
                    var asks = new PlayerInteractEvent.EntityInteract(s.left, InteractionHand.MAIN_HAND, who[0]);
                    NightCall.interact(asks);
                    h.assertTrue(asks.isCanceled() && town[0].sent(who[0]), "Told to go to Peter's, and nothing else is said to them");
                    return true;
                },
                () -> { h.assertTrue(who[0].isAlive(), "Nobody dies"); return town[0].saved == 1; },
                () -> {
                    Vec3 by = town[0].stage.green(NightGeometry.RINGS, 0, .1);
                    s.right.moveTo(by.x, by.y, by.z);
                    s.right.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(town[0].bell));
                    // Twice, much too soon after each other: that isn't a clock.
                    ring(s, town[0]);
                    next[0] = s.world.getGameTime() + 12;
                    return true;
                },
                () -> { h.assertTrue(s.world.getGameTime() < next[0] - 10 || town[0].strokes() == 1, "He counts it: " + town[0].strokes()); return s.world.getGameTime() >= next[0]; },
                () -> { ring(s, town[0]); return true; },
                () -> town[0].strokes() == 0,
                () -> {
                    if (NightCall.part() == NightCall.Part.SIX) return true;
                    if (s.world.getGameTime() < next[0] + 80) return false;
                    h.assertTrue(town[0].strokes() == rung[0] && rung[0] < 6, "He counts along: " + town[0].strokes() + " of " + rung[0]);
                    // (By now he is there, and whoever rings it in here doesn't step out of his way.)
                    for (ServerPlayer p : s.both()) p.setHealth(p.getMaxHealth());
                    ring(s, town[0]);
                    next[0] = s.world.getGameTime();
                    rung[0]++;
                    return false;
                },
                () -> {
                    h.assertTrue(rung[0] == 6 && GuyFight.now() == null, "On the sixth he stops: " + rung[0]);
                    for (ServerPlayer p : s.both()) h.assertTrue(NightCall.watching(p), "Both of them see it: " + p.position() + ", " + p.getHealth() + " left, bell " + town[0].bell);
                    return true;
                },
                () -> NightCall.ticks() > Six.LAST + 10,
                () -> {
                    NightGeometry.Stage at = town[0].stage;
                    h.assertTrue(!town[0].broken(0), "He has stood the door up again");
                    for (int i = 0; i < lamps.size(); i++) h.assertTrue(s.world.getBlockState(town[0].street.view.lamps().get(i)).equals(lamps.get(i)), "Lamp " + i + " is on again");
                    Vec3 last = at.under(at.last());
                    h.assertTrue(near(last, s.left.position()) > 4 && near(last, s.right.position()) > 4 && near(last, ClaireBack.actor().position()) > 4, "And nobody is under the last of them");
                    h.assertTrue(java.util.stream.IntStream.range(0, lamps.size()).filter(i -> i != at.last()).anyMatch(i -> near(at.under(i), s.left.position()) < 2), "whoever isn't missing is under another: " + s.left.position());
                    return true;
                },
                () -> !NightCall.playing(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.TAKEN) && hour(s) < 40, "He has gone home, and it is dawn: " + Reborn.beat(s.server) + " at " + hour(s));
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.SIX, p.getUUID()), "It counts");
                    h.assertTrue(s.world.getBlockState(town[0].doors.getFirst().at()).getBlock() instanceof DoorBlock && s.data.kept().isEmpty(), "The street is as it was");
                    who[0].discard();
                    return true;
                });
        s.play(h, steps);
    }

    /** No two towns are the same: where the street climbs there is a step before Peter's door, and his can be the last house on it. There is a night in those too (played with four, there was none). */
    @GameTest(template = "rewind_empty", batch = "reborn.night.streets", timeoutTicks = 4000)
    public static void everyStreetHasANight(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        s.server.overworld().setDayTime(30 * Days.DAY + 9_000);
        s.play(h, List.of(() -> OldPeter.actor() != null && NightTown.of(s.world) != null, () -> {
            java.util.Map<BlockPos, BlockState> was = new java.util.LinkedHashMap<>();
            java.util.function.BiConsumer<BlockPos, BlockState> puts = (at, is) -> { was.putIfAbsent(at, s.world.getBlockState(at)); s.world.setBlock(at, is, 2 | 16); };
            MainStreet street = MainStreet.of(s.world);
            MainStreet.Door his = street.doors(s.world).stream().filter(d -> d.is().equals(Tour.Stop.SHOP.building)).findFirst().orElseThrow();
            try {
                for (Block step : List.of(Blocks.SMOOTH_STONE_SLAB, Blocks.SMOOTH_STONE)) {
                    for (int far = 2; far <= 4; far++) puts.accept(his.at().relative(his.out(), far), step.defaultBlockState());
                    h.assertTrue(NightTown.of(s.world) != null, "A step up to the street, of " + step + ": there is room for him all the same");
                }
                for (MainStreet.Door d : street.doors(s.world)) if (d.right() * his.right() < 0 && d.down() > his.down()) puts.accept(d.at(), Blocks.AIR.defaultBlockState());
                NightTown last = NightTown.of(s.world);
                h.assertTrue(last != null && last.doors.getFirst().right() * his.right() < 0, "Nobody across the street lives farther on than Peter: he begins across the street all the same");
            } finally { List.copyOf(was.entrySet()).reversed().forEach(e -> s.world.setBlock(e.getKey(), e.getValue(), 2 | 16)); }
            return true;
        }));
    }

    /** The console's way through it, and out of the middle of it: then it hasn't happened, and he comes again. */
    @GameTest(template = "rewind_empty", batch = "reborn.night.console", timeoutTicks = 12000)
    public static void theConsoleBringsHimAndSendsHimHome(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        List<String> words = java.util.Arrays.stream(RebornAdmin.WORDS).filter(java.util.Objects::nonNull).toList();
        h.assertTrue(words.size() == java.util.Set.copyOf(words).size(), "No two of them are called the same in chat: " + words);
        s.server.overworld().setDayTime(30 * Days.DAY + 9_000);
        BlockPos[] first = {null};
        BlockState[] wood = {null};
        List<BooleanSupplier> steps = List.of(
                () -> OldPeter.actor() != null && NightTown.of(s.world) != null,
                () -> {
                    first[0] = NightTown.of(s.world).doors.getFirst().at();
                    wood[0] = shut(s, first[0]);
                    String said = RebornAdmin.start(s.server, null, 29);
                    h.assertTrue(NightCall.playing() && three(s), said);
                    return true;
                },
                () -> NightCall.ticks() > 60,
                () -> { h.assertTrue(RebornAdmin.start(s.server, null, 29).contains("Peter's door"), "The film is over"); return true; },
                () -> NightCall.part() == NightCall.Part.ROUND,
                () -> {
                    h.assertTrue(!shut(s, first[0]).equals(wood[0]), "The door is broken");
                    RebornAdmin.to(s.server, Beat.PLAN);
                    h.assertTrue(!NightCall.playing() && GuyFight.now() == null && shut(s, first[0]).equals(wood[0]), "Broken off, and the street is as it was");
                    s.server.overworld().setDayTime(31 * Days.DAY + 9_000);
                    return true;
                },
                () -> OldPeter.actor() != null,
                () -> { RebornAdmin.start(s.server, null, 29); return NightCall.playing(); },
                () -> { RebornAdmin.start(s.server, null, 29); return true; },
                () -> NightCall.part() == NightCall.Part.ROUND,
                () -> { h.assertTrue(RebornAdmin.start(s.server, null, 29).contains("strikes six") && NightCall.part() == NightCall.Part.SIX, "It strikes six"); return true; },
                () -> NightCall.ticks() > 5,
                () -> { h.assertTrue(RebornAdmin.start(s.server, null, 29).contains("gone home"), "and he goes"); return true; },
                () -> Reborn.at(s.server, Beat.TAKEN),
                () -> { h.assertTrue(!NightCall.playing() && shut(s, first[0]).equals(wood[0]) && s.data.kept().isEmpty(), "All of it put back"); return true; });
        s.play(h, steps);
    }

    // ------------------------------------------------------------------

    private static long hour(BeamGameTests.Told s) { return Math.floorMod(s.server.overworld().getDayTime(), Days.DAY); }
    /** (The clock is held once a second.) */
    private static boolean three(BeamGameTests.Told s) { return hour(s) >= NightCall.THREE && hour(s) <= NightCall.THREE + 25; }
    /** What is there, and a door as if it were shut: whoever lives behind it opens it and shuts it when they like. */
    private static BlockState shut(BeamGameTests.Told s, BlockPos at) {
        BlockState is = s.world.getBlockState(at);
        return is.hasProperty(BlockStateProperties.OPEN) ? is.setValue(BlockStateProperties.OPEN, false) : is;
    }
    private static double near(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    private static void ring(BeamGameTests.Told s, NightTown town) {
        h(((BellBlock) s.world.getBlockState(town.bell).getBlock()).attemptToRing(s.world, town.bell, Direction.NORTH));
        town.touches(s.right);
    }
    private static void h(boolean rang) { if (!rang) throw new AssertionError("There is a bell"); }

    /** They have read what he left; it is just before three in the morning, and both of them are in front of Peter's. */
    private static BeamGameTests.Told begin(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.after = () -> {
            NightCall.stop();
            ClaireBack.stop();
            Gathering.stop();
        };
        try {
            OldPeter.Shop shop = OldPeter.shop(s.world);
            s.hold(shop.counter(), 5);
            s.hold(s.town.plan.bell(), 5);
            for (int i = 0; i < 2; i++) {
                ServerPlayer p = s.both().get(i);
                BlockPos at = shop.doorway().relative(shop.out(), 2).relative(shop.out().getClockWise(), i * 2 - 1);
                s.into(p, at);
                Vec3 on = Supper.ground(s.world, Vec3.atBottomCenterOf(at));
                p.moveTo(on.x, on.y, on.z);
                p.setOnGround(true);
                p.setInvulnerable(true);
            }
            // (Awake, and not only lying in them.)
            s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.SUNBORN));
            h.assertTrue(Team.enough(s.server, s.both(), Team.Quest.NIGHT), "They have Sunborn with them");
            s.server.overworld().setDayTime(30 * Days.DAY + NightCall.THREE - 60);
            s.data.flag(Aftermath.TOLD, true);
            s.data.beat = Beat.PLAN;
            s.data.since = 30 * Days.DAY + 6_000;
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        return s;
    }
}
