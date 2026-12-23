package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.events.PowerOwnershipEvents;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.admin.OfflineAdminGameTests.*;

/**
 * An admin moves a power from somebody, here or not, to somebody who is, and lets more than one player have the same:
 * who has what after it, whose it is when one of them lets go, what whoever was away finds as they join, and that nobody
 * without permission does any of it. The new world's part is in {@code newpower/MovedGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PowerMoveGameTests {
    private static final ResourceLocation FIRE = ModAbilities.PYROKINESIS_ID, ICE = ModAbilities.CRYOKINESIS_ID, SPEED = ModAbilities.SUPERSPEED_ID;

    private static PowerOwnershipSavedData owners(MinecraftServer server) { return PowerOwnershipSavedData.get(server); }
    private static boolean has(ServerPlayer p, ResourceLocation power, boolean awake) { return PlayerAbilityService.getData(p).ability(power).filter(a -> a.isUnlocked() == awake).isPresent(); }
    private static boolean owns(MinecraftServer server, ResourceLocation power, UUID id) { return owners(server).owner(power).filter(id::equals).isPresent(); }

    /** Someone who is here, in the player list, with {@code power} awake and theirs (null: nothing). */
    private static ServerPlayer here(GameTestHelper h, String name, ResourceLocation power) {
        var p = online(h, new GameProfile(UUID.randomUUID(), name));
        index(p.getServer()).put(p.getUUID(), p);
        listed(p.getServer()).add(p);
        if (power != null) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(power));
            owners(p.getServer()).claim(power, p.getUUID());
        }
        return p;
    }
    /** Someone who left with {@code power}, theirs. */
    private static GameProfile left(GameTestHelper h, String name, ResourceLocation power, boolean awake) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        GameProfile profile = saved(h, name);
        var body = new FakePlayer(h.getLevel(), profile);
        body.setPos(h.absolutePos(new BlockPos(1, 2, 1)).getCenter());
        body.setData(ModDataAttachments.PLAYER_ABILITIES, awake ? PlayerAbilityData.empty().replaceWithUnlockedPower(power) : PlayerAbilityData.empty().assignDormant(power));
        NbtIo.writeCompressed(NbtUtils.addCurrentDataVersion(body.saveWithoutId(new CompoundTag())), OfflinePlayers.file(server, profile.getId()));
        OfflinePlayers.forget();
        owners(server).claim(power, profile.getId());
        return profile;
    }
    private static void login(ServerPlayer p) { PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(p)); }
    private static void restart(MinecraftServer server) {
        CompoundTag kept = owners(server).save(new CompoundTag(), server.registryAccess());
        PowerOwnershipTestSupport.replace(server, PowerOwnershipSavedData.load(kept, server.registryAccess()));
    }
    private static void free(MinecraftServer server) { PowerOwnershipTestSupport.replace(server, new PowerOwnershipSavedData()); }

    /** The one it is for: they stopped playing. It goes at once, and if they are ever back they have another. */
    @GameTest(template = "rewind_empty", batch = "admin.move", timeoutTicks = 60)
    public static void thePowerOfSomebodyWhoLeftGoesToSomebodyWhoIsHere(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        free(server);
        var admin = operator(h);
        GameProfile mia = left(h, "MoveMia", FIRE, true);
        ServerPlayer tom = here(h, "MoveTom", ICE), back = null;
        PlayerProgressionService.setPowerLevel(tom, 7);
        try {
            byte[] file = Files.readAllBytes(OfflinePlayers.file(server, mia.getId()));
            h.assertTrue(PowerMove.names(server, FIRE, null).equals(List.of("MoveMia (offline)")), "The menu says who has it: " + PowerMove.names(server, FIRE, null));
            AdminService.handle(admin, new AdminActionPayload(Action.MOVE_POWER, mia.getId(), tom.getUUID().toString(), 0));
            h.assertTrue(has(tom, FIRE, true) && owns(server, FIRE, tom.getUUID()), "It is theirs, awake as it was");
            h.assertTrue(PlayerProgressionService.getPowerLevel(tom) == 7, "at their own Power Level");
            h.assertTrue(owners(server).owner(ICE).isEmpty(), "What they had is free");
            h.assertTrue(OfflineEdits.get(server).pending(mia.getId()).isEmpty() && Arrays.equals(file, Files.readAllBytes(OfflinePlayers.file(server, mia.getId()))), "Nothing waits, and no saved file is written");
            h.assertTrue(entry(admin, mia.getId()).powerId().isEmpty() && PowerMove.names(server, FIRE, null).equals(List.of("MoveTom")), "The menu knows whoever left has it no more");
            h.assertTrue(PowerMove.move(server, mia.getId(), tom.getUUID()).equals("MoveMia has no power to move."), "It can't go twice");

            // The world is loaded again before they are back.
            restart(server);
            owners(server).importLegacyPlayer(mia.getId(), NbtIo.readCompressed(OfflinePlayers.file(server, mia.getId()), net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
            h.assertTrue(owns(server, FIRE, tom.getUUID()) && !PowerOwnershipSavedData.holds(server, mia.getId(), FIRE), "Kept through a restart");

            back = join(h, mia);
            h.assertTrue(has(back, FIRE, true), "(Their file still has it)");
            login(back);
            var theirs = PlayerAbilityService.getData(back).assignedPower().orElseThrow();
            h.assertTrue(!theirs.getKey().equals(FIRE) && !theirs.getValue().isUnlocked() && owns(server, theirs.getKey(), back.getUUID()), "Back, another sleeps in them: " + theirs.getKey());
            h.assertTrue(has(tom, FIRE, true) && owns(server, FIRE, tom.getUUID()) && owners(server).sharers(FIRE).isEmpty(), "and what moved stays moved");
            login(back);
            h.assertTrue(has(back, theirs.getKey(), false), "Once");
        } finally { cleanUp(server, mia, admin, tom, back); free(server); }
        h.succeed();
    }

    /** Both here, from chat: one that sleeps goes over asleep, and whoever gave it up has another at once. */
    @GameTest(template = "rewind_empty", batch = "admin.move", timeoutTicks = 60)
    public static void betweenTwoWhoAreHereItGoesAsItIs(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        free(server);
        ServerPlayer mia = here(h, "HereMia", null), tom = here(h, "HereTom", null);
        try {
            PlayerAbilityService.assignDormantAbility(mia, SPEED);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved power move HereMia HereTom");
            h.assertTrue(has(tom, SPEED, false) && owns(server, SPEED, tom.getUUID()), "Asleep, as it was");
            var other = PlayerAbilityService.getData(mia).assignedPower().orElseThrow();
            h.assertTrue(!other.getKey().equals(SPEED) && !other.getValue().isUnlocked() && owns(server, other.getKey(), mia.getUUID()), "and another in the one it left: " + other.getKey());
            // The players' command, as every button has one.
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved player HereTom move_power HereMia");
            h.assertTrue(has(mia, SPEED, false) && !PlayerAbilityService.getData(tom).hasAbility(SPEED) && owners(server).owner(other.getKey()).filter(mia.getUUID()::equals).isEmpty(), "Back again, and what they had meanwhile is let go");
        } finally { remove(server, mia); remove(server, tom); free(server); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.move", timeoutTicks = 60)
    public static void whatCantMoveSaysWhy(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        free(server);
        GameProfile away = left(h, "WhyAway", FIRE, true);
        ServerPlayer tom = here(h, "WhyTom", ICE), none = here(h, "WhyNone", null);
        var stranger = online(h, new GameProfile(UUID.randomUUID(), "why-stranger"));
        try {
            h.assertTrue(PowerMove.move(server, tom.getUUID(), away.getId()).contains("isn't here"), "Whoever gets it has to be online");
            h.assertTrue(PowerMove.move(server, tom.getUUID(), tom.getUUID()).startsWith("Pick somebody else"), "Not to themselves");
            h.assertTrue(PowerMove.move(server, none.getUUID(), tom.getUUID()).equals("WhyNone has no power to move."), "Nothing to move");
            h.assertTrue(PowerMove.move(server, UUID.randomUUID(), tom.getUUID()).contains("doesn't know"), "Nobody the server knows");
            h.assertTrue(PowerMove.move(server, away.getId(), null).startsWith("Pick who"), "Nobody picked");
            h.assertTrue(PowerMove.give(none, FIRE, true, true).startsWith("Gave ") && PowerMove.move(server, away.getId(), none.getUUID()).contains("has Pyrokinesis too"), "Nor to somebody who has it as well");
            h.assertTrue(has(tom, ICE, true) && owns(server, FIRE, away.getId()) && owns(server, ICE, tom.getUUID()), "and none of that moved anything");

            h.assertTrue(!AdminService.isAdmin(stranger), "Fixture is not an operator");
            AdminService.handle(stranger, new AdminActionPayload(Action.MOVE_POWER, away.getId(), tom.getUUID().toString(), 0));
            AdminService.handle(stranger, new AdminActionPayload(Action.GIVE_POWER, stranger.getUUID(), FIRE.toString(), 1));
            for (String line : new String[]{"power move WhyAway WhyTom", "power share why-stranger pyrokinesis", "player WhyAway move_power WhyTom"})
                server.getCommands().performPrefixedCommand(stranger.createCommandSourceStack(), "heroesevolved " + line);
            h.assertTrue(has(tom, ICE, true) && !PlayerAbilityService.getData(stranger).hasAssignedPower() && owns(server, FIRE, away.getId()), "Without permission nothing happens");
        } finally { cleanUp(server, away, tom, none, stranger); free(server); }
        h.succeed();
    }

    /** Refused until an admin says both; then it is each of theirs, through logins, restarts and the first of them letting go. */
    @GameTest(template = "rewind_empty", batch = "admin.share", timeoutTicks = 60)
    public static void moreThanOneCanHaveTheSamePower(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        free(server);
        var admin = operator(h);
        ServerPlayer a = here(h, "ShareA", FIRE), b = here(h, "ShareB", ICE), c = here(h, "ShareC", null), d = here(h, "ShareD", null);
        try {
            String said = AdminService.request(server, admin, "op", new AdminActionPayload(Action.GIVE_POWER, b.getUUID(), FIRE.toString(), 0));
            h.assertTrue(said.contains("One player has each power, and ShareA has Pyrokinesis") && said.contains("power share") && has(b, ICE, true), "One each, unless they say so: " + said);
            said = AdminService.request(server, admin, "op", new AdminActionPayload(Action.GIVE_POWER, b.getUUID(), FIRE.toString(), 1));
            h.assertTrue(said.equals("Gave ShareB Pyrokinesis (awake). ShareA has it too."), "Said so: " + said);
            h.assertTrue(has(a, FIRE, true) && has(b, FIRE, true) && owns(server, FIRE, a.getUUID()) && owners(server).shares(FIRE, b.getUUID()) && owners(server).owner(ICE).isEmpty(), "Both have it, and what they had is free");
            // From chat, asleep; the whole of them by a selector's list works the same.
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved power share ShareC pyrokinesis dormant");
            h.assertTrue(has(c, FIRE, false) && owners(server).sharers(FIRE).equals(Set.of(b.getUUID(), c.getUUID())), "A third, asleep");
            // Awake to asleep and back, it is still theirs.
            h.assertTrue(PowerMove.give(b, FIRE, false, true).startsWith("Gave ") && has(b, FIRE, false) && owners(server).shares(FIRE, b.getUUID()), "Put to sleep, shared all the same");
            h.assertTrue(PowerMove.give(b, FIRE, true, false).startsWith("Gave ") && has(b, FIRE, true) && owners(server).shares(FIRE, b.getUUID()), "Theirs already: nobody has to say both again");
            h.assertTrue(PowerMove.give(b, FIRE, true, true).contains("already has that power awake"), "They have it");

            // What the menu is sent, encoded and read back.
            AdminStatePayload state = AdminService.state(admin, false, a.getUUID(), "");
            h.assertTrue(state.holders().stream().filter(x -> x.power().equals(FIRE.toString())).map(AdminStatePayload.Holder::name).toList().equals(List.of("ShareA", "ShareC", "ShareB")), "The menu shows everyone, the owner first: " + state.holders());
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            AdminStatePayload.STREAM_CODEC.encode(buffer, state);
            h.assertTrue(AdminStatePayload.STREAM_CODEC.decode(buffer).holders().equals(state.holders()) && buffer.readableBytes() == 0, "It survives the trip to the client");

            restart(server);
            for (ServerPlayer p : List.of(a, b, c)) login(p);
            h.assertTrue(has(a, FIRE, true) && has(b, FIRE, true) && has(c, FIRE, false), "Everyone keeps it through a restart and a login");

            // Its owner loses it: it belongs to whoever has shared it longest, and is nobody else's to be given.
            AdminService.request(server, admin, "op", new AdminActionPayload(Action.REMOVE_POWER, a.getUUID(), "", 0));
            h.assertTrue(!PlayerAbilityService.getData(a).hasAssignedPower() && has(b, FIRE, true) && has(c, FIRE, false), "Removed from one of them");
            h.assertTrue(PowerMove.give(d, FIRE, true, false).contains("One player has each power") && !PlayerAbilityService.getData(d).hasAssignedPower(), "It isn't free for a fourth: the others have it");
            h.assertTrue(owners(server).owner(FIRE).filter(id -> id.equals(b.getUUID()) || id.equals(c.getUUID())).isPresent() && owners(server).sharers(FIRE).size() == 1, "One of the two owns it, the other shares it");
            for (ServerPlayer p : List.of(b, c)) login(p);
            h.assertTrue(has(b, FIRE, true) && has(c, FIRE, false), "and both still have it");
            // Moving one of theirs leaves the other's alone.
            h.assertTrue(PowerMove.move(server, b.getUUID(), d.getUUID()).startsWith("Pyrokinesis went from ShareB to ShareD, awake.") && has(d, FIRE, true) && has(c, FIRE, false) && !PlayerAbilityService.getData(b).hasAbility(FIRE), "Shared by the one it went to now");
            login(d); login(c);
            h.assertTrue(has(d, FIRE, true) && has(c, FIRE, false), "for good");
        } finally { remove(server, admin); server.getPlayerList().getOps().remove(admin.getGameProfile()); for (ServerPlayer p : List.of(a, b, c, d)) remove(server, p); free(server); }
        h.succeed();
    }

    /** Somebody who isn't here can share one too: it waits for their login, and the menu says it will be shared. */
    @GameTest(template = "rewind_empty", batch = "admin.share", timeoutTicks = 60)
    public static void sharingWithSomebodyWhoIsAwayWaitsForTheirLogin(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        free(server);
        var admin = operator(h);
        GameProfile away = saved(h, "ShareAway"), chat = saved(h, "ShareChat");
        ServerPlayer a = here(h, "ShareOne", FIRE), back = null, second = null;
        try {
            String said = AdminService.request(server, admin, "op", new AdminActionPayload(Action.GIVE_POWER, away.getId(), FIRE.toString(), 1));
            h.assertTrue(said.contains("ShareOne has that power now: they will share it."), "Said: " + said);
            h.assertTrue(OfflineEdits.get(server).pending(away.getId()).getFirst().label().equals("Give Pyrokinesis (awake, shared)"), "Waiting: " + OfflineEdits.get(server).pending(away.getId()));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved power share ShareChat pyrokinesis");
            back = join(h, away); second = join(h, chat);
            for (ServerPlayer p : List.of(back, second)) { login(p); OfflineEdits.login(new PlayerEvent.PlayerLoggedInEvent(p)); }
            h.assertTrue(has(back, FIRE, true) && has(second, FIRE, true) && has(a, FIRE, true) && owners(server).sharers(FIRE).size() == 2, "All three have it: " + owners(server).sharers(FIRE));
        } finally { cleanUp(server, away, admin, a, back); cleanUp(server, chat, second); free(server); }
        h.succeed();
    }

    /** One of the new world's powers, given in the old one for a test, still can be; the menu finds the way to it by its words. */
    @GameTest(template = "rewind_empty", batch = "admin.share", timeoutTicks = 60)
    public static void theSearchAndTheCommandsTabFindBoth(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var admin = operator(h);
        try {
            var rows = new AdminLayout.Rows() {
                @Override public String title(String row) { return null; }
                @Override public List<String> buttons(String row) { return List.of(); }
            };
            for (String words : new String[]{"move power", "same power", "share"})
                h.assertTrue(AdminLayout.find(words, AdminLayout.Side.OLD, rows).stream().anyMatch(f -> f.part() == AdminLayout.Part.POWER), "Found by \"" + words + "\"");
            for (String line : new String[]{"power move", "power share"})
                h.assertTrue(AdminCommands.describe(admin).stream().anyMatch(c -> c.contains(line)), "The Commands tab has " + line);
            h.assertTrue(NewPowers.is(NewPowers.REDSHIFT) && PowerMove.give(admin, NewPowers.REDSHIFT, true, false).startsWith("Gave "), "Given in the old world, for a test");
        } finally { remove(server, admin); server.getPlayerList().getOps().remove(admin.getGameProfile()); free(server); }
        h.succeed();
    }
}
