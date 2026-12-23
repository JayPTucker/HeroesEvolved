package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Peter and Claire staying with whoever they follow, through any change of world, and never lost on the way
 * (docs/time-travel-plan.md, "Peter and Claire as companions").
 * <ul>
 *     <li><b>Follow me is a promise.</b> It holds until someone gives them another order (or Peter is beaten and goes home
 *     to mend). Whatever comes between them and their leader, a follower ends up beside them again: from any distance,
 *     from an unloaded chunk, after a fall into the void, after the leader died, logged out or left a story place.</li>
 *     <li><b>They cross with you.</b> Any change of world (a Nether or End portal, the End's way out after its credits,
 *     the Wither's breach, a command, another mod's world) moves a follower to its leader's side at the end of the same
 *     server tick, before its chunk can unload ({@link #crossed}). One that couldn't go then (down, nowhere to stand
 *     beside them) asks again every second ({@link #rejoin}).</li>
 *     <li><b>Where they can't be with you they wait at home</b> ({@link #apart}): while you are offline, dead,
 *     spectating, or in a place they never enter ({@link #mayFollow}). Still following: they come as soon as they can.</li>
 *     <li><b>They can't be lost.</b> A follower's place is saved when its chunk unloads ({@link #left}: an unload is not
 *     a death), and the ground under one that isn't beside its leader is held loaded until it is, or is home
 *     ({@link #watch}). One that still isn't found after {@link #HOLD_TICKS}, or that another mod kept out of the world
 *     it was crossing to, is put back at home and goes on from there.</li>
 * </ul>
 * Leaders are kept as players ({@link #led}), not UUIDs alone: a game test's or another mod's fake player is never in
 * the player list.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CompanionTravel {
    /** This mod's story places they never follow into: the past of the way back, the Asylum, Sylar's places, the retired episodes. */
    public static final Set<String> STAYS_OUT = Set.of("asylum", "level_five", "night_three", "the_collection", "time_fracture", "unwritten_annex");
    /** Held loaded this long without the follower showing up: it is lost, and back at home as after a death. */
    public static final int HOLD_TICKS = 200;
    /** How often the followers that aren't beside their leader are looked for. */
    static final int WATCH_EVERY = 20;
    /** How often one in another world than its leader asks to cross to them. */
    static final int REJOIN_EVERY = 20;
    /** A crossing follower may step out this far below a leader who is off the ground. */
    static final int DROP = 4;

    private record Crossing(CompanionEntity companion, ServerPlayer leader) {}
    private static final List<Crossing> PENDING = new ArrayList<>();
    private static final Map<CompanionEntity.Role, ServerPlayer> LEADERS = new EnumMap<>(CompanionEntity.Role.class);
    private static final Map<CompanionEntity.Role, Integer> HELD = new EnumMap<>(CompanionEntity.Role.class);
    /** Who has been told, since the server started, that a follower waits at home for them ({@link #stays}). */
    private static final Set<String> TOLD = new HashSet<>();

    private CompanionTravel() {}

    /** Whether they follow their leader into {@code world}: anywhere but this mod's story places ({@link #STAYS_OUT}). */
    public static boolean mayFollowInto(ResourceKey<Level> world) {
        return !(world.location().getNamespace().equals(HeroesEvolved.MOD_ID) && STAYS_OUT.contains(world.location().getPath()));
    }

    /**
     * Whether they follow from {@code from} into {@code to}: never into a story place, and never through the black hole
     * between the old world and the new one. Nobody goes back through that, and what becomes of the two of them on the
     * other side is its own story (docs/2.0-plan.md): the hole takes them itself, in Sylar's last scene (or {@link #goAfter}).
     */
    public static boolean mayFollow(ResourceKey<Level> from, ResourceKey<Level> to) {
        return from.equals(to) || mayFollowInto(to) && NewWorld.is(from) == NewWorld.is(to);
    }

    /**
     * What keeps a follower in {@code from} from {@code leader} now, in the console's words; null if nothing does, and
     * they go to them wherever they are.
     */
    static @Nullable String apart(ResourceKey<Level> from, @Nullable ServerPlayer leader) {
        if (leader == null || leader.hasDisconnected()) return "offline";
        // (Watching the End's credits, a player is in no world until they are over.)
        if (!leader.isAlive()) return leader.isDeadOrDying() ? "dead" : "between worlds";
        if (leader.isSpectator()) return "spectating";
        if (com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(leader)) return "watching a cutscene";
        ResourceKey<Level> to = leader.level().dimension();
        if (to.equals(from)) return null;
        // The portal has them, or the Dragon is speaking: a companion comes once they are on their own feet (endportal/Plunge).
        if (com.jayptucker.heroesevolved.endportal.Plunge.watching(leader)) return "being dragged into the End";
        if (!mayFollow(from, to)) return "in " + to.location().getPath() + " (no companion follows there)";
        // Nobody steps out onto the stage of Sylar's death: whoever was in the End is already in it (endgame/Reckoning).
        return LastCut.watching(leader) ? "in Sylar's last scene" : null;
    }

    /** {@code c} is following {@code leader} now: kept as a player for {@link #leader}. */
    static void led(CompanionEntity c, ServerPlayer leader) { LEADERS.put(c.role(), leader); }

    // ------------------------------------------------------------------
    // Crossing
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        // (Someone being shown a cutscene from the console has gone nowhere: nobody follows them.)
        if (event.getEntity() instanceof ServerPlayer p && !com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(p)) crossed(p, event.getFrom());
    }

    /** The End's way out, the first time: the credits take the player out of the End, and they respawn at home. */
    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() && event.getEntity() instanceof ServerPlayer p) crossed(p, Level.END);
    }

    /**
     * {@code leader} has just left {@code from}: every companion following them crosses to their side at the end of this
     * tick, however far off it was, or waits at home if they went somewhere it won't follow. Returns how many will cross.
     */
    public static int crossed(ServerPlayer leader, ResourceKey<Level> from) {
        MinecraftServer server = leader.getServer();
        ResourceKey<Level> to = leader.level().dimension();
        if (server == null || to.equals(from)) return 0;
        int n = 0;
        for (Keeper k : KEEPERS) {
            if (!k.present(server) || !follows(k, server) || !leader.getUUID().equals(k.leader(server))) continue;
            CompanionEntity c = k.find(server);
            ResourceKey<Level> at = c != null ? c.level().dimension() : k.world(server);
            if (!mayFollow(at, to)) stays(k.role(), leader);
            // (Loaded nowhere: watch brings its body in, and it crosses then.)
            else if (c != null && c.level() != leader.level() && c.crossesWith(leader)) { rejoin(c, leader); n++; }
        }
        return n;
    }

    /**
     * The black hole has {@code p}: whichever of the two {@code p} saved is still in the old world goes in after them, so
     * nobody lands in the new world with Peter or Claire left behind for good. At Sylar's death it has had them both already
     * ({@code endgame/Reckoning}); a hole the update opened in a world whose End was won long before has no such scene.
     */
    public static void goAfter(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        List<CompanionEntity.Role> went = new ArrayList<>(2);
        for (Keeper k : KEEPERS) {
            if (!k.savers(server).contains(p.getUUID()) || !EndArrival.comes(server, k.role())
                    || com.jayptucker.heroesevolved.endgame.Reckoning.holds(k.role())) continue;
            CompanionEntity c = k.find(server);
            if (c != null) c.discard();
            letGo(k.role());
            k.crossed(server);
            went.add(k.role());
            HeroesEvolved.LOGGER.info("{} goes into the black hole after {}", k.role(), p.getGameProfile().getName());
        }
        if (!went.isEmpty()) p.sendSystemMessage(Component.translatable("endgame.heroesevolved.hole.after." + (went.size() > 1 ? "both" : id(went.getFirst())))
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** {@code c} crosses to {@code leader} at the end of this tick. */
    static void rejoin(CompanionEntity c, ServerPlayer leader) {
        PENDING.removeIf(x -> x.companion == c);
        PENDING.add(new Crossing(c, leader));
    }

    /** Tells {@code leader}, once while the server runs, that {@code role} waits at home until they are back. */
    private static void stays(CompanionEntity.Role role, ServerPlayer leader) {
        if (TOLD.add(role + ":" + leader.getUUID()))
            leader.sendSystemMessage(Component.translatable("companion.heroesevolved." + id(role) + ".stays").withStyle(ChatFormatting.GRAY));
    }

    /** Crossings waiting for the end of this tick (tests). */
    static int pending() { return PENDING.size(); }

    /** Carries out this tick's crossings now (the server tick's end; tests). */
    public static void flush() {
        for (Crossing x : List.copyOf(PENDING)) {
            PENDING.remove(x);
            arrive(x.companion, x.leader);
        }
    }

    /**
     * {@code c} steps out beside {@code leader}, wherever they are now; null if it couldn't (they are gone again, or
     * there is nowhere to stand by them yet): still following, it asks again ({@link CompanionEntity}'s every tick).
     */
    static @Nullable CompanionEntity arrive(CompanionEntity c, ServerPlayer leader) {
        if (c.isRemoved() || !c.crossesWith(leader) || !(leader.level() instanceof ServerLevel there)
                || apart(c.level().dimension(), leader) != null) return null;
        there.getChunk(leader.getBlockX() >> 4, leader.getBlockZ() >> 4);
        c.rise();
        Vec3 at = beside(there, leader.position(), c, DROP);
        return at == null ? null : c.crossTo(there, at, leader);
    }

    /**
     * Somewhere safe to stand by {@code base}: a block and a half from it, on its level or a step up or down, with nothing
     * between; else {@code base} itself, or up to {@code drop} blocks under it. Null if there is nowhere (a leader high in
     * the air, over the void or a lake of lava). Peter looks from one side and Claire from the other, so two crossing
     * together never step out inside each other.
     */
    static @Nullable Vec3 beside(ServerLevel level, Vec3 base, Entity who, int drop) {
        int first = who instanceof CompanionEntity c ? c.role().ordinal() * 4 : 0;
        for (int up : new int[] {0, 1, -1})
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * 2 * (first + i + .5) / 8;
                Vec3 at = base.add(Math.cos(angle) * 1.6, up, Math.sin(angle) * 1.6);
                if (stands(level, at, who) && level.clip(new ClipContext(base.add(0, 1, 0), at.add(0, 1, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS) return at;
            }
        for (int down = 0; down <= drop; down++) if (stands(level, base.add(0, -down, 0), who)) return base.add(0, -down, 0);
        return null;
    }

    /** Whether {@code who} could step out at {@code at}: safe to arrive in, with ground underfoot or water to swim in. */
    private static boolean stands(ServerLevel level, Vec3 at, Entity who) {
        return SpaceTimeService.safe(who, level, at) && (level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER)
                || !level.noCollision(who, who.getBoundingBox().move(at.subtract(who.position())).move(0, -.6, 0)));
    }

    // ------------------------------------------------------------------
    // Never lost
    // ------------------------------------------------------------------

    /** Its chunk unloading under it (or the server stopping): not a death; where it was is remembered. */
    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof CompanionEntity c)) return;
        Entity.RemovalReason why = c.getRemovalReason();
        if (why == Entity.RemovalReason.UNLOADED_TO_CHUNK || why == Entity.RemovalReason.UNLOADED_WITH_PLAYER) c.remember();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!PENDING.isEmpty()) flush();
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % WATCH_EVERY == 0) watch(server);
    }

    /** What the travel code needs of one companion's world data. */
    private interface Keeper {
        CompanionEntity.Role role();
        /** Brought home, alive, and in the world (not landing, not coming back after a death). */
        boolean present(MinecraftServer server);
        @Nullable CompanionEntity find(MinecraftServer server);
        String order(MinecraftServer server);
        @Nullable UUID leader(MinecraftServer server);
        ResourceKey<Level> world(MinecraftServer server);
        @Nullable BlockPos at(MinecraftServer server);
        ResourceKey<Level> homeWorld(MinecraftServer server);
        @Nullable BlockPos home(MinecraftServer server);
        List<UUID> savers(MinecraftServer server);
        /** Not found after being held: back at home as after a death. */
        void lost(MinecraftServer server);
        /** Into the black hole, and out of this world. */
        void crossed(MinecraftServer server);
    }

    private static final List<Keeper> KEEPERS = List.of(
            new Keeper() {
                public CompanionEntity.Role role() { return CompanionEntity.Role.PETER; }
                public boolean present(MinecraftServer s) { return PeterHome.present(s); }
                public @Nullable CompanionEntity find(MinecraftServer s) { return PeterHome.find(s); }
                public String order(MinecraftServer s) { return PeterData.get(s).order(); }
                public @Nullable UUID leader(MinecraftServer s) { return PeterData.get(s).leader(); }
                public ResourceKey<Level> world(MinecraftServer s) { return PeterData.get(s).world(); }
                public @Nullable BlockPos at(MinecraftServer s) { return PeterData.get(s).at(); }
                public ResourceKey<Level> homeWorld(MinecraftServer s) { return PeterData.get(s).homeWorld(); }
                public @Nullable BlockPos home(MinecraftServer s) { return PeterData.get(s).home(); }
                public List<UUID> savers(MinecraftServer s) { return PeterData.get(s).savers(); }
                public void lost(MinecraftServer s) { PeterHome.lost(s); }
                public void crossed(MinecraftServer s) { PeterHome.crossed(s); }
            },
            new Keeper() {
                public CompanionEntity.Role role() { return CompanionEntity.Role.CLAIRE; }
                public boolean present(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireHome.present(s); }
                public @Nullable CompanionEntity find(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireHome.find(s); }
                public String order(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).order(); }
                public @Nullable UUID leader(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).leader(); }
                public ResourceKey<Level> world(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).world(); }
                public @Nullable BlockPos at(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).at(); }
                public ResourceKey<Level> homeWorld(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).homeWorld(); }
                public @Nullable BlockPos home(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).home(); }
                public List<UUID> savers(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).savers(); }
                public void lost(MinecraftServer s) { com.jayptucker.heroesevolved.story.claire.ClaireHome.lost(s); }
                public void crossed(MinecraftServer s) { com.jayptucker.heroesevolved.story.claire.ClaireHome.crossed(s); }
            });

    /** The companions loaded anywhere now. */
    static List<CompanionEntity> companions(MinecraftServer server) {
        List<CompanionEntity> out = new ArrayList<>(2);
        for (Keeper k : KEEPERS) {
            CompanionEntity c = k.find(server);
            if (c != null) out.add(c);
        }
        return out;
    }

    private static boolean follows(Keeper k, MinecraftServer server) { return CompanionEntity.Order.FOLLOW.name().equals(k.order(server)); }

    /**
     * Followers who aren't beside their leader. Loaded, the ground under them is held until they are beside them, or home.
     * Loaded nowhere, the last chunk they were seen in is held until their body is back (then they cross, or go home, by
     * themselves); after {@link #HOLD_TICKS} without it, they are put back at home. One waiting at home for a leader they
     * can't go to is left alone: their home may unload like anyone's.
     */
    public static void watch(MinecraftServer server) {
        for (Keeper k : KEEPERS) {
            if (!k.present(server) || !follows(k, server)) { letGo(k.role()); continue; }
            ServerPlayer lead = leader(server, k.role(), k.leader(server));
            CompanionEntity c = k.find(server);
            if (c != null) {
                HELD.remove(k.role());
                boolean settled = apart(c.level().dimension(), lead) != null ? c.atHome()
                        : !lead.isRemoved() && c.level() == lead.level() && c.distanceToSqr(lead) <= CompanionEntity.CATCH_UP * CompanionEntity.CATCH_UP;
                if (settled) letGo(k.role());
                else hold((ServerLevel) c.level(), c.blockPosition(), k.role());
                continue;
            }
            BlockPos at = k.at(server), home = k.home(server);
            boolean atHome = at != null && home != null && k.world(server).equals(k.homeWorld(server))
                    && at.distSqr(home) <= CompanionEntity.HOME_FOLD * CompanionEntity.HOME_FOLD;
            if (atHome && apart(k.world(server), lead) != null) { letGo(k.role()); continue; }
            ServerLevel level = server.getLevel(k.world(server));
            int held = HELD.merge(k.role(), WATCH_EVERY, Integer::sum);
            if (level == null || at == null || held > HOLD_TICKS) { lost(server, k.role()); continue; }
            hold(level, at, k.role());
        }
    }

    /**
     * Holds the ground at {@code at} loaded and ticking. A held chunk is not enough: a world with no player in it stops
     * ticking its creatures after 300 ticks, so a follower left in the Nether by a leader who stayed in the air (nowhere
     * to step out beside them) stood frozen there for good.
     */
    private static void hold(ServerLevel level, BlockPos at, CompanionEntity.Role role) {
        VillageTickets.hold(level, at, key(role), VillageTickets.SPOT);
        level.resetEmptyTime();
    }

    /** {@code role}'s body is nowhere to be found, or was kept out of the world it was crossing to: it is put back at home, still following. */
    static void lost(MinecraftServer server, CompanionEntity.Role role) {
        letGo(role);
        HeroesEvolved.LOGGER.info("{} wasn't found where it was last seen; it is back at home", role);
        for (Keeper k : KEEPERS) if (k.role() == role) k.lost(server);
    }

    private static void letGo(CompanionEntity.Role role) {
        VillageTickets.release(key(role));
        HELD.remove(role);
    }

    /**
     * Whether another body of {@code c}'s is already in some world: a crash between two saves can leave the one it crossed
     * from on disk, with the same id. The one in the world stays; the other is turned away as it loads.
     */
    public static boolean twice(CompanionEntity c) {
        for (ServerLevel level : c.getServer().getAllLevels())
            if (level.getEntity(c.getUUID()) instanceof CompanionEntity other && other != c && !other.isRemoved()) return true;
        return false;
    }

    /** What a follower whose body is loaded nowhere is doing, for the console ({@code whose}: "his" or "her"; {@code leader}: their name). */
    public static String unloaded(MinecraftServer server, CompanionEntity.Role role, String whose, String leader) {
        if (holding(role)) return "held loaded where " + (role == CompanionEntity.Role.PETER ? "he" : "she") + " was last seen, to catch up with " + leader;
        for (Keeper k : KEEPERS)
            if (k.role() == role && follows(k, server)) {
                String apart = apart(k.world(server), leader(server, role, k.leader(server)));
                if (apart != null) return "waiting at home for " + leader + ", who is " + apart + " (" + whose + " chunk is unloaded)";
            }
        return whose + " chunk is unloaded";
    }

    /** Whether {@code role}'s last chunk is being held loaded for it now (the console's status). */
    public static boolean holding(CompanionEntity.Role role) { return HELD.containsKey(role); }

    private static String id(CompanionEntity.Role role) { return role.name().toLowerCase(java.util.Locale.ROOT); }
    private static String key(CompanionEntity.Role role) { return "companion:" + id(role); }

    /**
     * {@code id} on this server: from the player list first (a player who respawned is a new body there, and the one last
     * seen is dead for good), or the player last seen leading {@code role} (a fake player).
     */
    static @Nullable ServerPlayer leader(MinecraftServer server, CompanionEntity.Role role, @Nullable UUID id) {
        if (id == null) return null;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return p;
        ServerPlayer last = LEADERS.get(role);
        return last != null && last.getUUID().equals(id) && !last.hasDisconnected()
                && !(last.isRemoved() && last.getRemovalReason() != null && last.getRemovalReason().shouldDestroy()) ? last : null;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        PENDING.clear();
        LEADERS.clear();
        HELD.clear();
        TOLD.clear();
        VillageTickets.releaseAll("companion:");
    }
}
