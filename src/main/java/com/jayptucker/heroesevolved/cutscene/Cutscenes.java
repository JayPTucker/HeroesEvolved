package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.endgame.DeathRehearsal;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endportal.GreetingRehearsal;
import com.jayptucker.heroesevolved.endportal.Plunge;
import com.jayptucker.heroesevolved.endportal.PlungeRehearsal;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.intro.TimeGather;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroVisit;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cutscenes by hand (docs/admin-menu.md, "Cutscenes"; the user, December 21, 2026): the console plays any of the story's
 * cutscenes for one player, whether or not they have come to it, and stops it again. It is a showing, not the event:
 * nothing it would do to the world, the story or the player happens. They are taken to where it plays, nothing hurts them
 * there, and they are put back where they stood when it is over, when it is stopped, and when they next log in if they
 * or the server left in the middle (their way home is saved before they go: {@code CUTSCENE_VISIT}).
 *
 * <p>Whether the story plays each scene at all is {@link CutsceneSettings}'.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Cutscenes {
    /** The dark before each scene, at least and at most, while the place it plays in loads (ticks). */
    public static final int DARK = 80, DARK_MOST = 300;
    /** Sylar's death to the strike, one after another, as the ending plays them (the fall's shows the volume's title too, if it is on). */
    public static final List<Cutscene> ENDING = List.of(Cutscene.DEATH, Cutscene.SPACE, Cutscene.LOADING, Cutscene.FALL);

    private static final class Show {
        final ServerPlayer player;
        final Deque<Cutscene> next = new ArrayDeque<>();
        /** Advancements they had not made: going to a place for a showing doesn't count as having been there. */
        final List<AdvancementHolder> unmade = new ArrayList<>();
        Cutscene now;
        Rehearsal scene;
        /** Ticks of the dark before it, then ticks of the scene. */
        int dark, ticks = -1;

        Show(ServerPlayer player) { this.player = player; }
    }

    private static final Map<UUID, Show> SHOWS = new HashMap<>();

    private Cutscenes() {}

    /** Whether the server plays {@code c} when the story comes to it. */
    public static boolean on(Cutscene c) { return CutsceneSettings.on(c); }

    /** Whether the console is showing {@code p} a cutscene now (so nothing where they are is really happening to them). */
    public static boolean showing(ServerPlayer p) { return showing(p.getUUID()); }
    public static boolean showing(UUID id) { return SHOWS.containsKey(id); }

    /** Whether anyone is being shown one. */
    public static boolean any() { return !SHOWS.isEmpty(); }

    private static Rehearsal rehearsal(Cutscene c) {
        return switch (c) {
            case LAST_DAY -> PrologueService.rehearsal();
            case WAKE, BUTTERFLY, THEFT -> WayBack.rehearsal(c);
            case DEATH -> new DeathRehearsal(false);
            case UNDONE -> new DeathRehearsal(true);
            case SPACE -> SolarFlare.rehearsal();
            case LOADING, FALL, VOLUME, THRONE -> Landfall.rehearsal(c);
            case PLUNGE -> new PlungeRehearsal();
            case GREETING -> new GreetingRehearsal();
            case CAST_OFF -> new com.jayptucker.heroesevolved.endgame.CastOffRehearsal();
            case REVEAL -> new com.jayptucker.heroesevolved.endgame.RevealRehearsal();
            case CHAPTER_THREE -> WayBack.rehearsal(c);
            case CHAPTER_FOUR -> new com.jayptucker.heroesevolved.wither.WitherTitle.Showing();
            case STEEL -> new com.jayptucker.heroesevolved.reborn.Splinter.Showing();
            case GIRDERS -> new com.jayptucker.heroesevolved.reborn.Girders.Showing();
            case LEAVING -> new com.jayptucker.heroesevolved.reborn.Leaving.Showing();
            case TRACKER -> new com.jayptucker.heroesevolved.reborn.TrackerScene.Showing();
            case GLASS -> new com.jayptucker.heroesevolved.reborn.ColdRoom.Showing();
            case HALL -> new com.jayptucker.heroesevolved.reborn.DeepHall.Showing();
            case DOOR -> new com.jayptucker.heroesevolved.reborn.IronDoor.Showing();
            case FELT -> new com.jayptucker.heroesevolved.nights.Felt.Showing();
            case REUNION -> new com.jayptucker.heroesevolved.reborn.Reunion.Showing();
            case SUPPER -> new com.jayptucker.heroesevolved.reborn.Supper.Showing();
            case NIGHT -> new com.jayptucker.heroesevolved.reborn.NightCall.Showing(false);
            case SIX -> new com.jayptucker.heroesevolved.reborn.NightCall.Showing(true);
            case MORNING -> new com.jayptucker.heroesevolved.reborn.Morning.Showing();
            case COUNTED -> new com.jayptucker.heroesevolved.reborn.CountedIn.Showing();
            case NINE_FIFTEEN -> new com.jayptucker.heroesevolved.reborn.NineFifteen.Showing();
            case KITE -> new com.jayptucker.heroesevolved.reborn.ThirdMast.Showing(false);
            case GOES -> new com.jayptucker.heroesevolved.reborn.ThirdMast.Showing(true);
            case PULLS -> new com.jayptucker.heroesevolved.reborn.LastNight.Showing(com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film.PULLS);
            case CLIMBS -> new com.jayptucker.heroesevolved.reborn.LastNight.Showing(com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film.CLIMBS);
            case HOLDS -> new com.jayptucker.heroesevolved.reborn.LastNight.Showing(com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film.HOLDS);
            case MENDS -> new com.jayptucker.heroesevolved.reborn.Mending.Showing();
        };
    }

    // ------------------------------------------------------------------
    // Playing and stopping
    // ------------------------------------------------------------------

    /** Plays {@code scenes} for {@code p}, one after another. Returns what happened, for the console. */
    public static String play(ServerPlayer p, List<Cutscene> scenes) {
        String name = p.getGameProfile().getName();
        if (scenes.isEmpty() || p.getServer() == null) return "No cutscene to play.";
        if (showing(p)) return name + " is already being shown " + SHOWS.get(p.getUUID()).now.title + ". Stop it first.";
        String busy = busy(p);
        if (busy != null) return "Can't show " + name + " a cutscene now: " + busy + ".";
        for (Cutscene c : scenes) {
            String refused = rehearsal(c).refuses(p);
            if (refused != null) return "Can't show " + name + " " + c.title + ": " + refused + ".";
        }
        // (Taken to a street nobody had been in, they stopped the server until it was made.)
        ServerLevel world = NewWorld.world(p.getServer());
        List<BlockPos> stages = scenes.stream().map(c -> rehearsal(c).where(p)).filter(java.util.Objects::nonNull).toList();
        java.util.function.BooleanSupplier made = () -> {
            boolean all = true;
            for (BlockPos at : stages) all &= LandFirst.made(world, List.of(at), 16);
            return all;
        };
        if (!made.getAsBoolean()) return LandFirst.go(p, made, name + " is shown it", () -> play(p, scenes));
        Show show = new Show(p);
        show.next.addAll(scenes);
        for (AdvancementHolder a : p.getServer().getAdvancements().getAllAdvancements())
            if (!p.getAdvancements().getOrStartProgress(a).isDone()) show.unmade.add(a);
        // The way home, saved before they go anywhere.
        p.setData(ModDataAttachments.CUTSCENE_VISIT, TimeIntroVisit.capture(p));
        TimeIntroService.persist(p);
        SHOWS.put(p.getUUID(), show);
        TimeIntroService.suspendPowers(p);
        p.closeContainer();
        p.stopRiding();
        p.ejectPassengers();
        grounded(p);
        advance(show);
        HeroesEvolved.LOGGER.info("Showing {} {}", name, scenes);
        return "Showing " + name + " " + String.join(", then ", scenes.stream().map(c -> c.title).toList())
                + ". Nothing in it counts, and they come back to where they stood.";
    }

    /** What keeps {@code p} from being shown anything now, or null. */
    private static @Nullable String busy(ServerPlayer p) {
        if (!p.isAlive()) return "they are dead";
        if (p.isSpectator()) return "they are spectating";
        String place = p.level().dimension().location().getNamespace().equals(HeroesEvolved.MOD_ID) && !NewWorld.is(p.level().dimension())
                ? p.level().dimension().location().getPath().replace('_', ' ') : null;
        if (place != null) return "they are in a place of the story (" + place + ")";
        if (BunkerService.isAwakening(p)) return "they are still waking in the bunker";
        if (PrologueService.isWaiting(p) || PrologueService.isMember(p)) return "they are living the Last Day";
        if (WayBack.travelling(p)) return "they are on their way back in time";
        if (TimeIntroService.isVisiting(p) || TimeGather.gathering(p)) return "they are in a vision of Odessa";
        if (BlackHole.held(p) || LastCut.watching(p) || Landfall.falling(p) || com.jayptucker.heroesevolved.newworld.Beginning.held(p) || SolarFlare.watching(p) || Plunge.watching(p)) return "a cutscene is already playing for them";
        if (EndBattle.active() && p.level().dimension().equals(Level.END)) return "they are in the End while its fight is on";
        return null;
    }

    /** On to the next scene of the showing, in the dark; home after the last. */
    private static void advance(Show show) {
        Cutscene c = show.next.poll();
        if (c == null) { over(show, true); return; }
        show.now = c;
        show.scene = rehearsal(c);
        show.dark = 0;
        show.ticks = -1;
        dark(show.player);
        // What comes after the last cut, they see with the blade's pieces in them (its own burst puts them there).
        if (c == Cutscene.SPACE || c == Cutscene.LOADING || c == Cutscene.FALL || c == Cutscene.VOLUME) BladeWounds.showing(show.player);
        show.scene.set(show.player);
    }

    private static void dark(ServerPlayer p) { ScreenTintPayload.send(p, 0xFF000000, 60, ScreenTintPayload.Style.HOLD); }

    /** Stops what {@code p} is being shown and brings them back. */
    public static String stop(ServerPlayer p) {
        Show show = SHOWS.get(p.getUUID());
        if (show == null) return p.getGameProfile().getName() + " isn't being shown a cutscene.";
        String title = show.now.title;
        over(show, true);
        return "Stopped " + title + "; " + p.getGameProfile().getName() + " is back where they stood.";
    }

    /** Stops every showing. */
    public static String stopAll() {
        int n = SHOWS.size();
        for (Show show : List.copyOf(SHOWS.values())) over(show, true);
        return n == 0 ? "No cutscene was being shown." : "Stopped " + n + (n == 1 ? " showing; they are" : " showings; everyone is") + " back where they stood.";
    }

    /** The showing is over; {@code home}: they go back now (not as they log out: at their next login). */
    private static void over(Show show, boolean home) {
        SHOWS.remove(show.player.getUUID());
        BladeWounds.over(show.player);
        // In the dark from here until they are home: what the scene drew is gone a moment before they are.
        if (home && !show.player.hasDisconnected()) dark(show.player);
        try {
            show.scene.end(show.player);
        } catch (RuntimeException e) {
            // Whatever went wrong in a scene, the way home still opens.
            HeroesEvolved.LOGGER.error("Ending the showing of {} went wrong", show.now, e);
        }
        if (!home) return;
        ServerPlayer p = show.player;
        if (p.hasDisconnected()) return;
        // (Kept in SHOWS while they travel, so nothing on the way takes it for a real journey.)
        SHOWS.put(p.getUUID(), show);
        try { bringHome(p); } finally { SHOWS.remove(p.getUUID()); }
        for (AdvancementHolder a : show.unmade) {
            var progress = p.getAdvancements().getOrStartProgress(a);
            if (progress.isDone()) for (String criterion : a.value().criteria().keySet()) p.getAdvancements().revoke(a, criterion);
        }
    }

    /** {@code p} is put where their ticket says, and it is used up. */
    private static void bringHome(ServerPlayer p) {
        TimeIntroVisit to = p.getData(ModDataAttachments.CUTSCENE_VISIT);
        p.setData(ModDataAttachments.CUTSCENE_VISIT, TimeIntroVisit.empty());
        if (!to.pending() || p.getServer() == null) return;
        if (p.getForcedPose() == Pose.SLEEPING) p.setForcedPose(null);
        if (!p.isAlive()) return;
        ServerLevel level = p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, to.dimension()));
        if (level == null) level = p.getServer().overworld();
        place(p, level, new Vec3(to.x(), to.y(), to.z()), to.yaw(), to.pitch());
        p.setPortalCooldown();
        // What the scene only showed this client: the sky's hour, and what was in their hands.
        p.getServer().getPlayerList().sendLevelInfo(p, level);
        p.inventoryMenu.sendAllDataToRemote();
        TimeIntroService.persist(p);
        ScreenTintPayload.send(p, 0xFF000000, 30, ScreenTintPayload.Style.FLASH);
    }

    /** Sets {@code p} down (a fake player's connection ignores teleports, so it is moved by hand too). */
    public static void place(ServerPlayer p, ServerLevel level, Vec3 at, float yaw, float pitch) {
        NewWorld.moving(p, () -> p.teleportTo(level, at.x, at.y, at.z, yaw, pitch));
        if (p.level() == level) p.absMoveTo(at.x, at.y, at.z, yaw, pitch);
        // Head and body with it: the others' screens are told of those apart.
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }

    /** On their feet: a creative player in flight would hang through a scene that drops them. */
    public static void grounded(ServerPlayer p) {
        if (p.getAbilities().flying) { p.getAbilities().flying = false; p.onUpdateAbilities(); }
        if (p.isFallFlying()) p.stopFallFlying();
    }

    /**
     * A clear morning, for {@code p}'s eyes only, each second of a scene that needs one: the world's own hour and weather
     * are left alone (they get those back as they go home). Sent after the server's own word on the hour.
     */
    public static void sunny(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server.getTickCount() % 20 != 0 && ticks(p) > 0) return;
        ServerLevel level = p.serverLevel();
        p.connection.send(new ClientboundSetTimePacket(level.getGameTime(), NewWorldGeometry.sunny(level.getDayTime(), level.isRaining()),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)));
        if (!level.isRaining()) return;
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 0));
        p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0));
    }

    /** What someone being shown a scene drops goes back in their pack: they are taken away from it when it ends. */
    @SubscribeEvent
    public static void toss(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !showing(p)) return;
        event.setCanceled(true);
        p.getInventory().add(event.getEntity().getItem());
        p.inventoryMenu.sendAllDataToRemote();
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        for (Show show : List.copyOf(SHOWS.values())) {
            ServerPlayer p = show.player;
            if (p.getServer() != server) continue;
            if (p.hasDisconnected() || !(p instanceof FakePlayer) && p.isRemoved() && !p.isAlive()) { over(show, false); continue; }
            if (!p.isAlive()) { over(show, true); continue; }
            try {
                step(show);
            } catch (RuntimeException e) {
                HeroesEvolved.LOGGER.error("Showing {} went wrong: it is stopped", show.now, e);
                over(show, true);
            }
        }
    }

    private static void step(Show show) {
        ServerPlayer p = show.player;
        if (show.ticks < 0) {
            show.dark++;
            if (show.dark % 20 == 0) dark(p);
            p.fallDistance = 0;
            if (show.dark < DARK || show.dark < DARK_MOST && !show.scene.ready(p)) return;
            show.ticks = 0;
            ScreenTintPayload.send(p, 0xFF000000, 14, ScreenTintPayload.Style.FLASH);
            show.scene.begin(p);
            return;
        }
        if (!show.scene.tick(p, show.ticks++)) return;
        dark(p);
        show.scene.end(p);
        advance(show);
    }

    // ------------------------------------------------------------------
    // Kept from harm, and always brought back
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && showing(p)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        Show show = SHOWS.get(event.getEntity().getUUID());
        if (show != null) over(show, false);
    }

    /** Before anything else looks at where they are: they left in the middle of one, and wake where they stood before it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.getData(ModDataAttachments.CUTSCENE_VISIT).pending()) bringHome(p);
    }

    /** Highest: whoever is being shown one goes home to their own world (docs/agents/servers.md, "The server is stopping"). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        for (Show show : List.copyOf(SHOWS.values())) if (show.player.getServer() == event.getServer()) over(show, true);
        SHOWS.clear();
    }

    /** A line for the console: who is being shown what. */
    public static String status() {
        if (SHOWS.isEmpty()) return "Nobody is being shown a cutscene.";
        List<String> out = new ArrayList<>();
        for (Show s : SHOWS.values()) out.add(s.player.getGameProfile().getName() + ": " + s.now.title
                + (s.ticks < 0 ? " (loading)" : " (" + s.ticks / 20 + " s in)"));
        return String.join("; ", out) + ".";
    }

    /** What {@code p} is being shown, or null (tests, previews). */
    public static @Nullable Cutscene now(ServerPlayer p) { Show s = SHOWS.get(p.getUUID()); return s == null ? null : s.now; }

    /** Ticks into what {@code p} is being shown, or -1 before it begins or with nothing (tests, previews). */
    public static int ticks(ServerPlayer p) { Show s = SHOWS.get(p.getUUID()); return s == null ? -1 : s.ticks; }
}
