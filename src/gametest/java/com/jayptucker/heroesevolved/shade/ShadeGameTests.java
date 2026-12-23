package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sunborn.SunbornNodes;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.Umbra.UMBRA;

/**
 * What Shade does, on the ticks it is drawn doing it: where shadows fall and how far theirs reaches, the hand from behind,
 * going under, being held, lights covered and given back, the shapes hands make, changing places and the shadow that runs,
 * the tree's own answers, and what other powers do to a shadow.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShadeGameTests {
    private static final String HAND = "shade_underhand", UNDER = "shade_go_under", STAY = "shade_stay_put", LIGHTS = "shade_lights_out", SHAPES = "shade_hand_shadows";
    private static final int NOON = 6000, EVENING_LIGHT = 11_500, NIGHT_TIME = 18_000;

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    private static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "shade_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.SHADE, level, real, ids);
        UMBRA.fill(hero.p);
        return hero;
    }
    /** Every batch here sets its own hour: the full suite reaches a test at any time of day. A moonlit night, unless it asks for none. */
    private static void hour(GameTestHelper h, int time) { h.getLevel().setDayTime(time); Shadows.clear(); }
    /**
     * Nothing over the ground between two spots, as high as a look at the sun goes. In the full suite another test's blocks can
     * be standing over the plot (sky light 13 where it should be 15), and then there truly is no sun there. The lid stays: it is
     * a barrier, which throws no shadow.
     */
    private static void openSky(GameTestHelper h, BlockPos a, BlockPos b) {
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        BlockPos low = new BlockPos(Math.min(a.getX(), b.getX()) - 3, a.getY(), Math.min(a.getZ(), b.getZ()) - 3), high = new BlockPos(Math.max(a.getX(), b.getX()) + 3, a.getY() + 56, Math.max(a.getZ(), b.getZ()) + 3);
        for (BlockPos at : BlockPos.betweenClosed(low, high)) {
            var state = h.getLevel().getBlockState(at);
            if (state.isAir() || state.is(Blocks.BARRIER)) continue;
            found.merge(state.getBlock().getDescriptionId() + " at +" + (at.getY() - a.getY()), 1, Integer::sum);
            h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 18);
        }
        if (!found.isEmpty()) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("Left by another test over {}: {}", a, found);
    }
    private static void tap(NewHero hero, String move) { hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts"); hero.release(move); }
    /** Looking at the hero: a mob fresh from {@code create} has its head to the south, whichever way it was set down. */
    private static void faces(Pillager foe) { foe.setYHeadRot(180); foe.setYBodyRot(180); }
    private static void ready(NewHero hero) { UMBRA.glow(hero.p, 1.4); hero.ok(UMBRA.ready(hero.p), "Fixture: the shadow is sitting up"); }
    private static Vec3 behindOf(Pillager foe) { return foe.position().subtract(Vec3.directionFromRotation(0, foe.getYHeadRot())); }

    // ---- The light

    /** Short at noon, long in the evening and away from the sun, outward from a lamp, and nothing to see in the dark. */
    @GameTest(template = "rewind_empty", batch = "shade.light", timeoutTicks = 80)
    public static void theLightSaysWhereAShadowFalls(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            openSky(h, hero.p.blockPosition(), foe.blockPosition());
            hour(h, NOON);
            Shadows.Fall noon = Shadows.fall(foe);
            hero.ok(noon.light().kind() == Shadows.Kind.SUN && noon.lies() && noon.length() < 1, "A puddle at noon: " + noon);
            hero.ok(Shadows.lit(h.getLevel(), hero.p.position().add(2, 0, 2)), "The open ground is lit");
            hour(h, EVENING_LIGHT);
            Shadows.Fall late = Shadows.fall(foe);
            hero.ok(late.length() > 3 && late.along().x > .9, "Long, and away from the low sun: " + late);
            hero.ok(Shadows.low(h.getLevel()), "Low enough for the Evening Road");
            hour(h, NIGHT_TIME);
            hero.ok(!Shadows.lit(h.getLevel(), hero.p.position()), "The whole land is dark");
            h.setBlock(5, 3, 4, Blocks.GLOWSTONE);
        });
        hero.finish(20, () -> {
            Shadows.clear();
            Shadows.Fall lamp = Shadows.fall(foe);
            hero.ok(lamp.light().kind() == Shadows.Kind.LAMP && lamp.along().z > .9, "Outward from the lamp: " + lamp);
            hero.ok(Shadows.lit(h.getLevel(), foe.position()), "And the ground round it is lit");
        });
    }

    /** Two at Level 1, four at 10, six at 20, eight at 30; six blocks of light at first and twelve in the end. */
    @GameTest(template = "rewind_empty", batch = "shade.grows")
    public static void theBodyGrowsWithThePower(GameTestHelper h) {
        for (int[] w : new int[][]{{1, 2}, {9, 2}, {10, 4}, {20, 6}, {30, 8}}) {
            NewHero hero = hero(h, w[0]);
            hero.check(() -> hero.ok(UMBRA.home(hero.p) == w[1], "Level " + w[0] + " casts " + UMBRA.home(hero.p)));
            hero.clean();
        }
        h.assertTrue(lit(1) == 6 && lit(30) == 12, "Its reach over light");
        h.succeed();
    }

    /** Lit ground is the distance: too much of it and the hand stops short; shade on the way, or night, and it arrives. */
    @GameTest(template = "rewind_empty", batch = "shade.reach", timeoutTicks = 60)
    public static void onlyLitGroundCounts(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        hero.p.setPos(hero.at(5, 2, 1));
        Pillager foe = hero.foe(0, 9.6, true);
        hero.look(Casts.centre(foe));
        hero.check(() -> {
            hour(h, NOON);
            hero.ok(ShadeService.reach(hero.p, foe) == null, "Nine blocks of noon are too many at Level 1");
            hero.ok(hero.press(HAND) != AbilityUseResult.SUCCESS, "so nothing is spent"); hero.release(HAND);
            Dusk.lay(hero.p, hero.p.position().add(0, 0, 5), 3, 100);
        });
        hero.after(18, () -> {
            Shadows.clear();
            Shadows.Way way = ShadeService.reach(hero.p, foe);
            hero.ok(way != null && way.lit() < lit(1), "A patch of dusk on the way, and it is only " + (way == null ? "nothing" : way.lit()));
            Dusk.forget(hero.p);
        });
        hero.finish(36, () -> {
            Shadows.clear();
            hero.ok(ShadeService.reach(hero.p, foe) == null, "The dusk has gone");
            hour(h, NIGHT_TIME);
            hero.ok(ShadeService.reach(hero.p, foe) != null, "At night it is all one shadow");
        });
    }

    // ---- Underhand

    /** It creeps there, rises behind them, and only then strikes; the shadow it took is gone until it has slid home. */
    @GameTest(template = "rewind_empty", batch = "shade.hand", timeoutTicks = 200)
    public static void theHandComesUpBehindThem(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 1);
        Pillager foe = hero.foe(0, 6, true);
        int[] lands = new int[1];
        hero.look(Casts.centre(foe));
        hero.check(() -> {
            lands[0] = touch(ShadeService.reach(hero.p, foe).total()) + RISE;
            tap(hero, HAND);
            hero.ok(UMBRA.home(hero.p) == 1, "One of two is away: " + UMBRA.home(hero.p));
            hero.after(lands[0] - 1, () -> hero.ok(hurt(foe) == 0, "It hasn't touched them yet"));
            hero.after(lands[0] + 3, () -> hero.ok(hurt(foe) >= 4.5 && hurt(foe) < 7, "Five, from behind: " + hurt(foe)));
        });
        hero.finish(150, () -> hero.ok(UMBRA.home(hero.p) == 2, "And it has slid home"));
    }

    /** Kept waiting in the shadow of somebody who doesn't know, it lands harder. */
    @GameTest(template = "rewind_empty", batch = "shade.wait", timeoutTicks = 160)
    public static void theLongerItWaitsUnseenTheHarderItLands(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 1);
        Pillager foe = hero.foe(0, 6, true);
        foe.moveTo(foe.getX(), foe.getY(), foe.getZ(), 0, 0); foe.setYHeadRot(0); foe.setYBodyRot(0);
        hero.look(Casts.centre(foe));
        hero.check(() -> hero.ok(hero.press(HAND) == AbilityUseResult.SUCCESS, "Sent"));
        hero.after(50, () -> { hero.ok(ShadeService.flagged(hero.p, ShadeService.WAITING) && hurt(foe) == 0, "It lies there waiting"); hero.release(HAND); });
        hero.finish(64, () -> hero.ok(hurt(foe) > 7.5, "Harder than five: " + hurt(foe)));
    }

    /** A shield is raised at whoever stands in front: the blow comes from the other side. */
    @GameTest(template = "rewind_empty", batch = "shade.shield", timeoutTicks = 80)
    public static void aShieldFacesTheWrongWay(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        faces(foe);
        foe.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        foe.startUsingItem(InteractionHand.OFF_HAND);
        hero.finish(10, () -> {
            hero.ok(foe.isBlocking(), "Fixture: the shield is up");
            ShadeService.strike(hero.p, foe, 4, hero.p.position());
            hero.ok(hurt(foe) == 0, "From the front it holds");
            ShadeService.strike(hero.p, foe, 4, behind(foe.position(), foe.getYHeadRot(), 1));
            hero.ok(hurt(foe) > 3, "From behind it is no use");
        });
    }

    /** Sneaking it only taps a shoulder: no harm, and everyone turns round to look. */
    @GameTest(template = "rewind_empty", batch = "shade.tap", timeoutTicks = 80)
    public static void aTapOnTheShoulderTurnsThemRound(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 6, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        foe.setTarget(hero.p);
        faces(foe);
        hero.look(Casts.centre(foe));
        hero.p.setShiftKeyDown(true);
        hero.check(() -> { hero.ok(foe.getTarget() == hero.p, "Fixture: hunting"); tap(hero, HAND); });
        hero.finish(30, () -> {
            hero.ok(hurt(foe) == 0, "No harm");
            hero.ok(foe.getTarget() == null, "It forgets who it was after");
            Vec3 face = Vec3.directionFromRotation(0, foe.getYHeadRot());
            hero.ok(face.dot(hero.p.position().subtract(foe.position()).normalize()) < .2, "And looks the other way: " + face);
        });
    }

    /** On the run the shadow takes their legs; in the air it comes up all round where they land. */
    @GameTest(template = "rewind_empty", batch = "shade.trip", timeoutTicks = 120)
    public static void itTripsAndItBursts(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 6, false), near = hero.foe(1.6, 1.4, true);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.look(Casts.centre(foe));
        hero.p.setSprinting(true);
        hero.check(() -> tap(hero, HAND));
        hero.after(20, () -> {
            hero.ok(hurt(foe) > 2 && Captives.bound(foe), "Off its feet: " + hurt(foe));
            hero.p.setSprinting(false);
            hero.ready(); hero.lift(1.6);
            tap(hero, HAND);
        });
        hero.after(24, () -> { hero.p.setPos(hero.at(5, 2, 2)); hero.p.setOnGround(true); });
        hero.finish(34, () -> hero.ok(hurt(near) > 4, "Fingers first, under everyone near: " + hurt(near)));
    }

    /** Knife in the Back: three times as hard on a foe that isn't looking. Down the Line: on through every shadow that touches. */
    @GameTest(template = "rewind_empty", batch = "shade.evolved", timeoutTicks = 120)
    public static void theHandsTwoEvolutions(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero knife = hero(h, 10, "knife_in_the_back"), line = hero(h, 10, "down_the_line");
        line.p.setPos(line.at(9, 2, 2));
        Pillager back = knife.foe(-2, 6, true), a = line.foe(-1, 5, true), b = line.foe(-1, 8, true);
        back.moveTo(back.getX(), back.getY(), back.getZ(), 0, 0); back.setYHeadRot(0);
        knife.look(Casts.centre(back)); line.look(Casts.centre(a));
        knife.check(() -> { tap(knife, HAND); tap(line, HAND); });
        knife.finish(50, () -> {
            float alone = hurt(back), first = hurt(a), second = hurt(b);
            line.clean();
            knife.ok(alone > first * 2, "Three times as hard: " + alone + " against " + first);
            knife.ok(second > first * .5 && second < first, "And on to the next: " + first + ", then " + second);
        });
    }

    // ---- Go Under

    /** A tap: out of their shadow, behind them, and whoever was hunting has lost them. */
    @GameTest(template = "rewind_empty", batch = "shade.under", timeoutTicks = 120)
    public static void theyComeUpBehindWhoeverCastsIt(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 6, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        foe.setTarget(hero.p);
        Vec3 from = hero.p.position();
        hero.look(Casts.centre(foe));
        hero.check(() -> tap(hero, UNDER));
        hero.after(DROP + 2, () -> hero.ok(Under.is(hero.p) && hero.p.getBbHeight() < .5F, "Down, and flat: " + hero.p.getBbHeight()));
        hero.after(26, () -> {
            hero.ok(!Under.is(hero.p) && hero.p.getBbHeight() > 1.5F, "Up again");
            hero.ok(hero.p.position().distanceTo(behindOf(foe)) < 1.6, "Behind them: " + hero.p.position().subtract(foe.position()));
            hero.ok(foe.getTarget() == null, "They have lost them");
        });
        hero.finish(28, () -> hero.ok(hero.p.position().distanceTo(from) > 4, "Somewhere else"));
    }

    /** Their own game says where they have crawled to, and is not believed about the middle of a wall, or nowhere at all. */
    @GameTest(template = "rewind_empty", batch = "shade.crawl", timeoutTicks = 120)
    public static void noShadowInsideStone(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 12);
        BlockPos wall = BlockPos.containing(hero.p.position().add(1, 0, 0));
        hero.check(() -> { hero.look(hero.p.position().add(0, 1.6, 5)); hero.press(UNDER); });
        hero.finish(DROP + 12, () -> {
            hero.p.serverLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            Vec3 was = hero.p.position();
            hero.ok(Under.lying(hero.p), "Down there");
            Under.crawl(hero.p, wall.getCenter(), Direction.UP.get3DDataValue());
            Under.crawl(hero.p, new Vec3(was.x, Double.NaN, was.z), Direction.UP.get3DDataValue());
            hero.ok(hero.p.position().equals(was), "Not in there");
            Vec3 side = new Vec3(wall.getX(), wall.getY() + .5, wall.getZ() + .5);
            Under.crawl(hero.p, side, Direction.WEST.get3DDataValue());
            hero.ok(Crawl.spot(hero.p.position(), Direction.WEST).distanceTo(side) < .01, "But up the side of it");
            hero.release(UNDER);
        });
    }

    /** Held, they stay down: in the light anyone can strike the shadow, half as hard again; a torch throws them out. */
    @GameTest(template = "rewind_empty", batch = "shade.flat", timeoutTicks = 160)
    public static void inTheLightAShadowCanBeStruck(GameTestHelper h) {
        hour(h, NOON);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> hero.ok(hero.press(UNDER) == AbilityUseResult.SUCCESS, "Down"));
        hero.after(14, () -> {
            hero.ok(Under.lying(hero.p), "They lie there while the key is held");
            float was = hero.p.getHealth();
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 4);
            hero.ok(was - hero.p.getHealth() > 5 && !Under.lying(hero.p), "Struck half as hard again, and out: " + (was - hero.p.getHealth()));
            hero.release(UNDER);
            hero.p.setHealth(hero.p.getMaxHealth());
        });
        hero.after(40, () -> { hero.ready(); hour(h, NIGHT_TIME); hero.ok(hero.press(UNDER) == AbilityUseResult.SUCCESS, "Down again, at night"); });
        hero.after(70, () -> {
            hero.ok(Under.lying(hero.p), "In the dark there is no hurry");
            Under.flash(h.getLevel(), hero.p.position().add(1, 1, 0), 6, foe);
            hero.ok(!Under.lying(hero.p), "A flash close by throws them out");
        });
        hero.finish(74, () -> hero.release(UNDER));
    }

    /** Sneaking: into the shadow of whoever they look at, and wherever that goes, they go. */
    @GameTest(template = "rewind_empty", batch = "shade.ride", timeoutTicks = 120)
    public static void theyRideInAnothersShadow(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.look(Casts.centre(foe));
        hero.p.setShiftKeyDown(true);
        hero.check(() -> tap(hero, UNDER));
        hero.after(12, () -> { hero.ok(Under.host(hero.p) == foe, "They ride"); hero.p.setShiftKeyDown(false); foe.setPos(foe.position().add(3, 0, -2)); });
        hero.after(16, () -> { hero.ok(hero.p.position().distanceTo(foe.position()) < 2, "and go where it goes"); hero.ready(); tap(hero, UNDER); });
        hero.finish(30, () -> hero.ok(!Under.is(hero.p) && hero.p.position().distanceTo(foe.position()) < 3, "Pressed again they come up behind it"));
    }

    /** From any height: into the shadow on the ground below, and no harm in it. */
    @GameTest(template = "rewind_empty", batch = "shade.fall", timeoutTicks = 100)
    public static void theyFallIntoTheirShadowUnharmed(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        double ground = hero.p.getY();
        hero.lift(3);
        hero.p.fallDistance = 60;
        hero.check(() -> tap(hero, UNDER));
        hero.finish(40, () -> hero.ok(!Under.is(hero.p) && Math.abs(hero.p.getY() - ground) < .1 && hero.p.fallDistance == 0 && hero.p.getHealth() == hero.p.getMaxHealth(),
                "On their feet: " + (hero.p.getY() - ground) + " up, fallen " + hero.p.fallDistance));
    }

    // ---- Stay Put

    /** Its own shadow holds it; let the light swing round, and it lets go. */
    @GameTest(template = "rewind_empty", batch = "shade.stay", timeoutTicks = 160)
    public static void theirOwnShadowHoldsThem(GameTestHelper h) {
        hour(h, EVENING_LIGHT);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 4, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.look(Casts.centre(foe));
        hero.check(() -> tap(hero, STAY));
        hero.after(16, () -> hero.ok(Captives.bound(foe) && Captives.is(foe, Captives.How.ROOTED), "Held by the legs"));
        // Morning: the sun is on the other side.
        hero.after(20, () -> hour(h, 500));
        hero.finish(32, () -> hero.ok(!Captives.bound(foe), "Its shadow lies the other way, and the hands are gone"));
    }

    /** Kept held they pull, and what goes down is coughed up again. */
    @GameTest(template = "rewind_empty", batch = "shade.sink", timeoutTicks = 200)
    public static void whatIsPulledUnderIsCoughedUp(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 4, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.look(Casts.centre(foe));
        float[] was = new float[1];
        hero.check(() -> hero.ok(hero.press(STAY) == AbilityUseResult.SUCCESS, "Held"));
        hero.after(70, () -> { was[0] = hurt(foe); hero.ok(Captives.is(foe, Captives.How.HELD), "Under, and helpless"); hero.release(STAY); });
        hero.finish(76, () -> hero.ok(hurt(foe) > was[0] + 4 && !Captives.bound(foe), "Coughed up: " + was[0] + ", then " + hurt(foe)));
    }

    /** Hands left waiting take the first foe that steps there. */
    @GameTest(template = "rewind_empty", batch = "shade.snare", timeoutTicks = 160)
    public static void handsWaitInAShadow(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(3, 8, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        Vec3 spot = hero.p.position().add(0, 0, 5);
        hero.look(spot);
        hero.p.setShiftKeyDown(true);
        hero.check(() -> tap(hero, STAY));
        hero.after(30, () -> { hero.p.setShiftKeyDown(false); hero.ok(hurt(foe) == 0 && !Captives.bound(foe), "Nobody yet"); foe.setPos(spot); });
        hero.finish(36, () -> hero.ok(Captives.bound(foe) && hurt(foe) > 1, "Caught"));
    }

    /** After a dodge the attacker's arm is caught: it can walk, and it can't strike. */
    @GameTest(template = "rewind_empty", batch = "shade.arm", timeoutTicks = 100)
    public static void aCaughtArmCantStrike(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true);
        Press.dodge(hero.p, foe);
        hero.check(() -> {
            tap(hero, STAY);
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 4);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "The blow never comes");
        });
        hero.finish(50, () -> {
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 4);
            hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "Two seconds later it can");
            hero.p.setHealth(hero.p.getMaxHealth());
        });
    }

    // ---- Lights Out

    /** Covered, the block still stands and gives no light; nothing spawns in that dark; touched by its owner, it is back. */
    @GameTest(template = "rewind_empty", batch = "shade.lights", timeoutTicks = 200)
    public static void aCoveredLightIsNeverBroken(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6);
        ServerLevel level = h.getLevel();
        BlockPos lamp = new BlockPos(6, 3, 8), at = h.absolutePos(lamp);
        h.setBlock(lamp, Blocks.GLOWSTONE);
        hero.after(10, () -> {
            LoadedGround.lit(h, at);
            hero.ok(level.getBrightness(LightLayer.BLOCK, at.below()) == 14, "Fixture: it burns: " + level.getBrightness(LightLayer.BLOCK, at.below()));
            hero.look(at.getCenter());
            tap(hero, LIGHTS);
        });
        hero.after(34, () -> {
            hero.ok(Lights.covered(level, at), "A hand is over it");
            hero.ok(level.getBlockState(at).is(Blocks.GLOWSTONE), "The block is as it was");
            LoadedGround.lit(h, at);
            hero.ok(level.getBrightness(LightLayer.BLOCK, at.below()) == 0, "It gives no light: " + level.getBrightness(LightLayer.BLOCK, at.below()));
            hero.ok(Lights.made(level, at.below()), "No monster appears in a dark they made");
            CompoundTag kept = Lights.Store.of(level).save(new CompoundTag(), level.registryAccess());
            hero.ok(!kept.isEmpty(), "It is kept with the world, so a stopped server opens it again");
            Lights.open(level, at);
        });
        hero.finish(60, () -> {
            LoadedGround.lit(h, at);
            hero.ok(level.getBrightness(LightLayer.BLOCK, at.below()) == 14 && !Lights.made(level, at.below()), "Opened, it burns as before");
        });
    }

    /** Held, the dusk is drawn in: noon goes dim round them, every light near is covered, and both come back. */
    @GameTest(template = "rewind_empty", batch = "shade.dusk", timeoutTicks = 200)
    public static void theDuskIsAllOneShadow(GameTestHelper h) {
        hour(h, NOON);
        NewHero hero = hero(h, 6);
        ServerLevel level = h.getLevel();
        BlockPos lamp = h.absolutePos(new BlockPos(8, 3, 6));
        h.setBlock(8, 3, 6, Blocks.GLOWSTONE);
        hero.check(() -> { hero.ok(Shadows.lit(level, hero.p.position()), "Noon"); hero.ok(hero.press(LIGHTS) == AbilityUseResult.SUCCESS, "Drawn"); });
        hero.after(40, () -> {
            Shadows.clear();
            hero.ok(!Shadows.lit(level, hero.p.position()) && Dusk.at(level, hero.p.position()) != null, "No light falls in it");
            hero.ok(Lights.covered(level, lamp), "The lamp is covered");
            hero.release(LIGHTS);
        });
        hero.finish(80, () -> {
            Shadows.clear();
            hero.ok(Shadows.lit(level, hero.p.position()) && !Lights.covered(level, lamp), "Let go, and it is noon");
        });
    }

    /** Sneaking they take the light itself, and set it down where they look. */
    @GameTest(template = "rewind_empty", batch = "shade.take", timeoutTicks = 120)
    public static void aLightCanBeCarriedOff(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6);
        ServerLevel level = h.getLevel();
        BlockPos lamp = h.absolutePos(new BlockPos(8, 3, 6));
        h.setBlock(8, 3, 6, Blocks.GLOWSTONE);
        hero.p.setShiftKeyDown(true);
        hero.look(lamp.getCenter());
        hero.check(() -> { tap(hero, LIGHTS); hero.ok(LightsOut.carrying(hero.p) == 1 && Lights.covered(level, lamp), "It is in their hand"); });
        Vec3 spot = hero.p.position().add(-3, 0, 5);
        hero.after(12, () -> { hero.ready(); hero.look(spot); tap(hero, LIGHTS); hero.ok(LightsOut.carrying(hero.p) == 0, "Set down"); });
        hero.finish(40, () -> {
            Shadows.clear();
            LoadedGround.lit(h, BlockPos.containing(spot));
            hero.ok(level.getBrightness(LightLayer.BLOCK, BlockPos.containing(spot.add(0, .5, 0))) > 10, "It burns there: " + level.getBrightness(LightLayer.BLOCK, BlockPos.containing(spot.add(0, .5, 0))));
        });
    }

    /** A fuse is a light too. */
    @GameTest(template = "rewind_empty", batch = "shade.fuse", timeoutTicks = 100)
    public static void aFuseGoesOut(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6);
        Creeper creeper = hero.add(EntityType.CREEPER.create(h.getLevel()));
        creeper.moveTo(hero.p.position().add(0, 0, 5));
        creeper.goalSelector.removeAllGoals(g -> true); creeper.targetSelector.removeAllGoals(g -> true);
        hero.look(Casts.centre(creeper));
        hero.after(2, () -> { creeper.ignite(); tap(hero, LIGHTS); });
        hero.finish(60, () -> hero.ok(creeper.isAlive() && !creeper.isIgnited() && ShadeNodes.knows(hero.p, "dead_fuse"), "It never goes off, and they have found it out"));
    }

    // ---- Hand Shadows

    /** The jaws shut when they are drawn shutting, and a bite that was let grow is worse. */
    @GameTest(template = "rewind_empty", batch = "shade.jaws", timeoutTicks = 160)
    public static void theCrocodileGrows(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 5, true);
        hero.look(Casts.centre(foe));
        float[] quick = new float[1];
        hero.check(() -> tap(hero, SHAPES));
        hero.after(CROC_BITE - 1, () -> hero.ok(hurt(foe) == 0, "The jaws are still open"));
        hero.after(CROC_BITE + 3, () -> { quick[0] = hurt(foe); hero.ok(quick[0] > 7, "Bitten: " + quick[0]); });
        hero.after(40, () -> { hero.ready(); UMBRA.allHome(hero.p); foe.setHealth(foe.getMaxHealth()); hero.ok(hero.press(SHAPES) == AbilityUseResult.SUCCESS, "Again, held"); });
        hero.after(84, () -> hero.release(SHAPES));
        hero.finish(104, () -> hero.ok(hurt(foe) > quick[0] * 1.4, "Three times the size: " + hurt(foe)));
    }

    /** The Tortoise stops blows and shots from outside; the Stag tosses; the Heron is quick. */
    @GameTest(template = "rewind_empty", batch = "shade.shapes", timeoutTicks = 260)
    public static void theOtherShapes(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 5, true);
        Arrow[] shot = new Arrow[1];
        hero.p.setShiftKeyDown(true);
        hero.check(() -> tap(hero, SHAPES));
        hero.after(SHELL_SHUTS + 2, () -> {
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Nothing reaches them in the shell");
            shot[0] = hero.arrow(foe, new Vec3(5, 1, 0), new Vec3(-1.4, 0, 0));
        });
        hero.after(SHELL_SHUTS + 12, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && (shot[0].isRemoved() || shot[0].getDeltaMovement().x > -.4), "Nor a shot"));
        hero.after(SHELL_TICKS + 20, () -> {
            hero.p.setShiftKeyDown(false); hero.p.setSprinting(true);
            hero.ready(); UMBRA.allHome(hero.p);
            hero.look(Casts.centre(foe));
            tap(hero, SHAPES);
        });
        float[] was = new float[1];
        hero.after(SHELL_TICKS + 40, () -> { was[0] = hurt(foe); hero.ok(was[0] > 4, "Tossed by the Stag: " + was[0]); hero.p.setSprinting(false); });
        hero.after(SHELL_TICKS + 60, () -> { hero.ready(); UMBRA.allHome(hero.p); foe.setPos(hero.p.position().add(0, 0, 4)); foe.setDeltaMovement(Vec3.ZERO); Press.dodge(hero.p, foe); tap(hero, SHAPES); });
        hero.finish(SHELL_TICKS + 60 + HERON_IN + 4, () -> hero.ok(hurt(foe) > was[0] + 8, "The beak goes in once: " + (hurt(foe) - was[0])));
    }

    // ---- Turnabout

    /** Both keys: they change places. Left up too long it runs off, and nothing works until they have trodden on it. */
    @GameTest(template = "rewind_empty", batch = "shade.turnabout", timeoutTicks = 500)
    public static void theShadowRunsAndHasToBeCaught(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            hero.ok(!UMBRA.ready(hero.p), "Not yet");
            ready(hero);
            hero.press(HAND); hero.press(UNDER);
            hero.ok(Turnabout.on(hero.p), "They have changed places");
            hero.release(HAND); hero.release(UNDER);
            hero.ok(UMBRA.take(hero.p, hero.p.position()) == null && UMBRA.home(hero.p) == 4, "Its moves use no shadows");
        });
        hero.after(LISTENS + RUNS_BY + 6, () -> {
            hero.ok(!Turnabout.on(hero.p) && UMBRA.spent(hero.p), "It has run off");
            hero.ready();
            hero.ok(hero.press(HAND) != AbilityUseResult.SUCCESS, "Shadowless, nothing answers"); hero.release(HAND);
        });
        hero.after(LISTENS + RUNS_BY + 20, () -> {
            Runaway run = Casts.running(hero.p, Runaway.class);
            hero.ok(run != null, "It is out there");
            hero.ok(run.at().subtract(hero.p.position()).horizontalDistance() > TREAD, "And it ran: it isn't under their feet");
            hero.p.setPos(run.at());
        });
        hero.finish(LISTENS + RUNS_BY + 24, () -> {
            hero.ok(!UMBRA.spent(hero.p) && Casts.running(hero.p, Runaway.class) == null, "Trodden on, it is theirs again");
            hero.ready(); hero.look(hero.p.position().add(0, 1, 5));
        });
    }

    /** On open ground in broad day there is no dark to make for: it runs all the same, away from them. */
    @GameTest(template = "rewind_empty", batch = "shade.turnabout_day", timeoutTicks = 400)
    public static void itRunsByDayToo(GameTestHelper h) {
        hour(h, NOON);
        NewHero hero = hero(h, 12);
        hero.check(() -> { ready(hero); hero.press(HAND); hero.press(UNDER); hero.release(HAND); hero.release(UNDER); });
        hero.finish(LISTENS + RUNS_BY + 24, () -> {
            Runaway run = Casts.running(hero.p, Runaway.class);
            hero.ok(run != null, "It is still out there");
            hero.ok(run.at().subtract(hero.p.position()).horizontalDistance() > TREAD, "And has got away from their feet");
        });
    }

    /** Lain down again in time, nothing is lost; on good terms it never runs at all. */
    @GameTest(template = "rewind_empty", batch = "shade.terms", timeoutTicks = 500)
    public static void onGoodTermsItNeverRuns(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 12), friends = hero(h, 30, "on_good_terms");
        friends.p.setPos(friends.at(9, 2, 5));
        hero.check(() -> { for (NewHero one : new NewHero[]{hero, friends}) { ready(one); one.press(HAND); one.press(UNDER); one.release(HAND); one.release(UNDER); } });
        hero.after(60, () -> { hero.ready(); hero.press(HAND); hero.press(UNDER); hero.release(HAND); hero.release(UNDER);
            hero.ok(!Turnabout.on(hero.p) && !UMBRA.spent(hero.p), "Down again in time: nothing lost"); });
        hero.after(LISTENS + RUNS_BY + 40, () -> { hero.ok(Turnabout.on(friends.p), "In the dark it stays up as long as they like"); hour(h, NOON); });
        hero.finish(LISTENS + RUNS_BY + 40 + LISTENS + 20, () -> {
            boolean down = !Turnabout.on(friends.p), kept = !UMBRA.spent(friends.p);
            friends.clean();
            hero.ok(down && kept, "In the light it lies down, and never runs");
        });
    }

    // ---- The tree

    /** What each of these skills does to the foe it touches. */
    @GameTest(template = "rewind_empty", batch = "shade.knife", timeoutTicks = 200)
    public static void whatTheKnifeBranchDoes(GameTestHelper h) {
        hour(h, EVENING_LIGHT);
        NewHero hero = hero(h, 18, "turn_around", "weak_knees", "sleight_of_hand", "near_enough");
        Pillager foe = hero.foe(0, 5, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        hero.look(Casts.centre(foe));
        hero.check(() -> tap(hero, "shade_sleight_of_hand"));
        hero.after(24, () -> {
            hero.ok(foe.getMainHandItem().isEmpty(), "Its hand is empty");
            var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, foe.getBoundingBox().inflate(6));
            hero.ok(dropped.size() == 1 && dropped.getFirst().getItem().is(Items.CROSSBOW), "and the crossbow lies there");
            dropped.forEach(ItemEntity::discard);
            ShadeService.blow(hero.p, foe, 1, behind(foe.position(), foe.getYHeadRot(), 1));
        });
        hero.after(34, () -> { ShadeService.blow(hero.p, foe, 1, foe.position()); hero.ok(Captives.bound(foe), "A second blow puts it on its knees"); });
        float[] was = new float[1];
        Arrow[] arrow = new Arrow[1];
        hero.after(80, () -> {
            was[0] = hurt(foe);
            Shadows.Fall fall = Shadows.fall(foe);
            hero.ok(fall.length() > 2.5, "Fixture: its shadow is long: " + fall.length());
            Vec3 spot = fall.foot().lerp(fall.tip(), .8);
            arrow[0] = hero.arrow(hero.p, spot.add(0, 2, 0).subtract(hero.p.position()), new Vec3(0, -1.2, 0));
        });
        hero.finish(90, () -> hero.ok(hurt(foe) > was[0] + 1 && arrow[0].isRemoved(), "An arrow in its shadow has hit it: " + (hurt(foe) - was[0])));
    }

    /** A friend under a Shade's shadow: foes lose them, and the first blow never lands. */
    @GameTest(template = "rewind_empty", batch = "shade.shelter", timeoutTicks = 100)
    public static void theFirstBlowLandsOnTheShadow(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6, "under_my_shadow"), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(hero.at(3, 2, 6));
        hero.ally(friend);
        Pillager foe = hero.foe(-2, 7, true);
        hero.look(friend.p.position().add(0, 1, 0));
        hero.finish(3, () -> {
            tap(hero, "shade_under_my_shadow");
            foe.setTarget(friend.p);
            hero.ok(foe.getTarget() != friend.p, "Foes don't find them");
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 5);
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth(), "The first blow lands on the shadow");
            friend.p.invulnerableTime = 0;
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 5);
            boolean second = friend.p.getHealth() < friend.p.getMaxHealth();
            friend.clean();
            hero.ok(second, "The second doesn't");
        });
    }

    /** Follow Me Down: a friend goes under with them, and letting go of its own key brings both up, with no other key left down. */
    @GameTest(template = "rewind_empty", batch = "shade.together", timeoutTicks = 120)
    public static void theyGoDownAndComeUpTogether(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 30, "follow_me_down"), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(hero.at(3, 2, 4));
        hero.ally(friend);
        String down = "shade_follow_me_down";
        hero.check(() -> hero.ok(hero.press(down) == AbilityUseResult.SUCCESS, "It casts"));
        hero.after(20, () -> {
            hero.ok(Under.lying(hero.p) && Under.host(friend.p) == hero.p, "Held, they are both down there");
            hero.release(down);
        });
        hero.finish(20 + COME_UP + 5, () -> {
            boolean up = !Under.is(hero.p) && !Under.is(friend.p), beside = friend.p.distanceTo(hero.p) < 4, left = com.jayptucker.heroesevolved.newpower.Press.held(hero.p, UNDER);
            friend.clean();
            hero.ok(up && beside, "Let go, they both come up, side by side");
            hero.ok(!left, "Go Under's key was never down");
        });
    }

    /** Go On Ahead: the body stands where it was while the shadow goes where its client steers it; pressed again, they are there. */
    @GameTest(template = "rewind_empty", batch = "shade.ahead", timeoutTicks = 100)
    public static void theShadowGoesOnAheadAndTheyFollow(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 8, "go_on_ahead");
        String ahead = "shade_go_on_ahead";
        Vec3 stood = hero.p.position(), there = stood.add(2, 0, 3);
        hero.check(() -> tap(hero, ahead));
        hero.after(4, () -> {
            hero.ok(Scout.out(hero.p) && hero.p.position().distanceTo(stood) < .1, "It goes, they stay");
            Scout.crawl(hero.p, stood.add(30, 0, 0), net.minecraft.core.Direction.UP.get3DDataValue());
            Scout.crawl(hero.p, there, net.minecraft.core.Direction.UP.get3DDataValue());
        });
        hero.after(8, () -> { hero.ready(); tap(hero, ahead); });
        hero.finish(14, () -> hero.ok(!Scout.out(hero.p) && hero.p.position().distanceTo(there) < 1.2, "Pressed again they are where it was, and never thirty blocks off: " + hero.p.position().subtract(stood)));
    }

    // ---- The Supers

    private static void cast(NewHero hero, String mechanic) {
        hero.ok(com.jayptucker.heroesevolved.combat.Ultimates.cast(new com.jayptucker.heroesevolved.ability.AbilityUseContext(hero.p, NewPowers.SHADE, 5, false), mechanic), mechanic + " starts");
    }

    /** Falls First: nothing is hurt while the shadows fall; the bodies follow, and the lights are left as they were. */
    @GameTest(template = "rewind_empty", batch = "shade.falls_first", timeoutTicks = 160)
    public static void theirShadowsFallAndThenTheyDo(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 15);
        Pillager foe = hero.foe(0, 5, true);
        hero.look(Casts.centre(foe));
        hero.check(() -> cast(hero, "shade_falls_first"));
        hero.after(FALLS_SHADOWS + 2, () -> hero.ok(hurt(foe) == 0, "The shadow falls first, and nobody is hurt yet"));
        hero.finish(FALLS_BODIES + 24, () -> hero.ok(hurt(foe) >= 10 && !hero.p.isInvisible(), "Then the body does, and they can be seen again: " + hurt(foe)));
    }

    /** Cupped Hands: nothing reaches a friend inside, and what was caught is thrown back when they open. */
    @GameTest(template = "rewind_empty", batch = "shade.cupped", timeoutTicks = 300)
    public static void nothingGetsIntoCuppedHands(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 15), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(hero.at(5, 2, 4));
        hero.ally(friend);
        Pillager foe = hero.foe(0, 9, true);
        hero.check(() -> cast(hero, "shade_cupped_hands"));
        hero.after(HANDS_UP_AT + 6, () -> {
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 8);
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 8);
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth() && hero.p.getHealth() == hero.p.getMaxHealth(), "Inside, nobody is hurt");
            hero.ok(hurt(foe) == 0, "and nothing is thrown back yet");
        });
        hero.finish(HANDS_TICKS + 4, () -> {
            friend.clean();
            hero.ok(hurt(foe) >= 8, "Opened, they throw it back: " + hurt(foe));
        });
    }

    /** Good Night: friends are mended and rid of what ails them; foes sleep until something touches them, and only that one wakes. */
    @GameTest(template = "rewind_empty", batch = "shade.good_night", timeoutTicks = 200)
    public static void foesSleepUntilTheyAreTouched(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 15), friend = new NewHero(h, NewPowers.AURORA, 5, true);
        friend.p.setPos(hero.at(5, 2, 4));
        hero.ally(friend);
        friend.p.setHealth(6);
        friend.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 600));
        Pillager touched = hero.foe(-2, 6, false), left = hero.foe(2, 6, false);
        hero.check(() -> cast(hero, "shade_good_night"));
        hero.after(NIGHT_FALLS + 8, () -> {
            boolean mended = friend.p.getHealth() > 8 && !friend.p.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
            friend.clean();
            hero.ok(mended, "A friend wakes mended, with nothing wrong with them");
            hero.ok(com.jayptucker.heroesevolved.newpower.Captives.bound(touched) && com.jayptucker.heroesevolved.newpower.Captives.bound(left), "Both foes are asleep on their feet");
            touched.hurt(touched.damageSources().generic(), 1);
        });
        hero.finish(NIGHT_FALLS + 24, () -> hero.ok(!com.jayptucker.heroesevolved.newpower.Captives.bound(touched) && com.jayptucker.heroesevolved.newpower.Captives.bound(left), "Touched, that one wakes; the other sleeps on"));
    }

    /** Stand Still hides them in the dark until they move; Soft Step and Night Eyes ask nothing. */
    @GameTest(template = "rewind_empty", batch = "shade.still", timeoutTicks = 160)
    public static void stillInTheDarkNobodySeesThem(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6, "stand_still", "night_eyes");
        Pillager foe = hero.foe(0, 6, true);
        hero.after(60, () -> {
            hero.ok(ShadeNodes.still(hero.p), "Two seconds without a step");
            foe.setTarget(hero.p);
            hero.ok(foe.getTarget() == null, "Nothing can pick them out");
            hero.ok(hero.p.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION), "And they see in the dark");
            hero.p.setPos(hero.p.position().add(1, 0, 0));
        });
        hero.finish(66, () -> { foe.setTarget(hero.p); hero.ok(!ShadeNodes.still(hero.p) && foe.getTarget() == hero.p, "Until they take a step"); });
    }

    /** Do As I Do: what they land, it lands too. */
    @GameTest(template = "rewind_empty", batch = "shade.double", timeoutTicks = 100)
    public static void theirShadowStrikesWithThem(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 21, "do_as_i_do");
        Pillager foe = hero.foe(0, 4, true);
        hero.look(Casts.centre(foe));
        hero.check(() -> tap(hero, "shade_do_as_i_do"));
        hero.after(15, () -> { Casts.hurt(hero.p, foe, 6); hero.ok(Math.abs(hurt(foe) - 6) < .1, "Their own blow: " + hurt(foe)); });
        hero.finish(22, () -> hero.ok(Math.abs(hurt(foe) - 9) < .1, "and half of it again, once: " + hurt(foe)));
    }

    // ---- Signatures

    /** Low Sun: everyone's shadow runs in under the hand, and they after it, into a heap. */
    @GameTest(template = "rewind_empty", batch = "shade.lowsun", timeoutTicks = 200)
    public static void theSunGoesDownAndTheyAreDraggedIn(GameTestHelper h) {
        hour(h, NOON);
        NewHero hero = hero(h, 10, "low_sun");
        Pillager a = hero.foe(-4, 8, false), b = hero.foe(4, 8, false);
        for (Pillager foe : new Pillager[]{a, b}) { foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true); }
        hero.check(() -> tap(hero, "shade_low_sun"));
        hero.after(LOW_SUN_CLOSES - 2, () -> hero.ok(hurt(a) == 0 && hurt(b) == 0, "Three seconds of warning"));
        hero.finish(LOW_SUN_HEAP + 6, () -> {
            Vec3 heap = hero.p.position().add(0, 0, 2.4);
            hero.ok(a.position().distanceTo(heap) < 3.5 && b.position().distanceTo(heap) < 3.5, "In a heap in front of them: " + a.position().distanceTo(heap) + ", " + b.position().distanceTo(heap));
            hero.ok(hurt(a) > 10 && hurt(b) > 10, "and hurt: " + hurt(a) + ", " + hurt(b));
        });
    }

    /** Cut Loose: its own shadow fights it, and gives back what it does. */
    @GameTest(template = "rewind_empty", batch = "shade.loose", timeoutTicks = 260)
    public static void itsOwnShadowFightsIt(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 25, "cut_loose");
        Pillager foe = hero.foe(0, 5, true);
        hero.look(Casts.centre(foe));
        float[] was = new float[1];
        hero.check(() -> tap(hero, "shade_cut_loose"));
        hero.after(CUT_LOOSE_AT + 30, () -> {
            was[0] = hurt(foe);
            hero.ok(was[0] > 2, "It has struck: " + was[0]);
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 8);
            hero.p.setHealth(hero.p.getMaxHealth());
        });
        hero.finish(CUT_LOOSE_AT + 38, () -> hero.ok(hurt(foe) > was[0] + 6, "Blow for blow: " + (hurt(foe) - was[0])));
    }

    // ---- The style

    /** Three blows, and the third comes from behind them, toward the one who threw it. */
    @GameTest(template = "rewind_empty", batch = "shade.style", timeoutTicks = 200)
    public static void theThirdBlowComesFromBehind(GameTestHelper h) {
        hour(h, NIGHT_TIME);
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 2, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.look(Casts.centre(foe));
        float[] was = new float[1];
        double[] stood = new double[1];
        hero.check(() -> hero.ok(ShadowboxingStyle.STYLE.strike(hero.p) == 1, "A jab"));
        hero.after(12, () -> { hero.ok(hurt(foe) > .5, "landed: " + hurt(foe)); hero.ok(ShadowboxingStyle.STYLE.strike(hero.p) == 1, "A cross"); });
        hero.after(24, () -> { was[0] = hurt(foe); stood[0] = foe.getZ(); hero.ok(ShadowboxingStyle.STYLE.strike(hero.p) == 1, "The hand lifts"); });
        hero.finish(34, () -> hero.ok(hurt(foe) > was[0] + 1 && foe.getZ() < stood[0] + .02, "Their own shadow, from behind: " + (hurt(foe) - was[0]) + ", moved " + (foe.getZ() - stood[0])));
    }

    // ---- Other powers

    /** Sunlight burns their shadows away and their dusk with it; a flare hung by a Sunborn goes out in the hand; a seam lies low. */
    @GameTest(template = "rewind_empty", batch = "shade.others", timeoutTicks = 120)
    public static void whatOtherPowersDoToAShadow(GameTestHelper h) {
        hour(h, NOON);
        NewHero hero = hero(h, 12, true), sun = new NewHero(h, NewPowers.SUNBORN, 12, true), walker = new NewHero(h, NewPowers.WORLDWALKING, 12);
        ServerLevel level = h.getLevel();
        sun.p.setPos(sun.at(8, 2, 8)); walker.p.setPos(walker.at(2, 2, 9));
        hero.check(() -> Dusk.lay(hero.p, hero.p.position(), 4, 200));
        hero.after(18, () -> {
            Shadows.clear();
            hero.ok(UMBRA.home(hero.p) == 4 && Dusk.at(level, hero.p.position()) != null, "Fixture: four at home, in a dusk");
            ShadeNodes.flash(level, hero.p.position().add(2, 1, 0), 6, sun.p);
            hero.ok(UMBRA.home(hero.p) == 2, "Two are burnt away: " + UMBRA.home(hero.p));
        });
        hero.after(34, () -> hero.ok(Dusk.at(level, hero.p.position()) == null, "and the dusk lifts"));
        Pillager foe = hero.foe(3, 5, true);
        hero.check(() -> hero.ok(Shadows.fall(foe).length() < 1, "Noon"));
        Seams.open(walker.p, foe.position().add(-3, 1.4, 0), new Vec3(0, 1, 0), 2.4, 1, false, 0, 200);
        hero.finish(40, () -> {
            Shadows.clear();
            Shadows.Fall fall = Shadows.fall(foe);
            sun.clean(); walker.clean();
            hero.ok(fall.length() > 3 && fall.along().x > .5, "Through a seam the evening of the old land falls on them: " + fall.length() + " " + fall.along());
        });
    }

    /** The shared maths: where the creeping hand is, and when it arrives. */
    @GameTest(template = "rewind_empty", batch = "shade.maths")
    public static void theHandArrivesWhenItIsDrawnArriving(GameTestHelper h) {
        for (double far : new double[]{1, 6, 14, 32}) {
            h.assertTrue(crept(0, far) <= .01, "It starts at their feet");
            h.assertTrue(crept(touch(far), far) >= .999, far + " blocks in " + touch(far) + " ticks: " + crept(touch(far), far));
            for (int t = 1; t <= touch(far); t++) h.assertTrue(crept(t, far) >= crept(t - 1, far), "and never goes back");
        }
        h.assertTrue(handSize(1.5, true, false) > handSize(6, true, false), "Nearer the lamp, bigger on the ground");
        Vec3 back = behind(Vec3.ZERO, 0, 1);
        h.assertTrue(back.z < -.9, "Behind somebody facing south is north of them: " + back);
        h.succeed();
    }
}
