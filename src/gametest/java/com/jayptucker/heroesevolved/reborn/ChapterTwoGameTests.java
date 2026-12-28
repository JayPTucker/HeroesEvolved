package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.Turning;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.PlayerHomesTestSupport;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import com.jayptucker.heroesevolved.worldwalking.ShopDoor;
import com.jayptucker.heroesevolved.worldwalking.WalkerData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.ReunionGeometry.*;

/** Volume Two, Chapter Two: the lamp in his window, what came down in the wood, who was there first, and the bell over Peter's door. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ChapterTwoGameTests {
    /** The most that fits the dialogue box, as in {@link RebornSceneGameTests}. */
    private static final int LONGEST = 330;
    /** What nobody may say yet: what is coming to the sun is known, but not that she has anything to do with it, nor what the tall ones hide. */
    private static final List<String> NEVER = List.of("catalyst", "flare", "sacrifice", "sword is whole", "electro", "need you", "chosen");

    private ChapterTwoGameTests() {}

    private static void said(GameTestHelper h, String l) {
        h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= LONGEST, "(" + l.length() + "): " + l);
        for (String no : NEVER) h.assertTrue(!l.toLowerCase(Locale.ROOT).contains(no), "Not here: " + l);
    }

    /** One line after another, every one of them read before the next; every beat after the one before it; and room for everybody in that shop. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.film", timeoutTicks = 40)
    public static void everyBeatOfTheReunionFollowsTheLast(GameTestHelper h) {
        for (int i = 1; i < LINES.size(); i++) h.assertTrue(LINES.get(i).at() >= LINES.get(i - 1).said() && (LINES.get(i).who() == LINES.get(i - 1).who() || LINES.get(i).at() >= LINES.get(i - 1).read()),
                "The box is free for: " + LINES.get(i).text());
        LINES.forEach(l -> said(h, l.text()));
        int[] beats = {LOOKS, GOES, DARK, BELL, LIGHT, SHUT.at(), SIGN.at(), DROPS, LATE.at(), PETER.at(), TURNS, OLD.at(), COMES, NOW.at(), WEEPS, HUG, PARTS, NEVER_AT, PAST, ANY.at(), SEES, TAKES, GONE.at(), SCARF, ANYWAY.at(), END};
        for (int i = 1; i < beats.length; i++) h.assertTrue(beats[i] > beats[i - 1], "Beat " + i + " at " + beats[i] + " comes after " + beats[i - 1]);
        h.assertTrue(END < 20 * 100, "It isn't an hour long: " + END);

        Map<BlockPos, BlockState> cells = new HashMap<>();
        Blueprint.load("town/shops/general_store").cells().forEach(c -> cells.put(c.offset().immutable(), c.state()));
        List<Vec3> stand = new ArrayList<>(List.of(HIS, COMES_TO, HERS, STEP));
        for (int i = 0; i < 8; i++) stand.add(player(i));
        for (int i = 0; i < stand.size(); i++) {
            Vec3 at = stand.get(i);
            for (double up = .1; up < 1.8; up += .5) for (double[] side : new double[][] {{0, 0}, {.28, 0}, {-.28, 0}, {0, .28}, {0, -.28}}) {
                BlockPos cell = BlockPos.containing(at.add(side[0], up, side[1]));
                BlockState s = cells.get(cell);
                h.assertTrue(s == null || s.isAir() || s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(), "Room to stand at " + at + ": " + s + " at " + cell);
            }
            if (i >= 4) for (int j = 0; j < i; j++) h.assertTrue(at.distanceTo(stand.get(j)) > .75, "Nobody stands in anybody: " + i + " and " + j);
        }
        h.assertTrue(ball(DROPS).y > 1.5 && ball(LATE.at()).y < 1.2 && ball(LATE.at()).distanceTo(HERS) < 1 && Math.abs(ball(DROPS - .01F).y - ball(DROPS).y) < .05, "It goes from his hand to her feet: " + ball(LATE.at()));
        h.succeed();
    }
    private static final int NEVER_AT = ReunionGeometry.NEVER.at();

    /** The nine counted in: every line read before the next, one page before the lens at a time, each of the nine behind their own, and all of it still in order with nobody who was the tenth. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.counted", timeoutTicks = 40)
    public static void theNineAreCountedInOneAtATime(GameTestHelper h) {
        List<CountedGeometry.Line> lines = CountedGeometry.lines();
        for (int i = 1; i < lines.size(); i++) h.assertTrue(lines.get(i).at() >= lines.get(i - 1).said(), "Said before the next: " + lines.get(i).text());
        lines.forEach(l -> said(h, l.text()));
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < CountedGeometry.PAGES.size(); i++) {
            CountedGeometry.Page p = CountedGeometry.PAGES.get(i);
            seen.add(p.who());
            h.assertTrue(p.up() < p.off() && p.off() < p.gone() && (p.tick() < 0 || p.tick() >= p.off() && p.tick() + CountedGeometry.TICKS <= p.gone() + CountedGeometry.AWAY), "Up, aside, ticked and away: " + p);
            if (i > 0) h.assertTrue(p.up() >= CountedGeometry.PAGES.get(i - 1).gone(), "One at a time: " + p);
            if (p.who() < 9) {
                double[] at = CountedGeometry.walks(p.who(), p.off() + CountedGeometry.ASIDE);
                h.assertTrue(at != null && at[0] < 3.5 && Math.abs(at[1]) < 2.5, CountedGeometry.NAMES.get(p.who()) + " is behind their own page");
            }
        }
        for (int i = 0; i <= 10; i++) h.assertTrue(seen.contains(i), "Page " + i + " is shown");
        for (boolean tenth : new boolean[] {true, false}) {
            float last = -1;
            for (int t = 0; t <= CountedGeometry.end(tenth); t++) {
                float s = CountedGeometry.shows(t, tenth);
                h.assertTrue(s > last, "It only goes on: " + t);
                last = s;
            }
            h.assertTrue(last == CountedGeometry.END, "and to the end: " + last);
        }
        h.assertTrue(!CountedGeometry.has(CountedGeometry.POTATO.at(), false) && CountedGeometry.has(CountedGeometry.NOT_NINE.at(), false), "Nobody was the tenth: his page isn't in it, and the last one is");
        h.succeed();
    }

    /** The furrow is one: it runs down into the crater, and nobody the story puts there stands in it or in anybody else. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.ground", timeoutTicks = 40)
    public static void nobodyStandsInTheFurrow(GameTestHelper h) {
        h.assertTrue(CrashGeometry.depth(0, 0) == CrashGeometry.DEEP && CrashGeometry.depth(CrashGeometry.LENGTH + 1, 0) == 0 && CrashGeometry.depth(46, 0) > 0 && CrashGeometry.depth(52, 0) == 0, "It touched, and touched again, and stopped");
        List<double[]> all = new ArrayList<>(List.of(CrashGeometry.BEHIND, CrashGeometry.OUT));
        all.addAll(List.of(CrashGeometry.LISTEN));
        for (double[] at : all) h.assertTrue(CrashGeometry.depth(at[0], at[1]) == 0, "On the ground, not in it: " + at[0] + ", " + at[1]);
        all.addAll(List.of(CrashGeometry.STAND));
        for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++) h.assertTrue(Math.hypot(all.get(i)[0] - all.get(j)[0], all.get(i)[1] - all.get(j)[1]) > 1, "Nobody stands in anybody: " + i + " and " + j);
        CrashGeometry.Place place = new CrashGeometry.Place(new BlockPos(100, 70, -40), 37);
        for (double[] at : all) { Vec3 to = place.at(at); double[] back = place.of(to.x, to.z); h.assertTrue(Math.hypot(back[0] - at[0], back[1] - at[1]) < 1e-3, "There and back: " + back[0] + ", " + back[1]); }
        h.succeed();
    }

    /** Bamboo and giant mushrooms are no ground: people stood on top of a jungle's bamboo, and Claire never heard them (GitHub, December 26, 2026). */
    @GameTest(template = "rewind_empty", batch = "reborn.two.bamboo", timeoutTicks = 40)
    public static void nobodyStandsOnTheBamboo(GameTestHelper h) {
        BlockPos cane = h.absolutePos(new BlockPos(1, 2, 1)), stem = h.absolutePos(new BlockPos(5, 2, 5));
        net.minecraft.server.level.ServerLevel world = h.getLevel();
        for (BlockPos at : BlockPos.betweenClosed(cane.offset(-1, -1, -1), stem.offset(2, -1, 2))) world.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (int up = 0; up < 12; up++) world.setBlock(cane.above(up), Blocks.BAMBOO.defaultBlockState(), 2);
        for (int up = 0; up < 5; up++) world.setBlock(stem.above(up), Blocks.MUSHROOM_STEM.defaultBlockState(), 2);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) world.setBlock(stem.offset(x, 5, z), Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState(), 2);
        h.assertTrue(CrashSite.floor(world, cane.getX(), cane.getZ()) == cane.getY(), "Under the bamboo: " + CrashSite.floor(world, cane.getX(), cane.getZ()) + ", not " + cane.getY());
        h.assertTrue(CrashSite.floor(world, stem.getX(), stem.getZ()) == stem.getY(), "Under the mushroom: " + CrashSite.floor(world, stem.getX(), stem.getZ()) + ", not " + stem.getY());
        CrashSite.cut(world, cane.getX(), cane.getZ());
        CrashSite.cut(world, stem.getX(), stem.getZ());
        for (int up = 0; up < 12; up++) h.assertTrue(world.getBlockState(cane.above(up)).isAir() && world.getBlockState(stem.offset(up < 6 ? 0 : 2, Math.min(up, 5), 0)).isAir(), "All of it is gone: " + up);
        h.assertTrue(world.getBlockState(cane.below()).is(Blocks.GRASS_BLOCK) && world.getBlockState(stem.below()).is(Blocks.GRASS_BLOCK), "and none of the ground");
        h.succeed();
    }

    /** Everything Claire says on the way and at home, and what Peter says at his window. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.words", timeoutTicks = 100)
    public static void nobodySaysWhatIsToCome(GameTestHelper h) {
        try (BeamGameTests.Told s = new BeamGameTests.Told(h, true)) {
            StoryActorEntity her = StoryActorEntity.spawn(h.getLevel(), Role.CLAIRE_FALLEN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))), 0, "reborn_test");
            StoryActorEntity him = StoryActorEntity.spawn(h.getLevel(), Role.PETER_OLD, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 3))), 0, "reborn_test");
            List<String> all = new ArrayList<>();
            s.data.beat = Beat.CLAIRE;
            all.addAll(DialogueTestSupport.lines(ClaireBack.script(s.left, her)));
            all.addAll(DialogueTestSupport.lines(ClaireBack.script(s.left, her)));
            all.addAll(DialogueTestSupport.lines(ClaireBack.out(her, s.left)));
            s.data.beat = Beat.HOME;
            all.addAll(DialogueTestSupport.lines(ClaireBack.script(s.left, her)));
            s.data.beat = Beat.SMOKE;
            Dialogue.Script lamp = new Dialogue.Script();
            Smoke.says(lamp, s.server, him);
            all.addAll(DialogueTestSupport.lines(lamp));
            h.assertTrue(all.size() > 25, "They have plenty to say: " + all.size());
            all.forEach(l -> said(h, l));
            for (String key : List.of("turn", "more", "shut", "quiet", "voice", "unknown", "branch", "hand")) h.assertTrue(Language.getInstance().has("reborn.heroesevolved.crash." + key), "It is written down: " + key);
            her.discard();
            him.discard();
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** The second page: he reads it out and the masts can be turned; the third of them is Guynorman's, and then all of their lights go one way. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.masts", timeoutTicks = 200)
    public static void theSecondPageSendsThemToTheMasts(GameTestHelper h) {
        TurningData turning = TurningData.get(h.getLevel().getServer());
        turning.clear();
        try (BeamGameTests.Told s = new BeamGameTests.Told(h, true)) {
            StoryActorEntity him = StoryActorEntity.spawn(h.getLevel(), Role.PETER_OLD, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 3))), 0, "reborn_test");
            s.data.beat = Beat.COUNTED;
            Dialogue.Script page = new Dialogue.Script();
            SecondPage.says(page, s.left, him, then -> {});
            List<String> all = new ArrayList<>(DialogueTestSupport.lines(page));
            h.assertTrue(all.size() >= 9 && all.stream().anyMatch(l -> l.contains("masts first")), "He reads it out: " + all);
            all.forEach(l -> said(h, l));
            if (Reborn.at(s.server, Beat.COUNTED)) SecondPage.begin(s.server);
            h.assertTrue(Reborn.at(s.server, Beat.MASTS) && turning.plan, "and they know what the masts are for: " + Reborn.beat(s.server));
            for (int i = 0; i < Masts.NEEDED; i++) {
                h.assertTrue(!ThirdMast.turned(s.server) && Turning.lead(s.server, s.left).contains("second page"), "Not before there are three: " + i + ", " + Turning.lead(s.server, s.left));
                turning.masts.add(new BlockPos(i * 900, 80, 0));
            }
            h.assertTrue(ThirdMast.turned(s.server) && Reborn.at(s.server, Beat.KITE) && !ThirdMast.turned(s.server), "The third is his: " + Reborn.beat(s.server));
            h.assertTrue(ThirdMast.meet(s.server).equals(BlockPos.ZERO) && Turning.lead(s.server, s.left).contains("let go"), "He has it: " + Turning.lead(s.server, s.left));
            // (From farther back as well: with all three turned he would come the moment they had read the page.)
            for (Beat back : List.of(Beat.COUNTED, Beat.MASTS)) {
                RebornAdmin.to(s.server, back);
                h.assertTrue(Reborn.at(s.server, back) && turning.masts.size() == Masts.NEEDED - 1, "Taken back, one of them listens again: " + turning.masts.size());
            }
            RebornAdmin.to(s.server, Beat.FOLLOWS);
            h.assertTrue(Turning.lead(s.server, s.left).contains("Noonday"), "They all go one way: " + Turning.lead(s.server, s.left));
            for (Beat beat : List.of(Beat.MASTS, Beat.KITE, Beat.FOLLOWS)) {
                s.data.beat = beat;
                StoryActorEntity her = StoryActorEntity.spawn(h.getLevel(), Role.CLAIRE_FALLEN, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))), 0, "reborn_test");
                List<String> words = new ArrayList<>(DialogueTestSupport.lines(ClaireBack.script(s.left, her)));
                words.forEach(l -> said(h, l));
                h.assertTrue(!words.isEmpty(), "She has something to say at " + beat);
                her.discard();
            }
            him.discard();
        } finally { turning.clear(); EndBattleGameTests.clean(h); }
        h.succeed();
    }

    /** The morning after he is told; the wood; who was there first; who is behind the tree; and, on foot, the bell. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.played", timeoutTicks = 24000)
    public static void sheComesHomeOnFoot(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        List<BooleanSupplier> steps = new ArrayList<>(opening(h, s));
        steps.addAll(List.of(
                // Off with them: she comes along, and is with them again however far that is.
                () -> { put(s, CrashSite.stand(s.world, CrashSite.place(s.server), new double[] {20, 9})); return true; },
                () -> { StoryActorEntity her = ClaireBack.actor(); return her != null && her.distanceTo(s.right) < 6; },
                () -> {
                    h.assertTrue(!Reunion.playing() && Reborn.track(s.left).line().contains("Claire"), "They are taking her to him: " + Reborn.track(s.left));
                    hold(s, BlockPos.containing(Reunion.spot(s.world).at(ROOM.x, 1, ROOM.z)), 3);
                    // One of them is out at the far end of the town. (She goes with whoever is nearer to her.)
                    Vec3 in = Reunion.spot(s.world).at(player(1).x, 1, player(1).z), on = in.subtract(s.left.position()).multiply(1, 0, 1).normalize().scale(64);
                    s.left.moveTo(in.x + on.x, in.y, in.z + on.z);
                    // The other has stopped just inside the door, and she is out on the step behind them: she goes in all the same.
                    Vec3 mat = Reunion.spot(s.world).at(HERS.x, 1, HERS.z);
                    OldPeter.Front front = OldPeter.front(s.server);
                    s.right.moveTo(mat.x, mat.y, mat.z);
                    ClaireBack.actor().place(Vec3.atBottomCenterOf(front.door().relative(front.out())), 0);
                    h.assertTrue(ClaireBack.actor().distanceTo(s.right) < 4 && !front.inside(s.world, ClaireBack.actor().position()), "She is right behind them, and outside: " + ClaireBack.actor().distanceTo(s.right));
                    return true;
                },
                () -> { ground(s); return Dialogue.of(s.left) != null || Reunion.watching(s.left); },
                () -> Reunion.ticks() > SIGN.at(),
                () -> {
                    h.assertTrue(Reunion.watching(s.left) && Reunion.watching(s.right), "Both of them, and whoever was away came when they were asked");
                    h.assertTrue(OldPeter.actor() != null && OldPeter.actor().pose() == StoryActorEntity.Pose.WINDS && ClaireBack.actor() != null, "His back to the door, winding string");
                    return true;
                },
                () -> Reunion.ticks() > HUG + 4,
                () -> {
                    StoryActorEntity her = ClaireBack.actor(), him = OldPeter.actor();
                    h.assertTrue(him.pose() == StoryActorEntity.Pose.EMBRACE && her.pose() == StoryActorEntity.Pose.IN_ARMS && him.distanceTo(her) < 1.1, "He has got hold of her: " + him.distanceTo(her));
                    return true;
                },
                () -> Reborn.at(s.server, Beat.HOME)));
        steps.addAll(after(h, s));
        s.play(h, steps);
    }

    /** The same by the hilt: its door stands open in the wood, for as long as she looks through it, and all of them are in the shop. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.hilt", timeoutTicks = 24000)
    public static void sheComesHomeByTheHilt(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        ServerPlayer walker = s.right;
        int[] shuts = {0};
        List<BooleanSupplier> steps = new ArrayList<>(opening(h, s));
        steps.addAll(List.of(
                () -> {
                    hold(s, BlockPos.containing(Reunion.spot(s.world).at(ROOM.x, 1, ROOM.z)), 3);
                    Hilt.hand(walker);
                    ShopDoor.teach(walker, true);
                    // She walks at their elbow: the hilt in their hand is for the door, not for talking to her.
                    walker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, walker.getInventory().items.stream().filter(Hilt::is).findFirst().orElseThrow());
                    var used = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(walker, net.minecraft.world.InteractionHand.MAIN_HAND, ClaireBack.actor());
                    ClaireBack.interact(used);
                    h.assertTrue(!used.isCanceled() && Dialogue.of(walker) == null, "The hilt comes before a talk with her");
                    com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS.fill(walker);
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(walker, com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(walker));
                    return ShopDoor.turn(walker);
                },
                () -> ShopDoor.ends(walker) != null,
                () -> Reunion.playing(),
                () -> Reunion.ticks() >= LOOKS,
                () -> {
                    h.assertTrue(Reunion.holds(walker) && Reunion.watching(s.left), "The door is held for it");
                    h.assertTrue(ClaireBack.actor().position().distanceTo(ShopDoor.ends(walker).getFirst().sill()) < SHORT + 1.2, "She stands before it: " + ClaireBack.actor().position());
                    shuts[0] = ShopDoor.left(walker);
                    return true;
                },
                () -> Reunion.ticks() > PARTS,
                () -> {
                    h.assertTrue(ShopDoor.ends(walker) != null && ShopDoor.left(walker) == shuts[0], "Its time hasn't run: " + ShopDoor.left(walker) + " of " + shuts[0]);
                    for (ServerPlayer p : s.both()) h.assertTrue(p.position().distanceTo(Reunion.spot(s.world).at(ROOM.x, 1, ROOM.z)) < 4, "In the shop: " + p.position());
                    return true;
                },
                () -> Reborn.at(s.server, Beat.HOME),
                () -> ShopDoor.ends(walker) == null));
        steps.addAll(after(h, s));
        Runnable was = s.after;
        s.after = () -> { was.run(); ShopDoor.shut(walker); WalkerData.get(s.server).forget(walker.getUUID()); Hilt.broke(s.server); };
        s.play(h, steps);
    }

    /** It never comes down by anybody's house (the user, December 27, 2026): not when a place is chosen, nor if somebody has moved in by then, and there is always another. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.homes", timeoutTicks = 12000)
    public static void itComesDownFarFromWhereSomebodyLives(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        s.play(h, List.of(() -> {
            List<BoundingBox> homes = new ArrayList<>();
            try {
                CrashGeometry.Place first = CrashSite.now(s.world);
                h.assertTrue(first != null, "It came down somewhere");
                for (boolean chosen : new boolean[] {false, true}) {
                    // (The same places are found again: nothing about them is any different but the house.)
                    CrashSite.forget();
                    s.data.flag(CrashSite.DUG, false);
                    CrashGeometry.Place was = chosen ? s.data.crash : first;
                    BoundingBox lies = CrashSite.box(was);
                    homes.add(PlayerHomesTestSupport.house(s.world, new BlockPos(lies.minX() - 40, 280, lies.getCenter().getZ())));
                    if (!chosen) s.data.crash = null;
                    CrashGeometry.Place now = CrashSite.now(s.world);
                    h.assertTrue(now != null && !now.crater().equals(was.crater()), "Somewhere else: " + now);
                    BoundingBox box = CrashSite.box(now);
                    for (BoundingBox home : homes) h.assertTrue(!home.inflatedBy(PlayerHomes.FAR).intersects(box.minX(), box.minZ(), box.maxX(), box.maxZ()), "Far from them: " + box + " and " + home);
                }
            } finally { for (BoundingBox home : homes) PlayerHomesTestSupport.clear(s.world, home); }
            return true;
        }));
    }

    /** Without the one it takes it doesn't begin, and nobody gets near; the console puts it anywhere, and takes it back. */
    @GameTest(template = "rewind_empty", batch = "reborn.two.console", timeoutTicks = 12000)
    public static void theConsolePutsItAnywhere(GameTestHelper h) {
        BeamGameTests.Told s = begin(h);
        List<BooleanSupplier> steps = List.of(
                () -> {
                    s.data.flag(Aftermath.TOLD, false);
                    h.assertTrue(RebornAdmin.status(s.server).contains("told Peter"), "Why it hasn't begun: " + RebornAdmin.status(s.server));
                    h.assertTrue(RebornAdmin.start(s.server, null, 23).contains("lamp") && Reborn.at(s.server, Beat.SMOKE), "Lit: " + Reborn.beat(s.server));
                    h.assertTrue(RebornAdmin.start(s.server, null, 23).contains("smoke") && Reborn.at(s.server, Beat.FALL), "and told what for");
                    CrashGeometry.Place place = CrashSite.now(s.world);
                    h.assertTrue(place != null, "It came down somewhere");
                    hold(s, place.crater(), 4);
                    // The one it takes stays away.
                    com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(s.right);
                    s.right.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
                    Vec3 near = CrashSite.stand(s.world, place, CrashGeometry.LISTEN[0]);
                    s.left.moveTo(near.x, near.y, near.z);
                    s.right.moveTo(near.x + 200, near.y, near.z);
                    return true;
                },
                () -> CrashSite.place(s.server).at(0, 0).distanceTo(s.left.position()) > CrashGeometry.KEEP,
                () -> {
                    h.assertTrue(!Listeners.fighting() && Missions.at(s.left) == null, "Kept off, and nothing has begun");
                    h.assertTrue(Reborn.lead(s.left).contains("team of Evolved"), "They are told why: " + Reborn.lead(s.left));
                    h.assertTrue(RebornAdmin.start(s.server, null, 24).equals(Listeners.QUIET) && Listeners.won(s.server), "The console sees to them");
                    return true;
                },
                s.wait(12),
                () -> {
                    h.assertTrue(Listeners.alive().isEmpty() && Listeners.seam() == null, "Nothing is left of them");
                    h.assertTrue(RebornAdmin.start(s.server, null, 24).contains("found Claire") && Reborn.at(s.server, Beat.CLAIRE), "Found");
                    // (She may have been behind her tree already, for the one who came near.)
                    h.assertTrue(ClaireBack.actor() != null || RebornAdmin.start(s.server, null, 25).contains("Nobody"), "Nobody is near her yet");
                    ground(s);
                    return true;
                },
                () -> ClaireBack.actor() != null,
                () -> {
                    hold(s, BlockPos.containing(Reunion.spot(s.world).at(ROOM.x, 1, ROOM.z)), 3);
                    h.assertTrue(RebornAdmin.start(s.server, null, 25).contains("bell"), "It plays");
                    return true;
                },
                () -> Reunion.ticks() > LIGHT,
                () -> { RebornAdmin.to(s.server, Beat.FALL); h.assertTrue(!Reunion.playing() && ClaireBack.actor() == null && !Listeners.won(s.server), "Back: nothing of it has happened"); return true; },
                () -> {
                    RebornAdmin.to(s.server, Beat.CLAIRE);
                    return true;
                },
                () -> { ground(s); return ClaireBack.actor() != null; },
                () -> { RebornAdmin.start(s.server, null, 25); return true; },
                () -> Reunion.ticks() > LIGHT,
                () -> {
                    h.assertTrue(RebornAdmin.start(s.server, null, 25).contains("home") && Reborn.at(s.server, Beat.HOME), "Over at once, and it has happened");
                    RebornAdmin.to(s.server, Beat.DONE);
                    h.assertTrue(s.data.flag(Aftermath.TOLD) && s.data.toldOn == Days.today(s.server.overworld()), "Back at the end of Chapter One, tomorrow is still to come");
                    return true;
                },
                s.wait(45),
                () -> { h.assertTrue(Reborn.at(s.server, Beat.DONE) && RebornAdmin.status(s.server).contains("next morning"), "It waits for it: " + RebornAdmin.status(s.server)); return true; });
        s.play(h, steps);
    }

    // ------------------------------------------------------------------

    private static BeamGameTests.Told begin(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.right_ = NewPowers.WORLDWALKING;
        CrashGeometry.Place was = s.data.crash;
        boolean dug = s.data.flag(CrashSite.DUG);
        s.after = () -> {
            Listeners.stop();
            Reunion.stop();
            ClaireBack.stop();
            CrashSite.forget();
            s.data.crash = was;
            s.data.flag(CrashSite.DUG, dug);
        };
        try {
            CrashSite.forget();
            s.data.crash = null;
            s.data.flag(CrashSite.DUG, false);
            hold(s, OldPeter.shop(s.world).counter(), 3);
            for (int i = 0; i < 2; i++) s.into(s.both().get(i), BlockPos.containing(Reunion.spot(s.world).at(player(i).x, 1, player(i).z)));
            // (Awake in them: this quest wakes nobody.)
            unlock(s.right);
            for (ServerPlayer p : s.both()) p.setInvulnerable(true);
            ground(s);
            s.server.overworld().setDayTime(30 * Days.DAY + 3_000);
            s.data.beat = Beat.DONE;
            s.data.flag(Aftermath.TOLD, true);
            s.data.toldOn = Days.today(s.server.overworld());
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        return s;
    }
    private static void unlock(ServerPlayer p) { com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.unlockAbility(p, NewPowers.WORLDWALKING); }
    private static void hold(BeamGameTests.Told s, BlockPos round, int reach) { s.hold(round, reach); }
    /** (Nobody ticks a test's players, so nobody tells them what they stand on.) */
    private static void ground(BeamGameTests.Told s) { for (ServerPlayer p : s.both()) p.setOnGround(true); }
    private static void put(BeamGameTests.Told s, Vec3 at) { for (ServerPlayer p : s.both()) p.moveTo(at.x + (p == s.left ? 1 : 0), at.y, at.z); ground(s); }

    /** From the morning after he was told to the moment they have found her. */
    private static List<BooleanSupplier> opening(GameTestHelper h, BeamGameTests.Told s) {
        int[] met = {0};
        return List.of(
                () -> OldPeter.actor() != null,
                s.wait(45),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.DONE) && s.world.getBlockState(Smoke.lamp(s.world)).isAir(), "Not on the day he was told");
                    s.server.overworld().setDayTime(31 * Days.DAY + 3_000);
                    return true;
                },
                () -> Reborn.at(s.server, Beat.SMOKE),
                () -> s.world.getBlockState(Smoke.lamp(s.world)).is(Blocks.LANTERN),
                () -> {
                    h.assertTrue(Smoke.now(s.server).equals(com.jayptucker.heroesevolved.reborn.SmokePayload.NONE) || CrashSite.dug(s.server), "No smoke without a fire");
                    CrashGeometry.Place place = CrashSite.now(s.world);
                    h.assertTrue(place != null && CrashSite.dug(s.server), "It came down somewhere: " + CrashSite.describe(s.server));
                    double off = Math.sqrt(place.crater().distSqr(s.town.plan.bell().atY(place.crater().getY())));
                    h.assertTrue(off > 200 && off < 1_100, "A walk from the town: " + off);
                    h.assertTrue(CrashSite.now(s.world).equals(place), "and it stays there");
                    hold(s, place.crater(), 4);
                    int trees = 0, black = 0;
                    for (int x = -40; x <= 40; x += 2) for (int z = -40; z <= 40; z += 2) {
                        BlockPos top = s.world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, place.crater().offset(x, 0, z)).below();
                        BlockState is = s.world.getBlockState(top);
                        if (is.is(net.minecraft.tags.BlockTags.LEAVES)) trees++;
                        if (is.is(Blocks.MAGMA_BLOCK) || is.is(Blocks.BLACKSTONE) || is.is(Blocks.BASALT) || is.is(Blocks.COARSE_DIRT) || is.is(Blocks.TUFF)) black++;
                    }
                    h.assertTrue(trees > 100 && black > 20, "In a wood, and burnt: " + trees + " of leaves, " + black + " of cinders, " + s.world.getBiome(place.crater()).getRegisteredName() + " and " + s.world.getBiome(BlockPos.containing(place.at(30, 0))).getRegisteredName() + " at " + place);
                    for (double[] at : CrashGeometry.STAND) { Vec3 to = CrashSite.stand(s.world, place, at); h.assertTrue(s.world.noCollision(net.minecraft.world.phys.AABB.ofSize(to.add(0, 1, 0), .6, 1.8, .6)), "Room to stand at " + to); }
                    // He tells whoever comes.
                    Vec3 by = OldPeter.actor().position();
                    s.right.moveTo(by.x, by.y, by.z);
                    Dialogue.Script lamp = new Dialogue.Script();
                    Smoke.says(lamp, s.server, OldPeter.actor());
                    Dialogue.start(s.right, OldPeter.actor(), OldPeter.actor().speakerName(), OldPeter.actor().voice(), lamp, () -> {});
                    return true;
                },
                () -> Reborn.at(s.server, Beat.FALL),
                () -> {
                    h.assertTrue(Reborn.track(s.left).to().filter(at -> at.equals(CrashSite.crater(s.world))).isPresent(), "The tracker points at it: " + Reborn.track(s.left));
                    put(s, CrashSite.stand(s.world, CrashSite.place(s.server), new double[] {CrashGeometry.LENGTH, 0}));
                    return true;
                },
                () -> Listeners.alive().size() >= 4,
                () -> {
                    h.assertTrue(Listeners.alive().stream().allMatch(e -> e.act() == Act.LURK) && Listeners.seam() != null && !Listeners.fighting(), "They stand there and listen");
                    h.assertTrue(Missions.at(s.left) == null, "Nobody is in it yet");
                    put(s, CrashSite.stand(s.world, CrashSite.place(s.server), new double[] {11, 0}));
                    return true;
                },
                () -> Listeners.fighting(),
                () -> {
                    h.assertTrue("crash".equals(Missions.at(s.left)) && Reborn.track(s.left).line().contains("seam"), "In it: " + Missions.at(s.left) + ", " + Reborn.track(s.left));
                    // (With all of them dead and home again, whoever unloads with the wood would count as beaten.)
                    h.assertTrue(VillageTickets.held(Listeners.HELD), "and the wood is held for as long as it lasts");
                    met[0] = Listeners.alive().size();
                    return true;
                },
                () -> Listeners.alive().size() > met[0],
                () -> {
                    SeamEntity seam = Listeners.seam();
                    float was = seam.getHealth();
                    seam.hurt(s.world.damageSources().mobAttack(Listeners.alive().getFirst()), 40);
                    h.assertTrue(seam.getHealth() == was, "Their own don't shut it");
                    for (int i = 0; i < 400 && seam.open(); i++) seam.hurt(s.world.damageSources().playerAttack(s.right), 40);
                    h.assertTrue(!seam.open(), "It is shut");
                    return true;
                },
                s.wait(5),
                () -> {
                    h.assertTrue(Listeners.fighting() && Reborn.track(s.left).line().contains("rest"), "and the rest are still to be seen to: " + Reborn.track(s.left));
                    for (EndbornEntity e : List.copyOf(Listeners.alive())) { e.invulnerableTime = 0; e.kill(); }
                    return true;
                },
                () -> Listeners.won(s.server),
                () -> {
                    h.assertTrue(!VillageTickets.held(Listeners.HELD), "The wood is let go of");
                    for (ServerPlayer p : s.both()) h.assertTrue(s.data.did(Deed.CRASH, p.getUUID()), "It counts");
                    // (Nobody ticks them, so the last blow would have only just landed for good, and nobody is asked anywhere in a fight.)
                    for (ServerPlayer p : s.both()) p.setLastHurtByMob(null);
                    put(s, CrashSite.stand(s.world, CrashSite.place(s.server), CrashGeometry.STAND[1]));
                    return true;
                },
                () -> Reborn.at(s.server, Beat.CLAIRE),
                () -> { h.assertTrue(ClaireBack.actor() != null && ClaireBack.actor().getMainHandItem().isEmpty(), "She has let go of the branch"); ground(s); return true; });
    }

    /** Whatever is so once she is home, however she came. */
    private static List<BooleanSupplier> after(GameTestHelper h, BeamGameTests.Told s) {
        return List.of(
                s.wait(30),
                () -> {
                    h.assertTrue(!Reunion.playing() && s.data.did(Deed.BELL, s.left.getUUID()) && s.data.did(Deed.BELL, s.right.getUUID()), "It is over, and it counts");
                    h.assertTrue(ClaireBack.actor() != null && ClaireBack.actor().position().distanceTo(Reunion.spot(s.world).at(ROOM.x, 1, ROOM.z)) < 8, "She stays in the shop");
                    h.assertTrue(s.world.getBlockState(Smoke.lamp(s.world)).isAir() && Reborn.track(s.left).line().contains("Guynorman"), "His lamp is out, and her hand wants sewing: " + Reborn.track(s.left));
                    return true;
                });
    }
}
