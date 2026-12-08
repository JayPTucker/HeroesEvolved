package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroMachines;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.mimicry.MimicSkills;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.quake.QuakeKit;
import com.jayptucker.heroesevolved.quake.QuakeSkills;
import com.jayptucker.heroesevolved.regeneration.RegenSkills;
import com.jayptucker.heroesevolved.regeneration.RegenerationService;
import com.jayptucker.heroesevolved.sonic.SonicService;
import com.jayptucker.heroesevolved.telepathy.TelepathySkills;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.SpaceTimeSkills;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;

/**
 * A skill never opens before the move it changes (1.3). {@code tools/balance.py} works out each node's Level and fails
 * on anything unclear; these check the result in the game: every branch opens by Level 3, the eight openers redesigned
 * so they work from an early move do so at their new Level, and a build saved before any of this keeps every skill it
 * learned. (Counterweight's Chain Lightning and Sure Footing's sculpted ice are checked beside their power's own tests.)
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class UnlockOrderGameTests {
    private static final List<String> POWERS = List.of("quake", "flight", "cryokinesis", "electrokinesis", "telekinesis",
            "telepathy", "regeneration", "time_manipulation", "radiation", "sonic_resonance", "superspeed", "pyrokinesis",
            "invisibility", "phasing", "empathic_mimicry", "matter_assembly", "vibe", "shapeshifting", "hydrokinesis",
            "power_amplification", "power_absorption");

    private static ServerPlayer hero(GameTestHelper h, ResourceLocation power, int powerLevel, String name, String... nodes) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            // Poses and pieces go out as packets; a fake player needs somewhere to send them.
            Connection connection = p.connection.getConnection();
            java.lang.reflect.Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, powerLevel);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        learn(p, power, powerLevel, nodes);
        return p;
    }

    private static void learn(ServerPlayer p, ResourceLocation power, int powerLevel, String... nodes) {
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power.toString(),
                new SkillTreeData.Build(powerLevel, Set.of(nodes), Map.of())));
    }

    private static int opensAt(String power, String node) {
        return SkillCatalog.find(power, node).map(SkillCatalog.Node::opensAt).orElse(-1);
    }

    private static void gone(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            SkillActionService.forget(p);
            if (p.level().getPlayerByUUID(p.getUUID()) != null) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else p.discard();
        }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void everyBranchOpensByLevelThree(GameTestHelper h) {
        for (String power : POWERS) {
            for (int branch = 0; branch < 3; branch++) {
                int b = branch;
                int first = SkillCatalog.nodes(power).stream().filter(n -> n.branch() == b && !n.capstone() && !n.style())
                        .mapToInt(SkillCatalog.Node::opensAt).min().orElse(99);
                h.assertTrue(first <= 3, power + " branch " + branch + " has nothing to learn before Level " + first);
            }
        }
        // The eight openers that used to wait for a later move, at their new Levels.
        Map<String, Integer> openers = new LinkedHashMap<>();
        openers.put("electrokinesis/" + ElectroMachines.COUNTERWEIGHT, 1);
        openers.put("time_manipulation/" + SpaceTimeSkills.STILL_POINT, 1);
        openers.put("quake/" + QuakeSkills.LIVE_FAULT, 1);
        openers.put("regeneration/" + RegenSkills.RECKLESS_ABANDON, 1);
        openers.put("empathic_mimicry/" + MimicSkills.LIGHT_HEART, 1);
        openers.put("cryokinesis/cryokinesis_1_0", 3);
        openers.put("telepathy/" + TelepathySkills.SHARED_BURDEN, 3);
        openers.put("sonic_resonance/" + "sonic_resonance_2_0", 3);
        openers.forEach((key, level) -> {
            String[] parts = key.split("/");
            h.assertTrue(opensAt(parts[0], parts[1]) == level, key + " should open at " + level + ", opens at " + opensAt(parts[0], parts[1]));
        });
        h.succeed();
    }

    /**
     * A 1.2 build: Counterweight, Overcharge and Winchline bought before Winchline moved under Arc Lattice, Callus before it
     * moved under the Adaptation technique, and Puppet Strings' node bought at Level 6 though it now opens at 10.
     */
    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void anOldBuildKeepsEverySkillItLearned(GameTestHelper h) {
        String electroClass = SkillCatalog.styles("electrokinesis").getFirst().id();
        List<String> electroNodes = List.of(electroClass, ElectroMachines.COUNTERWEIGHT, "electrokinesis_2_1", ElectroMachines.WINCHLINE);
        ServerPlayer electro = hero(h, ModAbilities.ELECTROKINESIS_ID, 3, "old-electro", electroNodes.toArray(String[]::new));
        ServerPlayer claire = hero(h, ModAbilities.REGENERATION_ID, 3, "old-claire",
                SkillCatalog.styles("regeneration").getFirst().id(), RegenSkills.CALLUS);
        ServerPlayer telepath = hero(h, ModAbilities.TELEPATHY_ID, 6, "old-telepath",
                SkillCatalog.styles("telepathy").getFirst().id(), "telepathy_0_0", "telepathy_0_1", "telepathy_0_2");
        try {
            h.assertTrue(SkillCatalog.find("electrokinesis", ElectroMachines.WINCHLINE).orElseThrow().prerequisite()
                    .equals("electrokinesis_arc_lattice"), "(the fixture: Winchline is under Arc Lattice now)");
            h.assertTrue(opensAt("telepathy", "telepathy_0_2") > 6, "(the fixture: that node opens after Level 6 now)");
            // Through a save and a load, as a returning player's data comes back.
            for (ServerPlayer p : List.of(electro, claire, telepath)) {
                var saved = SkillTreeData.CODEC.encodeStart(JsonOps.INSTANCE, p.getData(ModDataAttachments.SKILL_TREES)).getOrThrow();
                p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
            }
            for (String node : electroNodes) h.assertTrue(SkillTreeService.has(electro, node), "An old electro build keeps " + node);
            h.assertTrue(SkillTreeService.build(electro, ModAbilities.ELECTROKINESIS_ID).learned().containsAll(electroNodes),
                    "Reading the build never drops what it learned");
            h.assertTrue(SkillTreeService.has(claire, RegenSkills.CALLUS), "Callus stays learned without the technique now above it");
            h.assertTrue(SkillTreeService.has(telepath, "telepathy_0_2"), "A node bought before it opened stays learned and works");
            h.assertFalse(SkillTreeService.purchase(telepath, "telepathy_0_2"), "and is not bought twice");
            h.assertTrue(SkillTreeService.build(telepath, ModAbilities.TELEPATHY_ID).learned().contains("telepathy_0_2"),
                    "A refused purchase takes nothing away");
            // Buying what now sits above Winchline (if the points allow) changes nothing that was learned.
            SkillTreeService.purchase(electro, "electrokinesis_arc_lattice");
            h.assertTrue(SkillTreeService.has(electro, ElectroMachines.WINCHLINE), "Buying around an old build leaves it whole");
            h.succeed();
        } finally { gone(electro, claire, telepath); }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void lightHeartHalvesTheCopyTaxFromLevelOne(GameTestHelper h) {
        ServerPlayer light = hero(h, ModAbilities.MIMICRY_ID, 1, "light-mimic", MimicSkills.LIGHT_HEART),
                plain = hero(h, ModAbilities.MIMICRY_ID, 1, "plain-mimic");
        try {
            ResourceLocation echo = ModAbilities.MIMICRY.get().actions().get(AbilitySlot.PRIMARY).definition().id();
            double tax = PowerBalance.copyEnergy(echo);
            h.assertTrue(tax > 1, "(the fixture: Echoes are taxed)");
            h.assertTrue(Math.abs(MimicryService.copyTax(plain, echo) - tax) < 1e-9, "Without it, the whole tax");
            h.assertTrue(Math.abs(MimicryService.copyTax(light, echo) - (1 + (tax - 1) * MimicryService.LIGHT_HEART_SHARE)) < 1e-9,
                    "Light Heart pays half of the extra, got " + MimicryService.copyTax(light, echo));
            h.succeed();
        } finally { MimicryService.forget(light); MimicryService.forget(plain); gone(light, plain); }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void liveFaultSplitsASecondShockwaveFromLevelOne(GameTestHelper h) {
        ServerPlayer daisy = hero(h, ModAbilities.QUAKE_ID, 1, "live-fault", QuakeSkills.LIVE_FAULT),
                plain = hero(h, ModAbilities.QUAKE_ID, 1, "no-fault");
        Mob target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true); target.moveTo(daisy.getX(), daisy.getY(), daisy.getZ() + 4, 0, 0);
        h.getLevel().addFreshEntity(target);
        try {
            h.assertFalse(QuakeKit.liveFault(plain, target) || QuakeKit.liveFault(plain, target), "Without the node, nothing splits");
            h.assertFalse(QuakeKit.liveFault(daisy, target), "The first Shockwave only cracks the ground under them");
            h.assertTrue(QuakeKit.liveFault(daisy, target), "The next one within 3 seconds splits it: thrown twice as high");
            h.assertFalse(QuakeKit.liveFault(daisy, target), "The split closes the crack: a third blast starts a new one");
            h.succeed();
        } finally { target.discard(); QuakeKit.forget(daisy); QuakeKit.forget(plain); gone(daisy, plain); }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void recklessAbandonFollowsRapidMendingFromLevelOne(GameTestHelper h) {
        ServerPlayer claire = hero(h, ModAbilities.REGENERATION_ID, 1, "reckless", RegenSkills.RECKLESS_ABANDON),
                plain = hero(h, ModAbilities.REGENERATION_ID, 1, "careful");
        try {
            h.assertFalse(RegenerationService.reckless(claire), "Not reckless before she mends");
            RegenerationService.rapidMending(claire, 1);
            RegenerationService.rapidMending(plain, 1);
            h.assertTrue(RegenerationService.reckless(claire), "Just mended, her punches are reckless");
            h.assertFalse(RegenerationService.reckless(plain), "Without the node, mending changes nothing");
            h.runAfterDelay(RegenerationService.RECKLESS_TICKS + 1, () -> {
                try {
                    h.assertFalse(RegenerationService.reckless(claire), "Four seconds later it has passed");
                    h.succeed();
                } finally { RegenerationService.forget(claire); RegenerationService.forget(plain); gone(claire, plain); }
            });
        } catch (RuntimeException e) { RegenerationService.forget(claire); RegenerationService.forget(plain); gone(claire, plain); throw e; }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void sharedBurdenNeedsOnlyAFriendNearFromLevelThree(GameTestHelper h) {
        ServerPlayer telepath = hero(h, ModAbilities.TELEPATHY_ID, 3, "burdened", TelepathySkills.SHARED_BURDEN),
                friend = hero(h, ModAbilities.PYROKINESIS_ID, 3, "a-friend");
        h.getLevel().addNewPlayer(telepath);
        h.getLevel().addNewPlayer(friend);
        var scoreboard = h.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("burden-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            friend.setPos(telepath.position().add(0, 0, 4));
            h.assertFalse(TelepathySkills.sharesBurden(telepath), "A stranger near is no help");
            scoreboard.addPlayerToTeam(telepath.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(friend.getScoreboardName(), team);
            h.assertTrue(TelepathySkills.sharesBurden(telepath), "A friend within 8 blocks shares the burden, no link needed");
            friend.setPos(telepath.position().add(0, 0, 20));
            h.assertFalse(TelepathySkills.sharesBurden(telepath), "Too far away, they don't");
            h.succeed();
        } finally { scoreboard.removePlayerTeam(team); gone(telepath, friend); }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void stillPointFoldsComeWithBetweenSecondsAtMostEveryTenSeconds(GameTestHelper h) {
        ServerPlayer p = hero(h, ModAbilities.TIME_MANIPULATION_ID, 1, "still-point", SpaceTimeSkills.STILL_POINT);
        var fold = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
        var context = new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 1, false);
        try {
            int cost = fold.energyCost(context);
            h.assertTrue(cost > 0, "Fold Space costs stamina in ordinary time");
            TimeSlowService.hold(p, 1);
            h.assertTrue(fold.energyCost(context) == 0, "Between Seconds gives Still Point's free folds at Level 1");
            for (int i = 0; i < SpaceTimeSkills.FREE_FOLDS; i++) SpaceTimeSkills.folded(p, p.position(), p.position(), true, List.of());
            h.assertTrue(fold.energyCost(context) == cost, "Only three folds are free");
            TimeSlowService.stop(p);
            TimeSlowService.hold(p, 1);
            h.assertTrue(fold.energyCost(context) == cost, "Starting Between Seconds again at once gives no more");
            h.succeed();
        } finally { TimeSlowService.stop(p); SpaceTimeService.forget(p); gone(p); }
    }

    @GameTest(template = "rewind_empty", batch = "skills.unlock_order")
    public static void sympatheticStringsLetsAFriendsShotThroughResonantGuardFromLevelThree(GameTestHelper h) {
        ServerPlayer p = hero(h, ModAbilities.SONIC_RESONANCE_ID, 3, "strings", "sonic_resonance_2_0", "sonic_resonance_2_1");
        var wolf = EntityType.WOLF.create(h.getLevel());
        wolf.setNoAi(true); wolf.moveTo(p.getX() + 6, p.getY(), p.getZ(), 0, 0);
        wolf.setOwnerUUID(p.getUUID());
        h.getLevel().addFreshEntity(wolf);
        var shot = new Arrow(EntityType.ARROW, h.getLevel());
        shot.setOwner(wolf);
        shot.setPos(p.position().add(0, 1, 3)); shot.setDeltaMovement(0, 0, -1); shot.setNoGravity(true);
        double damage = shot.getBaseDamage();
        h.getLevel().addFreshEntity(shot);
        try {
            SkillActionService.activate(new AbilityUseContext(p, ModAbilities.SONIC_RESONANCE_ID, 2, false), 2);
            h.assertTrue(shot.getDeltaMovement().z < -1.4, "A friend's shot comes through the shell faster, got " + shot.getDeltaMovement());
            h.assertTrue(Math.abs(shot.getBaseDamage() - damage * 1.5) < 1e-6, "and harder, got " + shot.getBaseDamage());
            h.succeed();
        } finally { shot.discard(); wolf.discard(); SonicService.forget(p); gone(p); }
    }
}
