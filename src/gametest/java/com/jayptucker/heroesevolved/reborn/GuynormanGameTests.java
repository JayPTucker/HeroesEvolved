package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.town.LabWreckTestHelp;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;


/** Volume Two, Chapter Two, at Guynorman's: supper and how it ends, three nights of hammering, and what he left under his kitchen. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuynormanGameTests {
    private static final int LONGEST = 330;
    /** What nobody may say here: what Claire is for, whose doing the light in the sun was, and what he put in his arm. */
    private static final List<String> NEVER = List.of("catalyst", "sacrifice", "sword is whole", "electro", "endborn", "injected", "monster", "claire's blood");

    private GuynormanGameTests() {}

    static void said(GameTestHelper h, String l) {
        h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= LONGEST, "(" + l.length() + "): " + l);
        for (String no : NEVER) h.assertTrue(!l.toLowerCase(Locale.ROOT).contains(no), "Not here: " + l);
    }

    /** One beat after another, room for everybody round his table, and nothing on it left in the air when it goes dark. */
    @GameTest(template = "rewind_empty", batch = "reborn.guy.film", timeoutTicks = 40)
    public static void everyBeatOfSupperFollowsTheLast(GameTestHelper h) {
        int[] beats = {GLANCE, REMEMBERS, TONIGHT, OUT.at(), THEM_SEEN, AGAIN.at(), DRAWER, LEANS, BACK, SHOUT.at(), SWEEP, HANGS, SPENT, DARK, STREET, LIGHT, SLAM, BOLT, clock(0), clock(1), clock(2), clock(3), clock(4), clock(5), clock(6), clock(7), clock(8), LAMPS, ALONE, PINCHED, ANSWERS, REACHED, TURNS, END};
        for (int i = 1; i < beats.length; i++) h.assertTrue(beats[i] > beats[i - 1], "Beat " + i + " at " + beats[i] + " comes after " + beats[i - 1]);
        h.assertTrue(AGAIN.at() >= OUT.said() && SHOUT.at() >= AGAIN.said() && END < 20 * 60, "He is heard, and it is under a minute: " + END);
        LINES.forEach(l -> said(h, l.text()));
        // Nine evenings, one clock to each. The six without her get shorter; and they go in the order he would least like, whole for a moment first.
        h.assertTrue(EVENINGS.size() == CLOCKS && evening(CLOCKS) == TONIGHT && remembered(REMEMBERS - 1) < 0 && remembered(TONIGHT) < 0, "One evening to each clock");
        for (int i = 0; i < CLOCKS; i++) {
            h.assertTrue(remembered(evening(i)) == i && remembered(evening(i + 1) - .1F) == i && (i < 4 || EVENINGS.get(i).lasts() < EVENINGS.get(i - 1).lasts()), "Evening " + i + " is on, and shorter than the last");
            h.assertTrue(EVENINGS.get(i).kept() < EVENINGS.get(i).lasts() && goes(i) == CLOCKS - 1 - i, "and one moment of it is kept");
            h.assertTrue(going(clock(i) + 2.5F) == i && going(clock(i) + 2 + whole(i) + BREAKS) < 0 && (i == 0 || clock(i) > clock(i - 1) + 2 + whole(i - 1) + BREAKS), "It goes with clock " + i + ", and there is a street between two");
        }
        // Time hangs, and catches up with itself.
        for (float t = SWEEP; t < DARK; t += .5F) h.assertTrue(Math.abs(when(moves(t)) - t) < .01F && moves(t + .5F) > moves(t), "On and on: " + t);

        Map<BlockPos, BlockState> cells = new HashMap<>();
        Blueprint.load("town/" + TownPlan.LAB.id()).cells().forEach(c -> cells.put(c.offset().immutable(), c.state()));
        List<Vec3> stand = new ArrayList<>(List.of(HIS));
        for (int i = 0; i < 8; i++) stand.add(player(i));
        for (int i = 0; i < stand.size(); i++) {
            Vec3 at = stand.get(i);
            for (double up = .1; up < 1.8; up += .5) for (double[] side : new double[][] {{0, 0}, {.28, 0}, {-.28, 0}, {0, .28}, {0, -.28}}) {
                BlockPos cell = BlockPos.containing(at.add(side[0], up, side[1]));
                BlockState s = cells.get(cell);
                if (s != null && !s.isAir()) for (var box : s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs())
                    h.assertTrue(!box.move(cell).contains(at.add(side[0], up, side[1])), "Room to stand at " + at + ": " + s + " at " + cell);
            }
            for (int j = 0; j < i; j++) h.assertTrue(at.distanceTo(stand.get(j)) > .75, "Nobody stands in anybody: " + i + " and " + j);
        }
        int hers = 0;
        for (int i = 0; i < TABLE.size(); i++) {
            Vec3 on = thrown(i, 0), off = thrown(i, DARK);
            h.assertTrue(on.x > 5 && on.x < 10 && on.z > 24 && on.z < 26 && on.y > TOP - .01, "On the table: " + on);
            if (TABLE.get(i).hers()) { hers++; h.assertTrue(off.equals(on) && lands(i) < 0, "He leaves her place as it is"); continue; }
            h.assertTrue(thrown(i, HANGS + HUNG / 2F).y > TOP + .1 || on.x > 8, "It hangs over the table: " + thrown(i, HANGS + HUNG / 2F));
            h.assertTrue(lands(i) > SWEEP && lands(i) < SPENT && off.y < FLOOR + .1 && off.x > 2.5 && off.x < 13 && off.z > 20 && off.z < 24, "On his kitchen floor by " + lands(i) + ": " + off);
        }
        h.assertTrue(hers == 2 && glows(DRAWER + 6) > .5F && glows(0) == 0 && glows(BACK + 16) == 0, "Her soup and her bread; and the drawer answers him");
        h.assertTrue(glows(ANSWERS) == 0 && glows(TURNS) > .5F && creeps(ANSWERS) == 0 && creeps(REACHED) == 1, "and once he is alone it doesn't stop");
        for (int i = 0; i < STANDS.size(); i++) h.assertTrue(falls(i) < SPENT && stood(i, falls(i)).y < FLOOR + .2, "His candles, and the dish: " + stood(i, falls(i)));
        h.succeed();
    }

    /** Nights are counted from dusk to dawn, whenever in a day he threw them out. */
    @GameTest(template = "rewind_empty", batch = "reborn.guy.nights", timeoutTicks = 40)
    public static void nightsAreCountedByTheirDawns(GameTestHelper h) {
        long day = Days.DAY;
        for (long at : new long[] {500, 6_000, 12_000, EVENING}) {
            h.assertTrue(Hammering.nights(at, at + 100) == 0 && Hammering.nights(at, 18_000) == 0 && Hammering.nights(at, 22_999) == 0, "None yet, thrown out at " + at);
            h.assertTrue(Hammering.nights(at, 23_000) == 1 && Hammering.nights(at, day + 20_000) == 1 && Hammering.nights(at, 2 * day + 23_100) == 3, "One, then three, thrown out at " + at);
        }
        // Thrown out in the middle of one, that one counts for as much of it as there is.
        h.assertTrue(Hammering.nights(15_000, 15_100) <= 0 && Hammering.nights(15_000, day + 6_000) <= 1, "At night: " + Hammering.nights(15_000, day + 6_000));
        h.succeed();
    }

    /** Everything that is said and written there. */
    @GameTest(template = "rewind_empty", batch = "reborn.guy.words", timeoutTicks = 100)
    public static void nobodySaysWhatHeHasDone(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        try {
            StoryActorEntity her = StoryActorEntity.spawn(s.world, Role.CLAIRE_FALLEN, lab(s).at(7.5, 1, 22.6), 0, "reborn_test"), him = StoryActorEntity.spawn(s.world, Role.GUYNORMAN, lab(s).at(HIS.x, HIS.y, HIS.z), 0, "reborn_test");
            List<String> all = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                all.addAll(DialogueTestSupport.lines(Supper.script(s.world, lab(s), him, her, s.left, s.both())));
                s.right.getInventory().add(new ItemStack(ModItems.LILY_SCARF.get()));
            }
            h.assertTrue(all.stream().anyMatch(l -> l.startsWith("Then go and get mine")), "He asks for the one thing they can't do");
            for (Underneath.Find f : Underneath.Find.values()) {
                String key = "reborn.heroesevolved.below." + f.id();
                h.assertTrue(Language.getInstance().has(key), "It is written down: " + key);
                all.add(Language.getInstance().getOrDefault(key));
                all.addAll(f.peter);
                h.assertTrue(Underneath.at(s.world, f) != null, "It is somewhere: " + f);
            }
            for (String key : List.of("supper.laid", "supper.small", "supper.sews", "supper.scarf", "supper.all", "supper.nine", "quiet.door.night", "quiet.door.day", "quiet.out", "below.gone")) {
                h.assertTrue(Language.getInstance().has("reborn.heroesevolved." + key), "It is written down: " + key);
                all.add(Language.getInstance().getOrDefault("reborn.heroesevolved." + key));
            }
            for (Beat b : List.of(Beat.HOME, Beat.QUIET, Beat.DOWN, Beat.PLAN)) { all.add(b.lead); if (!b.track.isEmpty()) all.add(b.track); }
            all.forEach(l -> said(h, l));
            her.discard();
            him.discard();
        } finally { s.close(); EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** All of it, played: supper, the street, his bolted door, three nights, the way down, what is there, and Peter on the radio; then back to before it. */
    @GameTest(template = "rewind_empty", batch = "reborn.guy.played", timeoutTicks = 24000)
    public static void heThrowsThemOutAndGoesQuiet(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        PictureHouse.Spot lab = lab(s);
        List<Underneath.Find> finds = List.of(Underneath.Find.values());
        int[] at = {0, 0};
        List<BooleanSupplier> steps = List.of(
                () -> Neighbour.guynorman() != null && ClaireBack.actor() != null,
                () -> {
                    // (She goes with them, in at his door.)
                    ground(s);
                    return Supper.playing();
                },
                () -> { h.assertTrue(Reborn.track(s.left).line().contains("Guynorman"), "Where to: " + Reborn.track(s.left)); return true; },
                () -> Supper.ticks() >= BACK,
                () -> {
                    StoryActorEntity guy = Neighbour.guynorman();
                    h.assertTrue(Supper.watching(s.left) && Supper.watching(s.right) && "guynorman".equals(Missions.at(s.left)), "Both of them, in the middle of it: " + Missions.at(s.left));
                    h.assertTrue(guy.getItemBySlot(EquipmentSlot.OFFHAND).is(ModItems.LILY_SCARF.get()) && !s.right.getInventory().contains(i -> i.is(ModItems.LILY_SCARF.get())), "He has her scarf, and they haven't");
                    h.assertTrue(ClaireBack.actor().isPassenger(), "She sits in his chair");
                    return true;
                },
                () -> Supper.ticks() >= SWEEP + 2,
                () -> { h.assertTrue(Neighbour.guynorman().pose() == Pose.SWEEPS, "It all goes: " + Neighbour.guynorman().pose()); return true; },
                () -> Supper.ticks() >= LIGHT,
                () -> {
                    for (ServerPlayer p : s.both()) h.assertTrue(!Hammering.inside(lab, p.position()) && p.position().distanceTo(lab.at(DOOR.x, 1, DOOR.z)) < 9, "In the street: " + p.position());
                    h.assertTrue(!Hammering.inside(lab, ClaireBack.actor().position()), "and she is");
                    return true;
                },
                () -> Supper.ticks() >= LAMPS + 1,
                () -> { h.assertTrue(Supper.dark(), "His dome has gone dark"); return true; },
                () -> Reborn.at(s.server, Beat.QUIET),
                s.wait(45),
                () -> {
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.SUPPER, p.getUUID()), "It counts");
                    h.assertTrue(Neighbour.guynorman() == null && !Supper.playing(), "Nobody sees him again");
                    h.assertTrue(s.data.flag(Hammering.GROUND) && !s.data.flag(Hammering.BELOW), "His kitchen is broken up, and there is still no way down");
                    int[] is = LabWreckTestHelp.count(s.world, LabWreck.Part.GROUND);
                    h.assertTrue(is[0] >= is[1] * .97, "As it is drawn: " + is[0] + " of " + is[1]);
                    h.assertTrue(Hammering.quiet(s.server), "The tall ones keep away");
                    // His door.
                    BlockPos door = lab.cell(10, 1, 1);
                    h.assertTrue(s.world.getBlockState(door).getBlock() instanceof DoorBlock && !s.world.getBlockState(door).getValue(DoorBlock.OPEN), "Shut: " + s.world.getBlockState(door));
                    var used = new PlayerInteractEvent.RightClickBlock(s.left, InteractionHand.MAIN_HAND, door.above(), new BlockHitResult(Vec3.atCenterOf(door), net.minecraft.core.Direction.NORTH, door, false));
                    Hammering.door(used);
                    h.assertTrue(used.isCanceled(), "and bolted");
                    // Nobody gets in some other way.
                    Vec3 street = s.left.position(), in = lab.at(8, 1.1, 22.5);
                    s.left.moveTo(in.x, in.y, in.z);
                    Hammering.keepOut(s.world, lab, s.left);
                    h.assertTrue(s.left.position().distanceTo(street) < 1.5, "Out again, where they were: " + s.left.position());
                    h.assertTrue(Reborn.track(s.left).line().contains("time") && RebornAdmin.status(s.server).contains("bolted"), "They are told to wait: " + Reborn.track(s.left));
                    return true;
                },
                // The evenings: she is on his bench, and upstairs for the night.
                () -> { hour(s, 2, OldPeter.BENCH + 300); s.data.since = (s.server.overworld().getDayTime() / Days.DAY - 2) * Days.DAY + 6_000; toShop(s); return true; },
                () -> OldPeter.actor() != null && ClaireBack.actor() != null,
                () -> { ground(s); return s.data.flag(Hammering.HEARD); },
                () -> { h.assertTrue(Hammering.nights(s.server) == 2, "The third evening: " + Hammering.nights(s.server)); hour(s, 2, OldPeter.IN + 200); return true; },
                () -> ClaireBack.actor() == null,
                () -> s.data.flag(Hammering.TOLD),
                () -> { h.assertTrue(Reborn.at(s.server, Beat.QUIET), "Not before the third morning"); hour(s, 3, 1_000); return true; },
                () -> Reborn.at(s.server, Beat.DOWN),
                () -> s.data.flag(Hammering.OPEN),
                () -> {
                    int[] is = LabWreckTestHelp.count(s.world, LabWreck.Part.BELOW);
                    h.assertTrue(is[0] >= is[1] * .97, "Broken up below as it is drawn: " + is[0] + " of " + is[1]);
                    h.assertTrue(s.world.getBlockState(lab.cell(10, 1, 1)).getValue(DoorBlock.OPEN), "His door stands open");
                    h.assertTrue(Reborn.track(s.left).line().contains("Look in"), "Where to: " + Reborn.track(s.left));
                    return true;
                },
                () -> {
                    // Everything he left, looked at from whatever side it can be seen from.
                    if (at[0] == finds.size()) return true;
                    Underneath.Find f = finds.get(at[0]);
                    if (s.data.flag(f.flag())) { at[0]++; at[1] = 0; return false; }
                    if (Dialogue.of(s.left) != null || h.getTick() % 6 != 0) return false;
                    Vec3 it = Underneath.at(s.world, f);
                    double a = at[1]++ * Math.PI / 5;
                    Vec3 from = it.add(Math.cos(a) * 1.8, -.3, Math.sin(a) * 1.8);
                    h.assertTrue(at[1] < 60, "Nobody can see " + f + " at " + it);
                    s.left.moveTo(from.x, from.y, from.z);
                    s.right.moveTo(from.x, from.y, from.z);
                    s.left.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, it);
                    return false;
                },
                () -> { h.assertTrue("guynorman".equals(Missions.at(s.left)) || Reborn.at(s.server, Beat.PLAN), "Down there: " + Missions.at(s.left) + " at " + s.left.position()); return true; },
                () -> Reborn.at(s.server, Beat.PLAN),
                () -> {
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.BELOW, p.getUUID()), "It counts");
                    h.assertTrue(Hammering.quiet(s.server) && NightCall.waits(s.server) && Reborn.lead(s.left).contains("clocks"), "And the tall ones leave the night to him: " + Reborn.lead(s.left));
                    // Back to before any of it: his house is whole.
                    RebornAdmin.to(s.server, Beat.CLAIRE);
                    return true;
                },
                () -> !s.data.flag(Hammering.GROUND) && !s.data.flag(Hammering.BELOW),
                () -> {
                    for (LabWreck.Part part : LabWreck.Part.values()) h.assertTrue(LabWreckTestHelp.whole(s.world, part), "Whole again: " + part);
                    h.assertTrue(!s.data.flag(Supper.HAS_IT) && !s.data.flag(Underneath.Find.PLAN.flag()), "Nothing has been found, and he hasn't her scarf");
                    return true;
                });
        s.play(h, steps);
    }

    /** The console's own way through it, and out of the middle of it. */
    @GameTest(template = "rewind_empty", batch = "reborn.guy.console", timeoutTicks = 12000)
    public static void theConsoleGoesThroughHisDoor(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        List<BooleanSupplier> steps = List.of(
                () -> Neighbour.guynorman() != null,
                () -> { h.assertTrue(RebornAdmin.start(s.server, null, 26).equals("They have told him.") && Supper.ticks() >= -1, "It ends"); return true; },
                () -> Supper.ticks() > LEANS,
                () -> { RebornAdmin.to(s.server, Beat.HOME); h.assertTrue(!Supper.playing() && !Supper.watching(s.left), "Broken off, and it hasn't happened"); return true; },
                () -> { ground(s); return Neighbour.guynorman() != null; },
                () -> { RebornAdmin.start(s.server, null, 26); return true; },
                () -> Supper.ticks() > LEANS,
                () -> {
                    h.assertTrue(RebornAdmin.start(s.server, null, 26).contains("bolted") && Reborn.at(s.server, Beat.QUIET), "Over at once");
                    for (ServerPlayer p : s.both()) h.assertTrue(!Hammering.inside(lab(s), p.position()), "They are in the street all the same: " + p.position());
                    h.assertTrue(RebornAdmin.start(s.server, null, 28).contains("isn't open"), "Not yet");
                    h.assertTrue(RebornAdmin.start(s.server, null, 27).contains("standing open") && Reborn.at(s.server, Beat.DOWN), "Three nights gone");
                    h.assertTrue(RebornAdmin.start(s.server, null, 28).contains("walls") && Reborn.at(s.server, Beat.PLAN), "and read");
                    return true;
                });
        s.play(h, steps);
    }

    // ------------------------------------------------------------------

    private static PictureHouse.Spot lab(BeamGameTests.Told s) { return TrackerScene.lab(s.world); }
    private static void hour(BeamGameTests.Told s, int day, int hour) { s.server.overworld().setDayTime((30L + day) * Days.DAY + hour); }
    private static void toShop(BeamGameTests.Told s) {
        OldPeter.Shop shop = OldPeter.shop(s.world);
        s.hold(shop.counter(), 3);
        Vec3 by = Vec3.atBottomCenterOf(shop.bench().getFirst().relative(shop.out(), 3));
        for (ServerPlayer p : s.both()) p.moveTo(by.x, by.y, by.z);
        ground(s);
    }
    private static void ground(BeamGameTests.Told s) { for (ServerPlayer p : s.both()) p.setOnGround(true); }

    /** Claire is home, by day; the two of them are in his kitchen, and one of them has the scarf. */
    private static BeamGameTests.Told begin(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.after = () -> {
            Supper.stop();
            ClaireBack.stop();
            Hammering.stop(s.server, Beat.TOWN);
            Underneath.stop(s.server, Beat.TOWN);
            if (lab(s) != null) for (LabWreck.Part part : LabWreck.Part.values()) LabWreck.set(s.world, part, false);
        };
        try {
            PictureHouse.Spot lab = lab(s);
            s.hold(BlockPos.containing(lab.at(10, 1, 16)), 3);
            for (int i = 0; i < 2; i++) {
                ServerPlayer p = s.both().get(i);
                Vec3 at = lab.at(player(i).x, player(i).y, player(i).z);
                s.into(p, BlockPos.containing(at));
                p.moveTo(at.x, at.y, at.z);
                p.setInvulnerable(true);
            }
            ground(s);
            s.right.getInventory().add(new ItemStack(ModItems.LILY_SCARF.get()));
            s.server.overworld().setDayTime(30 * Days.DAY + 6_000);
            s.data.flag(Aftermath.TOLD, true);
            s.data.beat = Beat.HOME;
            s.data.since = 30 * Days.DAY + 6_000;
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        return s;
    }
}
