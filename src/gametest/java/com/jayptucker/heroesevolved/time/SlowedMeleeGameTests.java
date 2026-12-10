package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.speed.SpeedStyle;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A caught player jumps, strikes, dodges and swings at the field's one rate (December 2026, "if time is slowed (area
 * only) you can still jump normal speed and punch normal speed with power melee"): power melee waited on the world's
 * ticks. A joiner, like the field's holder, stays at full pace.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SlowedMeleeGameTests {
    /**
     * The field the tests slow time with: Between Seconds at Level 1, one tick in {@link #N} (Slow, the lightest speed,
     * since Trello #271; read from the table, not written out, so a retuned speed can't strand the tests again).
     */
    private static final int N = TimeGeometry.interval(0);

    private static ServerPlayer fighter(TimeJoinGameTests.Scene scene, ResourceLocation power, int x, int z) {
        return scene.player("melee-" + power.getPath(), x, z, PlayerAbilityData.empty().assignDormant(power).unlock(power));
    }

    private static double rate(ServerPlayer player) {
        PlayerTimeSlow.update(player);
        return PlayerTimeSlow.rate(player);
    }

    /** The arm's swing in ticks (vanilla's own, private). */
    private static int swing(LivingEntity entity) {
        try {
            var method = LivingEntity.class.getDeclaredMethod("getCurrentSwingDuration");
            method.setAccessible(true);
            return (int) method.invoke(entity);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** A standing jump with the key held the whole way, as a client holds it: its peak and ticks in the air. */
    private static double[] jump(ServerPlayer player) {
        double from = player.getY(), peak = 0;
        player.setOnGround(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.setJumping(true);
        int ticks = 0;
        for (; ticks < 400; ticks++) {
            player.aiStep();
            peak = Math.max(peak, player.getY() - from);
            if (ticks > 0 && player.onGround()) break;
        }
        player.setJumping(false);
        player.setPos(player.getX(), from, player.getZ());
        for (int i = 0; i < 4; i++) player.aiStep();
        return new double[] {peak, ticks + 1};
    }

    @GameTest(template = "rewind_empty", batch = "time.slowed_melee.jump")
    public static void aCaughtPlayersJumpIsSlowedInAnAreaAndServerWide(GameTestHelper h) {
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            var owner = scene.traveller(1, 1);
            var caught = scene.player("melee-jumper", 6, 1, PlayerAbilityData.empty());
            for (int i = 0; i < 4; i++) caught.aiStep();
            double[] free = jump(caught);
            for (boolean serverWide : new boolean[] {false, true}) {
                TimeFieldTestSupport.serverWide(serverWide);
                TimeSlowService.start(owner, 1);
                String where = serverWide ? "server-wide" : "in an area";
                h.assertTrue(Math.abs(rate(caught) - 1D / N) < 1e-9, "Caught " + where + " at 1/" + N);
                double[] slowed = jump(caught);
                h.assertTrue(Math.abs(slowed[0] - free[0]) < free[0] * .1, "Caught " + where + ", the jump rises as high: "
                        + slowed[0] + " against " + free[0]);
                h.assertTrue(slowed[1] > free[1] * (N - 2), "Caught " + where + ", the jump hangs " + N + " times as long: "
                        + slowed[1] + " ticks against " + free[1]);
                h.assertTrue(swing(caught) == swing(owner) * N, "Caught " + where + ", their arm swings " + N + " times as slowly");
                TimeSlowService.stop(owner);
                h.assertTrue(rate(caught) == 1 && swing(caught) == swing(owner), "When the field ends their time runs again");
            }
            h.succeed();
        }
    }

    /**
     * A firebender (Pyrokinesis's own engine) and a cryokinetic (the shared {@code ComboStyle}): free, the next strike is
     * ready after the gap; caught, only after {@link #N} times the gap; a caught dodge's dash lasts {@link #N} times as long.
     */
    @GameTest(template = "rewind_empty", batch = "time.slowed_melee.strikes", timeoutTicks = 200)
    public static void aCaughtFightersStrikesAndDodgesWaitOnTheFieldsRate(GameTestHelper h) {
        var scene = new TimeJoinGameTests.Scene(h);
        var owner = scene.traveller(1, 1);
        var freePyro = fighter(scene, ModAbilities.PYROKINESIS_ID, 1, 120);
        var pyro = fighter(scene, ModAbilities.PYROKINESIS_ID, 5, 1);
        var cryo = fighter(scene, ModAbilities.CRYOKINESIS_ID, 9, 1);
        Runnable close = () -> { for (var p : scene.players) FightingStyles.forget(p); scene.close(); };
        try {
            TimeSlowService.start(owner, 1);
            h.assertTrue(rate(freePyro) == 1, "One fighter stands far outside the field");
            h.assertTrue(rate(pyro) < 1 && rate(cryo) < 1, "The other two are caught in it");
            for (var p : new ServerPlayer[] {freePyro, pyro, cryo}) {
                h.assertTrue(FightingStyles.of(p).strike(p) == 1, p.getName().getString() + " throws a strike");
                h.assertTrue(FightingStyles.of(p).strike(p) == 0, p.getName().getString() + " can't throw the next at once");
            }
            h.assertTrue(FightingStyles.dodge(cryo, FightingStyles.Dodge.LEFT), "The caught cryokinetic dodges");
        } catch (RuntimeException e) { close.run(); throw e; }
        // The gap is five ticks: past it, the free fighter's next strike is ready, the caught ones' are not.
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(FightingStyles.of(freePyro).strike(freePyro) == 1, "Free, the next strike comes after the gap");
                h.assertTrue(FightingStyles.of(pyro).strike(pyro) == 0, "Caught, a firebender's next strike is not ready yet");
                h.assertTrue(FightingStyles.of(cryo).strike(cryo) == 0, "Caught, a style on the shared engine waits too");
                h.assertTrue(StyleMotion.dashing(cryo), "Caught, the dodge's dash is still going past its free length");
            } catch (RuntimeException e) { close.run(); throw e; }
        });
        // Seven gaps on: the caught strikes are ready, and the dash is over.
        h.runAfterDelay(5 * N + 4, () -> {
            try {
                h.assertTrue(FightingStyles.of(pyro).strike(pyro) == 1, "Caught, the firebender strikes again after " + N + " gaps");
                h.assertTrue(FightingStyles.of(cryo).strike(cryo) == 1, "And so does the cryokinetic");
            } finally { close.run(); }
            h.succeed();
        });
    }

    /** A speedster who joined the field with Perception strikes at full pace in it, as the field's holder does. */
    @GameTest(template = "rewind_empty", batch = "time.slowed_melee.joiner", timeoutTicks = 100)
    public static void aJoinerStrikesAtFullPaceInTheField(GameTestHelper h) {
        var scene = new TimeJoinGameTests.Scene(h);
        var owner = scene.traveller(1, 1);
        var runner = scene.speedster(5, 1);
        Runnable close = () -> { for (var p : scene.players) FightingStyles.forget(p); scene.close(); };
        try {
            TimeSlowService.start(owner, 1);
            h.assertTrue(rate(runner) < 1, "Standing in it, the speedster is caught");
            h.assertTrue(AbilityUseService.activateAssignedAction(runner, AbilitySlot.PRIMARY, false) == AbilityUseResult.SUCCESS
                    && TemporalSharing.joined(runner), "Perception joins the field");
            h.assertTrue(rate(runner) == 1 && rate(owner) == 1, "The joiner and the holder move at full pace");
            h.assertTrue(swing(runner) == swing(owner), "Their arms swing at the holder's pace");
            PlayerEnergyService.restore(runner, 999);
            h.assertTrue(FightingStyles.of(runner) == SpeedStyle.STYLE && SpeedStyle.STYLE.strike(runner) == 1, "The joiner strikes");
        } catch (RuntimeException e) { close.run(); throw e; }
        h.runAfterDelay(8, () -> {
            try {
                h.assertTrue(SpeedStyle.STYLE.strike(runner) == 1, "Joined, the next strike comes after the gap, as if free");
            } finally { close.run(); }
            h.succeed();
        });
    }
}
