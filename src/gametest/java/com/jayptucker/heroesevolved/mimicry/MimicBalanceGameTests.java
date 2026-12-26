package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Empathic Mimicry's balance (December 2026): an Echo pays a copy tax that Peter's Burden, or Kindred Echo near whoever
 * the set came from, lifts, so it never costs less than its owner's move; switching sets costs a little stamina without
 * pausing recovery; the empathy passive waits out a move's pause; and the tree's row-1 and row-3 nodes are empath skills,
 * not blanket stamina, damage and cooldown bonuses.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicBalanceGameTests {
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power, double x, double z, String name) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(BlockPos.containing(x, 2, z))));
        p.setYRot(0);
        p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static ServerPlayer mimic(GameTestHelper h, int level, double x, String name, String... nodes) {
        ServerPlayer p = player(h, ModAbilities.MIMICRY_ID, x, 2, name);
        PlayerProgressionService.setPowerLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        learn(p, nodes);
        return p;
    }

    private static void learn(ServerPlayer p, String... ids) {
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.MIMICRY_ID.toString(),
                new SkillTreeData.Build(5, Set.of(ids), Map.of(), 4)));
    }

    private static AbilityUseContext context(ServerPlayer p, int tier) { return new AbilityUseContext(p, ModAbilities.MIMICRY_ID, tier, false); }

    private static ResourceLocation current(ServerPlayer p) { return MimicryService.memory(p).current(); }

    private static void done(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            MimicryService.forget(p);
            p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void echoesPayTheCopyTaxUnlessKindredEchoOrPetersBurdenLiftsIt(GameTestHelper h) {
        ServerPlayer p = mimic(h, 10, 3, "kindred-mimic", MimicSkills.KINDRED_ECHO);
        ServerPlayer donor = player(h, ModAbilities.PYROKINESIS_ID, 5, 2, "kindred-donor");
        try {
            h.assertTrue(MimicryService.touch(p, donor) && ModAbilities.PYROKINESIS_ID.equals(current(p)), "Touching a pyrokinetic keeps fire");
            AbilityAction echo = AbilityRegistry.ABILITIES.get(ModAbilities.MIMICRY_ID).actions().get(AbilitySlot.PRIMARY);
            AbilityAction owner = AbilityRegistry.ABILITIES.get(ModAbilities.PYROKINESIS_ID).actions().get(AbilitySlot.PRIMARY);
            // Level 10 is tier 4, and an Echo runs a level below it.
            var echoed = new AbilityUseContext(p, ModAbilities.PYROKINESIS_ID, 3, false);
            int owned = PowerBalance.energy(owner.definition().id(), owner.energyCost(echoed)) + owner.travelCost(echoed);
            int taxed = (int) Math.ceil(owned * PowerBalance.copyEnergy(echo.definition().id()) - 1e-9);
            h.assertTrue(taxed > owned, "The table taxes a copy: " + taxed + " for the owner's " + owned);
            h.assertTrue(echo.energyCost(context(p, 4)) == owned, "Within reach of whoever it came from, Kindred Echo lifts the tax, got "
                    + echo.energyCost(context(p, 4)));
            donor.setPos(donor.position().add(0, 0, 20));
            h.assertTrue(echo.energyCost(context(p, 4)) == taxed, "Away from them, the Echo pays the copy tax, got " + echo.energyCost(context(p, 4)));
            learn(p, MimicSkills.KINDRED_ECHO, "empathic_mimicry_peters_burden");
            h.assertTrue(echo.energyCost(context(p, 4)) == owned, "Peter's Burden lifts it anywhere: never less than the owner pays");
            h.succeed();
        } finally { done(p, donor); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void switchingSetsCostsALittleStaminaAndNeverPausesRecovery(GameTestHelper h) {
        ServerPlayer p = mimic(h, 10, 1, "switch-mimic"), poor = mimic(h, 10, 3, "poor-mimic"),
                light = mimic(h, 10, 5, "light-mimic", MimicSkills.LIGHT_HEART);
        try {
            for (ServerPlayer m : new ServerPlayer[]{p, poor, light}) {
                MimicryService.remember(m, ModAbilities.PYROKINESIS_ID, 4);
                MimicryService.remember(m, ModAbilities.CRYOKINESIS_ID, 4);
                h.assertTrue(ModAbilities.CRYOKINESIS_ID.equals(current(m)), "Two kept sets, the newest channelled");
            }
            double cost = PowerBalance.energy(MimicryService.SWITCH, MimicryService.SWITCH_BASE);
            double before = PlayerEnergyService.getStamina(p);
            h.assertTrue(MimicryService.choose(p, 0) && ModAbilities.PYROKINESIS_ID.equals(current(p)), "The wheel channels another set");
            h.assertTrue(cost > 0 && Math.abs(before - PlayerEnergyService.getStamina(p) - cost) < 1e-6,
                    "A switch takes " + cost + " stamina, took " + (before - PlayerEnergyService.getStamina(p)));
            h.assertFalse(PlayerEnergyService.paused(p, p.level().getGameTime()), "A switch is not a move: recovery never pauses for it");

            PlayerEnergyService.drain(poor, PlayerEnergyService.getStamina(poor) - 2);
            h.assertFalse(MimicryService.choose(poor, 0), "With less stamina than a switch costs, it is refused");
            h.assertTrue(ModAbilities.CRYOKINESIS_ID.equals(current(poor)) && Math.abs(PlayerEnergyService.getStamina(poor) - 2) < 1e-6,
                    "A refused switch keeps the set and takes nothing");

            before = PlayerEnergyService.getStamina(light);
            h.assertTrue(MimicryService.choose(light, 0), "Light Heart switches too");
            h.assertTrue(Math.abs(before - PlayerEnergyService.getStamina(light) - cost * MimicryService.LIGHT_HEART_SHARE) < 1e-6,
                    "Light Heart pays half, took " + (before - PlayerEnergyService.getStamina(light)));
            h.succeed();
        } finally { done(p, poor, light); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void theEmpathyPassiveWaitsOutAMovesPause(GameTestHelper h) {
        ServerPlayer p = mimic(h, 10, 3, "empathy-mimic"), donor = player(h, ModAbilities.PYROKINESIS_ID, 6, 2, "empathy-donor");
        try {
            long now = p.level().getGameTime();
            MimicryService.empathize(p);
            h.assertTrue(MimicryService.empathy(p) == MimicryService.EMPATHY_STAMINA, "Near someone with a power, the empath feels it");
            double feeling = PlayerEnergyService.currentRegeneration(p, now);
            donor.setPos(donor.position().add(0, 0, 30));
            MimicryService.empathize(p);
            h.assertTrue(MimicryService.empathy(p) == 0, "With nobody near, nothing");
            h.assertTrue(Math.abs(feeling - PlayerEnergyService.currentRegeneration(p, now) - MimicryService.EMPATHY_STAMINA) < 1e-9,
                    "Feeling a power adds exactly " + MimicryService.EMPATHY_STAMINA + " a second to recovery");
            donor.setPos(donor.position().add(0, 0, -30));
            MimicryService.empathize(p);
            PlayerEnergyService.pause(p);
            h.assertTrue(MimicryService.empathy(p) > 0 && PlayerEnergyService.currentRegeneration(p, now) == 0,
                    "In the pause after a move nothing comes back, the empathy included");
            h.succeed();
        } finally { done(p, donor); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void theTreesPassivesAreEmpathSkillsNotBlanketBonuses(GameTestHelper h) {
        ServerPlayer p = mimic(h, 15, 3, "open-mimic", MimicSkills.OPEN_MIND, MimicSkills.LONG_THREAD, MimicSkills.LIGHT_HEART,
                MimicSkills.KINDRED_ECHO, MimicSkills.STEADY_HEART, MimicSkills.SHARED_BREATH);
        ServerPlayer donor = player(h, ModAbilities.PYROKINESIS_ID, 3, 8, "open-donor");
        try {
            for (int branch = 0; branch < 3; branch++)
                h.assertTrue(SkillTreeService.bonus(p, ModAbilities.MIMICRY_ID, branch) == 0,
                        "No blanket stamina, damage or cooldown bonus from branch " + branch);
            h.assertTrue(MimicSkills.calmRange(p) == MimicSkills.STEADY_CALM_RANGE, "Steady Heart widens Calm");
            // Open Mind feels a power in a second (four five-tick steps) instead of two.
            for (int i = 0; i < 3; i++) MimicryService.attune(p);
            h.assertTrue(current(p) == null, "Three quarters of a second is not yet enough");
            MimicryService.attune(p);
            h.assertTrue(ModAbilities.PYROKINESIS_ID.equals(current(p)), "One second near a pyrokinetic gives an open mind fire");
            h.succeed();
        } finally { done(p, donor); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void anOlderBiggerMemoryFitsTheLimitAndKeepsWhatIsChanneled(GameTestHelper h) {
        ServerPlayer p = mimic(h, 20, 3, "older-mimic");
        try {
            List<MimicryService.Imprint> four = java.util.stream.Stream.of(ModAbilities.PYROKINESIS_ID, ModAbilities.CRYOKINESIS_ID,
                    ModAbilities.FLIGHT_ID, ModAbilities.PHASING_ID).map(power -> new MimicryService.Imprint(power, "", Optional.empty(), "memory")).toList();
            // An Evolved empath's memory from before December 2026: four kept sets, the oldest channeled.
            p.setData(ModDataAttachments.MIMIC_MEMORY, new MimicryService.Memory(Optional.empty(), four, 0));
            MimicryService.fit(p);
            var memory = MimicryService.memory(p);
            h.assertTrue(memory.kept().size() == 3 && ModAbilities.PYROKINESIS_ID.equals(memory.current())
                    && memory.kept().stream().noneMatch(i -> i.power().equals(ModAbilities.CRYOKINESIS_ID)),
                    "It fits three kept sets: the oldest goes, but never the one channeled");
            PlayerProgressionService.setPowerLevel(p, 3);
            MimicryService.fit(p);
            h.assertTrue(MimicryService.memory(p).kept().isEmpty(), "Below Level 6 nothing is kept");
            h.succeed();
        } finally { done(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.balance")
    public static void longThreadKeepsAFoesPowerAndSharedBreathGivesFriendsStamina(GameTestHelper h) {
        ServerPlayer p = mimic(h, 10, 3, "thread-mimic", MimicSkills.LONG_THREAD, MimicSkills.SHARED_BREATH);
        ServerPlayer friend = player(h, ModAbilities.FLIGHT_ID, 5, 2, "breath-friend");
        Pillager foe = EntityType.PILLAGER.create(h.getLevel());
        var board = p.getScoreboard();
        var team = board.addPlayerTeam("breath-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            board.addPlayerToTeam(p.getScoreboardName(), team);
            board.addPlayerToTeam(friend.getScoreboardName(), team);
            foe.setNoAi(true);
            foe.setPersistenceRequired();
            // Eight blocks off, well past a hand's reach, and still inside the 12-block test room.
            foe.moveTo(p.getX(), p.getY(), p.getZ() + 8, 180, 0);
            h.getLevel().addFreshEntity(foe);
            h.assertTrue(com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(foe, ModAbilities.CRYOKINESIS_ID,
                    com.jayptucker.heroesevolved.gifted.Rarity.RARE, true, com.jayptucker.heroesevolved.gifted.Gift.Origin.ADMIN, null, null) != null,
                    "The pillager carries cold");
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            foe.setHealth(100);
            p.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
            h.assertTrue(MimicryService.memory(p).kept().isEmpty(), "Nothing kept before the strike");
            h.assertTrue(MimicSkills.skill(context(p, 4), 0), "Borrowed Strike reaches the foe 8 blocks off");
            h.assertTrue(MimicryService.memory(p).kept().stream().anyMatch(i -> i.power().equals(ModAbilities.CRYOKINESIS_ID)),
                    "Long Thread: the thread is a touch, so the foe's cold is kept from afar");

            PlayerEnergyService.drain(friend, PlayerEnergyService.getStamina(friend) - 50);
            h.assertTrue(MimicSkills.skill(context(p, 4), 2), "Calm goes out");
            h.assertTrue(Math.abs(PlayerEnergyService.getStamina(friend) - 50 - MimicSkills.SHARED_BREATH_STAMINA) < 1e-6,
                    "Shared Breath: a friend Calm reaches regains " + MimicSkills.SHARED_BREATH_STAMINA + ", has " + PlayerEnergyService.getStamina(friend));
            h.succeed();
        } finally {
            board.removePlayerTeam(team);
            foe.discard();
            done(p, friend);
        }
    }
}
