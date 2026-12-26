package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.PitPayload;
import com.jayptucker.heroesevolved.phasing.Pits;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every hole a geokinetic's stone has left in view, as this client was last told ({@link PitPayload}), and how long it has been
 * opening, open or shutting, on this client's own ticks. {@code PitArt} draws each frame from this alone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientPits {
    /** One side of a cell with ground beyond it. */
    public record Edge(Vec3 a, Vec3 b, Vec3 out) {}
    /** How long what is left of a shut hole is still drawn. */
    public static final int SETTLES = 16;

    public static final class Hole {
        public final int id;
        public int owner, due, age, wasDepth;
        public PitPayload now;
        public Pits.State state;
        /** It shut on purpose, not by itself. */
        public boolean hard;
        public List<BlockState> blocks = List.of();
        /** Its edges in order round its middle, so a line can run round them. */
        public List<Edge> rim = List.of();
        public Vec3 middle = Vec3.ZERO;
        long heard;
        Hole(int id) { this.id = id; }
        public float age(float partial) { return age + partial; }
        /** 0 to 1 of the way to opening, or to shutting. */
        public float warn(float partial) { return due <= 0 ? 1 : Mth.clamp((age + partial) / due, 0, 1); }
        private void shape() {
            List<BlockPos> cells = now.cells();
            Set<BlockPos> in = new HashSet<>(cells);
            double x = 0, y = 0, z = 0;
            for (BlockPos c : cells) { x += c.getX() + .5; y += c.getY() + 1; z += c.getZ() + .5; }
            int n = Math.max(1, cells.size());
            middle = new Vec3(x / n, y / n, z / n);
            List<Edge> edges = new ArrayList<>();
            for (BlockPos c : cells) for (Direction side : Direction.Plane.HORIZONTAL) {
                if (in.contains(c.relative(side)) || in.contains(c.relative(side).above()) || in.contains(c.relative(side).below())) continue;
                Vec3 out = new Vec3(side.getStepX(), 0, side.getStepZ()), along = new Vec3(-out.z, 0, out.x);
                Vec3 mid = new Vec3(c.getX() + .5, c.getY() + 1, c.getZ() + .5).add(out.scale(.5));
                edges.add(new Edge(mid.subtract(along.scale(.5)), mid.add(along.scale(.5)), out));
            }
            edges.sort(Comparator.comparingDouble(e -> { Vec3 m = e.a.lerp(e.b, .5).subtract(middle); return Mth.atan2(m.z, m.x); }));
            rim = edges;
            blocks = now.blocks().stream().map(Block::stateById).toList();
        }
    }
    private static final Map<Integer, Hole> HOLES = new HashMap<>();

    private ClientPits() {}

    public static void receive(PitPayload p) {
        if (p.state() < 0 || p.state() >= Pits.State.values().length || p.cells().isEmpty()) { HOLES.remove(p.id()); return; }
        Pits.State state = Pits.State.values()[p.state()];
        Hole h = HOLES.get(p.id());
        if (h == null) {
            // Put back before this client had ever seen it.
            if (state == Pits.State.SHUT) return;
            HOLES.put(p.id(), h = new Hole(p.id()));
        }
        boolean same = state == h.state;
        if (!same) { h.age = 0; h.due = p.due(); }
        // Told again while it waits: what is left, not all of it again.
        else if (state == Pits.State.SHUTTING || state == Pits.State.WARNED) h.due = h.age + p.due();
        if (state == Pits.State.SHUT) h.hard = p.due() > 0;
        boolean shape = h.now == null || h.now.cells().size() != p.cells().size();
        h.wasDepth = h.now == null ? p.depth() : h.now.depth();
        h.owner = p.owner(); h.state = state; h.now = p;
        if (shape) h.shape();
        var level = Minecraft.getInstance().level;
        h.heard = level == null ? 0 : level.getGameTime();
    }

    public static Collection<Hole> all() { return HOLES.values(); }
    public static boolean any() { return !HOLES.isEmpty(); }
    /** How many of theirs are open. */
    public static int open(int owner) { int n = 0; for (Hole h : HOLES.values()) if (h.owner == owner && h.state == Pits.State.OPEN) n++; return n; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || HOLES.isEmpty()) return;
        for (Hole h : HOLES.values()) h.age++;
        // The server says again every two seconds that an open one is still there.
        if (mc.level != null) HOLES.values().removeIf(h -> h.state == Pits.State.SHUT && h.age > SETTLES || mc.level.getGameTime() - h.heard > 200);
    }
    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) HOLES.clear(); }
}
