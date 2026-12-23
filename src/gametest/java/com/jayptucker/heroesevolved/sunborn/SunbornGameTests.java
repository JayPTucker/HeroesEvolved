package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Soaring;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;

/** What Sunborn's moves do, on the ticks they are drawn doing it: the shot, the beam, the flash, the column, the prism, the sun itself. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SunbornGameTests {
    private static final String SHOT = "sunborn_sunshot", GLASS = "sunborn_burning_glass", FLASH = "sunborn_flash", SPOT = "sunborn_sunspot", PRISM = "sunborn_prism";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return new NewHero(h, NewPowers.SUNBORN, level, nodes); }

    private static int trial(NewHero hero) { return hero.p.getData(ModDataAttachments.POWER_JOURNEY).trial("sunborn"); }

    /** A tap is a quick shot; held, the lens gathers a heavier one that costs the same light. */
    @GameTest(template = "rewind_empty", batch = "sunborn.shot", timeoutTicks = 120)
    public static void aHeldShotIsHeavier(GameTestHelper h) {
        NewHero tap = hero(h, 1), hold = hero(h, 1);
        tap.p.setPos(tap.at(2, 2, 2)); hold.p.setPos(hold.at(9, 2, 2));
        Pillager a = tap.foe(0, 7, true), b = hold.foe(0, 7, true);
        double light = Daylight.DAYLIGHT.of(tap.p);
        tap.check(() -> {
            tap.ok(tap.press(SHOT) == AbilityUseResult.SUCCESS, "Sunshot fires"); tap.release(SHOT);
            hold.press(SHOT);
            tap.ok(Daylight.DAYLIGHT.of(tap.p) < light, "It spends light");
        });
        tap.after(8, () -> tap.ok(hurt(a) >= 3.5 && hurt(a) < 6, "A quick shot: " + hurt(a)));
        hold.after(12, () -> hold.ok(hurt(b) == 0, "The heavy one is still gathering"));
        hold.after(HEAVY_FULL + 4, () -> hold.release(SHOT));
        hold.finish(HEAVY_FULL + 12, () -> { hold.ok(hurt(b) > hurt(a) * 1.7, "It lands far harder: " + hurt(b) + " against " + hurt(a)); tap.clean(); });
    }

    /** The first shot through a prism comes out as three, each at a foe; that is bent light, and it counts. */
    @GameTest(template = "rewind_empty", batch = "sunborn.prism", timeoutTicks = 100)
    public static void aPrismSplitsAShot(GameTestHelper h) {
        NewHero hero = hero(h, 10, "sunborn_bank_shot");
        Pillager ahead = hero.foe(0, 7, true), left = hero.foe(3, 7, true), right = hero.foe(-3, 7, true);
        hero.check(() -> { hero.ok(hero.press(PRISM) == AbilityUseResult.SUCCESS, "A prism hangs before them"); hero.release(PRISM); });
        hero.after(10, () -> { hero.press(SHOT); hero.release(SHOT); });
        hero.finish(24, () -> {
            hero.ok(hurt(ahead) > 0 && hurt(left) > 0 && hurt(right) > 0, "One shot, three struck: " + hurt(ahead) + ", " + hurt(left) + ", " + hurt(right));
            hero.ok(trial(hero) == 3, "Each counts toward the Evolved trial: " + trial(hero));
        });
    }

    /** Held, the beam burns whoever it lies on and weighs on the feet; let go, it is gone and so is the weight. */
    @GameTest(template = "rewind_empty", batch = "sunborn.beam", timeoutTicks = 120)
    public static void theHeldBeamBurnsAndWeighsOnTheFeet(GameTestHelper h) {
        NewHero hero = hero(h, 5), sky = hero(h, 30, "sunborn_burning_sky");
        hero.p.setPos(hero.at(2, 2, 2)); sky.p.setPos(sky.at(9, 2, 2));
        Pillager foe = hero.foe(0, 7, true);
        double walk = hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED), light = Daylight.DAYLIGHT.of(hero.p);
        hero.check(() -> { hero.ok(hero.press(GLASS) == AbilityUseResult.SUCCESS, "The lens forms"); sky.press(GLASS); });
        hero.after(20, () -> {
            hero.ok(hurt(foe) > 1, "It burns: " + hurt(foe));
            hero.ok(hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) < walk * .7, "They walk slower behind it");
            hero.ok(sky.p.getAttributeValue(Attributes.MOVEMENT_SPEED) > walk * .99, "but not with Burning Sky");
        });
        float[] early = new float[1];
        hero.after(40, () -> early[0] = hurt(foe));
        hero.after(60, () -> {
            hero.ok(hurt(foe) > early[0], "for as long as it is held");
            hero.ok(Daylight.DAYLIGHT.of(hero.p) < light - 8, "and it drinks light: " + light + " to " + Daylight.DAYLIGHT.of(hero.p));
            hero.release(GLASS); sky.release(GLASS);
        });
        hero.finish(64, () -> {
            hero.ok(Math.abs(hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) - walk) < 1e-6, "The weight is off");
            hero.ok(Casts.running(hero.p, BurningGlass.Held.class) == null, "The beam is closed");
            sky.clean();
        });
    }

    /** Held on sand, it fuses to glass. */
    @GameTest(template = "rewind_empty", batch = "sunborn.glassmaker", timeoutTicks = 100)
    public static void sandFusesToGlass(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        BlockPos sand = new BlockPos(5, 3, 6);
        h.setBlock(sand.below(), Blocks.STONE);
        h.setBlock(sand, Blocks.SAND);
        hero.check(() -> { hero.look(h.absoluteVec(Vec3.atCenterOf(sand))); hero.press(GLASS); });
        hero.finish(50, () -> { h.assertBlockPresent(Blocks.GLASS, sand); hero.release(GLASS); });
    }

    /** A flash blinds whoever faces it: a hunter loses its prey. */
    @GameTest(template = "rewind_empty", batch = "sunborn.flash")
    public static void aFlashBlindsAndLosesTheHunter(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, false), behind = hero.foe(0, -1.6, true);
        foe.setTarget(hero.p);
        hero.check(() -> { hero.press(FLASH); hero.release(FLASH); });
        hero.after(FLASH_AT - 2, () -> hero.ok(!Captives.is(foe, Captives.How.BLIND), "It hasn't gone off yet"));
        hero.finish(FLASH_AT + 4, () -> {
            hero.ok(hurt(foe) > 0 && Captives.is(foe, Captives.How.BLIND), "It blinds them");
            hero.ok(foe.getTarget() == null, "and they have lost whoever they hunted: " + foe.getTarget());
            hero.ok(!Captives.is(behind, Captives.How.BLIND), "Whoever is behind the flash still sees");
        });
    }

    /** The ring tightens first: step out of it and the column burns only the ground. */
    @GameTest(template = "rewind_empty", batch = "sunborn.spot", timeoutTicks = 100)
    public static void theColumnFallsWhereTheRingWas(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager stays = hero.foe(.6, 7, true), leaves = hero.foe(-.6, 7, true);
        hero.check(() -> { hero.look(hero.p.position().add(0, 0, 7)); hero.ok(hero.press(SPOT) == AbilityUseResult.SUCCESS, "The lens gathers"); hero.release(SPOT); });
        hero.after(FOCUS - 4, () -> { hero.ok(hurt(stays) == 0, "The ring only warns"); leaves.setPos(leaves.position().add(-3.5, 0, -4)); });
        hero.finish(FOCUS + 5, () -> hero.ok(hurt(stays) > 5 && hurt(leaves) == 0, "The one who moved is untouched: " + hurt(stays) + ", " + hurt(leaves)));
    }

    /** Only the sun fills them: full at noon under open sky, a trickle at night. */
    @GameTest(template = "rewind_empty", batch = "sunborn.daylight", timeoutTicks = 100, skyAccess = true)
    public static void theSunFillsThem(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        long was = h.getLevel().getDayTime();
        double cap = Daylight.DAYLIGHT.capacity(hero.p);
        double[] seen = new double[2];
        h.getLevel().setDayTime(18000); h.getLevel().updateSkyBrightness();
        Daylight.DAYLIGHT.spend(hero.p, cap);
        hero.after(30, () -> {
            seen[0] = Daylight.DAYLIGHT.of(hero.p);
            Daylight.DAYLIGHT.spend(hero.p, cap);
            h.getLevel().setDayTime(6000); h.getLevel().updateSkyBrightness();
        });
        h.runAfterDelay(61, () -> { seen[1] = Daylight.DAYLIGHT.of(hero.p); h.getLevel().setDayTime(was); });
        hero.finish(62, () -> {
            hero.ok(seen[0] > 0 && seen[0] < cap * .03, "At midnight only a trickle: " + seen[0] + " of " + cap);
            hero.ok(seen[1] > cap * .06, "At noon it pours in: " + seen[1] + " of " + cap);
        });
    }

    /** Sunshot and Flash together with the halo full: Zenith, free moves and wide beams, then Sunspent. */
    @GameTest(template = "rewind_empty", batch = "sunborn.zenith", timeoutTicks = 400)
    public static void zenithIsFreeThenBurnsThenLeavesThemSpent(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        var p = hero.p;
        hero.check(() -> {
            Daylight.DAYLIGHT.fill(p); Daylight.DAYLIGHT.glow(p, 1);
            hero.press(SHOT); hero.press(FLASH); hero.release(SHOT); hero.release(FLASH);
            hero.ok(Daylight.DAYLIGHT.surging(p) && Daylight.DAYLIGHT.width(p) == 2, "Zenith, and beams twice as wide");
            double light = Daylight.DAYLIGHT.of(p);
            Daylight.DAYLIGHT.pay(p, 30);
            hero.ok(Daylight.DAYLIGHT.of(p) == light, "Light costs nothing");
        });
        hero.after(Reserve.SAFE_TICKS - 5, () -> hero.ok(p.getHealth() == p.getMaxHealth(), "Eight seconds are free"));
        hero.after(Reserve.SAFE_TICKS + 45, () -> {
            hero.ok(p.getHealth() < p.getMaxHealth(), "Then it burns");
            hero.press(SHOT); hero.press(FLASH); hero.release(SHOT); hero.release(FLASH);
            hero.ok(Daylight.DAYLIGHT.spent(p) && p.hasEffect(MobEffects.DARKNESS), "Ended, they are Sunspent and dazzled");
            hero.ready();
            hero.ok(hero.press(GLASS) != AbilityUseResult.SUCCESS, "No light to give until it passes");
        });
        hero.finish(Reserve.SAFE_TICKS + 47, () -> {});
    }

    /** Sunflight flies like Flight: up off the ground, along the look, faster with the wheel; dry, it glides down. */
    @GameTest(template = "rewind_empty", batch = "sunborn.flight", timeoutTicks = 160, skyAccess = true)
    public static void sunflightFliesWhereTheyLookAndGuttersOutSoftly(GameTestHelper h) {
        NewHero low = hero(h, Soaring.SUNFLIGHT_LEVEL - 1);
        low.check(() -> low.ok(!Soaring.toggle(low.p), "Not before Level " + Soaring.SUNFLIGHT_LEVEL));
        low.clean();
        NewHero hero = hero(h, Soaring.SUNFLIGHT_LEVEL);
        var p = hero.p;
        // After dark: under an open sun flying costs nothing, and they would never run dry.
        long was = h.getLevel().getDayTime();
        h.getLevel().setDayTime(18000); h.getLevel().updateSkyBrightness();
        h.runAfterDelay(43, () -> h.getLevel().setDayTime(was));
        hero.check(() -> {
            hero.ok(Soaring.toggle(p) && Soaring.riding(p, Soaring.Kind.SUN), "They take off");
            hero.ok(p.getDeltaMovement().y > .3, "straight up: " + p.getDeltaMovement());
            p.setOnGround(false);
            p.setPos(p.position().add(0, 6, 0));
        });
        for (int t = 1; t < 40; t++) hero.after(t, () -> Soaring.input(p, 1, 0, false, false));
        double[] slow = new double[1];
        hero.after(24, () -> { slow[0] = p.getDeltaMovement().z; hero.ok(slow[0] > .15, "Forward carries them along the look: " + p.getDeltaMovement()); Soaring.changeSpeed(p, 1); });
        hero.after(38, () -> {
            hero.ok(p.getDeltaMovement().z > slow[0] * 1.15, "The wheel makes it faster: " + slow[0] + " to " + p.getDeltaMovement().z);
            hero.ok(Soaring.visual(p) != null, "Everyone else is told how they fly");
            Daylight.DAYLIGHT.spend(p, 1000);
            Daylight.DAYLIGHT.pool(p).amount = 0;
        });
        hero.finish(44, () -> hero.ok(Soaring.ride(p) == null && p.hasEffect(MobEffects.SLOW_FALLING), "Out of light, they glide down"));
    }

    /** Second Dawn drinks for as long as it is held, then gives it all back at once. */
    @GameTest(template = "rewind_empty", batch = "sunborn.second_dawn", timeoutTicks = 260)
    public static void secondDawnDrinksThenGivesItAllBack(GameTestHelper h) {
        NewHero hero = hero(h, 20, "sunborn_second_dawn");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> hero.ok(hero.press("sunborn_second_dawn") == AbilityUseResult.SUCCESS, "It drinks"));
        hero.after(70, () -> { hero.ok(hurt(foe) == 0, "Drinking hurts nobody"); hero.release("sunborn_second_dawn"); });
        hero.finish(130, () -> hero.ok(hurt(foe) > 10, "Then all of it at once: " + hurt(foe)));
    }

    /** Sunburst takes everyone near a small sun when it goes. */
    @GameTest(template = "rewind_empty", batch = "sunborn.sunburst", timeoutTicks = 260)
    public static void sunburstBurnsWhoeverIsNear(GameTestHelper h) {
        NewHero hero = hero(h, 25, "sunborn_sunburst");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { hero.ok(hero.press("sunborn_sunburst") == AbilityUseResult.SUCCESS, "A sun forms"); });
        hero.after(BURST_CLOSES + 20, () -> hero.release("sunborn_sunburst"));
        hero.finish(160, () -> hero.ok(hurt(foe) > 10, "It burns them: " + hurt(foe)));
    }

    /** The lamp's light is real while it hangs, and is taken away with it. */
    @GameTest(template = "rewind_empty", batch = "sunborn.lamp", timeoutTicks = 100)
    public static void aSunLampLightsTheRoomAndLeavesNothingBehind(GameTestHelper h) {
        NewHero hero = hero(h, 10, "sunborn_sun_lamp");
        hero.check(() -> hero.ok(hero.press("sunborn_sun_lamp") == AbilityUseResult.SUCCESS, "The lamp hangs"));
        hero.after(5, () -> hero.ok(lights(h) > 0, "Real light in the room"));
        hero.after(10, () -> Casts.forget(hero.p, null));
        hero.finish(60, () -> hero.ok(lights(h) == 0, "No light block is left behind: " + lights(h)));
    }
    private static int lights(GameTestHelper h) {
        int n = 0;
        for (BlockPos at : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-14, 0, -14)), h.absolutePos(new BlockPos(26, 9, 26)))) if (h.getLevel().getBlockState(at).is(Blocks.LIGHT)) n++;
        return n;
    }

    /** An Aurora's Field Lens and Curtain turn shots, and do nothing at all to light: only True Blue joins the two powers. */
    @GameTest(template = "rewind_empty", batch = "sunborn.lens", timeoutTicks = 140)
    public static void lightGoesStraightThroughAnAurorasLensAndCurtain(GameTestHelper h) {
        NewHero aurora = new NewHero(h, NewPowers.AURORA, 20, true, "aurora_field_lens", "aurora_curtain"), hero = new NewHero(h, NewPowers.SUNBORN, 10, true);
        aurora.p.setPos(aurora.at(5, 2, 2)); hero.p.setPos(hero.at(5, 2, 2));
        Pillager aside = aurora.foe(4, 6, true), ahead = aurora.foe(0, 8, true);
        aurora.ally(hero);
        aurora.check(() -> { aurora.ok(aurora.press("aurora_field_lens") == AbilityUseResult.SUCCESS, "The lens opens ahead"); aurora.look(Casts.centre(aside)); });
        hero.after(4, () -> { hero.press(SHOT); hero.release(SHOT); });
        hero.after(20, () -> {
            hero.ok(hurt(ahead) > 0 && hurt(aside) == 0, "The shot goes on straight through the lens: " + hurt(ahead) + " ahead, " + hurt(aside) + " where the Aurora looks");
            aurora.p.setYRot(0); aurora.p.setXRot(0);
            aurora.ready();
            aurora.ok(aurora.press("aurora_curtain") == AbilityUseResult.SUCCESS, "A curtain goes up: " + aurora.told); aurora.release("aurora_curtain");
        });
        float[] shot = new float[1];
        hero.after(40, () -> { shot[0] = hurt(ahead); hero.ready(); hero.press(SHOT); hero.release(SHOT); });
        hero.finish(56, () -> { try {
            hero.ok(hurt(ahead) - shot[0] > 0 && hurt(ahead) - shot[0] < shot[0] * 1.2, "and through the curtain, no harder: " + shot[0] + ", then " + (hurt(ahead) - shot[0]));
            hero.ok(hurt(aside) == 0, "Nobody else is struck by it");
        } finally { aurora.clean(); } });
    }
}
