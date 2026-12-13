package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Superspeed's three actives of December 2026: Special Delivery, Delayed Reaction and Close Call do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeedActivesGameTests {
    private static final int TIER = 4;

    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "speed-actives")) {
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
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SUPERSPEED_ID.toString(),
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
        SpeedActives.forget(p);
        SpeedService.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "speed.actives.delivery")
    public static void specialDeliveryRunsAFoeIntoTheWall(GameTestHelper h) {
        var p = player(h, "superspeed_special_delivery");
        Vec3 start = p.position();
        var foe = mob(h, EntityType.PILLAGER, start.add(0, 0, 5));
        try {
            float full = foe.getHealth();
            Vec3 seized = foe.position();
            h.assertTrue(SpecialDelivery.canUse(p) && SpecialDelivery.cast(p, TIER), "Special Delivery seizes the enemy you look at, five blocks off");
            // The arena's barrier wall is ten blocks ahead: the run ends against it.
            h.assertTrue(foe.getZ() - seized.z > 3, "It is run the way you face: " + (foe.getZ() - seized.z));
            h.assertTrue(!h.getLevel().noCollision(foe, foe.getBoundingBox().move(0, 0, .25)), "until a wall stops it");
            h.assertTrue(p.getZ() > seized.z && p.getZ() < foe.getZ(), "You ran it there, behind it: " + p.position());
            float taken = full - foe.getHealth(), expected = SpecialDelivery.drop(TIER) + SpecialDelivery.wall(TIER);
            h.assertTrue(Math.abs(taken - expected) < .1F, "Dropped and slammed into the wall: " + taken + " of " + expected);
            h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && foe.hasEffect(MobEffects.WEAKNESS), "and left dazed");
            h.succeed();
        } finally { done(p, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "speed.actives.delivery_boss")
    public static void specialDeliveryCannotCarryABoss(GameTestHelper h) {
        var p = player(h, "superspeed_special_delivery");
        var boss = mob(h, EntityType.WARDEN, p.position().add(0, 0, 5));
        try {
            float full = boss.getHealth();
            Vec3 stood = boss.position();
            h.assertTrue(SpecialDelivery.cast(p, TIER), "Special Delivery reaches a boss too");
            h.assertTrue(boss.position().distanceTo(stood) < .01, "but it keeps its feet: " + boss.position().distanceTo(stood));
            float taken = full - boss.getHealth();
            h.assertTrue(Math.abs(taken - SpecialDelivery.drop(TIER)) < .1F, "It only takes the blow: " + taken);
            h.succeed();
        } finally { done(p, boss); }
    }

    @GameTest(template = "rewind_empty", batch = "speed.actives.delayed", timeoutTicks = 60)
    public static void delayedReactionStrikesNowAndTheBlowsLandTogetherLater(GameTestHelper h) {
        var p = player(h, "superspeed_delayed_reaction");
        Vec3 home = p.position();
        var first = mob(h, EntityType.PILLAGER, home.add(0, 0, 6));
        // Yaw -90 looks east (+x).
        var second = mob(h, EntityType.PILLAGER, home.add(6, 0, 0));
        float full = first.getHealth(), each = DelayedReaction.damage(TIER);
        try {
            first.invulnerableTime = 0;
            first.hurt(p.damageSources().playerAttack(p), 1);
            h.assertTrue(first.getHealth() < full, "A blow from this player can land (control)");
            first.setHealth(full);
            first.invulnerableTime = 0;
            h.assertTrue(DelayedReaction.canUse(p) && DelayedReaction.start(p, TIER), "Delayed Reaction strikes the enemy you look at");
            p.setYRot(-90); p.setYHeadRot(-90);
            h.assertTrue(DelayedReaction.next(p) && DelayedReaction.next(p), "Two more presses strike again, another enemy this time");
            h.assertTrue(!DelayedReaction.next(p), "After the third the key casts anew");
            h.assertTrue(DelayedReaction.tags(p, first) == 1 && DelayedReaction.tags(p, second) == 2,
                    "Each strike leaves a mark: " + DelayedReaction.tags(p, first) + " and " + DelayedReaction.tags(p, second));
            h.assertTrue(first.getHealth() == full && second.getHealth() == full, "Nothing has landed yet");
            h.assertTrue(p.position().distanceTo(home) < .01, "and you are back where you stood: " + p.position().distanceTo(home));
            h.runAfterDelay(DelayedReaction.SETTLE + 2, () -> {
                try {
                    h.assertTrue(!DelayedReaction.running(p), "Just after the third strike the run lands");
                    h.assertTrue(Math.abs(full - first.getHealth() - each) < .1F, "One mark, one blow: " + (full - first.getHealth()));
                    h.assertTrue(Math.abs(full - second.getHealth() - 2 * each) < .1F, "Two marks, both at once: " + (full - second.getHealth()));
                    h.assertTrue(second.getDeltaMovement().x > .5, "and it is knocked away from you: " + second.getDeltaMovement());
                    h.succeed();
                } finally { done(p, first, second); }
            });
        } catch (RuntimeException | AssertionError e) {
            done(p, first, second);
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "speed.actives.close_call")
    public static void closeCallPullsAFriendOutOfTheFirstBlow(GameTestHelper h) {
        var p = player(h, "superspeed_close_call");
        // A cow is shorter than your eyes: look down at it.
        p.setXRot(15);
        var friend = mob(h, EntityType.COW, p.position().add(0, 0, 4));
        var foe = mob(h, EntityType.PILLAGER, friend.position().add(2, 0, 0));
        try {
            h.assertTrue(CloseCall.cast(p) && CloseCall.ward(p) == friend, "Close Call watches over the friend you look at");
            float health = friend.getHealth();
            Vec3 stood = friend.position();
            h.assertTrue(!friend.hurt(friend.damageSources().mobAttack(foe), 4) && friend.getHealth() == health, "The first blow misses");
            h.assertTrue(friend.position().distanceTo(stood) >= 1, "They were pulled aside: " + friend.position().distanceTo(stood));
            h.assertTrue(!CloseCall.watching(p), "and the watch is spent");
            h.assertTrue(foe.getDeltaMovement().x > .5, "Whoever swung is shoved back: " + foe.getDeltaMovement());
            friend.invulnerableTime = 0;
            friend.hurt(friend.damageSources().mobAttack(foe), 4);
            h.assertTrue(friend.getHealth() < health, "The next blow lands");
            h.succeed();
        } finally { done(p, friend, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "speed.actives.close_call_self")
    public static void closeCallOnYourselfStepsOutOfTheBlow(GameTestHelper h) {
        var p = player(h, "superspeed_close_call");
        var foe = mob(h, EntityType.PILLAGER, p.position().add(2, 0, 3));
        try {
            h.assertTrue(CloseCall.cast(p) && CloseCall.ward(p) == p, "Looking at no friend, you watch over yourself");
            float health = p.getHealth();
            Vec3 stood = p.position();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 4);
            h.assertTrue(p.getHealth() == health, "The first blow misses");
            h.assertTrue(p.position().distanceTo(stood) >= 1, "You stepped out of it: " + p.position().distanceTo(stood));
            // Harm with no one behind it is not a blow: a fall never spends a watch.
            CloseCall.cast(p);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().fall(), 2);
            h.assertTrue(p.getHealth() < health && CloseCall.watching(p), "A fall still hurts, and the watch waits");
            h.succeed();
        } finally { done(p, foe); }
    }
}
