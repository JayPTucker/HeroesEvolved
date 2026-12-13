package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.TelekinesisSkillService.*;

/** Telekinesis's three actives of December 2026: Flick, Knock Heads and Hand over Hand do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TelekinesisActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "far-hand-actives"));
        try {
            Connection connection = p.connection.getConnection();
            var channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 40, 3))));
        p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.TELEKINESIS_ID).unlock(ModAbilities.TELEKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.TELEKINESIS_ID.toString(),
                new SkillTreeData.Build(5, Set.of(nodes), Map.of(), 9)));
        return p;
    }

    /** A still, floating target: no AI, no gravity, a hundred health (a NoAI mob keeps the velocity it is given). */
    private static Mob target(GameTestHelper h, Vec3 at) {
        var mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setNoAi(true); mob.setNoGravity(true); mob.setPersistenceRequired(); mob.setPos(at);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** A target that obeys physics, with no goals so it stands still. */
    private static Mob physical(GameTestHelper h, Vec3 at) {
        var mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setPersistenceRequired(); mob.setPos(at);
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static List<BlockPos> floor(GameTestHelper h, Vec3 centre, int radius) {
        List<BlockPos> placed = new ArrayList<>();
        BlockPos base = BlockPos.containing(centre).below();
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            BlockPos at = base.offset(x, 0, z);
            h.getLevel().setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            placed.add(at);
        }
        return placed;
    }

    private static List<BlockPos> wall(GameTestHelper h, BlockPos at, int half, int height) {
        List<BlockPos> placed = new ArrayList<>();
        for (int x = -half; x <= half; x++) for (int y = -1; y < height; y++) {
            BlockPos block = at.offset(x, y, 0);
            h.getLevel().setBlock(block, Blocks.STONE.defaultBlockState(), 3);
            placed.add(block);
        }
        return placed;
    }

    private static void clearBlocks(GameTestHelper h, List<BlockPos> blocks) {
        for (BlockPos at : blocks) h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void aim(ServerPlayer p, Vec3 point) {
        Vec3 d = point.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }

    private static void cleanup(ServerPlayer p, Entity... targets) {
        PowerRules.rewinding(p, false);
        TelekinesisService.stopAll(p);
        TelekinesisSkillService.forget(p);
        for (Entity target : targets) target.discard();
    }

    private static void cast(GameTestHelper h, ServerPlayer p, String id) {
        h.assertTrue(TelekinesisSkillService.activate(p, id, false), "The learned technique casts: " + id);
    }

    @GameTest(template = "rewind_empty", batch = "kinetic.actives_flick", timeoutTicks = 60)
    public static void flickLandsAsTheRippleArrivesAndAHeadFlickHitsHarder(GameTestHelper h) {
        var p = player(h, FLICK);
        var body = target(h, p.position().add(-1.2, 0, 7));
        var head = target(h, p.position().add(1.2, 0, 7));
        try {
            h.assertFalse(TelekinesisSkillService.canUse(player(h), FLICK), "Flick is a tree active: it must be learned");
            aim(p, body.position().add(0, body.getBbHeight() * .45, 0));
            h.assertTrue(Flick.aim(p) == body && !Flick.head(p, body), "Aimed at the middle, it is a body flick");
            cast(h, p, FLICK);
            aim(p, head.position().add(0, head.getBbHeight() * .92, 0));
            h.assertTrue(Flick.aim(p) == head && Flick.head(p, head), "Aimed at the top of the body, it is a head flick");
            cast(h, p, FLICK);
            h.assertTrue(body.getHealth() == 100 && head.getHealth() == 100 && Flick.pending(p),
                    "Nothing lands on the cast: the flick is on its way");
            h.assertTrue(flickTravel(7) >= 2 && flickTravel(40) == FLICK_MAX_TRAVEL, "The way out takes ticks, more the farther it goes");
        } catch (RuntimeException e) { cleanup(p, body, head); throw e; }
        h.runAfterDelay(FLICK_MAX_TRAVEL + 2, () -> {
            try {
                float toBody = 100 - body.getHealth(), toHead = 100 - head.getHealth();
                h.assertTrue(toBody > 0 && toHead > toBody * 1.3F, "Both land; the head flick is half again as hard: " + toBody + " vs " + toHead);
                h.assertTrue(body.getDeltaMovement().z > .5 && head.getDeltaMovement().z > .5, "Both are knocked back along the aim");
                h.assertTrue(head.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !body.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "Only the head flick leaves the foe reeling");
                h.assertFalse(Flick.pending(p), "Nothing is left on its way");
                h.succeed();
            } finally { cleanup(p, body, head); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "kinetic.actives_knock", timeoutTicks = 80)
    public static void knockHeadsDrivesTwoFoesTogetherAndHitsBothOnTheBeat(GameTestHelper h) {
        var p = player(h, KNOCK_HEADS);
        Vec3 at = p.position().add(0, 0, 5);
        var blocks = floor(h, at, 4);
        var a = physical(h, at);
        var b = physical(h, at.add(3.4, 0, .6));
        double apart = a.position().distanceTo(b.position());
        try {
            aim(p, a.getBoundingBox().getCenter());
            h.assertTrue(KnockHeads.first(p) == a && KnockHeads.partner(p, a) == b, "The aimed foe and the one nearest it are taken");
            cast(h, p, KNOCK_HEADS);
            h.assertTrue(KnockHeads.running(p) && TelekinesisService.isHeld(a) && TelekinesisService.isHeld(b),
                    "Both are in the two hands, held against every other controller");
        } catch (RuntimeException e) { clearBlocks(h, blocks); cleanup(p, a, b); throw e; }
        h.runAfterDelay(KNOCK_HIT - 2, () -> {
            try {
                h.assertTrue(a.getHealth() == 100 && b.getHealth() == 100, "Nothing lands before the beat (the ring is still filling)");
                h.assertTrue(a.position().distanceTo(b.position()) < apart - .2, "The two are being driven together");
            } catch (RuntimeException e) { clearBlocks(h, blocks); cleanup(p, a, b); throw e; }
        });
        h.runAfterDelay(KNOCK_HIT + 3, () -> {
            try {
                h.assertTrue(a.getHealth() < 100 && b.getHealth() < 100, "Both heads are knocked");
                h.assertTrue(a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && b.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Both reel");
                h.assertFalse(KnockHeads.running(p) || KnockHeads.holds(a) || KnockHeads.holds(b), "The hands let go after the hit");
                h.succeed();
            } finally { clearBlocks(h, blocks); cleanup(p, a, b); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "kinetic.actives_haul_wall", timeoutTicks = 60)
    public static void handOverHandHaulsYouToAWallYouClingToAndSpringFrom(GameTestHelper h) {
        var p = player(h, HAUL);
        BlockPos wallAt = p.blockPosition().offset(0, 0, 5);
        var blocks = wall(h, wallAt, 1, 4);
        Vec3 grip = new Vec3(p.getX(), p.getEyeY(), wallAt.getZ());
        try {
            aim(p, grip);
            var hold = HandOverHand.aim(p);
            h.assertTrue(hold != null && hold.foe() == null && hold.cling() && hold.normal().z < -.9, "The hand grips the wall's face");
            cast(h, p, HAUL);
            h.assertTrue(HandOverHand.hauling(p), "You are on the far hand");
        } catch (RuntimeException e) { clearBlocks(h, blocks); cleanup(p); throw e; }
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(p.getDeltaMovement().z > .3 && p.getDeltaMovement().length() <= HAUL_SPEED + .1,
                        "The hand hauls you toward the wall, under the speed a motion packet can carry");
                // A fake player is not moved by its velocity: set it where the haul would bring it.
                p.setPos(new Vec3(p.getX(), grip.y - 1.2, wallAt.getZ() - p.getBbWidth() * .5 - .05));
            } catch (RuntimeException e) { clearBlocks(h, blocks); cleanup(p); throw e; }
        });
        h.runAfterDelay(5, () -> {
            try {
                h.assertTrue(HandOverHand.clinging(p), "Arrived at the wall, you cling to it");
                h.assertTrue(HandOverHand.vault(p) && p.getDeltaMovement().y > .5, "The free second press springs you up and on");
                h.assertFalse(HandOverHand.hauling(p) || HandOverHand.clinging(p), "The hand has let go");
                h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "You come down gently");
                h.succeed();
            } finally { clearBlocks(h, blocks); cleanup(p); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "kinetic.actives_haul_foe", timeoutTicks = 60)
    public static void handOverHandHaulsYouToAFoeAndArrivesWithAPalm(GameTestHelper h) {
        var p = player(h, HAUL);
        var foe = target(h, p.position().add(0, 0, 7));
        try {
            aim(p, foe.getBoundingBox().getCenter());
            var hold = HandOverHand.aim(p);
            h.assertTrue(hold != null && hold.foe() == foe, "The hand takes hold of the foe in your sights");
            cast(h, p, HAUL);
        } catch (RuntimeException e) { cleanup(p, foe); throw e; }
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(foe.getHealth() == 100 && HandOverHand.hauling(p), "On the way, nothing has landed");
                p.setPos(foe.position().add(0, 0, -1.2));
            } catch (RuntimeException e) { cleanup(p, foe); throw e; }
        });
        h.runAfterDelay(5, () -> {
            try {
                h.assertTrue(foe.getHealth() < 100, "You arrive with a palm");
                h.assertTrue(foe.getDeltaMovement().z > .5, "The foe is knocked on along your way");
                h.assertFalse(HandOverHand.hauling(p), "The hand lets go on arrival");
                h.succeed();
            } finally { cleanup(p, foe); }
        });
    }
}
