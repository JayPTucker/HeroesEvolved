package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The admin console's skill tree reset ({@code RESET_SKILL_TREE}, the Build page's respec for an operator): every node
 * refunded, no key left holding a skill they lost, every point earned kept, the class kept unless asked, online at
 * once and offline at their login, and nothing for a client without permission.
 * {@code ./gradlew runGameTestServer --init-script tools/admin-gametest.init.gradle}
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SkillResetAdminGameTests {
    private static final ResourceLocation EARTH = ModAbilities.PHASING_ID;

    /** Gives a body Geokinesis, awake, at Level 10, with a class (Support) and {@code count} skills bought from its tree. */
    private static List<String> learn(GameTestHelper helper, ServerPlayer body, int count) {
        body.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(EARTH).unlock(EARTH));
        PlayerProgressionService.setPowerLevel(body, 10);
        var support = SkillCatalog.styles(EARTH.getPath()).stream().filter(n -> n.role().equals("support")).findFirst().orElseThrow();
        helper.assertTrue(SkillTreeService.purchase(body, support.id()), "Fixture chooses a class");
        List<String> bought = new ArrayList<>();
        for (var node : SkillCatalog.nodes(EARTH.getPath()))
            if (bought.size() < count && SkillTreeService.purchase(body, node.id())) bought.add(node.id());
        helper.assertTrue(bought.size() == count, "Fixture learns " + count + " skills: " + bought);
        return bought;
    }

    /** An online player, as the console finds them: in the level and in the player list. */
    private static ServerPlayer hero(GameTestHelper helper, String name) {
        var player = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), name));
        MinecraftServer server = helper.getLevel().getServer();
        OfflineAdminGameTests.index(server).put(player.getUUID(), player);
        OfflineAdminGameTests.listed(server).add(player);
        return player;
    }

    private static SkillTreeData.Build earth(ServerPlayer player) { return SkillTreeService.build(player, EARTH); }

    /** Everything a build's points are worth: levels and training (the build's own) plus notes, less any taken. */
    private static int earned(ServerPlayer player) { return earth(player).earned() + SkillTreeService.storyPoints(player); }

    private static boolean onAKey(SkillTreeData.Build build, List<String> skills) {
        for (int key = 1; key <= Loadout.KEYS; key++) if (skills.contains(Loadout.binding(build, key))) return true;
        return false;
    }

    @GameTest(template = "rewind_empty", batch = "admin.skillreset.online", timeoutTicks = 40)
    public static void anOnlineResetRefundsEveryNodeAndKeepsTheClass(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = hero(helper, "ResetOnline");
        try {
            var bought = learn(helper, hero, 4);
            // Another power's saved tree, from before they held Geokinesis: "all" reaches it too.
            String pyro = ModAbilities.PYROKINESIS_ID.toString();
            var pyroNode = SkillCatalog.nodes(ModAbilities.PYROKINESIS_ID.getPath()).getFirst().id();
            hero.setData(ModDataAttachments.SKILL_TREES, hero.getData(ModDataAttachments.SKILL_TREES)
                    .with(pyro, new SkillTreeData.Build(6, java.util.Set.of(pyroNode), Map.of())));
            var status = OfflineAdminGameTests.entry(admin, hero.getUUID());
            helper.assertTrue(status != null && status.trees().size() == 2 && status.trees().getFirst().held()
                            && status.trees().getFirst().learned().size() == 4 && status.trees().getFirst().spent() > 0
                            && status.trees().getFirst().role().equals("Support"),
                    "The console shows each tree live: points and the nodes learned: " + (status == null ? "-" : status.trees()));

            AdminService.handle(admin, new AdminActionPayload(Action.RESET_SKILL_TREE, hero.getUUID(), "phasing", 0));
            var build = earth(hero);
            var support = SkillCatalog.chosenStyle(EARTH.getPath(), build);
            helper.assertTrue(support.isPresent() && build.learned().equals(java.util.Set.of(support.get().id())),
                    "Every node comes off and the class stays: " + build.learned());
            helper.assertTrue(hero.getData(ModDataAttachments.SKILL_TREES).build(pyro).learned().contains(pyroNode),
                    "Resetting one power's tree leaves another's alone");
            var after = OfflineAdminGameTests.entry(admin, hero.getUUID()).trees().getFirst();
            helper.assertTrue(after.learned().isEmpty() && after.spent() == 0 && after.free() == after.earned(),
                    "The console's status shows the refund at once: " + after);

            for (String node : bought) helper.assertTrue(SkillTreeService.purchase(hero, node), "The points can be spent again: " + node);
            AdminService.handle(admin, new AdminActionPayload(Action.RESET_SKILL_TREE, hero.getUUID(), "all", 1));
            helper.assertTrue(earth(hero).learned().isEmpty(), "All trees and the class: nothing of Geokinesis's is left");
            helper.assertTrue(hero.getData(ModDataAttachments.SKILL_TREES).build(pyro).learned().isEmpty(), "and the other power's tree is reset too");
            helper.succeed();
        } finally {
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }

    @GameTest(template = "rewind_empty", batch = "admin.skillreset.keys", timeoutTicks = 40)
    public static void aResetLeavesNoKeyHoldingASkillTheyLost(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = hero(helper, "ResetKeys");
        try {
            var bought = learn(helper, hero, 6);
            var actives = bought.stream().filter(id -> SkillCatalog.find(EARTH.getPath(), id).orElseThrow().active()).toList();
            helper.assertTrue(!actives.isEmpty(), "Fixture learned an active skill: " + bought);
            helper.assertTrue(SkillTreeService.bind(hero, 1, actives.getFirst()), "Fixture puts a skill on key 1");
            helper.assertTrue(onAKey(earth(hero), actives), "Fixture: skills are on keys");

            AdminService.handle(admin, new AdminActionPayload(Action.RESET_SKILL_TREE, hero.getUUID(), "", 0));
            var build = earth(hero);
            helper.assertTrue(!onAKey(build, bought), "No key keeps a skill they no longer have");
            helper.assertTrue(Loadout.binding(build, 1).equals(Loadout.defaultFor(1)), "Key 1 is back on its own move: " + Loadout.binding(build, 1));
            helper.succeed();
        } finally {
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }

    @GameTest(template = "rewind_empty", batch = "admin.skillreset.points", timeoutTicks = 40)
    public static void aResetKeepsEveryPointEarnedFromLevelsTrainingAndNotes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var hero = hero(helper, "ResetPoints");
        var journey = ModDataAttachments.POWER_JOURNEY;
        try {
            learn(helper, hero, 3);
            SkillTreeService.awardTraining(hero);
            hero.setData(journey, hero.getData(journey).discover("test_note").take(1));
            int earned = earned(hero), level = PlayerProgressionService.getPowerLevel(hero), training = earth(hero).training();
            int notes = hero.getData(journey).storyPoints(), taken = hero.getData(journey).taken();
            int spent = SkillCatalog.spent(EARTH.getPath(), earth(hero));
            helper.assertTrue(spent > 0 && training > 0 && notes == 1, "Fixture has points from all three sources, and some spent");

            String feedback = AdminService.request(server, admin, "op", new AdminActionPayload(Action.RESET_SKILL_TREE, hero.getUUID(), "phasing", 0));
            helper.assertTrue(feedback.contains(spent + " point"), "The feedback says how many points came back: " + feedback);
            helper.assertTrue(earned(hero) == earned && PlayerProgressionService.getPowerLevel(hero) == level
                            && earth(hero).training() == training && hero.getData(journey).storyPoints() == notes
                            && hero.getData(journey).taken() == taken,
                    "Points from levels, training and notes stay, and so do points taken");
            helper.assertTrue(SkillCatalog.available(EARTH.getPath(), earth(hero), SkillTreeService.storyPoints(hero)) == earned,
                    "Every earned point is free to spend again");
            helper.succeed();
        } finally {
            hero.setData(journey, hero.getData(journey).take(-100));
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin, hero);
        }
    }

    @GameTest(template = "rewind_empty", batch = "admin.skillreset.offline", timeoutTicks = 40)
    public static void anOfflineResetWaitsAndAppliesWhenTheyJoin(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(helper);
        var profile = new GameProfile(UUID.randomUUID(), "ResetAway");
        UUID id = profile.getId();
        ServerPlayer joined = null;
        try {
            // Their saved file: Geokinesis at Level 10, a class and four skills, one on key 6.
            var body = new FakePlayer(helper.getLevel(), profile);
            body.setPos(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
            var bought = learn(helper, body, 4);
            int earned = earned(body);
            Files.createDirectories(OfflinePlayers.file(server, id).getParent());
            NbtIo.writeCompressed(NbtUtils.addCurrentDataVersion(body.saveWithoutId(new CompoundTag())), OfflinePlayers.file(server, id));
            OfflineEdits.get(server).seen(id, profile.getName());
            byte[] before = Files.readAllBytes(OfflinePlayers.file(server, id));

            var listed = OfflineAdminGameTests.entry(admin, id);
            helper.assertTrue(listed != null && !listed.online() && !listed.trees().isEmpty() && listed.trees().getFirst().learned().size() == 4,
                    "The console reads their trees from the saved file: " + (listed == null ? "-" : listed.trees()));

            String queued = AdminService.request(server, admin, "op", new AdminActionPayload(Action.RESET_SKILL_TREE, id, "phasing", 0));
            helper.assertTrue(queued.contains("will apply when they join") && queued.contains("skill tree"), "The reset waits: " + queued);
            String unknown = AdminService.request(server, admin, "op", new AdminActionPayload(Action.RESET_SKILL_TREE, id, "no_such_power", 0));
            helper.assertTrue(unknown.startsWith("Unknown power"), "An unknown power is refused, not queued: " + unknown);
            var pending = OfflineEdits.get(server).pending(id);
            helper.assertTrue(pending.size() == 1 && pending.getFirst().argument().equals(EARTH.toString()),
                    "The power is stored by its full id: " + pending);
            helper.assertTrue(Arrays.equals(before, Files.readAllBytes(OfflinePlayers.file(server, id))), "Their saved file is never written");

            joined = OfflineAdminGameTests.join(helper, profile);
            helper.assertTrue(earth(joined).learned().containsAll(bought), "They load with their skills");
            OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(joined));
            var build = earth(joined);
            helper.assertTrue(build.learned().size() == 1 && SkillCatalog.chosenStyle(EARTH.getPath(), build).isPresent(),
                    "At login every node is refunded and the class kept: " + build.learned());
            helper.assertTrue(!onAKey(build, bought) && earned(joined) == earned, "No key keeps a lost skill, and every point earned is there");
            helper.assertTrue(!OfflineEdits.get(server).has(id) && OfflineEdits.applied(id).size() == 1, "Nothing is left waiting");

            // The chat command waits the same way, and can clear the class too.
            OfflineAdminGameTests.index(server).remove(id);
            OfflineAdminGameTests.listed(server).remove(joined);
            server.getCommands().performPrefixedCommand(admin.createCommandSourceStack(), "heroesevolved player ResetAway reset_skill_tree all clear_class");
            var command = OfflineEdits.get(server).pending(id);
            helper.assertTrue(command.size() == 1 && command.getFirst().argument().equals("all") && command.getFirst().value() == 1,
                    "/heroesevolved player <name> reset_skill_tree all clear_class waits as a reset of every tree and the class: " + command);
            OfflineAdminGameTests.index(server).put(id, joined);
            OfflineAdminGameTests.listed(server).add(joined);
            OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(joined));
            helper.assertTrue(earth(joined).learned().isEmpty(), "and clears the class at their login");
            helper.succeed();
        } finally { OfflineAdminGameTests.cleanUp(server, profile, admin, joined); }
    }

    @GameTest(template = "rewind_empty", batch = "admin.skillreset.permissions", timeoutTicks = 40)
    public static void aResetIsRefusedWithoutPermission(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var hero = hero(helper, "ResetVictim");
        var stranger = OfflineAdminGameTests.online(helper, new GameProfile(UUID.randomUUID(), "not-an-op"));
        var away = new GameProfile(UUID.randomUUID(), "ResetAwayPerm");
        try {
            var bought = learn(helper, hero, 3);
            var before = earth(hero);
            helper.assertTrue(!AdminService.isAdmin(stranger), "Fixture is not an operator");
            AdminService.handle(stranger, new AdminActionPayload(Action.RESET_SKILL_TREE, hero.getUUID(), "all", 1));
            server.getCommands().performPrefixedCommand(stranger.createCommandSourceStack(), "heroesevolved player ResetVictim reset_skill_tree all clear_class");
            helper.assertTrue(earth(hero).equals(before) && earth(hero).learned().containsAll(bought), "A client without permission resets nothing");

            var body = new FakePlayer(helper.getLevel(), away);
            Files.createDirectories(OfflinePlayers.file(server, away.getId()).getParent());
            NbtIo.writeCompressed(NbtUtils.addCurrentDataVersion(body.saveWithoutId(new CompoundTag())), OfflinePlayers.file(server, away.getId()));
            OfflineEdits.get(server).seen(away.getId(), away.getName());
            AdminService.handle(stranger, new AdminActionPayload(Action.RESET_SKILL_TREE, away.getId(), "all", 0));
            server.getCommands().performPrefixedCommand(stranger.createCommandSourceStack(), "heroesevolved player ResetAwayPerm reset_skill_tree all");
            helper.assertTrue(!OfflineEdits.get(server).has(away.getId()), "and queues nothing for an offline player");
            helper.succeed();
        } finally { OfflineAdminGameTests.cleanUp(server, away, hero, stranger); }
    }
}
