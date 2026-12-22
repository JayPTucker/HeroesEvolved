package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.aged.AgedTiles;
import com.jayptucker.heroesevolved.client.aged.AgedTiles.Face;
import com.jayptucker.heroesevolved.client.aged.Ageing;
import com.jayptucker.heroesevolved.entropy.EntropyGeometry;
import com.jayptucker.heroesevolved.entropy.EntropyNodes;
import com.jayptucker.heroesevolved.entropy.Fingerholds;
import com.jayptucker.heroesevolved.entropy.Stuff;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Old ground, old walls, and everything else the server says an edge is running over ({@code AgedBlocksPayload}): each
 * block's own faces painted again a pixel at a time ({@link AgedTiles}) on the ticks the server ages them by. Nothing in
 * the world changes for it. The great ones (Everything Goes, Handful, Good Soil, Ashfall) lay theirs here themselves, from
 * the numbers they share with the server.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientAgedBlocks {
    /** How a stretch of blocks is painted. */
    public enum Look { OLD, PAPER, ROAD, HOLDS, CRUST, SOIL, ASH, HAND, RIM }
    /** How long it takes to come clean. */
    public static final int CLEANS = 24;

    public static final class Cell {
        public final BlockPos pos; public final BlockState was; public final float delay, until; final double far;
        /** Which of its six sides goes on into the same surface, not aged: the edge stops ragged there. */
        int open; boolean built;
        /** The block it was painted on, and whether that has gone from under the paint since (knocked out, or mined). */
        @Nullable net.minecraft.world.level.block.Block on; boolean gone;
        Cell(BlockPos pos, BlockState was, float delay, float until, double far) { this.pos = pos; this.was = was; this.delay = delay; this.until = until; this.far = far; }
    }
    public static final class Patch {
        public final int id; public final Kind kind; public final Look look; public final Vec3 from; public final int life; public final long at;
        public final Map<BlockPos, Cell> cells = new HashMap<>();
        final List<Face> faces = new ArrayList<>();
        /** Ticks the edge takes over a block, and when it stops. */
        public float pace = 1.4F, last;
        /** Everything Goes: it is taken back the way it went, an edge again, instead of coming clean where it lies. */
        public boolean sweeps;
        /** Which way it lies (a hand's fingers), and how long it runs. */
        public Vec3 way = new Vec3(0, 0, 1);
        double nearest = 1e9, farthest;
        /** A ring's ({@link #ring}): whom it goes with, where they are, and how far out it stands. */
        private java.util.function.@Nullable Supplier<Vec3> rides;
        private Vec3 middle = Vec3.ZERO;
        private double reach;
        Patch(int id, Kind kind, Look look, Vec3 from, int life, long at) { this.id = id; this.kind = kind; this.look = look; this.from = from; this.life = life; this.at = at; }
        private @Nullable Vec3 foot;
        /** Where a felled thing turns: the edge of its lowest block on the side it falls toward ({@link #way}). */
        public Vec3 foot() {
            if (foot != null) return foot;
            BlockPos low = null;
            for (BlockPos b : cells.keySet()) if (low == null || b.getY() < low.getY() || b.getY() == low.getY() && Vec3.atCenterOf(b).distanceToSqr(from) < Vec3.atCenterOf(low).distanceToSqr(from)) low = b;
            if (low == null) return from;
            Vec3 at = Vec3.atBottomCenterOf(low), w = at.subtract(from).multiply(1, 0, 1);
            way = w.lengthSqr() < 1e-4 ? way : w.normalize();
            return foot = at.add(way.scale(.5));
        }
        /** Where a spot of it is once it has gone {@code angle} over. */
        public Vec3 over(Vec3 at, double angle) {
            Vec3 f = foot(), d = at.subtract(f);
            double along = d.x * way.x + d.z * way.z, c = Math.cos(angle), s = Math.sin(angle);
            return at.add(way.scale(along * c + d.y * s - along)).add(0, -along * s + d.y * c - d.y, 0);
        }
        public float age(float partial) { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime() - at + partial; }
    }

    private static final List<Patch> PATCHES = new ArrayList<>();
    private static @Nullable ClientLevel world;
    private static int own = -1, step = 1;

    private ClientAgedBlocks() {}

    public static boolean live() { return !PATCHES.isEmpty(); }
    /** What a wall worn thin really is, where this client has been given something clear in its place; or null. For Jade. */
    public static @Nullable BlockState thin(BlockPos pos) {
        for (Patch p : PATCHES) if (p.look == Look.PAPER) { Cell c = p.cells.get(pos); if (c != null) return c.was; }
        return null;
    }
    /** Every stretch playing, for what falls out of it ({@code EntropyBody}). */
    public static List<Patch> all() { return PATCHES; }

    public static void accept(AgedBlocksPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        same(level);
        if (p.kind() == Kind.CLEAR) { PATCHES.removeIf(q -> { if (q.id != p.id() && p.id() != AgedBlocksPayload.EVERY) return false; free(q); return true; }); return; }
        Look look = switch (p.kind()) { case PAPER -> Look.PAPER; case ROAD -> Look.ROAD; case HOLDS -> Look.HOLDS; case CRUST -> Look.CRUST; default -> Look.OLD; };
        Patch patch = new Patch(p.id(), p.kind(), look, p.from(), p.life(), level.getGameTime());
        for (var c : p.cells()) add(patch, c.pos(), c.was(), c.delay(), p.kind() == Kind.FALL || p.kind() == Kind.TOPPLE ? 1e6F : p.life() + c.delay());
        if (p.kind() == Kind.HOLDS) for (var c : p.cells()) Fingerholds.add(level, c.pos(), p.life());
        start(patch);
    }

    /** A stretch this client lays itself: {@code when} gives the ticks each block is reached and let go, or null to leave it out. */
    public static Patch lay(Look look, Vec3 centre, double radius, int up, int down, int life, Vec3 way, java.util.function.Function<BlockPos, float[]> when) { return lay(look, centre, radius, up, down, life, way, false, when); }
    /** {@code sweeps}: on the ground itself, under whatever stands on it, and taken back as an edge ({@link Patch#sweeps}). */
    public static Patch lay(Look look, Vec3 centre, double radius, int up, int down, int life, Vec3 way, boolean sweeps, java.util.function.Function<BlockPos, float[]> when) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return null;
        same(level);
        Patch patch = new Patch(own--, Kind.AGE, look, centre, life, level.getGameTime());
        patch.way = way; patch.sweeps = sweeps;
        int r = Mth.ceil(radius);
        BlockPos c = BlockPos.containing(centre);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > (radius + .7) * (radius + .7)) continue;
            BlockPos top = sweeps ? EntropyGeometry.ground(level, c.getX() + x, centre.y, c.getZ() + z, up, down) : EntropyGeometry.surface(level, c.getX() + x, centre.y, c.getZ() + z, up, down);
            if (top == null) continue;
            float[] t = when.apply(top);
            if (t != null) add(patch, top, level.getBlockState(top), t[0], t[1]);
        }
        start(patch);
        return patch;
    }

    /** Nothing Lands: an edge that never settles, in a ring round someone and going where they go. It keeps only the blocks it is on. */
    public static void ring(java.util.function.Supplier<Vec3> at, int life) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        same(level);
        Patch patch = new Patch(own--, Kind.AGE, Look.RIM, at.get(), life, level.getGameTime());
        patch.rides = at;
        PATCHES.add(patch);
        while (PATCHES.size() > 48) free(PATCHES.removeFirst());
    }
    /** How wide the old ground behind a ring's edge is, at its widest. */
    private static final double BEHIND = 1.9;
    private static void ride(Patch p, float age) {
        Vec3 at = p.rides.get();
        double r = EntropyGeometry.nothing(age);
        if (r == p.reach && at.distanceToSqr(p.middle) < 1e-6) return;
        p.middle = at; p.reach = r;
        p.cells.values().removeIf(c -> { double in = r - Math.hypot(c.pos.getX() + .5 - at.x, c.pos.getZ() + .5 - at.z); return in < -1.3 || in > BEHIND + .9 || Math.abs(c.pos.getY() - at.y) > 9; });
        p.faces.removeIf(f -> { if (p.cells.get(f.cell.pos) == f.cell) return false; AgedTiles.free(f); return true; });
        int far = Mth.ceil(r + 2);
        BlockPos c = BlockPos.containing(at);
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
            double in = r - Math.hypot(c.getX() + x + .5 - at.x, c.getZ() + z + .5 - at.z);
            if (in < -1.1 || in > BEHIND + .7) continue;
            BlockPos top = EntropyGeometry.ground(world, c.getX() + x, at.y, c.getZ() + z, 4, 6);
            // A wall in the way has it all the way down its side.
            for (BlockPos b = top; b != null && (b == top || b.getY() >= Mth.floor(at.y)); b = b.below()) {
                BlockState state = world.getBlockState(b);
                if (!state.isAir() && !p.cells.containsKey(b)) p.cells.put(b, new Cell(b, state, age, p.life, 0));
            }
        }
    }

    private static void add(Patch patch, BlockPos pos, BlockState was, float delay, float until) {
        double far = Vec3.atCenterOf(pos).distanceTo(patch.from);
        patch.cells.put(pos, new Cell(pos, was, delay, until, far));
        patch.last = Math.max(patch.last, delay);
        if (far < patch.nearest) patch.nearest = far;
        if (far > patch.farthest) patch.farthest = far;
    }
    private static void start(Patch patch) {
        if (patch.cells.isEmpty()) return;
        float first = 1e6F;
        for (Cell c : patch.cells.values()) first = Math.min(first, c.delay);
        double run = patch.farthest - patch.nearest;
        patch.pace = run < .8 ? 5 : (float) Mth.clamp((patch.last - first) / run, .7, 8);
        for (Cell c : patch.cells.values()) c.open = open(patch, c.pos);
        // Handful draws its own ground: the stretch the server lays under it would put block-shaped edges inside the hand.
        if (patch.look == Look.OLD && patch.kind == Kind.AGE) for (Patch hand : PATCHES) if (hand.look == Look.HAND) for (Cell c : patch.cells.values()) if (hand.cells.containsKey(c.pos)) c.built = true;
        PATCHES.add(patch);
        joins(patch);
        while (PATCHES.size() > 48) free(PATCHES.removeFirst());
    }
    /** A ring or a line of footprints comes as many stretches: where a new one meets an older one there's no edge left between them. */
    private static void joins(Patch patch) {
        if (patch.look != Look.OLD || patch.kind != Kind.AGE) return;
        for (Patch old : PATCHES) {
            if (old == patch || old.look != Look.OLD || old.kind != Kind.AGE) continue;
            java.util.Set<Cell> closed = new java.util.HashSet<>();
            for (BlockPos pos : patch.cells.keySet()) for (Direction d : Direction.Plane.HORIZONTAL) for (int y = -1; y <= 1; y++) {
                Cell by = old.cells.get(pos.relative(d).above(y));
                if (by == null || by.open == 0) continue;
                int now = open(old, by.pos);
                if (now != by.open) { by.open = now; closed.add(by); }
            }
            if (!closed.isEmpty()) for (Face f : old.faces) if (closed.contains(f.cell)) f.next = Math.min(f.next, old.age(0) + 2);
        }
    }
    private static boolean covered(Patch by, BlockPos pos) {
        if (by.look != Look.OLD || by.kind != Kind.AGE) return false;
        for (Patch q : PATCHES) {
            if (q == by || q.look != Look.OLD || q.kind != Kind.AGE) continue;
            for (int y = -1; y <= 1; y++) { Cell c = q.cells.get(pos.above(y)); if (c != null && q.age(0) < c.until) return true; }
        }
        return false;
    }
    /** The sides the same surface goes on past, unaged: where the edge has stopped. */
    private static int open(Patch patch, BlockPos pos) {
        int bits = 0;
        for (Direction d : Direction.values()) {
            BlockPos next = pos.relative(d);
            if (patch.cells.containsKey(next) || patch.cells.containsKey(next.above()) || patch.cells.containsKey(next.below()) || covered(patch, next)) continue;
            if (d.getAxis().isVertical() ? !world.getBlockState(next).isAir() : !world.getBlockState(next).isAir() || !world.getBlockState(next.below()).isAir()) bits |= 1 << d.get3DDataValue();
        }
        return bits;
    }

    private static void same(@Nullable ClientLevel level) {
        if (level == world) return;
        PATCHES.forEach(ClientAgedBlocks::free);
        PATCHES.clear();
        Fingerholds.clear(true);
        world = level;
    }
    private static void free(Patch p) { p.faces.forEach(AgedTiles::free); p.faces.clear(); }

    @SubscribeEvent
    public static void render(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES || PATCHES.isEmpty() || com.jayptucker.heroesevolved.compat.iris.IrisLink.shadowPass()) return;
        AgedTiles.ready();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        draw(new PoseStack(), buffers, event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        buffers.endBatch(AgedTiles.solid());
        buffers.endBatch(AgedTiles.clear());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        same(mc.level);
        if (mc.level == null || mc.isPaused()) return;
        Fingerholds.tick(mc.level);
        if (PATCHES.isEmpty()) return;
        AgedTiles.ready();
        // An edge crossing hundreds of faces at once (Everything Goes) is painted every other tick: nobody can tell, and it costs half.
        int busy = 0;
        for (Patch p : PATCHES) { float age = p.age(0); for (Face f : p.faces) if (age >= f.next && age < f.settled) busy++; }
        step = busy > 260 ? 2 : 1;
        int[] budget = {700};
        for (Patch p : PATCHES) tick(p, p.age(0), budget);
        PATCHES.removeIf(p -> {
            float end = p.kind == Kind.FALL ? p.last + 60 : p.kind == Kind.TOPPLE ? 90 : p.life + p.last + CLEANS;
            if (p.age(0) <= end) return false;
            free(p);
            return true;
        });
    }

    private static void tick(Patch p, float age, int[] budget) {
        // It has burst along its length by now ({@code EntropyBody}).
        if (p.kind == Kind.TOPPLE && age >= EntropyNodes.TOPPLE) { free(p); return; }
        if (p.kind == Kind.TOPPLE) budget[0] = Math.max(budget[0], 4000);
        if (p.look == Look.RIM && age < p.life) ride(p, age);
        for (Cell c : p.cells.values()) if (!c.built && age >= c.delay - 3 && age < c.until && budget[0] > 0) {
            c.built = true;
            BlockState state = world.getBlockState(c.pos);
            c.on = state.isAir() || p.look == Look.PAPER || p.kind == Kind.TOPPLE || p.kind == Kind.FALL ? null : state.getBlock();
            // Whoever sees through the wall has been sent something else in its place: it is drawn from what it was.
            for (Face f : AgedTiles.faces(world, c.pos, p.look == Look.PAPER || state.isAir() ? c.was : state, p.look == Look.PAPER || p.kind == Kind.TOPPLE ? p.cells : null)) {
                if (p.look == Look.HOLDS && f.side == null || p.look == Look.HOLDS && (f.side.getAxis().isVertical() || f.side.getStepX() * (p.from.x - c.pos.getX() - .5) + f.side.getStepZ() * (p.from.z - c.pos.getZ() - .5) <= 0)) { AgedTiles.free(f); continue; }
                f.cell = c;
                time(p, c, f);
                p.faces.add(f);
                budget[0]--;
            }
        }
        for (Cell c : p.cells.values()) if (c.on != null) c.gone = !world.getBlockState(c.pos).is(c.on); else if (p.look == Look.PAPER) c.gone = world.getBlockState(c.pos).isAir();
        boolean light = (world.getGameTime() & 15) == 0;
        for (Face f : p.faces) {
            if (light) AgedTiles.relight(world, f);
            if (age < f.next || budget[0] <= 0 && f.painted) continue;
            budget[0]--;
            // The whole of a falling thing has to be there at once: plain first, and old as the edge gets to it.
            if (p.kind == Kind.TOPPLE && !f.painted) { for (int i = 0; i < 256; i++) f.put(i, f.base[i] >>> 24 < 26 ? 0 : 0xFF000000 | f.base[i]); AgedTiles.upload(f); }
            else paint(p, f, age);
            f.painted = true;
            if (age >= f.settled && !ragged(p, f)) f.keep = null;
            float lets = f.cell.until - (p.sweeps ? 4 : 1);
            f.next = age < f.settled ? age + step : age < lets ? Math.min(lets, ragged(p, f) && age < p.last + 160 ? age + 8 : lets) : p.sweeps ? age + step : age + 2;
        }
        // What has come clean is let go at once: painting nothing over and over would leave the rest of it waiting.
        if (p.kind != Kind.FALL && p.kind != Kind.TOPPLE) p.faces.removeIf(f -> { if (age <= f.cell.until + (p.sweeps ? 5 : CLEANS + 1)) return false; AgedTiles.free(f); return true; });
        if (p.kind == Kind.FALL) p.faces.removeIf(f -> { if (age <= f.cell.delay + 1.5F) return false; AgedTiles.free(f); return true; });
    }
    private static boolean ragged(Patch p, Face f) { return p.look == Look.OLD && f.cell.open != 0; }
    /** From when to when the edge is crossing a face. */
    private static void time(Patch p, Cell c, Face f) {
        float slow = switch (p.look) { case ASH, SOIL -> 60; case HAND -> EntropyGeometry.HANDFUL_SINK + 14; case PAPER, ROAD, HOLDS -> 14; case RIM -> 1e6F; default -> p.pace * 1.6F + 3; };
        f.next = Math.max(0, c.delay - 2);
        f.settled = c.delay + slow;
    }

    // ---- What colour every pixel is

    private static void paint(Patch p, Face f, float age) {
        Stuff of = Stuff.of(f.cell.was);
        boolean ground = of == Stuff.FLESH;
        BlockPos at = f.cell.pos;
        float clean = Mth.clamp((age - f.cell.until) / CLEANS, 0, 1), pace = Math.max(.7F, p.pace);
        float dying = Mth.clamp((age - p.last - 80) / 60, 0, 1);
        boolean top = f.side == Direction.UP, old = p.look == Look.OLD || p.look == Look.CRUST || p.look == Look.RIM;
        if (old && f.keep == null) {
            f.keep = new float[768];
            for (int i = 0; i < 256; i++) {
                f.at(i);
                double x = at.getX() + f.x, y = at.getY() + f.y, z = at.getZ() + f.z;
                f.keep[i * 3] = Ageing.mottle(x * .6, y * .6, z * .6);
                f.keep[i * 3 + 1] = Ageing.ragged(x * .7, y * .7, z * .7);
                f.keep[i * 3 + 2] = (float) (Math.sqrt(p.from.distanceToSqr(x, y, z)) - f.cell.far) * p.pace;
            }
        }
        for (int i = 0; i < 256; i++) {
            int base = f.base[i];
            if (base >>> 24 < 26) { f.put(i, 0); continue; }
            f.at(i);
            double x = at.getX() + f.x, y = at.getY() + f.y, z = at.getZ() + f.z;
            int seed = (at.getX() * 31 + at.getY() * 17 + at.getZ() * 57 + (f.side == null ? 6 : f.side.ordinal()) * 7) & 0xFFFFF;
            float h1 = Ageing.hash(seed, i), h2 = Ageing.hash(seed + 1, i), h3 = Ageing.hash(seed + 2, i);
            f.put(i, switch (p.look) {
                case OLD, CRUST -> {
                    float m = f.keep[i * 3], wob = f.keep[i * 3 + 1];
                    if (p.sweeps) {
                        float left = f.cell.until - f.keep[i * 3 + 2] * .55F - age + wob * 4;
                        if (left < 0) yield 0;
                        if (left < 1.5F) yield 0xFF000000 | (h1 < .2F ? Ageing.VERD_D : h1 < .6F ? Ageing.VERD : Ageing.VERD_L);
                    } else if (h1 < clean) yield 0;
                    float reached = f.cell.delay + f.keep[i * 3 + 2], b = (age - reached) / pace * (p.look == Look.CRUST ? 1.2F : 1) + wob * 1.4F;
                    // The print it started at stays to be seen.
                    if (p.look == Look.OLD && b > .3F && f.cell.far < 1.2 && printed(p, f, x, y, z)) yield 0xFF000000 | Ageing.EARTH_D;
                    // It stops ragged, with a green lip, where nothing more is to be had.
                    if (f.cell.open != 0 && p.look == Look.OLD) b = Math.min(b, edge(f) * 1.15F + wob * 1.5F - .06F);
                    int c = ground && b >= Ageing.SETTLED ? soil(x, z, y, base & 0xFFFFFF, m, h2) : Ageing.tone(p.look == Look.CRUST ? Stuff.IRON : ground ? Stuff.STONE : of, base & 0xFFFFFF, b, h1, h2, h3, m, dying, 0);
                    yield c == Ageing.FRESH ? p.kind == Kind.TOPPLE ? 0xFF000000 | base : 0 : 0xFF000000 | c;
                }
                case PAPER -> {
                    // From the palm outward, with the edge no wider than it is on anything else.
                    float b = (age - 1 - (float) new Vec3(x, y, z).distanceTo(p.from) * 2.6F) * .16F + Ageing.ragged(x, y, z) * 1.3F, rim = Math.min(1, edge(f) * 3);
                    if (b < 0 || h1 < clean) yield 0;
                    // Paper: pale, a little see-through, with its fibres in it and a browner edge.
                    float fibre = Ageing.noise(41, x * 5 + z * 5, y * 22, 0) * .6F + Ageing.noise(43, x * 19 + z * 19, y * 6, 2) * .4F;
                    int c = Ageing.mix(Ageing.mix(0xD9C8A0, 0xB79A68, fibre), Ageing.RUST, .5F * (1 - rim));
                    int a = b < .3F ? 235 : Math.round(Mth.lerp(rim, 190, Mth.lerp(Mth.clamp((b - .3F) * 1.2F, 0, 1), 200, fibre > .62F ? 104 : 62)));
                    yield a << 24 | (b < .3F ? h1 < .5F ? Ageing.VERD : Ageing.VERD_L : c);
                }
                case ROAD -> {
                    float side = (float) Math.abs((x - p.from.x) * p.way.z - (z - p.from.z) * p.way.x), keep = 1 - Ageing.hash(seed + 3, i);
                    if (!top && f.side != null || age < f.cell.delay + h1 * 8 || h1 < clean) yield 0;
                    float d = edge(f) + Ageing.ragged(x, 0, z) * 1.2F;
                    if (d < keep * .22F) yield 0;
                    float m = Ageing.mottle(x, 0, z);
                    yield 0xFF000000 | Ageing.mix(Ageing.mix(base & 0xFFFFFF, Ageing.EARTH_L, .55F), Ageing.EARTH, m * .5F + (h2 > .93F ? .3F : 0));
                }
                case HOLDS -> {
                    if (h1 < clean) yield 0;
                    // Two holds to a block, one for each hand: four finger pits and a thumb's.
                    float u = (float) (f.side.getAxis() == Direction.Axis.X ? f.z : f.x) * 16, v = (float) f.y * 16;
                    boolean high = v > 8;
                    float ox = u - (high ? 10.5F : 5.5F), oy = v - (high ? 12 : 4), grown = Mth.clamp((age - f.cell.delay) / 6 - (high ? 1 : 0), 0, 1);
                    float pit = 9;
                    for (int k = 0; k < 4; k++) pit = Math.min(pit, Math.max(Math.abs(ox - (k * 2 - 3)) - .6F, Math.abs(oy - .3F * (k == 1 || k == 2 ? 1 : 0)) - 1.6F));
                    pit += (1 - grown) * 3;
                    yield pit < 0 ? 0xFF000000 | Ageing.mix(Ageing.dim(base & 0xFFFFFF, .24F), 0x120C08, .5F) : pit < 1.1F + h1 * .9F ? 0xFF000000 | Ageing.old(of == Stuff.FLESH ? Stuff.STONE : of, base & 0xFFFFFF, h2, h3) : 0;
                }
                case SOIL -> {
                    double d = Math.sqrt((x - p.from.x) * (x - p.from.x) + (z - p.from.z) * (z - p.from.z));
                    float in = (float) (Math.min(EntropyGeometry.SOIL_RADIUS, age * .45) - d) + Ageing.ragged(x, 0, z) * 2;
                    if (!top || in < 0 || h1 < clean || in < .5F && h2 > in * 2) yield 0;
                    float m = Ageing.mottle(x, 3, z);
                    yield 0xFF000000 | (h2 > .955F ? 0x8E7B4E : Ageing.mix(0x24170D, 0x4A3219, m));
                }
                case ASH -> {
                    double d = Math.sqrt((x - p.from.x) * (x - p.from.x) + (z - p.from.z) * (z - p.from.z));
                    float lies = Mth.clamp((age - 14) / 90, 0, 1) * (float) Mth.clamp((EntropyGeometry.ASHFALL_RADIUS + .4 - d) / 2.2, 0, 1) * (top ? 1 : .35F), m = Ageing.mottle(x * .7, 5, z * .7);
                    yield h1 * .6F + m * .4F > lies * .98F || h1 < clean ? 0 : 0xFF000000 | Ageing.ash(m, h2);
                }
                case HAND -> hand(p, x, y, z, age, base & 0xFFFFFF, h1, h2, h3, top, clean);
                case RIM -> {
                    float m = f.keep[i * 3], wob = f.keep[i * 3 + 1];
                    double dx = x - p.middle.x, dz = z - p.middle.z;
                    // It is never still: it creeps in and out all along its length.
                    float in = (float) (p.reach - Math.sqrt(dx * dx + dz * dz)) + .17F * Mth.sin((float) (x * 1.1 + z * .7) + age * .1F) + .13F * Mth.sin((float) (z * 1.9 - x * .8) - age * .07F) + wob * 1.5F;
                    if (in < 0 || h1 < clean) yield 0;
                    if (in < .3F) yield 0xFF000000 | (in < .12F ? h1 < .7F ? Ageing.VERD_L : Ageing.VERD : h1 < .3F ? Ageing.VERD_D : h1 < .8F ? Ageing.VERD : Ageing.VERD_L);
                    // What it has just passed is old, and behind that the ground comes up new again, as raggedly as it went.
                    float ends = .7F + (float) (BEHIND - .7) * Mth.clamp(m * 1.7F - .35F, 0, 1);
                    if (in > ends || in > ends - .3F && h2 < .5F) yield 0;
                    yield 0xFF000000 | (in < .5F && h3 < .35F ? Ageing.VERD_D : ground ? soil(x, z, y, base & 0xFFFFFF, m, h2) : Ageing.old(of, base & 0xFFFFFF, h2, m));
                }
            });
        }
        AgedTiles.upload(f);
    }

    /** Whether a spot is under the hand the edge came out of. */
    private static boolean printed(Patch p, Face f, double x, double y, double z) {
        if (f.side == null) return false;
        double dx = x - p.from.x, dy = y - p.from.y, dz = z - p.from.z;
        if (Math.abs(switch (f.side.getAxis()) { case X -> dx; case Y -> dy; case Z -> dz; }) > .2) return false;
        return Ageing.inHand((float) ((f.side.getAxis() == Direction.Axis.X ? dz : dx) * 16), (float) ((f.side.getAxis().isVertical() ? dz : dy) * 16));
    }

    /** How far inside the patch a pixel of this face is, in blocks: 9 where nothing stops it. */
    private static float edge(Face f) {
        float d = 9;
        int open = f.cell.open;
        if ((open & 1) != 0) d = Math.min(d, f.y); if ((open & 2) != 0) d = Math.min(d, 1 - f.y);
        if ((open & 4) != 0) d = Math.min(d, f.z); if ((open & 8) != 0) d = Math.min(d, 1 - f.z);
        if ((open & 16) != 0) d = Math.min(d, f.x); if ((open & 32) != 0) d = Math.min(d, 1 - f.x);
        return Math.max(0, d);
    }

    /** Dead ground: brown earth cracked into plates, on the world's own pixels. */
    private static int soil(double x, double z, double y, int base, float m, float h2) {
        double w = .72, gx = Math.floor(x / w), gz = Math.floor(z / w), first = 9, second = 9;
        int plate = 0;
        for (int a = -1; a < 2; a++) for (int b = -1; b < 2; b++) {
            int id = (int) ((gx + a) * 57 + (gz + b) * 131);
            double px = (gx + a + Ageing.hash(301, id)) * w - x, pz = (gz + b + Ageing.hash(302, id)) * w - z, d = Math.sqrt(px * px + pz * pz);
            if (d < first) { second = first; first = d; plate = id; } else if (d < second) second = d;
        }
        if (second - first < .055) return Ageing.EARTH_D;
        // The side of a clod facing the light catches a little of it.
        float lip = second - first < .12 ? .14F : 0;
        int c = Ageing.mix(Ageing.mix(Ageing.EARTH_D, Ageing.EARTH, .6F + .5F * m), Ageing.EARTH_L, .42F * Ageing.hash(303, plate) + lip);
        return Ageing.dim(Ageing.mix(c, base, .14F), h2 > .94F ? .8F : 1);
    }

    /** Handful: a hand as long as a house, filling with green from the heel, then sunk and brown. */
    private static int hand(Patch p, double x, double y, double z, float age, int base, float h1, float h2, float h3, boolean top, float clean) {
        double s = EntropyGeometry.HANDFUL, dx = x - p.from.x, dz = z - p.from.z, along = (dx * p.way.x + dz * p.way.z) / s, across = (-dx * p.way.z + dz * p.way.x) / s;
        float wob = Ageing.ragged(x * .6, 0, z * .6) * .16F;
        int in = EntropyGeometry.hand(across, along, wob * .5F), wide = in >= 0 ? in : EntropyGeometry.hand(across, along, .035 + wob * .4F);
        if (wide < 0 || h1 < clean) return 0;
        float fill = Mth.clamp(age / EntropyGeometry.HANDFUL_FILL, 0, 1), gets = (float) EntropyGeometry.handFills(along) + wob * .8F;
        float sunk = Mth.clamp((age - EntropyGeometry.HANDFUL_SINK) / 5, 0, 1);
        // The whole of its outline is there from the first, so everyone can see where not to be.
        if (in < 0) return sunk > 0 ? h2 < .5F + sunk ? 0xFF000000 | Ageing.EARTH_D : 0 : (h1 < Mth.clamp(age / 5, 0, .92F) ? 0xFF000000 | (h2 < .3F ? Ageing.VERD_D : h2 < .75F ? Ageing.VERD : Ageing.VERD_L) : 0);
        if (sunk <= 0) {
            if (gets > fill) return 0;
            // Moss and crust, with the ground still showing through it: never a flat green shape.
            float m = Ageing.mottle(x * .8, 0, z * .8), lead = fill - gets;
            return lead < .05F ? 0xFF000000 | (h1 < .4F ? Ageing.VERD_L : Ageing.VERD) : m + h2 * .35F > .62F ? 0xFF000000 | Ageing.mix(base, h1 < .5F ? Ageing.VERD_D : Ageing.VERD, .75F) : m < .3F ? 0xFF000000 | Ageing.mix(base, Ageing.EARTH_D, .5F) : 0;
        }
        // Sunk: the light comes from one side, so one lip of it is dark and the other catches the sun.
        boolean shade = EntropyGeometry.hand(across - .03 * p.way.z, along + .03 * p.way.x, -.02) < 0, lit = EntropyGeometry.hand(across + .03 * p.way.z, along - .03 * p.way.x, -.02) < 0;
        int c = soil(x, z, y, base, Ageing.mottle(x * .6, y, z * .6), h2);
        return 0xFF000000 | Ageing.dim(Ageing.mix(base, c, .3F + .7F * sunk), shade ? .42F : lit ? 1.12F : .74F);
    }

    // ---- Drawing

    /** Lays every painted face over the block it belongs to. {@code pose} is the world's, from the camera. */
    public static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partial) {
        for (int pass = 0; pass < 2; pass++) {
            boolean paper = pass == 1;
            var out = (com.mojang.blaze3d.vertex.VertexConsumer) null;
            for (Patch p : PATCHES) {
                if (p.look == Look.PAPER != paper || p.faces.isEmpty()) continue;
                if (out == null) out = buffers.getBuffer(paper ? AgedTiles.clear() : AgedTiles.solid());
                boolean falls = p.kind == Kind.TOPPLE;
                if (falls) {
                    Vec3 foot = p.foot().subtract(camera);
                    pose.pushPose();
                    pose.rotateAround(new org.joml.Quaternionf().rotateAxis((float) EntropyNodes.topple(p.age(partial)), new org.joml.Vector3f((float) p.way.z, 0, (float) -p.way.x)), (float) foot.x, (float) foot.y, (float) foot.z);
                }
                for (Face f : p.faces) if (f.painted && f.tile >= 0 && !f.cell.gone) AgedTiles.draw(out, pose.last(), f, f.cell.pos, camera);
                if (falls) pose.popPose();
            }
        }
    }
}
