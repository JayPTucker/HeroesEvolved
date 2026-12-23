package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.newpower.SleepersGameTests.*;

/**
 * Who gets the main four (Worldwalking, Redshift, Aurora, Sunborn), and what an operator can decide about it: the draw's
 * order for one to six people, marked players first, a power set for somebody before all of that; kept through a restart,
 * for people who aren't there too, and not to be changed once theirs has woken. The shards' part of it is in
 * {@code WakingGameTests}, the menu's and the commands' in {@code NewPowerAdminGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ChoicesGameTests {
    private static final ResourceLocation FIRE = ModAbilities.PYROKINESIS_ID, ICE = ModAbilities.CRYOKINESIS_ID, SPEED = ModAbilities.SUPERSPEED_ID, TIME = ModAbilities.TIME_MANIPULATION_ID;
    private static UUID id(int i) { return new UUID(9, i); }

    /** Everybody's power, by their place in {@code old}; whoever had Space-Time has the shards, and draws nothing. */
    private static ResourceLocation[] deal(int seed, Draw.Wishes wishes, ResourceLocation... old) {
        Map<UUID, ResourceLocation> who = new LinkedHashMap<>();
        for (int i = 0; i < old.length; i++) if (!TIME.equals(old[i])) who.put(id(i), old[i]);
        var drawn = Draw.draw(who, wishes, NewPowers.DRAWN, Map.of(), RandomSource.create(seed));
        ResourceLocation[] out = new ResourceLocation[old.length];
        for (int i = 0; i < old.length; i++) out[i] = TIME.equals(old[i]) ? NewPowers.WORLDWALKING : drawn.get(id(i));
        return out;
    }

    // ---- The draw

    /** One, two, three, four and six people, with and without somebody who had Space-Time and a former speedster. */
    @GameTest(template = "rewind_empty", batch = "choices.draw")
    public static void theMainFourAreDealtFirstAndSomebodyAlwaysHasRedshift(GameTestHelper h) {
        for (int people : new int[]{1, 2, 3, 4, 6}) for (boolean time : new boolean[]{false, true}) for (boolean speedster : new boolean[]{false, true}) {
            ResourceLocation[] old = new ResourceLocation[people];
            Arrays.fill(old, FIRE);
            if (time) old[0] = TIME;
            if (speedster) old[people - 1] = SPEED;
            boolean had = time && !(speedster && people == 1);
            Set<ResourceLocation> last = new HashSet<>();
            for (int seed = 0; seed < 120; seed++) {
                ResourceLocation[] got = deal(seed, Draw.Wishes.NONE, old);
                List<ResourceLocation> all = List.of(got);
                String what = people + " people" + (had ? ", Space-Time" : "") + (speedster ? ", a speedster" : "") + ": " + all;
                h.assertTrue(new HashSet<>(all).size() == people, "One each: " + what);
                long main = all.stream().filter(NewPowers.MAIN::contains).count();
                h.assertTrue(main == Math.min(people, had ? 4 : 3), "The main ones before any other: " + what);
                int drawing = people - (had ? 1 : 0);
                h.assertTrue(drawing == 0 || all.contains(NewPowers.REDSHIFT), "Somebody has Redshift: " + what);
                if (speedster) h.assertTrue(NewPowers.REDSHIFT.equals(got[people - 1]) == (drawing == 1), "A former speedster only when there is nobody else: " + what);
                last.addAll(all);
            }
            // Three with a Space-Time player: Worldwalking, Redshift and Aurora. Sunborn waits for a fourth: without Aurora there is nobody for it to wake beside.
            if (people == 3 && had) h.assertTrue(last.equals(Set.of(NewPowers.WORLDWALKING, NewPowers.REDSHIFT, NewPowers.AURORA)), "Aurora before Sunborn: " + last);
        }
        h.assertTrue(NewPowers.REDSHIFT.equals(deal(1, Draw.Wishes.NONE, SPEED, SPEED)[0]) != NewPowers.REDSHIFT.equals(deal(1, Draw.Wishes.NONE, SPEED, SPEED)[1]), "Two speedsters: one of them has it");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "choices.draw")
    public static void theMarkedAreDealtTheMainOnesAndASetPowerBeatsEverything(GameTestHelper h) {
        for (int seed = 0; seed < 200; seed++) {
            Set<UUID> three = Set.of(id(1), id(3), id(5));
            var got = deal(seed, new Draw.Wishes(Map.of(), three), FIRE, ICE, FIRE, ICE, FIRE, ICE);
            h.assertTrue(Set.of(got[1], got[3], got[5]).equals(new HashSet<>(NewPowers.FIRST)), "The three marked have the three: " + Arrays.toString(got));
            got = deal(seed, new Draw.Wishes(Map.of(), Set.of(id(0), id(1), id(2), id(3))), FIRE, ICE, FIRE, ICE, FIRE, ICE);
            h.assertTrue(List.of(got).subList(0, 4).containsAll(NewPowers.FIRST), "Four marked for three: nobody unmarked has one: " + Arrays.toString(got));
            // A marked speedster still can't have Redshift while anyone else can.
            got = deal(seed, new Draw.Wishes(Map.of(), Set.of(id(0))), SPEED, FIRE, ICE);
            h.assertTrue(!NewPowers.REDSHIFT.equals(got[0]) && NewPowers.FIRST.contains(got[0]), "The marked speedster has one of the other two: " + Arrays.toString(got));

            // Set: against the rules, the order and the marks; and one set for somebody who isn't here is nobody else's.
            got = deal(seed, new Draw.Wishes(Map.of(id(0), NewPowers.REDSHIFT, id(2), NewPowers.ENTROPY, id(77), NewPowers.AURORA), Set.of(id(1), id(3))), SPEED, FIRE, FIRE, ICE);
            h.assertTrue(got[0].equals(NewPowers.REDSHIFT) && got[2].equals(NewPowers.ENTROPY), "What was set: " + Arrays.toString(got));
            h.assertTrue(!List.of(got).contains(NewPowers.AURORA) && List.of(got[1], got[3]).contains(NewPowers.SUNBORN), "Aurora waits for whom it is set for; Sunborn goes to one of the marked: " + Arrays.toString(got));
            // Even when everyone has to share.
            ResourceLocation[] many = new ResourceLocation[12];
            Arrays.fill(many, FIRE);
            h.assertTrue(!List.of(deal(seed, new Draw.Wishes(Map.of(id(77), NewPowers.AURORA), Set.of()), many)).contains(NewPowers.AURORA), "Nobody shares it either");
        }
        h.succeed();
    }

    // ---- In the world

    private static void restart(MinecraftServer server) {
        CompoundTag kept = SleeperData.get(server).save(new CompoundTag(), server.registryAccess());
        server.overworld().getDataStorage().set("heroesevolved_new_sleepers", SleeperData.load(kept, server.registryAccess()));
    }
    private static void settle(MinecraftServer server, List<ServerPlayer> who) {
        long now = server.overworld().getGameTime();
        for (int t = 0; t <= 400; t += 100) Sleepers.tick(server, who, now + t);
    }
    private static Set<ResourceLocation> asleepIn(List<ServerPlayer> who) {
        Set<ResourceLocation> out = new HashSet<>();
        for (ServerPlayer p : who) if (asleep(p) != null) out.add(asleep(p));
        return out;
    }

    /** Decided before anyone crosses, kept through a restart, and dealt so once they are down. */
    @GameTest(template = "rewind_empty", batch = "choices.before", timeoutTicks = 200)
    public static void whatIsSetBeforeAnyoneCrossesIsWhatTheyGet(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer a = hero(h, FIRE), b = hero(h, SPEED), c = hero(h, FIRE), d = hero(h, null);
        List<ServerPlayer> all = List.of(a, b, c, d);
        try {
            h.assertTrue(Choices.set(server, a.getUUID(), NewPowers.SHADE).startsWith("Shade is set for "), "Set");
            h.assertTrue(Choices.set(server, d.getUUID(), NewPowers.AURORA).startsWith("Aurora is set for "), "For somebody with no power too");
            h.assertTrue(Choices.mark(server, b.getUUID(), true).contains("1 of 4"), "Marked");
            restart(server);
            SleeperData data = SleeperData.get(server);
            h.assertTrue(NewPowers.SHADE.equals(data.set(a.getUUID())) && NewPowers.AURORA.equals(data.set(d.getUUID())) && data.marked().containsKey(b.getUUID()), "The world remembers all of it");

            all.forEach(p -> down(h, p));
            settle(server, all);
            h.assertTrue(NewPowers.SHADE.equals(asleep(a)), "What was set for them: " + asleep(a));
            h.assertTrue(NewPowers.REDSHIFT.equals(asleep(c)) && NewPowers.SUNBORN.equals(asleep(b)), "Redshift to the one who can have it, Sunborn to the marked speedster: " + asleep(c) + ", " + asleep(b));
            h.assertTrue(asleep(d) == null && Sleepers.without(d) && Sleepers.status(d).contains("aurora then"), "Whoever had none still waits for the Eclipse: " + Sleepers.status(d));
            Sleepers.totality(server, all);
            h.assertTrue(NewPowers.AURORA.equals(asleep(d)), "and has what was set for them then: " + asleep(d));
        } catch (RuntimeException | AssertionError failure) { done(h, a, b, c, d); throw failure; }
        done(h, a, b, c, d);
        h.succeed();
    }

    /** Until it has woken a power moves: out of whoever it slept in, there or not, who is given another. */
    @GameTest(template = "rewind_empty", batch = "choices.moves", timeoutTicks = 200)
    public static void aPowerThatSleepsInSomebodyElseMovesAndTheyAreGivenAnother(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        List<ServerPlayer> all = List.of(landed(h, FIRE), landed(h, ICE), landed(h, FIRE));
        ServerPlayer[] who = all.toArray(ServerPlayer[]::new);
        try {
            settle(server, all);
            h.assertTrue(asleepIn(all).equals(new HashSet<>(NewPowers.FIRST)), "The main three: " + asleepIn(all));
            ServerPlayer had = all.stream().filter(p -> NewPowers.AURORA.equals(asleep(p))).findFirst().orElseThrow();
            List<ServerPlayer> others = new ArrayList<>(all);
            others.remove(had);
            ServerPlayer first = others.get(0), second = others.get(1);
            String said = Choices.set(server, first.getUUID(), NewPowers.AURORA);
            h.assertTrue(said.contains("makes way for it") && said.contains("still asleep: they are given another") && asleep(had) == null && Sleepers.owed(had) && Sleepers.owed(first), "It leaves them, and the console says so: " + said);
            settle(server, all);
            h.assertTrue(NewPowers.AURORA.equals(asleep(first)) && asleepIn(all).equals(new HashSet<>(NewPowers.FIRST)), "It sleeps in the one it is set for, and the others have the other two");

            // Set for somebody else: it moves again. Whom it was set for isn't there by now.
            first.serverLevel().removePlayerImmediately(first, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
            said = Choices.set(server, second.getUUID(), NewPowers.AURORA);
            h.assertTrue(said.contains("It was set for ") && SleeperData.get(server).set(first.getUUID()) == null, "One player each: " + said);
            h.assertTrue(!PowerOwnershipSavedData.get(server).owner(NewPowers.AURORA).filter(first.getUUID()::equals).isPresent(), "It isn't theirs any more");
            settle(server, List.of(had, second));
            h.assertTrue(NewPowers.AURORA.equals(asleep(second)), "It sleeps in the next");
            h.assertTrue(NewPowers.AURORA.equals(asleep(first)), "(still in their saved body)");
            restart(server);
            Sleepers.login(first);
            h.assertTrue(asleep(first) == null && Sleepers.owed(first), "and leaves the one who was away as they join; they are due another");

            // Cleared: what sleeps in them stays.
            h.assertTrue(Choices.clear(server, second.getUUID()).contains("already sleeps in them, and stays") && NewPowers.AURORA.equals(asleep(second)) && SleeperData.get(server).choices().isEmpty(), "Cleared, not taken");
        } catch (RuntimeException | AssertionError failure) { done(h, who); throw failure; }
        done(h, who);
        h.succeed();
    }

    /** Marking somebody after the powers were dealt brings them one of the main ones, from somebody unmarked if need be; four at most. */
    @GameTest(template = "rewind_empty", batch = "choices.marks", timeoutTicks = 200)
    public static void markingSomebodyLateStillBringsThemAMainOne(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        List<ServerPlayer> all = List.of(landed(h, FIRE), landed(h, ICE), landed(h, FIRE), landed(h, ICE), landed(h, FIRE));
        ServerPlayer[] who = all.toArray(ServerPlayer[]::new);
        try {
            settle(server, all);
            List<ServerPlayer> without = all.stream().filter(p -> !NewPowers.FIRST.contains(asleep(p))).toList(), with = all.stream().filter(p -> NewPowers.FIRST.contains(asleep(p))).toList();
            h.assertTrue(without.size() == 2 && with.size() == 3, "Three have the main three: " + asleepIn(all));
            String said = Choices.mark(server, without.get(0).getUUID(), true);
            h.assertTrue(said.contains("it goes to "), "From somebody who isn't marked: " + said);
            settle(server, all);
            h.assertTrue(NewPowers.FIRST.contains(asleep(without.get(0))) && asleepIn(all).size() == 5 && asleepIn(all).containsAll(NewPowers.FIRST), "They have one, and everybody still has their own: " + asleepIn(all));

            Choices.mark(server, without.get(1).getUUID(), true);
            settle(server, all);
            List<ServerPlayer> left = all.stream().filter(p -> !SleeperData.get(server).marked().containsKey(p.getUUID())).toList();
            ServerPlayer third = left.stream().filter(p -> NewPowers.FIRST.contains(asleep(p))).findFirst().orElseThrow(), fourth = left.stream().filter(p -> p != third).findFirst().orElseThrow();
            Choices.mark(server, third.getUUID(), true);
            said = Choices.mark(server, fourth.getUUID(), true);
            h.assertTrue(said.contains("4 of 4") && said.contains("will miss out"), "A fourth, with the three gone: the console says so: " + said);
            settle(server, all);
            h.assertTrue(!NewPowers.FIRST.contains(asleep(fourth)), "Nobody marked loses theirs to them");
            ServerPlayer fifth = left.stream().filter(p -> p != third && p != fourth).findFirst().orElseThrow();
            h.assertTrue(Choices.mark(server, fifth.getUUID(), true).startsWith("Four are marked already") && SleeperData.get(server).marked().size() == 4, "Four at most");
            h.assertTrue(Choices.mark(server, fourth.getUUID(), false).contains("3 of 4") && !Choices.missing(server).contains("miss out"), "Unmarked");
            h.assertTrue(Choices.clearAll(server).contains("3 marks") && SleeperData.get(server).marked().isEmpty() && asleepIn(all).size() == 5, "Cleared for everybody, and nothing taken from anyone");
        } catch (RuntimeException | AssertionError failure) { done(h, who); throw failure; }
        done(h, who);
        h.succeed();
    }

    /** Once it has woken it is theirs: the console refuses to change it, for them or for somebody else, and says why. */
    @GameTest(template = "rewind_empty", batch = "choices.woken", timeoutTicks = 200)
    public static void nothingChangesOnceItHasWoken(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = landed(h, FIRE), q = landed(h, ICE);
        try {
            Choices.set(server, p.getUUID(), NewPowers.ENTROPY);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.ENTROPY));
            PowerOwnershipSavedData.get(server).claim(NewPowers.ENTROPY, p.getUUID());
            settle(server, List.of(p, q));
            SleeperData data = SleeperData.get(server);
            for (String said : List.of(Choices.set(server, p.getUUID(), NewPowers.AURORA), Choices.mark(server, p.getUUID(), true), Choices.clear(server, p.getUUID())))
                h.assertTrue(said.startsWith("Entropy has already woken in "), "Refused, with why: " + said);
            h.assertTrue(NewPowers.ENTROPY.equals(data.set(p.getUUID())) && data.marked().isEmpty(), "and nothing changed");
            h.assertTrue(Choices.set(server, q.getUUID(), NewPowers.ENTROPY).contains("Move their power gives it to ") && data.set(q.getUUID()) == null, "Nor is it anybody else's to be given");
            h.assertTrue(Choices.view(server, p.getUUID()).line().contains("Woken: Entropy") && Choices.view(server, q.getUUID()).line().contains("not woken yet"), "The menu says which is which: "
                    + Choices.view(server, p.getUUID()).line() + " / " + Choices.view(server, q.getUUID()).line());
            // They aren't here: still so, by what the world remembers.
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
            data.sleeper(p.getUUID()).power = NewPowers.ENTROPY;
            h.assertTrue(Choices.set(server, p.getUUID(), NewPowers.AURORA).startsWith("Entropy has already woken in "), "Away or not");
            Choices.clearAll(server);
            h.assertTrue(data.choices().isEmpty() && awake(p), "Clearing everything leaves them their power");
            h.assertTrue(NewWorldData.get(server).crossed(p.getUUID()) != null, "(They had crossed)");
        } catch (RuntimeException | AssertionError failure) { done(h, p, q); throw failure; }
        done(h, p, q);
        h.succeed();
    }
}
