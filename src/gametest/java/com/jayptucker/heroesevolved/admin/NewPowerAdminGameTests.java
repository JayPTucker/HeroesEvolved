package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.SleeperData;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.jayptucker.heroesevolved.admin.OfflineAdminGameTests.*;

/**
 * The console's controls for who gets which of the new world's powers ({@code newpower/Choices}): for somebody who isn't
 * online, from the menu and from chat, at once and not at their login; and nothing at all without permission.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewPowerAdminGameTests {
    @GameTest(template = "rewind_empty", batch = "admin.newpower", timeoutTicks = 40)
    public static void aPowerIsSetAndAPlayerMarkedWhetherTheyAreOnlineOrNot(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        Choices.clearAll(server);
        var admin = operator(h);
        GameProfile away = saved(h, "NewAway"), other = saved(h, "NewOther");
        UUID id = away.getId();
        try {
            SleeperData data = SleeperData.get(server);
            AdminService.handle(admin, new AdminActionPayload(Action.NEW_POWER_SET, id, NewPowers.REDSHIFT.toString(), 0));
            AdminService.handle(admin, new AdminActionPayload(Action.NEW_POWER_MARK, id, "", 1));
            h.assertTrue(NewPowers.REDSHIFT.equals(data.set(id)) && data.marked().containsKey(id) && OfflineEdits.get(server).pending(id).isEmpty(), "Set at once: nothing waits for their login");
            var its = entry(admin, id);
            h.assertTrue(!its.online() && its.newPower().set().equals(NewPowers.REDSHIFT.toString()) && its.newPower().marked() && its.newPower().known()
                    && its.newPower().line().equals("Set: Redshift | Priority player | Not drawn yet: they haven't crossed"), "The menu shows it: " + its.newPower());
            // What the menu is sent, encoded and read back.
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            AdminStatePayload.PlayerEntry.STREAM_CODEC.encode(buffer, its);
            h.assertTrue(AdminStatePayload.PlayerEntry.STREAM_CODEC.decode(buffer).newPower().equals(its.newPower()) && buffer.readableBytes() == 0, "It survives the trip to the client");
            var row = AdminEvents.describe(server, admin).stream().filter(e -> e.id().equals(AdminEvents.NEW_POWERS)).findFirst().orElseThrow();
            h.assertTrue(row.status().contains("Redshift: NewAway (set)") && row.status().contains("Priority players (1 of 4): NewAway"), "and so does the row: " + row.status());

            // From chat, by name; moving it to somebody else says so.
            var chat = admin.createCommandSourceStack();
            server.getCommands().performPrefixedCommand(chat, "heroesevolved newworld power set NewOther redshift");
            h.assertTrue(NewPowers.REDSHIFT.equals(data.set(other.getId())) && data.set(id) == null, "One player each");
            server.getCommands().performPrefixedCommand(chat, "heroesevolved newworld power mark NewOther");
            server.getCommands().performPrefixedCommand(chat, "heroesevolved newworld power unmark NewAway");
            h.assertTrue(data.marked().keySet().equals(java.util.Set.of(other.getId())), "Marked and unmarked: " + data.marked());
            server.getCommands().performPrefixedCommand(chat, "heroesevolved player NewAway new_power_set aurora");
            h.assertTrue(NewPowers.AURORA.equals(data.set(id)), "By the players' command too");
            server.getCommands().performPrefixedCommand(chat, "heroesevolved newworld power clear NewOther");
            h.assertTrue(data.set(other.getId()) == null && data.marked().isEmpty() && data.set(id) != null, "One player cleared");
            h.assertTrue(AdminService.request(server, null, "Server", new AdminActionPayload(Action.NEW_POWER_SET, id, "pyrokinesis", 0)).contains("isn't one of"), "Only the new world's");
            h.assertTrue(AdminService.request(server, null, "Server", new AdminActionPayload(Action.NEW_POWER_SET, UUID.randomUUID(), "shade", 0)).contains("doesn't know"), "Never for nobody");
            AdminService.handle(admin, new AdminActionPayload(Action.NEW_POWER_CLEAR_ALL, id, "", 0));
            h.assertTrue(data.choices().isEmpty() && data.marked().isEmpty(), "All of it cleared");
            h.assertTrue(server.getCommands().getDispatcher().findNode(java.util.List.of("heroesevolved", "newworld", "power", "set")) != null
                    && AdminCommands.describe(admin).stream().anyMatch(line -> line.contains("newworld power set")), "The Commands tab finds them");
        } finally {
            Choices.clearAll(server);
            cleanUp(server, away, admin);
            cleanUp(server, other);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.newpower.permissions", timeoutTicks = 40)
    public static void nobodyWithoutPermissionDecidesAnything(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        Choices.clearAll(server);
        var stranger = online(h, new GameProfile(UUID.randomUUID(), "new-stranger"));
        var away = saved(h, "NewSafe");
        try {
            SleeperData data = SleeperData.get(server);
            Choices.set(server, away.getId(), NewPowers.SUNBORN);
            h.assertTrue(!AdminService.isAdmin(stranger), "Fixture is not an operator");
            for (Action action : AdminService.CHOICES) AdminService.handle(stranger, new AdminActionPayload(action, away.getId(), "aurora", 1));
            for (String line : new String[]{"set NewSafe aurora", "mark NewSafe", "clear NewSafe", "clearall"})
                server.getCommands().performPrefixedCommand(stranger.createCommandSourceStack(), "heroesevolved newworld power " + line);
            h.assertTrue(NewPowers.SUNBORN.equals(data.set(away.getId())) && data.marked().isEmpty() && data.choices().size() == 1, "Nothing they sent did anything");
        } finally {
            Choices.clearAll(server);
            cleanUp(server, away, stranger);
        }
        h.succeed();
    }
}
