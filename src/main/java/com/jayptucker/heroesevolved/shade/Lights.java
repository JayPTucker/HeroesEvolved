package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.ShadeLightsPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lights a Shade has a hand over, and lights it has carried off and set down. <b>No block ever changes:</b> a covered torch
 * is still a torch, burning. What changes is what the light engine is told when it asks how bright that spot is
 * ({@code mixin/CoveredLightMixin}), here and on every client, which hears it before it works its own light out again.
 *
 * <p>Kept in the level's saved data with the tick each opens again, so one covered when the server stopped opens once its
 * chunk is there to be lit. The light engine asks from its own thread: the maps it reads are concurrent.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Lights {
    /** The dimmest thing worth a hand over it. */
    private static final int LEAST = 5;

    /** One spot whose light isn't its block's own: {@code now} 0 for covered, else how bright a light set down there is. */
    public record Held(BlockPos pos, int now, long since, long until, UUID owner, int body) {}

    private static final Map<ResourceKey<Level>, Map<Long, Held>> SERVER = new ConcurrentHashMap<>();
    private static final Map<Long, Held> CLIENT = new ConcurrentHashMap<>();
    /** False costs the light engine one field read. */
    private static volatile boolean any;

    private Lights() {}

    // ---- What the light engine is told

    public static int emission(BlockGetter level, BlockPos pos, int own) {
        if (!any) return own;
        Level at = level instanceof Level l ? l : level instanceof LevelChunk c ? c.getLevel() : null;
        // The piece of the world a chunk's mesh is built from is neither, and only a client has one.
        boolean mesh = at == null && level instanceof BlockAndTintGetter && !(level instanceof LevelReader);
        if (at == null && !mesh) return own;
        Map<Long, Held> held = mesh || at.isClientSide ? CLIENT : SERVER.get(at.dimension());
        Held light = held == null || held.isEmpty() ? null : held.get(pos.asLong());
        return light == null ? own : light.now == 0 ? 0 : Math.max(own, light.now);
    }

    /** This client knows of none. */
    public static boolean none() { return CLIENT.isEmpty(); }

    /** Every one this side knows in {@code level}. */
    public static List<Held> all(Level level) {
        Map<Long, Held> held = level.isClientSide ? CLIENT : SERVER.get(level.dimension());
        return held == null || held.isEmpty() ? List.of() : List.copyOf(held.values());
    }

    public static @Nullable Held at(Level level, BlockPos pos) {
        Map<Long, Held> held = level.isClientSide ? CLIENT : SERVER.get(level.dimension());
        return held == null ? null : held.get(pos.asLong());
    }

    public static boolean covered(Level level, BlockPos pos) { Held held = at(level, pos); return held != null && held.now == 0; }

    // ---- Covering, opening, setting down

    /** Whether a hand may close over what stands at {@code pos}: a light, not one the world or its owner needs. */
    public static boolean coverable(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.getLightEmission(level, pos) < LEAST) return false;
        return !(state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof NetherPortalBlock || state.getBlock() instanceof EndPortalBlock)
                && !state.is(Blocks.BEACON) && !state.is(Blocks.END_GATEWAY) && !state.is(Blocks.END_PORTAL) && !state.is(Blocks.CONDUIT)
                && !state.is(Blocks.RESPAWN_ANCHOR);
    }

    /** Closes a hand over the light at {@code pos} for {@code ticks}. False if it isn't one, or isn't theirs to touch. */
    public static boolean cover(ServerPlayer p, BlockPos pos, int ticks) {
        ServerLevel level = p.serverLevel();
        Held was = at(level, pos);
        if (was != null && was.now > 0) { open(level, pos); return true; }
        if (was == null && (!coverable(level, pos) || !WorldMutationPolicy.mayUse(p, level, pos))) return false;
        put(level, new Held(pos.immutable(), 0, was == null ? level.getGameTime() : was.since, level.getGameTime() + ticks, p.getUUID(), p.getId()));
        return true;
    }

    /** Sets a light down in the air at {@code pos}. */
    public static boolean set(ServerPlayer p, BlockPos pos, int bright, int ticks) {
        ServerLevel level = p.serverLevel();
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return false;
        put(level, new Held(pos.immutable(), Math.clamp(bright, 1, 15), level.getGameTime(), level.getGameTime() + ticks, p.getUUID(), p.getId()));
        return true;
    }

    /** A light somebody has hold of, wherever that is now: the light engine's told of it, and a Shade's hand isn't drawn round it. */
    public static boolean carry(ServerPlayer p, BlockPos pos, int bright, int ticks) {
        ServerLevel level = p.serverLevel();
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return false;
        put(level, new Held(pos.immutable(), Math.clamp(bright, 1, 15), level.getGameTime(), level.getGameTime() + ticks, p.getUUID(), CARRIED));
        return true;
    }
    /** Whose body a carried light is on, as far as the drawing's concerned: nobody's. */
    public static final int CARRIED = -1;

    public static void open(ServerLevel level, BlockPos pos) {
        Map<Long, Held> held = SERVER.get(level.dimension());
        Held was = held == null ? null : held.remove(pos.asLong());
        if (was == null) return;
        count();
        Store.of(level).setDirty();
        PacketDistributor.sendToPlayersInDimension(level, new ShadeLightsPayload(false, List.of(entry(level, was, 0))));
        level.getChunkSource().getLightEngine().checkBlock(pos);
        Shadows.changed(level);
    }

    /** Opens every hand {@code p} has closed, and puts out what they have set down. */
    public static void openAll(ServerPlayer p) {
        for (ServerLevel level : p.getServer().getAllLevels()) for (Held held : all(level)) if (held.owner.equals(p.getUUID())) open(level, held.pos);
    }

    private static void put(ServerLevel level, Held held) {
        SERVER.computeIfAbsent(level.dimension(), d -> new ConcurrentHashMap<>()).put(held.pos.asLong(), held);
        any = true;
        Store.of(level).setDirty();
        // The list first: a client that hears of the light before it hears why would work it out bright again.
        PacketDistributor.sendToPlayersInDimension(level, new ShadeLightsPayload(false, List.of(entry(level, held, (int) (held.until - level.getGameTime())))));
        level.getChunkSource().getLightEngine().checkBlock(held.pos);
        Shadows.changed(level);
    }

    private static void count() { any = !CLIENT.isEmpty() || SERVER.values().stream().anyMatch(m -> !m.isEmpty()); }

    private static ShadeLightsPayload.Entry entry(ServerLevel level, Held held, int ticks) {
        return new ShadeLightsPayload.Entry(held.pos, held.now, (int) (level.getGameTime() - held.since), ticks, held.body);
    }

    static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Store.of(level);
            Map<Long, Held> held = SERVER.get(level.dimension());
            if (held == null || held.isEmpty()) continue;
            long now = level.getGameTime();
            // One in a chunk that isn't loaded waits: it can only be lit again with the chunk there.
            for (Held light : List.copyOf(held.values())) if (now >= light.until && level.hasChunkAt(light.pos)) open(level, light.pos);
        }
    }

    // ---- The client's own copy

    public static void accept(Level level, ShadeLightsPayload payload) {
        List<BlockPos> changed = new ArrayList<>();
        if (payload.whole()) { for (Held held : CLIENT.values()) changed.add(held.pos); CLIENT.clear(); }
        long now = level.getGameTime();
        for (ShadeLightsPayload.Entry e : payload.lights()) {
            changed.add(e.pos());
            if (e.ticks() <= 0) CLIENT.remove(e.pos().asLong());
            else CLIENT.put(e.pos().asLong(), new Held(e.pos(), e.now(), now - e.age(), now + e.ticks(), new UUID(0, 0), e.body()));
        }
        count();
        for (BlockPos pos : changed) level.getChunkSource().getLightEngine().checkBlock(pos);
        Shadows.changed(level);
    }
    public static void forgetClient() { CLIENT.clear(); count(); }

    private static void tell(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<ShadeLightsPayload.Entry> out = new ArrayList<>();
        for (Held held : all(level)) out.add(entry(level, held, (int) Math.max(1, held.until - level.getGameTime())));
        PacketDistributor.sendToPlayer(p, new ShadeLightsPayload(true, out));
    }
    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) tell(p); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) tell(p); }
    @SubscribeEvent public static void back(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) tell(p); }

    // ---- Whose light it is

    /** Whoever puts a hand on a covered light has it back. */
    @SubscribeEvent public static void touched(PlayerInteractEvent.RightClickBlock event) { touch(event); }
    @SubscribeEvent public static void touched(PlayerInteractEvent.LeftClickBlock event) { touch(event); }
    private static void touch(PlayerInteractEvent event) {
        if (!any || !(event.getEntity() instanceof ServerPlayer p)) return;
        Held held = at(p.serverLevel(), event.getPos());
        if (held != null && held.now == 0) open(p.serverLevel(), event.getPos());
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event) {
        if (any && event.getLevel() instanceof ServerLevel level && covered(level, event.getPos())) open(level, event.getPos());
    }

    /** No monster appears in a dark a Shade has made. */
    @SubscribeEvent public static void spawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL && event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.REINFORCEMENT) return;
        if (!any && !Dusk.any()) return;
        ServerLevel level = event.getLevel().getLevel();
        if (made(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()))) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }
    /** Whether {@code pos} is dark only because a Shade made it so: it lies in a dusk, or near enough to a covered light. */
    public static boolean made(ServerLevel level, BlockPos pos) {
        if (Dusk.at(level, pos.getCenter()) != null) return true;
        for (Held held : all(level)) if (held.now == 0 && held.pos.distManhattan(pos) <= 15) return true;
        return false;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SERVER.clear(); count(); }

    // ---- Kept

    static final class Store extends SavedData {
        private static final String NAME = "heroesevolved_shade_lights";
        private final ResourceKey<Level> level;
        private Store(ResourceKey<Level> level) { this.level = level; }

        static Store of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(() -> new Store(level.dimension()), (tag, lookup) -> load(level, tag)), NAME);
        }
        private static Store load(ServerLevel level, CompoundTag tag) {
            Map<Long, Held> held = SERVER.computeIfAbsent(level.dimension(), d -> new ConcurrentHashMap<>());
            for (Tag each : tag.getList("lights", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) each;
                BlockPos pos = BlockPos.of(t.getLong("pos"));
                held.put(pos.asLong(), new Held(pos, t.getInt("now"), t.getLong("since"), t.getLong("until"), t.hasUUID("owner") ? t.getUUID("owner") : new UUID(0, 0), -1));
            }
            count();
            return new Store(level.dimension());
        }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag list = new ListTag();
            for (Held held : SERVER.getOrDefault(level, new HashMap<>()).values()) {
                CompoundTag t = new CompoundTag();
                t.putLong("pos", held.pos.asLong()); t.putInt("now", held.now); t.putLong("since", held.since); t.putLong("until", held.until); t.putUUID("owner", held.owner);
                list.add(t);
            }
            tag.put("lights", list);
            return tag;
        }
    }
}
