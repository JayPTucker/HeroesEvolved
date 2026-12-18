package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

/**
 * December 18, 2026: bosses scale with "the amount of hearts" a player has, and gear never carries a fight. Sylar's
 * Collection blows send a share past armour as what he took from others, grow with the target's hearts, and his heavy
 * ones take a share of a big pool (combat/BossGear). The Wither's and the End's are in their own tests.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarGearGameTests {

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "GearTester")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        p.setPos(h.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    /** What one blow takes from a player healed to full. */
    private static float dealt(ServerPlayer p, Runnable blow) {
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        blow.run();
        return p.getMaxHealth() - p.getHealth();
    }

    /** Armour as good as a full set of netherite (a test player isn't ticked, so worn armour would never count). */
    private static void netherite(ServerPlayer p, boolean on) {
        p.getAttribute(Attributes.ARMOR).setBaseValue(on ? 20 : 0);
        p.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(on ? 12 : 0);
    }

    @GameTest(template = "rewind_empty", batch = "sylar.gear")
    public static void hisCollectionBlowsGoPastArmourAndGrowWithHearts(GameTestHelper h) {
        ServerPlayer p = player(h);
        SylarEntity s = ModEntities.SYLAR.get().create(h.getLevel());
        s.setPos(h.absolutePos(new BlockPos(3, 2, 8)).getCenter());
        h.getLevel().addFreshEntity(s);
        try {
            s.begin(List.of(p), true);
            float bare = dealt(p, () -> s.hurtFoe(p, 10));
            h.assertTrue(bare > 0, "His blow lands (" + bare + ")");
            netherite(p, true);
            float armoured = dealt(p, () -> s.hurtFoe(p, 10));
            float met = dealt(p, () -> p.hurt(s.damageSources().mobAttack(s), bare));
            h.assertTrue(armoured >= bare * SylarEntity.PIERCE - .01F && armoured > met + .5F,
                    "A share of his blow goes past netherite (" + armoured + " of " + bare + "; armour alone left " + met + ")");
            netherite(p, false);
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
            float big = dealt(p, () -> s.hurtFoe(p, 10));
            h.assertTrue(Math.abs(BossGear.hearts(p) - 2) < 1e-4 && Math.abs(big - 2 * bare) < .6F,
                    "Four times the hearts, twice the blow (" + big + " against " + bare + ")");
            float heavy = dealt(p, () -> s.hurtFoe(p, 10, true));
            h.assertTrue(Math.abs(heavy - big - 80 * SylarEntity.HEAVY_SHARE) < .6F, "A heavy blow also takes a share of the pool (" + heavy + ")");
            h.assertTrue(BossGear.hearts(s) == 1, "Hearts count only for players");
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);
            h.assertTrue(BossGear.hearts(p) == BossGear.HEARTS_MAX, "...and up to a limit");
            h.succeed();
        } finally {
            s.discard();
        }
    }
}
