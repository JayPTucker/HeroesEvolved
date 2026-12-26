package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.hydro.HydroMovesGameTests.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** Waterbending on the rule: out, round and home; and the dodges, which leave the water where they stood. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HydroCombatGameTests {
    @GameTest(template = "rewind_empty", batch = "hydro.style.combo", timeoutTicks = 60)
    public static void outRoundAndHomeThroughThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        float[] before = new float[1];
        hero.check(() -> {
            hero.look(Casts.centre(foe));
            hero.ok(FightingStyles.of(hero.p) == HydroCombat.STYLE, "A hydrokinetic fights as a waterbender");
            hero.ok(HydroCombat.strike(hero.p) == 1 && HydroCombat.strike(hero.p) == 0, "One lash, and a second straight away is too soon");
            near(hero, hurt(foe), blow(hero, 1.1), "The lash");
            hero.ok(water(hero).away() && water(hero).at.z > foe.getZ() + 1, "It lies behind them");
        });
        hero.after(HydroCombat.LASH_GAP + 1, () -> {
            hero.ok(HydroCombat.next(hero.p) == HydroCombat.Strike.BACKHAND && HydroCombat.strike(hero.p) == 1, "The backhand");
            before[0] = hurt(foe);
        });
        hero.after(2 * HydroCombat.LASH_GAP + 3, () -> hero.ok(HydroCombat.next(hero.p) == HydroCombat.Strike.DAGGERS && HydroCombat.strike(hero.p) == 1, "And home"));
        hero.finish(2 * HydroCombat.LASH_GAP + 16, () -> {
            near(hero, hurt(foe) - before[0], blow(hero, 2.4), "Through them");
            hero.ok(Waters.home(hero.p) && foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Freezing as it comes");
        });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.style.wheel", timeoutTicks = 40)
    public static void crouchedItGoesOnceRound(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        // Room behind them, inside the test.
        hero.p.setPos(hero.p.position().add(0, 0, 3.5));
        Pillager behind = hero.foe(0, -2.5, true), beside = hero.foe(2.5, 0, true);
        hero.check(() -> {
            hero.p.setPose(Pose.CROUCHING); sneak(hero, true);
            hero.ok(HydroCombat.next(hero.p) == HydroCombat.Strike.WHEEL && HydroCombat.strike(hero.p) == 1, "Water Wheel");
        });
        hero.finish(14, () -> { near(hero, hurt(behind), blow(hero, 2.4), "Behind"); near(hero, hurt(beside), blow(hero, 2.4), "Beside"); hero.ok(Waters.home(hero.p), "And back in"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.style.step", timeoutTicks = 60)
    public static void whoeverSwingsSwingsThroughIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 2.5, true);
        hero.check(() -> {
            hero.ok(HydroCombat.dodge(hero.p, Dodge.RIGHT) && StyleMotion.evading(hero.p), "A Flow Step");
            hero.ok(water(hero).away() && at(water(hero), hero.p.position(), 1), "The water stays where they stood");
            float health = hero.p.getHealth();
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
            hero.ok(hero.p.getHealth() == health && HydroCombat.isLoaded(hero.p), "The blow misses, and the next click is free");
        });
        hero.after(2, () -> {
            hero.p.setPos(hero.at(5, 2, 7));
            hero.look(Casts.centre(foe));
            double stamina = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p);
            hero.ok(HydroCombat.strike(hero.p) == 1 && !HydroCombat.isLoaded(hero.p), "It is spent");
            hero.ok(com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p) >= stamina, "And costs nothing");
        });
        hero.finish(16, () -> { near(hero, hurt(foe), blow(hero, 2.4), "It comes home through whoever swung"); hero.ok(Waters.home(hero.p), "It is home"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.style.vault")
    public static void aGeyserVaultThrowsThemBackAndTheFoeUp(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 1, true);
        hero.check(() -> {
            hero.ok(HydroCombat.dodge(hero.p, Dodge.BACK), "A Geyser Vault");
            hero.ok(hero.p.getDeltaMovement().z < 0 && hero.p.getDeltaMovement().y > .5, "Up and back, " + hero.p.getDeltaMovement());
            hero.ok(hurt(foe) > 0 && foe.getDeltaMovement().y > .5, "And the foe goes up, " + foe.getDeltaMovement());
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.style.tow", timeoutTicks = 60)
    public static void forwardItTakesThemToWhereItIs(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { lay(hero, 0, 8); hero.ok(HydroCombat.dodge(hero.p, Dodge.FORWARD), "The Tow"); });
        hero.after(3, () -> hero.ok(hero.p.getDeltaMovement().z > .5, "Away they go, " + hero.p.getDeltaMovement()));
        hero.finish(30, () -> hero.ok(Waters.home(hero.p), "And they have it back: " + water(hero).shape));
    }
}
