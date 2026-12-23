package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.RoadPayload;
import com.jayptucker.heroesevolved.redshift.Arrival;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.redshift.Road;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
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
 * Every road in view as the server tells it ({@code redshift/Road}): where its runner has been, the images standing on it
 * and, once it sets off, where their light has got to. The light's clock is the server's own ({@link RedshiftGeometry#go}),
 * so it is drawn going through a foe on the tick it strikes. What is new since the last word is filled in from the body
 * as it is drawn here, so a road always leaves their heels, never a point ahead of them or a step behind.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientRoads {
    /** An image: how far along it stands, how hard it ran, whether it burns, since when, and when it was let go (-1: it wasn't). */
    public static final class Mark {
        public final float s, force;
        public boolean burning;
        final long since;
        long left = -1;
        /** Let go because newer ones pushed it off the end, rather than sent home. */
        boolean dropped;
        /** Used up for a second of slow light. */
        boolean spent;
        Mark(float s, float force, boolean burning, long since) { this.s = s; this.force = force; this.burning = burning; this.since = since; }
        /** 0 to 1 as it comes to stand there. */
        public float in(double now) { return Mth.clamp((float) (now - since) / 4, 0, 1); }
        /** Ticks since it was let go, or -1. */
        public double left(double now) { return left < 0 ? -1 : now - left; }
        /** What is late is a Heavyweight, with a weight on their head. */
        public boolean laden() { return force > 1.05F; }
        public boolean dropped() { return dropped; }
        public boolean spent() { return spent; }
    }

    /** One step of a road, or between two. */
    public record Step(Vec3 at, Vec3 way, float yaw, float phase, float pace, float turn) {}

    public static final class Strand {
        public final int runner, id;
        private List<Road.Point> points = new ArrayList<>();
        public final List<Mark> images = new ArrayList<>();
        /** Ticks the body has been here for since the server's last word of it. */
        private final List<Vec3> ahead = new ArrayList<>();
        private float tail, tailShown;
        public boolean open;
        /** Its end stays where it was laid. */
        private boolean ends;
        private long openedAt, heard, goneAt = -1;
        private int openFor;
        /** Its light: when it sets off, how fast, why, and for whom. */
        private long lightAt = -1;
        private float v;
        public Arrival.Kind kind;
        public int foe = -1;

        // This frame's line.
        private double frame = -1;
        private double[] x = new double[64], y = new double[64], z = new double[64], s = new double[64];
        private float[] yaw = new float[64], phase = new float[64], pace = new float[64];
        private boolean[] gap = new boolean[64];
        private int n;

        Strand(int runner, int id) { this.runner = runner; this.id = id; }

        public LivingEntity body() { ClientLevel level = Minecraft.getInstance().level; return level != null && level.getEntity(runner) instanceof LivingEntity b ? b : null; }
        public boolean lit() { return lightAt >= 0; }
        /** Ticks since its light set off; below 0 it is still on its way to turning. */
        public double since(double now) { return now - lightAt; }
        /** Blocks its light has come. */
        public double come(double now) { return lightAt < 0 ? 0 : RedshiftGeometry.go(now - lightAt, v * (kind == Arrival.Kind.ALL ? 1.35F : 1)); }
        /** Ticks from its light setting off to this image getting home. */
        public double homeAt(Mark i) { return lightAt + RedshiftGeometry.when(Math.max(0, length() - i.s), v); }
        /** 1 while it is there, down to 0 as it goes; an open one comes to its end the same way. */
        public float left(double now) {
            if (goneAt >= 0) return 1 - Mth.clamp((float) (now - goneAt) / 8, 0, 1);
            return open && openFor > 0 ? Mth.clamp((float) (openedAt + openFor - now) / 20, 0, 1) : 1;
        }
        /** Ticks since it was left open. */
        public float opened(double now) { return (float) (now - openedAt); }
        /** It still belongs to whoever is laying it: its end is at their feet. */
        public boolean follows() { return !open && !ends && goneAt < 0 && (!lit() || kind == Arrival.Kind.STOP || kind == Arrival.Kind.RUN || kind == Arrival.Kind.COUNTER); }

        // ---- The line, this frame

        public double length() { return n == 0 ? points.isEmpty() ? 0 : points.getLast().s() : s[n - 1]; }
        public double tail() { return Math.max(tailShown, n == 0 ? 0 : s[0]); }
        public boolean empty() { return n < 2; }
        public Vec3 end() { return n == 0 ? Vec3.ZERO : new Vec3(x[n - 1], y[n - 1], z[n - 1]); }

        /** Works the line out for this frame, once however often it is asked. */
        public void frame(double now, float partial) {
            if (frame == now) return;
            frame = now;
            n = 0;
            for (Road.Point p : points) add(p.at(), p.s(), p.yaw(), p.phase(), p.pace(), p.gap());
            LivingEntity body = follows() ? body() : null;
            if (n == 0 || body == null) return;
            Vec3 at = body.getPosition(partial);
            // Drawn a little behind what the server has seen of them: the road ends where they are drawn.
            double best = 1.1 * 1.1, cut = -1;
            int on = -1;
            for (int i = n - 1; i > 0 && s[n - 1] - s[i] < 11; i--) {
                if (gap[i]) break;
                double dx = x[i] - x[i - 1], dy = y[i] - y[i - 1], dz = z[i] - z[i - 1];
                double k = Math.clamp(((at.x - x[i - 1]) * dx + (at.y - y[i - 1]) * dy + (at.z - z[i - 1]) * dz) / Math.max(1e-9, dx * dx + dy * dy + dz * dz), 0, 1);
                double ox = x[i - 1] + dx * k - at.x, oy = y[i - 1] + dy * k - at.y, oz = z[i - 1] + dz * k - at.z, off = ox * ox + oy * oy + oz * oz;
                if (off < best) { best = off; on = i; cut = s[i - 1] + (s[i] - s[i - 1]) * k; }
            }
            if (on > 0 && cut < s[n - 1] - .3) {
                float w = (float) ((cut - s[on - 1]) / Math.max(1e-6, s[on] - s[on - 1]));
                float yy = RedshiftGeometry.yaw(yaw[on - 1], yaw[on], w), ph = Mth.lerp(w, phase[on - 1], phase[on]), pc = Mth.lerp(w, pace[on - 1], pace[on]);
                n = on;
                if (cut - s[n - 1] > .02) add(at, cut, yy, ph, pc, false);
                return;
            }
            // Or ahead of it: on through where they have been since, to where they are.
            // (The last of them is where this tick will leave them, which is past where they are drawn.)
            for (int i = 0; i + 1 < ahead.size(); i++) join(ahead.get(i));
            join(at);
        }
        private void join(Vec3 to) {
            double dx = to.x - x[n - 1], dy = to.y - y[n - 1], dz = to.z - z[n - 1], d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < .05 || d > 12) return;
            float w = dx * dx + dz * dz > .01 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : yaw[n - 1];
            add(to, s[n - 1] + d, w, phase[n - 1] + RedshiftGeometry.stride(d), pace[n - 1], false);
        }
        private void add(Vec3 at, double along, float w, float ph, float pc, boolean g) {
            if (n == s.length) {
                int m = n * 2;
                x = java.util.Arrays.copyOf(x, m); y = java.util.Arrays.copyOf(y, m); z = java.util.Arrays.copyOf(z, m); s = java.util.Arrays.copyOf(s, m);
                yaw = java.util.Arrays.copyOf(yaw, m); phase = java.util.Arrays.copyOf(phase, m); pace = java.util.Arrays.copyOf(pace, m); gap = java.util.Arrays.copyOf(gap, m);
            }
            x[n] = at.x; y[n] = at.y; z[n] = at.z; s[n] = along; yaw[n] = w; phase[n] = ph; pace[n] = pc; gap[n++] = g;
        }

        private int before(double at) {
            int lo = 0, hi = n - 1;
            while (hi - lo > 1) { int m = lo + hi >>> 1; if (s[m] <= at) lo = m; else hi = m; }
            return lo;
        }
        public Vec3 at(double at) {
            if (n < 2) return end();
            int i = before(at);
            if (gap[i + 1]) return at >= s[i + 1] ? new Vec3(x[i + 1], y[i + 1], z[i + 1]) : new Vec3(x[i], y[i], z[i]);
            double k = Math.clamp((at - s[i]) / Math.max(1e-6, s[i + 1] - s[i]), 0, 1);
            return new Vec3(x[i] + (x[i + 1] - x[i]) * k, y[i] + (y[i + 1] - y[i]) * k, z[i] + (z[i + 1] - z[i]) * k);
        }
        /** The way it goes there. */
        public Vec3 way(double at) {
            Vec3 d = at(Math.min(length(), at + .4)).subtract(at(Math.max(s[0], at - .4)));
            if (d.lengthSqr() < 1e-6 || d.lengthSqr() > 9) return Vec3.directionFromRotation(0, n == 0 ? 0 : yaw[before(at)]);
            return d.normalize();
        }
        /** True if it was left there and taken up somewhere else, between {@code a} and {@code b} along. */
        public boolean broken(double a, double b) {
            for (int i = Math.max(1, before(a)); i < n && s[i] <= b + .02; i++) if (gap[i] && s[i] >= a - .02) return true;
            return false;
        }
        /** Whoever ran it as they were there: turned the way they went, that far into their stride and into the bend. */
        public Step step(double at) {
            if (n < 2) return new Step(end(), new Vec3(0, 0, 1), n == 0 ? 0 : yaw[0], 0, 0, 0);
            int i = before(at);
            float k = gap[i + 1] ? 0 : (float) Math.clamp((at - s[i]) / Math.max(1e-6, s[i + 1] - s[i]), 0, 1);
            Vec3 was = way(Math.max(s[0], at - .6)), will = way(Math.min(length(), at + .6)), way = way(at);
            float turn = Mth.wrapDegrees(RedshiftGeometry.yaw(will) - RedshiftGeometry.yaw(was)) * Mth.DEG_TO_RAD * .75F;
            float w = way.horizontalDistanceSqr() > .04 ? RedshiftGeometry.yaw(way) : RedshiftGeometry.yaw(yaw[i], yaw[i + 1], k);
            return new Step(at(at), way, w, Mth.lerp(k, phase[i], phase[i + 1]), Mth.lerp(k, pace[i], pace[i + 1]), Math.abs(turn) > 1.4F ? 0 : turn);
        }

        // ---- What the server says

        private void accept(RoadPayload p, long now) {
            heard = now;
            if (p.state() == RoadPayload.GONE) { if (goneAt < 0) goneAt = now; return; }
            goneAt = -1;
            ends = p.state() == RoadPayload.LEFT;
            if (p.whole()) points = new ArrayList<>(p.points());
            else if (!p.points().isEmpty()) {
                // The first is the last it had told us of: its own place in the line.
                double from = p.points().getFirst().s();
                while (!points.isEmpty() && points.getLast().s() >= from - 1e-3) points.removeLast();
                points.addAll(p.points());
            }
            tail = p.tail();
            while (points.size() > 2 && points.get(1).s() < tail - 1) points.removeFirst();
            if (points.isEmpty()) return;
            Vec3 last = points.getLast().at();
            int near = -1;
            double far = 9;
            for (int i = 0; i < ahead.size(); i++) { double d = ahead.get(i).distanceToSqr(last); if (d <= far) { far = d; near = i; } }
            if (near >= 0) ahead.subList(0, near + 1).clear(); else ahead.clear();

            boolean light = p.state() == RoadPayload.LIGHT;
            List<Mark> gone = new ArrayList<>(images);
            for (RoadPayload.Late i : p.images()) {
                Mark known = null;
                for (Mark m : images) if (m.left < 0 && Math.abs(m.s - i.s()) < .06F) { known = m; break; }
                if (known != null) { gone.remove(known); known.burning = i.burning(); }
                else images.add(new Mark(i.s(), i.force(), i.burning(), now));
            }
            LivingEntity body = body();
            var held = ClientReserves.get(runner, "redshift");
            boolean running = held != null && held.flag(RedshiftService.RUNNING) || body != null && body.isSprinting();
            boolean slow = held != null && held.flag(RedshiftService.SLOW_LIGHT) && !light;
            for (Mark m : gone) if (m.left < 0) { m.left = now; m.dropped = !ends && (running || light || slow); m.spent = slow && !ends; }
            images.sort(java.util.Comparator.comparingDouble(m -> m.s));
            if (light) { lightAt = now + p.delay(); v = p.speed(); kind = Arrival.Kind.values()[Math.clamp(p.kind(), 0, Arrival.Kind.values().length - 1)]; foe = p.ticks(); open = false; }
            if (p.state() == RoadPayload.OPEN) { if (!open) openedAt = now; open = true; openFor = (int) (now - openedAt) + p.ticks(); }
            frame = -1;
        }

        private void tick(long now) {
            tailShown = tailShown == 0 || tailShown > tail ? tail : Math.min(tail, tailShown + Math.max(.35F, (tail - tailShown) * .35F));
            images.removeIf(m -> m.left >= 0 && now - m.left > (m.spent ? 14 : m.dropped ? 8 : RedshiftGeometry.SOFT));
            LivingEntity body = follows() ? body() : null;
            if (body == null) { ahead.clear(); return; }
            Vec3 at = body.position(), was = ahead.isEmpty() ? points.isEmpty() ? null : points.getLast().at() : ahead.getLast();
            if (was == null || at.distanceToSqr(was) > .02) ahead.add(at);
            while (ahead.size() > 12) ahead.removeFirst();
        }
        private boolean over(long now) {
            if (goneAt >= 0) return now - goneAt > 9;
            if (lit()) return now - lightAt > 420;
            if (open) return now - openedAt > openFor + 40;
            var held = ClientReserves.get(runner, "redshift");
            return now - heard > (held != null && held.flag(RedshiftService.SLOW_LIGHT) ? 1200 : 120);
        }
    }

    private static final Map<Integer, Strand> ROADS = new HashMap<>();

    private ClientRoads() {}

    public static void accept(RoadPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (p.state() == RoadPayload.GONE && !ROADS.containsKey(p.road())) return;
        Strand strand = ROADS.computeIfAbsent(p.road(), id -> new Strand(p.runner(), id));
        // Words lost while its runner was out of sight: the rest waits for the next whole one.
        if (strand.points.isEmpty() && !p.whole() && !p.points().isEmpty() && p.points().getFirst().s() > .5) { strand.heard = level.getGameTime(); return; }
        strand.accept(p, level.getGameTime());
    }

    public static boolean any() { return !ROADS.isEmpty(); }
    public static Collection<Strand> all() { return ROADS.values(); }

    /** The road {@code runner} is laying now, or null. */
    public static Strand laying(int runner) {
        Strand best = null;
        for (Strand r : ROADS.values()) if (r.runner == runner && !r.open && !r.lit() && r.goneAt < 0 && (best == null || r.id > best.id)) best = r;
        return best;
    }

    /** Ticks since light last got home to {@code runner}, or -1; {@code all[0]} is how much of it has, 0 to 1. */
    public static float home(int runner, double now, float[] all) {
        float best = -1;
        for (Strand r : ROADS.values()) {
            if (r.runner != runner || !r.lit() || r.kind == Arrival.Kind.ALL) continue;
            int n = 0, home = 0;
            for (Mark m : r.images) {
                if (m.left >= 0) continue;
                n++;
                double e = now - r.homeAt(m);
                if (e < 0) continue;
                home++;
                if (best < 0 || e < best) { best = (float) e; }
            }
            if (all != null && n > 0) all[0] = home / (float) n;
        }
        return best;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ROADS.isEmpty() || mc.level == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        ROADS.values().removeIf(r -> r.over(now));
        for (Strand r : ROADS.values()) r.tick(now);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) ROADS.clear(); }

    /** Everything let go of, for previews. */
    public static void clear() { ROADS.clear(); }
}
