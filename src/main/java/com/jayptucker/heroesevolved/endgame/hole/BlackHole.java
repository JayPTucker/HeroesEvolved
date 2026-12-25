package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.Understudy;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.HeldPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The black hole Sylar opens as he dies (2.0 part one; docs/the-living-seal.md, "His death"; docs/2.0-plan.md). It hangs
 * over the End's island and stays open. His death draws everyone in the End into it; anyone who comes near later is
 * pulled in the same way. Whoever reaches its heart is <b>held</b> for as long as their films take: their body kept safe at
 * the hole's heart (a spectator: no damage, no hunger, not seen) while their client shows the island eaten and the
 * eruption, the saved data recording who, when and from where ({@link HoleData}). Then it lets them go into the new world
 * ({@code newworld/Crossing}): their power torn out, falling out of its sky. Someone held when they left crosses at their
 * next login. The admin console can still let anyone go back to the old world instead, intact.
 * <p>
 * A world that already won its End before part one gets the hole on its first start with it, over the island's heart,
 * with a short scene for the first to see it; a flare countdown already running there is cleared (the flare belongs to
 * the new world now: flare/SolarFlare waits for 2.0).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BlackHole {
    private BlackHole() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether the hole hangs over the End now. */
    public static boolean open(MinecraftServer server) { return HoleData.get(server).open(); }

    /** Whether {@code p} is held by it (until their films end and they cross, or an admin lets them go). */
    public static boolean held(ServerPlayer p) { return p.getServer() != null && HoleData.get(p.getServer()).holds(p.getUUID()); }

    /** Where it hangs, or null with none. */
    public static @Nullable Vec3 at(MinecraftServer server) { HoleData d = HoleData.get(server); return d.open() ? d.at() : null; }

    // ------------------------------------------------------------------
    // Opening it
    // ------------------------------------------------------------------

    /**
     * Sylar is dying (endgame/EndBattle's victory): the hole tears open at {@code at} in the End, and draws in
     * {@code drawn} (everyone in the End now, but players in creative or spectator mode).
     */
    public static void open(ServerLevel end, Vec3 at, Collection<ServerPlayer> drawn) {
        HoleData data = HoleData.get(end.getServer());
        long now = end.getServer().overworld().getGameTime();
        data.openAt(at, now, false);
        Set<UUID> ids = new LinkedHashSet<>();
        for (ServerPlayer p : drawn) if (drawable(p)) { ids.add(p.getUUID()); PLAYERS.put(p.getUUID(), p); com.jayptucker.heroesevolved.builds.BuildSky.ahead(p); }
        data.draw(ids, now);
        // Everyone who watched his death's film fights its inrush instead of being drawn round its ring.
        // With Peter or Claire there, it has them first (endgame/Reckoning).
        Inrush.begin(com.jayptucker.heroesevolved.endgame.LastCut.scene().stream().filter(p -> ids.contains(p.getUUID()) || p instanceof Understudy).toList(), end.random,
                com.jayptucker.heroesevolved.endgame.LastCut.cues());
        show(end, data, now);
        end.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 6, .4F);
        end.playSound(null, at.x, at.y, at.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 6, .5F);
        CameraShakePayload.sendAround(end, at, 220, .5F, 50);
        HeroesEvolved.LOGGER.info("The black hole opens at {} and draws {} players", at, ids.size());
    }

    /** Whether it is pulling anybody in who isn't held yet (they are taken wherever they go, until it is reset). */
    public static boolean pulling(MinecraftServer server) { return !HoleData.get(server).drawn().isEmpty(); }

    /** Who a hole may take: a living player in survival or adventure. */
    static boolean drawable(ServerPlayer p) { return !(p instanceof Understudy) && p.isAlive() && !p.isSpectator() && !p.isCreative() && !HoleData.get(p.getServer()).holds(p.getUUID()); }

    // ------------------------------------------------------------------
    // Taking and holding
    // ------------------------------------------------------------------

    /**
     * The drawn and the held as the players they are now, kept as the object even when the player list doesn't hold them
     * (game-test and other mods' fake players); forgotten as a real player logs out.
     */
    private static final Map<UUID, ServerPlayer> PLAYERS = new java.util.HashMap<>();

    /**
     * {@code p} reaches the heart (or the console sends them in): they are held. {@code how}: "sylar" for his death,
     * "walked" for later, "late" for one who opened the End and was away, "admin" for the console. {@code film}: whether their client shows them adrift in space first.
     */
    public static void take(ServerPlayer p, String how, boolean film) {
        MinecraftServer server = p.getServer();
        HoleData data = HoleData.get(server);
        if (data.holds(p.getUUID())) return;
        if (p instanceof Understudy) {
            // Nobody to hold: they are only seen going in.
            if (p.level() instanceof ServerLevel level) gone(level, data.open() ? data.at() : p.position(), p.position());
            com.jayptucker.heroesevolved.endgame.LastCut.leave(p.getUUID());
            return;
        }
        if ("admin".equals(how) || "late".equals(how)) com.jayptucker.heroesevolved.endgame.BladeWounds.sent(p);
        EndData.Home home = EndData.get(server).home(p.getUUID());
        Vec3 core = data.open() ? data.at() : p.position();
        ServerLevel end = server.getLevel(Level.END);
        data.hold(p.getUUID(), new HoleData.Held(p.getGameProfile().getName(), server.overworld().getGameTime(), System.currentTimeMillis(),
                p.level().dimension(), p.position(), home == null ? null : home.dimension(), home == null ? null : home.at(),
                p.gameMode.getGameModeForPlayer(), how));
        PLAYERS.put(p.getUUID(), p);
        CAUGHT.remove(p.getUUID());
        TORN.remove(p.getUUID());
        com.jayptucker.heroesevolved.endgame.LastCut.leave(p.getUUID());
        if (data.open() && !"admin".equals(how)) com.jayptucker.heroesevolved.story.companion.CompanionTravel.goAfter(p);
        // Safe meanwhile: a spectator at the heart (no damage, no hunger, not seen), held there every tick.
        p.stopRiding();
        p.ejectPassengers();
        p.setGameMode(GameType.SPECTATOR);
        if (end != null && data.open()) EndBattle.place(p, end, core, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        if (p.level() instanceof ServerLevel level) gone(level, core, p.position());
        boolean drifts = film && com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE);
        PacketDistributor.sendToPlayer(p, new HeldPayload(true, drifts ? 0 : -1));
        // Everyone's builds are out there with them.
        if (drifts) com.jayptucker.heroesevolved.builds.BuildSky.send(p);
        HeroesEvolved.LOGGER.info("{} is held by the black hole ({})", p.getGameProfile().getName(), how);
    }

    /** What everyone sees and hears as it has somebody. */
    private static void gone(ServerLevel level, Vec3 core, Vec3 from) {
        SetPiecePayload.sendSeeded(level, Piece.END_HOLE_TAKE, core, from, 1, null, 0, 0);
        level.playSound(null, core.x, core.y, core.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 3, .4F);
    }

    /**
     * The console lets {@code id} go: back to where they came into the End from (or their spawn), in the game mode they
     * had, with everything they had. Offline: the next time they log in. False if they weren't held.
     */
    public static boolean release(MinecraftServer server, UUID id) {
        HoleData data = HoleData.get(server);
        if (!data.holds(id)) return false;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null && PLAYERS.get(id) instanceof ServerPlayer kept && !kept.hasDisconnected()) p = kept;
        if (p == null) { data.releaseLater(id); return true; }
        letGo(p);
        return true;
    }

    /** The console lets everyone go; the number let go now or at their next login. */
    public static int releaseAll(MinecraftServer server) {
        int n = 0;
        for (UUID id : List.copyOf(HoleData.get(server).held().keySet())) if (release(server, id)) n++;
        return n;
    }

    private static void letGo(ServerPlayer p) {
        com.jayptucker.heroesevolved.newworld.LandingAhead.done(p.getUUID());
        HoleData data = HoleData.get(p.getServer());
        HoleData.Held was = data.release(p.getUUID());
        if (was == null) return;
        com.jayptucker.heroesevolved.endportal.PortalPact.get(p.getServer()).forget(p.getUUID());
        PLAYERS.remove(p.getUUID());
        READY.remove(p.getUUID());
        p.setGameMode(was.mode() == GameType.SPECTATOR ? GameType.SURVIVAL : was.mode());
        EndData end = EndData.get(p.getServer());
        if (was.homeIn() != null && was.home() != null && end.home(p.getUUID()) == null)
            end.home(p.getUUID(), new EndData.Home(was.homeIn(), was.home(), p.getYRot(), 0));
        EndBattle.returnHome(p);
        com.jayptucker.heroesevolved.endgame.BladeWounds.over(p);
        PacketDistributor.sendToPlayer(p, new HeldPayload(false, -1));
        p.sendSystemMessage(Component.translatable("endgame.heroesevolved.hole.released").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        HeroesEvolved.LOGGER.info("{} is let go by the black hole", p.getGameProfile().getName());
    }

    /**
     * The console's reset: everyone held let go, and no hole (a world that won its End keeps it closed until opened
     * again). What it ate of the End stays gone.
     */
    public static void reset(MinecraftServer server) {
        releaseAll(server);
        PLAYERS.clear();
        CAUGHT.clear();
        READY.clear();
        Inrush.forget();
        com.jayptucker.heroesevolved.endgame.LastCut.forget();
        // Peter and Claire too: out of their scene, or back out of the hole, and home.
        com.jayptucker.heroesevolved.endgame.Reckoning.abort();
        com.jayptucker.heroesevolved.story.companion.PeterHome.comeBack(server);
        com.jayptucker.heroesevolved.story.claire.ClaireHome.comeBack(server);
        HoleEater.reset(server);
        HoleData.get(server).close();
    }

    /** The console's Open: a hole over the island's heart now, as an old world gets (for testing). */
    public static String openHere(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return "There is no End.";
        Vec3 at = HoleGeometry.oldSpot(EndData.get(server).floor);
        HoleData.get(server).openAt(at, server.overworld().getGameTime(), false);
        show(end, HoleData.get(server), server.overworld().getGameTime());
        return String.format(java.util.Locale.ROOT, "The black hole is open over the island at %.0f %.0f %.0f.", at.x, at.y, at.z);
    }

    /** The console's Take: {@code p} held now, film and all, wherever they are (no hole needed). */
    public static String takeNow(ServerPlayer p) {
        if (held(p)) return p.getGameProfile().getName() + " is already held.";
        if (com.jayptucker.heroesevolved.newworld.NewWorld.crossed(p))
            return p.getGameProfile().getName() + " has already crossed into the new world (undo that first to take them again).";
        take(p, "admin", true);
        return p.getGameProfile().getName() + " is held: the film, then the fall into the new world (or release them from the console first).";
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        long now = server.overworld().getGameTime();
        // The held, kept safe where they are held.
        if (!data.held().isEmpty()) for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) if (data.holds(p.getUUID())) keep(p, data);
        for (ServerPlayer p : List.copyOf(PLAYERS.values()))
            if (data.holds(p.getUUID()) && !p.hasDisconnected() && !server.getPlayerList().getPlayers().contains(p)) keep(p, data);
        // And when their films are over, into the new world.
        if (!data.held().isEmpty()) crossReady(server, data, now);
        if (!LATE.isEmpty()) late(server, now);
        if (!data.open()) return;
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return;
        if (now % HoleGeometry.SHOW_EVERY == 0) show(end, data, now);
        // An old world's hole tears open (its short scene) for the first to come into the End.
        if (data.old() && !data.seen()) for (ServerPlayer p : end.players()) if (!p.isSpectator()) { oldScene(end, data, now); break; }
        // It eats the End (HoleEater), once it has begun to.
        HoleEater.tick(end, data, now);
        // Peter and Claire, if they came to the End: the first it takes.
        com.jayptucker.heroesevolved.endgame.Reckoning.pull(end, (int) (now - data.drawnAt()));
        long age = now - data.openedAt();
        if (age < HoleGeometry.OPEN_TICKS / 2) return;
        Vec3 core = data.at();
        // His death draws everyone who was in the End.
        int since = (int) (now - data.drawnAt() - HoleGeometry.DRAW_FROM);
        for (UUID id : List.copyOf(data.drawn())) {
            ServerPlayer p = drawnPlayer(server, id);
            if (p == null) continue;
            if (!p.isAlive() || p.isSpectator() || p.isCreative()) { data.undraw(id); PLAYERS.remove(id); continue; }
            if (!p.level().dimension().equals(Level.END)) {
                // Out of the End by a portal or a power while it drew them: it takes them all the same.
                take(p, "sylar", true);
                continue;
            }
            if (Inrush.in(id)) { Inrush.tick(p, end, core, (int) (now - data.drawnAt())); continue; }
            if (since < 0) continue;
            draw(p, core, since, data.drawnAt() + HoleGeometry.DRAW_FROM, now, data, "sylar");
        }
        // Whoever plays the part of one who isn't here fights it with them, and is never written down.
        if (Understudy.now() instanceof Understudy u && Inrush.in(u.getUUID())) Inrush.tick(u, end, core, (int) (now - data.drawnAt()));
        seek(server, data, server.getPlayerList().getPlayers());
        // Anyone else in the End: while it eats (or once it has eaten everything) it draws them wherever they are; otherwise
        // only those who come near.
        for (ServerPlayer p : List.copyOf(end.players())) {
            if (data.drawn().contains(p.getUUID()) || !drawable(p)) continue;
            if (data.eats()) {
                long caught = CAUGHT.computeIfAbsent(p.getUUID(), id -> now);
                draw(p, core, (int) (now - caught), caught, now, data, "walked");
                continue;
            }
            double d = p.position().add(0, p.getBbHeight() / 2, 0).distanceTo(core);
            if (d <= HoleGeometry.CORE) { take(p, "walked", true); continue; }
            double pull = HoleGeometry.pull(d);
            if (pull > 0) {
                tearPower(p, core, HoleGeometry.TORN_NEAR);
                pull(p, core, pull);
            }
        }
    }

    /** This long after they join it comes for someone it is owed (ticks): time to see where they are. */
    private static final int LATE_AFTER = 60;
    /** And this long after it tells someone who was playing elsewhere all along: they are in the middle of something. */
    static final int WARNED = 200;
    /** Someone it is coming for: when (game time, -1 while they still have to be told), and whether they are told first. */
    private static final class Late {
        final ServerPlayer player;
        long at;
        boolean warn;
        Late(ServerPlayer player, long at, boolean warn) { this.player = player; this.at = at; this.warn = warn; }
    }
    /** Those it is owed, who have just joined or were elsewhere when it took the others. */
    private static final Map<UUID, Late> LATE = new java.util.HashMap<>();

    /**
     * Whether it is owed {@code p}: one of those whose offerings opened the End (endportal/PortalPact), who wasn't there when
     * it took the others. The story waits for everyone who opened it, so it comes for them: once it has the others, or the
     * next time they join. Never for a hole that drew nobody (the console's, for testing, or an old world's).
     */
    static boolean owed(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        HoleData data = HoleData.get(server);
        return data.open() && !data.old() && data.drawnAt() >= 0 && !data.drawn().contains(p.getUUID()) && !data.holds(p.getUUID())
                && com.jayptucker.heroesevolved.endportal.PortalPact.get(server).opened(p.getUUID())
                && !com.jayptucker.heroesevolved.newworld.NewWorld.crossed(p) && com.jayptucker.heroesevolved.newworld.NewWorld.world(server) != null;
    }

    /**
     * Once it has everyone it drew (but those who left while it drew them), it turns to those of {@code online} it is owed:
     * whoever spent their last life against Sylar is in the Asylum as he dies, and others may simply be elsewhere.
     */
    static void seek(MinecraftServer server, HoleData data, Collection<ServerPlayer> online) {
        if (data.drawnAt() < 0) return;
        for (UUID id : data.drawn()) if (drawnPlayer(server, id) != null) return;
        for (ServerPlayer p : online) if (!LATE.containsKey(p.getUUID()) && owed(p)) LATE.put(p.getUUID(), new Late(p, -1, true));
    }

    private static void late(MinecraftServer server, long now) {
        for (Map.Entry<UUID, Late> e : List.copyOf(LATE.entrySet())) {
            Late late = e.getValue();
            // (A death and a respawn since make them another object.)
            ServerPlayer listed = server.getPlayerList().getPlayer(e.getKey()), p = listed == null ? late.player : listed;
            if (p.hasDisconnected() || !owed(p)) { LATE.remove(e.getKey()); continue; }
            // Never out of the Asylum: not a word until they are home, and then they are told first, however they came to be waiting.
            if (com.jayptucker.heroesevolved.asylum.Asylum.inside(p) || com.jayptucker.heroesevolved.asylum.Asylum.staying(p)) { late.at = -1; late.warn = true; continue; }
            // (Not in creative or dead, and not out of the middle of another scene: it waits.)
            if (!drawable(p) || com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p)) continue;
            if (late.at < 0) { late.at = now + WARNED; tell(p, "coming"); continue; }
            if (now < late.at) continue;
            LATE.remove(e.getKey());
            if (!late.warn) tell(p, "late");
            // Whoever they were talking to, and whatever they had open.
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p);
            p.closeContainer();
            take(p, "late", true);
        }
    }

    private static void tell(ServerPlayer p, String line) {
        p.sendSystemMessage(Component.translatable("endgame.heroesevolved.hole." + line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Held players whose clients have played their films to the end (network/CrossReadyPayload). */
    private static final Set<UUID> READY = new HashSet<>();

    /** The longest anybody waits in the hole for the land they come down on, once they should have crossed, in ticks. */
    private static final int LAND_BY = 20 * 60;

    /** {@code p}'s client has played its films out: they cross as soon as the hole has finished eating the End. */
    public static void ready(ServerPlayer p) { if (held(p)) READY.add(p.getUUID()); }

    /**
     * The held cross into the new world: whoever's films are over, once the End is eaten (or the hole eats nothing), and
     * anyone whose client never said so a while after their films should have ended ({@link HoleGeometry#CROSS_AFTER}).
     */
    private static void crossReady(MinecraftServer server, HoleData data, long now) {
        // Meanwhile the land each will come down on is made, one of them at a time.
        for (UUID id : data.held().keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && com.jayptucker.heroesevolved.newworld.LandingAhead.ready(p)) break;
        }
        boolean eaten = !data.eats() || data.eatDone() >= 0;
        if (!eaten) return;
        for (Map.Entry<UUID, HoleData.Held> e : List.copyOf(data.held().entrySet())) {
            UUID id = e.getKey();
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null && PLAYERS.get(id) instanceof ServerPlayer kept && !kept.hasDisconnected()) p = kept;
            if (p == null) continue;
            long since = Math.max(e.getValue().since(), data.eats() ? data.eatDone() : e.getValue().since());
            boolean over = READY.contains(id) || now - since >= HoleGeometry.CROSS_AFTER;
            // (Their films over before the ground they come down on is made, they wait a moment longer: made as they cross, it stops the whole server.)
            if (over && (now - since >= HoleGeometry.CROSS_AFTER + LAND_BY || com.jayptucker.heroesevolved.newworld.LandingAhead.made(p))) cross(p);
        }
    }

    /**
     * {@code p} leaves the hole for the new world ({@code newworld/Crossing}), in the game mode they had, with the End's
     * pieces coming down round them. False if this server has no new world (they stay held).
     */
    public static boolean cross(ServerPlayer p) {
        HoleData data = HoleData.get(p.getServer());
        HoleData.Held was = data.held(p.getUUID());
        if (was == null) return false;
        if (com.jayptucker.heroesevolved.newworld.NewWorld.world(p.getServer()) == null) return false;
        data.release(p.getUUID());
        PLAYERS.remove(p.getUUID());
        READY.remove(p.getUUID());
        PacketDistributor.sendToPlayer(p, new HeldPayload(false, -1));
        return com.jayptucker.heroesevolved.newworld.Crossing.cross(p, was.how(), was.mode(), true);
    }

    /** Whose power it has begun to tear out (once each, until it takes them or lets them go). */
    private static final Set<UUID> TORN = new HashSet<>();

    /**
     * It begins to tear {@code p}'s power out of them, over the {@code ticks} until it takes them (the user, December 21,
     * 2026: "their body glows their power's accent color and you see it get ripped into the black hole"). Seen by
     * everyone there (TornPowerArt, TornPowerLayer). Once a pull; nothing for someone with no power. The power itself goes
     * as they cross (newworld/Crossing), so the console's Release still gives it back.
     */
    static void tearPower(ServerPlayer p, Vec3 core, int ticks) { tearPower(p, core, ticks, null); }

    /** The same; {@code shown} is the power it is drawn as with none of their own (the console's showing). */
    static void tearPower(ServerPlayer p, Vec3 core, int ticks, @Nullable String shown) {
        if (!(p.level() instanceof ServerLevel level) || !TORN.add(p.getUUID())) return;
        String power = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower()
                .map(e -> e.getKey().getPath()).orElse(shown);
        if (power == null) return;
        int color = com.jayptucker.heroesevolved.mimicry.MimicColors.color(power) & 0xFFFFFF;
        SetPiecePayload.sendSeeded(level, Piece.END_HOLE_POWER, core, p.position(), Mth.clamp(ticks / 10F, .1F, 64), p, 0, color);
        level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.6F, .55F);
        level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4F, .5F);
    }

    /** Their power is theirs to be torn out again (a showing of it is over, or it let them go). */
    public static void whole(UUID id) { TORN.remove(id); }

    /** Whether it has begun to tear {@code id}'s power out of them. */
    static boolean torn(UUID id) { return TORN.contains(id); }

    /** Players it is drawing while it eats the End who aren't drawn by his death: when it caught each (game time). */
    private static final Map<UUID, Long> CAUGHT = new java.util.HashMap<>();

    /**
     * One tick of it drawing {@code p}, {@code since} ticks after it began to (at game time {@code from}). While it eats
     * the End they are hauled up to a spot on a ring round it and held there, turning with it, to watch everything go in;
     * a little after the last block it hauls them in. With nothing to eat (a hole the console opened, a test) it hauls
     * them in over {@link HoleGeometry#DRAW_TICKS}. Whoever reaches its heart is taken.
     */
    private static void draw(ServerPlayer p, Vec3 core, int since, long from, long now, HoleData data, String how) {
        Vec3 mid = p.position().add(0, p.getBbHeight() / 2, 0);
        if (mid.distanceTo(core) <= HoleGeometry.CORE) { take(p, how, true); return; }
        if (!data.eats()) {
            if (since >= HoleGeometry.DRAW_TICKS) { take(p, how, true); return; }
            tearPower(p, core, HoleGeometry.DRAW_TICKS - since);
            pull(p, core, HoleGeometry.draw(since));
            return;
        }
        long done = data.eatDone();
        if (done >= 0) {
            long haul = Math.max(done + HoleGeometry.TAKE_AFTER, from);
            if (now >= haul + HoleGeometry.HAUL_TICKS) { take(p, how, true); return; }
            if (now >= haul) tearPower(p, core, (int) (haul + HoleGeometry.HAUL_TICKS - now));
            if (now >= haul) { pull(p, core, HoleGeometry.draw((int) (now - haul) * HoleGeometry.DRAW_TICKS / HoleGeometry.HAUL_TICKS + HoleGeometry.DRAW_TICKS / 3)); return; }
        }
        // Up to its ring, and kept there: a spring toward the spot, firmer as the draw grows.
        float slot = (p.getUUID().hashCode() & 0xFFFF) / 65536F;
        Vec3 want = HoleGeometry.orbit(core, slot, now).subtract(mid).scale(.14);
        if (want.length() > HoleGeometry.MAX_SPEED) want = want.normalize().scale(HoleGeometry.MAX_SPEED);
        double k = Mth.clamp(HoleGeometry.draw(since) * 4, 0, 1);
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.add(want.subtract(v).scale(k)));
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    /** Whether {@code p} is being drawn in while it eats the End (nothing hurts them meanwhile). */
    public static boolean drawing(ServerPlayer p) {
        if (p.getServer() == null) return false;
        HoleData data = HoleData.get(p.getServer());
        return data.open() && data.eats() && p.level().dimension().equals(Level.END) && (data.drawn().contains(p.getUUID()) || CAUGHT.containsKey(p.getUUID()));
    }

    private static @Nullable ServerPlayer drawnPlayer(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) { PLAYERS.put(id, p); return p; }
        return PLAYERS.get(id);
    }

    /** One tick of its pull on {@code p}: toward the heart, faster each tick, never past {@link HoleGeometry#MAX_SPEED}. */
    private static void pull(ServerPlayer p, Vec3 core, double strength) {
        Vec3 to = core.subtract(p.position().add(0, p.getBbHeight() / 2, 0));
        double d = to.length();
        if (d < 1e-3) return;
        Vec3 v = p.getDeltaMovement().add(to.scale(strength / d));
        if (v.length() > HoleGeometry.MAX_SPEED) v = v.normalize().scale(HoleGeometry.MAX_SPEED);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    /** A held player, kept safe: a spectator at the heart, never hungry. */
    private static void keep(ServerPlayer p, HoleData data) {
        if (!p.isSpectator()) p.setGameMode(GameType.SPECTATOR);
        p.getFoodData().setExhaustion(0);
        p.fallDistance = 0;
        HoleData.Held h = data.held(p.getUUID());
        if (h == null) return;
        Vec3 at = data.open() ? data.at() : h.takenAt();
        ServerLevel level = p.getServer().getLevel(data.open() ? Level.END : h.takenIn());
        if (level == null) return;
        if (p.level() != level || p.position().distanceToSqr(at) > 1) EndBattle.place(p, level, at, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Its picture, again, for everyone in the End who can see it: its age since it began to tear rides in the seed. */
    private static void show(ServerLevel end, HoleData data, long now) {
        if (data.old() && !data.seen()) return;
        int age = (int) Math.min(100000, Math.max(0, now - data.openedAt()));
        SetPiecePayload payload = new SetPiecePayload(Piece.END_HOLE.ordinal(), data.at(), data.at(), 1, -1, age, 0);
        for (ServerPlayer p : end.players()) if (p.position().distanceTo(data.at()) <= HoleGeometry.SEEN_FROM) PacketDistributor.sendToPlayer(p, payload);
    }

    /** An old world's hole: it tears open over the island as the first player comes into the End after the update. */
    private static void oldScene(ServerLevel end, HoleData data, long now) {
        data.seenNow(now);
        Vec3 at = data.at();
        show(end, data, now);
        end.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.AMBIENT, 6, .35F);
        end.playSound(null, at.x, at.y, at.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 6, .45F);
        CameraShakePayload.sendAround(end, at, 220, .35F, 40);
        // And it begins to eat the End, drawing everyone there round it to watch.
        HoleEater.begin(end, now + HoleGeometry.EAT_FROM);
        // MUSIC HOOK (the user's own cue): an old world's hole tears open.
        for (ServerPlayer p : end.players())
            p.sendSystemMessage(Component.translatable("endgame.heroesevolved.hole.old").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    // ------------------------------------------------------------------
    // The update, logins, harm
    // ------------------------------------------------------------------

    /**
     * Part one's one-time update, before the world's first tick with it: a flare countdown already running is cleared,
     * and a world that won its End before part one gets the hole over the island (its scene waits for the first visitor).
     */
    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        forget();
        com.jayptucker.heroesevolved.endgame.LastCut.forget();
        com.jayptucker.heroesevolved.endgame.Reckoning.forget();
        update(event.getServer());
    }

    static void update(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        if (data.updated()) return;
        data.updated(true);
        if (com.jayptucker.heroesevolved.flare.SolarFlare.begun(server)) {
            com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
            data.flareCleared(true);
            HeroesEvolved.LOGGER.info("Part one: the running flare countdown is cleared (the flare belongs to 2.0's new world)");
        }
        if (EndData.get(server).completed && !data.open()) {
            data.openAt(HoleGeometry.oldSpot(EndData.get(server).floor), server.overworld().getGameTime(), true);
            HeroesEvolved.LOGGER.info("Part one: this world won its End before; the black hole opens over the island");
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        HoleData data = HoleData.get(p.getServer());
        if (data.releasing().contains(p.getUUID())) { letGo(p); return; }
        if (data.holds(p.getUUID())) {
            // Held when they left (or held by part one, before the new world was built): they cross now, their films
            // long over. With no new world on this server they stay held.
            PLAYERS.put(p.getUUID(), p);
            keep(p, data);
            if (!cross(p)) PacketDistributor.sendToPlayer(p, new HeldPayload(true, -1));
            return;
        }
        if (owed(p)) LATE.put(p.getUUID(), new Late(p, p.getServer().overworld().getGameTime() + LATE_AFTER, false));
        // Someone who saw the flare's countdown before the update is told once where it went.
        if (data.flareCleared() && !data.toldFlare(p.getUUID())) {
            data.tellFlare(p.getUUID());
            p.sendSystemMessage(Component.translatable("endgame.heroesevolved.hole.flare_cleared").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        PLAYERS.remove(id); CAUGHT.remove(id); READY.remove(id); TORN.remove(id); LATE.remove(id);
        com.jayptucker.heroesevolved.newworld.LandingAhead.done(id);
    }

    /**
     * Nothing hurts the held (a spectator already can't be; this covers commands and other mods), nor anyone it is
     * drawing while it eats the End.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && (held(p) || drawing(p))) event.setCanceled(true);
    }

    /** Cloned (a respawn, the End's exit): still held. */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && held(p)) keep(p, HoleData.get(p.getServer()));
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** A line for the console. */
    public static String status(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        List<String> parts = new ArrayList<>();
        parts.add(data.open() ? String.format(java.util.Locale.ROOT, "The black hole is open at %.0f %.0f %.0f%s", data.at().x, data.at().y, data.at().z,
                data.old() ? (data.seen() ? " (opened by the update)" : " (opened by the update, not seen yet)") : "") : "No black hole");
        if (data.eats()) parts.add(HoleEater.status(server).replaceAll("\\.$", ""));
        if (!data.drawn().isEmpty() || !CAUGHT.isEmpty()) parts.add(data.drawn().size() + CAUGHT.size() + " being drawn in");
        if (!LATE.isEmpty()) parts.add("coming for " + String.join(", ", LATE.values().stream().map(l -> l.player.getGameProfile().getName()).toList()) + ", who opened the End");
        parts.add(data.held().isEmpty() ? "nobody held" : data.held().size() + " held: " + String.join(", ", held(server)));
        if (!data.releasing().isEmpty()) parts.add(data.releasing().size() + " to be let go at their next login");
        if (data.flareCleared()) parts.add("a running flare was cleared by the update");
        return String.join("; ", parts) + ".";
    }

    /** Each held player, with when and how: for the console. */
    public static List<String> held(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        List<String> out = new ArrayList<>();
        long now = server.overworld().getGameTime();
        data.held().forEach((id, h) -> out.add(String.format(java.util.Locale.ROOT, "%s (%s, %s ago%s%s)", h.name(),
                switch (h.how()) { case "sylar" -> "at Sylar's death"; case "walked" -> "walked in"; case "late" -> "opened the End, and was away"; default -> "by the console"; },
                ago(now - h.since()), server.getPlayerList().getPlayer(id) == null ? ", offline" : "",
                data.releasing().contains(id) ? ", to be let go" : "")));
        return out;
    }

    private static String ago(long ticks) {
        long seconds = Math.max(0, ticks / 20);
        if (seconds < 120) return seconds + " s";
        if (seconds < 7200) return seconds / 60 + " min";
        if (seconds < 172800) return seconds / 3600 + " h";
        return seconds / 86400 + " days";
    }

    /** Everything kept only in memory, which outlives a world closed in singleplayer: forgotten as the next one starts (and in tests). */
    static void forget() { PLAYERS.clear(); CAUGHT.clear(); LATE.clear(); READY.clear(); TORN.clear(); Inrush.forget(); HoleEater.forget(); }

    /** Every held player's id (tests, the console). */
    public static Set<UUID> heldIds(MinecraftServer server) { return new HashSet<>(HoleData.get(server).held().keySet()); }

    /** For EndBattle: the entities it should treat as gone (Sylar pulled in). */
    public static void swallow(ServerLevel level, Entity e) {
        HoleData data = HoleData.get(level.getServer());
        swallow(level, e, data.open() ? data.at() : e.position());
    }

    /** As above, for a hole whose heart is at {@code core}. */
    public static void swallow(ServerLevel level, Entity e, Vec3 core) {
        SetPiecePayload.sendSeeded(level, Piece.END_HOLE_TAKE, core, e.position(), 1.4F, null, 0, 1);
        level.playSound(null, core.x, core.y, core.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, .4F);
    }
}
