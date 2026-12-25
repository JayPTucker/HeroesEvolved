package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * Whole buildings: a picture of one stood up somewhere else for ten minutes (Spitting Image), and one that isn't there for
 * a minute (Vacant Lot). Neither changes a block. A vacant lot is told to strangers' screens as ordinary air and grass, so
 * nothing they could read says a building is there; the moment one of them comes near enough to touch it, it's back.
 * Both ask whether this player may touch what they are pointing at, so on a server only the land's owners use them there.
 */
final class Buildings {
    static final int SIDE = 16, MOST = 4096, PICTURED = 6000, STANDS = 12_000, VACANT = 1200;
    private static final double SEEN = 96, NEAR = 1.4;

    /** A picture taken: what was there, from its lowest corner. */
    private record Taken(List<BlockPos> places, List<BlockState> states, BlockPos size, long at) {}
    private static final Map<UUID, Taken> TAKEN = new HashMap<>();
    private static final List<Lot> LOTS = new ArrayList<>();

    private Buildings() {}

    // ---- What a building is

    private static boolean built(ServerLevel level, BlockPos at) {
        if (!level.isLoaded(at)) return false;
        BlockState s = level.getBlockState(at);
        if (s.isAir() || !s.getFluidState().isEmpty() && s.canBeReplaced()) return false;
        if (PlayerBuilt.is(level, at)) return true;
        return !s.canBeReplaced() && !s.is(BlockTags.DIRT) && !s.is(BlockTags.SAND) && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.BASE_STONE_OVERWORLD) && !s.is(BlockTags.BASE_STONE_NETHER) && !s.is(BlockTags.ICE)
                && !s.is(BlockTags.SNOW) && !s.is(Blocks.GRAVEL) && !s.is(Blocks.CLAY) && !s.is(Blocks.BEDROCK) && !s.is(Blocks.DIRT_PATH) && !s.is(Blocks.FARMLAND) && !s.is(BlockTags.FLOWERS) && !s.is(BlockTags.TERRACOTTA) && !s.is(BlockTags.CROPS);
    }
    /** Everything built that hangs together with {@code from}, sixteen blocks a side at most. Empty if it is bigger than that. */
    private static List<BlockPos> whole(ServerLevel level, BlockPos from) {
        if (!built(level, from)) return List.of();
        Set<BlockPos> all = new LinkedHashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(from.immutable()); all.add(from.immutable());
        int x0 = from.getX(), x1 = x0, y0 = from.getY(), y1 = y0, z0 = from.getZ(), z1 = z0;
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                // Faces and edges: a stair on a roof only touches the next by its edge.
                if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 0 || Math.abs(x) + Math.abs(y) + Math.abs(z) == 3) continue;
                BlockPos to = at.offset(x, y, z);
                if (all.contains(to) || !built(level, to)) continue;
                x0 = Math.min(x0, to.getX()); x1 = Math.max(x1, to.getX()); y0 = Math.min(y0, to.getY()); y1 = Math.max(y1, to.getY()); z0 = Math.min(z0, to.getZ()); z1 = Math.max(z1, to.getZ());
                if (x1 - x0 >= SIDE || y1 - y0 >= SIDE || z1 - z0 >= SIDE || all.size() >= MOST) return List.of();
                all.add(to); next.add(to);
            }
        }
        return List.copyOf(all);
    }
    /** The building looked at, if it is one and theirs to touch; says why not. */
    private static List<BlockPos> looked(ServerPlayer p, double range) {
        BlockHitResult hit = MirageService.looked(p, range);
        if (hit == null || !built(p.serverLevel(), hit.getBlockPos())) { say(p, "mirage.heroesevolved.no_building"); return List.of(); }
        if (!WorldMutationPolicy.mayAffect(p, p.serverLevel(), hit.getBlockPos()) || !WorldMutationPolicy.mayUse(p, p.serverLevel(), hit.getBlockPos())) { say(p, "mirage.heroesevolved.not_yours"); return List.of(); }
        List<BlockPos> all = whole(p.serverLevel(), hit.getBlockPos());
        if (all.size() < 4) say(p, all.isEmpty() ? "mirage.heroesevolved.too_big" : "mirage.heroesevolved.no_building");
        return all.size() < 4 ? List.of() : all;
    }

    // ---- Spitting Image

    /** The picture they are carrying, if they still have one. */
    static boolean carrying(ServerPlayer p) { Taken t = TAKEN.get(p.getUUID()); return t != null && p.level().getGameTime() - t.at < PICTURED && p.level().getGameTime() >= t.at; }

    /** Free: with nothing in hand (or sneaking), the key only takes the picture. */
    static boolean take(ServerPlayer p) {
        if (Shimmers.SHIMMERS.spent(p) || carrying(p) && !p.isShiftKeyDown()) return false;
        // Sneaking at one of these already standing folds it up again.
        if (p.isShiftKeyDown()) for (Lie l : Lies.of(p)) if (l.shape == Shape.IMAGE && l.heart().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) > .8) { l.end(LiePayload.TAKEN); pose(p, ArmPose.MIRAGE_TAKE, 12); return true; }
        List<BlockPos> all = looked(p, 24);
        if (all.isEmpty()) return true;
        BlockPos low = low(all);
        List<BlockPos> places = new ArrayList<>(); List<BlockState> states = new ArrayList<>();
        BlockPos.MutableBlockPos size = new BlockPos.MutableBlockPos();
        for (BlockPos at : all) {
            BlockState s = p.level().getBlockState(at);
            BlockPos off = at.subtract(low);
            size.set(Math.max(size.getX(), off.getX()), Math.max(size.getY(), off.getY()), Math.max(size.getZ(), off.getZ()));
            // Nothing that could be opened, read or slept in.
            if (s.hasBlockEntity()) continue;
            places.add(off); states.add(s);
        }
        TAKEN.put(p.getUUID(), new Taken(places, states, size.immutable(), p.level().getGameTime()));
        pose(p, ArmPose.MIRAGE_PAINT, 16);
        show(p, Piece.MIR_PICTURE, Vec3.atLowerCornerOf(low), Vec3.atLowerCornerOf(low.offset(size).offset(1, 1, 1)), 1, p);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1, 1.2F);
        say(p, "mirage.heroesevolved.picture_taken");
        return true;
    }
    private static BlockPos low(List<BlockPos> all) {
        int x = Integer.MAX_VALUE, y = x, z = x;
        for (BlockPos at : all) { x = Math.min(x, at.getX()); y = Math.min(y, at.getY()); z = Math.min(z, at.getZ()); }
        return new BlockPos(x, y, z);
    }

    static boolean canUse(ServerPlayer p, boolean vacant) {
        if (!vacant && !carrying(p)) { say(p, "mirage.heroesevolved.no_picture"); return false; }
        if (!vacant && MirageService.looked(p, 48) == null) { say(p, "mirage.heroesevolved.no_ground"); return false; }
        return true;
    }

    /** Stands the picture they carry up where they look, its near side towards them. */
    static boolean image(ServerPlayer p) {
        Taken t = TAKEN.get(p.getUUID());
        BlockHitResult hit = MirageService.looked(p, 48);
        if (t == null || hit == null) return false;
        ServerLevel level = p.serverLevel();
        BlockPos on = Picture.footing(level, hit.getBlockPos().relative(hit.getDirection()));
        if (!WorldMutationPolicy.mayAffect(p, level, on) || !WorldMutationPolicy.mayUse(p, level, on.below())) { say(p, "mirage.heroesevolved.not_yours"); return false; }
        Vec3 way = Vec3.atCenterOf(on).subtract(p.position()).multiply(1, 0, 1).normalize();
        BlockPos corner = on.offset((int) Math.round(-t.size.getX() * .5 + way.x * t.size.getX() * .5), 0, (int) Math.round(-t.size.getZ() * .5 + way.z * t.size.getZ() * .5));
        Picture w = Picture.image(level, corner, t.places, t.states, t.size);
        if (w.places.size() < 4) { say(p, "mirage.heroesevolved.not_over_that"); return false; }
        for (Lie l : Lies.of(p)) if (l.shape == Shape.IMAGE && Lies.of(p).stream().filter(o -> o.shape == Shape.IMAGE).count() >= 4) { l.end(LiePayload.FADED); break; }
        Lie l = new Lie(p, Shape.IMAGE, Vec3.atBottomCenterOf(corner.offset(t.size.getX() / 2, 0, t.size.getZ() / 2)), 0);
        l.picture = w; l.life = STANDS;
        Lies.tellFree(p, l);
        TAKEN.remove(p.getUUID());
        pose(p, ArmPose.MIRAGE_HOUSE, 18);
        sound(p, l.at, SoundEvents.WOOD_PLACE, 1.4F, .6F);
        return true;
    }

    // ---- Vacant Lot

    /** A building that isn't there, to anyone who isn't on its owner's side. */
    private static final class Lot {
        final ServerPlayer p; final ServerLevel level; final Map<BlockPos, BlockState> shown = new HashMap<>(); final AABB box; final long until;
        final Set<ServerPlayer> told = new HashSet<>();
        Lot(ServerPlayer p, List<BlockPos> all) {
            this.p = p; level = p.serverLevel(); until = level.getGameTime() + VACANT;
            AABB b = new AABB(all.getFirst());
            Set<BlockPos> set = new HashSet<>(all);
            for (BlockPos at : all) {
                b = b.minmax(new AABB(at));
                // Grass where its floor was laid in the ground; nothing above that.
                boolean floor = !set.contains(at.below()) && level.getBlockState(at.below()).isSolidRender(level, at.below()) && ground(at, set);
                shown.put(at, floor ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            box = b;
        }
        /** Laid level with the ground outside. */
        private boolean ground(BlockPos at, Set<BlockPos> set) {
            for (int d = 1; d <= SIDE; d++) for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos out = at.relative(side, d);
                if (set.contains(out)) continue;
                return level.getBlockState(out).isSolidRender(level, out);
            }
            return false;
        }
        boolean stranger(LivingEntity t) { return t != p && !Allies.allied(p, t); }
        void send(ServerPlayer v, boolean real) {
            if (v.connection == null) return;
            Map<SectionPos, List<BlockPos>> by = new HashMap<>();
            for (BlockPos at : shown.keySet()) by.computeIfAbsent(SectionPos.of(at), k -> new ArrayList<>()).add(at);
            for (var e : by.entrySet()) {
                LevelChunkSection section = new LevelChunkSection(level.registryAccess().registryOrThrow(Registries.BIOME));
                ShortSet cells = new ShortOpenHashSet();
                for (BlockPos at : e.getValue()) {
                    section.setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, real ? level.getBlockState(at) : shown.get(at), false);
                    cells.add(SectionPos.sectionRelativePos(at));
                }
                v.connection.send(new ClientboundSectionBlocksUpdatePacket(e.getKey(), cells, section));
            }
            // What was written or kept inside them comes back with them.
            if (real) for (BlockPos at : shown.keySet()) { BlockEntity kept = level.getBlockEntity(at); if (kept != null && kept.getUpdatePacket() != null) v.connection.send(kept.getUpdatePacket()); }
        }
        boolean tick() {
            long now = level.getGameTime();
            if (now >= until || p.isRemoved() || p.serverLevel() != level && p.hasDisconnected()) return false;
            if (now % 5 == 0) for (ServerPlayer v : level.players()) if (stranger(v) && !v.isSpectator() && v.getBoundingBox().intersects(box.inflate(NEAR))) return false;
            if (now % 10 == 0) for (ServerPlayer v : level.players()) {
                double far = Math.sqrt(box.distanceToSqr(v.position()));
                if (stranger(v) && far < SEEN && told.add(v)) send(v, false);
                else if (far > SEEN + 24) told.remove(v);
                else if (told.contains(v) && !stranger(v)) { told.remove(v); send(v, true); }
            }
            // Whatever is built or broken in it meanwhile, their screens would be told of.
            if (now % 100 == 0) for (ServerPlayer v : told) if (v.level() == level) send(v, false);
            return true;
        }
        void over() { for (ServerPlayer v : told) if (v.level() == level) send(v, true); told.clear(); }
    }

    static boolean vacate(ServerPlayer p) {
        List<BlockPos> all = looked(p, 6);
        if (all.isEmpty()) return false;
        for (Lot l : LOTS) if (l.shown.containsKey(all.getFirst())) { say(p, "mirage.heroesevolved.vacant_already"); return false; }
        for (Lot l : List.copyOf(LOTS)) if (l.p == p) { l.over(); LOTS.remove(l); }
        Lot lot = new Lot(p, all);
        LOTS.add(lot);
        pose(p, ArmPose.MIRAGE_TAKE, 20);
        show(p, Piece.MIR_VACANT, new Vec3(lot.box.minX, lot.box.minY, lot.box.minZ), new Vec3(lot.box.maxX, lot.box.maxY, lot.box.maxZ), 1, p);
        sound(p, lot.box.getCenter(), SoundEvents.BREEZE_SLIDE, 1.2F, .6F);
        say(p, "mirage.heroesevolved.vacant");
        return true;
    }
    /** Whether {@code t} is in a building that isn't there, as far as {@code by} knows. */
    static boolean vacant(LivingEntity t, LivingEntity by) {
        for (Lot l : LOTS) if (l.level == t.level() && l.stranger(by) && !l.stranger(t) && l.box.inflate(.5).contains(t.position())) return true;
        return false;
    }
    static boolean any() { return !LOTS.isEmpty(); }
    static int lots() { return LOTS.size(); }

    static void tick(MinecraftServer server) { for (Lot l : List.copyOf(LOTS)) if (!l.tick()) { LOTS.remove(l); l.over(); show(l.p, Piece.MIR_VACANT, new Vec3(l.box.minX, l.box.minY, l.box.minZ), new Vec3(l.box.maxX, l.box.maxY, l.box.maxZ), 1, null, 1); } }
    static void forget(ServerPlayer p) { TAKEN.remove(p.getUUID()); for (Lot l : List.copyOf(LOTS)) { l.told.remove(p); if (l.p == p) { LOTS.remove(l); l.over(); } } }
    static void reveal() { for (Lot l : List.copyOf(LOTS)) l.over(); LOTS.clear(); }
    static void clear() { TAKEN.clear(); LOTS.clear(); }
}
