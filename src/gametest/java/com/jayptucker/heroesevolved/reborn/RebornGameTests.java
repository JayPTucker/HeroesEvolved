package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireTestSupport;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Volume Two, Chapter One's record: what it says next, who it waits for, what it remembers, and that the old world's story is over for those who left it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RebornGameTests {
    private static NewWorldData.Crossed crossed(String name, long millis, String how) {
        return new NewWorldData.Crossed(name, 0, millis, how, null, 0, new ListTag(), BlockPos.ZERO, true, new ListTag(), false);
    }

    /** Every beat says one thing, that fits, and nothing anybody says or writes down names what is coming to the sun. */
    @GameTest(template = "rewind_empty", batch = "reborn.words")
    public static void everyBeatSaysWhatToDoNextAndNothingGivesTheSunAway(GameTestHelper h) {
        for (Beat b : Beat.values()) {
            h.assertTrue(Beat.byId(b.id()) == b, b + " is saved by its name");
            h.assertTrue(b == Beat.TOWN || !b.lead.isBlank() && b.lead.length() <= 260, b + "'s lead fits beside what the tracker says of a power: " + b.lead.length());
            h.assertTrue(b.track.length() <= 60 && b.track.isEmpty() == (b == Beat.DONE || b == Beat.BUILT), b + "'s tracker line: " + b.track);
        }
        List<String> tales = FirstTownTestSupport.tales();
        h.assertTrue(tales.size() >= 14 && new HashSet<>(tales).size() == tales.size(), "Something different from each of them");
        // (In Chapter Two everybody knows of it: it is on the wall of Noonday's locked room, and in the sky.)
        for (String line : java.util.stream.Stream.concat(tales.stream(), Arrays.stream(Beat.values()).filter(b -> b.chapter() == 1).map(b -> b.lead)).toList())
            h.assertTrue(!line.toLowerCase().contains("flare") && !line.toLowerCase().contains("sylar") && !line.contains("Endborn"), "Nobody can know that yet: " + line);
        for (Deed d : Deed.values()) h.assertTrue(d.objective.isEmpty() || Objectives.find(d.objective) != null, d + " does an objective there is");
        for (var o : Objectives.ALL) if (o.part().volumeTwo())
            h.assertTrue(o.id().equals(Objectives.WAKE) || Deed.doing(o.id()) != null, o.id() + " is done by something the story remembers");
        int taught = Arrays.stream(Deed.values()).filter(d -> d.from.before(Beat.SMOKE)).mapToInt(d -> d.mastery).sum();
        h.assertTrue(taught + 160 == 3000, "With the 160 the Navigator's fight pays by itself, the 3,000 the story is meant to teach: " + taught);
        h.succeed();
    }

    /** Who fell together: two hours, whoever opened the End however late they are, and nobody who only joined. */
    @GameTest(template = "rewind_empty", batch = "reborn.cast")
    public static void theStoryWaitsForThoseWhoFellTogether(GameTestHelper h) {
        UUID a = new UUID(9, 1), b = new UUID(9, 2), late = new UUID(9, 3), new_ = new UUID(9, 4), after = new UUID(9, 5), owed = new UUID(9, 6);
        Map<UUID, NewWorldData.Crossed> all = new LinkedHashMap<>();
        long t = 1_000_000_000L;
        all.put(new_, crossed("New", t - 5, "newcomer"));
        all.put(a, crossed("Ada", t, "sylar"));
        all.put(b, crossed("Ben", t + Reborn.TOGETHER_MILLIS, "walked"));
        all.put(after, crossed("Zed", t + Reborn.TOGETHER_MILLIS + 1, "walked"));
        all.put(late, crossed("Lou", t + 50 * Reborn.TOGETHER_MILLIS, "late"));
        var with = Reborn.together(all, Map.of(a, "Ada", owed, "Owen"));
        h.assertTrue(with.keySet().equals(java.util.Set.of(a, b, late, owed)) && with.get(owed).equals("Owen"), "Two hours, and everyone who opened it: " + with);
        all.replaceAll((id, c) -> crossed(c.name(), c.whenMillis(), "newcomer".equals(c.how()) ? c.how() : "admin"));
        h.assertTrue(!Reborn.together(all, Map.of(owed, "Owen")).containsKey(owed), "A test world whose players an admin sent over waits for nobody else");
        h.assertTrue(Reborn.together(Map.of(new_, crossed("New", t, "newcomer")), Map.of()).isEmpty(), "Nor does one with only newcomers");
        h.assertTrue(Reborn.names(List.of("Ada", "Ben", "Lou")).equals("Ada, Ben and Lou") && Reborn.names(List.of("Ada")).equals("Ada"), "In words");
        h.succeed();
    }

    private static ServerPlayer hero(GameTestHelper h) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
        return p;
    }

    /** The old world's story is over for whoever has left it, on the tracker, whatever state it was left in. */
    @GameTest(template = "rewind_empty", batch = "reborn.oldworld", timeoutTicks = 200)
    public static void nobodyWhoCrossedIsSentBackToTheOldWorldsStory(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = hero(h);
        var was = ClaireData.get(server).stage();
        var objectives = Objectives.progress(p);
        try {
            Objectives.reset(p);
            h.assertTrue(Objectives.listed(p, Objectives.find(Objectives.AWAKEN)) && !Objectives.listed(p, Objectives.find("reborn_town")), "In the old world, the old world's");
            NewWorldTestSupport.crossed(server, p.getUUID(), "crossed", ModAbilities.PYROKINESIS_ID);
            for (var stage : ClaireData.Stage.values()) {
                ClaireTestSupport.at(server, stage);
                String lead = StoryLead.next(p);
                h.assertTrue(!lead.contains("stronghold") && !lead.contains("Wither") && !lead.contains("relay ruin") && !lead.contains("Overworld") && !lead.contains("Hiro"),
                        "Nothing of the world they left (" + stage + "): " + lead);
            }
            h.assertTrue(!Reborn.on(server) && StoryLead.next(p).contains("town"), "Where there is no story to follow, they are told to find people: " + StoryLead.next(p));
            for (String gone : List.of(Objectives.AWAKEN, "seal", "inheritance", Objectives.VILLAGE)) h.assertTrue(!Objectives.listed(p, Objectives.find(gone)), gone + " can't be done from here");
            for (String kept : List.of("class", "level_5", "team", Objectives.WAKE, "reborn_navigator")) h.assertTrue(Objectives.listed(p, Objectives.find(kept)), kept + " is still theirs");
            h.assertTrue(!Objectives.listed(p, Objectives.find("reborn_tour")), "and there is no tour in a world with no first town");
            h.assertTrue(Objectives.next(p).id().equals(Objectives.WAKE), "Next: " + Objectives.next(p).id());
            // The relay's log sends them to Noonday, until there is nothing left there to do.
            p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).discover("Relay Log: The Noon Trace"));
            h.assertTrue(StoryLead.next(p).contains("Noonday"), "The log they carry says where: " + StoryLead.next(p));
            com.jayptucker.heroesevolved.flare.FlareWatch.turn(server);
            h.assertTrue(!StoryLead.next(p).contains("Noonday"), "Not once the flare is turned: " + StoryLead.next(p));
        } finally {
            com.jayptucker.heroesevolved.flare.FlareWatch.clear(server);
            ClaireTestSupport.at(server, was);
            NewWorldTestSupport.forget(server, p.getUUID());
            p.setData(ModDataAttachments.OBJECTIVES, objectives);
        }
        h.succeed();
    }

    /** In a world with the town: the way there, who lives there, who is missing; a beat at a time; and what it owes a power that hasn't woken. */
    @GameTest(template = "rewind_empty", batch = "reborn.story", timeoutTicks = 1200)
    public static void theStoryLeadsThemOneBeatAtATime(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel world = NewWorld.world(server);
        ServerPlayer p = hero(h), friend = hero(h);
        TurningData turning = TurningData.get(server);
        RebornData data = RebornData.get(server);
        CompoundTag before = data.save(new CompoundTag(), server.registryAccess());
        var objectives = Objectives.progress(p);
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            data.restart();
            NewWorldTestHelp.land(p, town.plan.bell().offset(600, 0, 0));
            NewWorldTestHelp.land(friend, town.plan.bell().offset(0, 0, 600));
            Objectives.reset(p);
            h.assertTrue(Reborn.on(server) && Reborn.at(server, Beat.TOWN) && Reborn.running(server), "It runs, from its start");
            String lead = StoryLead.next(p);
            h.assertTrue(lead.contains("your power is gone") && lead.contains("white dome, off to the west") && lead.contains("The others"), "The wild: " + lead);
            var said = Reborn.track(p);
            h.assertTrue(said.line().equals(Beat.TOWN.track) && said.to().isPresent() && said.to().get().closerThan(town.plan.bell().atY(said.to().get().getY()), 160), "And the tracker knows where his door is: " + said);
            h.assertTrue(Reborn.cast(server).keySet().containsAll(List.of(p.getUUID(), friend.getUUID())) && Reborn.missing(server).size() >= 2, "Both are waited for: " + Reborn.missing(server));
            h.assertTrue(Objectives.next(p).id().equals("reborn_town"), "The town is what is asked of them: " + Objectives.next(p).id());

            town.arrive(p.getUUID());
            h.assertTrue(Reborn.lead(p).equals("Somebody lives under the white dome, and you know him."), "In the town: " + Reborn.lead(p));
            h.assertTrue(Objectives.check(p).contains("reborn_town"), "and that is done");
            h.assertTrue(!Reborn.missing(server).contains(p.getGameProfile().getName()) || p.getGameProfile().getName().equals(friend.getGameProfile().getName()), "They aren't missing any more: " + Reborn.missing(server));

            h.assertTrue(Reborn.go(server, Beat.SHOP) && !Reborn.go(server, Beat.TOUR) && !Reborn.go(server, Beat.SHOP) && Reborn.at(server, Beat.SHOP), "Scenes only move it on");
            h.assertTrue(Reborn.running(server) == !Beat.BUILT.before(Beat.SHOP) && Reborn.lead(p).length() > 20, "Past what is built it says nothing it can't keep: " + Reborn.lead(p));

            // Whoever wasn't there for something isn't sent to do it once it is over.
            for (Deed d : Deed.values()) if (d.over != null) {
                data.beat = d.from;
                h.assertTrue(Reborn.listed(p, d), d + " is theirs to do");
                data.beat = d.over;
                h.assertTrue(!Reborn.listed(p, d), d + " is over, and nobody is sent to it");
            }
            data.beat = Beat.SHOP;

            // Whoever fell after them is told what they missed, in order; whoever was there isn't. And what the tracker is sent has all of it.
            h.assertTrue(Reborn.sofar(p).isEmpty(), "They were there: " + Reborn.sofar(p));
            String name = data.cast.remove(p.getUUID());
            h.assertTrue(Reborn.sofar(p).isEmpty(), "Until the kitchen table whoever lands late is one of them: " + Reborn.sofar(p));
            data.closed = true;
            h.assertTrue(Reborn.sofar(p).size() == 2 && Reborn.sofar(p).getFirst().startsWith("The others fell before you did."), "They weren't: " + Reborn.sofar(p));
            data.cast.put(p.getUUID(), name);
            data.closed = false;
            var panel = Reborn.track(p).with(StoryLead.next(p));
            h.assertTrue(panel.full().equals(StoryLead.next(p)) && panel.full().contains(Reborn.lead(p)) && !panel.line().isEmpty() && panel.line().length() < panel.full().length(),
                    "The panel has it short and in full: " + panel);

            // What it teaches waits for a power to teach, and is taught once.
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(NewPowers.SHADE));
            Reborn.credit(p, Deed.NIGHT);
            Reborn.credit(p, Deed.NIGHT);
            h.assertTrue(data.owed.get(p.getUUID()) == Deed.NIGHT.mastery && Objectives.progress(p).done().contains("reborn_night"), "Owed, once: " + data.owed);
            long had = p.getData(ModDataAttachments.PLAYER_PROGRESSION).mastery();
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.SHADE));
            Reborn.credit(p, Deed.NAME);
            h.assertTrue(p.getData(ModDataAttachments.PLAYER_PROGRESSION).mastery() == had + Deed.NIGHT.mastery + Deed.NAME.mastery && !data.owed.containsKey(p.getUUID()), "Paid when it wakes");
            h.assertTrue(Objectives.check(p).contains(Objectives.WAKE), "and the new power is an objective done");

            p.getInventory().clearContent();
            Objectives.complete(p, "reborn_tour");
            h.assertTrue(p.getInventory().items.stream().anyMatch(s -> s.is(Items.FILLED_MAP) && s.has(net.minecraft.core.component.DataComponents.MAP_ID)), "The tour's map is a real one");

            // Kept with the world, and the console's.
            Reborn.settle(server);
            RebornData again = RebornData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(again.beat == Beat.SHOP && again.closed && again.cast.equals(data.cast) && again.did(Deed.NIGHT, p.getUUID()) && !again.did(Deed.NIGHT, friend.getUUID()), "It is saved whole");
            h.assertTrue(AdminEvents.start(server, friend, RebornAdmin.ROW, 3).contains("no longer waits") && !Reborn.waitsFor(server, friend.getUUID()), "Off the list");
            h.assertTrue(AdminEvents.start(server, friend, RebornAdmin.ROW, 4).contains("again") && Reborn.waitsFor(server, friend.getUUID()), "and on it again");
            AdminEvents.start(server, null, RebornAdmin.ROW, 1);
            h.assertTrue(Reborn.at(server, Beat.LOW), "Back a beat");
            AdminEvents.start(server, null, RebornAdmin.ROW, 0);
            h.assertTrue(Reborn.at(server, Beat.SHOP), "On a beat");
            AdminEvents.start(server, null, RebornAdmin.ROW, 6);
            h.assertTrue(!Reborn.on(server) && Reborn.track(p).equals(RebornLeadPayload.NOTHING) && AdminEvents.describe(server, null).stream().anyMatch(e -> e.id().equals(RebornAdmin.ROW) && e.status().contains("SWITCHED OFF")), "Off");
            AdminEvents.start(server, null, RebornAdmin.ROW, 6);
            AdminEvents.start(server, null, RebornAdmin.ROW, 2);
            h.assertTrue(Reborn.at(server, Beat.TOWN) && !data.closed && data.did(Deed.NIGHT, p.getUUID()), "At its start again, and nobody is paid twice");
        } finally {
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            for (ServerPlayer who : List.of(p, friend)) { NewWorldTestSupport.forget(server, who.getUUID()); turning.met.remove(who.getUUID()); }
            p.setData(ModDataAttachments.OBJECTIVES, objectives);
            p.getInventory().clearContent();
        }
        h.succeed();
    }

    /** Whoever's game dropped out of a film was in it all the same: it counts, and it is done for them once they are back. */
    @GameTest(template = "rewind_empty", batch = "reborn.story.dropped", timeoutTicks = 40)
    public static void whoeverDroppedOutOfItWasThereToo(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer stays = hero(h), gone = hero(h);
        RebornData data = RebornData.get(server);
        CompoundTag before = data.save(new CompoundTag(), server.registryAccess());
        try {
            data.restart();
            Objectives.reset(stays);
            gone.disconnect();
            gone.discard();
            Reborn.credit(server, List.of(stays, gone), Deed.KITE);
            h.assertTrue(data.did(Deed.KITE, stays.getUUID()) && Objectives.progress(stays).done().contains(Deed.KITE.objective), "Whoever saw it out has done it at once");
            h.assertTrue(data.did(Deed.KITE, gone.getUUID()) && data.owed.getOrDefault(gone.getUUID(), 0) == Deed.KITE.mastery, "and whoever dropped out is owed it: " + data.owed);
        } finally {
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
        }
        h.succeed();
    }
}
