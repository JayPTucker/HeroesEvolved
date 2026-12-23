package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.overgrowth.Shelter;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.PlantPayload;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Grown;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.GrowthSolids;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every plant this client knows of ({@code overgrowth/Plant}), growing or just gone. The server says what a plant is and
 * how fast it is growing; each client goes on growing it alone, so a garden costs next to nothing on the wire. Drawn by
 * {@code setpiece/OvergrowthBody}, and solid to this client's own player through {@link GrowthSolids}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientPlants {
    /** How long a walking plant takes to be where it was last said to be. */
    private static final float MOVES = 6, SPRINGS = 8;

    public static final class Plant implements Grown {
        public final int id, owner, wire, seed;
        private final Kind kind;
        private final Vec3 root, dir, off;
        private final List<Vec3> path;
        private final double size, growth, rate;
        private final int state, on;
        /** How old it looks from here, or -1; and since when it has looked its age again. */
        private final float seen;
        private long shown = -1000;
        private final long told, born;
        /** Where it was before it was last told of, and since when. */
        private Plant before;
        /** When each point of a path was heard of, so a stem's end grows on instead of jumping. */
        private long lengthened;
        private int newest;
        long goneAt = -1;
        /** How it went ({@code PlantPayload}). */
        public int how;
        /** Where whoever it held was, once they can't be found. */
        private Vec3 last;

        Plant(PlantPayload p, long now) {
            id = p.id(); owner = p.owner(); wire = p.wire(); seed = p.seed(); kind = Kind.values()[Math.clamp(p.kind(), 0, Kind.values().length - 1)];
            root = p.root(); dir = p.dir(); off = p.off(); path = new ArrayList<>(p.path()); size = p.size(); growth = p.growth(); rate = p.rate(); state = p.state(); on = p.on(); seen = p.seen();
            told = now; born = now - p.lived(); newest = path.size(); lengthened = now;
        }
        private long at() { return goneAt >= 0 ? goneAt : now(); }
        private float part(float partial) { return goneAt >= 0 ? 0 : partial; }

        @Override public Kind kind() { return kind; }
        @Override public Vec3 root() { return root(0); }
        @Override public Vec3 dir() { return dir; }
        @Override public double size() { return size; }
        @Override public double growth() { return grown(0); }
        @Override public double lived() { return lived(0); }
        @Override public int seed() { return seed; }
        @Override public List<Vec3> path() { return path(0); }
        @Override public Entity on() { var level = Minecraft.getInstance().level; return on < 0 || level == null ? null : level.getEntity(on); }
        /** Only this client's own body moves itself here, and the server said whether it stands in that one's way. */
        @Override public boolean stops(Entity e) { return (wire & PlantPayload.FOE) != 0; }

        public boolean ours() { return (wire & PlantPayload.OURS) != 0; }
        public boolean held() { return on >= 0; }
        public Vec3 off() { return off; }
        public double rate() { return rate; }
        public boolean gone() { return goneAt >= 0; }
        /** Ticks since it went, or below 0. */
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        private double grown(float partial) { return Math.min(GrowthGeometry.SWOLLEN, growth + rate * (at() - told + part(partial))); }
        /** How old it looks from here, which is how it is drawn: what it is made of asks {@link #growth()}. */
        public double growth(float partial) { return seen >= 0 ? seen : grown(partial) * springs(partial); }
        /** Its light is late: it isn't what it looks like. */
        public boolean behind() { return seen >= 0; }
        public float seen() { return seen; }
        /** All of it at once, as its light catches up: 0 to 1, a little past, and back. */
        public float springs(float partial) { float t = now() - shown + partial; return t >= SPRINGS ? 1 : (float) GrowthGeometry.back(t / SPRINGS); }
        public boolean springing() { return now() - shown <= SPRINGS; }
        public float lived(float partial) { return at() - born + part(partial); }
        private double moved(float partial) { return before == null ? 1 : Math.clamp((at() - told + part(partial)) / MOVES, 0, 1); }
        /** It is on its way from where it last was: a hedge leaning over, a tree on its roots. */
        public boolean moving() { return moved(0) < 1; }
        @Override public int state() { return state; }
        /** What it stands on while somebody carries it ({@code overgrowth/GrowingOnMe}). */
        public com.jayptucker.heroesevolved.entity.HeftEntity ball() { var level = Minecraft.getInstance().level; return is(GrowthGeometry.CARRIED) && level != null && level.getEntity((int) off.x) instanceof com.jayptucker.heroesevolved.entity.HeftEntity heft ? heft : null; }
        public Vec3 root(float partial) { var ball = ball(); if (ball != null) return last = ball.middle(partial).add(0, ball.half(), 0); if (is(GrowthGeometry.CARRIED)) return last == null ? root : last; double k = moved(partial); return k >= 1 ? root : before.root.lerp(root, k); }
        public Vec3 dir(float partial) { double k = moved(partial); if (k >= 1) return dir; Vec3 v = before.dir.lerp(dir, k); return v.lengthSqr() < 1e-6 ? dir : v.normalize(); }
        public Vec3 off(float partial) { double k = moved(partial); return k >= 1 ? off : new Vec3(off.x, before.off.y + (off.y - before.off.y) * k, off.z); }
        public List<Vec3> path(float partial) {
            double k = moved(partial);
            if (k < 1 && before.path.size() == path.size()) {
                List<Vec3> out = new ArrayList<>(path.size());
                for (int i = 0; i < path.size(); i++) out.add(before.path.get(i).lerp(path.get(i), k));
                return out;
            }
            return path;
        }
        /** How much of its newest piece has grown, 0 to 1: a Runner's tip. */
        public float tip(float partial) { return newest >= path.size() ? 1 : Math.clamp((now() - lengthened + partial) / 3F, 0, 1); }
        /** The middle of whoever it holds or rides; where they last were once they are gone. */
        public Vec3 body(float partial) {
            Entity e = on();
            if (e != null) return last = e.getPosition(partial).add(0, e.getBbHeight() * .5, 0);
            return last == null ? root(partial) : last;
        }
    }

    private static final Map<Integer, Plant> PLANTS = new HashMap<>();
    private static List<Plant> standing = List.of();
    private static final Map<Integer, Long> HUNG = new HashMap<>();

    static {
        GrowthSolids.client = () -> standing;
        Shelter.client = () -> standing;
        Shelter.owner = g -> g instanceof Plant plant ? plant.owner : -1;
        GrowthSolids.planter = e -> ClientReserves.get(e.getId(), "overgrowth") != null;
    }

    private ClientPlants() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(PlantPayload p) {
        long now = now();
        Plant was = PLANTS.get(p.id());
        if ((p.wire() & PlantPayload.GONE) != 0) {
            if (was != null && !was.gone()) {
                if ((p.wire() & PlantPayload.QUIET) != 0) PLANTS.remove(p.id());
                else { was.body(0); was.goneAt = now; was.how = p.wire(); }
            }
        } else if ((p.wire() & PlantPayload.MORE) != 0) {
            if (was != null) { was.newest = was.path.size(); was.path.addAll(p.path()); was.lengthened = now; }
        } else {
            Plant plant = new Plant(p, now);
            if (was != null && !was.gone()) {
                // It carries on from where it is seen to be: a walking hedge, a tree on its roots.
                Plant from = new Plant(new PlantPayload(p.id(), 0, 0, p.kind(), 0, was.root(0), was.dir(0), 1, 0, 0, 0, 0, -1, was.off(0), was.path(0)), now);
                plant.before = from;
                plant.shown = was.behind() && !plant.behind() ? now : was.shown;
                plant.last = was.last;
            }
            PLANTS.put(p.id(), plant);
        }
        restand();
    }
    private static void restand() {
        standing = PLANTS.values().stream().filter(p -> !p.gone()).toList();
        // Who hangs from a sprung sapling, and since when.
        Map<Integer, Long> were = Map.copyOf(HUNG);
        HUNG.clear();
        for (Plant p : standing) if (p.kind == Kind.SNARE && p.held()) HUNG.put(p.on, were.getOrDefault(p.on, now()));
    }

    /**
     * Whoever a snare has caught hangs by the ankles: turned right over as the sapling springs, then swinging to a stop.
     * Called at the end of the renderer's own rotations ({@code mixin/PlantHangMixin}), as {@code SonicDazeClient.reel} is.
     */
    public static void hang(LivingEntity body, PoseStack pose, float partial, float scale) {
        if (HUNG.isEmpty()) return;
        Long at = HUNG.get(body.getId());
        if (at == null || com.jayptucker.heroesevolved.newpower.Casts.boss(body)) return;
        float t = Math.max(0, now() - at + partial), k = Math.clamp(t / 4.5F, 0, 1), over = k * k * (3 - 2 * k);
        float swing = (float) (Math.exp(-t * .045) * 24 * Math.sin(t * .34) + 2.5 * Math.sin(t * .09)) * over;
        float high = body.getBbHeight() / scale;
        // It swings from the ankles, which are where the vine has it.
        pose.translate(0, high * .9F * over, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(180 * over + swing));
        pose.translate(0, -high * .1F * over, 0);
    }

    public static Collection<Plant> all() { return PLANTS.values(); }
    public static boolean any() { return !PLANTS.isEmpty(); }
    public static Plant get(int id) { return PLANTS.get(id); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (PLANTS.isEmpty() || Minecraft.getInstance().isPaused()) return;
        if (PLANTS.values().removeIf(p -> p.gone(0) > GrowthGeometry.GONE || p.lived(0) > 24_000)) restand();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { PLANTS.clear(); restand(); } }
}
