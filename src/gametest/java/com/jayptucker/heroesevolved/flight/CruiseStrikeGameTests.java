package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

/**
 * December 2026, the user picked four ways for flying fast to fight ({@link CruiseStrikes}): the sound barrier's boom
 * throws foes aside, cruise rams what it flies through, a steep dive strikes the ground, and a tight turn low down leaves
 * wingtip vortices. Each touches only foes, never a villager or a cow.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CruiseStrikeGameTests {
    private CruiseStrikeGameTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "cruise-strikes")) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 40, 3))));
        p.setYRot(0); p.setXRot(0); p.setOnGround(false);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static <T extends Mob> T still(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setNoGravity(true); mob.setPersistenceRequired();
        mob.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void cleanup(ServerPlayer p, Entity... bodies) {
        CruiseStrikes.forget(p);
        SoundBarrier.forget(p);
        FlightService.forgetCruise(p);
        FlightDynamicsService.forget(p);
        for (Entity body : bodies) if (body != null) body.discard();
    }

    private static void floor(GameTestHelper h, BlockPos center, int half, boolean stone) {
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++)
            h.getLevel().setBlock(center.offset(x, 0, z), (stone ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
    }

    @GameTest(template = "rewind_empty", batch = "flight.cruise_shock")
    public static void theSoundBarriersBoomThrowsFoesAsideAndStaggersThem(GameTestHelper h) {
        ServerPlayer p = player(h);
        Vec3 at = p.position(), to = at.add(0, 0, 3);
        LivingEntity near = still(h, EntityType.PILLAGER, to.add(3, 0, 0));
        LivingEntity far = still(h, EntityType.PILLAGER, to.add(CruiseStrikes.SHOCK_RADIUS + 3, 0, 0));
        LivingEntity cow = still(h, EntityType.COW, to.add(-3, 0, 0));
        try {
            h.assertTrue(SoundBarrier.ready(p), "A fresh flyer's barrier is ready to break (the collar shows)");
            float health = near.getHealth();
            for (int i = 0; i < SoundBarrier.WINDOW; i++) SoundBarrier.check(p, at, to);
            h.assertTrue(SoundBarrier.booms(p) == 1, "The flyer broke the barrier: " + SoundBarrier.booms(p));
            Vec3 thrown = near.getDeltaMovement();
            h.assertTrue(thrown.x > .4 && thrown.y > .1, "A foe beside the path is thrown out from it and up: " + thrown);
            h.assertTrue(near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and staggered");
            h.assertTrue(near.getHealth() == health, "The boom hurts no one");
            h.assertTrue(far.getDeltaMovement().lengthSqr() < 1e-6 && !far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "A foe past its reach is left alone");
            h.assertTrue(cow.getDeltaMovement().lengthSqr() < 1e-6 && !cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "A cow is no foe: the boom leaves it where it stands");
            h.assertTrue(!SoundBarrier.ready(p), "Once it has boomed the barrier is spent (the collar goes)");
            h.succeed();
        } finally { cleanup(p, near, far, cow); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.cruise_ram")
    public static void cruiseRamsTheFoesItFliesThroughAndPaysInSpeed(GameTestHelper h) {
        ServerPlayer p = player(h);
        Vec3 at = p.position();
        double configured = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get();
        LivingEntity foe = still(h, EntityType.PILLAGER, at.add(1.2, 0, 0));
        LivingEntity slowFoe = still(h, EntityType.PILLAGER, at.add(1.2, 0, 6));
        LivingEntity cow = still(h, EntityType.COW, at.add(1.2, 0, 12));
        try {
            h.assertTrue(FlightSpeedControl.cruise(1, configured) < CruiseStrikes.RAM_MIN_SPEED
                            && FlightSpeedControl.cruise(2, configured) > CruiseStrikes.RAM_MIN_SPEED,
                    "The first cruise speed never rams; the second does");
            // Too slow: the first cruise speed passes through a foe and nothing happens.
            double slow = FlightSpeedControl.cruise(1, configured);
            Vec3 lane = at.add(0, 0, 6);
            for (int i = 0; i < CruiseStrikes.WINDOW; i++) CruiseStrikes.travel(p, lane, lane.add(slow, 0, 0), true);
            h.assertTrue(slowFoe.getHealth() == slowFoe.getMaxHealth(), "Slow cruise does not ram");
            CruiseStrikes.forget(p);
            // A steep dive saves its blow for the ground: a ram would take speed a tick before landing and move the strike.
            p.setDeltaMovement(1.5, -2.5, 0);
            for (int i = 0; i < CruiseStrikes.WINDOW; i++) CruiseStrikes.travel(p, lane, lane.add(2.5, 0, 0), true);
            h.assertTrue(slowFoe.getHealth() == slowFoe.getMaxHealth() && p.getDeltaMovement().y == -2.5,
                    "A steep dive passes through a foe without ramming it");
            CruiseStrikes.forget(p);

            double fast = 2.5;
            p.setDeltaMovement(fast, 0, 0);
            // A dash, a roll or a dive is not cruise: it has hits of its own.
            for (int i = 0; i < CruiseStrikes.WINDOW; i++) CruiseStrikes.travel(p, at, at.add(fast, 0, 0), false);
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Only cruise rams");
            CruiseStrikes.travel(p, at, at.add(fast, 0, 0), true);
            float dealt = foe.getMaxHealth() - foe.getHealth();
            h.assertTrue(Math.abs(dealt - CruiseStrikes.ramDamage(fast)) < .01,
                    "Flown through at speed, a foe takes the ram's damage: " + dealt + " of " + CruiseStrikes.ramDamage(fast));
            h.assertTrue(foe.getDeltaMovement().x > .5, "and is thrown on along the path: " + foe.getDeltaMovement());
            h.assertTrue(Math.abs(p.getDeltaMovement().x - fast * CruiseStrikes.RAM_KEEP) < .01,
                    "It costs the flyer their speed: " + p.getDeltaMovement());
            float after = foe.getHealth();
            CruiseStrikes.travel(p, at, at.add(fast, 0, 0), true);
            h.assertTrue(foe.getHealth() == after, "The same foe is not rammed again at once");
            Vec3 pasture = at.add(0, 0, 12);
            CruiseStrikes.travel(p, pasture, pasture.add(fast, 0, 0), true);
            h.assertTrue(cow.getHealth() == cow.getMaxHealth() && cow.getDeltaMovement().lengthSqr() < 1e-6,
                    "Flying through a pasture never bowls over the cows");
            h.succeed();
        } finally { cleanup(p, foe, slowFoe, cow); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.cruise_dive")
    public static void aSteepFastDiveStrikesTheGroundButNeverLikeMeteorDrop(GameTestHelper h) {
        h.assertTrue(CruiseStrikes.diveRadius(10, 1000) <= CruiseStrikes.DIVE_MAX_RADIUS
                        && CruiseStrikes.DIVE_MAX_RADIUS < DiveBombService.impactRadius(1, 0)
                        && CruiseStrikes.diveDamage(10, 1000) <= CruiseStrikes.DIVE_MAX_DAMAGE
                        && CruiseStrikes.DIVE_MAX_DAMAGE < DiveBombService.impactDamage(1, 0),
                "The hardest cruise dive is smaller and softer than the weakest Meteor Drop");
        ServerPlayer p = player(h);
        Vec3 start = p.position();
        BlockPos ground = BlockPos.containing(start).below(4);
        floor(h, ground, 9, true);
        double top = ground.getY() + 1;
        LivingEntity foe = still(h, EntityType.PILLAGER, new Vec3(start.x + 2, top, start.z));
        LivingEntity far = still(h, EntityType.PILLAGER, new Vec3(start.x + 7, top, start.z));
        LivingEntity cow = still(h, EntityType.COW, new Vec3(start.x - 2, top, start.z));
        try {
            p.setPos(start.x, top + 1.2, start.z);
            h.assertTrue(!CruiseStrikes.diveInto(p, new Vec3(3, -1, 0)), "A shallow descent is no dive");
            h.assertTrue(!CruiseStrikes.diveInto(p, new Vec3(0, -1.5, 0)), "A slow one strikes nothing");
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "and nothing is hurt");

            FlightDynamicsService.addMomentum(p, 40);
            double momentum = FlightDynamicsService.momentum(p);
            Vec3 dive = new Vec3(0, -3, .4);
            h.assertTrue(CruiseStrikes.diving(dive) && CruiseStrikes.diveInto(p, dive), "A steep fast dive into the ground strikes");
            h.assertTrue(Math.abs(p.getY() - top) < .05, "The flyer lands on the ground it struck: " + p.getY() + " for " + top);
            float dealt = foe.getMaxHealth() - foe.getHealth();
            h.assertTrue(Math.abs(dealt - CruiseStrikes.diveDamage(dive.length(), momentum)) < .01,
                    "A foe beside the landing takes the strike set by speed and Momentum: " + dealt);
            h.assertTrue(foe.getDeltaMovement().y > .3, "and is thrown up: " + foe.getDeltaMovement());
            h.assertTrue(CruiseStrikes.diveRadius(dive.length(), momentum) < 7 && far.getHealth() == far.getMaxHealth(),
                    "A foe past its reach is untouched");
            h.assertTrue(cow.getHealth() == cow.getMaxHealth(), "A cow is no foe");
            h.assertTrue(FlightDynamicsService.momentum(p) == 0, "The strike spends the Momentum it used");
            h.assertTrue(p.getDeltaMovement().lengthSqr() < 1e-6, "and stops the flyer");

            // A client moves itself a tick ahead: it can touch down before the server sees the ground coming.
            foe.setHealth(foe.getMaxHealth());
            foe.setDeltaMovement(Vec3.ZERO);
            foe.invulnerableTime = 0; // the first strike's hurt frames would swallow a softer second one
            p.setPos(start.add(0, 6, 0));
            h.assertTrue(!CruiseStrikes.diveInto(p, new Vec3(0, -3, 0)), "High in the air the dive has nothing to strike yet");
            p.setPos(start.x, top, start.z);
            h.assertTrue(CruiseStrikes.landed(p) && foe.getHealth() < foe.getMaxHealth(),
                    "Touching down just after a steep dive strikes where the flyer landed");
            h.assertTrue(!CruiseStrikes.landed(p), "once");
            h.succeed();
        } finally {
            cleanup(p, foe, far, cow);
            floor(h, ground, 9, false);
        }
    }

    @GameTest(template = "rewind_empty", batch = "flight.cruise_vortex", timeoutTicks = CruiseStrikes.WAKE_LIFE + 80)
    public static void aTightTurnLowDownLeavesVorticesThatDrawFoesIn(GameTestHelper h) {
        ServerPlayer p = player(h);
        Vec3 start = p.position();
        BlockPos ground = BlockPos.containing(start).below(4);
        floor(h, ground, 12, true);
        LivingEntity[] bodies = new LivingEntity[2];
        Runnable tidy = () -> { cleanup(p, bodies); floor(h, ground, 12, false); };
        try {
            // A straight line, however fast, leaves nothing behind.
            Vec3 at = start;
            for (int i = 0; i < 6; i++) { CruiseStrikes.travel(p, at, at.add(0, 0, 2), true); at = at.add(0, 0, 2); }
            h.assertTrue(CruiseStrikes.alive(p) == 0, "Flying straight leaves no vortex");
            // A step the client sends backwards (photographed right after a ram) is a jolt, not a turn; nor is a weave.
            for (int i = 0; i < 6; i++) {
                Vec3 step = new Vec3(i == 3 ? -1.6 : 1.6, 0, 0);
                CruiseStrikes.travel(p, at, at.add(step), true);
                at = at.add(step);
            }
            for (int i = 0; i < 6; i++) {
                Vec3 step = new Vec3(1.6, 0, i % 2 == 0 ? .6 : -.6);
                CruiseStrikes.travel(p, at, at.add(step), true);
                at = at.add(step);
            }
            h.assertTrue(CruiseStrikes.alive(p) == 0, "A jolt backwards or a weave leaves no vortex");
            CruiseStrikes.forget(p);
            // A tight turn at speed: 20 degrees a tick at 1.6 blocks a tick.
            at = start;
            double heading = 0;
            for (int i = 0; i < 6; i++) {
                Vec3 step = new Vec3(Math.sin(heading), 0, Math.cos(heading)).scale(1.6);
                CruiseStrikes.travel(p, at, at.add(step), true);
                at = at.add(step);
                heading += Math.toRadians(20);
            }
            List<Vec3> vortices = CruiseStrikes.vortices(p);
            h.assertTrue(vortices.size() == 1, "A tight turn leaves a vortex (one a moment): " + vortices.size());
            Vec3 vortex = vortices.get(0);
            h.assertTrue(Math.abs(vortex.y - (ground.getY() + 1)) < .01, "It stands on the ground under the turn: " + vortex);
            // The path is a polygon on a circle of radius 1.6 / (2 sin 10 degrees), centred off its first chord's middle.
            double radius = 1.6 / (2 * Math.sin(Math.toRadians(10)));
            Vec3 middle = start.add(radius * Math.cos(Math.toRadians(10)), 0, .8);
            double out = Math.hypot(vortex.x - middle.x, vortex.z - middle.z);
            h.assertTrue(out > radius + CruiseStrikes.WAKE_OUTSIDE * .6,
                    "on the outside of the turn: " + out + " from its middle, the path " + radius);
            Vec3 center = vortex;
            bodies[0] = still(h, EntityType.PILLAGER, center.add(3, 0, 0));
            bodies[1] = still(h, EntityType.COW, center.add(-3, 0, 0));
        } catch (RuntimeException | AssertionError e) { tidy.run(); throw e; }
        Vec3 center = CruiseStrikes.vortices(p).get(0);
        double[] pulled = {0};
        for (int d = 1; d <= CruiseStrikes.WAKE_FORM + 10; d++) {
            int delay = d;
            h.runAfterDelay(delay, () -> {
                try {
                    LivingEntity foe = bodies[0], cow = bodies[1];
                    Vec3 in = center.subtract(foe.position()).multiply(1, 0, 1).normalize();
                    if (delay <= CruiseStrikes.WAKE_FORM - 2)
                        h.assertTrue(foe.getDeltaMovement().lengthSqr() < 1e-6, "While it forms it draws no one in");
                    else pulled[0] = Math.max(pulled[0], foe.getDeltaMovement().multiply(1, 0, 1).dot(in));
                    h.assertTrue(cow.getDeltaMovement().lengthSqr() < 1e-6, "A cow is no foe: the vortex leaves it be");
                } catch (RuntimeException | AssertionError e) { tidy.run(); throw e; }
            });
        }
        h.runAfterDelay(CruiseStrikes.WAKE_FORM + 12, () -> {
            try {
                h.assertTrue(pulled[0] > .1, "Once formed it draws a foe in: " + pulled[0]);
            } catch (RuntimeException | AssertionError e) { tidy.run(); throw e; }
        });
        h.runAfterDelay(CruiseStrikes.WAKE_LIFE + 4, () -> {
            try {
                h.assertTrue(CruiseStrikes.alive(p) == 0, "A vortex dies down after three seconds");
                h.succeed();
            } finally { tidy.run(); }
        });
    }
}
