package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;

/**
 * What Redshift does, on the ticks it is drawn doing it: a run that gathers speed and lays its road, light that comes home
 * through whoever is on the road and misses whoever steps off, passes that go past and come out the far side, foes that
 * hunt a late image, time held red and let go, things dragged and carried along a road, a front that turns shots, going
 * past red and being left behind, and the Signatures and Supers.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RedshiftGameTests {
    private static final String FLYBY = "redshift_flyby", ORBIT = "redshift_orbit", STOP = "redshift_dead_stop", WAKE = "redshift_wake", BOW = "redshift_bow_shock";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "redshift_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.REDSHIFT, level, ids);
        IMAGES.pool(hero.p);
        return hero;
    }
    private static void tap(NewHero hero, String move) { hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts"); hero.release(move); }
    /** Runs them {@code ticks} ticks at {@code v} a tick from now; a fake player goes only where it is put. */
    private static void run(NewHero hero, int from, int ticks, Vec3 v) {
        for (int i = 0; i < ticks; i++) hero.after(from + i, () -> { hero.p.setSprinting(true); hero.p.setOnGround(true); hero.p.setPos(hero.p.position().add(v)); });
        hero.after(from + ticks, () -> hero.p.setSprinting(false));
    }
    private static double ahead(NewHero hero, Vec3 start) { return hero.p.getZ() - start.z; }

    // ---- The run

    /** Twenty blocks of sprinting to top speed, an image every four, half of the speed gone at a sharp corner, and none of it standing still. */
    @GameTest(template = "rewind_empty", batch = "redshift.run", timeoutTicks = 200)
    public static void sprintingGathersSpeedLaysARoadAndLosesHalfAtACorner(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        double[] pace = new double[1];
        run(hero, 1, 44, new Vec3(0, 0, .5));
        hero.after(4, () -> hero.ok(Run.share(hero.p) < .3, "Not yet: " + Run.share(hero.p)));
        hero.after(44, () -> {
            hero.ok(Run.flatOut(hero.p) && RedshiftService.running(hero.p), "Flat out after twenty blocks: " + Run.share(hero.p));
            hero.ok(Run.out(hero.p) == 3, "Three images at Level 5: " + Run.out(hero.p));
            Road road = Run.road(hero.p);
            hero.ok(Math.abs(road.images.get(2).s - road.images.get(1).s - SPACING) < .7, "One every four blocks");
            pace[0] = Run.of(hero.p).pace;
        });
        run(hero, 46, 3, new Vec3(.5, 0, 0));
        hero.after(48, () -> hero.ok(Run.of(hero.p).pace < 1 + (pace[0] - 1) * .75, "A sharp corner costs half of it: " + pace[0] + " to " + Run.of(hero.p).pace));
        hero.after(64, () -> hero.ok(!Run.running(hero.p) && !RedshiftService.running(hero.p) && Run.out(hero.p) > 0, "Standing, with the light still out"));
        hero.finish(64 + LINGER + 3 * SOFT_EVERY, () -> hero.ok(Run.out(hero.p) == 0, "Left alone, it came home by itself: " + Run.out(hero.p)));
    }

    /** Whoever hunts a runner goes for the nearest image; a blow at it goes through and leaves them off their stroke. */
    @GameTest(template = "rewind_empty", batch = "redshift.hunted", timeoutTicks = 100)
    public static void foesHuntTheLightAndABlowAtItLeavesThemStumbling(GameTestHelper h) {
        NewHero hero = hero(h, 5, "already_gone");
        Pillager foe = hero.foe(1.2, 8, false);
        float[] health = new float[1];
        hero.check(() -> {
            RedshiftFixture.ran(hero, 9);
            foe.setTarget(hero.p);
            hero.ok(foe.getTarget() instanceof LateLight, "It goes for the light: " + foe.getTarget());
            LateLight light = (LateLight) foe.getTarget();
            hero.ok(light.distanceTo(foe) < hero.p.distanceTo(foe), "the nearest of it");
            light.hurt(foe.damageSources().mobAttack(foe), 4);
            hero.ok(light.isAlive(), "A blow goes through it");
            health[0] = hero.p.getHealth();
            hero.p.hurt(foe.damageSources().mobAttack(foe), 4);
            hero.ok(hero.p.getHealth() == health[0], "and it lands nothing while it stumbles");
        });
        hero.after(8, () -> tap(hero, STOP));
        hero.finish(60, () -> hero.ok(!(foe.getTarget() instanceof LateLight), "With the light home there is nothing left to hunt but the runner"));
    }

    // ---- Dead Stop

    /** A second after they stop, everything they ran past is hit by what they left behind; whoever steps off the road is missed. */
    @GameTest(template = "rewind_empty", batch = "redshift.stop", timeoutTicks = 100)
    public static void theLightComesHomeThroughWhoeverIsOnTheRoad(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager on = hero.foe(0, 3, true), off = hero.foe(0, 6, true);
        hero.check(() -> { RedshiftFixture.ran(hero, 10); tap(hero, STOP); });
        hero.after(BEHIND - 4, () -> { hero.ok(hurt(on) == 0, "Not yet"); off.setPos(off.position().add(3, 0, 0)); });
        hero.finish(BEHIND + (int) when(10, LIGHT) + 6, () -> {
            hero.ok(hurt(on) > 3, "It ran through the one who stayed: " + hurt(on));
            hero.ok(hurt(off) == 0, "and missed the one who stepped off: " + hurt(off));
            hero.ok(Run.out(hero.p) == 0, "All of it is home");
        });
    }

    /** With no light out there is nothing to stop for. */
    @GameTest(template = "rewind_empty", batch = "redshift.nolight", timeoutTicks = 40)
    public static void aStopWithNoLightOutIsRefusedAndCostsNothing(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.finish(1, () -> {
            int had = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(hero.p);
            hero.ok(hero.press(STOP) != AbilityUseResult.SUCCESS, "No light, no stop");
            hero.release(STOP);
            hero.ok(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(hero.p) == had, "and nothing spent");
        });
    }

    /** Crouched they run back to meet it, and the two arrive in one place; aimed with All on One, every image leaves the road for one foe. */
    @GameTest(template = "rewind_empty", batch = "redshift.meet", timeoutTicks = 100)
    public static void theyMeetTheirLightOrSendItAllAtOne(GameTestHelper h) {
        NewHero hero = hero(h, 10), one = hero(h, 15, "all_on_one");
        RedshiftFixture.field(h, hero, one);
        Pillager near = hero.foe(1, 8, true), far = one.foe(-1.5, 6, true);
        hero.check(() -> {
            RedshiftFixture.ran(hero, 14);
            hero.p.setShiftKeyDown(true);
            tap(hero, STOP);
            // Their road ran straight ahead, and the foe is beside it: nothing on the road would touch them.
            RedshiftFixture.ran(one, 12);
            one.look(far.getBoundingBox().getCenter());
            tap(one, STOP);
        });
        hero.finish(50, () -> {
            hero.ok(hurt(near) > 5, "Where they meet it goes off: " + hurt(near));
            hero.ok(hurt(far) > 5, "Every image went for them: " + hurt(far));
            one.clean();
            RedshiftFixture.leave(h);
        });
    }

    /** From the air they hang until their light comes home, then come down. */
    @GameTest(template = "rewind_empty", batch = "redshift.hang", timeoutTicks = 100)
    public static void inTheAirNothingFallsUntilTheLightIsHome(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> { hero.lift(2); RedshiftFixture.ran(hero, 9); tap(hero, STOP); });
        hero.after(8, () -> hero.ok(hero.p.isNoGravity() && RedshiftService.flagged(hero.p, RedshiftService.HANGING), "Hanging"));
        hero.finish(45, () -> hero.ok(!hero.p.isNoGravity() && !RedshiftService.flagged(hero.p, RedshiftService.HANGING), "Let go of once it is home"));
    }

    // ---- Slow Light

    /** Held, the light is held back and the place goes slow, an image spent each second; pressed again, what is left comes home. */
    @GameTest(template = "rewind_empty", batch = "redshift.slowlight", timeoutTicks = 160)
    public static void heldLightSlowsTheRoadUntilItIsLetGo(GameTestHelper h) {
        NewHero hero = hero(h, 12), friend = new NewHero(h, NewPowers.REDSHIFT, 1);
        friend.p.setPos(friend.at(3, 2, 3));
        hero.ally(friend);
        Pillager foe = hero.foe(0, 4, true), away = hero.foe(-40, 4, true);
        Arrow shot = hero.arrow(foe, new Vec3(3, 1.2, 9), new Vec3(0, 0, -.6));
        double[] z = new double[1];
        hero.check(() -> {
            RedshiftFixture.ran(hero, 18);
            hero.ok(Run.out(hero.p) == 5, "Five images at Level 12: " + Run.out(hero.p));
            hero.ok(hero.press(STOP) == AbilityUseResult.SUCCESS, "Dead Stop casts");
        });
        hero.after(Press.HOLD + 3, () -> {
            hero.ok(SlowLight.held(hero.p), "Held, the light is held back");
            hero.ok(SlowLight.interval(foe) == 2 && SlowLight.interval(away) == 1, "Half time by the road and none of it forty blocks off");
            hero.ok(SlowLight.playerInterval(hero.p) == 1 && SlowLight.playerInterval(friend.p) == 1, "They and their friends keep their own time");
            z[0] = shot.getZ();
            hero.release(STOP);
        });
        hero.after(Press.HOLD + 13, () -> hero.ok(z[0] - shot.getZ() < 4.2, "A shot is slowed in it: " + (z[0] - shot.getZ())));
        hero.after(48, () -> {
            hero.ok(SlowLight.held(hero.p) && hurt(foe) == 0, "Letting go of the key doesn't let go of the light");
            hero.ok(Run.out(hero.p) == 3, "An image a second is used up: " + Run.out(hero.p));
            hero.press(STOP); hero.release(STOP);
            hero.ok(!SlowLight.held(hero.p), "A second press lets go");
        });
        hero.finish(48 + SLOW_OUT + 30, () -> {
            hero.ok(SlowLight.interval(foe) == 1 && SlowLight.holding(hero.p) == null, "Time is back");
            hero.ok(hurt(foe) > 2, "and what light was left came home through them: " + hurt(foe));
            friend.clean();
        });
    }

    /** With the last image used up there is no light to see by: it ends by itself, and they wait a second for it. */
    @GameTest(template = "rewind_empty", batch = "redshift.lightout", timeoutTicks = 160)
    public static void slowLightEndsWithTheLastImage(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> { RedshiftFixture.ran(hero, 10); hero.press(STOP); });
        hero.after(Press.HOLD + 3, () -> { hero.ok(SlowLight.held(hero.p), "Held"); hero.release(STOP); });
        hero.after(Press.HOLD + 64, () -> hero.ok(!SlowLight.held(hero.p) && IMAGES.spent(hero.p), "Three images, three seconds"));
        hero.finish(Press.HOLD + 100, () -> hero.ok(!IMAGES.spent(hero.p) && SlowLight.holding(hero.p) == null, "And over"));
    }

    // ---- Passes

    /** Straight past, a palm on the way, and out the far side with the foe turned round to look at the light they left. */
    @GameTest(template = "rewind_empty", batch = "redshift.flyby", timeoutTicks = 80)
    public static void aFlybyGoesPastAndComesOutTheFarSide(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        Vec3 start = hero.p.position();
        double[] far = new double[1];
        hero.check(() -> tap(hero, FLYBY));
        hero.after(1, () -> hero.ok(hurt(foe) == 0, "Not there yet"));
        for (int t = 1; t < 16; t++) hero.after(t, () -> far[0] = Math.max(far[0], ahead(hero, start)));
        hero.finish(16, () -> {
            hero.ok(far[0] > 6 && ahead(hero, start) > 6, "Out the far side and still there: " + far[0] + ", " + ahead(hero, start));
            hero.ok(hurt(foe) > 1, "Touched going by: " + hurt(foe));
            hero.ok(Run.out(hero.p) >= 1, "with light left on the way");
            // Facing the light behind its runner is facing back the way they came: not where they are now.
            Vec3 look = Vec3.directionFromRotation(0, foe.getYRot());
            hero.ok(look.dot(hero.p.position().subtract(foe.position()).multiply(1, 0, 1).normalize()) < .5, "and turned away from where they are");
        });
    }

    /** Held, on past the next, and the next. Crouched, there and back again. */
    @GameTest(template = "rewind_empty", batch = "redshift.chain", timeoutTicks = 120)
    public static void heldItGoesFoeToFoeAndCrouchedItComesBack(GameTestHelper h) {
        NewHero hero = hero(h, 10), back = hero(h, 10);
        RedshiftFixture.field(h, hero, back);
        Pillager a = hero.foe(0, 4, true), b = hero.foe(-4, 7, true), c = back.foe(0, 4, true);
        Vec3 start = back.p.position();
        hero.check(() -> {
            hero.ok(hero.press(FLYBY) == AbilityUseResult.SUCCESS, "Flyby casts");
            back.p.setShiftKeyDown(true);
            tap(back, FLYBY);
        });
        hero.finish(40, () -> {
            hero.release(FLYBY);
            hero.ok(hurt(a) > 1 && hurt(b) > 1, "Both of them: " + hurt(a) + ", " + hurt(b));
            hero.ok(hurt(c) > 2, "There and back touches twice: " + hurt(c));
            hero.ok(ahead(back, start) < 3, "and ends where it began: " + ahead(back, start));
            back.clean();
            RedshiftFixture.leave(h);
        });
    }

    /** At a sprint the first press goes through a whole line of them. */
    @GameTest(template = "rewind_empty", batch = "redshift.line", timeoutTicks = 80)
    public static void atASprintItGoesThroughTheWholeLine(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        RedshiftFixture.field(h, hero);
        Pillager a = hero.foe(.3, 4, true), b = hero.foe(-.4, 8, true);
        Vec3 start = hero.p.position();
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, FLYBY); hero.p.setSprinting(false); });
        hero.finish(24, () -> {
            hero.ok(hurt(a) > 1 && hurt(b) > 1, "All of them: " + hurt(a) + ", " + hurt(b));
            hero.ok(ahead(hero, start) > FLYBY_LINE - 3, "Out past the last: " + ahead(hero, start));
            RedshiftFixture.leave(h);
        });
    }

    /** Held, they go round again and again, and each lap touches; let go, they leave. */
    @GameTest(template = "rewind_empty", batch = "redshift.laps", timeoutTicks = 120)
    public static void anOrbitHeldGoesRoundAgain(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        double[] turned = new double[2];
        hero.check(() -> {
            hero.ok(hero.press(ORBIT) == AbilityUseResult.SUCCESS, "Orbit casts");
            for (int i = 1; i < 44; i++) hero.after(i, () -> {
                Vec3 d = hero.p.position().subtract(foe.position());
                double a = Math.atan2(d.z, d.x);
                if (turned[1] != 0) turned[0] += Math.abs(Math.IEEEremainder(a - turned[1], Math.PI * 2));
                turned[1] = a;
            });
        });
        hero.after(44, () -> hero.release(ORBIT));
        hero.finish(70, () -> {
            hero.ok(turned[0] > Math.PI * 5, "More than two and a half times round: " + turned[0] / Math.PI / 2);
            hero.ok(hurt(foe) > 4, "and every lap touches: " + hurt(foe));
        });
    }

    /** The dodge has carried them out of reach, so a move made right after it comes back in: into the face, round behind, past by the lunge. */
    @GameTest(template = "rewind_empty", batch = "redshift.after_dodge", timeoutTicks = 100)
    public static void aMoveRightAfterADodgeStillReachesThem(GameTestHelper h) {
        NewHero face = hero(h, 12), round = hero(h, 12), lunge = hero(h, 12);
        RedshiftFixture.field(h, face, round, lunge);
        Pillager a = face.foe(0, 8, true), b = round.foe(0, 7.5, true), c = lunge.foe(0, 7.5, true);
        face.check(() -> {
            for (NewHero n : java.util.List.of(face, round, lunge)) com.jayptucker.heroesevolved.newpower.Press.dodge(n.p, null);
            tap(face, BOW); tap(round, ORBIT); tap(lunge, WAKE);
        });
        face.finish(24, () -> {
            face.ok(hurt(a) > 5, "Into the face: " + hurt(a));
            face.ok(hurt(b) > 1, "Round behind them: " + hurt(b));
            face.ok(hurt(c) > 2, "Past, by its own lunge: " + hurt(c));
            round.clean(); lunge.clean();
            RedshiftFixture.leave(h);
        });
    }

    /** Once round them and off the way they look, faster than they came. */
    @GameTest(template = "rewind_empty", batch = "redshift.orbit", timeoutTicks = 80)
    public static void anOrbitGoesRoundThemAndLeavesFaster(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 4, true);
        boolean[] sides = new boolean[4];
        hero.check(() -> tap(hero, ORBIT));
        for (int t = 1; t < 22; t++) hero.after(t, () -> {
            Vec3 d = hero.p.position().subtract(foe.position());
            if (d.horizontalDistance() < 3) { if (d.z < -.6) sides[0] = true; if (d.z > .6) sides[1] = true; if (d.x < -.6) sides[2] = true; if (d.x > .6) sides[3] = true; }
        });
        hero.finish(24, () -> {
            hero.ok(sides[1] && (sides[2] || sides[3]), "They went round behind them");
            hero.ok(hurt(foe) > 1, "a hand on them all the way: " + hurt(foe));
            hero.ok(Run.out(hero.p) >= 1, "and left light behind");
        });
    }

    // ---- Wake

    /** What stands beside the road is dragged along it, in a line behind; a fuse in the wake never burns down. */
    @GameTest(template = "rewind_empty", batch = "redshift.wake", timeoutTicks = 100)
    public static void aWakeDragsWhatIsBesideTheRoad(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        RedshiftFixture.field(h, hero);
        Pillager foe = hero.foe(1.4, 2, false);
        Creeper lit = new Creeper(EntityType.CREEPER, h.getLevel());
        lit.setPersistenceRequired();
        lit.moveTo(hero.p.getX() - 1.4, hero.p.getY(), hero.p.getZ() + 3, 180, 0);
        Vec3 was = foe.position();
        hero.check(() -> { hero.add(lit); lit.ignite(); RedshiftFixture.ran(hero, 8); tap(hero, WAKE); });
        run(hero, 1, 34, new Vec3(0, 0, -.55));
        hero.after(33, () -> {
            hero.ok(foe.position().distanceTo(was) > 8, "Dragged along behind: " + foe.position().distanceTo(was));
            hero.ok(foe.distanceTo(hero.p) < 9, "and not far behind: " + foe.distanceTo(hero.p));
            hero.ok(lit.isAlive(), "What was about to go off can't: health " + lit.getHealth() + ", " + lit.getRemovalReason() + ", swell " + lit.getSwelling(1) + ", " + lit.position().subtract(hero.p.position()));
        });
        hero.finish(60, () -> { hero.ok(Casts.running(hero.p, Wake.Drag.class) == null, "Let go of when they stop"); RedshiftFixture.leave(h); });
    }

    /** Held, the road is left open: whoever is with them steps on and is carried along it to its end. */
    @GameTest(template = "rewind_empty", batch = "redshift.open", timeoutTicks = 100)
    public static void anOpenRoadCarriesAFriendToItsEnd(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        var pet = EntityType.WOLF.create(h.getLevel());
        hero.check(() -> {
            pet.tame(hero.p);
            pet.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 9, 0, 0);
            hero.add(pet);
            RedshiftFixture.ran(hero, 12);
            hero.ok(hero.press(WAKE) == AbilityUseResult.SUCCESS, "Wake casts");
        });
        hero.after(Press.HOLD + 2, () -> { hero.release(WAKE); hero.ok(Run.out(hero.p) == 0 && Casts.all(OpenRoads.class).stream().anyMatch(o -> o.p == hero.p), "The road is left open"); });
        hero.finish(Press.HOLD + 26, () -> hero.ok(pet.distanceTo(hero.p) < 4, "Carried to where it ends: " + pet.distanceTo(hero.p)));
    }

    /** Crouched, the road curls round them and what is shot at them goes round and out again. */
    @GameTest(template = "rewind_empty", batch = "redshift.curl", timeoutTicks = 60)
    public static void aCurledRoadSendsShotsRoundThem(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 9, true);
        float health = hero.p.getHealth();
        Arrow[] shot = new Arrow[1];
        hero.check(() -> { hero.p.setShiftKeyDown(true); tap(hero, WAKE); });
        hero.after(4, () -> shot[0] = hero.arrow(foe, new Vec3(0, 1.1, 8), new Vec3(0, 0, -1)));
        hero.finish(34, () -> {
            hero.ok(hero.p.getHealth() == health, "It never reached them");
            hero.ok(shot[0].isRemoved() || shot[0].distanceTo(hero.p) > 3, "and went out again");
        });
    }

    // ---- Bow Shock

    /** The front throws whoever it meets, once, and sends shots back the way they came. */
    @GameTest(template = "rewind_empty", batch = "redshift.bow", timeoutTicks = 60)
    public static void aFrontThrowsFoesAndTurnsShots(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        // The arrow starts further off than an arena is long.
        RedshiftFixture.field(h, hero);
        Pillager foe = hero.foe(.5, 6, true);
        Arrow shot = hero.arrow(foe, new Vec3(-.8, 1, 11), new Vec3(0, 0, -.4));
        hero.check(() -> tap(hero, BOW));
        hero.finish(4 + frontTicks(FRONT_PACE, FRONT_REACH), () -> {
            hero.ok(hurt(foe) > 3, "It met them: " + hurt(foe));
            hero.ok(shot.isRemoved() || shot.getDeltaMovement().z > 0, "and the arrow went back: " + shot.getDeltaMovement());
            RedshiftFixture.leave(h);
        });
    }

    /** Held, it is carried in front of them and shots flatten on it; from the air it is pushed down and bursts where they land. */
    @GameTest(template = "rewind_empty", batch = "redshift.carry", timeoutTicks = 80)
    public static void carriedItStopsShotsAndSlammedItBursts(GameTestHelper h) {
        NewHero hero = hero(h, 10), high = hero(h, 10);
        high.p.setPos(high.at(24, 2, 2));
        Pillager archer = hero.foe(0, 10, true), under = high.foe(1.5, 2, true);
        float health = hero.p.getHealth();
        Arrow[] shot = new Arrow[1];
        hero.check(() -> {
            hero.ok(hero.press(BOW) == AbilityUseResult.SUCCESS, "Bow Shock casts");
            high.lift(6);
            tap(high, BOW);
        });
        // A fake body falls only if it is made to.
        for (int t = 6; t < 14; t++) high.after(t, () -> { if (!high.p.onGround()) { high.p.setPos(high.p.position().add(0, -1, 0)); if (high.p.getY() <= high.at(0, 2, 0).y + .01) high.p.setOnGround(true); } });
        hero.after(Press.HOLD + 4, () -> { hero.ok(RedshiftService.flagged(hero.p, RedshiftService.CARRYING), "Carried"); shot[0] = hero.arrow(archer, new Vec3(0, 1, 7), new Vec3(0, 0, -1)); });
        hero.after(Press.HOLD + 14, () -> { hero.ok(shot[0].isRemoved() && hero.p.getHealth() == health, "The arrow flattened on it"); hero.release(BOW); });
        hero.finish(40, () -> {
            hero.ok(!RedshiftService.flagged(hero.p, RedshiftService.CARRYING), "Let go of with the key");
            hero.ok(hurt(under) > 4, "It burst where they landed: " + hurt(under));
            high.clean();
        });
    }

    // ---- Past Red

    /** Every image out and sixty blocks more closes the Starbow: both keys run through it, and stopping is being left behind. */
    @GameTest(template = "rewind_empty", batch = "redshift.pastred", timeoutTicks = 260)
    public static void pastRedNothingSeesThemAndThenTheyAreLeftBehind(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(4, 8, false);
        hero.check(() -> {
            IMAGES.glow(hero.p, 1);
            RedshiftFixture.ran(hero, 24);
            hero.press(FLYBY); hero.press(ORBIT);
            hero.ok(IMAGES.surging(hero.p) && RedshiftService.unseen(hero.p), "Both keys run them past red");
            hero.release(FLYBY); hero.release(ORBIT);
            foe.setTarget(hero.p);
            hero.ok(foe.getTarget() == null, "Nothing can see them: " + foe.getTarget());
        });
        hero.after(12, () -> { hero.press(STOP); hero.release(STOP); });
        hero.after(16, () -> {
            hero.ok(!IMAGES.surging(hero.p) && IMAGES.spent(hero.p), "Stopped, and their light isn't here yet");
            hero.ready();
            hero.ok(hero.press(FLYBY) != AbilityUseResult.SUCCESS, "Nothing can be done until it is");
        });
        hero.finish(12 + left(12) + 50, () -> hero.ok(!IMAGES.spent(hero.p), "It got here"));
    }

    // ---- The tree

    /** There and Back brings a friend home; Take the Speed stops a shot dead; Escape Velocity is straight up. */
    @GameTest(template = "rewind_empty", batch = "redshift.keys", timeoutTicks = 120)
    public static void theTreesOwnMovesFetchTakeAndClimb(GameTestHelper h) {
        NewHero hero = hero(h, 15, "there_and_back"), taker = hero(h, 15, "take_the_speed"), climber = hero(h, 15, "escape_velocity");
        taker.p.setPos(taker.at(16, 2, 2)); climber.p.setPos(climber.at(28, 2, 2));
        var pet = EntityType.WOLF.create(h.getLevel());
        Pillager archer = taker.foe(0, 12, true);
        double floor = climber.p.getY();
        Arrow[] shot = new Arrow[1];
        hero.check(() -> {
            pet.tame(hero.p);
            pet.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 9, 0, 0);
            hero.add(pet);
            shot[0] = taker.arrow(archer, new Vec3(0, 1.5, 7), new Vec3(0, 0, -1));
        });
        hero.after(2, () -> {
            hero.look(pet.getBoundingBox().getCenter());
            tap(hero, "redshift_there_and_back"); tap(taker, "redshift_take_the_speed"); tap(climber, "redshift_escape_velocity");
            hero.ok(shot[0].getDeltaMovement().length() < .05, "Its speed is theirs: " + shot[0].getDeltaMovement());
            hero.ok(Run.share(taker.p) > .2, "and they have it: " + Run.share(taker.p));
        });
        hero.finish(40, () -> {
            hero.ok(pet.distanceTo(hero.p) < 3 && ahead(hero, hero.at(5, 2, 2)) < 2, "Brought back to where they started: " + pet.distanceTo(hero.p) + ", " + ahead(hero, hero.at(5, 2, 2)));
            hero.ok(climber.p.getY() - floor > ESCAPE_LEAST, "Up and out: " + (climber.p.getY() - floor));
            taker.clean(); climber.clean();
        });
    }
    private static final double ESCAPE_LEAST = 14;

    /** Out of Sight: what hunts them has nothing to look at until they touch somebody. Doppler lasts ten seconds. */
    @GameTest(template = "rewind_empty", batch = "redshift.unseen", timeoutTicks = 120)
    public static void outOfSightEndsWithTheirFirstTouch(GameTestHelper h) {
        NewHero hero = hero(h, 15, "out_of_sight", "doppler");
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            tap(hero, "redshift_doppler");
            hero.ok(RedshiftService.flagged(hero.p, RedshiftService.SEEING), "They see what is coming and what is going");
            tap(hero, "redshift_out_of_sight");
            hero.ok(RedshiftService.unseen(hero.p), "Out of sight");
            foe.setTarget(hero.p);
            hero.ok(foe.getTarget() == null, "and nothing hunts them");
            hero.ready();
            tap(hero, FLYBY);
        });
        hero.finish(20, () -> hero.ok(hurt(foe) > 0 && !RedshiftService.unseen(hero.p), "Their first touch gives them away"));
    }

    // ---- Signatures and Supers

    /** Long Exposure: the picture is taken over three seconds, and every blow in it lands when the shutter closes. */
    @GameTest(template = "rewind_empty", batch = "redshift.exposure", timeoutTicks = 120)
    public static void aLongExposureLandsAllAtOnce(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager a = hero.foe(-3, 5, true), b = hero.foe(4, 6, true), out = hero.foe(0, 30, true);
        hero.check(() -> hero.ok(LongExposure.canUse(hero.p) && LongExposure.activate(hero.p, 2), "The shutter opens"));
        hero.after(SHUTTER - 4, () -> { hero.ok(hurt(a) == 0 && hurt(b) == 0, "Nothing has landed: " + hurt(a) + ", " + hurt(b)); hero.ok(RedshiftService.unseen(hero.p), "and nobody sees them"); });
        hero.finish(SHUTTER + 4, () -> {
            hero.ok(hurt(a) > 6 && hurt(b) > 6, "Every blow lands together: " + hurt(a) + ", " + hurt(b));
            hero.ok(hurt(out) == 0 && !RedshiftService.unseen(hero.p), "Outside the picture nothing did");
        });
    }

    /** The Long Way Round: they leave one way and arrive from the other, through the foe, and stop where they began. */
    @GameTest(template = "rewind_empty", batch = "redshift.round", timeoutTicks = 140)
    public static void theLongWayRoundArrivesFromBehindThem(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        RedshiftFixture.field(h, hero);
        Pillager foe = hero.foe(0, 7, true);
        Vec3 start = hero.p.position();
        hero.check(() -> { hero.look(foe.getBoundingBox().getCenter()); hero.ok(LongWayRound.canUse(hero.p) && LongWayRound.activate(hero.p, 3), "Away"); });
        hero.after(GONE + 4, () -> hero.ok(ahead(hero, start) < -20 && RedshiftService.unseen(hero.p) && hurt(foe) == 0, "Gone the other way: " + ahead(hero, start)));
        hero.finish(ROUND + 16, () -> {
            hero.ok(hurt(foe) > 15, "Through them from behind: " + hurt(foe));
            hero.ok(hero.p.position().distanceTo(start) < 3 && !hero.p.isNoGravity() && !RedshiftService.unseen(hero.p), "and home: " + hero.p.position().distanceTo(start));
            RedshiftFixture.leave(h);
        });
    }

    /** Dark Star holds and draws in whoever is inside, then lets go of everything. */
    @GameTest(template = "rewind_empty", batch = "redshift.star", timeoutTicks = 200)
    public static void aDarkStarDrawsThemInAndLetsGo(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(0, 6, false), beside = hero.foe(4, 7, false);
        float[] held = new float[1];
        hero.check(() -> hero.ok(Ultimates.start(new RedshiftUltimates.DarkStar(hero.p, 3, foe)), "It starts"));
        hero.after(STAR_IN + 20, () -> hero.ok(RedshiftService.unseen(hero.p), "Too fast to see"));
        hero.after(STAR_ENDS - 4, () -> { held[0] = hurt(beside); hero.ok(beside.distanceTo(foe) < 4, "Drawn together: " + beside.distanceTo(foe)); });
        hero.finish(RedshiftUltimates.DarkStar.TICKS + 6, () -> {
            hero.ok(hurt(foe) > 15 && hurt(beside) > held[0] + 8, "All of the light at once: " + hurt(foe) + ", " + held[0] + " to " + hurt(beside));
            hero.ok(!RedshiftService.unseen(hero.p) && !hero.p.isNoGravity(), "and they are back");
        });
    }

    /** Too Late: blows at a friend land on their light. Everybody Run mends them and leaves them quick. */
    @GameTest(template = "rewind_empty", batch = "redshift.late", timeoutTicks = 120)
    public static void tooLateSparesFriends(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        var pet = EntityType.WOLF.create(h.getLevel());
        Pillager foe = hero.foe(3, 3, true), other = hero.foe(-3, 3, true);
        hero.check(() -> {
            pet.tame(hero.p);
            pet.moveTo(hero.p.getX() + 2, hero.p.getY(), hero.p.getZ() + 1, 0, 0);
            hero.add(pet);
            hero.ok(Ultimates.start(new RedshiftUltimates.TooLate(hero.p, 3)), "Too Late starts");
        });
        hero.after(10, () -> {
            float had = pet.getHealth(), mine = hero.p.getHealth();
            pet.hurt(foe.damageSources().mobAttack(foe), 5);
            hero.p.hurt(foe.damageSources().mobAttack(foe), 5);
            hero.ok(pet.getHealth() == had && hero.p.getHealth() == mine, "Both blows landed on light");
            Ultimates.stop(hero.p);
            pet.invulnerableTime = 0;
            pet.hurt(other.damageSources().mobAttack(other), 5);
        });
        hero.finish(12, () -> hero.ok(pet.getHealth() < pet.getMaxHealth(), "Over, they can be hurt again"));
    }

    // ---- Riding a wall

    /** Met on a slant at speed, a wall is ridden along for as long as it lasts, and left at its end still going; square on, or slowly, it isn't. */
    @GameTest(template = "rewind_empty", batch = "redshift.bank")
    public static void aWallMetOnASlantIsRiddenToItsEnd(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        for (int z = 1; z < 11; z++) for (int y = 2; y < 9; y++) h.setBlock(7, y, z, net.minecraft.world.level.block.Blocks.STONE);
        hero.check(() -> {
            hero.p.setPos(hero.at(6.19, 2, 2));
            hero.ok(Bank.meet(hero.p, new Vec3(.5, 0, .8), .3) == null, "Not at a walk");
            hero.ok(Bank.meet(hero.p, new Vec3(1, 0, .1), .7) == null, "Not head-on");
            Bank.Ride ride = Bank.meet(hero.p, new Vec3(.5, 0, .8), .7);
            hero.ok(ride != null && !ride.right() && ride.along.z > .99, "Taken along it, the wall on their left");
            Vec3 start = hero.p.position();
            int ticks = 0;
            while (Bank.steer(hero.p, ride, true, true, false, false) && ticks++ < 60) {
                hero.p.move(net.minecraft.world.entity.MoverType.SELF, hero.p.getDeltaMovement());
                if (ticks == 6) hero.ok(hero.p.getY() > start.y + .9 && Math.abs(hero.p.getX() - start.x) < .1, "Up on it: " + hero.p.position().subtract(start));
            }
            hero.ok(ticks > 9 && ahead(hero, start) > 7.5 && hero.p.getDeltaMovement().z > .5, "To its end and off it still going: " + ticks + ", " + ahead(hero, start) + ", " + hero.p.getDeltaMovement());
            hero.p.setPos(start);
            ride = Bank.meet(hero.p, new Vec3(.5, 0, .8), .7);
            Bank.steer(hero.p, ride, true, true, true, false);
            hero.ok(hero.p.getDeltaMovement().x < -.4 && hero.p.getDeltaMovement().y > .4 && hero.p.getDeltaMovement().z > .7, "Jumping comes off it faster: " + hero.p.getDeltaMovement());
            hero.p.setPos(start);
            Run.quicken(hero.p, 1);
        });
        // What the server makes of a body going along beside a wall.
        for (int i = 1; i < 9; i++) hero.after(i, () -> { hero.p.setOnGround(false); hero.p.setPos(hero.p.position().add(0, .05, .8)); });
        hero.after(8, () -> hero.ok(RedshiftService.flagged(hero.p, RedshiftService.BANK_LEFT) && !RedshiftService.flagged(hero.p, RedshiftService.BANK_RIGHT) && Run.running(hero.p), "Everyone sees them lean out from it"));
        hero.finish(20, () -> hero.ok(!RedshiftService.flagged(hero.p, RedshiftService.BANK_LEFT), "and stand up again after"));
    }

    // ---- Reactions

    /** Aurora leaves her rail up for a friend at a run, and it throws them off its far end. */
    @GameTest(template = "rewind_empty", batch = "redshift.rail", timeoutTicks = 120)
    public static void aRailThrowsARunnerOffItsFarEnd(GameTestHelper h) {
        NewHero aurora = new NewHero(h, NewPowers.AURORA, 12), runner = new NewHero(h, NewPowers.REDSHIFT, 12, true);
        IMAGES.pool(runner.p);
        aurora.ally(runner);
        java.util.List<Vec3> line = new java.util.ArrayList<>();
        Vec3 from = aurora.at(5, 2, 2);
        for (int i = 0; i <= 12; i++) line.add(from.add(0, i * .3, i * .8));
        double[] fast = new double[1];
        aurora.check(() -> {
            aurora.ok(Reactions.near(aurora.p, from), "Worth leaving up");
            runner.p.setPos(from.add(0, 0, .3));
            Reactions.rail(aurora.p, line);
            aurora.ok(Casts.running(runner.p, Pass.class) == null, "Standing by it does nothing");
            Run.quicken(runner.p, 1);
            Reactions.rail(aurora.p, line);
            aurora.ok(Casts.running(runner.p, Pass.class) != null, "Running at it takes them up");
        });
        for (int i = 1; i < 12; i++) aurora.after(i, () -> fast[0] = Math.max(fast[0], runner.p.getDeltaMovement().y));
        aurora.finish(12, () -> {
            boolean out = Run.out(runner.p) > 0;
            aurora.bothTold(runner, "express_line");
            runner.clean();
            aurora.ok(out && fast[0] > .3, "Up and off the end, with an image left behind: " + fast[0]);
        });
    }

    /** A Sunshot fired across a friend's wake is carried down it, to someone it was never aimed at. */
    @GameTest(template = "rewind_empty", batch = "redshift.sunshot", timeoutTicks = 120)
    public static void aSunshotIsCarriedAlongAWake(GameTestHelper h) {
        NewHero hero = hero(h, 12), sun = new NewHero(h, NewPowers.SUNBORN, 12, true);
        hero.ally(sun);
        com.jayptucker.heroesevolved.sunborn.Daylight.DAYLIGHT.fill(sun.p);
        sun.p.setPos(sun.at(1, 2, 2));
        hero.p.setPos(hero.at(10, 2, 7));
        Pillager foe = sun.foe(7, 5, true);
        hero.check(() -> {
            // From one side to the other, straight across what is in front of the Sunborn.
            RedshiftFixture.along(hero, hero.at(-6, 2, 7), hero.p.position());
            sun.look(sun.at(1, 3.1, 9));
            hero.ok(Reactions.carries(sun.p, sun.p.getEyePosition(), sun.at(1, 3.1, 9)) != null, "It meets the wake");
            hero.ok(sun.press("sunborn_sunshot") == AbilityUseResult.SUCCESS, "Sunshot");
            sun.release("sunborn_sunshot");
        });
        hero.finish(40, () -> {
            float hit = hurt(foe);
            hero.bothTold(sun, "carried_away");
            sun.clean();
            hero.ok(hit > 0, "Carried round to them");
        });
    }

    /** A runner goes through a friend's seam uninvited and comes out still going, with their road behind them on both sides of it. */
    @GameTest(template = "rewind_empty", batch = "redshift.seam", timeoutTicks = 120)
    public static void aRunnerKeepsTheirSpeedThroughASeam(GameTestHelper h) {
        NewHero walker = new NewHero(h, NewPowers.WORLDWALKING, 12), runner = new NewHero(h, NewPowers.REDSHIFT, 12, true);
        IMAGES.pool(runner.p);
        walker.ally(runner);
        com.jayptucker.heroesevolved.worldwalking.SeamFixture.two(walker.p, walker.at(5, 3, 6), walker.at(9, 3, 3));
        runner.p.setPos(runner.at(5, 2, 2));
        Vec3[] left = new Vec3[1];
        for (int i = 14; i < 26; i++) walker.after(i, () -> {
            if (left[0] != null) return;
            Run.quicken(runner.p, 1);
            Vec3 was = runner.p.position();
            if (was.distanceTo(runner.at(9, 2, 3)) < 2.5) { left[0] = runner.p.getDeltaMovement(); return; }
            runner.p.xo = was.x; runner.p.yo = was.y; runner.p.zo = was.z;
            runner.p.setPos(was.add(0, 0, .6));
        });
        walker.finish(28, () -> {
            Road road = Run.road(runner.p);
            boolean cut = road != null && road.points.stream().anyMatch(Road.Point::gap);
            double now = left[0] == null ? 0 : left[0].horizontalDistance();
            walker.bothTold(runner, "right_through");
            runner.clean();
            walker.ok(left[0] != null, "Out of the other one");
            walker.ok(cut, "Their road goes in at one and out at the other");
            walker.ok(now > .6, "still at a run: " + now);
        });
    }

    /** The Red Signal Lamp on a runner: a quarter faster, and what they had waits three seconds for them, whichever way they go next. */
    @GameTest(template = "rewind_empty", batch = "redshift.lamp", timeoutTicks = 260)
    public static void theRedLampKeepsARunnersSpeed(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        net.minecraft.world.item.ItemStack lamp = new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.RED_SIGNAL_LAMP.get());
        hero.p.getInventory().setItem(20, lamp);
        com.jayptucker.heroesevolved.item.RelicsWorn.toggle(hero.p, lamp);
        double[] had = new double[2];
        run(hero, 1, 40, new Vec3(0, 0, .6));
        hero.after(38, () -> {
            Run.Runner r = Run.of(hero.p);
            had[0] = r.pace;
            var stride = hero.p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(Run.STRIDE);
            double without = 1 + Math.round((r.pace - 1) * 4) / 4.0;
            hero.ok(stride != null && Math.abs(1 + stride.amount() - without * 1.25) < .01, "A quarter faster: " + stride + " against " + without);
        });
        hero.after(56, () -> {
            hero.ok(!Run.running(hero.p) && Run.of(hero.p).pace == 1, "They are standing");
            hero.ok(com.jayptucker.heroesevolved.item.RedSignalLampItem.holds(lamp, h.getLevel()) > 0, "and the lamp has it for them");
        });
        run(hero, 80, 3, new Vec3(.6, 0, 0));
        hero.after(82, () -> {
            hero.ok(Run.of(hero.p).pace >= had[0] - .05, "Off another way, as fast as they came: " + Run.of(hero.p).pace + " of " + had[0]);
            hero.ok(com.jayptucker.heroesevolved.item.RedSignalLampItem.holds(lamp, h.getLevel()) == 0, "It has let go of it");
        });
        run(hero, 170, 3, new Vec3(-.6, 0, 0));
        hero.finish(172, () -> hero.ok(Run.of(hero.p).pace < 1.6, "Three seconds and no more: " + Run.of(hero.p).pace));
    }
}
