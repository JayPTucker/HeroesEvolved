package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SeamPayload;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Every Worldwalker's seam this client knows of ({@code worldwalking/Seams}), open or just gone: where it is, how open, and
 * whose old land is behind it. The rim is drawn by {@code setpiece/WorldwalkingBody}, the land by {@code setpiece/OldLandView}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientSeams {
    /** How long one that has gone is still drawn: the panes of its edges falling. */
    public static final int GONE = 24;

    public static final class Seam {
        public final int id, land, shard, life, follow, seed, flags;
        private final Vec3 at, began;
        /** Which way it runs; one held across a body turns with them, as {@link #at} is asked. */
        public Vec3 along;
        public final float length, width;
        final long born;
        long shutAt = Long.MAX_VALUE;
        public boolean slam;
        private Vec3 last;
        /** Where it was when it was last drawn along (an Aurora has hold of its shard), and since when. */
        private Vec3 slid;
        private long slidAt;

        Seam(SeamPayload p, long now) {
            id = p.id(); land = p.land(); at = p.at(); along = p.along().normalize(); length = p.length(); width = p.width(); flags = p.flags(); shard = p.shard();
            life = p.life(); follow = p.follow(); seed = p.seed(); born = now - p.age(); last = p.at(); began = along;
        }
        public boolean flat() { return (flags & SeamPayload.FLAT) != 0; }
        public boolean door() { return (flags & SeamPayload.DOOR) != 0; }
        /** Held along the blade across its bearer, where they look. */
        public boolean guard() { return (flags & SeamPayload.GUARD) != 0; }
        /** Going round its bearer, whole ring and all. */
        public boolean ring() { return (flags & SeamPayload.RING) != 0; }
        public boolean shardless() { return (flags & SeamPayload.SHARDLESS) != 0; }
        public boolean shut() { return shutAt != Long.MAX_VALUE; }
        public float age(float partial) { return now() - born + partial; }
        /** Ticks since it went, or below 0. */
        public float gone(float partial) { return shut() ? now() - shutAt + partial : -1; }
        /** How open it is, 0 to 1. */
        public float open(float partial) {
            float in = ease(age(partial) / WorldwalkingGeometry.OPENS);
            return shut() ? in * (1 - ease(gone(partial) / WorldwalkingGeometry.SLAMS)) : in;
        }
        public Vec3 at(float partial) {
            if (follow < 0) return slid == null ? at : slid.lerp(at, Mth.clamp((now() - slidAt + partial) / 2, 0, 1));
            var level = Minecraft.getInstance().level;
            Entity body = level == null ? null : level.getEntity(follow);
            if (guard() && body instanceof net.minecraft.world.entity.LivingEntity living) {
                if (shut()) return last;
                Vec3 look = body.getViewVector(partial);
                along = WorldwalkingGeometry.guardAlong(look, living.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
                return last = WorldwalkingGeometry.guardAt(body.getEyePosition(partial), look);
            }
            if (ring()) {
                if (body == null) return last;
                float age = age(partial);
                along = WorldwalkingGeometry.ring(began, age);
                return last = body.getPosition(partial).add(WorldwalkingGeometry.ring(at, age));
            }
            return body == null ? last : (last = body.getPosition(partial).add(0, body.getBbHeight() * .55, 0).add(at));
        }
    }

    private static final Map<Integer, Seam> SEAMS = new HashMap<>();

    private ClientSeams() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }
    private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    public static void accept(SeamPayload p) {
        if ((p.flags() & SeamPayload.SHUT) != 0) {
            Seam s = SEAMS.get(p.id());
            if (s != null && !s.shut()) { s.shutAt = now(); s.slam = (p.flags() & SeamPayload.SLAM) != 0; }
            return;
        }
        Seam was = SEAMS.get(p.id()), seam = new Seam(p, now());
        if (was != null && !was.shut() && was.follow < 0 && seam.follow < 0) { seam.slid = was.at(0); seam.slidAt = now(); }
        SEAMS.put(p.id(), seam);
    }

    public static Collection<Seam> all() { return SEAMS.values(); }
    public static boolean any() { return !SEAMS.isEmpty(); }
    public static Seam get(int id) { return SEAMS.get(id); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (SEAMS.isEmpty() || Minecraft.getInstance().isPaused()) return;
        // One whose end was never heard of (its bearer left, or it was out of range) goes a little after its time.
        SEAMS.values().removeIf(s -> s.gone(0) > GONE || s.age(0) > s.life + 220);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) SEAMS.clear(); }
}
