package com.jayptucker.heroesevolved.travel;

import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Settlers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The wanderer (Trello #236): they talk face to face (the old days, the sky, the road with where things happened, where
 * they're going), come along when asked and move into the town they're led to, and move into a town with room when they
 * reach it themselves.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WandererGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static final class Listener extends FakePlayer {
        final List<String> heard = new ArrayList<>();
        Listener(GameTestHelper h, Vec3 at, String name) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
            setPos(at);
            setGameMode(GameType.SURVIVAL);
            setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
            h.getLevel().addNewPlayer(this);
        }
        @Override public void sendSystemMessage(Component c) { heard.add(c.getString()); }
        boolean heard(String part) { return heard.stream().anyMatch(s -> s.contains(part)); }
    }

    /** What one of them says of the sky in {@code level}, for the Eclipse's tests. */
    public static List<String> sky(net.minecraft.server.level.ServerLevel level) { return Wanderer.sky(level); }

    private static Wanderer start(GameTestHelper h, BlockPos bell) {
        Party party = Travellers.start(h.getLevel(), Party.Kind.WANDERER, Vec3.atBottomCenterOf(at(h, 1, 1)), bell);
        if (!(party instanceof Wanderer w) || w.walker() == null) throw new AssertionError("A wanderer on the road: " + party);
        return w;
    }

    private static void cleanup(GameTestHelper h, Wanderer w, ServerPlayer p, BlockPos... bells) {
        if (p != null) {
            Dialogue.quit(p);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        if (w != null && w.stage() != Party.Stage.OVER) w.gone();
        if (w != null && w.walker() != null && !w.walker().isRemoved()) w.walker().discard();
        for (BlockPos b : bells) {
            VillageMemory.Village v = VillageMemory.find(h.getLevel(), b);
            if (v != null) {
                // Anyone sent on to it off the road goes with it.
                VillageMemory.forget(h.getLevel(), v.bell());
            }
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "travel.wanderer.talk")
    public static void theyTalkOfTheOldDaysTheSkyAndTheRoad(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6).offset(0, 0, 90);
        Wanderer w = start(h, bell);
        Listener p = new Listener(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Wren");
        BlockPos newsAt = at(h, 20, 20);
        BandChatter.news(h.getLevel(), newsAt, "A test of the road.", 2400);
        // A party tells whoever is near who it is once a second.
        h.runAfterDelay(22, () -> {
            try {
                h.assertTrue(p.heard(w.name() + ", a wanderer, is walking the road toward " + VillageMemory.of(h.getLevel(), bell).name()),
                        "Come near, you hear who they are: " + p.heard);
                w.talk(p);
                Dialogue.Talk talk = Dialogue.of(p);
                h.assertTrue(talk != null && Dialogue.with(w.walker()) == talk && talk.line().contains(w.name()), "Face to face, they say who they are");
                h.assertTrue(Dialogue.advance(p) && talk.asking() && talk.line().equals("What's on your mind?"), "then ask what you'd like to know");
                h.assertTrue(Dialogue.choose(p, 0) && Arrays.asList(Wanderer.OLD_DAYS).contains(talk.line()), "A story of the old days: " + talk.line());
                h.assertTrue(Dialogue.advance(p) && talk.asking() && talk.line().equals("Anything else?"), "and back to the questions");
                // Asked already, the old days are off the list: the first reply is the sky now.
                h.assertTrue(Dialogue.choose(p, 0) && talk.line().equals(Wanderer.sky(h.getLevel()).getFirst()), "The sky: " + talk.line());
                long days = EclipseService.daysToNext(h.getLevel().getServer());
                h.assertTrue(days < 2 || talk.line().contains(days + " days"), "with the days to go (" + days + "): " + talk.line());
                h.assertTrue(Wanderer.sky(h.getLevel()).get(1).contains("nobody's gift works"), "and what happens at its darkest");
                var news = Wanderer.news(h.getLevel(), w.walker().blockPosition());
                h.assertTrue(news.stream().anyMatch(l -> l.contains("A test of the road.") && l.contains(EmergencyBand.coords(newsAt))),
                        "News from the road, with where it happened: " + news);
                h.assertTrue(w.headed().contains(EmergencyBand.coords(bell)), "Where they're going, with where it is: " + w.headed());
                h.assertTrue(w.stage() == Party.Stage.ROAD && w.pace() == 0, "They stop while they talk");
                Dialogue.quit(p);
                h.assertTrue(w.pace() > 0, "and go on after");
                h.succeed();
            } finally { cleanup(h, w, p, bell); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "travel.wanderer.along")
    public static void askedAlongTheyFollowYouIntoTownAndMakeItHome(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6).offset(0, 0, 90), town = at(h, 14, 4);
        VillageMemory.Village home = VillageMemory.rememberApart(h.getLevel(), town);
        Wanderer w = start(h, bell);
        Listener p = new Listener(h, Vec3.atBottomCenterOf(at(h, 2, 2)), "Wren");
        h.runAfterDelay(5, () -> {
            try {
                w.talk(p);
                Dialogue.Talk talk = Dialogue.of(p);
                Dialogue.advance(p);
                // The old days, the sky, the news, where they're going, then: come with me.
                h.assertTrue(talk.asking() && Dialogue.choose(p, 4) && talk.line().contains("Lead"), "Asked along, they come: " + talk.line());
                h.assertTrue(w.leader() == p && w.led(), "They follow you now");
                h.assertTrue(p.heard("will follow you into the next town"), "and you're told how it goes: " + p.heard);
                Dialogue.quit(p);
            } catch (RuntimeException | AssertionError e) { cleanup(h, w, p, bell, town); throw e; }
        });
        // The town is a few steps away: in it, they make it home.
        h.runAfterDelay(40, () -> {
            try {
                h.assertTrue(w.settled() && w.stage() == Party.Stage.OVER, "They moved in: " + w.stage());
                h.assertTrue(Settlers.homeOf(h.getLevel(), w.walker()) == home && !w.walker().getTags().contains(Travellers.TAG),
                        "They live in the town they were led into");
                h.assertTrue(home.people().newcomers() == 1 && p.heard("has moved into " + home.name()), "and the town says so: " + p.heard);
                h.assertTrue(home.standing(p.getUUID()) > 0, "and thanks whoever brought them");
                h.succeed();
            } finally { cleanup(h, w, p, bell, town); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "travel.wanderer.room")
    public static void boundForAnEmptyTownTheyMoveInWhenTheyGetThere(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6);
        VillageMemory.Village v = VillageMemory.rememberApart(h.getLevel(), bell);
        Listener p = new Listener(h, Vec3.atBottomCenterOf(at(h, 6, 3)), "Wren");
        Wanderer[] box = new Wanderer[1];
        h.runAfterDelay(2, () -> {
            try {
                Settlers.count(h.getLevel(), v);
                h.assertTrue(v.people().people() == 0 && Settlers.deserted(v), "Nobody lives there: " + v.people().people());
                // A few steps off: they are there at once.
                box[0] = start(h, bell);
                Settlers.count(h.getLevel(), v);
                h.assertTrue(v.people().people() == 0, "A wanderer on the road isn't one of its people");
                box[0].hurry(1000);
            } catch (RuntimeException | AssertionError e) { cleanup(h, box[0], p, bell); throw e; }
        });
        h.runAfterDelay(8, () -> {
            Wanderer w = box[0];
            try {
                h.assertTrue(w.settled() && Settlers.homeOf(h.getLevel(), w.walker()) == v, "At an empty town, they make it home");
                h.assertTrue(v.people().people() == 1 && v.people().revived() >= 0 && p.heard(v.name() + " lives again"),
                        "and it lives again: " + p.heard);
                h.succeed();
            } finally { cleanup(h, w, p, bell); }
        });
    }
}
