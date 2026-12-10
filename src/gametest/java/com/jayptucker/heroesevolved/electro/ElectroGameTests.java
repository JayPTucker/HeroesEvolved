package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The rebuilt Electrokinesis kit: tap and hold, Charge, the delayed strike, the scar, the wind-up. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ElectroGameTests {
    private static ServerPlayer player(GameTestHelper h, int level) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "electro-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            // FakePlayers ignore connection teleports; move them directly.
            @Override public void teleportTo(double x, double y, double z) { absMoveTo(x, y, z); }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.ELECTROKINESIS_ID).unlock(ModAbilities.ELECTROKINESIS_ID));
        PlayerProgressionService.setLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    /** Orbs, strikes and scars find their owner through the player list, so tests that use them register the player. */
    @SuppressWarnings("unchecked")
    private static void register(ServerPlayer player) {
        PlayerList list = player.getServer().getPlayerList();
        try {
            Field players = PlayerList.class.getDeclaredField("players"); players.setAccessible(true);
            Field byId = PlayerList.class.getDeclaredField("playersByUUID"); byId.setAccessible(true);
            ((List<ServerPlayer>) players.get(list)).add(player);
            ((Map<UUID, ServerPlayer>) byId.get(list)).put(player.getUUID(), player);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @SuppressWarnings("unchecked")
    private static void unregister(ServerPlayer player, Entity... targets) {
        ElectroService.forget(player);
        PlayerList list = player.getServer().getPlayerList();
        try {
            Field players = PlayerList.class.getDeclaredField("players"); players.setAccessible(true);
            Field byId = PlayerList.class.getDeclaredField("playersByUUID"); byId.setAccessible(true);
            ((List<ServerPlayer>) players.get(list)).remove(player);
            ((Map<UUID, ServerPlayer>) byId.get(list)).remove(player.getUUID());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        for (Entity target : targets) target.discard();
    }

    private static LivingEntity target(GameTestHelper h, Vec3 at) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true); target.setPersistenceRequired();
        target.moveTo(at.x, at.y, at.z, 180, 0);
        h.getLevel().addFreshEntity(target);
        return target;
    }

    private static boolean hurt(LivingEntity target) {
        return target.getHealth() < target.getMaxHealth();
    }

    @GameTest(template = "rewind_empty", batch = "electro.hold", timeoutTicks = 80)
    public static void tapFiresABoltAndHoldingBecomesLiveCurrent(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        LivingEntity pillager = target(h, p.position().add(0, 0, 6));
        ElectroService.press(p, 3);
        ElectroService.release(p);
        h.assertTrue(ElectroService.boltInFlight(p) && !hurt(pillager), "A tap sends the leader out at once; the hit waits for the return stroke");
        h.runAfterDelay(ElectroGeometry.LEADER_TICKS + 1, () -> {
            h.assertTrue(hurt(pillager), "The bolt lands on LEADER_TICKS, as its return stroke is drawn");
            h.assertTrue(!ElectroService.boltInFlight(p), "A bolt with no hop left ends when it lands");
            pillager.setHealth(pillager.getMaxHealth());
            pillager.invulnerableTime = 0;
            ElectroService.press(p, 3);
        });
        h.runAfterDelay(30 + ElectroGeometry.LEADER_TICKS + 1, () -> {
            try {
                h.assertTrue(ElectroService.isHolding(p), "Holding the key keeps Live Current going");
                h.assertTrue(hurt(pillager), "Live Current hurts its target while it holds it");
                h.assertTrue(pillager.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Live Current locks the target's muscles");
                ElectroService.release(p);
                h.assertTrue(!ElectroService.isHolding(p), "Letting go ends the stream");
                h.succeed();
            } finally { ElectroService.forget(p); pillager.discard(); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.charge")
    public static void chargeBuildsAndOverchargeEmpowersTheNextPower(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        LivingEntity pillager = target(h, p.position().add(0, 0, 6));
        ElectroService.chainLightning(p, 4);
        h.runAfterDelay(ElectroGeometry.LEADER_TICKS + 1, () -> {
            try {
                h.assertTrue(ElectroService.charge(p) > 0, "Shocking a foe builds Charge, once the bolt lands");
                ElectroService.fillCharge(p);
                h.assertTrue(ElectroService.charge(p) == ElectroService.MAX_CHARGE, "Charge fills to its maximum");
                pillager.invulnerableTime = 0;
                ElectroService.chainLightning(p, 4);
                h.assertTrue(ElectroService.charge(p) < ElectroService.MAX_CHARGE, "An Overcharged bolt spends the full Charge on the release");
                // An Overcharged Thunderstrike calls three strikes.
                ElectroService.fillCharge(p);
                p.setXRot(40);
                h.assertTrue(ElectroService.thunderstrike(p, 4), "There is ground to strike");
                h.assertTrue(ElectroService.pendingStrikes(p) == 3, "Overcharged Thunderstrike strikes three times, got " + ElectroService.pendingStrikes(p));
                h.succeed();
            } finally { ElectroService.forget(p); pillager.discard(); }
        });
    }

    /** Trello #282: past halfway, any ability that is not Electrokinesis's own drinks the Charge and hits harder. */
    @GameTest(template = "rewind_empty", batch = "electro.boost")
    public static void chargePastHalfwayBoostsAnyOtherAbility(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        LivingEntity pillager = target(h, p.position().add(0, 0, 3));
        try {
            ElectroService.addCharge(p, 40);
            h.assertTrue(ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID) == 1 && ElectroService.charge(p) == 40,
                    "Under halfway, another power leaves the Charge alone");
            ElectroService.addCharge(p, 60);
            h.assertTrue(ChargeBoost.cast(p, ModAbilities.ELECTROKINESIS_ID) == 1 && ElectroService.charge(p) == 100,
                    "Electrokinesis's own moves spend Charge their own way");
            float boost = ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID);
            h.assertTrue(Math.abs(boost - 1.5F) < 1e-4 && ElectroService.charge(p) == 0,
                    "A full Charge goes into another power for +50%, got " + boost + " and " + ElectroService.charge(p));
            h.assertTrue(Math.abs(com.jayptucker.heroesevolved.amplify.Amplification.reach(p) - 1.5) < 1e-4,
                    "...and it reaches half again as far");
            h.assertTrue(Math.abs(ChargeBoost.multiplier(50) - 1.25F) < 1e-4, "Half a Charge is +25%");
            float before = pillager.getHealth();
            pillager.hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(before - pillager.getHealth() > 5.9F, "The boosted cast's hit lands half again as hard, took "
                    + (before - pillager.getHealth()));

            // AbilityUseService arms the boost before the press is priced and cast, so the cast's own reach and hits
            // carry it, and spends the Charge only when the cast goes off.
            ElectroService.addCharge(p, 100);
            h.assertTrue(Math.abs(ChargeBoost.arm(p, ModAbilities.PYROKINESIS_ID) - 1.5F) < 1e-4 && ElectroService.charge(p) == 100
                    && Math.abs(com.jayptucker.heroesevolved.amplify.Amplification.reach(p) - 1.5) < 1e-4,
                    "Armed, the press's own reach is already boosted and nothing is spent yet");
            ChargeBoost.disarm(p);
            h.assertTrue(ChargeBoost.boost(p) == 1 && ElectroService.charge(p) == 100, "A refused press spends nothing and boosts nothing");
            ChargeBoost.arm(p, ModAbilities.PYROKINESIS_ID);
            h.assertTrue(Math.abs(ChargeBoost.spend(p) - 1.5F) < 1e-4 && ElectroService.charge(p) == 0 && ChargeBoost.boost(p) > 1,
                    "The press that goes off drinks the Charge and keeps the boost for its delayed hits");
            ChargeBoost.arm(p, ModAbilities.ELECTROKINESIS_ID);
            h.assertTrue(ChargeBoost.boost(p) == 1, "The next press (here Electrokinesis's own) ends it: nothing after the cast rides free");
            ElectroService.addCharge(p, 100);
            ChargeBoost.cast(p, ModAbilities.PYROKINESIS_ID);
            com.jayptucker.heroesevolved.combat.FightingStyles.strikeInput(p, -1);
            h.assertTrue(ChargeBoost.boost(p) == 1, "and so does a fighting-style strike of the fighter's own");
            h.succeed();
        } finally { ElectroService.forget(p); pillager.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "electro.strike", timeoutTicks = 60)
    public static void thunderstrikeWarnsBeforeItLands(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        register(p);
        LivingEntity pillager = target(h, p.position().add(0, 0, 5));
        p.setXRot(18);
        h.assertTrue(ElectroService.thunderstrike(p, 3), "There is ground to strike");
        h.assertTrue(!hurt(pillager), "The strike is a warning first");
        h.runAfterDelay(24, () -> {
            try {
                h.assertTrue(hurt(pillager), "Lightning lands on the marked spot a moment later");
                h.succeed();
            } finally { unregister(p, pillager); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.ball", timeoutTicks = 40)
    public static void ballLightningBurstsEarlyOnShift(GameTestHelper h) {
        ServerPlayer p = player(h, 2);
        register(p);
        // Off to the side, so the orb neither touches it nor curves toward it before it bursts.
        LivingEntity pillager = target(h, p.position().add(2.3, 0, 1));
        ElectroService.ballLightning(p, 2);
        h.runAfterDelay(1, () -> {
            try {
                h.assertTrue(ElectroService.hasOrb(p), "The orb is in flight");
                h.assertTrue(ElectroService.detonate(p), "Shift + key bursts the orb");
                h.assertTrue(!ElectroService.hasOrb(p), "A burst orb is gone");
                h.assertTrue(hurt(pillager), "The burst shocks what is around it");
                h.succeed();
            } finally { unregister(p, pillager); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.orb_relay", timeoutTicks = 40)
    public static void chainLightningPrimesABallForAWiderBurst(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        register(p);
        LivingEntity atEdge = target(h, p.position().add(3.5, 0, 1));
        atEdge.setNoGravity(true);
        ElectroService.ballLightning(p, 3);
        ElectroService.chainLightning(p, 3);
        h.assertTrue(ElectroService.hasOrb(p) && !hurt(atEdge), "The orb warns before it bursts");
        // The priming bolt lands on LEADER_TICKS, and the orb bursts ORB_PRIME ticks after that.
        h.runAfterDelay(ElectroGeometry.LEADER_TICKS + ElectroGeometry.ORB_PRIME + 2, () -> {
            try {
                h.assertTrue(!ElectroService.hasOrb(p) && hurt(atEdge), "The primed burst reaches beyond a regular orb");
                h.succeed();
            } finally { unregister(p, atEdge); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.orb_cover")
    public static void ballLightningBurstRespectsSolidCover(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        LivingEntity exposed = target(h, p.position().add(-1.8, 0, 1));
        LivingEntity sheltered = target(h, p.position().add(2, 0, 1));
        try {
            for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(1, -1, -1), p.blockPosition().offset(1, 2, 2)))
                h.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            ElectroService.ballLightning(p, 3);
            ElectroService.detonate(p);
            h.assertTrue(hurt(exposed) && !hurt(sheltered), "An orb hits an exposed target and leaves cover intact");
            h.succeed();
        } finally { ElectroService.forget(p); exposed.discard(); sheltered.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "electro.ride", timeoutTicks = 40)
    public static void rideTheLightningLeavesALiveScar(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        register(p);
        Vec3 start = p.position();
        ElectroService.rideTheLightning(p, 4);
        Vec3 end = p.position();
        h.assertTrue(end.distanceTo(start) > 5, "The ride carries you down the line");
        // A foe that walks onto the path afterwards is shocked by the scar.
        LivingEntity pillager = target(h, start.lerp(end, 0.5));
        h.runAfterDelay(6, () -> {
            try {
                h.assertTrue(hurt(pillager), "The ground the ride crossed stays live");
                h.succeed();
            } finally { unregister(p, pillager); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.ride_down")
    public static void rideTheLightningWorksWhileLookingDown(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        // Most players look slightly down; the ride used to stop at its first step into the ground.
        p.setXRot(12);
        Vec3 start = p.position();
        try {
            ElectroService.rideTheLightning(p, 4);
            h.assertTrue(p.position().distanceTo(start) > 5, "The ride follows the ground instead of stopping, moved " + p.position().distanceTo(start));
            h.succeed();
        } finally { ElectroService.forget(p); }
    }

    /** The ride ran level from where you stood, so off a step or mid-jump it left you hanging in the air (Trello). */
    @GameTest(template = "rewind_empty", batch = "electro.ride_ground")
    public static void rideTheLightningStaysOnTheGround(GameTestHelper h) {
        var level = h.getLevel();
        // A ledge two blocks high (z 0 to 5), the floor below it, and a wall at z 10 to end the ride inside the plot.
        for (BlockPos pos : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(11, 1, 11))))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(11, 3, 5))))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 10)), h.absolutePos(new BlockPos(11, 5, 10))))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        ServerPlayer p = player(h, 4);
        // Mid-jump, half a block over the ledge.
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 4, 3))).add(0, .5, 0));
        double floor = h.absolutePos(new BlockPos(0, 2, 0)).getY();
        try {
            h.assertTrue(ElectroService.rideTheLightning(p, 4), "The ride runs off the ledge");
            Vec3 end = p.position();
            h.assertTrue(end.z > h.absolutePos(new BlockPos(3, 2, 8)).getZ(), "It carries on along the floor below, to " + end);
            h.assertTrue(Math.abs(end.y - floor) < .05, "It ends standing on the floor, not in the air: y " + end.y + ", floor " + floor);
            h.succeed();
        } finally { ElectroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "electro.ride_corridor")
    public static void rideOnlyShocksAlongTheTravelledCorridor(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        p.setYRot(-45);
        LivingEntity along = target(h, p.position().add(3, 0, 3));
        LivingEntity beside = target(h, p.position().add(1, 0, 5));
        try {
            h.assertTrue(ElectroService.rideTheLightning(p, 4), "The diagonal route is open");
            h.assertTrue(hurt(along) && !hurt(beside), "Only the target near the traveled line is shocked");
            h.succeed();
        } finally { ElectroService.forget(p); along.discard(); beside.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge", timeoutTicks = 80)
    public static void stormSurgeWindsUpThenReleases(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        LivingEntity pillager = target(h, p.position().add(0, 0, 5));
        ElectroService.startSurge(p, 5);
        h.assertTrue(ElectroService.isSurging(p) && !hurt(pillager), "Storm Surge gathers before it strikes");
        h.runAfterDelay(36, () -> {
            try {
                h.assertTrue(!ElectroService.isSurging(p), "The wind-up ends in a release");
                h.assertTrue(hurt(pillager), "The surge strikes everything around you");
                h.succeed();
            } finally { ElectroService.forget(p); pillager.discard(); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.surge_cancel", timeoutTicks = 80)
    public static void shiftCancelsStormSurge(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        LivingEntity pillager = target(h, p.position().add(0, 0, 5));
        ElectroService.startSurge(p, 5);
        h.assertTrue(ElectroService.cancelSurge(p) && !ElectroService.isSurging(p), "Shift + key cancels the wind-up");
        h.runAfterDelay(36, () -> {
            try {
                h.assertTrue(!hurt(pillager), "A cancelled surge never releases");
                h.succeed();
            } finally { ElectroService.forget(p); pillager.discard(); }
        });
    }

    /**
     * The field a charged body wears and the HUD's meter draw the server's Charge: every change in a tick goes out once,
     * on the next server tick, a refusal goes with it (the meter shakes), and losing the power tells the client to forget.
     */
    @GameTest(template = "rewind_empty", batch = "electro.charge")
    public static void chargeReachesItsClientsOnTheNextTickWithAnyRefusal(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        ElectroService.addCharge(p, 30);
        ElectroService.addCharge(p, 12);
        h.assertTrue(ElectroService.syncedCharge(p) == -1, "Nothing goes out until the server tick");
        h.assertTrue(ElectroService.CHARGED == ElectroGeometry.CHARGED && ElectroService.MAX_CHARGE == ElectroGeometry.MAX_CHARGE,
                "The server's thresholds are the ones the field and the meter read");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ElectroService.syncedCharge(p) == 42,
                        "Both gains went out as one Charge of 42, got " + ElectroService.syncedCharge(p)))
                .thenExecute(() -> {
                    ElectroService.refuseCharge(p);
                    ElectroService.addCharge(p, -2);
                    h.assertTrue(ElectroService.chargeRefusalPending(p), "A refusal waits for the next sync");
                })
                .thenWaitUntil(() -> h.assertTrue(!ElectroService.chargeRefusalPending(p) && ElectroService.syncedCharge(p) == 40,
                        "The refusal went out with the new Charge"))
                .thenExecute(() -> {
                    ElectroService.forget(p);
                    h.assertTrue(ElectroService.syncedCharge(p) == -1 && ElectroService.charge(p) == 0, "Forgetting the power drops the Charge");
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "electro.charge_command")
    public static void operatorsSetFillClearAndShakeTheCharge(GameTestHelper h) {
        ServerPlayer p = player(h, 4);
        var commands = h.getLevel().getServer().getCommands();
        var source = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        commands.performPrefixedCommand(source, "heroesevolved charge set 60");
        h.assertTrue(ElectroService.charge(p) == 60, "set puts the Charge where asked, got " + ElectroService.charge(p));
        commands.performPrefixedCommand(source, "heroesevolved charge fill");
        h.assertTrue(ElectroService.charge(p) == ElectroGeometry.MAX_CHARGE, "fill reaches Overcharged");
        commands.performPrefixedCommand(source, "heroesevolved charge refuse");
        h.assertTrue(ElectroService.chargeRefusalPending(p), "refuse shakes the meter with the next sync");
        commands.performPrefixedCommand(source, "heroesevolved charge clear");
        h.assertTrue(ElectroService.charge(p) == 0, "clear empties it");
        commands.performPrefixedCommand(p.createCommandSourceStack().withPermission(0).withSuppressedOutput(), "heroesevolved charge fill");
        h.assertTrue(ElectroService.charge(p) == 0, "a player without operator rights changes nothing");
        ElectroService.forget(p);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "electro.water")
    public static void waterTurnsYourChargeOnYou(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        BlockPos feet = p.blockPosition();
        try {
            ElectroService.addCharge(p, 60);
            h.getLevel().setBlock(feet, Blocks.WATER.defaultBlockState(), 3);
            p.baseTick();
            float health = p.getHealth();
            ElectroService.playerTick(p);
            h.assertTrue(ElectroService.charge(p) == 0, "Water drains all the Charge at once, and lightning absorption must not refill it");
            h.assertTrue(p.getHealth() < health, "And it goes through you");
            h.succeed();
        } finally {
            h.getLevel().setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
            ElectroService.forget(p);
        }
    }
}
