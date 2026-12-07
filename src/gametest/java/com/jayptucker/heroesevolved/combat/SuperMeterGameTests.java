package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * The Super meter ({@link SuperMeter}): a class's Ultimate waits on a full meter instead of a cooldown and spends it
 * all; each class fills it from its own part in a fight; and the Super grows with the power's level.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SuperMeterGameTests {

    @GameTest(template = "rewind_empty", batch = "super.key", timeoutTicks = 400)
    public static void theSuperKeyWaitsOnAFullMeterAndSpendsAllOfIt(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_sunfall"), "Offense chosen");
        Pillager foe = pillager(h, p, 3.5);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        SuperMeter.set(p, 60);
        float stamina = (float) PlayerEnergyService.getStamina(p);
        h.assertFalse(AbilityUseService.activateKey(p, Loadout.SUPER, false) == AbilityUseResult.SUCCESS, "A Super at 60% won't cast");
        h.assertFalse(Ultimates.running(p), "Nothing plays");
        SuperMeter.set(p, SuperMeter.FULL);
        try {
            h.assertTrue(AbilityUseService.activateKey(p, Loadout.SUPER, false) == AbilityUseResult.SUCCESS, "A full meter casts it");
            h.assertTrue(Ultimates.running(p) && "sunfall".equals(Ultimates.run(p).mechanic), "Sunfall plays");
            h.assertTrue(SuperMeter.charge(p) == 0, "The whole meter is spent: " + SuperMeter.charge(p));
            h.assertTrue(Math.abs(PlayerEnergyService.getStamina(p) - stamina) < 1e-3, "A Super costs no stamina");
            h.assertTrue(Ultimates.run(p).rank == SuperMeter.rank(p), "It plays at the caster's rank");
            foe.hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(SuperMeter.charge(p) == 0, "Nothing fills while it plays");
        } finally {
            Ultimates.stop(p);
        }
        foe.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.offense")
    public static void offenseFillsFromDamageAndAFoePaysOnlyItsHealth(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        Zombie zombie = zombie(h, p, 3);
        zombie.hurt(p.damageSources().playerAttack(p), 6);
        h.assertTrue(SuperMeter.charge(p) == 0, "No class, no meter");
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_sunfall"), "Offense chosen");
        zombie.invulnerableTime = 0;
        float before = zombie.getHealth();
        zombie.hurt(p.damageSources().playerAttack(p), 6);
        float dealt = before - zombie.getHealth();
        h.assertTrue(dealt > 0 && Math.abs(SuperMeter.charge(p) - dealt * SuperMeter.DEALT_OFFENSE) < .01F,
                "Offense fills " + SuperMeter.DEALT_OFFENSE + " a point dealt: dealt " + dealt + ", meter " + SuperMeter.charge(p));
        // A captive healed over and over pays nothing more than its health.
        for (int i = 0; i < 12; i++) {
            zombie.invulnerableTime = 0;
            zombie.setHealth(zombie.getMaxHealth());
            zombie.hurt(p.damageSources().playerAttack(p), 6);
        }
        float most = (zombie.getMaxHealth() + .01F) * SuperMeter.DEALT_OFFENSE;
        h.assertTrue(SuperMeter.charge(p) <= most, "A foe pays at most its maximum health: " + SuperMeter.charge(p) + " > " + most);
        zombie.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.defense")
    public static void defenseFillsFromBlowsItTakes(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_ember_shroud"), "Defense chosen");
        Zombie zombie = zombie(h, p, 2);
        p.hurt(p.damageSources().mobAttack(zombie), 5);
        // Defense's perk takes an eighth off first; the meter counts the blow as it arrives, before armour.
        float expected = 5 * .88F * SuperMeter.TAKEN_DEFENSE;
        h.assertTrue(Math.abs(SuperMeter.charge(p) - expected) < .05F, "Defense fills " + SuperMeter.TAKEN_DEFENSE
                + " a point taken: " + SuperMeter.charge(p) + " (expected " + expected + ")");
        zombie.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.support")
    public static void supportFillsFromHealingAndGuardingFriends(GameTestHelper h) {
        ServerPlayer support = player(h, ModAbilities.PYROKINESIS_ID);
        ServerPlayer friend = player(h, ModAbilities.PYROKINESIS_ID);
        friend.setPos(support.position().add(2, 0, 0));
        var board = support.getScoreboard();
        var team = board.addPlayerTeam("super-" + UUID.randomUUID().toString().substring(0, 8));
        board.addPlayerToTeam(support.getScoreboardName(), team);
        board.addPlayerToTeam(friend.getScoreboardName(), team);
        h.assertTrue(SkillTreeService.purchase(support, "pyrokinesis_hearthfire"), "Support chosen");
        Zombie zombie = zombie(h, friend, 2);
        // Test players are not in the level's player list, so the events can't find the Support near the friend:
        // the blow and the heal are real, and the Support is credited the way the events credit every player near.
        friend.hurt(friend.damageSources().mobAttack(zombie), 6);
        SuperMeter.guarded(support, friend, zombie, 6);
        float guarded = SuperMeter.charge(support);
        h.assertTrue(Math.abs(guarded - 6 * SuperMeter.GUARDED_SUPPORT) < .05F, "A blow on a friend near you fills a Support: " + guarded);
        SuperMeter.guarded(support, friend, support, 6);
        h.assertTrue(SuperMeter.charge(support) == guarded, "A friend's own blow on a friend is not a fight");
        float missing = friend.getMaxHealth() - friend.getHealth();
        SuperMeter.healed(support, friend, 4);
        float healed = SuperMeter.charge(support) - guarded;
        h.assertTrue(missing > 0 && Math.abs(healed - Math.min(4, missing) * SuperMeter.HEALED_SUPPORT) < .05F, "Healing a hurt friend fills it more: " + healed);
        float now = SuperMeter.charge(support);
        friend.setHealth(friend.getMaxHealth());
        SuperMeter.healed(support, friend, 4);
        h.assertTrue(SuperMeter.charge(support) == now, "Healing a friend at full health counts for nothing");
        friend.setPos(support.position().add(40, 0, 0));
        friend.setHealth(4);
        SuperMeter.healed(support, friend, 4);
        h.assertTrue(SuperMeter.charge(support) == now, "nor does healing a friend far away");
        board.removePlayerTeam(team);
        zombie.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.ranks")
    public static void theSuperGrowsWithThePower(GameTestHelper h) {
        // 1.2: the Super opens at 15 and has five Super Levels, each needing a Power Level and casts of the Ultimate.
        h.assertTrue(SuperMeter.UNLOCK == 15 && SuperMeter.rank(14, 100) == 0, "Locked until Power Level 15, however often cast");
        h.assertTrue(SuperMeter.rank(15, 0) == 1 && SuperMeter.rank(19, 2) == 1, "Level I at 15; the next needs 3 casts");
        h.assertTrue(SuperMeter.rank(16, 3) == 2 && SuperMeter.rank(16, 100) == 2, "Level II at 16 and 3 casts, no further at 16");
        h.assertTrue(SuperMeter.rank(17, 8) == 3 && SuperMeter.rank(18, 15) == 4 && SuperMeter.rank(19, 100) == 4, "III at 17, IV at 18");
        h.assertTrue(SuperMeter.rank(20, 24) == 4 && SuperMeter.rank(20, 25) == 5, "V needs Evolved and 25 casts");
        h.assertTrue(SuperMeter.boost(1) == 1 && Math.abs(SuperMeter.boost(2) - 1.1F) < 1e-6 && Math.abs(SuperMeter.boost(5) - 1.5F) < 1e-6,
                "Damage and healing grow to half again");
        h.assertTrue(SuperMeter.guard(1) == 1 && Math.abs(SuperMeter.guard(5) - .75F) < 1e-6, "A Defense caster takes a quarter less at V");
        h.assertTrue(SuperMeter.fill(1) == 1 && Math.abs(SuperMeter.fill(5) - 1.4F) < 1e-6, "The meter fills faster");
        h.assertTrue(SuperMeter.next(4, 19, 20).contains("Power Level 20") && SuperMeter.next(1, 16, 1).contains("3 casts (1 so far)")
                && SuperMeter.next(5, 20, 30).isEmpty(), "What the next level needs, in words");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.levels", timeoutTicks = 400)
    public static void theSuperWaitsForFifteenAndItsCastsRaiseItsLevel(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_sunfall"), "Offense chosen");
        PlayerProgressionService.setPowerLevel(p, 14);
        h.assertTrue(SkillTreeService.build(p, ModAbilities.PYROKINESIS_ID).learned().contains("pyrokinesis_sunfall"), "The class is kept below 15");
        SuperMeter.add(p, 30);
        h.assertTrue(SuperMeter.rank(p) == 0 && SuperMeter.charge(p) == 0, "Below 15 the meter doesn't fill");
        SuperMeter.set(p, SuperMeter.FULL);
        h.assertFalse(AbilityUseService.activateKey(p, Loadout.SUPER, false) == AbilityUseResult.SUCCESS, "nor can it be cast, even full");
        PlayerProgressionService.setPowerLevel(p, 20);
        h.assertTrue(SuperMeter.rank(p) == 1, "Evolved with no casts is still Level I: casts count too");
        Pillager foe = pillager(h, p, 3.5);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        try {
            h.assertTrue(AbilityUseService.activateKey(p, Loadout.SUPER, false) == AbilityUseResult.SUCCESS, "At 15 and up it casts");
            h.assertTrue(SuperMeter.casts(p) == 1 && Ultimates.run(p).rank == 1, "A real cast counts toward its level");
        } finally {
            Ultimates.stop(p);
        }
        var journey = p.getData(ModDataAttachments.POWER_JOURNEY);
        for (int i = 1; i < 25; i++) journey = journey.used("pyrokinesis", "pyrokinesis_sunfall");
        p.setData(ModDataAttachments.POWER_JOURNEY, journey);
        h.assertTrue(SuperMeter.casts(p) == 25 && SuperMeter.rank(p) == SuperMeter.TOP, "Evolved and 25 casts: Level V");
        SuperMeter.set(p, 0);
        SuperMeter.add(p, 10);
        h.assertTrue(Math.abs(SuperMeter.charge(p) - 10 * SuperMeter.fill(SuperMeter.TOP)) < 1e-3, "Level V fills faster: " + SuperMeter.charge(p));
        SuperMeter.set(p, SuperMeter.FULL);
        SuperMeter.spend(p);
        h.assertTrue(SuperMeter.charge(p) == SuperMeter.KEPT, "and a cast keeps a quarter of the meter");
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_hearthfire") && SuperMeter.rank(p) == 1,
                "Each Ultimate has its own levels: the Support Super starts at I");
        foe.discard();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "super.trickle")
    public static void theMeterIsKeptAndHeldBetweenZeroAndFull(GameTestHelper h) {
        ServerPlayer p = player(h, ModAbilities.PYROKINESIS_ID);
        SuperMeter.add(p, 30);
        h.assertTrue(SuperMeter.charge(p) == 0, "No class: nothing fills");
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_sunfall"), "Offense chosen");
        SuperMeter.add(p, 30);
        SuperMeter.add(p, 300);
        h.assertTrue(SuperMeter.charge(p) == SuperMeter.FULL && SuperMeter.full(p), "The meter stops at full");
        h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis_hearthfire"), "Switching class");
        h.assertTrue(SuperMeter.full(p), "keeps the meter");
        SuperMeter.set(p, -5);
        h.assertTrue(SuperMeter.charge(p) == 0, "and it never goes below empty");
        h.succeed();
    }

    // ------------------------------------------------------------------

    /** A test player who can be hurt, with the power awake at tier 5 (Power Level 15: Super Level I). */
    static ServerPlayer player(GameTestHelper h, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "super-" + UUID.randomUUID().toString().substring(0, 6))) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 3))));
        p.setYRot(0);
        p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static Zombie zombie(GameTestHelper h, ServerPlayer near, double ahead) {
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        var armor = zombie.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(0);
        zombie.moveTo(near.getX(), near.getY(), near.getZ() + ahead, 180, 0);
        h.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static Pillager pillager(GameTestHelper h, ServerPlayer p, double ahead) {
        Pillager foe = EntityType.PILLAGER.create(h.getLevel());
        foe.setNoAi(true);
        foe.setPersistenceRequired();
        var health = foe.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(200);
        foe.setHealth(200);
        foe.moveTo(p.getX(), p.getY(), p.getZ() + ahead, 180, 0);
        h.getLevel().addFreshEntity(foe);
        return foe;
    }
}
