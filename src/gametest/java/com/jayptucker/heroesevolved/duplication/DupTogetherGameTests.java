package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.aurora.AuroraGeometry;
import com.jayptucker.heroesevolved.aurora.Fields;
import com.jayptucker.heroesevolved.entropy.Place;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.heavyweight.HeavyFixture;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import com.jayptucker.heroesevolved.shade.ShadeFixture;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * What the other powers do with somebody who is several people ({@link Reactions}): each as friends, and that one who is
 * only one gets none of it. Hold My Place is with Worldwalking's own walks ({@code worldwalking/FootingGameTests}), and
 * Green Fingers with Overgrowth's plants ({@code overgrowth/OvergrowthTogetherGameTests}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DupTogetherGameTests {
    private static final int EVENING_LIGHT = 11_500;

    private static NewHero hero(GameTestHelper h) { return new NewHero(h, NewPowers.DUPLICATION, 30); }
    private static void tap(NewHero hero, String move) { hero.ready(); AbilityUseResult did = hero.press(move); hero.ok(did == AbilityUseResult.SUCCESS, move + " casts: " + did + ", told " + hero.told); hero.release(move); }
    private static void told(NewHero dup, NewHero other, ResourceLocation power, String id) {
        dup.ok(DupFixtures.knows(dup, NewPowers.DUPLICATION, id) && DupFixtures.knows(other, power, id), "Both are told of " + id);
    }

    /** A dome round one of them is round the one across the room as well, for as long as it is held. */
    @GameTest(template = "rewind_empty", batch = "together.one_each", timeoutTicks = 120)
    public static void aFieldRoundOneIsRoundAllOfThem(GameTestHelper h) {
        NewHero hero = hero(h), aurora = new NewHero(h, NewPowers.AURORA, 20, true);
        LivingEntity[] far = {null};
        hero.check(() -> {
            hero.ally(aurora);
            aurora.p.setPos(hero.p.position().add(1, 0, 0));
            far[0] = DupFixtures.posted(hero, hero.at(6, 2, 11));
            aurora.look(hero.at(1, 9, 1));
            aurora.ready();
            hero.ok(aurora.press("aurora_field") == AbilityUseResult.SUCCESS, "Fixture: a dome, told " + aurora.told);
        });
        hero.after(Press.HOLD + AuroraGeometry.DOME_RISE + 14, () -> {
            hero.ok(Fields.over(hero.p) == aurora.p && Fields.over(far[0]) == null, "Fixture: it stands over one of them only");
            hero.ok(Reactions.field(far[0], Fields::over) == aurora.p, "and it is round the other all the same");
            hero.ok((DuplicationService.flags(hero.p) & 1 << DuplicationService.SHIELDED) != 0, "and seen to be");
            told(hero, aurora, NewPowers.AURORA, "one_each");
            aurora.release("aurora_field");
        });
        hero.after(Press.HOLD + AuroraGeometry.DOME_RISE + 34, () -> { hero.ok(Reactions.field(far[0], Fields::over) == null && (DuplicationService.flags(hero.p) & 1 << DuplicationService.SHIELDED) == 0, "Let go, it has gone from both"); aurora.clean(); });
        hero.finish(Press.HOLD + AuroraGeometry.DOME_RISE + 36, () -> {});
    }

    /** Shot at one of them, light comes out of every hand, and each hand finds a foe the shot was never pointed at. */
    @GameTest(template = "rewind_empty", batch = "together.pass_it_on", timeoutTicks = 120)
    public static void lightIsPassedFromHandToHand(GameTestHelper h) {
        NewHero hero = hero(h), sun = new NewHero(h, NewPowers.SUNBORN, 10, true);
        Pillager[] foes = new Pillager[2];
        hero.check(() -> {
            hero.ally(sun);
            sun.p.setPos(hero.at(1, 2, 1));
            hero.p.setPos(hero.at(1, 2, 5));
            LivingEntity other = DupFixtures.posted(hero, hero.at(10, 2, 5));
            for (int i = 0; i < 2; i++) { foes[i] = hero.foe(0, 0, true); foes[i].setPos(hero.at(i == 0 ? 3 : 10, 2, 9)); }
            sun.look(Casts.centre(hero.p));
            hero.ok(Reactions.passes(sun.p, sun.p.getEyePosition(), Casts.centre(hero.p).add(0, 0, 1)) instanceof Reactions.Hands it && it.who() == hero.p && it.out().size() == 2, "Two of them to pass it on, " + other.position());
            tap(sun, "sunborn_sunshot");
        });
        hero.after(40, () -> {
            for (Pillager foe : foes) hero.ok(hurt(foe) > 0, "Each hand sends it to the nearest: " + hurt(foes[0]) + ", " + hurt(foes[1]) + ", passed " + DupFixtures.knows(sun, NewPowers.SUNBORN, "pass_it_on") + ", told " + sun.told);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and it hurts nobody on the way");
            told(hero, sun, NewPowers.SUNBORN, "pass_it_on");
            sun.clean();
        });
        hero.finish(42, () -> {});
    }

    /** One of them who stands on a friend's road runs late, and what is meant for it lands on its light. */
    @GameTest(template = "rewind_empty", batch = "together.fashionably", timeoutTicks = 120)
    public static void oneOnARoadIsLate(GameTestHelper h) {
        NewHero hero = hero(h), runner = new NewHero(h, NewPowers.REDSHIFT, 10, true);
        LivingEntity[] on = {null, null};
        Pillager foe = hero.foe(8, 9, true), other = hero.foe(9, 9, true);
        hero.check(() -> {
            hero.ally(runner);
            hero.p.setPos(hero.at(1, 2, 1));
            runner.p.setPos(hero.at(6, 2, 1));
            RedshiftFixture.ran(runner, 9);
            on[0] = DupFixtures.posted(hero, hero.at(6.5, 2, 6));
            on[1] = DupFixtures.posted(hero, hero.at(10, 2, 6));
        });
        hero.after(14, () -> {
            float had = hero.p.getHealth();
            on[0].invulnerableTime = 0;
            on[0].hurt(on[0].damageSources().mobAttack(foe), 4);
            hero.ok(hero.p.getHealth() == had, "It lands on the light: " + had + " to " + hero.p.getHealth());
            on[1].invulnerableTime = 0;
            // (By somebody else: whoever struck at the light has stumbled, and hits nobody for a moment.)
            on[1].hurt(on[1].damageSources().mobAttack(other), 4);
            hero.ok(hero.p.getHealth() < had, "The one off the road is struck: " + hero.p.getHealth());
            told(hero, runner, NewPowers.REDSHIFT, "fashionably_late");
            runner.clean();
        });
        hero.finish(16, () -> {});
    }

    /** Each of them beside a load is a place for one more weight, and only while they are beside it. */
    @GameTest(template = "rewind_empty", batch = "together.on_three", timeoutTicks = 120)
    public static void everyOneOfThemTakesAnEnd(GameTestHelper h) {
        NewHero hero = hero(h), heavy = HeavyFixture.hero(h, 10, true);
        LivingEntity[] one = {null};
        int[] alone = {0};
        hero.check(() -> {
            hero.ally(heavy);
            heavy.p.setPos(hero.at(6, 2, 6));
            hero.p.setPos(hero.at(1, 2, 1));
            alone[0] = Load.capacity(heavy.p);
            hero.ok(Load.room(heavy.p) == alone[0], "On their own: " + Load.room(heavy.p));
            one[0] = DupFixtures.posted(hero, hero.at(7.6, 2, 6));
            DupFixtures.posted(hero, hero.at(4.4, 2, 6));
            hero.ok(Load.room(heavy.p) == alone[0] + 2, "With two of a friend: " + Load.room(heavy.p));
            for (int i = 0; i <= alone[0]; i++) HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
        });
        hero.after(14, () -> {
            hero.ok(Load.lifted(heavy.p) == alone[0] + 1 && !HeavyFixture.down(heavy), "One more than they could, and still up: " + Load.lifted(heavy.p));
            told(hero, heavy, NewPowers.HEAVYWEIGHT, "on_three");
            one[0].setPos(hero.at(11, 2, 11));
            hero.ok(Load.room(heavy.p) == 0, "One lets go: " + Load.room(heavy.p));
            heavy.clean();
        });
        hero.finish(16, () -> {});
    }

    /** The shadow of one of them is as good a door as anybody's. */
    @GameTest(template = "rewind_empty", batch = "together.doors", timeoutTicks = 160)
    public static void aShadeComesUpOutOfAnyOfThem(GameTestHelper h) {
        ShadeFixture.hour(h, EVENING_LIGHT);
        NewHero hero = hero(h), shade = new NewHero(h, NewPowers.SHADE, 20, true);
        LivingEntity[] far = {null};
        hero.check(() -> {
            hero.ally(shade);
            ShadeFixture.rested(shade);
            hero.p.setPos(hero.at(1, 2, 11));
            far[0] = DupFixtures.posted(hero, hero.at(8, 2, 8));
            shade.p.setPos(hero.at(5, 2, 3));
            ShadeFixture.moved();
            hero.ok(Shadows.fall(far[0]).lies(), "Fixture: it has a shadow");
            shade.look(Casts.centre(far[0]));
            tap(shade, "shade_go_under");
        });
        hero.after(70, () -> {
            hero.ok(shade.p.position().distanceTo(far[0].position()) < 4, "Up beside it: " + shade.p.position().distanceTo(far[0].position()) + ", told " + shade.told);
            told(hero, shade, NewPowers.SHADE, "so_many_doors");
            shade.clean();
        });
        hero.finish(74, () -> {});
    }

    /** Rot on one of four is a quarter as quick as rot on somebody who is only one. */
    @GameTest(template = "rewind_empty", batch = "together.spread_thin", timeoutTicks = 200)
    public static void rotIsSharedOutBetweenThem(GameTestHelper h) {
        NewHero hero = hero(h), old = new NewHero(h, NewPowers.ENTROPY, 10, true);
        Pillager alone = hero.foe(9, 9, true);
        double[] done = new double[2];
        hero.check(() -> {
            hero.pvp();
            com.jayptucker.heroesevolved.entropy.EntropyFixtures.rested(old);
            old.p.setPos(hero.at(11, 2, 1));
            DupFixtures.out(hero, 3);
            hero.ok(Places.print(old.p, hero.p, Place.CHEST, Places.How.QUIET) && Places.print(old.p, alone, Place.CHEST, Places.How.QUIET), "Fixture: a hand on each");
        });
        hero.after(12, () -> {
            Places.Body b = Places.of(hero.p), a = Places.of(alone);
            hero.ok(a != null && b != null && a.state[Place.CHEST.ordinal()] == Places.GOING, "Fixture: both going");
            done[0] = b.done[Place.CHEST.ordinal()]; done[1] = a.done[Place.CHEST.ordinal()];
            hero.ok(done[0] > 0 && done[0] < done[1] * .5, "Thin on each of the four: " + done[0] + " against " + done[1]);
            told(hero, old, NewPowers.ENTROPY, "spread_thin");
            old.clean();
        });
        hero.finish(14, () -> {});
    }
}
