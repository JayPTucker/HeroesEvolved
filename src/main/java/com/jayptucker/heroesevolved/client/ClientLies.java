package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mirage.LieSolids;
import com.jayptucker.heroesevolved.mirage.MirageGeometry;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
 * Every lie this client has been told ({@code mirage/Lie}), still standing or just gone. Whether it knows that it is one
 * is {@link Told#ours}: a foe's client is only ever told what the thing looks like. Drawn by {@code setpiece/MirageBody}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientLies {
    public static final class Told {
        public final int id;
        public int wire, owner, seed, state, to = -1;
        private int on = -1;
        public Shape shape;
        public Vec3 way = Vec3.ZERO;
        public LiePayload.Blocks blocks = LiePayload.NOTHING;
        private Vec3 at, atWas, atTo;
        private float yaw, yawWas, yawTo, belief, beliefWas, beliefTo;
        private int glides;
        private long born, trueAt = -1;
        long goneAt = -1;
        /** How it went ({@link LiePayload}'s flags). */
        public int how;
        /** How far it has gone as it walked, for its legs. */
        private double trod, trodWas;
        private Vec3 worn;
        /** The art's own: a model it built for this one, let go of with it. */
        public Object kept;
        public Runnable letGo;

        private Told(int id) { this.id = id; }

        public boolean ours() { return (wire & LiePayload.OURS) != 0; }
        public boolean mine() { return (wire & LiePayload.MINE) != 0; }
        public boolean is(int flag) { return MirageGeometry.is(state, flag); }
        public boolean gone() { return goneAt >= 0; }
        /** Ticks since it went, or -1. */
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        private long clock() { return goneAt >= 0 ? goneAt : now(); }
        private float part(float partial) { return goneAt >= 0 ? 0 : partial; }
        /** Ticks since it was told. */
        public float age(float partial) { return clock() - born + part(partial); }
        /** Ticks since its shadow landed, or -1 while it is false. */
        public float trueFor(float partial) { return trueAt < 0 ? -1 : clock() - trueAt + part(partial); }
        /** How sure they are of it, 0 to 3; -1 to anybody it's told to. */
        public float belief(float partial) { return beliefTo < 0 ? -1 : Mth.lerp(part(partial), beliefWas, belief); }
        public Vec3 at(float partial) { return atWas.lerp(at, part(partial)); }
        public float yaw(float partial) { return Mth.rotLerp(part(partial), yawWas, yaw); }
        public double trod(float partial) { return Mth.lerp(part(partial), trodWas, trod); }
        /** How fast it is going, in blocks a tick. */
        public double pace() { return trod - trodWas; }
        public Entity on() { var level = Minecraft.getInstance().level; return on < 0 || level == null ? null : level.getEntity(on); }
        public Entity to() { var level = Minecraft.getInstance().level; return to < 0 || level == null ? null : level.getEntity(to); }
        /** The middle of whoever wears it; where they were, once they can't be found. */
        public Vec3 body(float partial) {
            Entity e = on();
            if (e != null) return worn = e.getPosition(partial).add(0, e.getBbHeight() * .5, 0);
            return worn == null ? at(partial) : worn;
        }

        private void full(LiePayload p, boolean fresh) {
            wire = p.wire(); owner = p.owner(); shape = Shape.values()[Math.clamp(p.shape(), 0, Shape.values().length - 1)]; seed = p.seed();
            state = p.state(); on = p.on(); to = p.to(); way = p.way(); blocks = p.blocks();
            trueAt = p.trueFor() < 0 ? -1 : now() - p.trueFor();
            if (fresh) {
                born = now() - p.age();
                at = atWas = atTo = p.at(); yaw = yawWas = yawTo = p.yaw(); belief = beliefWas = beliefTo = p.belief();
            } else moved(p);
        }
        private void moved(LiePayload p) {
            if (p.at().distanceToSqr(at) > 24 * 24) at = atWas = p.at();
            atTo = p.at(); yawTo = p.yaw(); beliefTo = p.belief(); glides = 3;
            if (beliefWas < 0) belief = beliefWas = beliefTo;
        }
        private void tick() {
            atWas = at; yawWas = yaw; beliefWas = belief; trodWas = trod;
            if (gone()) return;
            if (glides > 0) { at = at.lerp(atTo, 1.0 / glides); yaw = Mth.rotLerp(1F / glides, yaw, yawTo); glides--; }
            if (beliefTo >= 0) belief += Mth.clamp(beliefTo - belief, -.12F, .12F);
            double step = MirageGeometry.flat(at, atWas);
            if (step < 4) trod += step;
        }
        /** What of it stands in anybody's way, or holds them up. */
        private List<AABB> faces() {
            List<AABB> out = new ArrayList<>();
            for (int i = 0; i < blocks.places().size(); i++) {
                BlockState s = blocks.states().get(i);
                if (!s.isAir() && s.getFluidState().isEmpty()) out.add(new AABB(blocks.corner().offset(blocks.places().get(i))));
            }
            return out;
        }
        private List<AABB> faces;
    }

    private static final Map<Integer, Told> LIES = new HashMap<>();

    static {
        LieSolids.client = (body, out) -> {
            Minecraft mc = Minecraft.getInstance();
            if (body != mc.player) return;
            for (Told l : LIES.values()) {
                if (l.gone() || l.blocks.places().isEmpty()) continue;
                boolean stops = l.is(MirageGeometry.SOLID) && !l.ours() && l.trueFor(0) >= MirageGeometry.SHADOW, holds = l.is(MirageGeometry.HOLDS) && l.ours();
                if (!stops && !holds || l.at(1).distanceToSqr(body.position()) > 24 * 24) continue;
                if (l.faces == null) l.faces = l.faces();
                LieSolids.boxes(l.faces, stops, holds, body, out);
            }
            ClientAirWalk.solids(mc.player, out);
        };
    }

    private ClientLies() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(LiePayload p) {
        Told was = LIES.get(p.id());
        if ((p.wire() & LiePayload.GONE) != 0) {
            if (was == null || was.gone()) return;
            if ((p.wire() & LiePayload.QUIET) != 0) drop(p.id());
            else { was.body(0); was.how = p.wire(); was.goneAt = now(); }
        } else if ((p.wire() & LiePayload.MOVED) != 0) {
            if (was != null && !was.gone()) was.moved(p);
        } else {
            boolean fresh = was == null || was.gone();
            if (fresh) { drop(p.id()); was = new Told(p.id()); LIES.put(p.id(), was); }
            was.full(p, fresh);
            was.faces = null;
        }
    }
    private static void drop(int id) { Told l = LIES.remove(id); if (l != null && l.letGo != null) { l.letGo.run(); l.letGo = null; } }

    public static Collection<Told> all() { return LIES.values(); }
    public static boolean any() { return !LIES.isEmpty(); }
    public static Told get(int id) { return LIES.get(id); }
    /** The one worn by this body, of any of these shapes, or null. */
    public static Told on(Entity body, Shape shape) { for (Told l : LIES.values()) if (l.shape == shape && !l.gone() && l.on == body.getId()) return l; return null; }
    /** Whatever the look rests on within {@code range}, nearest first: for Jade and the crosshair. */
    public static Told looked(Vec3 eye, Vec3 look, double range) {
        Told best = null; double least = range * range;
        for (Told l : LIES.values()) {
            if (l.gone() || l.shape.heard() || l.shape.worn() || l.shape.great() || !l.blocks.places().isEmpty()) continue;
            Vec3 at = l.at(1);
            double wide = l.shape.wide * (l.is(MirageGeometry.BIG) ? 1.9 : 1), high = l.shape == Shape.GIANT ? MirageGeometry.tall(l.state) * MirageGeometry.shown(l.belief(1)) : l.shape.high * (l.is(MirageGeometry.BIG) ? 1.9 : 1);
            var hit = AABB.ofSize(at.add(0, high * .5, 0), wide, high, wide).clip(eye, eye.add(look.scale(range)));
            if (hit.isPresent() && hit.get().distanceToSqr(eye) < least) { least = hit.get().distanceToSqr(eye); best = l; }
        }
        return best;
    }
    private static final Map<Boolean, net.minecraft.world.entity.LivingEntity> NAMED = new HashMap<>();
    private static net.minecraft.world.entity.LivingEntity whole;
    /** Something to read a name off, for what the look rests on: a wolf or a cow to a stranger, "A lie" to its own side. Never in the world. Null for what has no name. */
    public static net.minecraft.world.entity.LivingEntity named(Vec3 eye, Vec3 look, double range) {
        Told l = looked(eye, look, range);
        var level = Minecraft.getInstance().level;
        if (l == null || level == null) return null;
        boolean cattle = l.shape == Shape.CATTLE;
        if (!l.ours() && !cattle && l.shape != Shape.WOLF) return null;
        if (whole != null && whole.level() != level || !NAMED.isEmpty() && NAMED.values().iterator().next().level() != level) { NAMED.clear(); whole = null; }
        if (l.ours()) {
            if (whole == null && (whole = net.minecraft.world.entity.EntityType.WOLF.create(level)) != null) whole.setCustomName(net.minecraft.network.chat.Component.translatable("mirage.heroesevolved.a_lie"));
            if (whole != null) whole.setPos(l.at(1));
            return whole;
        }
        var beast = NAMED.computeIfAbsent(cattle, cow -> cow ? net.minecraft.world.entity.EntityType.COW.create(level) : net.minecraft.world.entity.EntityType.WOLF.create(level));
        if (beast != null) beast.setPos(l.at(1));
        return beast;
    }
    /** The false block at a place, or null. */
    public static BlockState shown(BlockPos at) {
        for (Told l : LIES.values()) if (!l.gone()) for (int i = 0; i < l.blocks.places().size(); i++) if (l.blocks.corner().offset(l.blocks.places().get(i)).equals(at)) return l.blocks.states().get(i);
        return null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (LIES.isEmpty() || Minecraft.getInstance().isPaused()) return;
        for (Told l : LIES.values()) l.tick();
        for (Told l : List.copyOf(LIES.values())) if (l.gone(0) > MirageGeometry.GONE || l.age(0) > 24_000) drop(l.id);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) for (int id : List.copyOf(LIES.keySet())) drop(id); }
}
