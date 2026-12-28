package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endportal.PortalPact;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.LabGeometry;
import com.jayptucker.heroesevolved.town.Observatory;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Volume Two (docs/volume-two-chapter-one.md, docs/volume-two-chapter-two.md): the one place that knows how far the story is, who it
 * waits for, and what each player should do next. The Journal ({@code story/StoryLead}), the tracker, the objectives, the
 * townspeople, the nights and the console all ask here, and the scenes move it on with {@link #go}.
 * <p>
 * It is one story for a whole world, moving for everyone who crossed together ({@link #cast}); whoever joins later comes
 * along but is never waited for. It only runs in a world with a first town ({@code town/FirstTown}); in any other new world
 * those who crossed still get a lead of their own ({@link #elsewhere}), never one back to the world they left.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Reborn {
    /** How long after the first of them someone may cross and still have come with them (real time). */
    static final long TOGETHER_MILLIS = 2 * 60 * 60 * 1000L;

    /** What each player's game was last told, and where each place of the first town is (for the plan it was worked out from). */
    private static final Map<UUID, RebornLeadPayload> TOLD = new HashMap<>();
    private static final Map<Beat.Spot, BlockPos> PLACES = new EnumMap<>(Beat.Spot.class);
    private static @Nullable TownPlan placed;

    /** The flags of {@link RebornData}: the Endborn's first visit is over, and Peter has been told about it. */
    static final String VISITED = "visited", TOLD_PETER = "peter:told";

    private Reborn() {}

    // ------------------------------------------------------------------
    // How far it is
    // ------------------------------------------------------------------

    /** Whether the story runs in this world: it has a first town, and nobody has switched the story off. */
    public static boolean on(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        return world != null && FirstTown.plan(world) != null && !RebornData.get(server).off;
    }

    /** Whether it runs and is somewhere it can go on from ({@link Beat#BUILT}). */
    public static boolean running(MinecraftServer server) { return on(server) && !Beat.BUILT.before(beat(server)); }

    public static Beat beat(MinecraftServer server) { return RebornData.get(server).beat; }
    /** Whether the story is on {@code beat} now. */
    public static boolean at(MinecraftServer server, Beat beat) { return on(server) && beat(server) == beat; }
    /** Whether the story has got as far as {@code beat}. */
    public static boolean from(MinecraftServer server, Beat beat) { return on(server) && beat(server).from(beat); }
    /** Days on the calendar since this beat began. */
    public static float days(MinecraftServer server) { return Days.since(server.overworld(), RebornData.get(server).since); }

    /** A scene moves the story on to {@code to}: never back, and never twice. True if it did. */
    public static boolean go(MinecraftServer server, Beat to) {
        if (!on(server) || !beat(server).before(to)) return false;
        set(server, to);
        return true;
    }

    /** The Endborn have been here once ({@code nights/Nights}): there is something to tell Peter, as soon as his shop is open again. */
    public static void visited(MinecraftServer server) {
        RebornData.get(server).flag(VISITED, true);
        if (at(server, Beat.SHOP)) go(server, Beat.VISITED);
    }

    /** The story is at {@code to}, wherever it was (the console's; a scene uses {@link #go}). */
    static void set(MinecraftServer server, Beat to) {
        RebornData d = RebornData.get(server);
        Beat was = d.beat;
        d.beat = to;
        d.since = Days.clock(server.overworld());
        d.setDirty();
        HeroesEvolved.LOGGER.info("Volume Two, Chapter {}: {} (was {})", to.chapter() == 1 ? "One" : "Two", to.id(), was.id());
        server.getPlayerList().getPlayers().forEach(p -> { tell(p); if (NewWorld.crossed(p)) Objectives.sync(p, ""); });
    }

    /** Whether the town talks about the tall ones yet: nobody mentions them before Lily has, where there is a Lily to do it. */
    public static boolean rumours(MinecraftServer server) { return !on(server) || Tour.past(server, Tour.Stop.DINER); }

    // ------------------------------------------------------------------
    // Who it waits for
    // ------------------------------------------------------------------

    /**
     * Those who fell together, by name, less any an admin took off the list: everyone the hole took within two hours of the
     * first of them, and whoever helped open the End and is still to be taken ({@link PortalPact}). It is settled at the
     * kitchen table ({@link #settle}); until then it is worked out as they come down.
     */
    public static Map<UUID, String> cast(MinecraftServer server) {
        RebornData d = RebornData.get(server);
        Map<UUID, String> all = new LinkedHashMap<>(d.closed ? d.cast : together(NewWorldData.get(server).crossed(), PortalPact.get(server).openers()));
        all.keySet().removeAll(d.without);
        return all;
    }

    static Map<UUID, String> together(Map<UUID, NewWorldData.Crossed> crossed, Map<UUID, String> openers) {
        long first = Long.MAX_VALUE;
        boolean hole = false;
        for (NewWorldData.Crossed c : crossed.values()) if (!"newcomer".equals(c.how())) {
            first = Math.min(first, c.whenMillis());
            hole |= !"admin".equals(c.how());
        }
        Map<UUID, String> out = new LinkedHashMap<>();
        for (var e : crossed.entrySet()) {
            NewWorldData.Crossed c = e.getValue();
            // ("late": one of the openers, who was away. The hole comes for them however long that takes.)
            if (!"newcomer".equals(c.how()) && (c.whenMillis() - first <= TOGETHER_MILLIS || "late".equals(c.how()))) out.put(e.getKey(), c.name());
        }
        if (hole) openers.forEach((id, name) -> { if (!crossed.containsKey(id)) out.put(id, name); });
        return out;
    }

    /** From now on nobody new is waited for (the kitchen table). */
    public static void settle(MinecraftServer server) {
        RebornData d = RebornData.get(server);
        if (d.closed) return;
        Map<UUID, String> now = together(NewWorldData.get(server).crossed(), PortalPact.get(server).openers());
        d.cast.clear();
        d.cast.putAll(now);
        d.closed = true;
        d.setDirty();
    }

    /** Whether the story waits for {@code id}. */
    public static boolean waitsFor(MinecraftServer server, UUID id) { return cast(server).containsKey(id); }

    /** Someone's crossing was undone: the story doesn't wait for them. */
    public static void undone(MinecraftServer server, UUID id) {
        RebornData d = RebornData.get(server);
        if (d.cast.remove(id) != null) d.setDirty();
    }

    /** Who of the {@link #cast} isn't in the town yet, by name. */
    public static List<String> missing(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        ServerLevel world = NewWorld.world(server);
        if (world != null) cast(server).forEach((id, name) -> { if (!here(server, world, id)) out.add(name); });
        return out;
    }
    /** Whether {@code id} is on the server, in the new world, and has reached the town. */
    private static boolean here(MinecraftServer server, ServerLevel world, UUID id) {
        ServerPlayer p = Bearer.online(server, id);
        return p != null && p.level() == world && FirstTown.arrived(world, id);
    }

    /** "Mia", "Mia and Tom", "Mia, Tom and Zed". */
    public static String names(List<String> names) {
        return names.size() < 2 ? String.join("", names) : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.getLast();
    }

    // ------------------------------------------------------------------
    // What they have done
    // ------------------------------------------------------------------

    /** Everyone who came with the story, and whoever else who crossed is on the server, is remembered for {@code deed}. */
    public static void credit(MinecraftServer server, Deed deed) {
        // (Those who are here first: it is theirs to see. Whoever is away finds it done when they come back.)
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (NewWorld.crossed(p)) credit(p, deed);
        cast(server).keySet().forEach(id -> credit(server, id, deed));
    }

    /**
     * Everyone who was in on something is remembered for {@code deed}: as who they are now, for whoever has died or come back since is
     * another player to the server; and whoever's game dropped out of it finds it done when they come back.
     */
    public static void credit(MinecraftServer server, Collection<ServerPlayer> were, Deed deed) {
        for (ServerPlayer was : were) {
            ServerPlayer now = Bearer.online(server, was.getUUID());
            if (now == null && !was.hasDisconnected()) now = was;
            if (now != null) credit(now, deed); else credit(server, was.getUUID(), deed);
        }
    }

    /** {@code p} is remembered for {@code deed}: once, with its objective and what the story teaches a power for it. */
    public static void credit(ServerPlayer p, Deed deed) {
        if (p.getServer() == null || !credit(p.getServer(), p.getUUID(), deed)) return;
        if (!deed.objective.isEmpty()) Objectives.complete(p, deed.objective);
        pay(p);
    }

    private static boolean credit(MinecraftServer server, UUID id, Deed deed) {
        RebornData d = RebornData.get(server);
        if (!d.doing(deed, id)) return false;
        if (deed.mastery > 0) { d.owed.merge(id, deed.mastery, Integer::sum); d.setDirty(); }
        return true;
    }

    public static boolean did(ServerPlayer p, Deed deed) {
        MinecraftServer server = p.getServer();
        if (server == null) return false;
        ServerLevel world = deed == Deed.TOWN ? NewWorld.world(server) : null;
        return world != null ? FirstTown.plan(world) != null && FirstTown.arrived(world, p.getUUID()) : RebornData.get(server).did(deed, p.getUUID());
    }

    /** What the story still owes {@code p}, once a power of theirs is awake to learn from it. */
    private static void pay(ServerPlayer p) {
        RebornData d = RebornData.get(p.getServer());
        Integer owed = d.owed.get(p.getUUID());
        if (owed == null || !MasteryService.hasAwakenedPower(p)) return;
        d.owed.remove(p.getUUID());
        d.setDirty();
        MasteryService.grantMastery(p, owed);
    }

    /**
     * Whether the Journal lists {@code p} the objective {@code deed} does: it can be done by now, and still can, and naming it
     * gives nothing away. What doesn't belong to the town's story (the Navigator, a power waking) is listed in any new world.
     */
    public static boolean listed(ServerPlayer p, Deed deed) {
        MinecraftServer server = p.getServer();
        if (server == null) return false;
        if (!on(server)) return deed == Deed.NAVIGATOR;
        if (deed == Deed.TOGETHER && (cast(server).size() < 2 || !waitsFor(server, p.getUUID()))) return false;
        return beat(server).from(deed.from) && (deed.over == null || beat(server).before(deed.over));
    }

    // ------------------------------------------------------------------
    // What to do next
    // ------------------------------------------------------------------

    /** The Journal's lead for someone who crossed, or null for anyone else. */
    public static @Nullable String lead(ServerPlayer p) {
        if (p.getServer() == null || !NewWorld.crossed(p)) return null;
        String story = story(p);
        return story == null ? elsewhere(p) : story;
    }
    /** The story's own, or null where it isn't running. */
    public static @Nullable String story(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server == null || !NewWorld.crossed(p)) return null;
        String story = !running(server) ? null : beat(server) == Beat.TOWN ? town(server, p) : beat(server) == Beat.TOUR ? Tour.lead(server)
                : tells(server) ? "Guynorman is out looking for her. Peter is in, at his shop. Somebody has to tell him."
                : Yard.lead(server) != null ? Yard.lead(server)
                : at(server, Beat.VISITED) && RebornData.get(server).flag(TOLD_PETER) ? "Peter has gone up to the lab, to talk to Lily. Stay near the town, and be indoors after dark." : lead(server, beat(server));
        if (story == null) return null;
        // (After it, not in its place: there may be something they can do before then without the others.)
        story += QuestWalls.lead(server);
        return Team.missing(server).isEmpty() ? story : story + HELD_UP;
    }
    static final String HELD_UP = "\n\nWhat comes next takes a team of Evolved people, and not all of them are with you. If one of you has stopped playing, whoever runs this world can give what they had to somebody else.";

    /** What a beat's line is here: in a world whose Peter never came through, nothing sends anybody to him. */
    private static String lead(MinecraftServer server, Beat beat) {
        if (OldPeter.here(server)) return beat.lead;
        return switch (beat) {
            case GIRDERS -> "Lily said to lay low. There's a barn in the wheat, past the last lamp.";
            case BARN -> "Stay out of sight at the barn until it's dark. Lily is telling them a rope went.";
            case SHOP -> "People have stopped talking. You can go back into the town. Walk, don't run.";
            case VISITED -> "One of them warned you, and the rest knew your name. One dropped a button from a ship, the Halcyon Drift. Stay near the town, and be indoors after dark.";
            default -> beat.lead;
        };
    }

    /** The chapter is over but for telling Peter, where there is one. */
    private static boolean tells(MinecraftServer server) { return at(server, Beat.DONE) && !RebornData.get(server).flag(Aftermath.TOLD) && OldPeter.here(server); }

    /** The first beat's: a different line in the wild, in the town, and while somebody is still to come. */
    private static @Nullable String town(MinecraftServer server, ServerPlayer p) {
        ServerLevel world = NewWorld.world(server);
        NewWorldData.Crossed c = NewWorldData.get(server).crossed(p.getUUID());
        BlockPos bell = FirstTown.bell(world);
        if (c == null || bell == null) return null;
        boolean stranger = "newcomer".equals(c.how());
        if (!FirstTown.arrived(world, p.getUUID())) {
            String way = p.level() == world ? ", off to the " + Wanderer.compassFrom(p.blockPosition(), bell) : "";
            return "You're alive" + (c.power() != null ? ", and your power is gone" : "") + ". There was a town on the way down, with a white dome" + way + ". "
                    + (cast(server).size() > 1 || stranger ? "The others may have seen it too." : "Somebody there might know a way home.");
        }
        if (!Neighbour.met(server, p.getUUID()))
            return stranger ? "Somebody lives under the white dome. Ask him where you are." : "Somebody lives under the white dome, and you know him.";
        List<String> away = missing(server);
        return away.isEmpty() ? "Everyone who fell is here. Go in: he wants to look at you." : "Lily counted more of you than this. " + names(away) + (away.size() == 1 ? " isn't" : " aren't") + " here yet.";
    }

    /** The lead where the story isn't: a world without a first town, one with it switched off, or past where it goes so far. */
    private static @Nullable String elsewhere(ServerPlayer p) {
        // (First: once it is turned there is nothing at Noonday to be sent to, whatever they are carrying.)
        if (FlareWatch.turned(p.getServer())) return "The sun is only the sun again. This world is yours to live in, and there is plenty of it nobody has walked.";
        if (StoryDiscoveries.has(p, "Relay Log: The Noon Trace"))
            return "The Bureau of Meridian Survey is hiding something about the sun, and its relay stations send all of it to one place: Noonday. The map in a station's chest marks it with a red cross.";
        if (Neighbour.met(p.getServer(), p.getUUID()))
            return "Guynorman can't make the sky add up. The survey people have masts on half the hills, sending what they hear to a place they won't put on a map. Find one of their relay stations.";
        return "This isn't the world you left, but there are people in it. Find a town, and ask anyone there who to see about the sky.";
    }

    /** What the others had been through before {@code p} joined them, for the Journal, or "" for whoever was there. */
    public static String sofar(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server == null || !NewWorld.crossed(p) || !running(server) || waitsFor(server, p.getUUID())) return "";
        Beat beat = beat(server);
        StringBuilder out = new StringBuilder();
        if (beat.before(Beat.PATCHED)) return "";
        out.append("The others fell before you did. They found a town with a white dome, where a man called Guynorman patched them up and asked them no questions twice.");
        if (beat.from(Beat.GIRDERS)) out.append(" His daughter Lily showed them the town. Then the girders came down in the street, and one of them got her out from under faster than anybody could see. They have kept their heads down since.");
        if (beat.from(Beat.VISITED)) out.append(" The tall ones have been at night, and they knew names.");
        if (beat.from(Beat.TRACKER)) out.append(" Now Lily is gone, and there was a tracker sewn in her bag.");
        if (beat.from(Beat.FAR)) out.append(" She was on a wreck called the Halcyon Drift, and they were a minute too late.");
        if (beat.from(Beat.AFTER)) out.append(" They got her out at Noonday. She shut the reactor's door from the inside.");
        if (beat.from(Beat.CLAIRE)) out.append(" Then one more light came down, and it was Claire.");
        if (beat.from(Beat.QUIET)) out.append(" They told Guynorman. He threw all of them out and bolted his door.");
        if (beat.from(Beat.PLAN)) out.append(" When it went quiet in there they found the rooms under his kitchen, and a hole in the wall where he had gone out.");
        if (beat.from(Beat.TAKEN)) out.append(" He came to town that night and knocked on every door in the street, until somebody rang him six o'clock. In the morning one of them wasn't there.");
        if (beat.from(Beat.MORNING)) out.append(" They found them under a lighthouse with no sea, and nine more people with them, off the board in the town hall.");
        if (RedLamp.in(server)) out.append(" One of the nine was called Hugh. A train with his daughter on it was half way through a crash in a tunnel, and had been since he was thirty-one. They got her off.");
        if (beat.from(Beat.KITE)) out.append(" They turned three of the Bureau's masts round to push at the sun.");
        if (beat.from(Beat.FOLLOWS)) out.append(" Guynorman tried to wind the third one in like the string of a kite, until they made him let go.");
        if (beat.from(Beat.FOLLOWS) && beat.before(Beat.WORN)) out.append(" Now he is on his way to where the lights come down.");
        if (beat.from(Beat.WORN)) out.append(" On the last night at Noonday they put a shield up over the whole Earth, and got the shard out of him. The shield held for about as long as a breath, and the flare slid back.");
        if (beat.from(Beat.MENDING)) out.append(" They had supper round him in Peter's barn, and Peter has started to mend him.");
        return out.toString();
    }

    /** Who came down together, for the Journal: "+Mia" is in the town, "-Tom" isn't. Empty where the story doesn't wait for anyone. */
    public static List<String> roll(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        List<String> out = new ArrayList<>();
        if (world != null && running(server) && beat(server).before(Beat.DONE)) cast(server).forEach((id, name) -> out.add((here(server, world, id) ? "+" : "-") + name));
        return out.size() < 2 ? List.of() : out;
    }

    // ------------------------------------------------------------------
    // The tracker
    // ------------------------------------------------------------------

    /** Where {@code spot} is in this world, or null. */
    public static @Nullable BlockPos place(ServerLevel world, Beat.Spot spot) {
        TownPlan plan = FirstTown.plan(world);
        if (plan == null || spot == Beat.Spot.NONE) return null;
        if (spot == Beat.Spot.LILY) return Tour.to();
        if (spot == Beat.Spot.CRASH) return CrashSite.crater(world);
        if (spot == Beat.Spot.LIGHT) return Undercroft.door(world);
        if (spot == Beat.Spot.MAST) return SecondPage.mast(world);
        if (spot == Beat.Spot.NOON) {
            var noonday = Noonday.site(world.getServer());
            return noonday == null ? null : BlockPos.containing(com.jayptucker.heroesevolved.turning.NoonGeometry.centre(noonday));
        }
        if (placed != plan) {
            PLACES.clear();
            placed = plan;
            Observatory.Dome dome = Observatory.in(plan);
            if (dome != null) PLACES.put(Beat.Spot.LAB, dome.cell(LabGeometry.HALL[0], LabGeometry.HALL[1], LabGeometry.HALL[2]));
            FirstTown.marked(world, "shop_doorway").stream().findFirst().ifPresent(at -> PLACES.put(Beat.Spot.SHOP, at));
            Barn.Spot barn = FirstTown.barn(world);
            if (barn != null) PLACES.put(Beat.Spot.BARN, barn.door());
        }
        return PLACES.get(spot);
    }

    public static RebornLeadPayload track(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        ServerLevel world = server == null ? null : NewWorld.world(server);
        if (world == null || !NewWorld.crossed(p) || !running(server)) return RebornLeadPayload.NOTHING;
        Beat beat = beat(server);
        String line = beat.track;
        if (beat == Beat.TOWN && Neighbour.met(server, p.getUUID())) {
            List<String> away = missing(server);
            if (!away.isEmpty()) line = "Wait for " + names(away);
        }
        if (beat == Beat.TOUR) line = Tour.track(server);
        if (beat == Beat.FALL) line = Listeners.track(server);
        // (He has been told: there is nowhere to send them until Guynorman calls.)
        if (beat == Beat.VISITED && (RebornData.get(server).flag(TOLD_PETER) || !OldPeter.here(server))) return new RebornLeadPayload("Be indoors after dark", Optional.empty(), beat.chapter());
        if (beat == Beat.SHOP && !OldPeter.here(server)) return new RebornLeadPayload("Go back into the town", Optional.ofNullable(place(world, Beat.Spot.LAB)), beat.chapter());
        // (They are in his house: what he left is to be found by looking round, not by a distance.)
        if (beat == Beat.DOWN && Underneath.in(p)) return new RebornLeadPayload(Underneath.track(server), Optional.empty(), beat.chapter());
        // (They are there, and each has their own part in it.)
        if (beat == Beat.NOON && LastNight.track(p) instanceof String part) return new RebornLeadPayload(part, Optional.empty(), beat.chapter());
        if (tells(server)) return new RebornLeadPayload("Tell Peter", Optional.ofNullable(place(world, Beat.Spot.SHOP)), beat.chapter());
        if (line.isEmpty()) return new RebornLeadPayload("", Optional.empty(), beat.chapter());
        return new RebornLeadPayload(line.length() > 120 ? line.substring(0, 119) + "…" : line, Optional.ofNullable(place(world, beat.to)), beat.chapter());
    }

    /** Tells {@code p}'s game what the tracker says, if that has changed. */
    static void tell(ServerPlayer p) {
        RebornLeadPayload now = track(p);
        if (now.equals(TOLD.getOrDefault(p.getUUID(), RebornLeadPayload.NOTHING))) return;
        TOLD.put(p.getUUID(), now);
        PacketDistributor.sendToPlayer(p, now);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 13) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) { tell(p); pay(p); }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { TOLD.remove(p.getUUID()); tell(p); }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { TOLD.clear(); PLACES.clear(); placed = null; SecondPage.forget(); }
}
