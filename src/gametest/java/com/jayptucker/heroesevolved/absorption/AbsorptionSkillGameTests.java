package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;

/**
 * Power Absorption's skill tree (December 2026): each hit lands on the tick its drawing says it arrives (never before),
 * what spends a held power needs one, and the passives change the numbers they promise.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AbsorptionSkillGameTests {
    private static final String POWER = "power_absorption";

    /** An absorber at Power Level 15 with these nodes learned, a full bar, facing +x. */
    private static ServerPlayer absorber(GameTestHelper h, String name, String... learned) {
        ServerPlayer p = AbsorptionGameTests.hero(h, name, ModAbilities.ABSORPTION_ID, 15, 0);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.ABSORPTION_ID.toString(),
                new SkillTreeData.Build(5, Set.of(learned), Map.of(), 0)));
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    /** A still pillager {@code ahead} blocks along +x (and {@code aside} along +z), full health. */
    private static Pillager foe(GameTestHelper h, ServerPlayer near, double ahead, double aside) {
        Pillager foe = EntityType.PILLAGER.create(h.getLevel());
        foe.setNoAi(true);
        foe.setPersistenceRequired();
        foe.moveTo(near.getX() + ahead, near.getY(), near.getZ() + aside, 90, 0);
        h.getLevel().addFreshEntity(foe);
        foe.setHealth(foe.getMaxHealth());
        return foe;
    }

    private static void aim(ServerPlayer p, Entity at) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, at.getBoundingBox().getCenter());
    }

    private static AbilityUseContext context(ServerPlayer p) { return new AbilityUseContext(p, ModAbilities.ABSORPTION_ID, 5, false); }

    private static AbilityAction action(String id) { return SkillCatalog.find(POWER, id).orElseThrow().action(); }

    private static boolean cast(ServerPlayer p, String id) {
        return action(id).canUse(context(p)) && action(id).activate(context(p)) == AbilityActivationResult.SUCCESS;
    }

    /** PvP as it was before a test here switched it on. Left on, every ally test after these finds no friends. */
    private static Boolean pvpBefore;

    private static void pvpOn(GameTestHelper h) {
        var server = h.getLevel().getServer();
        if (pvpBefore == null) pvpBefore = server.isPvpAllowed();
        server.setPvpAllowed(true);
    }

    private static void tidy(ServerPlayer... players) {
        if (pvpBefore != null && players.length > 0) {
            players[0].getServer().setPvpAllowed(pvpBefore);
            pvpBefore = null;
        }
        for (ServerPlayer p : players) {
            AbsorptionService.letGo(p, "let_go");
            AbsorptionService.release(p);
            CooldownService.reset(p, AbsorptionService.STEAL);
            PowerOwnershipTestSupport.release(p);
        }
    }

    /** Runs {@code check}, tidying everyone up if it fails. */
    private static void guarded(Runnable check, ServerPlayer... players) {
        try {
            check.run();
        } catch (RuntimeException | AssertionError e) {
            tidy(players);
            throw e;
        }
    }

    private static void done(GameTestHelper h, ServerPlayer[] players, Entity... foes) {
        for (Entity foe : foes) foe.discard();
        tidy(players);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.heartGripLandsAsTheHandCloses", timeoutTicks = 100)
    public static void heartGripLandsAsTheHandCloses(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-grip", AbsorptionSkills.HEART_GRIP);
        Pillager foe = foe(h, p, 6, 0);
        float full = foe.getHealth();
        aim(p, foe);
        guarded(() -> h.assertTrue(cast(p, AbsorptionSkills.HEART_GRIP), "Heart Grip reaches a foe in the crosshair six blocks off"), p);
        h.runAfterDelay(AbsorbGeometry.GRIP_LAND - 2, () -> guarded(() ->
                h.assertTrue(foe.getHealth() == full, "Nothing lands before the hand closes"), p));
        h.runAfterDelay(AbsorbGeometry.GRIP_LAND + 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() < full, "It lands as the hand closes");
            h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "And the foe is slowed hard");
            done(h, new ServerPlayer[]{p}, foe);
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.unleashNeedsAHeldPowerAndLandsAsItself", timeoutTicks = 100)
    public static void unleashNeedsAHeldPowerAndLandsAsItself(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-unleash", AbsorptionSkills.UNLEASH, AbsorptionSkills.OVERFLOW);
        ServerPlayer victim = AbsorptionGameTests.hero(h, "absorb-unleashed", ModAbilities.PYROKINESIS_ID, 6, -2);
        Pillager foe = foe(h, p, 8, 0);
        float full = foe.getHealth();
        pvpOn(h);
        aim(p, foe);
        guarded(() -> {
            h.assertFalse(action(AbsorptionSkills.UNLEASH).canUse(context(p)), "Holding nothing, there is nothing to throw");
            p.setHealth(10);
            float before = PlayerEnergyService.getEnergy(p);
            PlayerEnergyService.consumeUpTo(p, 40);
            float spent = PlayerEnergyService.getEnergy(p);
            h.assertTrue(AbsorptionService.takeAtOnce(p, victim), "It takes Pyrokinesis");
            h.assertTrue(p.getHealth() >= 10 + AbsorptionSkills.OVERFLOW_HEAL - .01F, "Overflow: taking it heals " + p.getHealth());
            h.assertTrue(PlayerEnergyService.getEnergy(p) >= Math.min(before, spent + AbsorptionSkills.OVERFLOW_STAMINA) - .01F,
                    "Overflow: and gives stamina back");
            aim(p, foe);
            h.assertTrue(cast(p, AbsorptionSkills.UNLEASH), "Unleash throws it at the foe in the crosshair");
        }, p, victim);
        h.runAfterDelay((int) AbsorbMotion.THROWN - 1, () -> guarded(() ->
                h.assertTrue(foe.getHealth() == full, "Nothing lands while it is still in the hand"), p, victim));
        h.runAfterDelay((int) AbsorbMotion.THROWN + AbsorbGeometry.unleashArrives(10) + 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() < full, "It lands");
            h.assertTrue(foe.getRemainingFireTicks() > 0, "As itself: thrown fire burns");
            h.assertTrue(ModAbilities.PYROKINESIS_ID.equals(AbsorptionService.held(p)), "And the absorber still holds it");
            done(h, new ServerPlayer[]{p, victim}, foe);
        }, p, victim));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.castOffLetsItAllGoAtOnceAndCleanBreakClearsTheWait", timeoutTicks = 100)
    public static void castOffLetsItAllGoAtOnceAndCleanBreakClearsTheWait(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-castoff", AbsorptionSkills.CAST_OFF, AbsorptionSkills.CLEAN_BREAK);
        ServerPlayer victim = AbsorptionGameTests.hero(h, "absorb-castoff-victim", ModAbilities.PHASING_ID, 6, -2);
        Pillager foe = foe(h, p, 3, 0);
        float full = foe.getHealth();
        pvpOn(h);
        guarded(() -> {
            h.assertFalse(action(AbsorptionSkills.CAST_OFF).canUse(context(p)), "Holding nothing, there is nothing to cast off");
            h.assertTrue(AbsorptionService.takeAtOnce(p, victim), "It takes Geokinesis");
            h.assertTrue(CooldownService.isOnCooldown(p, AbsorptionService.STEAL), "Taking starts the wait before the next");
            h.assertTrue(cast(p, AbsorptionSkills.CAST_OFF), "Cast Off starts");
        }, p, victim);
        h.runAfterDelay(AbsorbGeometry.CAST_OFF_LAND - 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() == full, "Nothing lands while the ring fills");
            h.assertTrue(ModAbilities.PHASING_ID.equals(AbsorptionService.held(p)), "And it is still held");
        }, p, victim));
        h.runAfterDelay(AbsorbGeometry.CAST_OFF_LAND + 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() < full, "It bursts out as the ring fills");
            h.assertTrue(AbsorptionService.held(p) == null && !AbsorptionService.taken(victim), "And the power goes home");
            h.assertFalse(CooldownService.isOnCooldown(p, AbsorptionService.STEAL), "Clean Break: the wait is cleared");
            done(h, new ServerPlayer[]{p, victim}, foe);
        }, p, victim));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.nullifyQuietsAPowerTheAbsorberCanStillDraw", timeoutTicks = 100)
    public static void nullifyQuietsAPowerTheAbsorberCanStillDraw(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-nullify", AbsorptionSkills.NULLIFY);
        Pillager foe = foe(h, p, 3, 0);
        GiftedMobs.bestow(foe, ModAbilities.CRYOKINESIS_ID, Rarity.RARE, false, Gift.Origin.GUARDIAN, null, null);
        // Read after the gift: a gifted body is sturdier than the plain pillager was.
        float full = foe.getHealth();
        aim(p, foe);
        guarded(() -> {
            h.assertTrue(MimicryService.imprintOf(p, foe) != null, "The foe has a power");
            h.assertTrue(cast(p, AbsorptionSkills.NULLIFY), "Nullify starts");
        }, p);
        h.runAfterDelay(AbsorbGeometry.NULLIFY_LAND - 1, () -> guarded(() ->
                h.assertFalse(Dampening.dampened(foe), "Nothing is quiet before the palm lands"), p));
        h.runAfterDelay(AbsorbGeometry.NULLIFY_LAND + 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() < full, "The palm lands");
            h.assertTrue(Dampening.dampened(foe), "And the foe's power is quiet");
            h.assertFalse(Dampening.dampened(foe, p), "But not to the one who quieted it");
            h.assertTrue(AbsorptionService.refusal(p, foe) == null, "Who can still draw it out: " + AbsorptionService.refusal(p, foe));
            done(h, new ServerPlayer[]{p}, foe);
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.stolenBreathHealsAsTheBreathsArrive", timeoutTicks = 100)
    public static void stolenBreathHealsAsTheBreathsArrive(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-breath", AbsorptionSkills.STOLEN_BREATH, AbsorptionSkills.DEEP_BREATH);
        Pillager a = foe(h, p, 3, 0), b = foe(h, p, 2, 3);
        float[] stamina = new float[1];
        guarded(() -> {
            p.setHealth(10);
            PlayerEnergyService.consumeUpTo(p, 40);
            stamina[0] = PlayerEnergyService.getEnergy(p);
            h.assertTrue(cast(p, AbsorptionSkills.STOLEN_BREATH), "Stolen Breath starts with foes near");
            h.assertTrue(a.hasEffect(MobEffects.WEAKNESS) && b.hasEffect(MobEffects.WEAKNESS)
                    && a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Every foe near is weakened and slowed");
        }, p);
        h.runAfterDelay(AbsorbGeometry.BREATH_ARRIVE - 2, () -> guarded(() ->
                h.assertTrue(p.getHealth() <= 10.01F, "No health back before the breaths arrive: " + p.getHealth()), p));
        h.runAfterDelay(AbsorbGeometry.BREATH_ARRIVE + 2, () -> guarded(() -> {
            float healed = p.getHealth() - 10;
            h.assertTrue(Math.abs(healed - 2 * AbsorptionSkills.BREATH_HEAL) < .01F, "Two breaths, 2 each: healed " + healed);
            h.assertTrue(PlayerEnergyService.getEnergy(p) >= stamina[0] + 2 * AbsorptionSkills.DEEP_BREATH_STAMINA - .01F,
                    "Deep Breath: stamina for each");
            done(h, new ServerPlayer[]{p}, a, b);
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.siphonBitesAndHealsAsTheBeadComesHome", timeoutTicks = 100)
    public static void siphonBitesAndHealsAsTheBeadComesHome(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-siphon", AbsorptionSkills.SIPHON);
        Pillager foe = foe(h, p, 4, 0);
        float full = foe.getHealth();
        guarded(() -> {
            p.setHealth(10);
            h.assertTrue(cast(p, AbsorptionSkills.SIPHON), "Siphon starts");
            h.assertFalse(action(AbsorptionSkills.SIPHON).canUse(context(p)), "One Siphon at a time");
        }, p);
        h.runAfterDelay(AbsorbGeometry.SIPHON_EVERY + AbsorbGeometry.BEAD_TRAVEL + 2, () -> guarded(() -> {
            h.assertTrue(foe.getHealth() < full, "It bites");
            h.assertTrue(p.getHealth() >= 10 + AbsorptionSkills.SIPHON_BITE - .01F, "And the bite comes home: " + p.getHealth());
            done(h, new ServerPlayer[]{p}, foe);
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.spareHeartSavesOnceAMinuteAndSendsThePowerHome")
    public static void spareHeartSavesOnceAMinuteAndSendsThePowerHome(GameTestHelper h) {
        ServerPlayer p = absorber(h, "absorb-spare", AbsorptionSkills.SPARE_HEART);
        ServerPlayer victim = AbsorptionGameTests.hero(h, "absorb-spare-victim", ModAbilities.TELEKINESIS_ID, 6, -2);
        pvpOn(h);
        try {
            LivingDeathEvent empty = new LivingDeathEvent(p, p.damageSources().generic());
            AbsorptionSkills.spareHeart(empty);
            h.assertFalse(empty.isCanceled(), "Holding nothing, there is no spare heart");
            h.assertTrue(AbsorptionService.takeAtOnce(p, victim), "It takes Telekinesis");
            LivingDeathEvent first = new LivingDeathEvent(p, p.damageSources().generic());
            AbsorptionSkills.spareHeart(first);
            h.assertTrue(first.isCanceled() && Math.abs(p.getHealth() - AbsorptionSkills.SPARE_HEALTH) < .01F,
                    "A killing blow leaves the absorber on 4: " + p.getHealth());
            h.assertTrue(AbsorptionService.held(p) == null && !AbsorptionService.taken(victim), "And the power goes home");
            CooldownService.reset(p, AbsorptionService.STEAL);
            h.assertTrue(AbsorptionService.takeAtOnce(p, victim), "It takes Telekinesis again");
            LivingDeathEvent second = new LivingDeathEvent(p, p.damageSources().generic());
            AbsorptionSkills.spareHeart(second);
            h.assertFalse(second.isCanceled(), "Only once a minute");
            h.succeed();
        } finally {
            tidy(p, victim);
        }
    }

    @GameTest(template = "rewind_empty", batch = "absorption.skill.theHandsPassivesChangeTheirNumbers")
    public static void theHandsPassivesChangeTheirNumbers(GameTestHelper h) {
        ServerPlayer plain = absorber(h, "absorb-plain");
        ServerPlayer learned = absorber(h, "absorb-learned", AbsorptionSkills.STEADY_HAND, AbsorptionSkills.FIRM_HOLD,
                AbsorptionSkills.MASTERED_THEFT);
        ServerPlayer victim = AbsorptionGameTests.hero(h, "absorb-theft-victim", ModAbilities.VIBE_ID, 6, 2);
        pvpOn(h);
        try {
            h.assertTrue(AbsorptionService.drawTicks(plain) == AbsorbGeometry.DRAW_TICKS
                    && AbsorptionService.drawTicks(learned) == AbsorbGeometry.STEADY_DRAW_TICKS, "Steady Hand: two seconds, not three");
            h.assertTrue(AbsorptionService.breakReach(plain) == AbsorptionService.BREAK_REACH
                    && AbsorptionService.breakReach(learned) == AbsorbGeometry.FIRM_BREAK_REACH, "Firm Hold: the thread reaches further");
            h.assertTrue(AbsorptionSkills.theftShare(learned) == 1, "Mastered Theft: nothing held, nothing cheaper");
            h.assertTrue(AbsorptionService.takeAtOnce(learned, victim), "It takes Vibe");
            h.assertTrue(AbsorptionSkills.theftShare(learned) == AbsorptionSkills.THEFT_SHARE
                    && AbsorptionSkills.theftShare(plain) == 1, "Mastered Theft: a held power's moves cost three quarters");
            h.succeed();
        } finally {
            tidy(plain, learned, victim);
        }
    }
}
