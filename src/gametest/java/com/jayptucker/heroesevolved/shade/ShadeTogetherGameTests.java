package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.heavyweight.HeavyFixture;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.shade.Umbra.UMBRA;

/** Hold That Pose ({@link HoldThatPose}, with a Redshift) and Look Up ({@link LookUp}, with a Heavyweight), both as friends and as foes. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShadeTogetherGameTests {
    private static final String HAND = "shade_underhand", UNDER = "shade_go_under", STAY = "shade_stay_put", HURL = "heavyweight_hurl";
    private static final int NOON = 6000, EVENING_LIGHT = 11_500, NIGHT_TIME = 18_000;

    private static NewHero hero(GameTestHelper h, boolean real) { NewHero hero = new NewHero(h, NewPowers.SHADE, 20, real); UMBRA.fill(hero.p); return hero; }
    private static void tap(NewHero hero, String move) { AbilityUseResult did = hero.press(move); hero.ok(did == AbilityUseResult.SUCCESS, move + " casts: " + did + ", told " + hero.told); hero.release(move); }

    // ---- Hold That Pose

    /** By day each image's own shadow hits whoever is beside it. */
    @GameTest(template = "rewind_empty", batch = "together.pose_day", timeoutTicks = 120)
    public static void everyImagesShadowHitsWhoeverIsBesideIt(GameTestHelper h) { pose(h, NOON); }
    /** At night the images are the light, and it is the foes' own shadows. */
    @GameTest(template = "rewind_empty", batch = "together.pose_night", timeoutTicks = 120)
    public static void atNightTheirOwnShadowsHitThem(GameTestHelper h) { pose(h, NIGHT_TIME); }
    private static void pose(GameTestHelper h, int time) {
        ShadeFixture.hour(h, time);
        NewHero shade = hero(h, false), runner = new NewHero(h, NewPowers.REDSHIFT, 10);
        shade.p.setPos(shade.at(5, 2, 1));
        runner.p.setPos(shade.at(8, 2, 1));
        Pillager[] foes = new Pillager[2];
        shade.check(() -> {
            shade.ally(runner);
            RedshiftFixture.ran(runner, 10);
            for (int i = 0; i < 2; i++) foes[i] = shade.foe(4.6, 2.2 + 4 * i, true);
            shade.look(shade.at(8, 3, 5));
            tap(shade, HAND);
        });
        shade.after(60, runner::clean);
        shade.finish(64, () -> { for (Pillager foe : foes) shade.ok(hurt(foe) >= 4, "Both of them, one after the other: " + hurt(foes[0]) + ", " + hurt(foes[1])); });
    }

    /** As foes: under the ground at an enemy's image, Shade is led down their road to where they stopped; and when the light goes home there is no shadow left to lie in. */
    @GameTest(template = "rewind_empty", batch = "together.pose_foes", timeoutTicks = 160)
    public static void anEnemysImagesLeadToThem(GameTestHelper h) {
        ShadeFixture.hour(h, NIGHT_TIME);
        NewHero shade = hero(h, true), runner = new NewHero(h, NewPowers.REDSHIFT, 10);
        shade.p.setPos(shade.at(3, 2, 7));
        shade.check(() -> {
            shade.pvp();
            runner.p.setPos(shade.at(8, 2, 1));
            RedshiftFixture.ran(runner, 10);
            shade.look(shade.at(8, 3, 7));
            Shadows.Way way = HoldThatPose.leads(shade.p);
            shade.ok(way != null && way.end().distanceTo(runner.p.position()) < 1.5, "To the end of their road: " + (way == null ? "none" : way.end().subtract(runner.p.position())));
            shade.ok(HoldThatPose.runner(shade.p) == runner.p, "It is theirs");
            runner.clean();
        });
        shade.finish(4, () -> {});
    }

    // ---- Look Up

    /** Under a load it is dark at noon; Shade takes that, and the throw's shadow is there first, with whoever stands in it held for what follows. */
    @GameTest(template = "rewind_empty", batch = "together.look", timeoutTicks = 200)
    public static void theShadowOfAThrownThingGetsThereFirst(GameTestHelper h) {
        ShadeFixture.hour(h, NOON);
        NewHero shade = hero(h, false), heavy = HeavyFixture.hero(h, 10, true);
        shade.p.setPos(shade.at(3, 2, 2));
        heavy.p.setPos(shade.at(5, 2, 2));
        Pillager foe = shade.foe(2, 7, true);
        int[] at = {-1, -1};
        int[] t = {0};
        shade.check(() -> {
            shade.ally(heavy);
            HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
            Shadows.clear();
            shade.ok(Shadows.patch(h.getLevel(), heavy.p.position()) != null && !Shadows.lit(h.getLevel(), heavy.p.position()), "Dark under it, at noon");
            shade.look(heavy.p.position().add(0, 1.2, 0));
            tap(shade, STAY);
        });
        shade.after(20, () -> { shade.ok(Casts.running(shade.p, LookUp.class) != null, "Shade has its shadow"); heavy.look(Casts.centre(foe)); heavy.ready(); tap(heavy, HURL); });
        h.onEachTick(() -> { t[0]++; if (at[0] < 0 && Captives.bound(foe)) at[0] = t[0]; if (at[1] < 0 && hurt(foe) > 0) at[1] = t[0]; });
        shade.after(70, heavy::clean);
        shade.finish(74, () -> {
            shade.ok(at[0] > 0, "Held by its shadow");
            shade.ok(at[1] > at[0], "and then it lands: held at " + at[0] + ", hit at " + at[1]);
        });
    }

    /** As foes: a Heavyweight's own load is dark over their feet, and Stay Put has them by it. */
    @GameTest(template = "rewind_empty", batch = "together.look_foes", timeoutTicks = 100)
    public static void aFoesOwnLoadIsTheirShadow(GameTestHelper h) {
        ShadeFixture.hour(h, NOON);
        NewHero shade = hero(h, true), heavy = HeavyFixture.hero(h, 10, true);
        shade.p.setPos(shade.at(5, 2, 2));
        heavy.p.setPos(shade.at(5, 2, 7));
        shade.check(() -> {
            shade.pvp();
            HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
            Shadows.clear();
            shade.look(heavy.p.position().add(.9, 0, -.6));
            shade.ok(LookUp.under(shade.p) == heavy.p, "Looking at the dark under it is looking at them");
            tap(shade, STAY);
        });
        shade.after(24, heavy::clean);
        shade.finish(28, () -> {});
        shade.after(18, () -> shade.ok(Captives.bound(heavy.p), "Their own load's shadow has them"));
    }

    /** As foes: four weights on a Shade's shadow, and it can't go anywhere. */
    @GameTest(template = "rewind_empty", batch = "together.stood_on", timeoutTicks = 60)
    public static void whoeverIsHeavyEnoughStandsOnAShadow(GameTestHelper h) {
        ShadeFixture.hour(h, EVENING_LIGHT);
        NewHero shade = hero(h, true), heavy = HeavyFixture.hero(h, 20, true);
        shade.p.setPos(shade.at(3, 2, 5));
        shade.check(() -> {
            shade.pvp();
            Shadows.Fall fall = Shadows.fall(shade.p);
            heavy.p.setPos(fall.foot().lerp(fall.tip(), .6));
            heavy.p.setOnGround(true);
            shade.ok(!LookUp.pinned(shade.p), "Empty-handed they weigh nothing much");
            for (int i = 0; i < 4; i++) HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
            shade.ok(Load.weight(heavy.p) >= 4, "Fixture: four weights: " + Load.weight(heavy.p));
            Shadows.clear();
            shade.ok(LookUp.pinned(shade.p), "Four weights hold it down");
            shade.ok(shade.press(UNDER) != AbilityUseResult.SUCCESS && !Under.is(shade.p), "They can't go under");
            heavy.clean();
        });
        shade.finish(4, () -> {});
    }

    // ---- A friend's light throws the shadow

    /** At night, beside an Aurora: her glow is all the light there is, and the foe's shadow falls away from her. */
    @GameTest(template = "rewind_empty", batch = "together.glow", timeoutTicks = 60)
    public static void anAurorasGlowThrowsAShadow(GameTestHelper h) {
        lit(h, NewPowers.AURORA, "glow_in_the_dark", (friend, foe) -> friend.p.setPos(foe.position().add(3, 0, 0)));
    }
    /** At night, by a light a Sunborn has hung. */
    @GameTest(template = "rewind_empty", batch = "together.lamp", timeoutTicks = 100)
    public static void aHungLightThrowsAShadow(GameTestHelper h) {
        lit(h, NewPowers.SUNBORN, "long_shadows", (friend, foe) -> {
            com.jayptucker.heroesevolved.sunborn.Daylight.DAYLIGHT.fill(friend.p);
            friend.p.setPos(foe.position().add(4, 0, -4));
            friend.look(foe.position().add(4, .3, 0));
            friend.p.setShiftKeyDown(true);
            friend.ok(friend.press("sunborn_flash") == AbilityUseResult.SUCCESS, "Fixture: a flare, told " + friend.told);
            friend.release("sunborn_flash");
            friend.p.setShiftKeyDown(false);
        });
    }
    /** At noon, by a Worldwalker's seam: the evening of the old land comes through it. */
    @GameTest(template = "rewind_empty", batch = "together.evening", timeoutTicks = 100)
    public static void aSeamsEveningThrowsAShadow(GameTestHelper h) {
        lit(h, NewPowers.WORLDWALKING, "evening_light", (friend, foe) ->
                com.jayptucker.heroesevolved.worldwalking.Seams.open(friend.p, foe.position().add(3, 1.4, 0), new net.minecraft.world.phys.Vec3(0, 1, 0), 2.4, 1, false, 0, 200));
    }
    private static void lit(GameTestHelper h, net.minecraft.resources.ResourceLocation power, String id, java.util.function.BiConsumer<NewHero, Pillager> light) {
        ShadeFixture.hour(h, power.equals(NewPowers.WORLDWALKING) ? NOON : NIGHT_TIME);
        NewHero shade = hero(h, true), friend = new NewHero(h, power, 10, true);
        friend.p.setPos(shade.at(1, 2, 1));
        Pillager foe = shade.foe(0, 5, true);
        shade.check(() -> { shade.ally(friend); light.accept(friend, foe); });
        shade.finish(24, () -> {
            Shadows.clear();
            Shadows.Fall fall = Shadows.fall(foe);
            ShadeService.blow(shade.p, foe, 2, foe.position().add(0, 0, 1));
            boolean both = shade.knows(id) && friend.knows(id);
            String told = shade.knows(id) + ", " + friend.knows(id);
            friend.clean();
            shade.ok(fall.lies() && fall.light().lamp() != null && fall.along().x < -.5, "Their light throws it, away from them: " + fall.light() + " " + fall.along());
            shade.ok(both, "Both are told of " + id + ": " + told);
        });
    }

    /** A dusk drinks an enemy's sunlight, never a friend's. */
    @GameTest(template = "rewind_empty", batch = "together.dusk", timeoutTicks = 60)
    public static void aFriendsDuskLetsTheirLightThrough(GameTestHelper h) {
        ShadeFixture.hour(h, NOON);
        NewHero shade = hero(h, true), sun = new NewHero(h, NewPowers.SUNBORN, 10, true), other = new NewHero(h, NewPowers.SUNBORN, 10, true);
        Pillager foe = shade.foe(0, 5, true);
        shade.check(() -> { shade.pvp(); shade.ally(sun); Dusk.lay(shade.p, foe.position(), 4, 100); });
        shade.finish(24, () -> {
            double friend = Dusk.dims(sun.p, foe), enemy = Dusk.dims(other.p, foe);
            sun.clean(); other.clean();
            shade.ok(friend == 1 && enemy == .6, "All of a friend's, some of an enemy's: " + friend + ", " + enemy);
        });
    }
}
