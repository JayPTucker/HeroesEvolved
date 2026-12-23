package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ChapterTitlePayload;
import com.jayptucker.heroesevolved.time.wayback.ChapterThreeGeometry;
import com.jayptucker.heroesevolved.wither.ChapterFourGeometry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The first volume's chapter titles (the user, December 22, 2026), as the server plays them: VOLUME ONE on the ground, one
 * slow glide past everyone, and the chapter's card before what they are about to fight. {@link TitleMove} is the move and
 * {@code client/effects/ChapterFilm} draws it; whoever's fight it is says when it begins, stands everyone in it, and waits for
 * it ({@code time/wayback/WayBackPast}, {@code wither/WitherTitle}). (The End's chapter is shown by {@code endgame/Greeting}.)
 *
 * <ul>
 *   <li>Each player is shown each once, ever: it is marked when it has played out for them, or they have skipped it. One who
 *   leaves in the middle is shown it next time.</li>
 *   <li>Nothing hurts anyone while they watch, and no mob goes for them ({@link CutsceneGuard}).</li>
 *   <li>It is over once it has played out, or everyone watching has skipped it.</li>
 *   <li><b>Its clock starts once everyone watching has loaded</b> ({@link #ready}), or it has waited long enough. The game keeps
 *   "Loading terrain..." up until the ground under the player has been drawn, and a lens that has gone off to the lettering
 *   never draws it: on a real trip to the past, that screen covered the title for thirty seconds.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ChapterTitles {
    public enum Chapter {
        /** "103 Years Ago...": the party lands in the stopped second. */
        THREE(Cutscene.CHAPTER_THREE, "chapter_three"),
        /** "Fight or Flight": the Wither that has Claire. */
        FOUR(Cutscene.CHAPTER_FOUR, "chapter_four");

        public final Cutscene scene;
        /** The card's picture ({@code tools/generate-volume-title.py}), and its mark in {@code CHAPTERS_SEEN}. */
        public final String picture;
        final ResourceLocation mark;

        Chapter(Cutscene scene, String picture) {
            this.scene = scene;
            this.picture = picture;
            mark = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, picture);
        }

        /** Its move, past a party of {@code count}. */
        public TitleMove move(int count) {
            return switch (this) {
                case THREE -> ChapterThreeGeometry.move(count);
                case FOUR -> ChapterFourGeometry.move(count);
            };
        }
    }

    /** How long the others wait for someone who is still loading, and how long it waits with nobody ready (the game's own loading screen gives up then). */
    static final int WAIT_FRIENDS = 200, WAIT_ANYONE = 600;

    private static final class Show {
        final ServerLevel level;
        final int end;
        /** The console's showing: it doesn't count as having seen it. */
        final boolean shown;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        /** The level's tick it began on, or before it has {@link ChapterTitlePayload#STAND_BY}. */
        long began = ChapterTitlePayload.STAND_BY;
        /** Whose clients have loaded, how long it has waited, and since the first of them had. */
        final Set<UUID> ready = new HashSet<>();
        int waited, since;
        /** How many stand in it: its move is laid past them. */
        final int count;
        /** Done for each as it is over for them. */
        final Consumer<ServerPlayer> after;
        int t = -1;

        Show(ServerLevel level, int end, int count, boolean shown, Consumer<ServerPlayer> after) {
            this.level = level; this.end = end; this.count = count; this.shown = shown; this.after = after;
        }

        void add(ServerPlayer p) {
            watching.put(p.getUUID(), p);
            // (Nobody is at the other end of a fake one.)
            if (p instanceof FakePlayer) ready.add(p.getUUID());
        }

        /** One tick of standing by. Returns whether it may begin. */
        boolean loaded() {
            if (ready.containsAll(watching.keySet())) return true;
            return ++waited >= WAIT_ANYONE || !ready.isEmpty() && ++since >= WAIT_FRIENDS;
        }
    }

    private static final Map<Chapter, Show> ON = new EnumMap<>(Chapter.class);

    private ChapterTitles() {}

    // ------------------------------------------------------------------ who has seen it

    /** Whether {@code p} is still to be shown {@code c}'s title: they haven't been, and the server plays it. */
    public static boolean due(ServerPlayer p, Chapter c) { return Cutscenes.on(c.scene) && !seen(p, c) && p.isAlive() && !p.isSpectator(); }

    public static boolean seen(ServerPlayer p, Chapter c) { return p.getData(ModDataAttachments.CHAPTERS_SEEN).seen().contains(c.mark); }

    public static void mark(ServerPlayer p, Chapter c) { p.setData(ModDataAttachments.CHAPTERS_SEEN, p.getData(ModDataAttachments.CHAPTERS_SEEN).with(c.mark)); }

    /** The console: {@code p} is shown each of them again when they next come to it. */
    public static String forget(ServerPlayer p) {
        p.removeData(ModDataAttachments.CHAPTERS_SEEN);
        return p.getGameProfile().getName() + " will be shown the first volume's chapter titles again, when they next come to each.";
    }

    // ------------------------------------------------------------------ playing it

    /**
     * {@code c}'s title begins for {@code watching}, who already stand where it films them.
     *
     * @param count how many stand there, watching or not: the lens goes by all of them
     * @param shown the console's showing: it doesn't count as having seen it
     * @param after done for each as it is over for them, played out or skipped
     */
    public static void begin(Chapter c, ServerLevel level, List<ServerPlayer> watching, int count, boolean shown, Consumer<ServerPlayer> after) {
        end(c);
        if (watching.isEmpty()) return;
        Show s = new Show(level, c.move(count).end, count, shown, after);
        ON.put(c, s);
        for (ServerPlayer p : watching) { s.add(p); tell(c, s, p); }
        HeroesEvolved.LOGGER.info("{} stands by for {}", c.scene.title, watching.stream().map(p -> p.getGameProfile().getName()).toList());
    }

    /** {@code p} comes in while it plays: they see it from where it is. */
    public static void join(Chapter c, ServerPlayer p) {
        Show s = ON.get(c);
        if (s == null) return;
        s.add(p);
        tell(c, s, p);
    }

    /** {@code p}'s client has loaded the world round it, and stands by. */
    public static void ready(ServerPlayer p) {
        for (Show s : ON.values()) if (s.watching.containsKey(p.getUUID())) s.ready.add(p.getUUID());
    }

    private static void tell(Chapter c, Show s, ServerPlayer p) { PacketDistributor.sendToPlayer(p, new ChapterTitlePayload(c.ordinal(), s.began, s.count)); }

    /** For the tests: {@code p}'s world is still loading. */
    static void unready(ServerPlayer p) { for (Show s : ON.values()) s.ready.remove(p.getUUID()); }

    /** One tick of it. Returns whether it is still on: whoever waits for it waits on. */
    public static boolean tick(Chapter c) {
        Show s = ON.get(c);
        if (s == null) return false;
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.level);
        for (ServerPlayer p : s.watching.values()) p.fallDistance = 0;
        if (s.began == ChapterTitlePayload.STAND_BY && !s.watching.isEmpty()) {
            if (s.loaded()) {
                s.began = s.level.getGameTime() + 1;
                for (ServerPlayer p : s.watching.values()) tell(c, s, p);
            }
            return true;
        }
        s.t++;
        if (s.t < s.end && !s.watching.isEmpty()) return true;
        ON.remove(c);
        for (ServerPlayer p : s.watching.values()) seen(c, s, p);
        return false;
    }

    /** It is over for {@code p}, played out or skipped. */
    private static void seen(Chapter c, Show s, ServerPlayer p) {
        if (!s.shown) mark(p, c);
        s.after.accept(p);
    }

    /** {@code p}'s client has skipped the film on its screen: they needn't wait for it, but the fight still waits for the others. */
    public static void skipped(ServerPlayer p) {
        for (var e : ON.entrySet()) {
            Show s = e.getValue();
            if (s.watching.remove(p.getUUID()) != null) seen(e.getKey(), s, p);
        }
    }

    /** It is over now, wherever it was (the fight was called off, or the console's Next beat): nothing of it is left on anyone's screen. */
    public static void end(Chapter c) {
        Show s = ON.remove(c);
        if (s != null) for (ServerPlayer p : s.watching.values()) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, ChapterTitlePayload.STOP);
    }

    /** As {@link #end}, but the story goes on from here: what follows it for each still does. It doesn't count as seen. */
    public static void cut(Chapter c) {
        Show s = ON.get(c);
        end(c);
        if (s != null) for (ServerPlayer p : s.watching.values()) s.after.accept(p);
    }

    // ------------------------------------------------------------------ questions

    public static boolean running(Chapter c) { return ON.containsKey(c); }

    /** Ticks into it (0 while it stands by), or -1 with none on. */
    public static int ticks(Chapter c) { Show s = ON.get(c); return s == null ? -1 : Math.max(0, s.t); }

    /** Whether {@code p} is watching one now ({@link CutsceneGuard}). */
    public static boolean watching(ServerPlayer p) {
        for (Show s : ON.values()) if (s.watching.containsKey(p.getUUID())) return true;
        return false;
    }

    /** What is on, for the console, or "". */
    public static String status(Chapter c) {
        Show s = ON.get(c);
        return s == null ? "" : c.scene.title + " (" + (s.began == ChapterTitlePayload.STAND_BY ? "waiting for " + (s.watching.size() - s.watching.keySet().stream().filter(s.ready::contains).count()) + " to load" : Math.max(0, s.t) / 20 + " s in")
                + ", " + s.watching.size() + " watching)";
    }

    /** Nothing hurts whoever is watching: not only a mob's blows (those are {@link CutsceneGuard}'s), a friend's and the room's too. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (!ON.isEmpty() && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        for (Show s : ON.values()) s.watching.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { ON.clear(); }

    /** For the client: which one {@code ordinal} is, or null. */
    public static @Nullable Chapter of(int ordinal) { return ordinal < 0 || ordinal >= Chapter.values().length ? null : Chapter.values()[ordinal]; }
}
