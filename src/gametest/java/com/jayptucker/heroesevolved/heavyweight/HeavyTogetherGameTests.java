package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** Wait for It ({@link WaitForIt}): Heavyweight down a Redshift's open road. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HeavyTogetherGameTests {
    private static final String WAKE = "redshift_wake";
    private static final int OPENS = Press.HOLD + 2;

    /** A runner at the end of an open road, and a Heavyweight with three stones on it. */
    private record Scene(NewHero runner, NewHero heavy) {}
    private static Scene scene(GameTestHelper h) {
        NewHero runner = new NewHero(h, NewPowers.REDSHIFT, 10), heavy = HeavyFixture.hero(h, 10, true);
        heavy.check(() -> {
            runner.ally(heavy);
            heavy.p.setPos(heavy.at(5, 2, 10.5));
            for (int i = 0; i < 3; i++) HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
            runner.ok(Load.lifted(heavy.p) == 3, "Fixture: three weights up: " + Load.lifted(heavy.p));
            RedshiftFixture.ran(runner, 9);
            runner.ok(runner.press(WAKE) == AbilityUseResult.SUCCESS, "Wake casts");
        });
        runner.after(OPENS, () -> runner.release(WAKE));
        return new Scene(runner, heavy);
    }

    /** As light as if their hands were empty all the way, and then every weight comes home by itself, harder each time. */
    @GameTest(template = "rewind_empty", batch = "together.weights", timeoutTicks = 260)
    public static void aHeavyweightsWeightCatchesUpOneSlabAtATime(GameTestHelper h) {
        Scene s = scene(h);
        Pillager foe = s.runner.foe(2, .5, true);
        int[] fewest = {99};
        float[] before = {0};
        h.onEachTick(() -> { if (!s.heavy.p.isRemoved()) fewest[0] = Math.min(fewest[0], WaitForIt.late(s.heavy.p) > 0 ? Load.weight(s.heavy.p) : 99); });
        s.heavy.after(OPENS + 24, () -> {
            s.heavy.ok(s.heavy.p.distanceTo(s.runner.p) < 4, "Carried to the end of it: " + s.heavy.p.distanceTo(s.runner.p));
            s.heavy.ok(WaitForIt.late(s.heavy.p) == 3 && Load.weight(s.heavy.p) <= 0, "None of it is here yet: " + WaitForIt.late(s.heavy.p) + " late, weighs " + Load.weight(s.heavy.p));
            s.heavy.ok(Load.light(s.heavy.p), "and they are as light as with empty hands");
            before[0] = hurt(foe);
        });
        s.heavy.after(120, () -> {
            s.heavy.ok(WaitForIt.late(s.heavy.p) == 0 && Load.weight(s.heavy.p) == 3, "All of it is home: " + Load.weight(s.heavy.p));
            s.heavy.ok(hurt(foe) - before[0] >= 6, "and it came down on whoever was near: " + (hurt(foe) - before[0]));
            s.runner.clean();
        });
        s.heavy.finish(124, () -> {});
    }

    /** Caught before it is home they go down, and what is left of it lands without them. */
    @GameTest(template = "rewind_empty", batch = "together.felled", timeoutTicks = 200)
    public static void aHeavyweightHitBeforeTheirWeightIsHomeGoesDown(GameTestHelper h) {
        Scene s = scene(h);
        Pillager foe = s.runner.foe(1, -1, true);
        s.heavy.after(OPENS + 26, () -> {
            s.heavy.ok(WaitForIt.late(s.heavy.p) > 0, "Some of it is still on the road");
            s.heavy.p.invulnerableTime = 0;
            s.heavy.p.hurt(s.heavy.p.damageSources().mobAttack(foe), 3);
            s.heavy.ok(s.heavy.p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Down they go, told " + s.heavy.told);
            s.runner.clean();
        });
        s.heavy.finish(OPENS + 30, () -> {});
    }
}
