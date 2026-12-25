package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.time.Seconds;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.vibe.VibeMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * Vibe's rule and what each press does with it: a blow as the ring lands counts and one out of time only hurts, three open a
 * foe, foes near each other fall into step, bands are earned and slip off, Feedback and its silence, and the quick doors,
 * guards and falls. The standing breaches are in {@link VibeGameTests} and {@link VibeBreachAngleGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeBeatGameTests {
    static final String BLAST = "vibe_blast", BREACH = "vibe_breach", GUARD = "vibe_breach_guard", FALL = "vibe_frequency_lock";

    static NewHero hero(GameTestHelper h, int level, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "vibe_" + nodes[i];
        return new NewHero(h, ModAbilities.VIBE_ID, level, ids);
    }
    static void hold(NewHero hero, String move) { hero.ready(); AbilityUseResult r = hero.press(move); hero.ok(r == AbilityUseResult.SUCCESS, move + " casts: " + r + " (" + hero.told + ")"); }
    static void tap(NewHero hero, String move) { hold(hero, move); hero.release(move); }
    static void press(NewHero hero, Move move, Press how) { hero.rest(); hero.ok(VibeMoves.press(hero.p, move, how), move + ", " + how + " (" + hero.told + ")"); }
    static void at(NewHero hero, LivingEntity foe) { hero.look(foe.getBoundingBox().getCenter()); }
    static long now(NewHero hero) { return hero.p.serverLevel().getGameTime(); }
    /** Its beat is known, and its ring lands {@code in} ticks from now. */
    static Beats.Beat beat(NewHero hero, LivingEntity foe, int in) {
        Beats.Beat b = Beats.feel(hero.p, foe);
        b.tempo = new Beats.Tempo(now(hero) + in, 20); b.shift = 0;
        return b;
    }
    static void open(NewHero hero, LivingEntity foe) { Beats.force(hero.p, foe); hero.ok(Beats.open(foe), "Fixture: it is open"); }
    static boolean near(double a, double b, double by) { return Math.abs(a - b) <= by; }

    // ---- The rule

    /** Three rings, each as the foe's own lands, and it opens: half as much again from anybody. The next goes through a door with it. */
    /** The console's row: bands on, Feedback, a foe opened, and every beat forgotten again. */
    @GameTest(template = "rewind_empty", batch = "vibe.admin", timeoutTicks = 60)
    public static void theConsoleOpensThemAndForgets(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 4, true);
        var server = h.getLevel().getServer();
        hero.finish(2, () -> {
            var row = AdminEvents.describe(server, hero.p).stream().filter(e -> e.id().equals("beats")).findFirst().orElseThrow();
            hero.ok(row.starts().size() == VibeAdmin.STARTS.length && row.scope().length() <= 128, "Its row, with every control");
            hero.ok(AdminEvents.start(server, hero.p, "beats", 0).contains("every band") && Bands.BANDS.worn(hero.p) == 3, "Every band on: " + Bands.BANDS.worn(hero.p));
            hero.ok(AdminEvents.start(server, hero.p, "beats", 1).contains("ready") && Bands.BANDS.ready(hero.p), "Feedback is ready");
            hero.ok(AdminEvents.start(server, hero.p, "beats", 2).contains("1 foe") && Beats.open(foe), "It comes open");
            hero.ok(AdminEvents.describe(server, hero.p).stream().anyMatch(e -> e.id().equals("beats") && e.active()), "Active now");
            hero.ok(AdminEvents.start(server, null, "beats", 2).contains("elect an online player"), "It needs a player");
            AdminEvents.cancel(server, hero.p, "beats");
            hero.ok(!Beats.has(foe), "Cancel forgets its beat");
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.beat.three", timeoutTicks = 160, skyAccess = true)
    public static void threeInTimeOpenItAndTheNextSendsItThroughADoor(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        Vec3 stood = foe.position();
        hero.check(() -> { beat(hero, foe, 2); at(hero, foe); });
        for (int i = 0; i < 3; i++) {
            int n = i;
            hero.after(2 + i * 20, () -> { at(hero, foe); tap(hero, BLAST); });
            hero.after(2 + i * 20 + 8, () -> hero.ok(Beats.count(foe) == n + 1, "Blow " + (n + 1) + " counts: " + Beats.count(foe) + ", " + Beats.off(foe) + " off"));
        }
        hero.after(51, () -> {
            hero.ok(Beats.open(foe) && Bands.BANDS.worn(hero.p) == 3, "Open, and three bands are on: " + Bands.BANDS.worn(hero.p));
            foe.invulnerableTime = 0;
            float was = foe.getHealth();
            foe.hurt(h.getLevel().damageSources().mobAttack(hero.foe(4, 0, true)), 4);
            hero.ok(near(was - foe.getHealth(), 6, .01), "Open, it takes half as much again: " + (was - foe.getHealth()));
        });
        hero.after(60, () -> { at(hero, foe); tap(hero, BLAST); });
        hero.finish(68, () -> {
            hero.ok(foe.position().distanceTo(stood) > 2.5 || foe.getY() > stood.y + 2, "It went through a door: " + foe.position().subtract(stood));
            hero.ok(!Beats.open(foe), "and is back in step");
        });
    }

    /** Half a beat out: it hurts for its plain worth, and nothing else happens. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.late", timeoutTicks = 60)
    public static void outOfTimeOnlyHurts(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { beat(hero, foe, 10); at(hero, foe); tap(hero, BLAST); });
        hero.finish(9, () -> {
            hero.ok(near(hurt(foe), Rings.damage(VibeMoves.tier(hero.p)), .1), "Its plain worth: " + hurt(foe));
            hero.ok(Beats.count(foe) == 0 && Bands.BANDS.worn(hero.p) == 0, "It didn't count, and no band went on");
        });
    }

    /** Held, the blast finds the beat by itself, keeps it, and gets there in the end. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.held", timeoutTicks = 160, skyAccess = true)
    public static void heldItFindsTheBeatByItself(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 5, true);
        boolean[] opened = new boolean[1];
        hero.check(() -> { beat(hero, foe, 10); at(hero, foe); hold(hero, BLAST); });
        hero.after(Press.HOLD + VibeService.STREAM_GATHER + VibeService.STREAM_PULSE + 3, () -> hero.ok(Beats.count(foe) == 0, "Its first rings only feel for it: " + Beats.count(foe)));
        h.onEachTick(() -> { opened[0] |= Beats.open(foe); if (!opened[0]) hero.rest(); });
        hero.finish(110, () -> { hero.release(BLAST); hero.ok(opened[0], "Held on, it came open: " + Beats.count(foe)); });
    }

    /** Missed Beat: a friend takes its second, so its ring stops, closed; a blow at any tick of that second counts. Then it goes on from there. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.missed", timeoutTicks = 100)
    public static void aFoeWhoseSecondIsTakenCannotBeMissed(GameTestHelper h) {
        NewHero hero = hero(h, 5), friend = new NewHero(h, ModAbilities.TIME_MANIPULATION_ID, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            friend.p.setPos(foe.position().add(1.5, 0, 0)); hero.ally(friend);
            beat(hero, foe, 10); at(hero, foe);
            hero.ok(!Beats.inTime(hero.p, foe, Beats.moment(hero.p)), "Half a beat out, it isn't in time");
            hero.ok(Seconds.take(friend.p, foe), "The friend takes its second");
            tap(hero, BLAST);
        });
        hero.after(8, () -> hero.ok(Beats.count(foe) == 1, "The blow counts all the same: " + Beats.count(foe)));
        hero.finish(34, () -> {
            hero.ok(SpaceTimeService.holder(foe) == null, "It has its time back");
            hero.ok(!Beats.inTime(hero.p, foe, new Beats.Moment(now(hero) + 10 - Beats.off(foe), false, 0)), "and it can be missed again");
        });
    }

    /** Two foes shaken side by side end up on one beat, and then one blow counts on both. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.step", timeoutTicks = 100)
    public static void neighboursFallIntoStepAndOneBlowCountsOnBoth(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager one = hero.foe(-1, 5, true), two = hero.foe(1.2, 5, true), far = hero.foe(-1, 9.5, true);
        hero.check(() -> { beat(hero, one, 4); beat(hero, two, 13); hero.ok(!Beats.together(one, two), "Each keeps its own at first"); });
        hero.after(8, () -> hero.ok(Beats.together(one, two) && !Beats.has(far), "Side by side, they share one"));
        hero.after(34, () -> {
            hero.ok(near(Beats.off(one), Beats.off(two), .01), "and it is drawn together: " + Beats.off(one) + ", " + Beats.off(two));
            Beats.of(one).tempo.base = now(hero);
            Beats.strike(hero.p, one, 1, Beats.moment(hero.p), false);
        });
        hero.finish(36, () -> hero.ok(Beats.count(one) == 1 && Beats.count(two) == 1, "One blow, two counted: " + Beats.count(one) + ", " + Beats.count(two)));
    }

    /** Being hit by it is fair: a dodge as the ring lands shakes the beat off, and an early one doesn't. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.dodge", timeoutTicks = 60)
    public static void aDodgeAsItLandsShakesItOff(GameTestHelper h) {
        NewHero hero = new NewHero(h, ModAbilities.VIBE_ID, 5, true), other = new NewHero(h, ModAbilities.VIBE_ID, 5, true);
        hero.check(() -> {
            hero.pvp();
            other.p.setPos(hero.p.position().add(0, 0, 4));
            beat(hero, other.p, 10); Beats.dodged(other.p);
            hero.ok(Beats.has(other.p), "Too early: it still has them");
            beat(hero, other.p, 0); Beats.dodged(other.p);
            hero.ok(!Beats.has(other.p) && Beats.feel(hero.p, other.p) == null, "Shaken off, and not found again at once");
            other.clean();
        });
        hero.finish(2, () -> {});
    }

    /** All in Time: open one, and whoever keeps that beat opens with it. Perfect Pitch: a wider moment. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.nodes", timeoutTicks = 60)
    public static void capstoneAndPitch(GameTestHelper h) {
        NewHero hero = hero(h, 20, "all_in_time", "perfect_pitch"), plain = hero(h, 20);
        Pillager one = hero.foe(-1, 5, true), two = hero.foe(1, 5, true);
        hero.check(() -> {
            Beats.Beat a = beat(hero, one, 0), b = beat(hero, two, 0);
            Beats.join(b, a.tempo);
            hero.ok(Beats.window(hero.p, a, 0) > Beats.window(plain.p, a, 0) * 1.4, "The moment is half as long again");
            Beats.force(hero.p, one);
            hero.ok(Beats.open(one) && Beats.open(two), "Both are open");
            plain.clean();
        });
        hero.finish(2, () -> {});
    }

    // ---- Bands and Feedback

    /** Three at Level 1, five at 10, seven at 20; six seconds without a blow in time and they slip off one by one. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.bands", timeoutTicks = 200)
    public static void bandsAreEarnedAndSlipOff(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> {
            hero.ok(Bands.most(1) == 3 && Bands.most(10) == 5 && Bands.most(20) == 7 && Bands.BANDS.worn(hero.p) == 0, "They begin bare");
            for (int i = 0; i < 2; i++) Bands.BANDS.matched(hero.p);
            hero.ok(Bands.BANDS.worn(hero.p) == 2, "Two blows, two bands: " + Bands.BANDS.worn(hero.p));
        });
        hero.after(Bands.LAST - 4, () -> hero.ok(Bands.BANDS.worn(hero.p) == 2, "They last six seconds"));
        hero.finish(Bands.LAST + Bands.SLIPS + 6, () -> hero.ok(Bands.BANDS.worn(hero.p) == 0, "then slip off, one and then the other: " + Bands.BANDS.worn(hero.p)));
    }

    /** Every band on and one more: both keys, and everything near keeps their beat. Then silence, until a friend's blow. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.feedback", timeoutTicks = 160)
    public static void feedbackThenSilenceThenAFriend(GameTestHelper h) {
        NewHero hero = hero(h, 5), friend = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            hero.ally(friend);
            friend.p.setPos(hero.p.position().add(1.5, 0, 0));
            for (int i = 0; i < Bands.most(5); i++) Bands.BANDS.matched(hero.p);
            hero.ok(!Bands.BANDS.ready(hero.p), "Every band on is not enough");
            Bands.BANDS.matched(hero.p);
            hero.ok(Bands.BANDS.ready(hero.p) && hero.told.contains("Feedback"), "One more is: " + hero.told);
            hold(hero, BLAST); hero.press(BREACH);
            hero.ok(Bands.BANDS.surging(hero.p), "Both keys together let it out");
            hero.release(BLAST); hero.release(BREACH);
        });
        hero.after(14, () -> {
            hero.ok(Beats.has(foe) && Bands.BANDS.keeps(Beats.of(foe).tempo) && Beats.inTime(hero.p, foe, Beats.moment(hero.p)), "Everything near keeps their beat");
            hero.ready(); hero.press(BLAST); hero.press(BREACH);
            hero.release(BLAST); hero.release(BREACH);
            hero.ok(!Bands.BANDS.surging(hero.p) && Bands.BANDS.spent(hero.p), "Both keys again end it, and there is only silence");
            hero.ready();
            hero.ok(hero.press(GUARD) != AbilityUseResult.SUCCESS, "Nothing opens");
        });
        hero.finish(18, () -> {
            foe.hurt(h.getLevel().damageSources().playerAttack(friend.p), 1);
            hero.ok(!Bands.BANDS.spent(hero.p), "A friend's blow beside them brings it back");
            friend.clean();
        });
    }

    // ---- The answers

    /** Out of step, its blows come late: step aside, and there is nobody there. Stand still, and it lands. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.lateblow", timeoutTicks = 80)
    public static void anOpenFoesBlowsComeLate(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2, true);
        float[] health = new float[1];
        hero.check(() -> {
            open(hero, foe); health[0] = hero.p.getHealth();
            hero.p.hurt(h.getLevel().damageSources().mobAttack(foe), 4);
            hero.ok(hero.p.getHealth() == health[0] && Late.coming(hero.p), "It hangs in the air");
        });
        hero.after(4, () -> hero.p.setPos(hero.p.position().add(2, 0, 0)));
        hero.after(Late.LATE + 3, () -> {
            hero.ok(hero.p.getHealth() == health[0], "Out of its way, it misses");
            hero.p.hurt(h.getLevel().damageSources().mobAttack(foe), 4);
        });
        hero.finish(Late.LATE * 2 + 6, () -> hero.ok(hero.p.getHealth() < health[0], "Standing there, it lands"));
    }

    /** Right after a dodge, Breach opens under the blow: their own fist, behind their own head, and the next one too. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.fist", timeoutTicks = 60)
    public static void theirOwnFistComesOutBehindTheirHead(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> {
            Press.dodge(hero.p, foe);
            hold(hero, BREACH); hero.release(BREACH);
            hero.ok(hurt(foe) > 4 && Beats.count(foe) == 1, "It is struck, and in time: " + hurt(foe) + ", " + Beats.count(foe));
        });
        hero.finish(6, () -> {
            float health = hero.p.getHealth(), was = hurt(foe);
            foe.invulnerableTime = 0;
            hero.p.hurt(h.getLevel().damageSources().mobAttack(foe), 5);
            hero.ok(hero.p.getHealth() == health && hurt(foe) >= was + 5, "The next goes the same way: " + (hurt(foe) - was));
        });
    }

    /** In the air and looking up, Breach opens underfoot and they leave the far side where they look, at the pace they fell. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.leap", timeoutTicks = 60, skyAccess = true)
    public static void fallingItOpensUnderfoot(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Vec3 start = hero.p.position();
        hero.check(() -> {
            hero.lift(4); hero.p.setDeltaMovement(0, -1.2, 0);
            hero.p.setXRot(-20);
            hold(hero, BREACH); hero.release(BREACH);
            Vec3 went = hero.p.position().subtract(start);
            hero.ok(went.z > 4 && hero.p.getDeltaMovement().z > 1, "Out ahead, still moving: " + went + ", " + hero.p.getDeltaMovement());
        });
        hero.finish(2, () -> {});
    }

    /** Stride: a jump as the ring lands round their own feet comes out six blocks on; kept up, each is longer; without running, nothing. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.stride", timeoutTicks = 60, skyAccess = true)
    public static void strideGoesSixBlocksOn(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Vec3 start = hero.p.position();
        hero.p.setPos(start.add(0, 6, -1));
        double[] first = new double[1];
        hero.check(() -> {
            double z = hero.p.getZ();
            Doors.stride(hero.p, true);
            hero.ok(hero.p.getZ() == z, "Standing, it does nothing");
            hero.p.setSprinting(true);
            Doors.stride(hero.p, true);
            first[0] = hero.p.getZ() - z;
            hero.ok(first[0] > 5 && first[0] < 7, "Six blocks on: " + first[0]);
        });
        hero.finish(Doors.STRIDE_GAP + 2, () -> {
            hero.p.setSprinting(true);
            double z = hero.p.getZ();
            hero.p.setYRot(180);
            Doors.stride(hero.p, true);
            hero.ok(z - hero.p.getZ() > first[0] + 1.5, "In time again, it is longer: " + (z - hero.p.getZ()));
        });
    }

    /** A guard run behind puts whoever it meets at the viber's back; one left standing goes on eating arrows on its own. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.guards", timeoutTicks = 80)
    public static void guardsRunBehindAndLeftStanding(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 3.6, true);
        hero.check(() -> press(hero, Move.GUARD, Press.SPRINT));
        h.onEachTick(() -> { if (now(hero) >= 0 && foe.getZ() > hero.p.getZ() && Guards.stored(hero.p) >= 0 && !Guards.standing(hero.p)) hero.p.setPos(hero.p.position().add(0, 0, .2)); });
        hero.after(14, () -> {
            hero.ok(foe.getZ() < hero.p.getZ() - 1, "Met, it comes out behind them: " + (foe.getZ() - hero.p.getZ()));
            Guards.close(hero.p);
            hero.p.setPos(hero.at(5, 2, 2)); hero.p.setYRot(0); hero.p.setXRot(0);
            foe.setPos(hero.at(5, 2, 9));
            press(hero, Move.GUARD, Press.SNEAK);
            hero.ok(Guards.standing(hero.p), "It stands by itself");
            hero.p.setPos(hero.at(2, 2, 1));
        });
        hero.after(16, () -> hero.arrow(foe, new Vec3(3, 1.2, 6), new Vec3(0, 0, -1.2)));
        hero.finish(26, () -> hero.ok(Guards.stored(hero.p) == 1 && Beats.has(foe), "It ate the arrow, and whoever shot it is known: " + Guards.stored(hero.p)));
    }

    /** Give It Back Twice: what one arrow left in the guard comes out two times. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.twice", timeoutTicks = 80)
    public static void giveItBackTwice(GameTestHelper h) {
        NewHero hero = hero(h, 14, "give_it_back_twice");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { tap(hero, GUARD); hero.arrow(foe, new Vec3(0, 1.3, 4), new Vec3(0, 0, -1.5)); });
        hero.after(5, () -> { hero.ok(Guards.stored(hero.p) == 1, "Caught: " + Guards.stored(hero.p)); at(hero, foe); hero.ok(Guards.giveBack(hero.p), "Given back"); });
        float[] once = new float[1];
        hero.after(5 + VibeGeometry.RETURN_TICKS + 5, () -> { once[0] = hurt(foe); hero.ok(once[0] > 5, "Once: " + once[0]); });
        hero.finish(5 + VibeGeometry.RETURN_TICKS + 24, () -> hero.ok(hurt(foe) > once[0] + 5 || Beats.open(foe), "and again: " + hurt(foe)));
    }

    /** Rift Fall held: the floor stays open, and whoever comes along later goes too. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.floor", timeoutTicks = 160, skyAccess = true)
    public static void aHeldFloorTakesWhoeverWalksIn(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager late = hero.foe(0, 5, true);
        Vec3 spot = late.position();
        hero.check(() -> { hero.look(spot); late.setPos(spot.add(0, 0, 40)); hold(hero, FALL); });
        hero.after(RiftFall.WARNING + 30, () -> { hero.ok(hurt(late) == 0, "Nobody was there"); late.setPos(spot); });
        hero.finish(RiftFall.WARNING + 30 + RiftFall.FALL + 10, () -> { hero.release(FALL); hero.ok(hurt(late) >= 10, "It walked in, and fell out of the sky: " + hurt(late)); });
    }

    /** After a dodge only the attacker falls, and it comes down on its friend. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.onto", timeoutTicks = 80, skyAccess = true)
    public static void theAttackerFallsOnItsFriend(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true), friend = hero.foe(2, 7, true);
        hero.check(() -> { Press.dodge(hero.p, foe); tap(hero, FALL); });
        hero.finish(3 + RiftFall.FALL + 6, () -> {
            hero.ok(foe.position().distanceTo(friend.position()) < 2.5, "It came down where its friend stood: " + foe.position().distanceTo(friend.position()));
            hero.ok(hurt(foe) >= 10 && hurt(friend) > 4, "Both feel it: " + hurt(foe) + ", " + hurt(friend));
        });
    }

    /** Sand on a Plate: strike the ground and everyone on its figure shares one beat. Left Humming: the held blast's wave stands there. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.plates", timeoutTicks = 120)
    public static void platesAndStandingWaves(GameTestHelper h) {
        NewHero hero = hero(h, 10, "sand_on_a_plate", "left_humming");
        Pillager one = hero.foe(-1.5, 5, true), two = hero.foe(1.5, 5, true), walker = hero.foe(-4, 8, true);
        hero.check(() -> Plates.strike(hero.p, hero.p.position().add(0, 0, 5)));
        hero.after(8, () -> { hero.ok(Beats.together(one, two), "One figure, one beat"); one.setPos(hero.at(1, 2, 10)); two.setPos(hero.at(9, 2, 10)); hero.look(hero.p.getEyePosition().add(0, 0, 8)); hold(hero, BLAST); });
        hero.after(32, () -> { hero.release(BLAST); hero.ok(Plates.standing(hero.p, false), "The wave goes on standing"); walker.setPos(hero.p.position().add(0, 0, 4)); });
        hero.finish(40, () -> hero.ok(hurt(walker) > 0 && Beats.count(walker) == 1, "Walking into it, they are shaken: " + hurt(walker) + ", " + Beats.count(walker)));
    }

    // ---- Hidden techniques

    /** Opera: a window struck twice, a beat apart, goes all at once. Mind the Gap: a door shut on somebody halfway. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.opera", timeoutTicks = 100)
    public static void aWindowGoesAllAtOnce(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 8), Blocks.GLASS);
        hero.check(() -> tap(hero, BLAST));
        hero.after(Tunes.WINDOW_BEAT, () -> { hero.ok(h.getBlockState(new BlockPos(5, 3, 8)).is(Blocks.GLASS), "Once, it only rings"); tap(hero, BLAST); });
        hero.finish(Tunes.WINDOW_BEAT + 10, () -> {
            for (int x = 3; x <= 7; x++) for (int y = 2; y <= 4; y++) hero.ok(h.getBlockState(new BlockPos(x, y, 8)).isAir(), "Every pane goes: " + x + ", " + y);
            hero.ok(Techniques.found(hero.p, ModAbilities.VIBE_ID, "opera"), "and it is theirs for good");
        });
    }

    // ---- Going through a door

    /** What the player's own client says is checked: the same place across the far mouth is taken, a leap anywhere else is not. */
    @GameTest(template = "rewind_empty", batch = "vibe.beat.passage", timeoutTicks = 60, skyAccess = true)
    public static void aClientsWordIsCheckedAndFollowed(GameTestHelper h) {
        NewHero hero = new NewHero(h, ModAbilities.VIBE_ID, 10, true);
        hero.check(() -> hero.ok(VibeBreaches.aimHold(hero.p), "A breach opens: " + hero.told));
        hero.finish(24, () -> {
            VibeBreaches.Gate gate = VibeBreaches.GATES.values().stream().filter(g -> g.owner == hero.p).findFirst().orElseThrow();
            VibeBreaches.Mouth from = gate.mouths().get(0), to = gate.next(from);
            int view = VibeBreaches.window(gate, from);
            Vec3 stood = hero.p.position(), wrong = to.feet().add(20, 0, 0), right = to.arrival(hero.p, 1);
            hero.ok(!VibeBreaches.walked(hero.p, view, false, wrong, Vec3.ZERO, 0, 0) && hero.p.position().equals(stood), "Nowhere near the far mouth: refused");
            hero.ok(!VibeBreaches.walked(hero.p, view + 999, false, right, Vec3.ZERO, 0, 0), "No such door: refused");
            Vec3 pace = new Vec3(0, 0, .28);
            hero.ok(VibeBreaches.walked(hero.p, view, false, right, pace, 12, 3), "Just past the far mouth: taken");
            hero.ok(hero.p.position().distanceTo(right) < .01 && hero.p.getDeltaMovement().equals(pace) && hero.p.getYRot() == 12, "and the server is there with them, at their pace, looking where they look");
        });
    }
}
