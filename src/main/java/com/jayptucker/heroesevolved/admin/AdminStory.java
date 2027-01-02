package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.admin.AdminLayout.Stop;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.LifelongFlags;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.EndIsland;
import com.jayptucker.heroesevolved.endportal.PortalPact;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Ask;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Mark;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Member;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Story;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueCommands;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.LevelFive;
import com.jayptucker.heroesevolved.story.sylar.SylarData;
import com.jayptucker.heroesevolved.story.sylar.SylarDrain;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarStory;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.TurningCommands;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The admin menu's Story page, on the server: for each {@link Line} of {@link AdminLayout}'s story, whether it has happened,
 * and what "Go to here" would change to put the story there.
 * <p>
 * Nothing is kept here. Whether a line has happened is asked of whatever already knows (the End's own record, Claire's,
 * Chapter One's beat); what is one player's own (the Last Day, Sylar's watching) is asked about the selected player.
 * "Go to here" is one list of {@link Change}s: the menu reads it out before anything is done, and doing it is the same list
 * run in order, so what it says and what it does can't come apart.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AdminStory {
    private AdminStory() {}

    /** A line's mark. */
    public static final int NOT_YET = 0, HERE = 1, DONE = 2;

    /**
     * One thing "Go to here" changes; with {@code does} null, something it leaves alone and says so. {@code own}: about the
     * player it was asked for, and nobody else (whoever goes along has theirs changed too).
     */
    record Change(String says, @Nullable Runnable does, boolean own) {
        Change(String says, @Nullable Runnable does) { this(says, does, false); }
    }
    private static Change own(String says, Runnable does) { return new Change(says, does, true); }

    // ------------------------------------------------------------------
    // What the page shows
    // ------------------------------------------------------------------

    /** The story's part of the menu's state, with {@code id} selected ({@code here}: as they are in the world, or null when they aren't). */
    static Story describe(MinecraftServer server, UUID id, @Nullable ServerPlayer here, Ask ask) {
        List<Mark> marks = new ArrayList<>();
        for (Side side : Side.values()) marks.addAll(marks(server, side, id, here));
        List<UUID> there = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (NewWorld.is(p.level())) there.add(p.getUUID());
        for (UUID crossed : NewWorldData.get(server).crossed().keySet())
            if (!there.contains(crossed) && server.getPlayerList().getPlayer(crossed) == null) there.add(crossed);
        return new Story(marks, cast(server), ask, there, AdminJump.going());
    }

    /** {@code side}'s lines: done, not yet, and here at the first one not done after the last that is. */
    static List<Mark> marks(MinecraftServer server, Side side, UUID id, @Nullable ServerPlayer here) {
        Map<String, Boolean> done = new HashMap<>();
        Map<String, String> now = new HashMap<>();
        if (side == Side.OLD) old(server, id, here, done, now); else fresh(server, done, now);
        List<Line> lines = AdminLayout.lines(side);
        // The new world's story hasn't begun until somebody has fallen into it.
        int at = side == Side.NEW && !NewWorldData.get(server).any() ? -1 : 0;
        List<Line> numbered = lines.stream().filter(l -> l.number() > 0 && done.containsKey(l.id())).toList();
        for (int i = 0; at >= 0 && i < numbered.size(); i++) if (done.get(numbered.get(i).id())) at = i + 1;
        String stands = at < 0 || at >= numbered.size() ? "" : numbered.get(at).id();
        List<Mark> out = new ArrayList<>();
        for (Line line : lines) out.add(new Mark(line.id(), done.getOrDefault(line.id(), false) ? DONE : line.id().equals(stands) ? HERE : NOT_YET, now.getOrDefault(line.id(), "")));
        return out;
    }

    private static void old(MinecraftServer server, UUID id, @Nullable ServerPlayer here, Map<String, Boolean> done, Map<String, String> now) {
        ServerPlayer body = here != null ? here : OfflinePlayers.read(server, id).orElse(null);
        String who = OfflinePlayers.name(server, id);
        boolean slept = body != null && lived(body);
        done.put("lastday", slept);
        now.put("lastday", here != null && (PrologueService.isMember(here) || PrologueService.isWaiting(here)) ? who + " is living it now." : who + (slept ? " has lived it." : " hasn't lived it."));

        EclipseSavedData sky = EclipseSavedData.get(server.overworld());
        done.put("eclipse", !sky.neverEclipsed());
        now.put("eclipse", sky.neverEclipsed() ? "No Eclipse yet." : "Eclipses so far: " + sky.eclipseId() + ".");

        SylarData sylar = SylarData.get(server);
        SylarData.Stalk stalk = sylar.stalkOrNull(id);
        SylarData.Drain drain = sylar.drainOrNull(id);
        int seen = stalk == null ? 0 : stalk.sightings;
        boolean won = stalk != null && stalk.duelWon;
        done.put("watched", won || seen >= SylarStalk.before());
        now.put("watched", (sylar.stage() == SylarData.DORMANT ? "He is asleep below the bunker. " : sylar.stage() == SylarData.AWAKE ? "He is awake in Level 5. " : "")
                + "Sightings of him: " + seen + " of " + SylarStalk.before() + " for " + who + ", from Power Level " + SylarStalk.gate(1) + ".");
        done.put("drain", drain != null && drain.done);
        now.put("drain", drain != null && drain.done ? "He has come for " + who + "." : who + " hasn't been drained; he comes once they pass Power Level " + SylarDrain.to() + ".");
        int given = stalk == null ? 0 : stalk.ultimatums;
        done.put("ultimatum", given > 0);
        now.put("ultimatum", given == 0 ? "None given to " + who + "." : "Given to " + who + ": " + given + ", answered in time: " + stalk.saved + ".");
        done.put("duel", won);
        now.put("duel", won ? who + " won it." : stalk != null && stalk.losses > 0 ? who + " has lost it " + stalk.losses + "x." : "Not fought, by " + who + ". From Power Level " + SylarStalk.gate(4) + ".");

        WayBackData back = WayBackData.get(server);
        done.put("wayback", back.won());
        now.put("wayback", back.won() ? "Won." : back.trips() > 0 ? "Trips so far: " + back.trips() + ", none won." : "Nobody has gone back.");
        PeterData peter = PeterData.get(server);
        boolean taken = peter.fate() == PeterData.Fate.TAKEN;
        done.put("peter", taken);
        now.put("peter", !taken ? "He is still in the past." : peter.crossed() ? "Brought home; the black hole has him since." : "Brought home.");
        ClaireData claire = ClaireData.get(server);
        done.put("call", claire.caged() || claire.freed());
        now.put("call", switch (claire.stage()) {
            case NONE -> ClaireStory.stolen(server) ? "Sylar has taken her. Her call hasn't come." : "Sylar hasn't taken her.";
            case CALLING -> claire.onAir() >= 0 ? "Her call is on the air." : "Her call is on its way.";
            case CAGED, FREED -> "It has come.";
        });
        done.put("wither", claire.freed());
        now.put("wither", claire.freed() ? "Beaten with her in it." : claire.caged() ? "She is in the cage." : "She isn't in the cage.");
        done.put("claire", claire.freed() && !claire.arriving());
        now.put("claire", !claire.freed() ? "Not yet." : claire.crossed() ? "Home; the black hole has her since." : claire.arriving() ? "Free, on her way to whoever freed her." : "Free.");

        PortalPact pact = PortalPact.get(server);
        EndData end = EndData.get(server);
        boolean hole = BlackHole.open(server), past = end.completed || end.checkpoint == EndBattle.SYLAR;
        done.put("portal", past || !pact.openers().isEmpty());
        now.put("portal", pact.openers().isEmpty() ? "Nobody has opened it. It takes " + pact.needed() + "." : "Opened by " + String.join(", ", pact.names()) + ".");
        done.put("seal", past);
        now.put("seal", EndBattle.dragonFights() ? "Being fought now." : past ? "Beaten." : "Not beaten.");
        done.put("reveal", end.completed);
        now.put("reveal", end.completed ? "Sylar is beaten." : EndBattle.sylarFights() ? "Being fought now." : past ? "He waits for whoever comes to the End next." : "Not yet.");
        boolean crossed = NewWorldData.get(server).any();
        // (An admin can cross somebody in a world whose End still stands: the story isn't at its end for that.)
        done.put("hole", crossed && end.completed);
        int held = BlackHole.heldIds(server).size();
        now.put("hole", ((hole ? "Open." : crossed ? "" : "Not open.") + (held > 0 ? " Held in it: " + held + "." : "") + (crossed ? " Fallen through: " + NewWorldData.get(server).crossed().size() + "." : "")).strip());
        int wins = sylar.wins(id);
        done.put("collection", wins > 0);
        now.put("collection", wins > 0 ? who + " has won it " + wins + "x." : who + " hasn't won it.");
    }

    private static boolean lived(ServerPlayer body) { return LifelongFlags.has(body, PrologueService.SLEPT) || body.getData(ModDataAttachments.BUNKER_AWOKEN); }

    /** Chapter One's last line, and the one from which the Director is beaten: he stands at Noonday's gate on the line before. */
    static final int LAST = 11, PAST_HIM = 10;
    /** Chapter Two's last line that is all a beat of the story, and the line of the masts. */
    static final int TOLD = 22, MASTS = 20;
    /** Which line of the story each of its beats is on. */
    static int number(Beat beat) {
        return switch (beat) {
            case TOWN -> 1;
            case PATCHED, TOUR, GIRDERS -> 2;
            case BARN -> 3;
            case LOW -> 4;
            case SHOP, VISITED -> 5;
            case CALL, TRACKER -> 6;
            case SHIP -> 7;
            case ABOARD, GLASS -> 8;
            case FAR, NOONDAY -> 9;
            case HALL -> 10;
            case RUN, AFTER -> 11;
            // (Chapter One's end is where Two waits for its first morning.)
            case DONE, SMOKE, FALL -> 12;
            case CLAIRE -> 13;
            case HOME -> 14;
            case QUIET -> 15;
            case DOWN -> 16;
            case PLAN, NIGHT -> 17;
            case TAKEN -> 18;
            case MORNING -> 19;
            case COUNTED, MASTS -> 20;
            case KITE -> 21;
            case FOLLOWS, NOON -> 22;
            case WORN -> 23;
            case MENDING -> 24;
        };
    }

    private static void fresh(MinecraftServer server, Map<String, Boolean> done, Map<String, String> now) {
        NewWorldData world = NewWorldData.get(server);
        done.put("crossing", world.any());
        now.put("crossing", world.any() ? "Fallen: " + String.join(", ", world.crossed().values().stream().map(NewWorldData.Crossed::name).toList()) + "." : "Nobody has fallen yet.");
        boolean can = RebornAdmin.can(server), on = Reborn.on(server);
        Beat beat = Reborn.beat(server);
        done.put("chapter", can && beat.from(Beat.DONE));
        String at = "\"" + beat.says + "\", for " + String.format(java.util.Locale.ROOT, "%.1f", Reborn.days(server)) + " days.";
        now.put("chapter", !can ? "This world has no first town, so the story can't run in it." : (on ? "" : "SWITCHED OFF. ") + at);
        // (Where the story can't run its lines aren't asked about, and the masts' and the flare's stand alone.)
        if (can) for (Line line : AdminLayout.lines(Side.NEW)) if (line.number() > 0 && line.number() <= TOLD) {
            done.put(line.id(), line.number() < number(beat));
            if (line.number() == number(beat)) now.put(line.id(), beat.from(Beat.DONE) ? at + " " + RebornAdmin.second(server) : at);
        }
        TurningData turning = TurningData.get(server);
        boolean turned = FlareWatch.turned(server), beaten = turned || turning.beaten > 0;
        String director = NoonFight.now() != null ? NoonFight.status() : beaten ? "The Director is beaten." : "The Director hasn't been beaten.";
        now.merge("director", director, (a, b) -> a + " " + b);
        done.put("masts", turned || turning.masts.size() >= Masts.NEEDED);
        now.put("masts", (now.containsKey("masts") ? now.get("masts") + " " : "") + "Turned: " + Math.min(turning.masts.size(), Masts.NEEDED) + " of " + Masts.NEEDED + (turning.plan ? "." : ". Nobody knows Guynorman's plan yet."));
        done.put("flare", turned);
        now.put("flare", FlareWatch.status(server) + (turned ? "" : " " + director));
    }

    /** Everyone who fell together: whether the chapter waits for them, and where they are. */
    static List<Member> cast(MinecraftServer server) {
        if (!RebornAdmin.can(server)) return List.of();
        List<Member> out = new ArrayList<>();
        List<String> missing = Reborn.missing(server);
        RebornAdmin.everyone(server).forEach((id, name) -> {
            boolean waited = Reborn.waitsFor(server, id);
            out.add(new Member(id, name, waited, server.getPlayerList().getPlayer(id) == null ? "offline"
                    : waited ? missing.contains(name) ? "not in the town" : "in the town" : "online"));
        });
        return out;
    }

    /** The names' own buttons: Chapter One stops waiting for the player whose id is {@code who}, or waits for them again. */
    static String waitFor(MinecraftServer server, String who, boolean again) {
        if (!RebornAdmin.can(server)) return RebornAdmin.status(server);
        for (var one : RebornAdmin.everyone(server).entrySet())
            if (one.getKey().toString().equals(who)) return RebornAdmin.waits(server, one.getKey(), one.getValue(), again);
        return "They didn't fall with the others, so the story never waits for them.";
    }

    // ------------------------------------------------------------------
    // Go to here
    // ------------------------------------------------------------------

    /** What going to line {@code id} would change with {@code p} selected, for the menu to read out; why not, if it can't. */
    static Ask ask(MinecraftServer server, @Nullable ServerPlayer p, String id) {
        Line line = line(id);
        Stop stop = stop(id);
        if (line == null || !line.goes() || stop == null) return new Ask(id, List.of(), "The story can't be put there.", List.of(), "The story can't be put there.");
        String no = refuses(server, p, line), stuck = AdminJump.refuses(server, p, line);
        List<Change> changes = p == null ? List.of() : changes(server, p, line);
        if (no == null && changes.stream().allMatch(c -> c.does() == null)) no = "The story is there already: nothing to change.";
        // (What stands in the way of the story alone, a jump calls off or undoes first: it reads the changes out either way.)
        return new Ask(id, changes.stream().map(Change::says).toList(), no == null ? "" : no, stuck == null ? AdminJump.says(server, p, line, stop) : List.of(), stuck == null ? "" : stuck);
    }
    /** "reveal:cut" is the stop "cut" of the line "reveal"; "reveal" is where it begins. */
    static @Nullable Line line(String at) { return AdminLayout.line(at.contains(":") ? at.substring(0, at.indexOf(':')) : at); }
    private static @Nullable Stop stop(String at) { Line line = line(at); return line == null ? null : line.stop(at.contains(":") ? at.substring(at.indexOf(':') + 1) : ""); }

    /** What "Go to here" does with its answer: the story alone, the selected player taken there, everyone online, or a jump under way stopped. */
    public static final int ASKS = 0, STORY_ONLY = 1, TAKE = 2, TAKE_ALL = 3, STOP = 4;

    /** The menu's answer to "Go to here". */
    static String go(MinecraftServer server, @Nullable ServerPlayer admin, @Nullable ServerPlayer p, String id, int how) {
        if (how == STOP) return AdminJump.stop();
        if (how != TAKE && how != TAKE_ALL) return go(server, p, id);
        Line line = line(id);
        Stop stop = stop(id);
        if (line == null || !line.goes() || stop == null) return "The story can't be put there.";
        List<ServerPlayer> who = new ArrayList<>();
        if (p != null) who.add(p);
        if (how == TAKE_ALL) for (ServerPlayer other : server.getPlayerList().getPlayers()) if (other != p) who.add(other);
        return AdminJump.begin(server, admin, who, line, stop);
    }

    /** Puts the story at line {@code id}: every change of the list, in order. */
    static String go(MinecraftServer server, @Nullable ServerPlayer p, String id) {
        Ask ask = ask(server, p, id);
        if (!ask.refused().isEmpty()) return ask.refused();
        if (AdminJump.busy()) return "Somebody is on the way to \"" + AdminJump.going() + "\" now. Stop that first.";
        Line line = line(id);
        int done = 0;
        for (Change change : changes(server, p, line)) if (change.does() != null) { change.does().run(); done++; }
        return "The story is at " + line.number() + ", " + line.title() + " (" + done + (done == 1 ? " change)." : " changes).");
    }

    private static @Nullable String refuses(MinecraftServer server, @Nullable ServerPlayer p, Line line) {
        boolean old = AdminLayout.lines(Side.OLD).contains(line);
        if (p == null) return "Select a player who is online: part of the story is each player's own.";
        String name = p.getGameProfile().getName(), running = running(server, p);
        if (running != null) return running + " Cancel it, or let it end, and try again.";
        if (!old) return RebornAdmin.can(server) ? null : RebornAdmin.status(server);
        if (NewWorld.crossed(p)) return name + " has crossed into the new world, and the old world's story is behind them. Undo their crossing first (New world, Player), or select someone who hasn't crossed.";
        // An Eclipse can't be taken back: who it woke and who has rolled for a gift is kept by its number.
        if (line.id().equals("eclipse") && !EclipseSavedData.get(server.overworld()).neverEclipsed())
            return "This world has had its first Eclipse, and that can't be taken back. Start one with this line's own button, or go to line 3.";
        if (line.id().equals("lastday") && !PrologueService.lives(p)) return "The Last Day can't be lived on this server (the bunker or the Last Day is switched off in its config).";
        return null;
    }

    /** What is under way that a jump would pull the ground from under, or null. */
    static @Nullable String running(MinecraftServer server, ServerPlayer p) {
        if (com.jayptucker.heroesevolved.cutscene.Cutscenes.any()) return "A cutscene is being shown.";
        if (PrologueService.running() || PrologueService.isWaiting(p)) return "The Last Day is being lived.";
        if (com.jayptucker.heroesevolved.time.intro.TimeIntroService.sceneRunning()) return "Somebody is in a vision of Odessa.";
        if (WayBack.running()) return "Somebody is in the past.";
        if (com.jayptucker.heroesevolved.story.sylar.SylarSightings.running() || com.jayptucker.heroesevolved.story.sylar.SylarDuel.running()
                || com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.running() || SylarDrain.running()) return "Sylar is with somebody (" + SylarStalk.running() + ").";
        if (com.jayptucker.heroesevolved.story.sylar.CollectionArena.open()) return "Sylar's Collection is open.";
        if (com.jayptucker.heroesevolved.wither.WitherArena.busy(server)) return "The Wither is being fought.";
        if (com.jayptucker.heroesevolved.endportal.Plunge.running()) return "The End portal is taking somebody in.";
        if (EndBattle.active()) return "The End is being fought for.";
        if (NoonFight.now() != null) return NoonFight.story() ? "The Director is being fought in Noonday's yard." : "Noonday's dome is up.";
        return null;
    }

    static List<Change> changes(MinecraftServer server, ServerPlayer p, Line line) {
        List<Change> out = new ArrayList<>();
        if (AdminLayout.lines(Side.OLD).contains(line)) {
            // Back first, from the end of the story down; then on, from its start up.
            undo(server, p, line.number(), out);
            redo(server, p, line.number(), out);
        } else {
            ended(server, p, out);
            reborn(server, Math.max(1, line.number()), out);
        }
        return out;
    }

    /**
     * The new world's story comes after the old one's end, and leans on it (Peter keeps a shop there because the hole took
     * him): in a world whose old story isn't over, it is, with nobody shown any of it. Nothing where somebody lived it.
     */
    private static void ended(MinecraftServer server, ServerPlayer p, List<Change> out) {
        if (EndData.get(server).completed && PeterData.get(server).crossed() && ClaireData.get(server).crossed()) return;
        List<Change> all = new ArrayList<>();
        redo(server, p, PAST, all);
        out.add(new Change("The old world's story is at its end, unseen and unpaid: Sylar beaten, time cracked, Hiro's sword in shards, and Peter and Claire taken by the black hole.", () -> {
            for (Change change : all) if (change.does() != null) change.does().run();
            PeterHome.crossed(server);
            ClaireHome.crossed(server);
        }));
    }
    /** Past the old story's last line, for {@link #redo}: nobody is brought to anybody's side, and no hole is opened. */
    private static final int PAST = 16;

    /** Nobody has crossed any more: the new world's story hasn't begun. */
    static void forget(MinecraftServer server) {
        List<Change> back = new ArrayList<>();
        reborn(server, 1, back);
        for (Change change : back) if (change.does() != null) change.does().run();
        RebornAdmin.start(server, null, 2);
    }

    /** What has happened from line {@code n} on, taken back. */
    private static void undo(MinecraftServer server, ServerPlayer p, int n, List<Change> out) {
        String name = p.getGameProfile().getName();
        EndData end = EndData.get(server);
        if (n <= 14) {
            boolean gone = PeterData.get(server).crossed() || ClaireData.get(server).crossed();
            if (BlackHole.open(server) || !BlackHole.heldIds(server).isEmpty() || gone)
                out.add(new Change("The black hole closes, and everyone it holds is let go" + (gone ? ", Peter and Claire too" : "") + ".", () -> BlackHole.reset(server)));
            if (EndIsland.bitten(server)) out.add(new Change("The End's island comes back as it first was. What players built there stays gone.", () -> EndIsland.mend(server)));
            if (TimeCrack.cracked(server)) out.add(new Change("Time is whole again, and so is Hiro's sword, for whoever here has its shards.", () -> {
                TimeCrack.mend(server);
                server.getPlayerList().getPlayers().forEach(TimeCrack::whole);
            }));
            // (Whoever is still in the new world keeps what it gave them.)
            NewWorldData world = NewWorldData.get(server);
            if (world.bearer() != null && !world.any())
                out.add(new Change("The blade never broke in " + world.bearerName() + ": all their hearts are their own again.", () -> { if (world.bearer() != null) Bearer.letGo(server, world.bearer()); }));
        }
        if (n == 15 && EndIsland.bitten(server))
            out.add(BlackHole.open(server) ? new Change("The End's island comes back as it first was, without what players built there, and the black hole opens over it anew.",
                    () -> { BlackHole.reset(server); EndIsland.mend(server); BlackHole.openHere(server); })
                    : new Change("The End's island comes back as it first was. What players built there stays gone.", () -> EndIsland.mend(server)));
        if (n <= 13 && (end.completed || end.checkpoint != 0 || end.stage != 0))
            out.add(new Change("The End is not won: a Dragon is there again, and no checkpoint.", () -> { EndBattle.reset(server, false); dragon(server); }));
        if (n == 14 && end.completed) out.add(new Change("The End is not won: Sylar is still to be beaten.", () -> { end.completed = false; end.changed(); }));
        if (n <= 12 && !PortalPact.get(server).openers().isEmpty())
            out.add(new Change("Nobody has opened the End portal. (One already lit stays lit.)", () -> { for (UUID id : List.copyOf(PortalPact.get(server).openers().keySet())) PortalPact.get(server).forget(id); }));
        ClaireData claire = ClaireData.get(server);
        if (n <= 7 && ClaireStory.stolen(server)) out.add(new Change("Sylar never took Claire: she is gone from this world, and her books stop fading.", () -> ClaireStory.reset(server)));
        if ((n == 8 || n == 9 && claire.stage() != ClaireData.Stage.CALLING) && claire.stage() != ClaireData.Stage.NONE) out.add(new Change("Claire's call hasn't come, and she isn't home.", () -> ClaireStory.reset(server)));
        if (n <= 8 && PeterData.taken(server)) out.add(new Change("Peter is gone from this world, with his home.", () -> PeterHome.reset(server)));
        WayBackData back = WayBackData.get(server);
        if (n <= 7 && (back.won() || back.travelled())) out.add(new Change("Nobody has gone back to Odessa, and " + name + " may see the vision again.", () -> WayBack.reset(server, p)));
        SylarData sylar = SylarData.get(server);
        SylarData.Stalk stalk = sylar.stalkOrNull(p.getUUID());
        SylarData.Drain drain = sylar.drainOrNull(p.getUUID());
        if (n <= 2 && (sylar.stage() != SylarData.DORMANT || !sylar.listed().isEmpty()))
            out.add(new Change("Sylar is asleep below the bunker, and forgets everyone he has watched, not only " + name + ".", () -> { SylarStory.reset(); sylar.resetStory(); LevelFive.refresh(server); }));
        if (n > 2 && n <= 14 && sylar.stage() == SylarData.BEATEN) out.add(new Change("Sylar is alive and out, watching.", () -> { sylar.stage(SylarData.OUT); sylar.outAt(server.overworld().getGameTime()); LevelFive.refresh(server); }));
        if (n == 3 && stalk != null && (stalk.sightings > 0 || stalk.duelWon || stalk.losses > 0 || stalk.ultimatums > 0))
            out.add(own("He starts again with " + name + ", from the first sighting.", () -> sylar.forgetStalk(p.getUUID())));
        if (n <= 4 && drain != null && drain.done) out.add(own("He hasn't drained " + name + ", so he may come for them. The Levels he took don't come back.", () -> SylarDrain.forget(p)));
        if ((n == 4 || n == 5) && stalk != null && stalk.ultimatums > 0) out.add(own("He has given " + name + " no Ultimatum.", () -> { stalk.ultimatums = stalk.saved = 0; sylar.changed(); }));
        if (n >= 4 && n <= 6 && stalk != null && (stalk.duelWon || stalk.losses > 0))
            out.add(own("The duel hasn't been fought by " + name + ". (A sword already won stays theirs.)", () -> { stalk.duelWon = false; stalk.losses = 0; stalk.next = stalk.rematch = -1; sylar.changed(); }));
    }

    /** What hasn't happened before line {@code n}, taken as done. */
    private static void redo(MinecraftServer server, ServerPlayer p, int n, List<Change> out) {
        String name = p.getGameProfile().getName();
        UUID id = p.getUUID();
        if (n == 1) {
            out.add(own(name + " lives the Last Day again, from the evening before, and wakes in the bunker as a new player does.", () -> PrologueCommands.again(p)));
            return;
        }
        if (!lived(p) && PrologueService.lives(p)) out.add(own(name + " has lived the Last Day, without seeing it.", () -> { LifelongFlags.set(p, PrologueService.SLEPT); p.setData(ModDataAttachments.BUNKER_AWOKEN, true); }));
        if (n == 2) return;
        EclipseSavedData sky = EclipseSavedData.get(server.overworld());
        if (sky.neverEclipsed()) out.add(new Change("The first Eclipse has been. It wakes nobody: they wake at the next.", sky::passOver));

        SylarData sylar = SylarData.get(server);
        SylarData.Stalk stalk = sylar.stalkOrNull(id);
        if (sylar.stage() < SylarData.OUT || !sylar.listed().containsKey(id))
            out.add(own("Sylar is out of his cell, and " + name + " is on his list.", () -> { if (sylar.stage() < SylarData.OUT) SylarStory.out(server); sylar.list(id, name); }));
        if (n <= 6) {
            int level = PlayerProgressionService.getPowerLevel(p), from = n == 3 ? SylarStalk.gate(1) : n == 4 ? SylarDrain.to() + 1 : SylarStalk.gate(4);
            if (level < from) out.add(new Change(name + " is Power Level " + level + ", and he waits for " + from + ". Only changing the story leaves it so (the line's own buttons don't wait).", null));
        }
        if (n == 3) return;
        if (stalk == null || stalk.sightings < SylarStalk.before())
            out.add(own("He has shown himself to " + name + " " + SylarStalk.before() + " times: next is the duel.", () -> { sylar.stalk(id).sightings = SylarStalk.before(); sylar.changed(); }));
        if (n == 4) return;
        SylarData.Drain drain = sylar.drainOrNull(id);
        if (drain == null || !drain.done)
            out.add(own("He has come for " + name + " already, and won't again. They keep their Levels.", () -> {
                SylarData.Drain d = sylar.drain(id);
                d.name = name; d.done = true; d.from = PlayerProgressionService.getPowerLevel(p);
                sylar.changed();
            }));
        if (n == 5) return;
        if (stalk == null || stalk.ultimatums == 0) out.add(own("He has given " + name + " an Ultimatum.", () -> { sylar.stalk(id).ultimatums = 1; sylar.changed(); }));
        if (n == 6) return;
        if (stalk == null || !stalk.duelWon) out.add(own(name + " has won the duel. They aren't given Hiro's sword.", () -> { SylarData.Stalk s = sylar.stalk(id); s.duelWon = true; s.next = -1; sylar.changed(); }));
        if (n == 7) return;

        WayBackData back = WayBackData.get(server);
        if (!back.won()) out.add(new Change("The way back is won.", back::win));
        ClaireData claire = ClaireData.get(server);
        if (n == 8) {
            if (!ClaireStory.stolen(server) || claire.stage() != ClaireData.Stage.NONE) out.add(new Change("Sylar has taken Claire out of the Last Day. Her call waits for line 9.", () -> { if (!ClaireStory.stolen(server)) ClaireStory.stealNow(server); }));
            return;
        }
        if (!PeterData.taken(server)) out.add(new Change("Peter is brought home, and follows " + name + ".", () -> { if (n == PAST) PeterHome.remember(server, List.of(id)); else PeterHome.summon(p); }));
        if (n == 9) { if (claire.onAir() < 0) out.add(new Change("Claire's call comes over the radio now, and its breach opens near " + name + ".", () -> ClaireStory.callNow(p))); return; }
        if (n == 10) { if (!claire.caged()) out.add(new Change("Claire is in the Wither's cage. A breach opened for her call stays where it is.", () -> ClaireStory.cageNow(server))); return; }
        // (It is over as soon as she stands beside them, so it can always be seen again, as her call can.)
        if (n == 11) {
            out.add(new Change("The Wither is beaten, and Claire comes home with " + name + " now." + (claire.freed() ? " (She is home already: she comes again.)" : ""),
                    () -> { if (claire.freed()) ClaireStory.reset(server); ClaireStory.freeNow(p); }));
            return;
        }
        if (!claire.freed()) out.add(new Change("The Wither is beaten and Claire is free, following " + name + ".", () -> { if (n == PAST) claire.freedOffstage(); else ClaireStory.freeNow(p); }));
        if (n == 12) return;

        PortalPact pact = PortalPact.get(server);
        EndData end = EndData.get(server);
        if (pact.openers().isEmpty()) out.add(new Change("The End portal has been opened, by " + name + ". No portal is lit for it.", () -> pact.remember(id, name)));
        if (n == 13) return;
        if (n == 14) {
            if (end.checkpoint != EndBattle.SYLAR || end.completed || end.stage == EndBattle.VICTORY)
                out.add(new Change("The Living Seal is beaten: Sylar waits for whoever comes to the End next.", () -> { end.stage = EndBattle.SYLAR; end.checkpoint = EndBattle.SYLAR; end.completed = false; end.participants.add(id); end.changed(); }));
            if (dragonLeft(server)) out.add(new Change("The world's own Dragon is gone.", () -> noDragon(server)));
            return;
        }
        if (!end.completed) out.add(new Change("Sylar is beaten and the End is won. Nobody is paid for it.", () -> { end.stage = EndBattle.COMPLETE; end.checkpoint = 0; end.completed = true; end.changed(); }));
        if (dragonLeft(server)) out.add(new Change("The world's own Dragon is gone.", () -> noDragon(server)));
        if (!TimeCrack.cracked(server)) out.add(new Change("Time is cracked, and Hiro's sword breaks into shards for whoever carries it.", () -> TimeCrack.crack(server)));
        if (n != PAST && !BlackHole.open(server)) out.add(new Change("The black hole opens over the End's island. It takes whoever comes near.", () -> BlackHole.openHere(server)));
    }

    /** A Dragon again in an End whose own was killed: made by the game's own fight as soon as somebody comes. */
    private static void dragon(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null || end.getDragonFight() == null) return;
        EndFightAccess fight = (EndFightAccess) end.getDragonFight();
        if (!fight.heroes$dragonKilled()) return;
        fight.heroes$needsScan(false);
        fight.heroes$dragonKilled(false);
        fight.heroes$dragonUUID(null);
    }

    /** The game's own fight still has its Dragon to come, in an End the story says is won: it would wake for the next to arrive. */
    private static boolean dragonLeft(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        return end != null && end.getDragonFight() != null && !((EndFightAccess) end.getDragonFight()).heroes$dragonKilled();
    }
    public static void noDragon(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null || end.getDragonFight() == null) return;
        dismiss(server);
        EndFightAccess fight = (EndFightAccess) end.getDragonFight();
        fight.heroes$needsScan(false);
        fight.heroes$dragonKilled(true);
        fight.heroes$previouslyKilled(true);
    }
    /**
     * The End's Dragon goes, and what it has breathed, whether its ground is loaded or not: left asleep in it, it woke with
     * the next fight there and flew over Sylar's last cut, spitting fire. (The game's own fight makes another if it still has one to come.)
     */
    static void dismiss(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null || end.getDragonFight() == null) return;
        EndFightAccess fight = (EndFightAccess) end.getDragonFight();
        UUID id = end.getDragonFight().getDragonUUID();
        if (id != null && !fight.heroes$dragonKilled() && !(end.getEntity(id) instanceof EnderDragon)) {
            EndData.get(server).dismissed.add(id);
            EndData.get(server).changed();
        }
        fight.heroes$dragonUUID(null);
        List<Entity> gone = new ArrayList<>(end.getDragons());
        for (Entity e : end.getAllEntities()) if (e instanceof DragonFireball || e instanceof AreaEffectCloud) gone.add(e);
        gone.forEach(Entity::discard);
    }
    @SubscribeEvent public static void joins(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon) || !(event.getLevel() instanceof ServerLevel end)) return;
        EndData data = EndData.get(end.getServer());
        if (!data.dismissed.remove(dragon.getUUID())) return;
        data.changed();
        event.setCanceled(true);
    }

    private static final Beat[] STARTS = {Beat.TOWN, Beat.PATCHED, Beat.BARN, Beat.LOW, Beat.SHOP, Beat.CALL, Beat.SHIP, Beat.ABOARD, Beat.FAR, Beat.HALL, Beat.RUN, Beat.SMOKE, Beat.CLAIRE, Beat.HOME, Beat.QUIET, Beat.DOWN, Beat.PLAN, Beat.TAKEN, Beat.MORNING, Beat.MASTS, Beat.KITE, Beat.NOON, Beat.WORN, Beat.MENDING};

    private static void reborn(MinecraftServer server, int n, List<Change> out) {
        Beat to = STARTS[Math.min(n, STARTS.length) - 1], beat = Reborn.beat(server);
        TurningData turning = TurningData.get(server);
        boolean turned = FlareWatch.turned(server);
        // The flare first: moved past the locked room, the chapter starts the countdown by itself, and only if nothing stands in the way of it.
        if (n < LAST ? FlareWatch.revealed(server) : turned)
            out.add(new Change((turned ? "The flare isn't turned aside: " : "") + "Its countdown is stopped, and nobody knows of the readings.", () -> FlareWatch.clear(server)));
        if (!Reborn.on(server)) out.add(new Change("The story is switched on again.", () -> AdminEvents.start(server, null, RebornAdmin.ROW, 6)));
        if (to != beat) out.add(new Change("The story goes " + (to.before(beat) ? "back" : "on") + " to \"" + to.says + "\", for everyone. Nobody is moved, paid, or paid twice.", () -> RebornAdmin.to(server, to)));
        if (n >= LAST && (turned || !FlareWatch.counting(server)))
            out.add(new Change("The flare's countdown starts from the top: " + FlareWatch.words(FlareWatch.LENGTH) + " of real time.", () -> { if (!FlareWatch.counting(server)) FlareWatch.hitsIn(server, FlareWatch.LENGTH); }));

        // (He is beaten once, for the story and the flare alike: taking the masts back doesn't bring him back.)
        boolean begun = !turning.masts.isEmpty() || !turning.charge.isEmpty();
        if (n <= MASTS && (turning.plan && n < MASTS || begun))
            out.add(new Change("The masts are listening again, and their coils are empty. (Forge Energy in one that wasn't turned stays in it.) Guynorman and Theresa have met nobody.", () -> { int beaten = turning.beaten; TurningCommands.reset(server); turning.beaten = beaten; turning.setDirty(); }));
        if (n < PAST_HIM && turning.beaten > 0) out.add(new Change("The Director hasn't been beaten: he bars Noonday's gate.", () -> { turning.beaten = 0; turning.setDirty(); }));
        if (n >= PAST_HIM && turning.beaten == 0) out.add(new Change("The Director is beaten. Nobody is given his Glass.", () -> { if (turning.beaten == 0) { turning.beaten = 1; turning.setDirty(); } }));
        if (n >= MASTS && (!turning.plan || n == MASTS && begun)) out.add(new Change("Guynorman's plan is known: the masts can be turned.", () -> TurningCommands.plan(server)));
        if (n > MASTS && turning.masts.size() < Masts.NEEDED) out.add(new Change("The nearest " + Masts.NEEDED + " masts are turned, wherever they are.", () -> TurningCommands.masts(server)));
    }
}
