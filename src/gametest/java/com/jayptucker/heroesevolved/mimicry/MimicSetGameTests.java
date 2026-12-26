package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.StyleRuntime;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

/**
 * Set Levels (December 2026, approved): each power an empath copies levels on its own, on half its owner's curve and
 * never past the empath's own Level; its Echoes open by its Set Level; it has its own tree (half the points, no
 * capstone), its own class and, from Set Level 15, its own Super; the wheel picks anyone near at Level 10 and recalls a
 * levelled set at 15.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicSetGameTests {
    /** An empath at Power Level {@code level}, with nothing carried. */
    private static ServerPlayer empath(GameTestHelper h, int level) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "copier"));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.MIMICRY_ID).unlock(ModAbilities.MIMICRY_ID));
        PlayerProgressionService.setPowerLevel(p, level);
        PlayerEnergyService.restore(p, 999);
        return p;
    }

    /** Carries {@code power} as a fresh copy: Set Level 1. */
    private static void fresh(ServerPlayer p, ResourceLocation power) {
        MimicryService.remember(p, power, 1);
        MimicSets.reset(p, power);
    }

    @SuppressWarnings("unchecked") private static <T> T field(Object object, String name) {
        try { Field f = net.minecraft.server.players.PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(object); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    /** The console finds its target in the player list, as a real player is. */
    private static void register(ServerPlayer p) {
        var list = p.getServer().getPlayerList();
        MimicSetGameTests.<java.util.List<ServerPlayer>>field(list, "players").add(p);
        MimicSetGameTests.<java.util.Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(p.getUUID(), p);
    }
    private static void unregister(ServerPlayer p) {
        var list = p.getServer().getPlayerList();
        MimicSetGameTests.<java.util.List<ServerPlayer>>field(list, "players").remove(p);
        MimicSetGameTests.<java.util.Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
    }

    private static AbilityAction echo(AbilitySlot slot) { return AbilityRegistry.ABILITIES.get(ModAbilities.MIMICRY_ID).actions().get(slot); }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.curve")
    public static void aSetLevelsOnHalfItsOwnersCurveAndNeverPassesTheEmpath(GameTestHelper h) {
        ServerPlayer p = empath(h, 10);
        try {
            fresh(p, ModAbilities.PHASING_ID);
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 1, "A fresh copy starts at Set Level 1");
            h.assertTrue(MimicSets.threshold(3) == (long) Math.ceil(PowerLevels.masteryFor(3) * .5),
                    "Set Level 3 needs half the Mastery Power Level 3 does");
            PlayerProgressionService.awardMastery(p, MimicSets.threshold(3));
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 3,
                    "The channeled set earns the Mastery its empath earns (" + MimicSets.level(p, ModAbilities.PHASING_ID) + ")");
            h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 10, "The empath keeps every point too: mirrored, not split");
            PlayerProgressionService.awardMastery(p, 1);
            long before = MimicSets.data(p).entry(ModAbilities.PHASING_ID).mastery();
            PlayerProgressionService.setPowerLevel(p, 6);
            MimicSets.mirror(p, 10_000_000);
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 6, "A set never passes its empath's own Power Level");
            h.assertTrue(MimicSets.data(p).entry(ModAbilities.PHASING_ID).mastery() < MimicSets.threshold(7),
                    "Held at the empath's Level, it waits just short of the next (" + before + ")");
            h.assertTrue(MimicSets.points(1) == 1 && MimicSets.points(6) == 4 && MimicSets.points(15) == 7
                    && MimicSets.points(18) == 7 && MimicSets.points(20) == 7, "A set's tree has half the points, at most 7");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.echo_lock")
    public static void anEchoOpensByItsSetsLevelNotTheEmpaths(GameTestHelper h) {
        ServerPlayer p = empath(h, 15);
        try {
            fresh(p, ModAbilities.PHASING_ID);
            AbilityAction copied = AbilityRegistry.ABILITIES.get(ModAbilities.PHASING_ID).actions().get(AbilitySlot.TERTIARY);
            int needs = PowerLevels.levelForTier(copied.definition().unlockLevel());
            h.assertTrue(needs > 1, "Geokinesis's third move opens past Level 1");
            h.assertTrue(MimicryService.echoLock(p, echo(AbilitySlot.TERTIARY)) == needs,
                    "A Level 15 empath's fresh copy keeps Echo III locked until its Set Level " + needs);
            h.assertTrue(MimicryService.echoLock(p, echo(AbilitySlot.PRIMARY)) == 0, "Its first move is open at once");
            var context = new com.jayptucker.heroesevolved.ability.AbilityUseContext(p, ModAbilities.MIMICRY_ID, 5, false);
            h.assertTrue(!echo(AbilitySlot.TERTIARY).canUse(context), "Pressing a locked Echo performs nothing");
            MimicSets.setLevel(p, ModAbilities.PHASING_ID, needs);
            h.assertTrue(MimicryService.echoLock(p, echo(AbilitySlot.TERTIARY)) == 0, "At that Set Level it opens");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.tree")
    public static void aSetHasItsOwnClassTreeAndNoCapstone(GameTestHelper h) {
        ServerPlayer p = empath(h, 15);
        ResourceLocation pyro = ModAbilities.PYROKINESIS_ID;
        try {
            MimicryService.remember(p, ModAbilities.PHASING_ID, 5);
            MimicryService.remember(p, pyro, 5);
            h.assertTrue(MimicSets.level(p, pyro) == 15 && pyro.equals(MimicryService.memory(p).current()), "A kept set at Set Level 15, channeled");
            SkillCatalog.Node skill = SkillCatalog.nodes("pyrokinesis").stream()
                    .filter(n -> !n.capstone() && !n.innate() && !n.style() && n.prerequisite().isEmpty() && n.cost() <= 2).findFirst().orElseThrow();
            h.assertTrue(!SkillTreeService.purchase(p, "pyrokinesis", skill.id()), "A set's skill waits for its class, as every tree does");
            SkillCatalog.Node offense = SkillCatalog.styles("pyrokinesis").stream().filter(n -> n.role().equals("offense")).findFirst().orElseThrow();
            h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis", offense.id()), "The set chooses its own class, free");
            h.assertTrue(StyleRuntime.hasClass(p, "offense") && StyleRuntime.role(p).isEmpty(),
                    "The set's class perk works while it is channeled; the empath's own class is untouched");
            h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis", skill.id()), "Then it learns a skill with its own points");
            h.assertTrue(MimicSets.build(p, pyro).learned().contains(skill.id())
                    && !SkillTreeService.build(p, ModAbilities.MIMICRY_ID).learned().contains(skill.id()), "In the set's tree, not Mimicry's");
            h.assertTrue(SkillTreeService.has(p, skill.id()), "And the empath has it while the set is channeled");
            h.assertTrue(MimicSets.available(p, pyro) == MimicSets.points(15) - skill.cost(), "Paid from the set's half points");
            SkillCatalog.nodes("pyrokinesis").stream().filter(SkillCatalog.Node::capstone).findFirst().ifPresent(cap ->
                    h.assertTrue(!SkillTreeService.purchase(p, "pyrokinesis", cap.id()), "A set never takes a capstone"));
            if (skill.active()) {
                int key = Loadout.keyOf(SkillTreeService.build(p, ModAbilities.MIMICRY_ID), skill.id());
                h.assertTrue(key > 0 && Loadout.onKey(p, ModAbilities.MIMICRY_ID, key) != null, "Its active skill answers on Mimicry's key while channeled");
            }
            MimicryService.choose(p, 0);
            h.assertTrue(!StyleRuntime.hasClass(p, "offense") && !SkillTreeService.has(p, skill.id()),
                    "Channeling another set takes the perk and the skill away");
            h.assertTrue(MimicSets.respec(p, pyro, true) && MimicSets.build(p, pyro).learned().equals(java.util.Set.of(offense.id())),
                    "A set's respec refunds its skills and keeps its class");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.super")
    public static void theSuperKeyCastsTheSetsSuperFromSetLevelFifteen(GameTestHelper h) {
        ServerPlayer p = empath(h, 15);
        ResourceLocation pyro = ModAbilities.PYROKINESIS_ID;
        try {
            MimicryService.remember(p, pyro, 5);
            SkillCatalog.Node defense = SkillCatalog.styles("pyrokinesis").stream().filter(n -> n.role().equals("defense")).findFirst().orElseThrow();
            MimicSets.setLevel(p, pyro, 14);
            h.assertTrue(SkillTreeService.purchase(p, "pyrokinesis", defense.id()), "The set chooses a class at Set Level 14");
            h.assertTrue(MimicSets.superHolder(p) == null && Loadout.superAction(p, ModAbilities.MIMICRY_ID) == null,
                    "Below Set Level 15 the Super key is the empath's own (none without a class)");
            MimicSets.setLevel(p, pyro, 15);
            AbilityAction cast = Loadout.superAction(p, ModAbilities.MIMICRY_ID);
            h.assertTrue(pyro.equals(MimicSets.superHolder(p)) && cast != null && cast.definition().id().getPath().equals(defense.id()),
                    "From Set Level 15 the Super key casts the set's class's Super");
            h.assertTrue(SuperMeter.role(p).equals("defense") && SuperMeter.level(p) == 15, "The meter fills by the set's role and its Set Level");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.migrate")
    public static void setsCarriedBeforeSetLevelsStartAtTheEmpathsLevel(GameTestHelper h) {
        ServerPlayer p = empath(h, 12);
        try {
            p.setData(ModDataAttachments.MIMIC_MEMORY, new MimicryService.Memory(Optional.empty(),
                    java.util.List.of(new MimicryService.Imprint(ModAbilities.PHASING_ID, "", Optional.empty(), "memory")), 0));
            p.setData(ModDataAttachments.MIMIC_SETS, MimicSets.Data.empty());
            MimicSets.migrate(p);
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 12, "An old save's set stands at the empath's own Level");
            h.assertTrue(MimicSets.build(p, ModAbilities.PHASING_ID).learned().isEmpty(), "With nothing spent and no class");
            MimicSets.reset(p, ModAbilities.PHASING_ID);
            MimicSets.migrate(p);
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 1, "Once: a later login doesn't raise it again");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.pick", timeoutTicks = 60)
    public static void fromLevelTenTheWheelPicksAnyoneNear(GameTestHelper h) {
        ServerPlayer p = empath(h, 10);
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        v.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(9, 2, 9))));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setNoAi(true);
        h.getLevel().addFreshEntity(v);
        GiftedVillagers.give(v, ModAbilities.HYDROKINESIS_ID);
        try {
            var others = MimicryService.others(p);
            h.assertTrue(others.stream().anyMatch(o -> !o.recall() && o.origin().equals(v.getUUID().toString())),
                    "A Level 10 empath's wheel lists a gifted person within 20 blocks");
            h.assertTrue(MimicryService.pick(p, v.getUUID()) && MimicryService.memory(p).kept().stream()
                    .anyMatch(i -> i.power().equals(ModAbilities.HYDROKINESIS_ID)), "Picking them keeps their power, as a touch would");
            PlayerProgressionService.setPowerLevel(p, 9);
            h.assertTrue(MimicryService.others(p).isEmpty(), "Below Level 10 nobody is offered");
            h.succeed();
        } finally { MimicryService.forget(p); v.discard(); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.recall")
    public static void fromLevelFifteenALevelledSetIsRecalledOnceADay(GameTestHelper h) {
        ServerPlayer p = empath(h, 15);
        try {
            MimicryService.remember(p, ModAbilities.PHASING_ID, 5);
            MimicSets.setLevel(p, ModAbilities.PHASING_ID, 6);
            MimicryService.remember(p, ModAbilities.SONIC_RESONANCE_ID, 5);
            MimicSets.setLevel(p, ModAbilities.SONIC_RESONANCE_ID, 5);
            MimicryService.forgetSlot(p, MimicryService.memory(p).slots().indexOf(MimicryService.memory(p).kept().stream()
                    .filter(i -> i.power().equals(ModAbilities.PHASING_ID)).findFirst().orElseThrow()));
            MimicryService.forgetSlot(p, MimicryService.memory(p).slots().indexOf(MimicryService.memory(p).kept().stream()
                    .filter(i -> i.power().equals(ModAbilities.SONIC_RESONANCE_ID)).findFirst().orElseThrow()));
            h.assertTrue(!MimicryService.memory(p).powers().contains(ModAbilities.PHASING_ID), "Geokinesis was let go");
            h.assertTrue(MimicSets.recallable(p).contains(ModAbilities.PHASING_ID) && !MimicSets.recallable(p).contains(ModAbilities.SONIC_RESONANCE_ID),
                    "Only a set raised to Set Level 6 can be recalled");
            h.assertTrue(MimicryService.recallSet(p, ModAbilities.PHASING_ID) && MimicryService.memory(p).powers().contains(ModAbilities.PHASING_ID),
                    "It comes back without its owner");
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 6, "Where it was left");
            MimicryService.forgetSlot(p, MimicryService.memory(p).slots().indexOf(MimicryService.memory(p).kept().stream()
                    .filter(i -> i.power().equals(ModAbilities.PHASING_ID)).findFirst().orElseThrow()));
            h.assertTrue(!MimicryService.recallSet(p, ModAbilities.PHASING_ID), "Once per in-game day");
            h.succeed();
        } finally { MimicryService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_sets.admin")
    public static void theConsoleSetsAndResetsACopiedSet(GameTestHelper h) {
        ServerPlayer p = empath(h, 15);
        register(p);
        try {
            MimicryService.remember(p, ModAbilities.PHASING_ID, 1);
            AdminService.request(p.getServer(), null, "test", new AdminActionPayload(AdminActionPayload.Action.MIMIC_SET_LEVEL, p.getUUID(), "heroesevolved:phasing", 9));
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 9, "The console puts a set at a Set Level");
            h.assertTrue(AdminService.mimicSets(p).stream().anyMatch(s -> s.power().equals("heroesevolved:phasing") && s.setLevel() == 9 && s.carried()),
                    "And shows it live");
            AdminService.request(p.getServer(), null, "test", new AdminActionPayload(AdminActionPayload.Action.MIMIC_SET_RESET, p.getUUID(), "heroesevolved:phasing", 1));
            h.assertTrue(MimicSets.level(p, ModAbilities.PHASING_ID) == 1, "Reset set takes it back to Set Level 1");
            h.succeed();
        } finally { MimicryService.forget(p); unregister(p); }
    }
}
