package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.OfflineEdits;
import com.jayptucker.heroesevolved.admin.OfflinePlayers;
import com.jayptucker.heroesevolved.admin.PowerMove;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.events.PowerOwnershipEvents;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.newpower.SleepersGameTests.*;

/**
 * An admin moves one of the new world's powers ({@code admin/PowerMove}): awake or asleep as it was, out of somebody who
 * may be away; whoever had it is dealt another; and Worldwalking goes with the shards of the blade. The old world's
 * part, and more than one player with the same power, are in {@code admin/PowerMoveGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MovedGameTests {
    private static final ResourceLocation FIRE = ModAbilities.PYROKINESIS_ID, ICE = ModAbilities.CRYOKINESIS_ID;

    private static void settle(MinecraftServer server, List<ServerPlayer> who) {
        long now = server.overworld().getGameTime();
        for (int t = 0; t <= 400; t += 100) Sleepers.tick(server, who, now + t);
    }
    private static ResourceLocation power(ServerPlayer p) { return PlayerAbilityService.getData(p).assignedPower().map(java.util.Map.Entry::getKey).orElse(null); }
    /** Woken in them, as the story does it. */
    private static void wake(ServerPlayer p, ResourceLocation power) {
        PlayerAbilityService.replaceWithAbility(p, power);
        SleeperData.Sleeper s = SleeperData.get(p.getServer()).of(p.getUUID());
        s.power = power;
        s.woke = true;
    }
    /** They log out: only their saved file is left. */
    private static void leaves(ServerPlayer p) throws Exception {
        MinecraftServer server = p.getServer();
        Files.createDirectories(OfflinePlayers.file(server, p.getUUID()).getParent());
        NbtIo.writeCompressed(NbtUtils.addCurrentDataVersion(p.saveWithoutId(new CompoundTag())), OfflinePlayers.file(server, p.getUUID()));
        OfflinePlayers.forget();
        OfflineEdits.get(server).seen(p.getUUID(), "SealAway");
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
    }
    /** They log in again where they were, with what their file said. */
    private static void returns(ServerPlayer p) {
        p.revive();
        p.serverLevel().addNewPlayer(p);
        p.setOnGround(true);
        PowerOwnershipEvents.login(new PlayerEvent.PlayerLoggedInEvent(p));
    }
    private static void finish(GameTestHelper h, ServerPlayer... who) {
        for (ServerPlayer p : who) {
            try { Files.deleteIfExists(OfflinePlayers.file(p.getServer(), p.getUUID())); } catch (java.io.IOException ignored) { }
        }
        OfflinePlayers.forget();
        MinecraftServer server = h.getLevel().getServer();
        NewWorldData.get(server).bearer(null, "");
        done(h, who);
        PowerOwnershipTestSupport.replace(server, new PowerOwnershipSavedData());
    }

    /** Redshift, awake in somebody who stopped playing, goes to somebody whose own still sleeps; both are settled after. */
    @GameTest(template = "rewind_empty", batch = "moved.awake", timeoutTicks = 200)
    public static void anAwakePowerLeavesSomebodyWhoIsAway(GameTestHelper h) throws Exception {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer mia = landed(h, FIRE), tom = landed(h, ICE), zed = landed(h, FIRE);
        try {
            wake(mia, NewPowers.REDSHIFT);
            settle(server, List.of(tom, zed));
            ResourceLocation slept = asleep(tom);
            h.assertTrue(slept != null && asleep(zed) != null, "Two more, theirs asleep");
            leaves(mia);
            h.assertTrue(PowerMove.names(server, NewPowers.REDSHIFT, null).equals(List.of("SealAway (offline)")), "Who has it: " + PowerMove.names(server, NewPowers.REDSHIFT, null));
            String said = PowerMove.move(server, mia.getUUID(), tom.getUUID());
            h.assertTrue(said.startsWith("Redshift went from SealAway to SealTester, awake.") && said.contains("no longer has " + Choices.label(slept)) && said.contains("when they come back"), "What came of it: " + said);
            h.assertTrue(awake(tom) && NewPowers.REDSHIFT.equals(power(tom)) && !Sleepers.owed(tom), "Awake in the other");
            h.assertTrue(PowerOwnershipSavedData.get(server).owner(slept).isEmpty() && !Sleepers.held(server, Set.of()).containsKey(slept), "What slept in them is free: " + slept);
            settle(server, List.of(tom, zed));
            h.assertTrue(NewPowers.REDSHIFT.equals(power(tom)) && asleep(zed) != null, "Nobody else is dealt anything for it");

            // Back: it isn't theirs, and they are dealt one like anyone, once they are on their feet.
            returns(mia);
            h.assertTrue(power(mia) == null && Sleepers.owed(mia), "Gone as they join, and they are due another");
            settle(server, List.of(mia, tom, zed));
            h.assertTrue(asleep(mia) != null && !NewPowers.REDSHIFT.equals(asleep(mia)) && !asleep(mia).equals(asleep(zed)), "which sleeps in them: " + asleep(mia));
        } catch (RuntimeException | AssertionError failure) { finish(h, mia, tom, zed); throw failure; }
        finish(h, mia, tom, zed);
        h.succeed();
    }

    /** One that sleeps goes over asleep, and wakes there as it would have; what was set for the one is set for the other. */
    @GameTest(template = "rewind_empty", batch = "moved.asleep", timeoutTicks = 200)
    public static void aSleepingPowerLiesDownInTheOther(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer mia = landed(h, FIRE), tom = landed(h, ICE);
        try {
            Choices.set(server, mia.getUUID(), NewPowers.SHADE);
            settle(server, List.of(mia, tom));
            h.assertTrue(NewPowers.SHADE.equals(asleep(mia)), "Shade in one of them");
            String said = PowerMove.move(server, mia.getUUID(), tom.getUUID());
            SleeperData data = SleeperData.get(server);
            SleeperData.Sleeper s = data.sleeper(tom.getUUID());
            h.assertTrue(said.contains("asleep.") && NewPowers.SHADE.equals(asleep(tom)) && s.power.equals(NewPowers.SHADE) && s.given != SleeperData.Sleeper.NEVER && !s.woke, "It sleeps in the other, from today: " + said);
            h.assertTrue(NewPowers.SHADE.equals(data.set(tom.getUUID())) && data.set(mia.getUUID()) == null, "and is set for them now");
            h.assertTrue(power(mia) == null && Sleepers.owed(mia), "The first is due another");
            settle(server, List.of(mia, tom));
            h.assertTrue(asleep(mia) != null && NewPowers.SHADE.equals(asleep(tom)) && new HashSet<>(List.of(asleep(mia), asleep(tom))).size() == 2, "and has it: " + asleep(mia));
        } catch (RuntimeException | AssertionError failure) { finish(h, mia, tom); throw failure; }
        finish(h, mia, tom);
        h.succeed();
    }

    /** Worldwalking and the shards go together, from somebody who is away; and whoever carried them loses them with any other power. */
    @GameTest(template = "rewind_empty", batch = "moved.shards", timeoutTicks = 200)
    public static void theShardsGoWithWorldwalking(GameTestHelper h) throws Exception {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        PowerOwnershipSavedData.get(server).release(NewPowers.WORLDWALKING);
        NewWorldData.get(server).bearer(null, "");
        ServerPlayer mia = landed(h, FIRE), tom = landed(h, ICE);
        try {
            Choices.set(server, mia.getUUID(), NewPowers.WORLDWALKING);
            h.assertTrue(Bearer.is(mia), "The shards are in the first");
            wake(mia, NewPowers.WORLDWALKING);
            settle(server, List.of(tom));
            leaves(mia);
            String said = PowerMove.move(server, mia.getUUID(), tom.getUUID());
            h.assertTrue(said.contains("The shards of the blade went with it.") && Bearer.is(tom) && awake(tom) && NewPowers.WORLDWALKING.equals(power(tom)), "With the shards, awake: " + said);
            h.assertTrue(tom.getMaxHealth() == 16, "and the steel in two of their hearts: " + tom.getMaxHealth());
            returns(mia);
            h.assertTrue(power(mia) == null && !Bearer.is(mia) && Sleepers.owed(mia), "Whoever was away has neither, and is due one");
            settle(server, List.of(mia, tom));
            ResourceLocation next = asleep(mia);
            h.assertTrue(next != null, "They are dealt one");

            // The other way round: whoever has the shards is given another power.
            said = PowerMove.move(server, mia.getUUID(), tom.getUUID());
            h.assertTrue(said.contains("They carried the shards of the blade: nobody does now") && NewWorldData.get(server).bearer() == null && next.equals(asleep(tom)), "The shards are let go, and it says so: " + said);
            h.assertTrue(PowerOwnershipSavedData.get(server).owner(NewPowers.WORLDWALKING).isEmpty(), "with Worldwalking");
        } catch (RuntimeException | AssertionError failure) { finish(h, mia, tom); throw failure; }
        finish(h, mia, tom);
        h.succeed();
    }

    /** Neither world's powers go into the other. */
    @GameTest(template = "rewind_empty", batch = "moved.worlds", timeoutTicks = 200)
    public static void noPowerGoesFromOneWorldIntoTheOther(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer old = hero(h, FIRE), crossed = landed(h, ICE);
        try {
            old.serverLevel().addNewPlayer(old);
            wake(crossed, NewPowers.ENTROPY);
            h.assertTrue(PowerMove.move(server, old.getUUID(), crossed.getUUID()).contains("no old power goes there"), "No old power into the new world");
            h.assertTrue(PowerMove.move(server, crossed.getUUID(), old.getUUID()).contains("hasn't crossed into the new world"), "and none of the new world's out of it");
            h.assertTrue(FIRE.equals(power(old)) && NewPowers.ENTROPY.equals(power(crossed)), "Both keep theirs");
        } catch (RuntimeException | AssertionError failure) { finish(h, old, crossed); throw failure; }
        finish(h, old, crossed);
        h.succeed();
    }

    /** Two with the same new power, there because an admin said so: the console names them both, and nothing it sets takes one from either. */
    @GameTest(template = "rewind_empty", batch = "moved.shared", timeoutTicks = 200)
    public static void twoWithTheSameNewPowerAreBothNamed(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer a = landed(h, FIRE), b = landed(h, ICE), c = landed(h, FIRE);
        try {
            wake(a, NewPowers.REDSHIFT);
            h.assertTrue(PowerMove.give(b, NewPowers.REDSHIFT, true, true).endsWith("SealTester has it too."), "Both have it");
            settle(server, List.of(a, b, c));
            h.assertTrue(awake(a) && awake(b) && NewPowers.REDSHIFT.equals(power(a)) && NewPowers.REDSHIFT.equals(power(b)) && asleep(c) != null && !NewPowers.REDSHIFT.equals(asleep(c)), "and keep it; a third is dealt another");
            h.assertTrue(PowerMove.holders(server, NewPowers.REDSHIFT).equals(List.of(a.getUUID(), b.getUUID())), "The menu has both");
            h.assertTrue(Choices.summary(server).getFirst().contains("Redshift: SealTester (woken), SealTester (woken)"), "and so does who gets which: " + Choices.summary(server).getFirst());
            h.assertTrue(Choices.set(server, c.getUUID(), NewPowers.REDSHIFT).contains("has already woken in") && SleeperData.get(server).set(c.getUUID()) == null, "Setting it for a third is refused, and says what to do instead");
        } catch (RuntimeException | AssertionError failure) { finish(h, a, b, c); throw failure; }
        finish(h, a, b, c);
        h.succeed();
    }
}
