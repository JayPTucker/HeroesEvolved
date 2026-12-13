package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Regeneration's three actives of December 2026 do what their cards say: In Harm's Way (Martyr), No Holding Back
 * (Adaptation) and Pass It On (Recovery). Foes and friends stay within nine blocks: the arena's walls are about ten ahead.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RegenActivesGameTests {
    private static ServerPlayer claire(GameTestHelper h, String... nodes) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "regen-actives")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            // A fresh player's spawn protection never ticks away for a fake one: clear it, or no blow lands.
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2)))); p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty().with(ModAbilities.REGENERATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.REGENERATION_ID).unlock(ModAbilities.REGENERATION_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.REGENERATION_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        // In the player list, so the body's tick (a broken arm growing back) finds her.
        PlayerList list = p.getServer().getPlayerList();
        try {
            Field players = PlayerList.class.getDeclaredField("players"); players.setAccessible(true);
            Field byId = PlayerList.class.getDeclaredField("playersByUUID"); byId.setAccessible(true);
            @SuppressWarnings("unchecked") var all = (List<ServerPlayer>) players.get(list);
            @SuppressWarnings("unchecked") var index = (Map<UUID, ServerPlayer>) byId.get(list);
            all.add(p); index.put(p.getUUID(), p);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        return p;
    }

    private static void done(ServerPlayer p, Entity... others) {
        RegenerationService.forget(p);
        BodyService.forget(p);
        StyleMotion.forget(p);
        PlayerList list = p.getServer().getPlayerList();
        try {
            Field players = PlayerList.class.getDeclaredField("players"); players.setAccessible(true);
            Field byId = PlayerList.class.getDeclaredField("playersByUUID"); byId.setAccessible(true);
            ((List<?>) players.get(list)).remove(p);
            ((Map<?, ?>) byId.get(list)).remove(p.getUUID());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        for (Entity other : others) if (other != null) other.discard();
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setNoGravity(true); mob.moveTo(at.x, at.y, at.z, 180, 0);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void aim(ServerPlayer player, LivingEntity target) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
    }

    private static void blow(LivingEntity target, Mob by, float amount) {
        target.invulnerableTime = 0;
        target.hurt(target.damageSources().mobAttack(by), amount);
    }

    @GameTest(template = "rewind_empty", batch = "regen.actives.cover", timeoutTicks = 140)
    public static void inHarmsWayTakesTheBlowsMeantForAFriend(GameTestHelper h) {
        ServerPlayer p = claire(h, InHarmsWay.NODE, RegenSkills.SCAR_TISSUE);
        var friend = mob(h, EntityType.COW, p.position().add(0, 0, 5));
        var foe = mob(h, EntityType.ZOMBIE, p.position().add(0, 0, 8));
        aim(p, friend);
        try {
            float full = friend.getMaxHealth();
            blow(friend, foe, 2);
            h.assertTrue(friend.getHealth() < full, "Uncovered, the friend takes the blow (the test can hurt it)");
            friend.setHealth(full);
            h.assertTrue(InHarmsWay.canUse(p) && InHarmsWay.cover(p), "In Harm's Way throws her at the friend she aims at");
            h.assertTrue(InHarmsWay.covering(p) == friend, "and covers them");
            h.assertTrue(StyleMotion.dashing(p), "She lunges to them");
            // The test's player doesn't move on its own: five blocks off, past her reach, their blows stay theirs.
            blow(friend, foe, 2);
            h.assertTrue(friend.getHealth() < full, "Out of her reach, a blow still lands on them");
            friend.setHealth(full);
            // Between them and the enemy.
            Vec3 spot = friend.position().add(0, 0, InHarmsWay.STAND);
            p.teleportTo(p.serverLevel(), spot.x, spot.y, spot.z, 180, 0);
            float health = p.getHealth();
            int regrowth = RegenerationService.regrowth(p);
            blow(friend, foe, 3);
            h.assertTrue(friend.getHealth() == full, "Covered, the friend is untouched: " + friend.getHealth());
            h.assertTrue(Math.abs(health - p.getHealth() - 3) < .1F, "She takes the whole blow: " + (health - p.getHealth()));
            h.assertTrue(RegenerationService.regrowth(p) > regrowth, "Scar Tissue pays for the wound she took for them");
            friend.invulnerableTime = 0;
            friend.hurt(friend.damageSources().fall(), 1);
            h.assertTrue(friend.getHealth() < full, "A fall is not a blow: that stays theirs");
            friend.setHealth(full);
            h.runAfterDelay(InHarmsWay.TICKS + 4, () -> {
                try {
                    h.assertTrue(InHarmsWay.covering(p) == null, "After four seconds it is over");
                    blow(friend, foe, 2);
                    h.assertTrue(friend.getHealth() < full, "and their blows are theirs again");
                    h.succeed();
                } finally { done(p, friend, foe); }
            });
        } catch (RuntimeException | AssertionError e) {
            done(p, friend, foe);
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "regen.actives.no_holding_back", timeoutTicks = 100)
    public static void noHoldingBackHitsWithEverythingAndBreaksHerArm(GameTestHelper h) {
        ServerPlayer p = claire(h, NoHoldingBack.NODE);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 2.5));
        aim(p, foe);
        try {
            float full = foe.getHealth(), hit = NoHoldingBack.damage(4);
            var arm = BodyService.arm(p, InteractionHand.MAIN_HAND);
            h.assertTrue(NoHoldingBack.canUse(p) && NoHoldingBack.strike(p, 4), "No Holding Back punches the enemy in front of her");
            h.assertTrue(Math.abs(full - foe.getHealth() - hit) < .1F, "8 + level: " + (full - foe.getHealth()) + " of " + hit);
            h.assertTrue(foe.getDeltaMovement().z > 1, "It is thrown back: " + foe.getDeltaMovement());
            h.assertTrue(BodyService.missing(p, arm), "Her arm shatters on it");
            h.assertTrue(!BodyService.canUseHand(p, InteractionHand.MAIN_HAND), "That hand can't swing or hold");
            h.assertTrue(!NoHoldingBack.canUse(p), "and she can't throw it again until it grows back");
            h.runAfterDelay(NoHoldingBack.STUMP + NoHoldingBack.GROW + 4, () -> {
                try {
                    h.assertTrue(!BodyService.missing(p, arm), "Two seconds later the arm has grown back");
                    h.succeed();
                } finally { done(p, foe); }
            });
        } catch (RuntimeException | AssertionError e) {
            done(p, foe);
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "regen.actives.pass_it_on", timeoutTicks = 100)
    public static void passItOnHealsFriendsOneAfterAnotherAndComesHome(GameTestHelper h) {
        ServerPlayer p = claire(h, PassItOn.NODE);
        var first = mob(h, EntityType.COW, p.position().add(0, 0, 5));
        var worst = mob(h, EntityType.COW, p.position().add(3, 0, 7));
        var last = mob(h, EntityType.COW, p.position().add(-3, 0, 7));
        first.setHealth(2); worst.setHealth(3); last.setHealth(6);
        aim(p, first);
        try {
            float health = p.getHealth(), heal = PassItOn.heal(4);
            int regrowth = RegenerationService.regrowth(p);
            var use = new AbilityUseContext(p, ModAbilities.REGENERATION_ID, 4, false);
            h.assertTrue(ExpansionSkills.canUse(use, "pass_it_on") && AdvancedTechniques.activate(use, "pass_it_on"),
                    "Pass It On sends her blood to the friend she aims at");
            h.assertTrue(p.getHealth() == health - PassItOn.BLOOD, "It costs her 2 health");
            h.assertTrue(first.getHealth() == 2, "Nobody heals before the blood reaches them");
            h.runAfterDelay(60, () -> {
                try {
                    h.assertTrue(Math.abs(first.getHealth() - (2 + heal)) < .01F, "The first heals 3 + level: " + first.getHealth());
                    h.assertTrue(worst.getHealth() == worst.getMaxHealth() && last.getHealth() == last.getMaxHealth(),
                            "It runs on to the others within 8 blocks: " + worst.getHealth() + ", " + last.getHealth());
                    h.assertTrue(!PassItOn.running(p), "then home");
                    h.assertTrue(RegenerationService.regrowth(p) - regrowth == 3 * PassItOn.REGROWTH,
                            "bringing 2 Regrowth for each friend it reached: " + (RegenerationService.regrowth(p) - regrowth));
                    h.succeed();
                } finally { done(p, first, worst, last); }
            });
        } catch (RuntimeException | AssertionError e) {
            done(p, first, worst, last);
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "regen.actives.pass_order", timeoutTicks = 60)
    public static void passItOnRunsToTheMostHurtFriendFirst(GameTestHelper h) {
        ServerPlayer p = claire(h, PassItOn.NODE);
        var first = mob(h, EntityType.COW, p.position().add(0, 0, 5));
        var worse = mob(h, EntityType.COW, p.position().add(4, 0, 6));
        var lighter = mob(h, EntityType.COW, p.position().add(-3, 0, 6));
        first.setHealth(9); worse.setHealth(2); lighter.setHealth(7);
        aim(p, first);
        try {
            h.assertTrue(PassItOn.canUse(p) && PassItOn.pass(p, 4), "Pass It On starts");
            // Checked each tick until the most hurt friend is reached: the lighter wound must still be waiting then
            // (healed first, it would never be 7 again and the test would time out).
            h.succeedWhen(() -> {
                h.assertTrue(worse.getHealth() > 2, "The most hurt friend is reached");
                h.assertTrue(lighter.getHealth() == 7, "before the lighter wound");
                done(p, first, worse, lighter);
            });
        } catch (RuntimeException | AssertionError e) {
            done(p, first, worse, lighter);
            throw e;
        }
    }
}
