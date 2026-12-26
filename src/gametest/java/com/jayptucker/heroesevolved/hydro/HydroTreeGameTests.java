package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.hydro.HydroMovesGameTests.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** What Hydrokinesis's tree changes about the five moves, and the skills it adds. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HydroTreeGameTests {
    /** A hero who has learned these skills, each by its own name in the tree. */
    private static NewHero knows(GameTestHelper h, String... nodes) { return knows(h, 12, false, nodes); }
    /** {@code real}: one the game can teleport. */
    private static NewHero knows(GameTestHelper h, int level, boolean real, String... nodes) {
        h.getLevel().setWeatherParameters(6000, 0, false, false);
        NewHero hero = new NewHero(h, ModAbilities.HYDROKINESIS_ID, level, real, nodes);
        hero.check(() -> { for (String n : nodes) hero.ok(SkillCatalog.nodes(ModAbilities.HYDROKINESIS_ID.getPath()).stream().anyMatch(s -> s.id().equals(n)), "The tree has " + n); });
        HydroFixtures.cow(hero.p);
        return hero;
    }
    private static void line(NewHero hero, double z) { lay(hero, 0, z); tap(hero, CALL); }

    // ---- The passives

    @GameTest(template = "rewind_empty", batch = "hydro.tree.gather", timeoutTicks = 80)
    public static void gatheringWayHitsEachHarderThanTheLast(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_gathering_way");
        Pillager first = hero.foe(0, 7, true), second = hero.foe(0, 3, true);
        hero.check(() -> line(hero, 9));
        hero.finish(34, () -> { near(hero, hurt(first), blow(hero, 5.5), "The first"); near(hero, hurt(second), blow(hero, 5.5 * 1.2), "The second"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.over", timeoutTicks = 80)
    public static void overshootGoesOnThroughThem(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_overshoot");
        Pillager behind = hero.foe(0, -3, true);
        hero.check(() -> line(hero, 7));
        hero.finish(34, () -> { hero.ok(hurt(behind) > 0, "And hits whoever is behind them"); hero.ok(water(hero).away() && water(hero).at.z < hero.p.getZ() - 1, "It lies on the other side: " + water(hero).shape); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.aboard", timeoutTicks = 80)
    public static void allAboardBringsThemAlong(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_all_aboard");
        Pillager foe = hero.foe(0, 7, false);
        hero.check(() -> line(hero, 8.5));
        hero.finish(36, () -> hero.ok(foe.distanceTo(hero.p) < 5, "Carried to their feet: " + foe.distanceTo(hero.p)));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.fork", timeoutTicks = 60)
    public static void aForkedWhipFindsTwoMore(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_fork");
        Pillager foe = hero.foe(0, 6, true), left = hero.foe(-3, 6, true), right = hero.foe(3, 6, true);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, WHIP); });
        hero.finish(14, () -> { near(hero, hurt(left), blow(hero, 3), "One"); near(hero, hurt(right), blow(hero, 3), "And the other"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.knot", timeoutTicks = 60)
    public static void aKnotTiesThemToThePlace(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_knot");
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, WHIP); });
        hero.after(8, () -> { hero.ok(Undertows.tied(foe), "Tied"); foe.setPos(foe.position().add(6, 0, 0)); });
        hero.finish(10, () -> hero.ok(foe.getDeltaMovement().x < -.1, "And hauled back when they go too far: " + foe.getDeltaMovement()));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.shots", timeoutTicks = 100)
    public static void returnCurrentSendsShotsHomePointFirst(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_return_current");
        Pillager archer = hero.foe(-3, 9, true), foe = hero.foe(0, 1.4, true);
        hero.check(() -> { sneak(hero, true); tap(hero, WAVE); sneak(hero, false); });
        hero.after(6, () -> { for (int i = 0; i < 2; i++) hero.arrow(archer, new Vec3(i - .5, 1.3, 8), new Vec3(0, 0, -1.5)); });
        hero.after(16, () -> { hero.ok(water(hero).shots == 2, "Two of them in it: " + water(hero).shots); tap(hero, CALL); });
        hero.finish(40, () -> near(hero, hurt(foe), blow(hero, 5.5 + 3), "They come home with it"));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.skin")
    public static void waterSkinTakesOneBlowInEightSeconds(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_2_2");
        hero.check(() -> {
            near(hero, HydroNodes.shelter(hero.p, hero.p, 10), 5, "Half of one");
            near(hero, HydroNodes.shelter(hero.p, hero.p, 10), 10, "And all of the next");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.two", timeoutTicks = 60)
    public static void endlessTideIsTwoOfThem(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_endless_tide");
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { hero.ok(Waters.of(hero.p).size() == 2, "Two bodies of it"); hero.look(Casts.centre(foe)); tap(hero, WHIP); });
        hero.finish(10, () -> hero.ok(Waters.away(hero.p) && Waters.home(hero.p), "One is out there while the other is at the waist"));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.heart", timeoutTicks = 100)
    public static void fiveOnTheWayHomeAndItStandsUpAgain(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_tsunami_heart");
        Pillager[] foes = new Pillager[5];
        for (int i = 0; i < 5; i++) foes[i] = hero.foe(i % 2 == 0 ? .5 : -.5, 2.5 + i * 1.1, true);
        hero.check(() -> line(hero, 8.5));
        boolean[] stood = new boolean[1];
        for (int t = 16; t < 50; t++) hero.after(t, () -> stood[0] |= water(hero).shape == Waters.Shape.WAVE);
        hero.finish(60, () -> hero.ok(stood[0] && hurt(foes[2]) > blow(hero, 5.5) * 1.5, "It goes back over them as a wave: " + hurt(foes[2])));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.plug", timeoutTicks = 150)
    public static void downThePlugholeAndUpWhereTheyLook(GameTestHelper h) {
        NewHero hero = knows(h, 12, false, "hydro_plughole");
        Pillager foe = hero.foe(1, 7, true);
        hero.check(() -> { lay(hero, 0, 7); hero.look(Casts.centre(foe)); tap(hero, WHIRL); });
        hero.after(30, () -> hero.look(hero.p.position().add(-3, 0, 2)));
        hero.finish(Whirls.TURNS + 6, () -> hero.ok(foe.position().subtract(hero.p.position().add(-3, 0, 2)).horizontalDistance() < 2.5, "Moved: " + foe.position().subtract(hero.p.position())));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.suckers", timeoutTicks = 60)
    public static void suckersDoNotLetGo(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_suckers", "hydro_ink");
        Pillager foe = hero.foe(2, 8, true);
        hero.check(() -> { lay(hero, 0, 8); hero.look(hero.p.position().add(5, 1, 0)); tap(hero, ARMS); });
        hero.finish(14, () -> hero.ok(foe.hasEffect(MobEffects.BLINDNESS) && foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN) != null && foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() >= 6, "Held fast, and blind in the ink"));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.live", timeoutTicks = 40)
    public static void aFriendsLightningRunsAllThroughIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager in = hero.foe(1, 6, true), out = hero.foe(6, 6, true);
        hero.check(() -> {
            lay(hero, 0, 6);
            Undertows.shocked(hero.p, water(hero).at, 10);
            hero.ok(hurt(in) > 2 && hurt(out) == 0, "Everyone it touches: " + hurt(in) + ", " + hurt(out));
        });
        hero.clean(); h.succeed();
    }

    // ---- The skills

    @GameTest(template = "rewind_empty", batch = "hydro.tree.geyser", timeoutTicks = 60)
    public static void aGeyserMarksItsSpotThenBursts(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_0_1");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { hero.look(Casts.centre(foe)); tap(hero, "hydro_0_1"); });
        hero.after(HydroGeometry.GEYSER_DELAY - 2, () -> hero.ok(hurt(foe) == 0, "Marked, and time to step off it"));
        hero.finish(HydroGeometry.GEYSER_DELAY + 3, () -> { near(hero, hurt(foe), blow(hero, 8), "Up it comes"); hero.ok(at(water(hero), foe.position(), 1.5), "And the water is there now"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.spout", timeoutTicks = 60)
    public static void aWaterSpoutLiftsThemAndDropsThem(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_water_spout");
        hero.check(() -> tap(hero, "hydro_water_spout"));
        hero.after(5, () -> { hero.ok(hero.p.getDeltaMovement().y > .1, "Up, " + hero.p.getDeltaMovement()); hero.ok(HydroNodes.drop(hero.p) && hero.p.getDeltaMovement().y < -1, "And down in a crash"); });
        hero.finish(8, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.places")
    public static void theyChangePlacesWithIt(GameTestHelper h) {
        NewHero hero = knows(h, 12, true, "hydro_change_places");
        hero.check(() -> {
            Vec3 here = hero.p.position(), there = here.add(0, 0, 7);
            lay(hero, 0, 7);
            tap(hero, "hydro_change_places");
            hero.ok(hero.p.position().distanceTo(there) < 1 && at(water(hero), here, 1), "They are there, and it is here: " + hero.p.position().subtract(here) + ", " + water(hero).shape + " " + water(hero).at.subtract(here) + ", " + hero.told);
            hero.ok(HydroNodes.shelter(hero.p, hero.p, 10) == 0 && HydroNodes.shelter(hero.p, hero.p, 10) == 10, "The next blow lands on the one made of water, once");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.heal", timeoutTicks = 100)
    public static void healingWaterGoesToAFriendAndMendsThem(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_2_1");
        LivingEntity wolf = NewPowerSweepGameTests.friend(hero, 0, 5);
        hero.check(() -> {
            wolf.setHealth(1);
            wolf.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400));
            hero.look(Casts.centre(wolf)); tap(hero, "hydro_2_1");
        });
        hero.finish(85, () -> hero.ok(wolf.getHealth() >= Math.min(wolf.getMaxHealth(), 1 + blow(hero, 7) * .9) && !wolf.hasEffect(MobEffects.WEAKNESS) && Waters.guarding(wolf) != null, "Mended and clean, with the water round them: " + wolf.getHealth()));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.rain", timeoutTicks = 60)
    public static void rainCallMakesAWhaleOfIt(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_rain_call");
        Pillager foe = hero.foe(0, 4, true);
        LivingEntity wolf = NewPowerSweepGameTests.friend(hero, 3, 3);
        hero.check(() -> { wolf.setHealth(2); tap(hero, "hydro_rain_call"); hero.ok(Waters.size(hero.p) == HydroGeometry.WHALE, "Under their own cloud, a small whale"); });
        hero.finish(45, () -> hero.ok(wolf.getHealth() > 3 && HydroService.soaked(foe), "Friends mend and foes are drenched: " + wolf.getHealth()));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.spirit")
    public static void spiritWaterTakesTheBlowThatWouldHaveKilledThem(GameTestHelper h) {
        NewHero hero = knows(h, "hydro_spirit_water");
        hero.check(() -> {
            HydroNodes.resetSpirit(hero.p);
            hero.ok(HydroNodes.spirit(hero.p, 1) == 1, "An ordinary blow is never touched");
            hero.ok(HydroNodes.spirit(hero.p, 1000) == 0 && hero.p.getHealth() == 8 && Waters.gone(hero.p), "Four hearts, and the water is spent");
            Waters.restore(hero.p);
            hero.ok(HydroNodes.spirit(hero.p, 1000) == 1000, "It can't happen again so soon");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.tree.leviathan", timeoutTicks = 100)
    public static void theLeviathanRisesWhereTheWaterIs(GameTestHelper h) {
        NewHero hero = knows(h, "hydrokinesis_leviathan");
        Pillager foe = hero.foe(1, 7, true);
        hero.check(() -> { lay(hero, 0, 7); hero.look(Casts.centre(foe)); tap(hero, "hydrokinesis_leviathan"); });
        hero.finish(60, () -> hero.ok(hurt(foe) > 0 && HydroService.soaked(foe), "And it bites: " + hurt(foe)));
    }
}
