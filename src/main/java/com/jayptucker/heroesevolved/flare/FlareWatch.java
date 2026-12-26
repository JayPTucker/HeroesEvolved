package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.network.FlareWatchPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.LastNight;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.team.HeroTeams;
import com.jayptucker.heroesevolved.team.TeamData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * The new world's flare, and who knows of it (docs/meridian.md). Nothing starts it but a player finding the readings the
 * Bureau of Meridian Survey keeps at Noonday (the user, December 21, 2026: "Once this is found, the solar flare countdown
 * really starts. Everyone on your team can see it"). From then it is {@link #LENGTH} of real, calendar time, counted
 * whether or not anyone is online, one clock for the whole world. The finder's team sees it; anyone else has to find the
 * readings, or join a team that has. Until then nobody in the towns or on the radio may say a flare is coming: ask
 * {@link #revealed} before any line that does.
 * <p>What it does on the way and when it arrives is the old world's storm, heat and land ({@link SolarFlare}), asked through
 * {@link #sky}: nothing before the day the sun is {@link #struck}, its signs from then, its stages over the two and a half weeks, its heat on its last real day, then the
 * hit, which gets worse for three of the world's days, counted only while someone is in the new world. {@link #turned}
 * ends it for good, before or after the hit ({@code turning/}).
 * <p><b>Where Volume Two's story runs, they find the date together</b> (the user, December 23, 2026: "The flare countdown should
 * start when everyone finds the information inside the base"): the clock starts in Noonday's locked room ({@code reborn/DeepHall}), and
 * readings somebody got hold of before that start nothing ({@link #waits}).
 * <p><b>And there it stops with a day left</b> (the user, December 23, 2026): nothing may hit before anybody could have learnt how to stop it. From
 * there it moves when the story does ({@link #hold(Beat)}; docs/volume-two-chapter-two.md, "The flare gets closer"): nearer with each thing they come through, and standing still in
 * between ({@link #holds}), so that nobody who stays away for a week comes back to a world that is gone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FlareWatch extends SavedData {
    /** The book that starts it ({@code tools/generate-outpost-papers.py} puts it in the chest in Noonday's hall). */
    public static final String READINGS = "The Noonday Readings";
    /** Two and a half weeks of real time (decided, December 2026): ten evenings at four a week. */
    public static final long LENGTH = Duration.ofHours(420).toMillis();
    /** Where it first stands still: a second short of its last day, so none of that day's heat has come. */
    static final long HOLD = FlareGeometry.LAST_DAY + 1000;
    /** The time of day, for tests to set. */
    static LongSupplier clock = System::currentTimeMillis;

    /** When it hits, by the calendar (milliseconds), or 0 before anyone found the readings. */
    private long arrives;
    /** The readings are out, whether or not the countdown has begun. */
    private boolean out;
    /** The sun was struck with no story to say so ({@link SunStrike}); and how long somebody has been in the new world waiting for that, in ticks. */
    private boolean struck;
    private int waited;
    /** Everyone who has found the readings, or was on the team of someone who did. */
    private final Set<UUID> knows = new HashSet<>();
    /** Ticks since it hit, counted while anyone is in the new world: how far the land under it has gone. */
    private long after;
    /** Which of its marks have been told ({@link #MARKS}), a bit each. */
    private int said;
    /** The world's day it was turned aside, or -1. */
    private long turned = -1;
    /** The story kept its clock when somebody last looked, and where: whenever that ends, it goes on from there. */
    private boolean held;
    private long at = HOLD;
    /** The console said when it hits, inside its last day: nothing holds that. */
    private boolean loose;

    /** Its marks on the way, each told once to everyone in the new world: with this long left (the last: it has hit). */
    private static final long[] MARKS = {Duration.ofDays(7).toMillis(), Duration.ofDays(3).toMillis(), FlareGeometry.LAST_DAY, Duration.ofHours(6).toMillis(), 0};
    /** The mark at which its heat reaches the ground, and the last. */
    private static final int HEAT = 2, HIT = MARKS.length - 1;
    /** The bit of {@link #said} for its standing still. */
    private static final int STOOD = 1 << 10;

    /** What it still has left while the story stands at {@code beat}: nothing of its last day before the night Guynorman comes to town, and less of it with each thing they come through. */
    static long hold(Beat beat) {
        return beat.from(Beat.WORN) ? Duration.ofHours(18).toMillis() : beat.from(Beat.FOLLOWS) ? Duration.ofHours(6).toMillis() : beat.from(Beat.COUNTED) ? Duration.ofHours(12).toMillis() : beat.from(Beat.TAKEN) ? Duration.ofHours(18).toMillis() : HOLD;
    }
    /** The least its clock shows now: what the story holds it at, or what it held it at when that ended. 0 where nothing does. */
    private long least(MinecraftServer server) { return holds(server) ? hold(Reborn.beat(server)) : held ? at : 0; }

    public static FlareWatch get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(FlareWatch::new, FlareWatch::load), "heroesevolved_flare_watch");
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /**
     * Whether the sun has been struck: before that it is only the sun, with no lights at night, no hiss and no lamp dipping, and nobody has a
     * word to say about it. In the story that is Lily's tour; without it, {@link SunStrike}'s own day.
     */
    public static boolean struck(@Nullable MinecraftServer server) {
        if (server == null) return false;
        FlareWatch watch = get(server);
        return watch.struck || watch.arrives > 0 || com.jayptucker.heroesevolved.reborn.Girders.struck() || Reborn.from(server, Beat.GIRDERS);
    }
    /** It has been, for good. */
    public static void strike(MinecraftServer server) { FlareWatch watch = get(server); watch.struck = true; watch.setDirty(); }
    /** The console: it hasn't been. */
    static void whole(MinecraftServer server) { FlareWatch watch = get(server); watch.struck = false; watch.waited = 0; watch.setDirty(); }
    /** Another {@code ticks} of somebody in the new world waiting for it: true once that is long enough. */
    boolean waited(int ticks) {
        if (waited < SunStrike.ALONE) { waited += ticks; setDirty(); }
        return waited >= SunStrike.ALONE;
    }

    /** Whether the readings are out: from then on the people of the new world know what is coming, with a countdown to it or without. */
    public static boolean revealed(@Nullable MinecraftServer server) { return server != null && (get(server).arrives > 0 || get(server).out && struck(server)); }
    /** Whether the countdown runs. */
    public static boolean counting(@Nullable MinecraftServer server) { return server != null && get(server).arrives > 0; }
    /** Whether finding the readings starts no countdown here: the story hasn't brought them all to the page with the date on it yet. */
    public static boolean waits(MinecraftServer server) {
        return get(server).arrives == 0 && Reborn.on(server) && Reborn.beat(server).before(Beat.RUN);
    }
    /** Whether the countdown goes no further than the story lets it ({@link #hold(Beat)}). (Without the story Guynorman is at home, and can be asked.) */
    public static boolean holds(MinecraftServer server) { return !get(server).loose && Reborn.on(server); }
    /** Whether it is standing still there now. */
    public static boolean stands(MinecraftServer server) { return LastNight.left() < 0 && counting(server) && !turned(server) && holds(server) && remaining(server) == hold(Reborn.beat(server)); }
    /** Milliseconds until it hits (0 once it has), or -1 before the countdown began. */
    public static long remaining(MinecraftServer server) {
        FlareWatch watch = get(server);
        if (watch.arrives == 0) return -1;
        // (On the last night it runs, and only there: what is left is the night's own.)
        long night = LastNight.left();
        if (night >= 0) return Math.max(1000, night);
        return Math.max(watch.least(server), watch.arrives - clock.getAsLong());
    }
    /** Whether it has been turned aside for good. */
    public static boolean turned(@Nullable MinecraftServer server) { return server != null && get(server).turned >= 0; }
    /** Whether it has hit and nobody has turned it. */
    public static boolean hit(@Nullable MinecraftServer server) { return revealed(server) && !turned(server) && remaining(server) == 0; }

    /** What hangs over the new world now ({@link FlareSky#over}). */
    static FlareSky sky(MinecraftServer server) {
        FlareWatch watch = get(server);
        if (watch.turned >= 0 || !struck(server)) return FlareSky.NONE;
        if (watch.arrives == 0) return new FlareSky(FlareSky.Kind.SIGNS, 0, 0);
        float progress = FlareGeometry.realTime(remaining(server), LENGTH);
        return new FlareSky(FlareSky.Kind.COMING, progress, FlareGeometry.swelter(progress, watch.after / 24000.0));
    }

    /** Whether {@code player} sees the countdown: they know, or someone on their team does. */
    public static boolean knows(MinecraftServer server, UUID player) {
        FlareWatch watch = get(server);
        if (!revealed(server)) return false;
        if (watch.knows.contains(player)) return true;
        TeamData.Team team = HeroTeams.teamOf(server, player);
        return team != null && team.members().keySet().stream().anyMatch(watch.knows::contains);
    }

    /** The Journal's lead for someone who knows; null for anyone else. */
    public static @Nullable String lead(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server == null || !knows(server, p.getUUID())) return null;
        if (turned(server)) return null;
        if (waits(server)) return "The Noonday Readings say a solar flare will hit this world. There's time yet: nobody can put a day to it.";
        String next = com.jayptucker.heroesevolved.turning.Turning.lead(server, p);
        if (!counting(server)) return "The Noonday Readings say a solar flare will hit this world. There's time yet: nobody can put a day to it. " + next;
        if (remaining(server) == 0) return "The flare has hit. The sun burns anything in the open by day and the land gets worse each day: keep under a roof, or sealed in a protective suit. It can still be turned. " + next;
        if (stands(server)) return "The flare is " + words(remaining(server)) + " away, and it has stopped there. Something is holding it, and nobody can say for how long. "
                + (remaining(server) < FlareGeometry.LAST_DAY ? "Its heat has reached the ground: in the open by day your heat gauge rises. " : "") + next;
        if (remaining(server) <= FlareGeometry.LAST_DAY) return "The flare's last day. Its heat has reached the ground: in the open by day your heat gauge rises, and things catch fire. " + next;
        return "The Noonday Readings say a solar flare will hit this world. The countdown at the top of your screen is real time, and it runs while you're away. " + next;
    }

    // ------------------------------------------------------------------
    // Finding out
    // ------------------------------------------------------------------

    /**
     * {@code p} has the readings: the countdown starts if it hadn't (unless it {@link #waits}), and they and their team see it
     * from now on. Once it has been turned aside they are only old papers: nobody is told a flare is coming.
     */
    public static void found(ServerPlayer p) { if (p.getServer() != null) found(p.getServer(), List.of(p), Set.of(), true); }

    /**
     * The same for everyone who is {@code there} as the page is read, and for {@code others}, who are told of it wherever they are. Not
     * {@code aloud}, there is only the line in the chat and the small clock: something else has their eyes, and {@link #announce} waits till it is over.
     */
    public static void found(MinecraftServer server, List<ServerPlayer> there, java.util.Collection<UUID> others, boolean aloud) {
        if (turned(server)) return;
        FlareWatch watch = get(server);
        boolean first = watch.arrives == 0 && !waits(server);
        if (!first && watch.knows.containsAll(others) && there.stream().allMatch(p -> watch.knows.contains(p.getUUID()))) return;
        watch.out = true;
        if (first) {
            // (Read before anything had struck it: then that is now. It can't be coming from a whole sun.)
            ServerLevel world = struck(server) ? null : NewWorld.world(server);
            if (world != null && !SunStrike.on()) SunStrike.begin(world, world.getGameTime() + 10, true);
            watch.arrives = clock.getAsLong() + LENGTH;
            HeroesEvolved.LOGGER.info("The new world's flare countdown has begun: it hits at {}", java.time.Instant.ofEpochMilli(watch.arrives));
        }
        Set<UUID> told = new LinkedHashSet<>();
        for (ServerPlayer p : there) told.add(p.getUUID());
        for (ServerPlayer p : there) {
            TeamData.Team team = HeroTeams.teamOf(server, p.getUUID());
            if (team != null) told.addAll(team.members().keySet());
        }
        told.addAll(others);
        // (Whoever had read them before there was a day to count to hears of it now.)
        if (first) told.addAll(watch.knows); else told.removeAll(watch.knows);
        watch.knows.addAll(told);
        watch.setDirty();
        for (UUID id : told) {
            ServerPlayer here = there.stream().filter(p -> p.getUUID().equals(id)).findFirst().orElse(null), x = here != null ? here : server.getPlayerList().getPlayer(id);
            if (x != null) tell(x, here != null || there.isEmpty() ? x : there.getFirst(), aloud);
        }
        for (ServerPlayer x : server.getPlayerList().getPlayers()) if (!told.contains(x.getUUID())) send(x, false);
    }

    /** How long {@code left} is, as a person says it: the whole of it, or the days, or at the end the hours. */
    static Component when(long left) {
        String key = "story.heroesevolved.flare_watch.when.";
        if (left > LENGTH - FlareGeometry.LAST_DAY) return Component.translatable(key + "whole");
        long hours = Duration.ofMillis(left).plusMinutes(59).toHours();
        return hours >= 48 ? Component.translatable(key + "days", hours / 24) : Component.translatable(key + "hours", Math.max(2, hours));
    }

    /** The day, across the screen of everyone who knows. */
    public static void announce(MinecraftServer server) {
        if (!counting(server) || turned(server) || remaining(server) == 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (knows(server, p.getUUID())) announce(p);
    }
    private static void announce(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 30));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("story.heroesevolved.flare_watch.subtitle", when(remaining(p.server))).withStyle(ChatFormatting.GOLD)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("story.heroesevolved.flare_watch.title").withStyle(ChatFormatting.WHITE)));
        p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 1, .5F);
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1, .7F);
        send(p, true);
    }

    private static void tell(ServerPlayer p, ServerPlayer finder, boolean aloud) {
        if (!counting(p.server)) {
            p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.known").withStyle(ChatFormatting.GOLD));
            return;
        }
        // (Whoever reads them late is told what is left of it, not what they say.)
        long left = remaining(p.server);
        if (left == 0) {
            p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.late").withStyle(ChatFormatting.GOLD));
            return;
        }
        Component when = when(left);
        p.sendSystemMessage((p == finder ? Component.translatable("story.heroesevolved.flare_watch.found", when)
                : Component.translatable("story.heroesevolved.flare_watch.team", finder.getDisplayName(), when)).withStyle(ChatFormatting.GOLD));
        if (aloud) announce(p); else send(p, false);
    }

    // ------------------------------------------------------------------
    // What each client is told
    // ------------------------------------------------------------------

    private static void send(ServerPlayer p, boolean fresh) {
        MinecraftServer server = p.getServer();
        if (server == null) return;
        PacketDistributor.sendToPlayer(p, counting(server) && knows(server, p.getUUID()) && !turned(server) ? new FlareWatchPayload(remaining(server), LENGTH, fresh, stands(server)) : FlareWatchPayload.NONE);
    }

    private static void sync(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false); }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) send(p, false); }

    /** Now and then to everyone: someone who joins or leaves a team begins to see it, or stops. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 10 || !counting(server) || turned(server)) return;
        get(server).step(server);
        if (server.getTickCount() % 100 == 50) sync(server);
    }

    /** One second of the countdown: the mark it has passed is told, and once it has hit, its days are counted. */
    void step(MinecraftServer server) {
        if (LastNight.left() >= 0) return;
        List<ServerPlayer> here = here(server);
        long left = remaining(server), least = least(server);
        boolean holds = holds(server), nearer = holds && least < at, back = holds && held && least > at && Reborn.at(server, Beat.WORN);
        // (It moves once nobody is watching a scene any more: whatever they have come through is over by then, and all of them see it.)
        if ((nearer || back) && here.stream().anyMatch(CutsceneGuard::watching)) return;
        // (Kept there by moving the day on. Once nothing holds it any more it has that much left, even if the world was shut for a month.)
        if (nearer || arrives - clock.getAsLong() < least) { arrives = clock.getAsLong() + least; left = least; setDirty(); }
        if (holds != held || holds && at != least) { held = holds; if (holds) at = least; setDirty(); }
        if (nearer) nearer(server, here, left);
        // (The shield has pushed it back, for as long as it held.)
        if (back) {
            for (ServerPlayer p : here) if (knows(server, p.getUUID())) {
                p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.back", when(left)).withStyle(ChatFormatting.GOLD));
                send(p, false);
            }
            SolarFlare.syncAll(server);
        }
        if (holds && left == HOLD && (said & STOOD) == 0 && !here.isEmpty()) {
            said |= STOOD | 0b11;
            for (ServerPlayer p : here) if (knows(server, p.getUUID())) {
                p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.stands").withStyle(ChatFormatting.GOLD));
                send(p, false);
            }
            return;
        }
        if (left == 0 && !here.isEmpty()) { after = Math.min(after + 20, (long) ((FlareGeometry.SWELTER_DAYS + 1) * 24000)); setDirty(); }
        // The marks it passed while nobody was here: only the last of them is told.
        int mark = -1;
        for (int i = 0; i < MARKS.length; i++) if (left <= MARKS[i]) mark = i;
        if (mark < 0 || (said & 1 << mark) != 0 || here.isEmpty()) return;
        said |= (2 << mark) - 1;
        setDirty();
        // MUSIC HOOK (the user's own cue): each mark of the new world's countdown, and the hit.
        for (ServerPlayer p : here) {
            p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.mark." + mark).withStyle(mark >= HEAT ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
            if (mark == HEAT || mark == HIT) p.sendSystemMessage(Component.translatable("story.heroesevolved.flare_watch.mark." + mark + ".after").withStyle(ChatFormatting.GRAY));
            if (mark == HIT) {
                p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 1, .4F);
                p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, .8F, .5F);
                SolarFlare.send(p, true);
            }
        }
        if (mark == HIT) HeroesEvolved.LOGGER.info("The new world's flare has hit");
    }

    /** The story has moved, and it with it: over everybody who knows. */
    private void nearer(MinecraftServer server, List<ServerPlayer> here, long left) {
        // (Each mark it went past on the way is behind them, but for its heat: that is told by itself if they haven't heard.)
        for (int i = 0; i < MARKS.length; i++) if (i != HEAT && left <= MARKS[i]) said |= 1 << i;
        said |= STOOD;
        String step = "story.heroesevolved.flare_watch.nearer." + (left > Duration.ofHours(12).toMillis() ? 0 : left > Duration.ofHours(6).toMillis() ? 1 : 2);
        for (ServerPlayer p : here) if (knows(server, p.getUUID())) {
            p.sendSystemMessage(Component.translatable(step, when(left)).withStyle(ChatFormatting.GOLD));
            announce(p);
        }
        SolarFlare.syncAll(server);
        HeroesEvolved.LOGGER.info("The new world's flare is nearer: {}", words(left));
    }

    /** Everyone in the new world itself (never its Nether or End). */
    private static List<ServerPlayer> here(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        return world == null ? List.of() : List.copyOf(world.players());
    }

    /** It is turned aside, for good: the sun is itself again, nobody counts any more, and the towns can stop looking up. */
    public static void turn(MinecraftServer server) {
        FlareWatch watch = get(server);
        watch.turned = server.overworld().getDayTime() / 24_000;
        watch.setDirty();
        HeroesEvolved.LOGGER.info("The new world's flare has been turned");
        HeatFatigue.standAll(server);
        SolarFlare.syncAll(server);
        sync(server);
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    public static String status(MinecraftServer server) {
        long left = remaining(server);
        if (turned(server)) return "The flare was turned aside on day " + (get(server).turned + 1) + ". The sun is quiet.";
        if (left < 0 && revealed(server)) return "The readings are out (" + get(server).knows.size() + " player(s) know), and the countdown starts once they have all read the date in Noonday's locked room. Start the countdown, or Hits in a day, starts it now.";
        if (!struck(server)) return "The sun is whole: nothing has struck it yet. " + (Reborn.on(server) ? "That is on Lily's tour, as she passes the picture house." : "With no story here that comes by itself, by day, once somebody has been here for a day.");
        if (left < 0) return "Nobody has found the readings: no countdown, and nobody in the new world says a flare is coming. The signs show (auroras, static, the scar, lamps that falter).";
        if (left == 0) return String.format(java.util.Locale.ROOT, "The flare has hit: %.1f of the world's days ago (counted while someone is in the new world), the land %d%% gone. %d player(s) know.",
                get(server).after / 24000.0, Math.round(100 * sky(server).swelter()), get(server).knows.size());
        return "The flare hits in " + words(left) + " of real time (" + java.time.Instant.ofEpochMilli(get(server).arrives).truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
                + "); " + get(server).knows.size() + " player(s) know." + (stands(server) ? " It stands still there until the story moves on. Hits in a day lets it run."
                : holds(server) ? " It will stop with " + words(hold(Reborn.beat(server))) + " left, and move on only when the story does." : "");
    }

    /** "13d 23h 59m", and in its last hour "59m 12s". */
    public static String words(long millis) {
        long s = (millis + 999) / 1000, m = s / 60, h = m / 60, d = h / 24;
        return d > 0 ? String.format(java.util.Locale.ROOT, "%dd %02dh %02dm", d, h % 24, m % 60)
                : h > 0 ? String.format(java.util.Locale.ROOT, "%dh %02dm", h, m % 60) : String.format(java.util.Locale.ROOT, "%dm %02ds", m, s % 60);
    }

    /** The console: it hits {@code millis} from now (starting it if need be; nobody new is told). */
    public static String hitsIn(MinecraftServer server, long millis) {
        FlareWatch watch = get(server);
        watch.out = true;
        watch.arrives = Math.max(1, clock.getAsLong() + millis);
        watch.after = 0;
        watch.turned = -1;
        watch.held = false;
        watch.at = HOLD;
        watch.loose = millis < HOLD;
        // The marks it is jumped past are not told; the next one is.
        watch.said = 0;
        for (int i = 0; i < MARKS.length; i++) if (millis < MARKS[i]) watch.said |= 1 << i;
        if (millis <= 0) watch.said &= ~(1 << HIT);
        watch.setDirty();
        sync(server);
        SolarFlare.syncAll(server);
        return status(server);
    }

    /** The console has put the story somewhere in Chapter Two: it hangs where the story has it there, however long this world's countdown still had. (Moved by hand it stays as it was put.) */
    public static void follow(MinecraftServer server) {
        FlareWatch watch = get(server);
        if (!counting(server) || !holds(server) || turned(server) || !Reborn.from(server, Beat.SMOKE)) return;
        watch.held = true;
        watch.at = hold(Reborn.beat(server));
        watch.arrives = clock.getAsLong() + watch.at;
        for (int i = 0; i < MARKS.length; i++) if (watch.at <= MARKS[i]) watch.said |= 1 << i;
        watch.said |= STOOD;
        watch.setDirty();
        SolarFlare.syncAll(server);
    }

    /** The console: it hit {@code days} of the world's days ago, the land as it is by then. */
    public static String hitAgo(MinecraftServer server, double days) {
        hitsIn(server, 0);
        FlareWatch watch = get(server);
        watch.after = Math.round(days * 24000);
        watch.said = (1 << MARKS.length) - 1;
        SolarFlare.syncAll(server);
        return status(server);
    }

    /** The console: no countdown, as if nobody had found the readings. */
    public static String clear(MinecraftServer server) {
        FlareWatch watch = get(server);
        watch.arrives = watch.after = 0;
        watch.said = 0;
        watch.turned = -1;
        watch.out = watch.held = watch.loose = false;
        watch.at = HOLD;
        watch.knows.clear();
        watch.setDirty();
        HeatFatigue.standAll(server);
        sync(server);
        SolarFlare.syncAll(server);
        return "The new world's countdown is stopped and forgotten; whoever finds the readings next, or still carries them, starts it again.";
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    public static FlareWatch load(CompoundTag tag, HolderLookup.Provider registries) {
        FlareWatch w = new FlareWatch();
        w.arrives = tag.getLong("arrives");
        w.out = w.arrives > 0 || tag.getBoolean("out");
        w.after = tag.getLong("after");
        w.said = tag.getInt("said");
        w.held = tag.getBoolean("held");
        w.at = tag.contains("at") ? tag.getLong("at") : HOLD;
        w.loose = tag.getBoolean("loose");
        w.turned = tag.contains("turned") ? tag.getLong("turned") : -1;
        w.struck = tag.getBoolean("struck");
        w.waited = tag.getInt("waited");
        for (Tag t : tag.getList("knows", Tag.TAG_INT_ARRAY)) w.knows.add(NbtUtils.loadUUID(t));
        return w;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("arrives", arrives);
        tag.putBoolean("out", out);
        tag.putLong("after", after);
        tag.putInt("said", said);
        tag.putBoolean("held", held);
        tag.putLong("at", at);
        tag.putBoolean("loose", loose);
        tag.putLong("turned", turned);
        tag.putBoolean("struck", struck);
        tag.putInt("waited", waited);
        ListTag list = new ListTag();
        for (UUID id : knows) list.add(NbtUtils.createUUID(id));
        tag.put("knows", list);
        return tag;
    }
}
