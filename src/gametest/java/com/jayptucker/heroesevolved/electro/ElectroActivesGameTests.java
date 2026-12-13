package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Electrokinesis's three tree actives of December 2026: Opposites Attract draws two charged foes together and shocks
 * both, Circuit Breaker grounds the first blow and sends the current back up the attacker's arm, and Blue Jet throws you
 * up and brings you down as the stroke on the spot you aim at.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ElectroActivesGameTests {
    private static ServerPlayer electro(GameTestHelper h, String... nodes) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "electro-actives")) {
            // A fake player's connection drops teleports: move it as a real client would.
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            // Poses and pieces go out as packets; a fake player needs somewhere to send them. No spawn grace either.
            Connection connection = p.connection.getConnection();
            java.lang.reflect.Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            java.lang.reflect.Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 2)))); p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        p.setOnGround(true);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.ELECTROKINESIS_ID).unlock(ModAbilities.ELECTROKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.ELECTROKINESIS_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void look(ServerPlayer p, Vec3 point) {
        Vec3 d = point.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
        p.setYHeadRot(p.getYRot());
    }

    private static void done(ServerPlayer p, Entity... others) {
        ElectroService.forget(p);
        p.discard();
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "electro.actives.attract", timeoutTicks = 60)
    public static void oppositesAttractDrawsTwoChargedFoesTogetherAndShocksBoth(GameTestHelper h) {
        ServerPlayer p = electro(h, OppositesAttract.NODE);
        var left = mob(h, EntityType.PILLAGER, p.position().add(2.5, 0, 6));
        var right = mob(h, EntityType.PILLAGER, p.position().add(-2.5, 0, 6));
        float leftFull = left.getHealth(), rightFull = right.getHealth();
        try {
            h.assertTrue(SkillCatalog.find("electrokinesis", OppositesAttract.NODE).map(SkillCatalog.Node::active).orElse(false),
                    "Opposites Attract is a tree active");
            look(p, p.getEyePosition().add(0, 0, -6));
            h.assertFalse(OppositesAttract.canUse(p), "Aimed at nobody, there is nothing to charge");
            look(p, left.getBoundingBox().getCenter());
            h.assertTrue(OppositesAttract.canUse(p) && OppositesAttract.start(p, 4) && OppositesAttract.waiting(p),
                    "The first press charges the enemy you aim at, and it waits for its opposite");
            h.assertTrue(left.getHealth() == leftFull, "A charge alone does no harm");
            look(p, right.getBoundingBox().getCenter());
            h.assertTrue(OppositesAttract.second(p) && OppositesAttract.pulling(p), "The second press charges another, and the pull begins");
        } catch (RuntimeException | AssertionError e) { done(p, left, right); throw e; }
        h.runAfterDelay(ElectroGeometry.POLE_PULL + 2, () -> {
            try {
                float each = ElectroGeometry.poleDamage(4);
                h.assertTrue(!OppositesAttract.pulling(p) && !OppositesAttract.waiting(p), "The run is over once they meet");
                h.assertTrue(left.distanceTo(right) < 1.5F, "They were drawn together: " + left.distanceTo(right));
                h.assertTrue(leftFull - left.getHealth() >= each - .1F && rightFull - right.getHealth() >= each - .1F,
                        "Both are shocked as they meet: " + (leftFull - left.getHealth()) + " and " + (rightFull - right.getHealth()));
                h.assertTrue(left.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && right.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "and slowed to a crawl");
                h.assertFalse(OppositesAttract.second(p), "Then the key casts anew");
                h.succeed();
            } finally { done(p, left, right); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "electro.actives.breaker")
    public static void circuitBreakerGroundsTheFirstBlowAndSendsItBack(GameTestHelper h) {
        ServerPlayer p = electro(h, CircuitBreaker.NODE);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 3));
        Arrow shot = null;
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Without the breaker, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());

            float full = foe.getHealth(), mine = p.getHealth();
            int charge = ElectroService.charge(p);
            h.assertTrue(CircuitBreaker.canUse(p) && CircuitBreaker.close(p, 4) && CircuitBreaker.closed(p), "The breaker closes round you");
            h.assertFalse(CircuitBreaker.canUse(p), "One breaker at a time");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 6);
            h.assertTrue(p.getHealth() == mine, "The blow is grounded: " + (mine - p.getHealth()));
            float back = ElectroGeometry.breakerDamage(4);
            h.assertTrue(full - foe.getHealth() >= back - .1F, "The current runs back into the attacker: " + (full - foe.getHealth()));
            h.assertTrue(foe.hasEffect(MobEffects.WEAKNESS), "and weakens it");
            h.assertTrue(ElectroService.charge(p) - charge >= 12, "The blow's force becomes Charge: " + (ElectroService.charge(p) - charge));
            h.assertFalse(CircuitBreaker.closed(p), "One blow trips it");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 2);
            h.assertTrue(p.getHealth() < mine, "The next blow lands");

            // A shot that trips it falls dead.
            p.setHealth(p.getMaxHealth());
            h.assertTrue(CircuitBreaker.close(p, 4), "Closed again");
            shot = new Arrow(EntityType.ARROW, h.getLevel());
            shot.setOwner(foe);
            shot.setPos(p.getBoundingBox().getCenter().add(0, 0, 1));
            h.getLevel().addFreshEntity(shot);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().arrow(shot, foe), 4);
            h.assertTrue(p.getHealth() == p.getMaxHealth() && shot.isRemoved(), "A shot that trips it does nothing and falls dead");
            h.succeed();
        } finally { done(p, foe, shot); }
    }

    @GameTest(template = "rewind_empty", batch = "electro.actives.jet", timeoutTicks = 60)
    public static void blueJetThrowsYouUpAndBringsYouDownAsTheStroke(GameTestHelper h) {
        ServerPlayer p = electro(h, BlueJet.NODE);
        Vec3 start = p.position(), spot = start.add(0, 0, 4);
        var foe = mob(h, EntityType.PILLAGER, spot.add(0, 0, .6));
        float full = foe.getHealth();
        try {
            h.assertTrue(BlueJet.canUse(p) && BlueJet.launch(p, 4) && BlueJet.hanging(p), "Blue Jet throws you up");
            h.assertTrue(p.getY() - start.y >= ElectroGeometry.JET_LEAST, "Up as the jet: " + (p.getY() - start.y));
            h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "and you hang there");
            h.assertFalse(BlueJet.canUse(p), "One jet at a time");
            h.assertTrue(full == foe.getHealth(), "Going up hurts nobody");
            look(p, spot);
            h.assertTrue(BlueJet.dive(p) && BlueJet.diving(p), "The second press dives at the ground you aim at");
            h.assertTrue(full == foe.getHealth(), "Nothing lands before the leader reaches the spot");
        } catch (RuntimeException | AssertionError e) { done(p, foe); throw e; }
        h.runAfterDelay(ElectroGeometry.DIVE_TICKS + 2, () -> {
            try {
                h.assertTrue(!BlueJet.diving(p) && !BlueJet.hanging(p), "The dive has landed");
                h.assertTrue(p.position().distanceTo(spot) < 1, "You arrive on the spot: " + p.position().distanceTo(spot));
                float strike = ElectroGeometry.diveDamage(4);
                h.assertTrue(full - foe.getHealth() >= strike - .1F, "The strike shocks a foe beside it: " + (full - foe.getHealth()));
                float health = p.getHealth();
                h.assertTrue(BlueJet.cushioned(p), "The landing is cushioned");
                p.causeFallDamage(12, 1, p.damageSources().fall());
                h.assertTrue(p.getHealth() == health, "and you take no fall damage");
                h.assertFalse(BlueJet.cushioned(p), "The landing spends the cushion, so a later fall hurts as usual");
                h.succeed();
            } finally { done(p, foe); }
        });
    }
}
