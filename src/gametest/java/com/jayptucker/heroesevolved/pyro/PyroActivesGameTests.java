package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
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

/** Pyrokinesis's three actives of December 2026: Flashover, Searing Glare and Wingbeat do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PyroActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "pyro-actives")) {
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
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PYROKINESIS_ID).unlock(ModAbilities.PYROKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.PYROKINESIS_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    /** A still pillager at {@code at}, looking along {@code yaw} (0 faces the player's way, 180 back at the player). */
    private static Mob mob(GameTestHelper h, Vec3 at, float yaw) {
        Mob mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true);
        mob.setYRot(yaw); mob.setYHeadRot(yaw); mob.setYBodyRot(yaw); mob.setXRot(0);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static long now(GameTestHelper h) { return h.getLevel().getServer().overworld().getGameTime(); }

    private static void done(ServerPlayer p, Entity... others) {
        PyroService.forget(p);
        StyleMotion.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "pyro.actives.flashover")
    public static void flashoverBurstsARingUnderEveryBurningFoe(GameTestHelper h) {
        var p = player(h, "pyrokinesis_flashover");
        Vec3 at = p.position().add(0, 0, 6);
        var burning = mob(h, at, 180);
        var beside = mob(h, at.add(1, 0, 0), 180);
        var stepper = mob(h, at.add(-1, 0, 0), 180);
        try {
            float full = burning.getHealth();
            // Control: the test can hurt it at all.
            burning.invulnerableTime = 0;
            burning.hurt(p.damageSources().playerAttack(p), 1);
            h.assertTrue(burning.getHealth() < full, "A blow lands on the pillager");
            burning.setHealth(full);
            // A pyrokinetic's blow may have set it alight: put it out for the refusal check.
            burning.clearFire();
            h.assertTrue(!burning.isOnFire() && !Flashover.cast(p, 4) && !Flashover.pending(p), "With nothing burning, Flashover is refused and nothing is spent");
            burning.setRemainingFireTicks(60);
            float expected = PyroGeometry.flashoverDamage(4, 60);
            h.assertTrue(Flashover.canUse(p) && Flashover.cast(p, 4) && Flashover.pending(p), "A burning foe in sight: Flashover marks it");
            h.assertTrue(burning.getHealth() == full && beside.getHealth() == full, "Nothing is hit until the ring bursts (telegraphed)");
            // One of them steps out of the ring before it bursts.
            stepper.teleportTo(at.x - 5, at.y, at.z);
            Flashover.tick(now(h) + PyroGeometry.FLASHOVER_WARNING);
            h.assertTrue(!Flashover.pending(p), "The ring has burst");
            h.assertTrue(Math.abs(full - burning.getHealth() - expected) < .1F, "The burning foe takes 2 + tier + its burn left: "
                    + (full - burning.getHealth()) + " vs " + expected);
            h.assertTrue(Math.abs(full - beside.getHealth() - expected) < .1F, "So does a foe standing in its ring: " + (full - beside.getHealth()));
            h.assertTrue(beside.isOnFire(), "and it is left burning");
            h.assertTrue(stepper.getHealth() == full, "A foe that stepped out of the ring is spared");
            h.succeed();
        } finally { done(p, burning, beside, stepper); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.actives.glare")
    public static void searingGlareSearsAndBlindsTheFoesFacingYou(GameTestHelper h) {
        var p = player(h, "pyrokinesis_searing_glare");
        var facing = mob(h, p.position().add(0, 0, 6), 180);
        var turned = mob(h, p.position().add(2, 0, 6), 0);
        var behind = mob(h, p.position().add(0, 0, -6), 0);
        try {
            float full = facing.getHealth(), expected = PyroGeometry.glareDamage(3);
            facing.setTarget(p);
            h.assertTrue(facing.getTarget() == p, "Before the glare, the foe can take a target");
            h.assertTrue(SearingGlare.canUse(p) && SearingGlare.cast(p, 3) && SearingGlare.gathering(p), "Searing Glare gathers between the palms");
            h.assertTrue(facing.getHealth() == full, "Nothing is seared until the light breaks");
            SearingGlare.tick(now(h) + PyroGeometry.GLARE_WINDUP);
            h.assertTrue(!SearingGlare.gathering(p), "The light has broken");
            h.assertTrue(Math.abs(full - facing.getHealth() - expected) < .1F, "A foe facing you is seared: " + (full - facing.getHealth()) + " vs " + expected);
            h.assertTrue(facing.isOnFire() && facing.hasEffect(MobEffects.BLINDNESS) && SearingGlare.dazzled(facing), "and burns, blinded");
            h.assertTrue(facing.getTarget() == null, "It loses its target");
            facing.setTarget(p);
            h.assertTrue(facing.getTarget() == null, "and can't take one while it is blinded");
            h.assertTrue(turned.getHealth() == full && !SearingGlare.dazzled(turned), "A foe looking away is spared");
            h.assertTrue(behind.getHealth() == full && !SearingGlare.dazzled(behind), "A foe behind you is spared");
            h.succeed();
        } finally { done(p, facing, turned, behind); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.actives.wingbeat")
    public static void wingbeatThrowsYouUpAndBurstsTheGroundYouLeft(GameTestHelper h) {
        var p = player(h, "pyrokinesis_wingbeat");
        var near = mob(h, p.position().add(0, 0, 2), 180);
        var far = mob(h, p.position().add(0, 0, 6), 180);
        var tall = player(h, "pyrokinesis_wingbeat", "pyrokinesis_pillar_of_flame");
        try {
            float full = near.getHealth(), expected = PyroGeometry.wingDamage(4);
            h.assertTrue(Wingbeat.canUse(p) && Wingbeat.cast(p, 4) && Wingbeat.drifting(p), "Wingbeat beats once");
            h.assertTrue(p.getDeltaMovement().y > .9, "and throws you up: " + p.getDeltaMovement());
            h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING) && StyleMotion.cushioned(p), "You drift down slowly, your landing cushioned");
            h.assertTrue(near.getHealth() == full, "Nothing is hit until the ring bursts (telegraphed)");
            Wingbeat.tick(now(h) + PyroGeometry.WING_WARNING);
            h.assertTrue(Math.abs(full - near.getHealth() - expected) < .1F, "A foe in the ring is burned: " + (full - near.getHealth()) + " vs " + expected);
            h.assertTrue(near.isOnFire() && near.getDeltaMovement().z > .3, "set burning and thrown out: " + near.getDeltaMovement());
            h.assertTrue(far.getHealth() == full, "A foe outside the ring is untouched");
            p.setOnGround(false);
            h.assertTrue(Wingbeat.again(p) && p.getDeltaMovement().y > .6, "A second press in the air beats again: " + p.getDeltaMovement());
            h.assertTrue(!Wingbeat.again(p), "Only once");
            h.assertTrue(Wingbeat.cast(tall, 4) && tall.getDeltaMovement().y > PyroGeometry.WING_LIFT * 1.1,
                    "Pillar of Flame throws you higher: " + tall.getDeltaMovement());
            h.succeed();
        } finally { done(p, near, far); done(tall); }
    }
}
