package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/**
 * Editing players who are offline from the admin console and chat: edits wait in {@link OfflineEdits} and apply when
 * they join, a stale request after a login applies live, the saved file is never written, and permission holds.
 * {@code ./gradlew runGameTestServer --init-script tools/admin-gametest.init.gradle}
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OfflineAdminGameTests {
    static FakePlayer online(GameTestHelper helper, GameProfile profile) {
        var player = new FakePlayer(helper.getLevel(), profile);
        player.setPos(helper.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    @SuppressWarnings("unchecked")
    static Map<UUID, ServerPlayer> index(MinecraftServer server) {
        try {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID"); field.setAccessible(true);
            return (Map<UUID, ServerPlayer>) field.get(server.getPlayerList());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** The player list itself (its getter is read-only), so a test login is found by name like a real one. */
    @SuppressWarnings("unchecked")
    static java.util.List<ServerPlayer> listed(MinecraftServer server) {
        try {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("players"); field.setAccessible(true);
            return (java.util.List<ServerPlayer>) field.get(server.getPlayerList());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    static void remove(MinecraftServer server, ServerPlayer player) {
        index(server).remove(player.getUUID());
        listed(server).remove(player);
        GodModeService.set(player, false);
        PlayerEnergyService.setUnlimitedEnergy(player, false);
        PowerIntroService.forget(player);
        PowerOwnershipTestSupport.release(player);
        if (player.level().getEntity(player.getId()) == player) player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    /** A player who played before: a saved file at Level 1, known to the user cache, not online. */
    private static GameProfile saved(GameTestHelper helper, String name) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var profile = new GameProfile(UUID.randomUUID(), name);
        var body = new FakePlayer(helper.getLevel(), profile);
        body.setPos(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
        CompoundTag tag = NbtUtils.addCurrentDataVersion(body.saveWithoutId(new CompoundTag()));
        Files.createDirectories(OfflinePlayers.file(server, profile.getId()).getParent());
        NbtIo.writeCompressed(tag, OfflinePlayers.file(server, profile.getId()));
        if (server.getProfileCache() != null) server.getProfileCache().add(profile);
        OfflineEdits.get(server).seen(profile.getId(), name); // as their last real login recorded it
        return profile;
    }

    /** What the server does when they join: their saved file loaded into their body, then the login handlers. */
    static ServerPlayer join(GameTestHelper helper, GameProfile profile) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var player = online(helper, profile);
        player.load(NbtIo.readCompressed(OfflinePlayers.file(server, profile.getId()), NbtAccounter.unlimitedHeap()));
        index(server).put(player.getUUID(), player);
        listed(server).add(player);
        return player;
    }

    static FakePlayer operator(GameTestHelper helper) {
        var admin = online(helper, new GameProfile(UUID.randomUUID(), "offline-op"));
        helper.getLevel().getServer().getPlayerList().getOps().add(new net.minecraft.server.players.ServerOpListEntry(admin.getGameProfile(), 4, false));
        return admin;
    }

    static void cleanUp(MinecraftServer server, GameProfile profile, ServerPlayer... players) {
        OfflineEdits.get(server).cancel(profile.getId(), -1);
        try { Files.deleteIfExists(OfflinePlayers.file(server, profile.getId())); } catch (Exception ignored) { }
        OfflinePlayers.forget();
        for (ServerPlayer p : players) {
            if (p == null) continue;
            server.getPlayerList().getOps().remove(p.getGameProfile());
            remove(server, p);
        }
    }

    static AdminStatePayload.PlayerEntry entry(ServerPlayer admin, UUID id) {
        return AdminService.state(admin, false, id, "").players().stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
    }

    @GameTest(template = "rewind_empty", batch = "admin.offline.join", timeoutTicks = 40)
    public static void anEditToAnOfflinePlayerShowsUpWhenTheyJoin(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = operator(helper);
        var profile = saved(helper, "OffJoin");
        UUID id = profile.getId();
        ServerPlayer joined = null;
        try {
            byte[] before = Files.readAllBytes(OfflinePlayers.file(server, id));
            var listed = entry(admin, id);
            helper.assertTrue(listed != null && !listed.online() && listed.level() == 1, "The menu lists them offline with their saved Level");
            helper.assertTrue(OfflinePlayers.find(server, "OffJoin").isPresent() && OfflinePlayers.find(server, id.toString()).isPresent(),
                    "They can be looked up by name and by UUID");

            AdminService.handle(admin, new AdminActionPayload(Action.SET_LEVEL, id, "", 5));
            AdminService.handle(admin, new AdminActionPayload(Action.TOGGLE_GOD_MODE, id, "", 0));
            AdminService.handle(admin, new AdminActionPayload(Action.FULL_HEAL, id, "", 0));
            AdminService.handle(admin, new AdminActionPayload(Action.TELEPORT_TO, id, "", 0));
            // A chat command naming them waits too, run as typed when they join.
            server.getCommands().performPrefixedCommand(admin.createCommandSourceStack(), "heroesevolved stamina unlimited OffJoin true");
            String chat = AdminService.request(server, null, "Server", new AdminActionPayload(Action.ADD_MASTERY, id, "", 100));

            var pending = OfflineEdits.get(server).pending(id);
            helper.assertTrue(pending.size() == 5, "Five edits wait (travel can't): " + pending);
            helper.assertTrue(pending.get(1).value() == 1, "A God mode flip waits as 'on', read from their saved file");
            helper.assertTrue(pending.get(3).command() && pending.get(3).argument().contains(OfflineEdits.NAME),
                    "The chat command waits with a stand-in for their name: " + pending.get(3).argument());
            helper.assertTrue(chat.contains("will apply when they join"), "Feedback says it waits: " + chat);
            helper.assertTrue(entry(admin, id).pending().size() == 5, "The menu shows what is waiting");

            AdminService.handle(admin, new AdminActionPayload(Action.CANCEL_PENDING, id, "", 2));
            helper.assertTrue(OfflineEdits.get(server).pending(id).stream().noneMatch(e -> e.action().equals("FULL_HEAL")), "One waiting edit can be cancelled");
            helper.assertTrue(Arrays.equals(before, Files.readAllBytes(OfflinePlayers.file(server, id))), "Their saved file is never written");

            joined = join(helper, profile);
            OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(joined));
            helper.assertTrue(PlayerProgressionService.getPowerLevel(joined) >= 5, "The level waited for their login");
            helper.assertTrue(GodModeService.enabled(joined), "God mode waited for their login");
            helper.assertTrue(PlayerEnergyService.hasUnlimitedEnergy(joined), "The chat command ran at their login");
            helper.assertTrue(PlayerProgressionService.getData(joined).mastery() > 0, "The console's Mastery waited too");
            helper.assertTrue(!OfflineEdits.get(server).has(id), "Nothing is left waiting");
            helper.assertTrue(OfflineEdits.applied(id).size() == 4 && entry(admin, id).applied().size() == 4, "The menu shows what their login applied");
            helper.assertTrue(OfflineEdits.apply(joined).isEmpty(), "A second login applies nothing twice");
            helper.succeed();
        } finally { cleanUp(server, profile, admin, joined); }
    }

    @GameTest(template = "rewind_empty", batch = "admin.offline.race", timeoutTicks = 40)
    public static void anEditThatRacesALoginAppliesOnceAndLive(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = operator(helper);
        var profile = saved(helper, "OffRace");
        UUID id = profile.getId();
        ServerPlayer joined = null;
        try {
            byte[] before = Files.readAllBytes(OfflinePlayers.file(server, id));
            AdminService.handle(admin, new AdminActionPayload(Action.SET_LEVEL, id, "", 4));
            AdminService.handle(admin, new AdminActionPayload(Action.SET_LEVEL, id, "", 3));
            helper.assertTrue(OfflineEdits.get(server).pending(id).size() == 1, "A newer setting replaces the older one still waiting");

            // They join: the server loads their file (untouched) and the login drains the queue in the same tick.
            joined = join(helper, profile);
            helper.assertTrue(Arrays.equals(before, Files.readAllBytes(OfflinePlayers.file(server, id))), "They load exactly what was saved");
            OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(joined));
            helper.assertTrue(PlayerProgressionService.getPowerLevel(joined) == 3, "The waiting level applied at login");

            // The operator's menu still showed them offline; their clicks land after the login.
            AdminService.handle(admin, new AdminActionPayload(Action.SET_LEVEL, id, "", 6));
            helper.assertTrue(PlayerProgressionService.getPowerLevel(joined) == 6, "A request that arrives after the login applies at once");
            helper.assertTrue(!OfflineEdits.get(server).has(id), "and never waits for a login that already happened");
            String late = AdminService.request(server, admin, "op", new AdminActionPayload(Action.CANCEL_PENDING, id, "", -1));
            helper.assertTrue(late.contains("already applied") && PlayerProgressionService.getPowerLevel(joined) == 6,
                    "A late cancel says the edits already applied and undoes nothing: " + late);
            var listed = entry(admin, id);
            helper.assertTrue(listed == null || listed.online(), "The menu no longer lists them offline");

            // They leave: a new edit waits again, still without touching their file.
            index(server).remove(id); listed(server).remove(joined);
            AdminService.handle(admin, new AdminActionPayload(Action.ADD_TRAINING, id, "", 0));
            helper.assertTrue(OfflineEdits.get(server).pending(id).size() == 1, "After logout, edits wait again");
            helper.assertTrue(Arrays.equals(before, Files.readAllBytes(OfflinePlayers.file(server, id))), "Still never written");
            helper.succeed();
        } finally { cleanUp(server, profile, admin, joined); }
    }

    @GameTest(template = "rewind_empty", batch = "admin.offline.permissions", timeoutTicks = 40)
    public static void offlineEditsRefuseClientsWithoutPermission(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var stranger = online(helper, new GameProfile(UUID.randomUUID(), "not-an-op"));
        var admin = operator(helper);
        var profile = saved(helper, "OffPerm");
        UUID id = profile.getId();
        try {
            helper.assertTrue(!AdminService.isAdmin(stranger), "Fixture is not an operator");
            AdminService.handle(stranger, new AdminActionPayload(Action.SET_LEVEL, id, "", 20));
            AdminService.handle(stranger, new AdminActionPayload(Action.TOGGLE_GOD_MODE, id, "", 1));
            var source = stranger.createCommandSourceStack();
            server.getCommands().performPrefixedCommand(source, "heroesevolved power level OffPerm 20");
            server.getCommands().performPrefixedCommand(source, "heroesevolved player OffPerm set_level 20");
            helper.assertTrue(!OfflineEdits.get(server).has(id), "Nothing waits for a request without permission");

            AdminService.handle(admin, new AdminActionPayload(Action.SET_LEVEL, id, "", 2));
            AdminService.handle(stranger, new AdminActionPayload(Action.CANCEL_PENDING, id, "", -1));
            helper.assertTrue(OfflineEdits.get(server).pending(id).size() == 1, "Nor can such a client cancel what an operator queued");

            UUID nobody = UUID.randomUUID();
            String unknown = AdminService.request(server, admin, "op", new AdminActionPayload(Action.SET_LEVEL, nobody, "", 2));
            helper.assertTrue(!OfflineEdits.get(server).has(nobody) && unknown.contains("no saved data"), "A UUID the server never saw is refused: " + unknown);
            helper.succeed();
        } finally { cleanUp(server, profile, admin, stranger); }
    }

    @GameTest(template = "rewind_empty", batch = "admin.offline.points", timeoutTicks = 40)
    public static void skillPointsCanBeTakenAwayOnlineAndOffline(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer();
        var admin = operator(helper);
        var profile = saved(helper, "OffPoints");
        UUID id = profile.getId();
        ServerPlayer joined = null;
        var journey = com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY;
        try {
            index(server).put(admin.getUUID(), admin);
            listed(server).add(admin);
            int base = com.jayptucker.heroesevolved.skills.SkillTreeService.storyPoints(admin);
            AdminService.handle(admin, new AdminActionPayload(Action.TAKE_SKILL_POINTS, admin.getUUID(), "", 3));
            helper.assertTrue(com.jayptucker.heroesevolved.skills.SkillTreeService.storyPoints(admin) == base - 3,
                    "Three points come off an online player's total at once");
            AdminService.handle(admin, new AdminActionPayload(Action.TAKE_SKILL_POINTS, admin.getUUID(), "", -1));
            helper.assertTrue(admin.getData(journey).taken() == 2, "One can be given back");
            AdminService.handle(admin, new AdminActionPayload(Action.TAKE_SKILL_POINTS, admin.getUUID(), "", -50));
            helper.assertTrue(admin.getData(journey).taken() == 0, "Giving back never goes below none taken");
            var tag = com.jayptucker.heroesevolved.progression.PowerJourney.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                    admin.getData(journey).take(4)).getOrThrow();
            helper.assertTrue(com.jayptucker.heroesevolved.progression.PowerJourney.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag)
                    .getOrThrow().taken() == 4, "Taken points are saved with the player");

            String queued = AdminService.request(server, admin, "op", new AdminActionPayload(Action.TAKE_SKILL_POINTS, id, "", 2));
            AdminService.handle(admin, new AdminActionPayload(Action.TAKE_SKILL_POINTS, id, "", 1));
            helper.assertTrue(OfflineEdits.get(server).pending(id).size() == 2 && queued.contains("Take 2 skill points"),
                    "Taking points from an offline player waits, and the takes add up: " + queued);
            joined = join(helper, profile);
            OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(joined));
            helper.assertTrue(joined.getData(journey).taken() == 3, "Three points are gone when they join");
            helper.succeed();
        } finally {
            admin.setData(journey, admin.getData(journey).take(-100));
            cleanUp(server, profile, admin, joined);
        }
    }

    @GameTest(template = "rewind_empty", batch = "admin.offline.codec", timeoutTicks = 40)
    public static void offlineEntriesSurviveTheNetworkCodecAndTheSave(GameTestHelper helper) {
        var entry = new AdminStatePayload.PlayerEntry(UUID.randomUUID(), "Away", "heroesevolved:quake", true, 4, 900, 4800,
                0, 0, false, false, "offline, saved 3 h ago", "", "", false, "Class Offense  |  2 skills, 1 point free",
                java.util.List.of("Set Level 6  (op)", "/heroesevolved power give Away x"), java.util.List.of(),
                java.util.List.of(new AdminStatePayload.Tree("heroesevolved:quake", true, "Offense", 9, 2, 1, 1, 0, 7, 5,
                        java.util.List.of("Aftershock", "Fault Line"))));
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            AdminStatePayload.PlayerEntry.STREAM_CODEC.encode(buffer, entry);
            helper.assertTrue(entry.equals(AdminStatePayload.PlayerEntry.STREAM_CODEC.decode(buffer)), "An offline entry and its waiting list round-trip");
        } finally { buffer.release(); }
        var data = new OfflineEdits();
        UUID id = UUID.randomUUID();
        data.queue(id, "Away", OfflineEdits.action(Action.SET_CLASS, "defense", 0, "op", "Class: Defense"));
        data.queue(id, "Away", OfflineEdits.command("heroesevolved power level " + OfflineEdits.NAME + " 3", "heroesevolved power level Away 3", 2, "op"));
        var registries = helper.getLevel().registryAccess();
        var tag = data.save(new CompoundTag(), registries);
        try {
            var load = OfflineEdits.class.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
            load.setAccessible(true);
            var copy = (OfflineEdits) load.invoke(null, tag, registries);
            helper.assertTrue(copy.pending(id).equals(data.pending(id)) && "Away".equals(copy.name(id)), "Waiting edits survive a restart");
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        helper.succeed();
    }
}
