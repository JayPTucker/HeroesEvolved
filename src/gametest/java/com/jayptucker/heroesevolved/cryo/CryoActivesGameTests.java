package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cryokinesis's three actives of December 2026 (Frost Wheel, Floe Step, Permafrost) do what their cards say, and the
 * three passives they replaced are their moves' Rank III rewards.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryoActivesGameTests {
    private static final String POWER = "cryokinesis";

    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "cryo-actives")) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch); absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z); absMoveTo(x, y, z, getYRot(), getXRot());
            }
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0); p.yBodyRot = 0;
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.CRYOKINESIS_ID).unlock(ModAbilities.CRYOKINESIS_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.CRYOKINESIS_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static AbilityUseContext context(ServerPlayer p) { return new AbilityUseContext(p, ModAbilities.CRYOKINESIS_ID, 5, false); }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, BlockPos at) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true); mob.setPersistenceRequired();
        Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(at));
        mob.moveTo(feet.x, feet.y, feet.z, 180, 0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); mob.setHealth(100);
        mob.setOnGround(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** Stone under the whole template, its top at y 2 (where everyone stands). */
    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static void done(ServerPlayer p, Entity... others) {
        FrostWheel.forget(p); FloeStep.forget(p); Permafrost.forget(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "cryo.actives.tree")
    public static void thePassivesAreRankRewardsAndTheActivesHoldTheirSlots(GameTestHelper h) {
        String[][] moved = {
                {"cryokinesis_double_weave", "cryokinesis_rime_loom", "cryokinesis_frost_wheel", "frost_wheel"},
                {"cryokinesis_sterile_ice", "cryokinesis_stillheart", "cryokinesis_floe_step", "floe_step"},
                {"cryokinesis_long_winter", "cryokinesis_brittle_constellation", "cryokinesis_permafrost", "permafrost"}};
        for (String[] row : moved) {
            var perk = SkillCatalog.perk(row[0]);
            h.assertTrue(perk != null && perk.move().equals(row[1]) && perk.rank() == 3 && perk.power().equals(POWER),
                    row[0] + " is " + row[1] + "'s Rank III reward: " + perk);
            h.assertTrue(SkillCatalog.find(POWER, row[0]).isEmpty(), row[0] + " is no longer a tree node");
            var node = SkillCatalog.find(POWER, row[2]).orElse(null);
            h.assertTrue(node != null && node.active() && node.mechanic().equals(row[3]) && row[1].equals(node.prerequisite()),
                    row[2] + " is an active after " + row[1] + ": " + node);
            h.assertTrue(node.energy() > 0 && node.cooldown() > 0, row[2] + " is priced: " + node.energy() + " / " + node.cooldown());
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "cryo.actives.wheel", timeoutTicks = 100)
    public static void frostWheelCutsOnTheWayOutAndAgainOnTheWayBack(GameTestHelper h) {
        // The test's barrier wall stands ten blocks ahead, short of the wheel's sixteen: it turns the wheel early.
        var p = player(h, "cryokinesis_frost_wheel");
        var foe = mob(h, EntityType.PILLAGER, new BlockPos(3, 2, 6));
        var aside = mob(h, EntityType.PILLAGER, new BlockPos(9, 2, 6));
        float cut = FrostWheel.damage(5);
        try {
            h.assertTrue(ExpansionSkills.canUse(context(p), "frost_wheel") && ExpansionSkills.activate(context(p), "frost_wheel"),
                    "Frost Wheel forges a wheel on the palm");
            h.assertTrue(FrostWheel.flying(p) && !FrostWheel.canUse(p), "One wheel at a time");
            h.assertTrue(foe.getHealth() == 100, "Nothing is cut while it is forged");
        } catch (RuntimeException | AssertionError e) { done(p, foe, aside); throw e; }
        h.runAfterDelay(FrostWheel.FORGE + 3, () -> {
            try {
                float lost = 100 - foe.getHealth();
                h.assertTrue(Math.abs(lost - cut) < .1F, "One cut on the way out: " + lost + " (a cut is " + cut + ")");
                h.assertTrue(CryoService.frostAmount(foe) > 0, "and the cut builds Frost");
                h.assertTrue(FrostWheel.flying(p) && !FrostWheel.returning(p), "It is still flying out");
            } catch (RuntimeException | AssertionError e) { done(p, foe, aside); throw e; }
        });
        h.runAfterDelay(FrostWheel.FORGE + 10, () -> {
            try {
                // Sixteen blocks would take it till FORGE + 13; the wall is reached sooner.
                h.assertTrue(FrostWheel.returning(p), "A wall turns it back before its full flight");
            } catch (RuntimeException | AssertionError e) { done(p, foe, aside); throw e; }
        });
        h.runAfterDelay(60, () -> {
            try {
                float lost = 100 - foe.getHealth();
                h.assertTrue(Math.abs(lost - 2 * cut) < .1F, "A second cut on the way back: " + lost);
                h.assertTrue(!FrostWheel.flying(p), "and it is caught again");
                h.assertTrue(aside.getHealth() == 100, "A foe off its path is never cut");
                h.succeed();
            } finally { done(p, foe, aside); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.actives.wheel_recall", timeoutTicks = 60)
    public static void aSecondPressCallsTheFrostWheelHome(GameTestHelper h) {
        var p = player(h, "cryokinesis_frost_wheel");
        h.assertTrue(FrostWheel.start(p, 5), "The wheel is forged");
        h.runAfterDelay(FrostWheel.FORGE + 3, () -> {
            try {
                h.assertTrue(FrostWheel.flying(p) && !FrostWheel.returning(p), "Thrown, it flies out");
                h.assertTrue(CryoTechniqueService.followUp(context(p), "frost_wheel"), "A second press is taken, free");
                h.assertTrue(FrostWheel.returning(p), "and turns it for home at once");
            } catch (RuntimeException | AssertionError e) { done(p); throw e; }
        });
        h.runAfterDelay(FrostWheel.FORGE + 12, () -> {
            try {
                h.assertTrue(!FrostWheel.flying(p), "It is back in the hand long before a full flight would end");
                h.assertTrue(!CryoTechniqueService.followUp(context(p), "frost_wheel"), "With it caught, a press casts anew");
                h.succeed();
            } finally { done(p); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.actives.floe")
    public static void floeStepThrowsYouUpAndStepsTwiceMoreInTheAir(GameTestHelper h) {
        var p = player(h, "cryokinesis_floe_step");
        var below = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 2));
        var far = mob(h, EntityType.PILLAGER, new BlockPos(3, 2, 11));
        try {
            // A control: a fall from this height hurts this player.
            p.invulnerableTime = 0;
            p.causeFallDamage(12, 1, p.damageSources().fall());
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Without a floe, a long fall hurts");
            p.setHealth(p.getMaxHealth());
            h.assertTrue(ExpansionSkills.canUse(context(p), "floe_step") && ExpansionSkills.activate(context(p), "floe_step"),
                    "Floe Step forms a floe under your feet");
            h.assertTrue(Math.abs(p.getDeltaMovement().y - FloeStep.LIFT) < 1e-6, "and throws you up (about four blocks): " + p.getDeltaMovement());
            h.assertTrue(FloeStep.steps(p) == 1, "That is the first floe");
            h.assertTrue(CryoService.frostAmount(below) > 0, "The floe's shards chill a foe beside and below it");
            h.assertTrue(CryoService.frostAmount(far) == 0, "but not one out of reach");
            p.setOnGround(false);
            h.assertTrue(CryoTechniqueService.followUp(context(p), "floe_step"), "A press in the air kicks off a second floe");
            Vec3 kick = p.getDeltaMovement();
            h.assertTrue(kick.y > .7 && kick.z > .5, "toward where you look: " + kick);
            h.assertTrue(CryoTechniqueService.followUp(context(p), "floe_step") && FloeStep.steps(p) == 3, "and a third");
            h.assertTrue(!CryoTechniqueService.followUp(context(p), "floe_step"), "but no fourth");
            h.assertTrue(StyleMotion.cushioned(p), "The landing is cushioned");
            p.invulnerableTime = 0;
            p.causeFallDamage(12, 1, p.damageSources().fall());
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "so the same fall does nothing: " + p.getHealth());
            h.succeed();
        } finally { done(p, below, far); }
    }

    @GameTest(template = "rewind_empty", batch = "cryo.actives.permafrost", timeoutTicks = 120)
    public static void permafrostClosesOnWhoeverStaysAndHoldsTheirFeet(GameTestHelper h) {
        floor(h);
        var p = player(h, "cryokinesis_permafrost");
        var foe = mob(h, EntityType.PILLAGER, new BlockPos(3, 2, 10));
        var stepper = mob(h, EntityType.PILLAGER, new BlockPos(5, 2, 10));
        var boss = mob(h, EntityType.WITHER, new BlockPos(1, 2, 10));
        try {
            h.assertTrue(ExpansionSkills.canUse(context(p), "permafrost") && ExpansionSkills.activate(context(p), "permafrost"),
                    "Permafrost marks a ring round the foe you aim at");
            h.assertTrue(foe.getHealth() == 100 && !Permafrost.bound(foe), "Nothing happens until the ring closes");
            // One foe steps out of the ring it can see.
            Vec3 out = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(9, 2, 10)));
            stepper.teleportTo(out.x, out.y, out.z);
        } catch (RuntimeException | AssertionError e) { done(p, foe, stepper, boss); throw e; }
        h.runAfterDelay(Permafrost.CLOSE + 2, () -> {
            try {
                float lost = 100 - foe.getHealth();
                h.assertTrue(Math.abs(lost - Permafrost.DAMAGE) < .1F, "The foe that stayed is struck: " + lost);
                h.assertTrue(CryoService.frostAmount(foe) > 0, "and chilled");
                h.assertTrue(Permafrost.bound(foe) && foe.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0
                        && foe.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "and its feet are frozen to the ground");
                h.assertTrue(stepper.getHealth() == 100 && !Permafrost.bound(stepper), "The one that stepped out is untouched");
                h.assertTrue(boss.getHealth() < 100 && !Permafrost.bound(boss) && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0,
                        "A boss is struck but never held");
            } catch (RuntimeException | AssertionError e) { done(p, foe, stepper, boss); throw e; }
        });
        h.runAfterDelay(Permafrost.CLOSE + Permafrost.BIND + 3, () -> {
            try {
                h.assertTrue(!Permafrost.bound(foe) && foe.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0,
                        "After three seconds the ice lets go: " + foe.getAttributeValue(Attributes.MOVEMENT_SPEED));
                h.succeed();
            } finally { done(p, foe, stepper, boss); }
        });
    }
}
