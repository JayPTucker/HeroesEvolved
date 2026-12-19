package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Peter and Claire crossing worlds with whoever they follow, and never lost to an unload (docs/time-travel-plan.md,
 * "Peter and Claire as companions").
 * <ul>
 *     <li><b>They cross with you.</b> Any change of world (a Nether or End portal, the End's way out after its credits,
 *     the Wither's breach, a command, another mod's world) moves a follower that was near its leader a moment ago
 *     ({@link CompanionEntity#crossesWith}) to its leader's side, at the end of the same server tick, before its chunk
 *     can unload. Never into {@link #STAYS_OUT}: left behind there, they go home.</li>
 *     <li><b>They can't be lost.</b> A follower's place is saved when its chunk unloads ({@link #left}: an unload is not
 *     a death). While its leader is online and it is loaded nowhere, its last chunk is held loaded so it can catch up,
 *     or go home if its leader is in another world; if it still isn't found after {@link #HOLD_TICKS}, it is back at
 *     home, as after a death. A restart ends the same way once its leader logs in.</li>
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
    /** How often the unloaded followers are looked for. */
    static final int WATCH_EVERY = 20;

    private record Crossing(CompanionEntity companion, ServerPlayer leader) {}
    private static final List<Crossing> PENDING = new ArrayList<>();
    private static final Map<CompanionEntity.Role, ServerPlayer> LEADERS = new EnumMap<>(CompanionEntity.Role.class);
    private static final Map<CompanionEntity.Role, Integer> HELD = new EnumMap<>(CompanionEntity.Role.class);

    private CompanionTravel() {}

    /** Whether they follow their leader into {@code world}: anywhere but this mod's story places ({@link #STAYS_OUT}). */
    public static boolean mayFollowInto(ResourceKey<Level> world) {
        return !(world.location().getNamespace().equals(HeroesEvolved.MOD_ID) && STAYS_OUT.contains(world.location().getPath()));
    }

    /** {@code c} is following {@code leader} now: kept as a player for {@link #watch}. */
    static void led(CompanionEntity c, ServerPlayer leader) { LEADERS.put(c.role(), leader); }

    // ------------------------------------------------------------------
    // Crossing
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) crossed(p, event.getFrom());
    }

    /** The End's way out, the first time: the credits take the player out of the End, and they respawn at home. */
    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() && event.getEntity() instanceof ServerPlayer p) crossed(p, Level.END);
    }

    /**
     * {@code leader} has just left {@code from}: every companion following them there, and near them a moment ago,
     * crosses to their side at the end of this tick (or goes home, if they went somewhere it won't follow). Returns how
     * many will cross.
     */
    public static int crossed(ServerPlayer leader, ResourceKey<Level> from) {
        MinecraftServer server = leader.getServer();
        if (server == null || leader.level().dimension().equals(from)) return 0;
        int n = 0;
        for (CompanionEntity c : companions(server)) {
            if (!c.level().dimension().equals(from) || !c.crossesWith(leader)) continue;
            if (!mayFollowInto(leader.level().dimension())) { c.goHome(); continue; }
            PENDING.removeIf(x -> x.companion == c);
            PENDING.add(new Crossing(c, leader));
            n++;
        }
        return n;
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

    /** {@code c} steps out beside {@code leader}, wherever they are now; null if it couldn't. */
    static @Nullable CompanionEntity arrive(CompanionEntity c, ServerPlayer leader) {
        if (c.isRemoved() || leader.hasDisconnected() || !leader.isAlive() || !(leader.level() instanceof ServerLevel there)) return null;
        there.getChunk(leader.getBlockX() >> 4, leader.getBlockZ() >> 4);
        return c.crossTo(there, beside(there, leader.position(), c), leader);
    }

    /**
     * An open spot with ground under it a block and a half from {@code base}, or {@code base} itself. Peter looks from
     * one side and Claire from the other, so two crossing together never step out inside each other.
     */
    static Vec3 beside(ServerLevel level, Vec3 base, Entity who) {
        int first = who instanceof CompanionEntity c ? c.role().ordinal() * 4 : 0;
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * (first + i + .5) / 8;
            Vec3 at = base.add(Math.cos(angle) * 1.6, 0, Math.sin(angle) * 1.6);
            AABB box = who.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
            if (level.hasChunkAt(BlockPos.containing(at)) && level.noCollision(who, box) && !level.noCollision(who, box.move(0, -.6, 0))) return at;
        }
        return base;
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
        /** Not found after being held: back at home as after a death. */
        void lost(MinecraftServer server);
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
                public void lost(MinecraftServer s) { PeterHome.lost(s); }
            },
            new Keeper() {
                public CompanionEntity.Role role() { return CompanionEntity.Role.CLAIRE; }
                public boolean present(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireHome.present(s); }
                public @Nullable CompanionEntity find(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireHome.find(s); }
                public String order(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).order(); }
                public @Nullable UUID leader(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).leader(); }
                public ResourceKey<Level> world(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).world(); }
                public @Nullable BlockPos at(MinecraftServer s) { return com.jayptucker.heroesevolved.story.claire.ClaireData.get(s).at(); }
                public void lost(MinecraftServer s) { com.jayptucker.heroesevolved.story.claire.ClaireHome.lost(s); }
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

    /** Looks for followers loaded nowhere while their leader is on, holds their last chunk, and gives up after a while. */
    public static void watch(MinecraftServer server) {
        for (Keeper k : KEEPERS) {
            String key = key(k.role());
            if (!k.present(server) || k.find(server) != null || !CompanionEntity.Order.FOLLOW.name().equals(k.order(server))) {
                VillageTickets.release(key);
                HELD.remove(k.role());
                continue;
            }
            ServerPlayer lead = leader(server, k.role(), k.leader(server));
            if (lead == null) { VillageTickets.release(key); HELD.remove(k.role()); continue; }
            ServerLevel level = server.getLevel(k.world(server));
            BlockPos at = k.at(server);
            int held = HELD.merge(k.role(), WATCH_EVERY, Integer::sum);
            if (level == null || at == null || held > HOLD_TICKS) {
                VillageTickets.release(key);
                HELD.remove(k.role());
                HeroesEvolved.LOGGER.info("{} wasn't found where it was last seen; it is back at home", k.role());
                k.lost(server);
                continue;
            }
            VillageTickets.hold(level, at, key, VillageTickets.SPOT);
        }
    }

    /** Whether {@code role}'s last chunk is being held loaded for it now (the console's status). */
    public static boolean holding(CompanionEntity.Role role) { return HELD.containsKey(role); }

    private static String key(CompanionEntity.Role role) { return "companion:" + role.name().toLowerCase(java.util.Locale.ROOT); }

    /** {@code id} on this server: from the player list, or the player last seen leading {@code role} (a fake player). */
    private static @Nullable ServerPlayer leader(MinecraftServer server, CompanionEntity.Role role, @Nullable UUID id) {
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
        VillageTickets.releaseAll("companion:");
    }
}
