package com.jayptucker.heroesevolved.shapeshift;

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

/** Shapeshifting's three actives of December 2026: Empty Skin, Feral Hand and Pecking Order do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShapeshiftActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String name, BlockPos at, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(at)));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SHAPESHIFTING_ID).unlock(ModAbilities.SHAPESHIFTING_ID));
        PlayerProgressionService.setLevel(p, 3); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SHAPESHIFTING_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        return player(h, "shape-actives", new BlockPos(3, 2, 2), nodes);
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at, float yaw) {
        T mob = type.create(h.getLevel());
        mob.moveTo(at.x, at.y, at.z, yaw, 0);
        mob.setYHeadRot(yaw); mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer p, Entity... others) {
        ShapeshiftService.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.actives.skin")
    public static void emptySkinTakesTheBlowAndStepsOutBehindTheAttacker(GameTestHelper h) {
        var p = player(h, ShapeshiftSkills.EMPTY_SKIN);
        // Facing you (yaw 180 looks back along -z), so behind it is the far side.
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 3), 180);
        var hunter = mob(h, EntityType.PILLAGER, p.position().add(2, 0, 5), 180);
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Without the skin, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());
            hunter.setTarget(p);
            h.assertTrue(EmptySkin.start(p) && EmptySkin.waiting(p), "Empty Skin hangs loose, waiting for a blow");
            float health = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 6);
            h.assertTrue(p.getHealth() == health, "The blow lands in the empty skin: " + p.getHealth());
            h.assertTrue(!EmptySkin.waiting(p), "and the skin is spent");
            h.assertTrue(ShapeshiftTricks.cowed(foe), "The attacker is left confused");
            h.assertTrue(p.getZ() > foe.getZ() && p.distanceTo(foe) < 3, "You step out behind it: " + p.position() + " vs " + foe.position());
            h.assertTrue(hunter.getTarget() == null, "Whatever was hunting you has lost you");
            float again = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(hunter), 2);
            h.assertTrue(p.getHealth() < again, "Only one blow: the next lands");
            h.succeed();
        } finally { done(p, foe, hunter); }
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.actives.feral")
    public static void feralHandRakesGoresAndBites(GameTestHelper h) {
        var p = player(h, ShapeshiftSkills.FERAL_HAND);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 2.5), 180);
        try {
            float full = foe.getHealth(), each = ShapeshiftGeometry.feralDamage(3);
            h.assertTrue(FeralHand.start(p, 3), "Feral Hand rakes the enemy you aim at");
            h.assertTrue(Math.abs(full - foe.getHealth() - each) < .1F, "One strike: " + (full - foe.getHealth()));
            h.assertTrue(FeralHand.running(p), "and waits for the next press");
            h.assertTrue(FeralHand.next(p, 3), "The second press gores it");
            h.assertTrue(Math.abs(full - foe.getHealth() - 2 * each) < .1F, "Two strikes: " + (full - foe.getHealth()));
            h.assertTrue(foe.getDeltaMovement().z > .5, "and the horn throws it back: " + foe.getDeltaMovement());
            foe.setDeltaMovement(Vec3.ZERO);
            h.assertTrue(FeralHand.next(p, 3), "The third bites");
            h.assertTrue(Math.abs(full - foe.getHealth() - 3 * each) < .1F, "Three strikes in all: " + (full - foe.getHealth()));
            h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and the jaw holds it");
            h.assertTrue(!FeralHand.running(p) && !FeralHand.next(p, 3), "Then the run is over, and the key casts anew");
            h.succeed();
        } finally { done(p, foe); }
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.actives.peck", timeoutTicks = 60)
    public static void peckingOrderMakesAChickenOfAFoeUntilItIsHurt(GameTestHelper h) {
        var p = player(h, ShapeshiftSkills.PECKING_ORDER);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 5), 180);
        var other = player(h, "shape-actives-other", new BlockPos(6, 2, 2));
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(foe), 2);
        h.assertTrue(p.getHealth() < p.getMaxHealth(), "Before the plates, its blows land (the test can hurt this player)");
        p.setHealth(p.getMaxHealth());
        h.assertTrue(PeckingOrder.cast(p), "Pecking Order throws the plates at the enemy you aim at");
        h.assertTrue(!PeckingOrder.pecked(foe), "They are still in the air");
        h.runAfterDelay(ShapeshiftGeometry.PECK_FLIGHT + 2, () -> {
            try {
                h.assertTrue(PeckingOrder.pecked(foe), "As they land, it is a chicken");
                h.assertTrue(ShapeshiftTricks.cowed(foe) && foe.getTarget() == null, "with no target");
                float health = p.getHealth();
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(foe), 4);
                h.assertTrue(p.getHealth() == health, "and no blow that lands");
                foe.invulnerableTime = 0;
                foe.hurt(p.damageSources().playerAttack(p), 1);
                h.assertTrue(!PeckingOrder.pecked(foe) && !ShapeshiftTricks.cowed(foe), "Any hurt breaks the shape");
                // A player is never changed, only confused.
                PeckingOrder.land(other);
                h.assertTrue(!PeckingOrder.pecked(other) && ShapeshiftTricks.cowed(other), "A player is only confused");
                h.succeed();
            } finally { done(p, foe); ShapeshiftTricks.calm(other); }
        });
    }
}
