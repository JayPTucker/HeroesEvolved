package com.jayptucker.heroesevolved.telepathy;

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
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Telepathy's three actives of December 2026: Own Worst Enemy, Saw It Coming and Daydream do what their cards say. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TelepathyActivesGameTests {
    private static ServerPlayer player(GameTestHelper h, String... nodes) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "mind-actives")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 2))));
        p.setYRot(0); p.setXRot(0); p.setYHeadRot(0);
        p.setGameMode(GameType.SURVIVAL);
        // A fresh player's three seconds of spawn protection never tick away for a fake one: clear them, or no blow lands.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TELEPATHY_ID).unlock(ModAbilities.TELEPATHY_ID));
        PlayerProgressionService.setLevel(p, 5); p.setOnGround(true);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.TELEPATHY_ID.toString(),
                new SkillTreeData.Build(15, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T mob = type.create(h.getLevel());
        mob.setPos(at); mob.setNoAi(true); mob.setPersistenceRequired();
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer p, Entity... others) {
        TelepathyService.stopAll(p);
        for (Entity e : others) if (e != null) e.discard();
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.actives.seize", timeoutTicks = 60)
    public static void ownWorstEnemyMakesAFoeStrikeItselfThreeTimes(GameTestHelper h) {
        var p = player(h, TelepathySkills.OWN_WORST_ENEMY);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 6));
        float full = foe.getHealth(), each = TelepathyGeometry.seizeDamage(4);
        try {
            h.assertTrue(OwnWorstEnemy.start(p, 4), "Own Worst Enemy seizes the enemy you aim at, six blocks off");
            h.assertTrue(foe.getHealth() == full, "The blow lands when the drawn fist arrives, not at the press");
            h.assertTrue(OwnWorstEnemy.running(p), "and the run waits for the next press");
        } catch (RuntimeException e) { done(p, foe); throw e; }
        h.runAfterDelay(TelepathyGeometry.SEIZE_LAND + 1, () -> {
            try {
                h.assertTrue(Math.abs(full - foe.getHealth() - each) < .1F, "One blow of its own: " + (full - foe.getHealth()));
                h.assertTrue(TelepathyFocus.focus(p, foe) >= TelepathyGeometry.SEIZE_FOCUS, "Each blow threads its mind: " + TelepathyFocus.focus(p, foe));
                h.assertTrue(!foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "The first blow leaves it on its feet");
                h.assertTrue(OwnWorstEnemy.next(p, 4) && OwnWorstEnemy.next(p, 4), "Two more presses make it strike itself again");
                h.assertTrue(!OwnWorstEnemy.running(p) && !OwnWorstEnemy.next(p, 4), "Then the run is over, and the key casts anew");
            } catch (RuntimeException e) { done(p, foe); throw e; }
            h.runAfterDelay(TelepathyGeometry.SEIZE_LAND + 1, () -> {
                try {
                    h.assertTrue(Math.abs(full - foe.getHealth() - 3 * each) < .1F, "Three blows in all: " + (full - foe.getHealth()));
                    h.assertTrue(TelepathyFocus.focus(p, foe) >= 3 * TelepathyGeometry.SEIZE_FOCUS, "Three threads deeper: " + TelepathyFocus.focus(p, foe));
                    var slow = foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    h.assertTrue(slow != null && slow.getAmplifier() == 3, "The third leaves it reeling: " + slow);
                    h.succeed();
                } finally { done(p, foe); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.actives.foresight")
    public static void sawItComingReadsTheFirstBlowAndLeavesTheStrikerOffBalance(GameTestHelper h) {
        var p = player(h, TelepathySkills.SAW_IT_COMING);
        var foe = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 3));
        var other = mob(h, EntityType.PILLAGER, p.position().add(2, 0, 3));
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Unread, a blow lands (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());
            h.assertTrue(SawItComing.canUse(p) && SawItComing.cast(p) && SawItComing.reading(p), "Saw It Coming opens your mind");
            h.assertTrue(!SawItComing.canUse(p), "and can't be opened twice at once");
            // A fall is nobody's thought: it lands, and the mind stays open.
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().fall(), 1);
            h.assertTrue(p.getHealth() < p.getMaxHealth() && SawItComing.reading(p), "A fall isn't read, and doesn't close it");
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 6);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "The first blow an enemy throws goes wide: " + p.getHealth());
            h.assertTrue(!SawItComing.reading(p), "Reading it closes the window");
            h.assertTrue(TelepathyFocus.focus(p, foe) >= TelepathyGeometry.FORESIGHT_FOCUS, "Whoever threw it is read to the bone: " + TelepathyFocus.focus(p, foe));
            h.assertTrue(TelepathySkills.disarmed(foe), "and left off balance, unable to strike");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe), 2);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Off balance, its next blow doesn't land either");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(other), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Only the first blow is read: another enemy's lands");
            h.succeed();
        } finally { done(p, foe, other); }
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.actives.daydream", timeoutTicks = 60)
    public static void daydreamHoldsAFoeSpreadsToItsNeighbourAndAHitWakesIt(GameTestHelper h) {
        var p = player(h, TelepathySkills.DAYDREAM);
        var dreamer = mob(h, EntityType.PILLAGER, p.position().add(0, 0, 5));
        var neighbour = mob(h, EntityType.PILLAGER, p.position().add(2, 0, 5));
        var apart = mob(h, EntityType.PILLAGER, p.position().add(-2, 0, 9));
        try {
            h.assertTrue(Daydream.cast(p) && Daydream.dreaming(dreamer), "Daydream reaches the enemy you aim at");
            var slow = dreamer.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(slow != null && slow.getAmplifier() >= 6, "It stands lost in the dream: " + slow);
            dreamer.setTarget(p);
            h.assertTrue(dreamer.getTarget() == null, "A dreamer can't take a target");
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(apart), 2);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "An enemy awake strikes (the test can hurt this player)");
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(dreamer), 4);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "A dreamer's blow doesn't land");
        } catch (RuntimeException e) { done(p, dreamer, neighbour, apart); throw e; }
        h.runAfterDelay(7, () -> {
            try {
                h.assertTrue(Daydream.dreaming(neighbour), "An enemy within three blocks drifts into the same dream");
                h.assertTrue(!Daydream.dreaming(apart), "One farther off stays awake");
                float before = dreamer.getHealth();
                dreamer.invulnerableTime = 0;
                dreamer.hurt(p.damageSources().indirectMagic(p, p), 2);
                h.assertTrue(Math.abs(before - dreamer.getHealth() - (2 + TelepathyGeometry.WAKE_DAMAGE)) < .1F,
                        "The blow that wakes a dreamer lands harder: " + (before - dreamer.getHealth()));
                h.assertTrue(!Daydream.dreaming(dreamer) && !dreamer.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and it is awake, free to move");
                before = dreamer.getHealth();
                dreamer.invulnerableTime = 0;
                dreamer.hurt(p.damageSources().indirectMagic(p, p), 2);
                h.assertTrue(Math.abs(before - dreamer.getHealth() - 2) < .1F, "Awake, a blow lands as it is: " + (before - dreamer.getHealth()));
                h.assertTrue(Daydream.dreaming(neighbour), "Waking one leaves the others dreaming");
                Daydream.forget(p);
                h.assertTrue(!Daydream.dreaming(neighbour), "The dream ends with its telepath");
                h.succeed();
            } finally { done(p, dreamer, neighbour, apart); }
        });
    }
}
