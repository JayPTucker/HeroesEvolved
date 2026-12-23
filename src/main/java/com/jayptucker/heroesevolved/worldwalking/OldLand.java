package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.OldLandPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The one place behind every seam of a Worldwalker: this same place in the world on the other side of the crossing, where
 * it really is. The two grounds don't line up (half the new land is over old sea, and they are fourteen blocks apart at the
 * median), so the nearest dry column is found once for an area, its ground set level with the bearer's feet, and that
 * offset kept for every seam there. What is sent is a {@link BreachSnapshot} round the bearer, and one more round each
 * seam too far from it, all at the one offset, so together they are one land.
 *
 * <p>Old chunks nobody ever made take seconds to generate: they are asked for with a ticket and waited for off the tick,
 * and until they come a seam shows only the evening's light.
 */
public final class OldLand {
    private static final TicketType<UUID> TICKET = TicketType.create(HeroesEvolved.MOD_ID + ":old_land", Comparator.<UUID>naturalOrder());
    /** Full chunks this far round a place are enough for a whole snapshot of it. */
    private static final int TICKET_CHUNKS = 3;
    /** A new piece is taken for a place farther than this from the middle of every one there is. */
    private static final double COVERED = 12;
    /** How far the bearer goes before the grounds are lined up again, once no seam is open. */
    private static final double AREA = 48;
    private static final int PIECES = 5, IDLE = 1200;
    private static final double VIEWERS = 112;
    /** Where to look for dry land, nearest first: tight rings by the place itself, then wide ones, as far as an ocean goes. */
    private static final int[][] SPIRAL;
    /** A footing scored worse than this is all cliffs; this many are passed over before the best of them is taken. */
    static final double POOR = 13;
    private static final int POORS = 4;
    /** How many places are looked at in a tick by their biome (cheap), and how many by the world's own shape (2 ms a column). */
    private static final int LOOKS = 48, SOUNDINGS = 2, FARTHEST = 2600;
    static {
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{0, 0});
        int ring = 0;
        for (double r = 14; r < FARTHEST; r += Math.clamp(r * .5, 14, 44), ring++) {
            int n = Math.max(8, (int) (Math.PI * 2 * r / 56));
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + ring * .4;
                out.add(new int[]{(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)});
            }
        }
        SPIRAL = out.toArray(new int[0][]);
    }

    private static final class Piece {
        final int id;
        BlockPos centre;
        BreachSnapshot snapshot;
        long used;
        final Set<UUID> seen = new HashSet<>();
        Piece(int id, BlockPos centre) { this.id = id; this.centre = centre; }
    }

    private static final class Land {
        final ServerPlayer p;
        final ServerLevel near, far;
        /** Where the two grounds were lined up, the bearer's feet there; and how far the other world's is from it. */
        BlockPos anchor, offset;
        int tried, some = -1;
        /** The way the land was from here last time, so walking on stays in one stretch of it where it can. */
        BlockPos before = BlockPos.ZERO;
        /** The column being looked at, waiting for its chunk. */
        ChunkPos waiting;
        int waited;
        /** The best ground found so far and how poor it is, and how many poor ones were passed over. */
        @Nullable BlockPos fair;
        double fairness = Double.MAX_VALUE;
        int poor;
        final Set<ChunkPos> tickets = new HashSet<>();
        final List<Piece> pieces = new ArrayList<>();
        final List<BlockPos> wanted = new ArrayList<>();
        long used, took = -1000;
        /** The bed they left, which is what is seen first while it is set ({@link #home}); the way they look at it, and whether they have. */
        @Nullable BlockPos home;
        Vec3 face = Vec3.ZERO;
        double stands;
        boolean seen;
        Land(ServerPlayer p, ServerLevel far) { this.p = p; near = p.serverLevel(); this.far = far; anchor = feet(p); }

        void hold(ChunkPos chunk) { if (tickets.add(chunk)) far.getChunkSource().addRegionTicket(TICKET, chunk, TICKET_CHUNKS, p.getUUID(), true); }
        void letGo(ChunkPos chunk) { if (tickets.remove(chunk)) far.getChunkSource().removeRegionTicket(TICKET, chunk, TICKET_CHUNKS, p.getUUID(), true); }
        void close() {
            for (ChunkPos chunk : List.copyOf(tickets)) letGo(chunk);
            for (ServerPlayer viewer : near.players()) if (pieces.stream().anyMatch(x -> x.seen.contains(viewer.getUUID()))) send(viewer, OldLandPayload.ended(p.getId()));
            pieces.clear();
        }
    }

    private static final Map<UUID, Land> LANDS = new HashMap<>();

    private OldLand() {}

    /** The dimension on the other side of the crossing from this one, or null. */
    public static @Nullable ServerLevel other(ServerLevel here) {
        ResourceKey<Level> d = here.dimension(), to = d.equals(NewWorld.WORLD) ? Level.OVERWORLD : d.equals(NewWorld.NETHER) ? Level.NETHER : d.equals(NewWorld.END) ? Level.END
                : d.equals(Level.OVERWORLD) ? NewWorld.WORLD : d.equals(Level.NETHER) ? NewWorld.NETHER : d.equals(Level.END) ? NewWorld.END : null;
        return to == null ? null : here.getServer().getLevel(to);
    }

    private static BlockPos feet(ServerPlayer p) {
        BlockPos.MutableBlockPos at = p.blockPosition().mutable();
        for (int i = 0; i < 24 && at.getY() > p.level().getMinBuildHeight(); i++) {
            BlockPos under = at.below();
            if (!p.level().getBlockState(under).getCollisionShape(p.level(), under).isEmpty()) return at.immutable();
            at.move(0, -1, 0);
        }
        return p.blockPosition();
    }

    /** The bearer is using the power here: the land is found, held and taken round them. */
    public static void use(ServerPlayer p) {
        Land land = LANDS.get(p.getUUID());
        if (land != null && (land.p != p || land.near != p.serverLevel())) { land.close(); LANDS.remove(p.getUUID()); land = null; }
        if (land == null) {
            ServerLevel far = other(p.serverLevel());
            if (far == null) return;
            LANDS.put(p.getUUID(), land = new Land(p, far));
        }
        land.used = Reserve.now(p);
        want(p, p.blockPosition());
    }

    /**
     * They are waking ({@link Waking}), and what they see first through it is the last place they slept in the world they left:
     * {@code bed}, a few steps past the seam, which {@code stands} that far ahead of them the way they {@code face}. With none on the other side of this world, or
     * nothing to be seen of it, the old land is found as ever, round there if it can be. Once that seam has shut, the
     * grounds are lined up again the ordinary way: a seam that opens in a wall is no use to anybody.
     */
    static void home(ServerPlayer p, @Nullable GlobalPos bed, Vec3 face, double stands) {
        forget(p);
        use(p);
        Land land = LANDS.get(p.getUUID());
        if (land == null) return;
        land.anchor = p.blockPosition();
        if (bed == null || !bed.dimension().equals(land.far.dimension())) return;
        land.home = bed.pos(); land.face = face; land.stands = stands;
        land.waiting = new ChunkPos(land.home);
        land.hold(land.waiting);
    }
    /** The bed is there: line this ground up with it so that it stands ahead of them in the open, seen from the seam. */
    private static void settle(Land land) {
        BlockPos bed = land.home;
        if (!BreachSnapshot.ready(land.far, Vec3.atCenterOf(bed))) {
            if (++land.waited > 300) astray(land);
            return;
        }
        Vec3 side = new Vec3(-land.face.z, 0, land.face.x);
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (double past : new double[]{2.6, 2, 3.2, 1.5}) for (double by : new double[]{0, .8, -.8, 1.6, -1.6}) {
            double ahead = land.stands + past;
            Vec3 to = land.face.scale(ahead).add(side.scale(by));
            BlockPos offset = bed.subtract(land.anchor.offset((int) Math.round(to.x), 0, (int) Math.round(to.z)));
            double hidden = Math.abs(by) * .2 + Math.abs(past - 2.6) * .1;
            // From where the seam will hang to the bed, at the height of the eye and of the pillow.
            for (double k = land.stands + .2; k < ahead; k += .5) for (double y : new double[]{.6, 1.5}) {
                BlockPos at = BlockPos.containing(Vec3.atBottomCenterOf(land.anchor).add(land.face.scale(k)).add(side.scale(by * k / ahead)).add(0, y, 0)).offset(offset);
                if (!at.equals(bed) && land.far.getBlockState(at).isSolidRender(land.far, at)) hidden++;
            }
            if (hidden < least) { least = hidden; best = offset; }
        }
        if (best == null || least >= 6) { land.before = bed.subtract(land.anchor); astray(land); return; }
        land.offset = land.before = best;
        land.waiting = null; land.waited = 0;
    }
    private static void astray(Land land) { land.home = null; land.letGo(land.waiting); land.waiting = null; land.waited = 0; }

    /** The old land is {@code far}, {@code offset} from here, with nothing looked for: a test's own ground. Its chunks have to be loaded. */
    static void lay(ServerPlayer p, ServerLevel far, BlockPos offset) {
        forget(p);
        Land land = new Land(p, far);
        land.offset = land.before = offset;
        land.used = Reserve.now(p);
        LANDS.put(p.getUUID(), land);
        want(p, p.blockPosition());
        take(land, land.used);
    }

    /** Someone will look at the old land here: have the ground round it ready. */
    static void want(ServerPlayer p, BlockPos at) {
        Land land = LANDS.get(p.getUUID());
        if (land == null) return;
        for (Piece piece : land.pieces) if (piece.centre.distSqr(at) <= COVERED * COVERED) { piece.used = Reserve.now(p); return; }
        for (BlockPos w : land.wanted) if (w.distSqr(at) <= COVERED * COVERED) return;
        land.wanted.add(at.immutable());
    }

    /** How far the old land is from this one, or null until it is known. */
    public static @Nullable BlockPos offset(ServerPlayer p) { Land land = land(p); return land == null ? null : land.offset; }
    public static @Nullable ServerLevel far(ServerPlayer p) { Land land = land(p); return land == null ? null : land.far; }
    private static @Nullable Land land(ServerPlayer p) { Land land = LANDS.get(p.getUUID()); return land != null && land.p == p && land.near == p.level() ? land : null; }

    /** The land round {@code at} as it was sent, or null while it isn't known: what the drawing and a walk in it both stand on. */
    public static @Nullable BreachSnapshot snapshot(ServerPlayer p, BlockPos at) {
        Land land = land(p);
        if (land == null || land.offset == null) return null;
        Piece best = null;
        for (Piece piece : land.pieces) if (piece.snapshot != null && (best == null || piece.centre.distSqr(at) < best.centre.distSqr(at))) best = piece;
        return best != null && best.centre.distSqr(at) < 26 * 26 ? best.snapshot : null;
    }
    /** Which block of the old land lies at {@code at}, or null if it isn't known. */
    public static @Nullable BlockState state(ServerPlayer p, BlockPos at) {
        BreachSnapshot s = snapshot(p, at);
        return s == null ? null : s.state(at.offset(offset(p)));
    }

    /** Far under this land's surface the old land is solid too: seams open, but there is no walking. */
    public static boolean deep(ServerPlayer p) { return deep(p.serverLevel(), p.position()); }
    static boolean deep(ServerLevel level, Vec3 at) {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling()
                && at.y < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z)) - 12;
    }

    /** Whether anything of the old land lies under {@code body}, a box in this world, however far down: asked of the land itself, which goes on below what was sent of it. */
    static boolean under(ServerPlayer p, AABB body) {
        Land land = land(p);
        return land != null && land.offset != null && Footing.under(land.far, body.move(land.offset)) != null;
    }

    // ---- Finding dry land

    private static BlockPos column(Land land, int i) {
        // The very place first; then round the stretch of land this bearer has been seeing.
        return i == 0 ? land.anchor : land.anchor.offset(land.before.getX() + SPIRAL[i - 1][0], 0, land.before.getZ() + SPIRAL[i - 1][1]);
    }

    /** One quick look by the biome alone: not sea, nor a river. */
    private static boolean ashore(ServerLevel far, int x, int z) {
        var biome = far.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x >> 2, far.getSeaLevel() >> 2, z >> 2, far.getChunkSource().randomState().sampler());
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER);
    }
    /** Land for a good way round too: a view of the sea from a rock isn't the world they left. */
    private static boolean inland(ServerLevel far, BlockPos at) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, r = i % 2 == 0 ? 26 : 44;
            if (!ashore(far, at.getX() + (int) (Math.cos(a) * r), at.getZ() + (int) (Math.sin(a) * r))) return false;
        }
        return true;
    }

    /** One look at a column by the world's own shape, before anything is generated: is it land? */
    private static boolean dry(ServerLevel far, BlockPos at) {
        if (far.dimensionType().hasCeiling()) return true;
        var generator = far.getChunkSource().getGenerator();
        var random = far.getChunkSource().randomState();
        int top = generator.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.WORLD_SURFACE_WG, far, random);
        if (top <= far.getMinBuildHeight() + 1) return false;
        return top <= generator.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, far, random);
    }

    /** The best footing in the loaded chunk round {@code at}: level, dry and open. Null if there is none. */
    private static @Nullable BlockPos footing(Land land, BlockPos at) {
        ServerLevel far = land.far;
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        for (int dx = -12; dx <= 12; dx += 3) for (int dz = -12; dz <= 12; dz += 3) {
            int x = at.getX() + dx, z = at.getZ() + dz;
            LevelChunk chunk = far.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) continue;
            int y = floor(far, chunk, x, z, at.getY());
            if (y == Integer.MIN_VALUE || !clear(far, chunk, new BlockPos(x, y, z)) || !clear(far, chunk, new BlockPos(x, y + 1, z))) continue;
            double s = Math.hypot(dx, dz) * .3;
            for (int[] d : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
                LevelChunk by = far.getChunkSource().getChunkNow(x + d[0] >> 4, z + d[1] >> 4);
                int other = by == null ? Integer.MIN_VALUE : floor(far, by, x + d[0], z + d[1], y);
                s += other == Integer.MIN_VALUE ? 6 : Math.min(6, Math.abs(other - y) * 1.5);
            }
            if (s < score) s += cliffs(far, x, y, z);
            if (s < score) { score = s; best = new BlockPos(x, y, z); }
        }
        if (best != null && score < land.fairness) { land.fairness = score; land.fair = best; }
        return best == null ? null : score > POOR ? land.fair : best;
    }

    /** Room for a body: ground is measured through leaves, and somebody will walk there. */
    private static boolean clear(ServerLevel far, LevelChunk chunk, BlockPos at) { return chunk.getBlockState(at).getCollisionShape(far, at).isEmpty(); }

    /** How bad the view is from here: a seam that looks straight into a cliff is a window on a wall, and one off the edge of it on nothing but sky. */
    static double cliffs(ServerLevel far, int x, int y, int z) {
        double s = 0;
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 4, r = i < 8 ? 9 : 18;
            int ox = x + (int) Math.round(Math.cos(a) * r), oz = z + (int) Math.round(Math.sin(a) * r);
            LevelChunk by = far.getChunkSource().getChunkNow(ox >> 4, oz >> 4);
            int other = by == null ? Integer.MIN_VALUE : floor(far, by, ox, oz, y);
            if (other != Integer.MIN_VALUE) s += (Math.clamp(other - y - 2, 0, 5) + Math.clamp(y - other - 4, 0, 6)) * (i < 8 ? .8 : .4);
        }
        return s;
    }

    private static int floor(ServerLevel far, LevelChunk chunk, int x, int z, int near) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, 0, z);
        if (!far.dimensionType().hasCeiling()) {
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
            if (y <= far.getMinBuildHeight() + 1) return Integer.MIN_VALUE;
            BlockState under = chunk.getBlockState(at.setY(y - 1));
            return !under.getFluidState().isEmpty() || under.is(BlockTags.LOGS) || under.is(BlockTags.ICE) ? Integer.MIN_VALUE : y;
        }
        // Under a roof: the open floor nearest to where the bearer stands.
        int mid = Mth.clamp(near, 34, 110);
        for (int i = 0; i < 80; i++) {
            int y = mid + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
            if (y < 32 || y > 118) continue;
            BlockState under = chunk.getBlockState(at.setY(y - 1));
            if (!under.isAir() && under.getFluidState().isEmpty() && under.blocksMotion() && chunk.getBlockState(at.setY(y)).isAir() && chunk.getBlockState(at.setY(y + 1)).isAir()
                    && chunk.getBlockState(at.setY(y + 2)).isAir()) return y;
        }
        return Integer.MIN_VALUE;
    }

    private static void search(Land land) {
        int most = 1 + SPIRAL.length;
        if (land.waiting != null) {
            BlockPos at = column(land, land.tried);
            // All of it, not only the middle: ground that hasn't come yet hides its cliffs.
            if (!BreachSnapshot.ready(land.far, Vec3.atCenterOf(at))) {
                if (++land.waited > 400) { land.letGo(land.waiting); land.waiting = null; land.waited = 0; next(land, most); }
                return;
            }
            BlockPos on = footing(land, at);
            if (on != null && land.fairness > POOR && land.poor < POORS && land.some != -2 && land.tried < most - 1) {
                // All cliffs here: a few looks further out, then the best of what there was.
                land.poor++;
                land.letGo(land.waiting); land.waiting = null;
                land.tried = Math.min(most - 2, land.tried + 12);
                return;
            }
            if (on != null || land.tried >= most - 1) {
                if (on == null) on = land.fair != null ? land.fair : at.atY(land.far.getSeaLevel() + 1);
                land.offset = on.subtract(land.anchor);
                land.before = land.offset;
                land.waiting = null;
                return;
            }
            land.letGo(land.waiting); land.waiting = null;
            next(land, most);
        }
        for (int look = 0, sounded = 0; look < LOOKS && sounded < SOUNDINGS && land.waiting == null; look++) {
            BlockPos at = column(land, land.tried);
            if (land.tried < most - 1) {
                if (!ashore(land.far, at.getX(), at.getZ())) { land.tried++; continue; }
                boolean inland = inland(land.far, at);
                if (!inland && land.some != -1) { land.tried++; continue; }
                sounded++;
                if (!dry(land.far, at)) { land.tried++; continue; }
                if (!inland) { land.some = land.tried++; continue; }
            } else if (land.some >= 0) {
                // Nowhere had land all round it: the first that was dry at all.
                land.tried = land.some; land.some = -2;
                at = column(land, land.tried);
            }
            land.waiting = new ChunkPos(at); land.waited = 0;
            land.hold(land.waiting);
        }
    }
    private static void next(Land land, int most) { land.tried = land.some == -2 ? most - 1 : Math.min(most - 1, land.tried + 1); }

    // ---- Each tick

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Land land : List.copyOf(LANDS.values())) {
            ServerPlayer p = land.p;
            if (p.isRemoved() && !p.isAlive() || p.level() != land.near || now - land.used > IDLE && Seams.of(p).isEmpty()) { land.close(); LANDS.remove(p.getUUID()); continue; }
            BlockPos here = p.blockPosition();
            if (land.home != null && land.offset != null) {
                if (!Seams.of(p).isEmpty()) land.seen = true;
                else if (land.seen && !Walk.walking(p)) { land.home = null; again(land); }
            }
            if (land.offset != null && Seams.of(p).isEmpty() && !Walk.walking(p)
                    && (Math.hypot(here.getX() - land.anchor.getX(), here.getZ() - land.anchor.getZ()) > AREA || Math.abs(here.getY() - land.anchor.getY()) > 20)) again(land);
            if (land.offset == null) { if (land.home != null) settle(land); else search(land); continue; }
            if (now - land.used < IDLE) want(p, here);
            take(land, now);
            if (now % 10 == 0) for (Piece piece : land.pieces) if (piece.snapshot != null) show(land, piece);
        }
    }

    /** Somewhere new: line the grounds up again, on the same stretch of old land if it is still good ground there. */
    private static void again(Land land) {
        BlockPos was = land.offset, feet = feet(land.p);
        LevelChunk chunk = land.far.getChunkSource().getChunkNow(feet.getX() + was.getX() >> 4, feet.getZ() + was.getZ() >> 4);
        if (chunk != null) {
            int y = floor(land.far, chunk, feet.getX() + was.getX(), feet.getZ() + was.getZ(), feet.getY() + was.getY());
            if (y != Integer.MIN_VALUE && Math.abs(y - feet.getY() - was.getY()) <= 2) { land.anchor = feet; return; }
        }
        afresh(land, feet);
    }
    /** There is nothing of it to stand on from where they are: the grounds are lined up again here, unless a seam is open on them. False if so. */
    static boolean anew(ServerPlayer p) {
        Land land = land(p);
        if (land == null || land.home != null || Walk.walking(p) || !Seams.of(p).isEmpty()) return false;
        afresh(land, feet(p));
        return true;
    }
    private static void afresh(Land land, BlockPos feet) {
        land.anchor = feet; land.offset = null; land.tried = 0; land.some = -1; land.waiting = null; land.fair = null; land.fairness = Double.MAX_VALUE; land.poor = 0;
        for (ChunkPos t : List.copyOf(land.tickets)) land.letGo(t);
        for (ServerPlayer viewer : land.near.players()) if (land.pieces.stream().anyMatch(x -> x.seen.contains(viewer.getUUID()))) send(viewer, OldLandPayload.ended(land.p.getId()));
        land.pieces.clear(); land.wanted.clear();
    }

    private static void take(Land land, long now) {
        if (land.wanted.isEmpty()) return;
        for (BlockPos w : land.wanted) land.hold(new ChunkPos(w.offset(land.offset)));
        if (now - land.took < 2) return;
        for (BlockPos w : List.copyOf(land.wanted)) {
            Vec3 there = Vec3.atCenterOf(w.offset(land.offset));
            if (!BreachSnapshot.ready(land.far, there)) continue;
            land.wanted.remove(w);
            Piece piece = null;
            if (land.pieces.size() < PIECES) {
                int id = 0;
                while (true) { int look = id; if (land.pieces.stream().noneMatch(x -> x.id == look)) break; id++; }
                land.pieces.add(piece = new Piece(id, w));
            } else {
                for (Piece old : land.pieces) if (piece == null || old.used < piece.used) piece = old;
                land.letGo(new ChunkPos(piece.centre.offset(land.offset)));
                piece.centre = w; piece.seen.clear();
            }
            piece.snapshot = BreachSnapshot.capture(land.far, there);
            piece.used = now; land.took = now;
            show(land, piece);
            return;
        }
    }

    private static void show(Land land, Piece piece) {
        for (ServerPlayer viewer : land.near.players()) {
            if (piece.seen.contains(viewer.getUUID()) || viewer.distanceToSqr(Vec3.atCenterOf(piece.centre)) > VIEWERS * VIEWERS) continue;
            piece.seen.add(viewer.getUUID());
            send(viewer, new OldLandPayload(land.p.getId(), piece.id, piece.centre, land.offset, piece.snapshot));
        }
    }

    private static void send(ServerPlayer viewer, OldLandPayload payload) { if (viewer.connection != null) PacketDistributor.sendToPlayer(viewer, payload); }

    public static void forget(ServerPlayer p) { Land land = LANDS.remove(p.getUUID()); if (land != null) land.close(); }
    public static void clear() { LANDS.clear(); }
}
