package com.jayptucker.heroesevolved.energy;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Over-exertion ({@link OverexertionService}): a held power past an empty bar keeps going and costs a heart and a half
 * at a time, quicker the longer it is held, until it is let go; it never takes health below one heart, and reaching that
 * the body gives out (the power ends, and no power can be used until the player comes to).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OverexertionGameTests {
    private static final String ID = "test_overexert";

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "overexert")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        var power = ModAbilities.TIME_MANIPULATION_ID;
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.PLAYER_UNLIMITED_ENERGY, false);
        PlayerProgressionService.setPowerLevel(p, 6);
        p.setHealth(p.getMaxHealth());
        try {
            // A fake player is never ticked, so its spawn protection would last for ever.
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        return p;
    }

    private static void emptyBar(ServerPlayer p) {
        PlayerEnergyService.drain(p, PlayerEnergyService.getStamina(p));
    }

    private static void cleanup(ServerPlayer p) {
        StaminaDrain.forget(p);
        OverexertionService.forget(p);
        PlayerEnergyService.forget(p);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "overexert.held")
    public static void aHeldPowerPastEmptyCostsHalfHeartsFasterUntilTheBodyGivesOut(GameTestHelper h) {
        ServerPlayer p = player(h);
        AtomicBoolean ended = new AtomicBoolean();
        emptyBar(p);
        StaminaDrain.start(p, ID, 10, false, () -> ended.set(true));
        h.assertTrue(OverexertionService.gap(0) == 30 && OverexertionService.gap(1) == 26 && OverexertionService.gap(2) == 22
                && OverexertionService.gap(40) == 8, "The strains come quicker each time, never closer than 8 ticks");
        // The first strain lands about 30 ticks after the bar empties, the next 26 later, then 22.
        h.runAfterDelay(40, () -> {
            h.assertTrue(StaminaDrain.active(p, ID) && !ended.get(), "An empty bar no longer ends a held power");
            h.assertTrue(OverexertionService.straining(p), "It strains instead");
            h.assertTrue(p.getHealth() == p.getMaxHealth() - OverexertionService.HIT, "A heart and a half after the first strain, got " + p.getHealth());
            h.assertTrue(p.getLastDamageSource() != null && p.getLastDamageSource().is(OverexertionService.DAMAGE),
                    "Paid as over-exertion, nobody's blow");
            h.assertTrue(PlayerEnergyService.currentRegeneration(p, p.level().getGameTime()) == 0,
                    "No stamina comes back while the body is paying");
            var weak = p.getEffect(MobEffects.WEAKNESS);
            h.assertTrue(weak != null && weak.getAmplifier() == 1 && weak.getDuration() > 20 * 25,
                    "Each strain leaves Weakness II for about 30 seconds, got " + weak);
        });
        h.runAfterDelay(70, () -> h.assertTrue(p.getHealth() == p.getMaxHealth() - 2 * OverexertionService.HIT,
                "The second strain came quicker, got " + p.getHealth()));
        h.runAfterDelay(72, () -> p.setHealth(3));
        // The third strain (22 ticks after the second, near tick 78) takes the last health above one heart.
        h.runAfterDelay(110, () -> {
            try {
                h.assertTrue(p.isAlive() && p.getHealth() == OverexertionService.FLOOR,
                        "Over-exertion never takes health below one heart, got " + p.getHealth());
                h.assertTrue(OverexertionService.collapsed(p), "Reaching it, the body gives out");
                h.assertTrue(ended.get() && !StaminaDrain.active(p, ID), "And the held power ends");
                h.assertTrue(!PowerRules.canAct(p) && OverexertionService.drain(p, 0) == false,
                        "No power can be used while collapsed");
                h.assertTrue(p.hasEffect(MobEffects.BLINDNESS), "Blind while down");
                OverexertionService.wake(p);
                h.assertTrue(!OverexertionService.collapsed(p) && PowerRules.canAct(p) && !p.hasEffect(MobEffects.BLINDNESS)
                        && p.hasEffect(MobEffects.WEAKNESS), "Coming to: sight back, powers back, weak for a while");
                h.succeed();
            } finally { cleanup(p); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "overexert.heal")
    public static void nothingElseCanKeepTheBodyFromPaying(GameTestHelper h) {
        ServerPlayer p = player(h);
        // Another mod that cancels every blow to this player, and a golden apple's hearts.
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> shield =
                e -> { if (e.getEntity() == p) e.setCanceled(true); };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(shield);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
        h.assertTrue(p.getAbsorptionAmount() == 4, "Two absorption hearts to start");
        emptyBar(p);
        StaminaDrain.start(p, ID, 10, false, () -> {});
        h.runAfterDelay(10, () -> {
            float before = p.getHealth();
            p.heal(6);
            h.assertTrue(p.getHealth() == before, "No heal lands while straining, got " + p.getHealth());
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(p.getHealth() == p.getMaxHealth() - OverexertionService.HIT,
                    "A cancelled blow still costs the strain, got " + p.getHealth());
            h.assertTrue(p.getAbsorptionAmount() == 4, "Absorption hearts don't soak it");
            p.setHealth(p.getMaxHealth());
        });
        h.runAfterDelay(42, () -> h.assertTrue(p.getHealth() == p.getMaxHealth() - OverexertionService.HIT,
                "Health set straight back up is held down, got " + p.getHealth()));
        h.runAfterDelay(44, () -> StaminaDrain.stop(p, ID));
        h.runAfterDelay(44 + OverexertionService.GRACE + 4, () -> {
            try {
                h.assertTrue(!OverexertionService.straining(p), "Let go");
                p.heal(OverexertionService.HIT);
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "Once the strain is over, healing works again");
                h.succeed();
            } finally {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(shield);
                cleanup(p);
            }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 160, batch = "overexert.release")
    public static void lettingGoEndsTheStrain(GameTestHelper h) {
        ServerPlayer p = player(h);
        emptyBar(p);
        StaminaDrain.start(p, ID, 10, false, () -> {});
        h.runAfterDelay(40, () -> {
            h.assertTrue(p.getHealth() == p.getMaxHealth() - OverexertionService.HIT, "One strain, got " + p.getHealth());
            StaminaDrain.stop(p, ID);
        });
        h.runAfterDelay(40 + OverexertionService.GRACE + 4, () -> h.assertTrue(!OverexertionService.straining(p),
                "Let go, the strain is over"));
        h.runAfterDelay(140, () -> {
            try {
                h.assertTrue(p.getHealth() == p.getMaxHealth() - OverexertionService.HIT, "And it costs nothing more, got " + p.getHealth());
                h.assertTrue(PlayerEnergyService.currentRegeneration(p, p.level().getGameTime()) > 0, "Stamina recovers again");
                h.succeed();
            } finally { cleanup(p); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "overexert.upkeep")
    public static void upkeepThatIsNotAPowerStillEndsAtAnEmptyBar(GameTestHelper h) {
        ServerPlayer p = player(h);
        AtomicBoolean ended = new AtomicBoolean();
        emptyBar(p);
        StaminaDrain.start(p, ID, 10, false, false, () -> ended.set(true));
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(ended.get() && !StaminaDrain.active(p, ID) && !OverexertionService.straining(p),
                        "A conjured coat's upkeep simply drops at an empty bar");
                h.succeed();
            } finally { cleanup(p); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "overexert.tap")
    public static void aMoveYouCantAffordNeverKillsEither(GameTestHelper h) {
        ServerPlayer p = player(h);
        try {
            emptyBar(p);
            p.setHealth(4);
            OverexertionService.apply(p, 200);
            h.assertTrue(p.isAlive() && p.getHealth() == OverexertionService.FLOOR,
                    "A price past one heart stops there, got " + p.getHealth());
            h.assertTrue(OverexertionService.collapsed(p), "And knocks the player out instead");
            h.succeed();
        } finally { cleanup(p); }
    }
}
