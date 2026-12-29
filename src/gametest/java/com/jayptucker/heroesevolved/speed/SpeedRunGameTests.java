package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Cyclone's tornado, the gust a sudden stop throws, and outrunning the last minute. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedRunGameTests {
    private static ServerPlayer runner(GameTestHelper h, int tier, boolean inWorld) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "speedrun-test")) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, tier);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        if (inWorld) { p.setInvulnerable(true); h.getLevel().addNewPlayer(p); }
        return p;
    }

    private static void done(ServerPlayer p, boolean inWorld) {
        SpeedService.forget(p);
        com.jayptucker.heroesevolved.time.TimeRewindService.forget(p);
        if (inWorld) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz) {
        return mob(h, type, p, dx, dz, false);
    }

    /** A mob with 100 health; without AI it stands still, but it also cannot be moved by being pushed. */
    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz, boolean ai) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(!ai); mob.setPersistenceRequired();
        mob.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "cryo_rework_arena", batch = "speedrun.tornado", timeoutTicks = 320)
    public static void heldCycloneRisesIntoATornadoAndLetsGoOnRelease(GameTestHelper h) {
        var p = runner(h, 4, false);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(16, 2, 16))));
        // The tornado stands where the runner started; the runner is out on its ring when it comes down.
        Vec3 eye = p.position();
        // A mob without AI is never moved by its velocity, so this one has its AI.
        var caught = mob(h, EntityType.VINDICATOR, p, 5, 0, true);
        double ground = caught.getY();
        h.assertTrue(SpeedKit.cyclone(p, 4, true), "The cyclone starts with the key held");
        h.assertTrue(!SpeedKit.tornado(p), "It is a ring at first");
        h.runAfterDelay(SpeedKit.TORNADO_HOLD + 2, () -> {
            h.assertTrue(SpeedKit.tornado(p), "Held long enough, the ring rises into a tornado");
            h.runAfterDelay(SpeedKit.TORNADO_ANCHOR - 22, () -> {
                try {
                    h.assertTrue(SpeedKit.cycloning(p), "A tornado outlasts the ring's three seconds while the key is held");
                    h.assertTrue(caught.getY() > ground + 3, "It carries what it caught up its funnel: " + (caught.getY() - ground));
                    h.assertTrue(caught.getHealth() < 100, "And hurts it");
                    h.assertTrue(PlayerEnergyService.getEnergy(p) < PlayerEnergyService.getMaximumEnergy(p), "Holding it costs stamina");
                    SpeedKit.releaseCyclone(p);
                    h.assertTrue(!SpeedKit.cycloning(p), "Letting go before it is anchored brings it down at once");
                    Vec3 out = caught.getDeltaMovement(), away = caught.position().subtract(eye).multiply(1, 0, 1).normalize();
                    h.assertTrue(out.dot(away) > 0.5, "And throws what it carried out of it: " + out);
                    h.succeed();
                } finally { caught.discard(); done(p, false); }
            });
        });
    }

    @GameTest(template = "cryo_rework_arena", batch = "speedrun.tornado.anchored", timeoutTicks = 520)
    public static void anAnchoredTornadoStandsAloneDrawsThingsInAndTakesTheirAir(GameTestHelper h) {
        var p = runner(h, 4, false);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(16, 2, 16))));
        PlayerEnergyService.setUnlimitedEnergy(p, true);
        Vec3 center = p.position();
        var near = mob(h, EntityType.VINDICATOR, p, 4, 0, true);
        // Well outside the funnel's reach (it holds what is within about seven blocks at the ground), inside its pull,
        // and inside the arena: a cow beyond the barrier walls is held back by them, not by the tornado.
        var far = mob(h, EntityType.COW, p, 7, 7, true);
        double farStart = far.position().subtract(center).horizontalDistance();
        h.assertTrue(SpeedKit.cyclone(p, 4, true), "The cyclone starts with the key held");
        h.runAfterDelay(SpeedKit.TORNADO_HOLD + SpeedKit.TORNADO_ANCHOR + 2, () -> {
            h.assertTrue(SpeedKit.tornado(p), "It rose");
            // The longer wind-up gives a cow time to wander; stage the pull's subject when that phase begins.
            far.setPos(center.add(7, 0, 7));
            far.setDeltaMovement(Vec3.ZERO);
            SpeedKit.releaseCyclone(p);
            h.assertTrue(SpeedKit.cycloning(p) && SpeedKit.standing(p), "Held three seconds after it rose, letting go leaves it standing on its own");
            h.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "And the runner is free to go");
            h.runAfterDelay(60, () -> {
                // The funnel also lifts its catch: measure inflow across the ground, independently of that lift.
                double farDistance = far.position().subtract(center).horizontalDistance();
                h.assertTrue(farDistance < farStart - 2, "It draws things in from far off: "
                        + farStart + " -> " + farDistance + ", height " + (far.getY() - center.y));
                h.assertTrue(near.getAirSupply() < near.getMaxAirSupply(), "What it carries cannot breathe: " + near.getAirSupply());
                h.runAfterDelay(120, () -> {
                    try {
                        h.assertTrue(SpeedKit.cycloning(p), "It stands far longer than the old ten seconds");
                        h.succeed();
                    } finally { near.discard(); far.discard(); done(p, false); }
                });
            });
        });
    }

    @GameTest(template = "cryo_rework_arena", batch = "speedrun.tap", timeoutTicks = 100)
    public static void aQuickPressIsOneLap(GameTestHelper h) {
        var p = runner(h, 4, false);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(16, 2, 16))));
        h.assertTrue(SpeedKit.cyclone(p, 4, true), "The cyclone starts");
        h.runAfterDelay(5, () -> {
            SpeedKit.releaseCyclone(p);
            h.assertTrue(SpeedKit.cycloning(p), "Letting go early doesn't cut the lap short");
            h.runAfterDelay(WakeGeometry.LAPS, () -> {
                try {
                    h.assertTrue(!SpeedKit.cycloning(p) && !SpeedKit.tornado(p), "Once round, and it's over");
                    h.succeed();
                } finally { done(p, false); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.ledge")
    public static void aRunnerStepsUpBlocksDropsStraightDownLedgesAndNeverTakesFallDamage(GameTestHelper h) {
        var p = runner(h, 1, false);
        try {
            SpeedService.toggle(p);
            SpeedService.tickRunner(p);
            h.assertTrue(p.getAttributeValue(Attributes.STEP_HEIGHT) >= 1.5, "Accelerate steps up a full block even between sprints: " + p.getAttributeValue(Attributes.STEP_HEIGHT));
            // Off an edge with the ground two blocks below: straight down onto it.
            double ground = p.getY();
            p.setPos(p.getX(), ground + 2, p.getZ());
            double drop = SpeedMovement.ledge(p);
            h.assertTrue(Math.abs(drop - 2) < .06, "A two-block drop goes straight down onto the lower ground: " + drop);
            p.setPos(p.getX(), ground + 6, p.getZ());
            h.assertTrue(SpeedMovement.ledge(p) == 0, "A real fall is left to fall");
            p.setPos(p.getX(), ground + .25, p.getZ());
            h.assertTrue(SpeedMovement.ledge(p) == 0, "A slab's lip is just walked");
            p.setPos(p.getX(), ground, p.getZ());
            var fall = new net.neoforged.neoforge.event.entity.living.LivingFallEvent(p, 40, 1);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(fall);
            h.assertTrue(fall.getDistance() == 0 && fall.getDamageMultiplier() == 0, "No fall hurts a speedster under Accelerate");
            SpeedService.toggle(p);
            h.assertTrue(p.getAttributeValue(Attributes.STEP_HEIGHT) < 1, "The step goes with Accelerate");
            h.succeed();
        } finally { done(p, false); }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.fire")
    public static void runningFlatOutPutsOutTheFlames(GameTestHelper h) {
        var p = runner(h, 2, false);
        try {
            p.setRemainingFireTicks(200);
            for (int i = 0; i < 20; i++) SpeedService.smotherForTest(p, .3);
            h.assertTrue(p.isOnFire(), "A jog does not put it out");
            for (int i = 0; i < 9; i++) SpeedService.smotherForTest(p, 1.2);
            h.assertTrue(p.isOnFire(), "It takes half a second of real running");
            SpeedService.smotherForTest(p, 1.2);
            h.assertFalse(p.isOnFire(), "Half a second flat out and the flames are out");
            h.succeed();
        } finally { done(p, false); }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.arms.push", timeoutTicks = 60)
    public static void windArmsBlowWhatIsAheadAwayAndNothingBehind(GameTestHelper h) {
        var p = runner(h, 4, true);
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        var ahead = mob(h, EntityType.PILLAGER, p, 0, 5);
        var behind = mob(h, EntityType.PILLAGER, p, 0, -5);
        ahead.setRemainingFireTicks(200);
        h.assertTrue(SpeedWindArms.start(p), "The arms start spinning");
        h.runAfterDelay(4, () -> {
            try {
                h.assertTrue(ahead.getDeltaMovement().z > .2, "What is ahead is blown away along the look: " + ahead.getDeltaMovement());
                h.assertTrue(Math.abs(behind.getDeltaMovement().z) < .1, "Nothing behind is touched: " + behind.getDeltaMovement());
                h.assertTrue(ahead.getHealth() == 100, "The wind does no harm");
                h.assertFalse(ahead.isOnFire(), "And it blows out flames");
                h.assertTrue(SpeedWindArms.stop(p), "Letting go stops the arms");
                h.assertFalse(SpeedWindArms.active(p), "They are stopped");
                h.succeed();
            } finally { ahead.discard(); behind.discard(); done(p, true); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.arms.deflect", timeoutTicks = 60)
    public static void windArmsTurnShotsAndBulletsBack(GameTestHelper h) {
        var p = runner(h, 4, true);
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        var shooter = mob(h, EntityType.PILLAGER, p, 0, 7);
        try {
            h.assertTrue(SpeedWindArms.start(p), "The arms start spinning");
            var level = h.getLevel();
            Vec3 eye = p.getEyePosition();

            var own = EntityType.ARROW.create(level);
            own.setOwner(p);
            h.assertFalse(SpeedWindArms.catchShot(level, own, eye.add(0, 0, 6), eye.add(0, 0, 4.5)), "Your own shot passes");

            var arrow = EntityType.ARROW.create(level);
            arrow.setOwner(shooter);
            arrow.setPos(eye.add(0, 0, 6));
            arrow.setDeltaMovement(0, 0, -1.5);
            h.assertFalse(SpeedWindArms.catchShot(level, arrow, eye.add(5, 0, 2), eye.add(5, 0, .5)), "A shot wide of the funnels passes");
            h.assertFalse(SpeedWindArms.catchShot(level, arrow, eye.add(0, 0, -6), eye.add(0, 0, -4.5)), "A shot from behind meets your back first");
            h.assertTrue(SpeedWindArms.catchShot(level, arrow, eye.add(0, 0, 6), eye.add(0, 0, 4.5)), "An arrow flying at you is caught");
            h.assertTrue(arrow.getDeltaMovement().z > 1.4 && arrow.getOwner() == p, "It is blown back the way it came, and is yours: " + arrow.getDeltaMovement());
            h.assertFalse(SpeedWindArms.catchShot(level, arrow, eye.add(0, 0, 6), eye.add(0, 0, 7.5)), "A shot is turned once");

            var fireball = EntityType.FIREBALL.create(level);
            fireball.setOwner(shooter);
            fireball.setDeltaMovement(0, 0, -.6);
            h.assertTrue(SpeedWindArms.catchShot(level, fireball, eye.add(0, 0, 8), eye.add(0, 0, 7.4)) && fireball.getDeltaMovement().z > 1,
                    "A fireball is turned back at whoever threw it: " + fireball.getDeltaMovement());

            for (float explosive : new float[] {0, 3}) {
                Entity bullet = com.jayptucker.heroesevolved.weapons.PowerWeapons.testBullet(level, explosive);
                h.assertTrue(bullet != null, "TaCZ can make a bullet");
                ((net.minecraft.world.entity.projectile.Projectile) bullet).setOwner(shooter);
                bullet.setDeltaMovement(0, 0, -15);
                // Fifteen blocks a tick: it starts beyond the funnels' reach and would end behind you.
                h.assertTrue(SpeedWindArms.catchShot(level, bullet, eye.add(0, 0, SpeedWindArms.REACH + 1), eye.add(0, 0, -1)),
                        "A bullet crossing the whole funnel in one tick is still caught (explosive " + explosive + ")");
                h.assertTrue(bullet.getDeltaMovement().z > 14 && ((net.minecraft.world.entity.projectile.Projectile) bullet).getOwner() == p,
                        "and sent back at full speed as yours: " + bullet.getDeltaMovement());
            }
            h.succeed();
        } finally { shooter.discard(); SpeedWindArms.stop(p); done(p, true); }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.arms.blast", timeoutTicks = 60)
    public static void windArmsBlowExplosivesShotsAndCloudsAway(GameTestHelper h) {
        var p = runner(h, 4, true);
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        var level = h.getLevel();
        var shooter = mob(h, EntityType.PILLAGER, p, 2, 7);
        var tnt = new net.minecraft.world.entity.item.PrimedTnt(level, p.getX(), p.getY(), p.getZ() + 3, null);
        tnt.setFuse(400);
        level.addFreshEntity(tnt);
        var cloud = new net.minecraft.world.entity.AreaEffectCloud(level, p.getX(), p.getY(), p.getZ() + 5);
        cloud.setRadius(3); cloud.setDuration(600); cloud.setRadiusPerTick(0);
        level.addFreshEntity(cloud);
        var arrow = EntityType.ARROW.create(level);
        arrow.setOwner(shooter);
        arrow.setNoGravity(true);
        arrow.setPos(p.getEyePosition().add(0, 0, 6));
        arrow.setDeltaMovement(0, 0, -1.2);
        level.addFreshEntity(arrow);
        double tntZ = tnt.getZ(), cloudZ = cloud.getZ();
        h.assertTrue(SpeedWindArms.start(p), "The arms start spinning");
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(tnt.getZ() > tntZ + .5, "Primed TNT is blown away: " + (tnt.getZ() - tntZ));
                h.assertTrue(cloud.isRemoved() || cloud.getRadius() < 3 && cloud.getZ() > cloudZ,
                        "A lingering cloud drifts off and thins: " + cloud.getRadius() + " at " + (cloud.getZ() - cloudZ));
                h.assertTrue(arrow.getOwner() == p && (arrow.isRemoved() || arrow.getDeltaMovement().z > 0),
                        "An arrow in flight is turned before it reaches you: " + arrow.getDeltaMovement());
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "Nothing reached you");
                h.succeed();
            } finally { tnt.discard(); cloud.discard(); arrow.discard(); shooter.discard(); SpeedWindArms.stop(p); done(p, true); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.arms.lift", timeoutTicks = 60)
    public static void windArmsPointedDownLiftYouAndLetYouFloatDown(GameTestHelper h) {
        var p = runner(h, 4, true);
        p.setXRot(85);
        h.assertTrue(SpeedWindArms.start(p), "The arms start spinning");
        h.assertTrue(p.getDeltaMovement().y > .3, "Funnels into the ground lift you: " + p.getDeltaMovement());
        h.assertTrue(p.fallDistance == 0, "No fall builds while lifted");
        h.assertTrue(SpeedWindArms.stop(p), "Letting go stops the arms");
        h.runAfterDelay(1, () -> {
            try {
                h.succeed();
            } finally { done(p, true); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.gust")
    public static void aSuddenStopThrowsAGustThatPushesCloseThingsBack(GameTestHelper h) {
        var p = runner(h, 3, false);
        try {
            SpeedService.toggle(p); p.setSprinting(true);
            // Run back and forth over the same ground, ending on a step toward +x.
            for (int i = 0; i < 21; i++) { p.setPos(p.position().add(i % 2 == 0 ? 1.5 : -1.5, 0, 0)); SpeedService.tickRunner(p); }
            var close = mob(h, EntityType.PILLAGER, p, 2, 0);
            var far = mob(h, EntityType.PILLAGER, p, 9, 0);
            close.setDeltaMovement(Vec3.ZERO); far.setDeltaMovement(Vec3.ZERO);
            // Still sprinting, a still tick or two is only their game being slow to say where they are.
            var here = p.position();
            for (int i = 0; i < 4; i++) SpeedService.tickRunner(p);
            h.assertTrue(close.getDeltaMovement().lengthSqr() < 1.0E-6, "A stutter isn't a stop");
            for (int i = 0; i < 7; i++) { p.setPos(p.position().add(i % 2 == 0 ? -1.5 : 1.5, 0, 0)); SpeedService.tickRunner(p); }
            p.setPos(here); SpeedService.tickRunner(p);
            close.setDeltaMovement(Vec3.ZERO);
            // Stop dead. One still tick could be a move arriving late, so the gust comes on the second.
            p.setSprinting(false);
            p.setPos(p.position().add(0.05, 0, 0)); SpeedService.tickRunner(p);
            h.assertTrue(close.getDeltaMovement().lengthSqr() < 1.0E-6, "One still tick is not yet a stop");
            p.setPos(p.position().add(0.05, 0, 0)); SpeedService.tickRunner(p);
            try {
                h.assertTrue(close.getDeltaMovement().x > 0.25, "The wind shoves what is close on ahead: " + close.getDeltaMovement());
                h.assertTrue(far.getDeltaMovement().lengthSqr() < 1.0E-6, "Nothing out of reach is touched");
                h.assertTrue(close.getHealth() == 100, "It does no harm");
                // Standing still is not another stop.
                close.setDeltaMovement(Vec3.ZERO);
                for (int i = 0; i < 5; i++) SpeedService.tickRunner(p);
                h.assertTrue(close.getDeltaMovement().lengthSqr() < 1.0E-6, "One stop, one gust");
                h.succeed();
            } finally { close.discard(); far.discard(); }
        } finally { done(p, false); }
    }

    /** Runs flat out (back and forth) for one tick at simulated time {@code at}, then lets Overrun look. */
    private static void stride(ServerPlayer p, int i, long at) {
        if (i % 100 == 0) PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setSprinting(true);
        p.setPos(p.position().add(i % 2 == 0 ? 1.2 : -1.2, 0, 0));
        SpeedService.tickRunner(p);
        SpeedOverrun.tickPlayer(p, at);
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.overrun.charge", timeoutTicks = 40)
    public static void onlyTheFastestOutrunTheMinuteAndEasingOffClosesTheBreach(GameTestHelper h) {
        // Tier 3's fastest run setting is 4; tier 4 has speed 5 and tier 5 speed 6. Accelerate starts at the fastest.
        var slow = runner(h, 3, false);
        var mid = runner(h, 4, false);
        var fast = runner(h, 5, false);
        try {
            long base = h.getLevel().getServer().overworld().getGameTime() - 3000;
            SpeedService.toggle(slow); SpeedService.toggle(mid); SpeedService.toggle(fast);
            int limit = SpeedOverrun.REWIND_TICKS + SpeedOverrun.CHARGE_TICKS + 40;
            for (int i = 0; i < limit && !SpeedOverrun.breachOpen(fast); i++) { stride(slow, i, base + i); stride(mid, i, base + i); stride(fast, i, base + i); }
            h.assertTrue(SpeedOverrun.breachOpen(fast), "Flat out at speed 6, with a minute behind them, the breach opens: charge " + SpeedOverrun.charge(fast));
            h.assertTrue(SpeedOverrun.breachOpen(mid), "At speed 5 too: charge " + SpeedOverrun.charge(mid));
            h.assertTrue(SpeedService.maximumSpeedStep(slow) < SpeedOverrun.MIN_SPEED && SpeedOverrun.charge(slow) == 0 && !SpeedOverrun.breachOpen(slow),
                    "Without run speed 5 nothing happens");
            // Ease off: stop running.
            fast.setSprinting(false);
            long at = base + limit;
            for (int i = 0; i < 14; i++) { SpeedService.tickRunner(fast); SpeedOverrun.tickPlayer(fast, at + i); }
            h.assertTrue(!SpeedOverrun.breachOpen(fast), "Easing off closes the breach");
            h.assertTrue(SpeedOverrun.charge(fast) <= SpeedOverrun.WAKE_TICKS, "And the wake drops back");
            h.succeed();
        } finally { done(slow, false); done(mid, false); done(fast, false); }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.overrun.cross", timeoutTicks = 40)
    public static void outrunningTheLastMinuteRollsItBack(GameTestHelper h) {
        h.setBlock(6, 1, 6, Blocks.STONE);
        var p = runner(h, 5, true);
        var newcomer = (Mob) null;
        try {
            long now = h.getLevel().getServer().overworld().getGameTime();
            long base = now - SpeedOverrun.REWIND_TICKS - 100;
            Vec3 start = p.position();
            // A minute ago they stood here, empty-handed, the stone still in the ground.
            for (int i = 0; i <= 5; i++) SpeedOverrun.recordAt(p, base + i * SpeedOverrun.SAMPLE_TICKS);
            // Since then: they ran off, broke the stone, picked something up, and a pillager turned up.
            p.teleportTo(p.serverLevel(), start.x + 4, start.y, start.z + 1, 90, 0);
            h.getLevel().destroyBlock(h.absolutePos(new BlockPos(6, 1, 6)), false, p);
            p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            newcomer = mob(h, EntityType.PILLAGER, p, 2, 2);
            for (int i = 6; i <= 65; i++) SpeedOverrun.recordAt(p, base + i * SpeedOverrun.SAMPLE_TICKS);
            h.assertBlockPresent(Blocks.AIR, new BlockPos(6, 1, 6));

            h.assertTrue(SpeedOverrun.crossAt(p, now), "Through the breach");
            h.assertTrue(p.position().distanceToSqr(start) < 0.01, "They are back where they stood a minute ago: " + p.position());
            h.assertBlockPresent(Blocks.STONE, new BlockPos(6, 1, 6));
            h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 0, "What they picked up since is not theirs yet");
            h.assertTrue(newcomer.isRemoved(), "What turned up since is not there yet");
            h.assertTrue(CooldownService.isOnCooldown(p, SpeedOverrun.ID), "Not again for a while");
            h.assertTrue(!SpeedOverrun.crossAt(p, now + 1), "The minute they outran is gone: there is nothing to go back to");
            h.succeed();
        } finally { if (newcomer != null) newcomer.discard(); done(p, true); }
    }

    /** A player who can die (FakePlayers normally cannot), optionally a tier-{@code tier} speedster, in the world. */
    private static ServerPlayer mortal(GameTestHelper h, String name, int tier) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
            // FakePlayers skip death entirely; a real player's death starts with this event.
            @Override public void die(net.minecraft.world.damagesource.DamageSource source) { net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, source); }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) { absMoveTo(x, y, z, yaw, pitch); }
        };
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        if (tier > 0) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
            PlayerProgressionService.setLevel(p, tier);
        }
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void record(ServerPlayer p, long base, int from, int to) {
        for (int i = from; i <= to; i++) SpeedOverrun.recordAt(p, base + (long) i * SpeedOverrun.SAMPLE_TICKS);
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.overrun.placed", timeoutTicks = 40)
    public static void aBlockPlacedWhereYouStoodIsUndoneEvenAfterYouLeft(GameTestHelper h) {
        var p = runner(h, 5, true);
        try {
            long now = h.getLevel().getServer().overworld().getGameTime(), base = now - SpeedOverrun.REWIND_TICKS - 100;
            Vec3 start = p.position();
            record(p, base, 0, 5);
            // They ran off, well out of reach of the spot...
            p.teleportTo(p.serverLevel(), start.x + 90, start.y, start.z, 0, 0);
            record(p, base, 6, 10);
            // ...and then someone built where they had stood.
            h.setBlock(new BlockPos(6, 2, 3), Blocks.STONE);
            record(p, base, 11, 65);
            h.assertTrue(SpeedOverrun.crossAt(p, now), "Through the breach");
            h.assertBlockPresent(Blocks.AIR, new BlockPos(6, 2, 3));
            h.assertTrue(p.position().distanceToSqr(start) < 0.01, "Back where they stood: " + p.position());
            h.succeed();
        } finally { done(p, true); }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.overrun.friend", timeoutTicks = 40)
    public static void runningBackUndoesADeathAlongTheWay(GameTestHelper h) {
        var p = runner(h, 5, true);
        var friend = mortal(h, "friend", 0);
        ItemEntity drop = null;
        try {
            long now = h.getLevel().getServer().overworld().getGameTime(), base = now - SpeedOverrun.REWIND_TICKS - 100;
            Vec3 start = p.position(), far = start.add(100, 0, 0);
            // On ground nobody holds, what falls there is found by nothing (the rewind takes it back when that ground loads, too late for this).
            com.jayptucker.heroesevolved.harness.LoadedGround.hold(h, BlockPos.containing(far));
            // A minute ago the friend was a hundred blocks off, with three diamonds: out of the runner's reach then.
            friend.teleportTo(friend.serverLevel(), far.x, far.y, far.z, 0, 0);
            friend.getInventory().add(new ItemStack(Items.DIAMOND, 3));
            com.jayptucker.heroesevolved.time.TimeRewindPlayers.record(friend, base + 100);
            record(p, base, 0, 5);
            // The runner ran past them, and the friend died there.
            p.teleportTo(p.serverLevel(), far.x, far.y, far.z + 2, 0, 0);
            record(p, base, 6, 20);
            friend.hurt(h.getLevel().damageSources().generic(), 1000);
            drop = new ItemEntity(h.getLevel(), friend.getX(), friend.getY(), friend.getZ(), friend.getInventory().removeItem(0, 3));
            h.getLevel().addFreshEntity(drop);
            com.jayptucker.heroesevolved.time.TimeRewindPlayers.dropped(friend, java.util.List.of(drop));
            friend.getInventory().clearContent();
            // A new life somewhere else; and the runner ran on, far from both.
            friend.setHealth(friend.getMaxHealth());
            friend.teleportTo(friend.serverLevel(), far.x, far.y, far.z + 12, 0, 0);
            p.teleportTo(p.serverLevel(), start.x + 200, start.y, start.z, 0, 0);
            record(p, base, 21, 65);
            h.assertTrue(SpeedOverrun.crossAt(p, now), "Through the breach");
            h.assertTrue(friend.getInventory().countItem(Items.DIAMOND) == 3, "The friend has what they carried before they died");
            h.assertTrue(friend.position().distanceToSqr(far) < 0.01, "And stands where they stood: " + friend.position());
            h.assertTrue(drop.isRemoved(), "What their death dropped is gone again, so nothing is duplicated");
            h.succeed();
        } finally {
            if (drop != null) drop.discard();
            friend.serverLevel().removePlayerImmediately(friend, Entity.RemovalReason.DISCARDED);
            done(p, true);
        }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.overrun.death", timeoutTicks = 40)
    public static void runningBackUndoesYourOwnDeath(GameTestHelper h) {
        var p = mortal(h, "mortal-runner", 5);
        ItemEntity drop = null;
        try {
            long now = h.getLevel().getServer().overworld().getGameTime(), base = now - SpeedOverrun.REWIND_TICKS - 100;
            Vec3 start = p.position();
            p.getInventory().add(new ItemStack(Items.DIAMOND, 4));
            record(p, base, 0, 5);
            p.teleportTo(p.serverLevel(), start.x + 3, start.y, start.z, 0, 0);
            record(p, base, 6, 10);
            p.hurt(h.getLevel().damageSources().generic(), 1000);
            drop = new ItemEntity(h.getLevel(), p.getX(), p.getY(), p.getZ(), p.getInventory().removeItem(0, 4));
            h.getLevel().addFreshEntity(drop);
            com.jayptucker.heroesevolved.time.TimeRewindPlayers.dropped(p, java.util.List.of(drop));
            p.getInventory().clearContent();
            // A new life.
            p.setHealth(p.getMaxHealth());
            com.jayptucker.heroesevolved.time.TimeRewindService.respawned(p);
            p.teleportTo(p.serverLevel(), start.x, start.y, start.z + 6, 0, 0);
            record(p, base, 11, 65);
            h.assertTrue(SpeedOverrun.crossAt(p, now), "Their history survived the death, so the breach still leads back past it");
            h.assertTrue(p.position().distanceToSqr(start) < 0.01, "Back where they stood: " + p.position());
            h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 4, "With what they carried then");
            h.assertTrue(drop.isRemoved(), "And their death's drops are gone again");
            h.succeed();
        } finally {
            if (drop != null) drop.discard();
            done(p, true);
        }
    }

    @GameTest(template = "rewind_empty", batch = "speedrun.hunger")
    public static void runningCostsLessHungerTheFurtherYouGrow(GameTestHelper h) {
        var p = runner(h, 1, false);
        try {
            PlayerProgressionService.setPowerLevel(p, 1);
            float start = SpeedService.runHunger(p);
            PlayerProgressionService.setPowerLevel(p, 15);
            float overrun = SpeedService.runHunger(p);
            PlayerProgressionService.setPowerLevel(p, 19);
            float late = SpeedService.runHunger(p);
            h.assertTrue(start > overrun && overrun > late, "Each level makes running cheaper: " + start + " > " + overrun + " > " + late);
            h.assertTrue(start <= 0.6F && overrun < 0.3F, "And never as dear as vanilla sprinting");
            // Twenty-five seconds flat out at Power Level 15 (about 52 blocks a second) costs under half a bar.
            float food = 25 * 52 * 0.1F * overrun / 4;
            h.assertTrue(food < 10, "A whole Overrun run costs " + food + " food points");
            h.succeed();
        } finally { done(p, false); }
    }
}
