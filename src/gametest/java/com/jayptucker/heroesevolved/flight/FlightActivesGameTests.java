package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Flight's three actives of December 2026: Windbreak, Cutback and Wind Shear do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlightActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String node) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "flight-actives")) {
            // FakePlayer's connection ignores teleports; a pass still needs a real position change.
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 40, 3))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0); p.setYBodyRot(0); p.setOnGround(false);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.FLIGHT_ID.toString(),
                new SkillTreeData.Build(5, Set.of(node), Map.of(), 6)));
        return p;
    }

    /** A still foe at a point (no AI, no gravity, so it stays where the test puts it). */
    private static LivingEntity foe(GameTestHelper h, Vec3 at) {
        var foe = EntityType.PILLAGER.create(h.getLevel());
        foe.setNoAi(true); foe.setNoGravity(true); foe.setPersistenceRequired();
        foe.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(foe);
        return foe;
    }

    private static void done(ServerPlayer p, Entity... others) {
        FlightSkillService.forget(p);
        DiveBombService.forget(p);
        FlightService.stopForPowerRemoval(p);
        FlightService.forgetCruise(p);
        FlightDynamicsService.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "flight.actives.windbreak")
    public static void windbreakTurnsShotsBackAndThrowsOffABlowFromTheFront(GameTestHelper h) {
        ServerPlayer p = player(h, Windbreak.NODE);
        FlightService.toggleFlight(p);
        LivingEntity archer = foe(h, p.position().add(0, 0, 8));
        LivingEntity brute = foe(h, p.position().add(0, 0, 1.6));
        LivingEntity behind = foe(h, p.position().add(0, 0, -1.6));
        Arrow shot = new Arrow(EntityType.ARROW, h.getLevel()), own = new Arrow(EntityType.ARROW, h.getLevel());
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(brute), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Without the sheet, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());
            h.assertTrue(FlightSkillService.canUse(p, Windbreak.NODE) && FlightSkillService.activate(p, Windbreak.NODE, 5)
                    && Windbreak.raised(p), "Windbreak raises a sheet of wind");
            // A hostile shot coming in at the sheet, and one of your own going out through it.
            shot.setOwner(archer); shot.setPos(p.position().add(0, 1.3, 3.5)); shot.setDeltaMovement(0, 0, -1.5);
            h.getLevel().addFreshEntity(shot);
            own.setOwner(p); own.setPos(p.position().add(.5, 1.3, 2.5)); own.setDeltaMovement(0, 0, 1.5);
            h.getLevel().addFreshEntity(own);
            Windbreak.tick(h.getLevel().getServer());
            h.assertTrue(shot.getOwner() == p && shot.getDeltaMovement().z > 1, "A hostile shot is thrown back at the archer, yours now: "
                    + shot.getDeltaMovement());
            h.assertTrue(own.getDeltaMovement().equals(new Vec3(0, 0, 1.5)), "Your own shot passes through unchanged");
            h.assertTrue(FlightDynamicsService.momentum(p) == Windbreak.MOMENTUM, "The first thing turned banks Momentum while you fly: "
                    + FlightDynamicsService.momentum(p));
            float health = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(brute), 4);
            h.assertTrue(p.getHealth() == health, "A blow from in front is turned aside");
            h.assertTrue(brute.getDeltaMovement().z > .8 && brute.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "and its striker is thrown back and slowed: " + brute.getDeltaMovement());
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(behind), 2);
            h.assertTrue(p.getHealth() < health, "A blow from behind still lands: the sheet covers your front");
            for (int i = 0; i <= Windbreak.TICKS; i++) Windbreak.tick(h.getLevel().getServer());
            h.assertTrue(!Windbreak.raised(p), "The sheet falls after a second and a half");
            h.succeed();
        } finally { done(p, archer, brute, behind, shot, own); }
    }

    /** Flies a Cutback pass to its end, moving the fake player as a client moves a real one. */
    private static void fly(GameTestHelper h, ServerPlayer p) {
        for (int i = 0; i < 20 && Cutback.passing(p); i++) {
            Cutback.tick(h.getLevel().getServer());
            p.move(MoverType.SELF, p.getDeltaMovement());
        }
    }

    @GameTest(template = "rewind_empty", batch = "flight.actives.cutback")
    public static void cutbackPassesThroughTheFoeThreeTimesAndThrowsIt(GameTestHelper h) {
        ServerPlayer p = player(h, Cutback.NODE);
        LivingEntity target = foe(h, p.position().add(0, 0, 6));
        try {
            for (int dz = -16; dz <= 32; dz += 16) h.getLevel().getChunkAt(p.blockPosition().south(dz));
            float full = target.getHealth(), each = Cutback.damage(5);
            h.assertTrue(FlightSkillService.canUse(p, Cutback.NODE) && FlightSkillService.activate(p, Cutback.NODE, 5),
                    "Cutback darts at the enemy you aim at");
            h.assertTrue(FlightService.hasActiveSession(p), "On foot or hovering, the pass lifts you into flight");
            fly(h, p);
            h.assertTrue(Math.abs(full - target.getHealth() - each) < .1F, "One cut as you pass: " + (full - target.getHealth()));
            h.assertTrue(p.getZ() > target.getZ() + 3, "You come out beyond it: " + (p.getZ() - target.getZ()));
            h.assertTrue(p.getLookAngle().z < -.9, "turned to face it: " + p.getLookAngle());
            h.assertTrue(Cutback.running(p) && !Cutback.passing(p), "and the run waits for the next press");
            h.assertTrue(Cutback.press(p), "A second press cuts back through it");
            fly(h, p);
            h.assertTrue(Math.abs(full - target.getHealth() - 2 * each) < .1F, "Two cuts: " + (full - target.getHealth()));
            h.assertTrue(p.getZ() < target.getZ() - 3, "from the far side: " + (p.getZ() - target.getZ()));
            h.assertTrue(target.getDeltaMovement().y <= 0, "Only the last pass throws it");
            h.assertTrue(Cutback.press(p), "A third press");
            fly(h, p);
            h.assertTrue(Math.abs(full - target.getHealth() - 3 * each) < .1F, "Three cuts: " + (full - target.getHealth()));
            h.assertTrue(target.getDeltaMovement().y > .5, "The third pass throws it up and away: " + target.getDeltaMovement());
            h.assertTrue(!Cutback.running(p) && !Cutback.press(p), "Then the run is over, and the key casts anew");
            h.succeed();
        } finally { done(p, target); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.actives.wind_shear")
    public static void windShearCutsEveryFoeOnItsLineOnceAndAWallStopsIt(GameTestHelper h) {
        ServerPlayer p = player(h, WindShear.NODE);
        Vec3 at = p.position();
        LivingEntity near = foe(h, at.add(0, 0, 5)), aside = foe(h, at.add(.8, 0, 9));
        LivingEntity clear = foe(h, at.add(4.5, 0, 7)), walled = foe(h, at.add(0, 0, 14));
        BlockPos wall = BlockPos.containing(at.add(0, 0, 11));
        try {
            for (int x = -2; x <= 2; x++) for (int y = 0; y <= 3; y++) h.getLevel().setBlock(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState(), 3);
            float full = near.getHealth(), cut = WindShear.damage(5);
            h.assertTrue(FlightSkillService.canUse(p, WindShear.NODE) && FlightSkillService.activate(p, WindShear.NODE, 5)
                    && WindShear.flying(p), "Wind Shear is cast");
            for (int i = 0; i < WindShear.RELEASE - 1; i++) WindShear.tick(h.getLevel().getServer());
            h.assertTrue(near.getHealth() == full, "Nothing is cut while the hand sweeps and the line shows the way");
            for (int i = 0; i < 20; i++) WindShear.tick(h.getLevel().getServer());
            h.assertTrue(!WindShear.flying(p), "It spends itself at the wall");
            h.assertTrue(Math.abs(full - near.getHealth() - cut) < .01F && Math.abs(full - aside.getHealth() - cut) < .01F,
                    "Each enemy on its line is cut once: " + (full - near.getHealth()) + ", " + (full - aside.getHealth()));
            h.assertTrue(Math.abs(near.getDeltaMovement().x) > .5 && aside.getDeltaMovement().x > .5,
                    "and thrown aside (the one right of the line to the right): " + near.getDeltaMovement() + ", " + aside.getDeltaMovement());
            h.assertTrue(clear.getHealth() == full, "An enemy off its line is untouched");
            h.assertTrue(walled.getHealth() == full, "A wall stops it");
            h.succeed();
        } finally {
            for (int x = -2; x <= 2; x++) for (int y = 0; y <= 3; y++) h.getLevel().setBlock(wall.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 3);
            done(p, near, aside, clear, walled);
        }
    }
}
