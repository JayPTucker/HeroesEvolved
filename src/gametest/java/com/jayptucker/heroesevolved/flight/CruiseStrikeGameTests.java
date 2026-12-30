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
            double fast = 2.5;
            p.setDeltaMovement(fast, 0, 0);
            // A dash, a roll or a dive is not cruise: it has hits of its own.
            for (int i = 0; i < CruiseStrikes.WINDOW; i++) CruiseStrikes.travel(p, at, at.add(fast, 0, 0), false);
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Only cruise rams");
            Height.give(p, 10);
            double blow = Height.blow(p), before = Height.fallen(p);
            CruiseStrikes.travel(p, at, at.add(fast, 0, 0), true);
            float dealt = foe.getMaxHealth() - foe.getHealth();
            h.assertTrue(Math.abs(dealt - blow) < .01,
                    "Flown through at speed, a foe takes the whole fall: " + dealt + " of " + blow);
            h.assertTrue(foe.getDeltaMovement().x > .5, "and is thrown on along the path: " + foe.getDeltaMovement());
            h.assertTrue(Math.abs(Height.fallen(p) - before * .5) < .01,
                    "It costs the flyer half of what they'd fallen: " + Height.fallen(p) + " of " + before);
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

}
