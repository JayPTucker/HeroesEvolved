package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.TestPlayers;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a supercharge does to whoever has it ({@link Supercharge}), and {@link StyleHits#stun}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SuperchargeGameTests {
    private static final int LASTS = 20;

    private static Mob foe(GameTestHelper h, LivingEntity near, float health) {
        Mob foe = EntityType.PILLAGER.create(h.getLevel());
        foe.setNoAi(true);
        foe.setPersistenceRequired();
        foe.moveTo(near.getX(), near.getY(), near.getZ() + 2, 180, 0);
        h.getLevel().addFreshEntity(foe);
        foe.setHealth(health);
        return foe;
    }

    /** A plain blow of 4 from {@code by}, so that no power's own punch adds to what is measured. */
    private static float blow(GameTestHelper h, LivingEntity by, LivingEntity foe) {
        float before = foe.getHealth();
        foe.invulnerableTime = 0;
        foe.hurt(new DamageSource(h.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC), by), 4);
        return before - foe.getHealth();
    }

    @GameTest(template = "rewind_empty", batch = "supercharge", timeoutTicks = 80)
    public static void aSuperchargeHitsHarderCostsLessReachesFartherAndEnds(GameTestHelper h) {
        ServerPlayer p = TestPlayers.hero(h, "charged", ModAbilities.PYROKINESIS_ID, 5, 0);
        Mob foe = foe(h, p, 20);
        h.assertTrue(Math.abs(blow(h, p, foe) - 4) < .01F && Supercharge.cost(p) == 1 && Supercharge.reach(p) == 1, "Before it, nothing is different");
        Supercharge.surge(p, LASTS);
        h.assertTrue(Supercharge.surged(p) && p.hasEffect(ModItems.SUPERCHARGED), "They are supercharged, and wear its icon");
        float dealt = blow(h, p, foe);
        h.assertTrue(Math.abs(dealt - 4 * Supercharge.DAMAGE) < .01F, "A blow of 4 lands as 5, got " + dealt);
        h.assertTrue(Supercharge.cost(p) == Supercharge.COST && Supercharge.cooldown(p) == Supercharge.COOLDOWN && Supercharge.drain(p) == Supercharge.DRAIN,
                "Moves cost less and come back sooner, and what they hold drains slower");
        h.assertTrue(Supercharge.reach(p) == 2, "And they reach twice as far");
        Supercharge.surge(p, LASTS / 2);
        h.runAfterDelay(LASTS - 3, () -> h.assertTrue(Supercharge.surged(p), "A shorter one never cuts a longer one short"));
        h.runAfterDelay(LASTS + 3, () -> {
            h.assertTrue(!Supercharge.surged(p) && !p.hasEffect(ModItems.SUPERCHARGED), "Then it is over");
            h.assertTrue(Math.abs(blow(h, p, foe) - 4) < .01F && Supercharge.cost(p) == 1, "And nothing of it stays");
            foe.discard();
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "supercharge", timeoutTicks = 60)
    public static void aMobCanBeSuperchargedAndDeathEndsIt(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, "watcher");
        Mob foe = foe(h, p, 20);
        Supercharge.surge(foe, 200);
        h.assertTrue(Supercharge.surged(foe), "Any living thing can be");
        foe.kill();
        h.assertTrue(!Supercharge.surged(foe), "It ends with them");
        h.succeed();
    }
}
