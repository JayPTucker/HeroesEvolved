package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Space-Time's three actives of December 2026: Stopped Clock, Shortcut and Take It Back do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpaceTimeActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "time-actives")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.TIME_MANIPULATION_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer p, Entity... others) {
        StoppedClock.forget(p); Shortcut.forget(p);
        SpaceTimeService.forget(p); TimeStopService.stop(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "time.actives.clock")
    public static void stoppedClockTakesYouOutOfTimeAndGivesTheShotsBack(GameTestHelper h) {
        var p = player(h, "time_manipulation_stopped_clock");
        var archer = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 8));
        Arrow shot = null;
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(archer), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "In time, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());
            h.assertTrue(StoppedClock.start(p) && StoppedClock.outside(p), "Stopped Clock takes you out of time");
            h.assertTrue(!PowerRules.canActHeldInTime(p), "and you can't act outside it");
            float health = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(archer), 6);
            h.assertTrue(p.getHealth() == health, "Nothing hurts you outside time");
            SpaceTimeSkills.tick(h.getLevel().getServer());
            h.assertTrue(TimeStopService.isStopped(archer), "Whoever strikes the shell is stopped");
            // A shot that reaches the shell hangs in it.
            shot = new Arrow(EntityType.ARROW, h.getLevel());
            shot.setOwner(archer);
            shot.setPos(p.getBoundingBox().getCenter().add(0, 0, 1.5));
            shot.setDeltaMovement(0, 0, -1.5);
            h.getLevel().addFreshEntity(shot);
            StoppedClock.tick(h.getLevel().getServer());
            h.assertTrue(shot.getDeltaMovement().lengthSqr() < 1e-6, "A shot that reaches you hangs still: " + shot.getDeltaMovement());
            h.assertTrue(StoppedClock.resume(p) && !StoppedClock.outside(p), "A second press lets time catch up");
            h.assertTrue(shot.getOwner() == p, "The shot is yours now");
            h.assertTrue(shot.getDeltaMovement().z > 1, "and flies back the way it came: " + shot.getDeltaMovement());
            h.assertTrue(PowerRules.canActHeldInTime(p), "Back in time, you can act again");
            h.succeed();
        } finally { done(p, archer, shot); }
    }

    @GameTest(template = "rewind_empty", batch = "time.actives.shortcut")
    public static void shortcutStrikesThroughFoldedSpaceThreeTimesAndPullsTheFoeIn(GameTestHelper h) {
        var p = player(h, "time_manipulation_shortcut");
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 9));
        try {
            float full = foe.getHealth(), each = TimeGeometry.shortDamage(4);
            h.assertTrue(Shortcut.canUse(p) && Shortcut.start(p, 4), "Shortcut strikes the enemy you aim at, nine blocks off");
            h.assertTrue(Math.abs(full - foe.getHealth() - each) < .1F, "One strike: " + (full - foe.getHealth()));
            h.assertTrue(Shortcut.running(p), "and waits for the next press");
            h.assertTrue(Shortcut.next(p, 4) && Shortcut.next(p, 4), "Two more presses strike again");
            h.assertTrue(Math.abs(full - foe.getHealth() - 3 * each) < .1F, "Three strikes in all: " + (full - foe.getHealth()));
            h.assertTrue(foe.position().distanceTo(p.position()) < 2.6, "The last folds it to your feet: " + foe.position().distanceTo(p.position()));
            h.assertTrue(!Shortcut.running(p) && !Shortcut.next(p, 4), "Then the run is over, and the key casts anew");
            h.succeed();
        } finally { done(p, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "time.actives.take_back", timeoutTicks = 80)
    public static void takeItBackWindsAFoeBackAndItLosesItsPlace(GameTestHelper h) {
        var p = player(h, TakeItBack.NODE);
        TakeItBack.watchFor(p);
        Vec3 then = p.position().add(0, 0, 4);
        var foe = mob(h, EntityType.PILLAGER, then);
        foe.setHealth(10);
        h.runAfterDelay(12, () -> {
            try {
                // Since it was remembered: it walked away, healed and found some speed.
                Vec3 now = p.position().add(0, 0, 8);
                foe.teleportTo(now.x, now.y, now.z);
                foe.setHealth(20);
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
                h.assertTrue(TakeItBack.canUse(p) && TakeItBack.cast(p), "Take It Back reaches the foe you aim at");
                h.assertTrue(foe.position().distanceTo(then) < .3, "It stands where it stood: " + foe.position() + " vs " + then);
                h.assertTrue(Math.abs(foe.getHealth() - 10) < .01F, "The health it won back is lost again: " + foe.getHealth());
                h.assertTrue(!foe.hasEffect(MobEffects.MOVEMENT_SPEED), "The help it found since wears off");
                h.assertTrue(foe.hasEffect(MobEffects.WEAKNESS), "What harms it stays");
                h.assertTrue(TakeItBack.lost(foe), "It has lost its place");
                float health = p.getHealth();
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(foe), 4);
                h.assertTrue(p.getHealth() == health, "Its blows don't land while it is lost");
                h.succeed();
            } finally { done(p, foe); }
        });
    }
}
