package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.ClientShade;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.shade.Crawl;
import com.jayptucker.heroesevolved.shade.Dusk;
import com.jayptucker.heroesevolved.shade.Lights;
import com.jayptucker.heroesevolved.shade.Marks;
import com.jayptucker.heroesevolved.shade.ShadeGeometry;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.shade.Shadows;
import com.jayptucker.heroesevolved.shade.Under;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.ShadeShapes.*;

/**
 * What lasts as long as the server says it does. Every shadow near a Shade is the body's real one, thrown by the light that
 * is really on it ({@link Shadows}, {@link ShadeOutline}), so touching the tip of a shadow is something a player can see.
 * The Shade's own are the gauge: one for each still at home, fanned round their feet, and each a moment ahead of them. Then
 * those with nobody in them (someone gone under, one sent ahead, one that ran off), the dusk that has been drawn in, and
 * the hands closed over lamps. The one-shot pieces are {@link ShadeArt}'s, and are laid here in their place: flat things
 * first, standing ones over them, far before near.
 */
public final class ShadeBody {
    /** How many ticks ahead of its owner a Shade's shadow is. */
    static final float LEAD = 2.6F;
    /** Turn, length and number of each shadow of the fan. Only the first is where the light says. */
    private static final double[][] FAN = {{0, 1, 0}, {2.4, .95, 1}, {-1.35, 1, 2}, {1.35, .9, 3}, {-2.4, 1.45, 4}, {3.05, 1.35, 5}, {.7, .75, 6}, {-.65, .95, 7}};
    private static final double SEEN = 56;

    /** The light on one body, eased: a covered lamp lets go of a shadow, a new one swings it round. */
    static final class Thrown {
        final int id;
        double angle, cot = 1, spread, strong, angleWas, cotWas, spreadWas, strongWas;
        /** Where the shadow starts, from the body's own feet: nothing, unless it is in the air. */
        Vec3 off = Vec3.ZERO, offWas = Vec3.ZERO;
        /** Drawn at all, and folded into one. */
        float in, inWas, fold, foldWas;
        long wanted;
        boolean set;
        Thrown(int id) { this.id = id; }
        Vec3 along(float p) { double a = angleWas + Mth.wrapDegrees((float) Math.toDegrees(angle - angleWas)) * Mth.DEG_TO_RAD * p; return new Vec3(Math.cos(a), 0, Math.sin(a)); }
        double cot(float p) { return mixN(cotWas, cot, p); }
        double strong(float p) { return mixN(strongWas, strong, p); }
        float in(float p) { return Mth.lerp(p, inWas, in); }

        boolean tick(LivingEntity e, long now) {
            Shadows.Fall fall = Shadows.fall(e);
            Shadows.Light light = fall.light();
            Vec3 away = light.away(e.position());
            double h = Math.max(.3, e.getBbHeight()), a = Math.atan2(away.z, away.x), length = light.length(fall.foot(), h) / h;
            double wide = light.lamp() == null ? 0 : 1 / Math.max(1.4, Math.hypot(e.getX() - light.lamp().x, e.getZ() - light.lamp().z)), k = set ? .24 : 1;
            angleWas = angle; cotWas = cot; spreadWas = spread; strongWas = strong; offWas = off; inWas = in; foldWas = fold;
            angle += Math.toRadians(Mth.wrapDegrees((float) Math.toDegrees(a - angle))) * k;
            cot += (length - cot) * k; spread += (wide - spread) * k; strong += (light.strong() - strong) * (set ? .2 : 1);
            Vec3 to = fall.foot().subtract(e.position());
            // On the ground the feet are the feet; only a flyer's is somewhere else.
            off = e.onGround() || to.lengthSqr() < .4 ? new Vec3(0, to.y, 0) : off.lerp(to, set ? .5 : 1);
            fold = Math.clamp(fold + (e.isCrouching() ? .2F : -.14F), 0, 1);
            in = Math.clamp(in + (now - wanted <= 3 ? .14F : -.14F), 0, 1);
            if (!set) { set = true; angleWas = angle; cotWas = cot; spreadWas = spread; strongWas = strong; offWas = off; }
            return in > 0 || now - wanted <= 3;
        }
    }
    /** A shadow with nobody standing in it: where it is, which way it goes and how fast. */
    private static final class Loner {
        Vec3 at, was, heading = new Vec3(1, 0, 0);
        double speed, lit = 1, glare = 1;
        long wanted;
        Loner(Vec3 at) { this.at = was = at; }
        void tick(ClientLevel level, Vec3 now, Direction face) {
            was = at; at = now;
            Vec3 n = normal(face), went = at.subtract(was);
            went = went.subtract(n.scale(went.dot(n)));
            double far = went.length();
            speed += (Math.min(1, far / .4) - speed) * .3;
            if (far > .01) { Vec3 to = heading.lerp(went.normalize(), .35); heading = to.lengthSqr() < 1e-4 ? went.normalize() : to.normalize(); }
            heading = heading.subtract(n.scale(heading.dot(n)));
            if (heading.lengthSqr() < 1e-4) heading = Math.abs(n.y) > .5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            heading = heading.normalize();
            lit += ((Shadows.lit(level, at.add(n.scale(.08))) ? 1 : 0) - lit) * .25;
            glare += ((Shadows.glares(level, at) ? 2 : 1) - glare) * .25;
        }
    }

    private static final Map<Integer, Thrown> THROWN = new HashMap<>();
    private static final Map<Integer, Loner> LONERS = new HashMap<>();
    /** How far the shadow of a body has stood up in its place, and before this tick. */
    private static final Map<Integer, float[]> STOOD = new HashMap<>();
    private static List<Vec3> aim = List.of();
    private static boolean touches;
    private static float aimed, aimedWas;

    private ShadeBody() {}

    private static Vec3 normal(Direction d) { return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()); }

    public static void clear() { THROWN.clear(); LONERS.clear(); STOOD.clear(); aim = List.of(); aimed = aimedWas = 0; ShadeBeneath.clear(); ShadeOutline.begin(); }

    /** How far {@code body}'s shadow has got up and its owner lain down, 0 to 1. */
    public static float stood(int body, float partial) { float[] s = STOOD.isEmpty() ? null : STOOD.get(body); return s == null ? 0 : (float) smooth(0, 1, Mth.lerp(partial, s[1], s[0])); }

    /** Vanilla's round shadow is not wanted under {@code e}: its real one is drawn, or it hasn't one. */
    public static boolean throwsItsOwn(Entity e) {
        if (!live()) return false;
        int id = e.getId();
        if (Under.is(e) || stood(id, 1) > .1F || ClientShade.marked(id, Marks.PARTED, 1) > .4F || ClientShade.marked(id, Marks.SHELTERED, 1) > .4F) return true;
        Thrown t = THROWN.get(id);
        return t != null && t.in > .5F;
    }

    static boolean live() { return ClientReserves.any("shade") || ClientShade.any() || !LONERS.isEmpty() || !THROWN.isEmpty() && THROWN.values().stream().anyMatch(t -> t.in > 0) || !Lights.none() || !Dusk.none(); }

    // ---- A tick at a time

    public static void tick(ClientLevel level) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null || !live()) { if (!THROWN.isEmpty()) THROWN.clear(); return; }
        long now = level.getGameTime();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        List<LivingEntity> shades = new ArrayList<>();
        for (Held h : ClientReserves.of("shade")) if (level.getEntity(h.entity) instanceof LivingEntity b && b.isAlive() && !b.isSpectator()) {
            float[] s = STOOD.get(h.entity);
            if (s != null || h.surging()) {
                if (s == null) STOOD.put(h.entity, s = new float[2]);
                s[1] = s[0]; s[0] = Math.clamp(s[0] + (h.surging() ? 1F / ShadeGeometry.STANDS_UP : -.16F), 0, 1);
                if (s[0] <= 0 && s[1] <= 0) STOOD.remove(h.entity);
            }
            if (b.position().distanceToSqr(eye) < SEEN * SEEN) shades.add(b);
        }
        STOOD.keySet().removeIf(id -> ClientReserves.get(id, "shade") == null);
        // Whose shadow is worth drawing: the Shades', whoever is near one, and whoever has been taken hold of.
        for (LivingEntity s : shades) want(s, now);
        boolean below = self != null && ClientShade.down(1) > 0;
        List<LivingEntity> near = new ArrayList<>();
        for (LivingEntity s : shades) if (s.position().distanceToSqr(eye) < 40 * 40)
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(s.position(), 40, 16, 40), e -> casts(e) && !shades.contains(e) && !near.contains(e))) near.add(e);
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        int most = below ? 20 : 10;
        for (int i = 0; i < near.size() && i < most; i++) want(near.get(i), now);
        for (ClientShade.Mark m : ClientShade.marks()) if ((m.what == Marks.GRIPPED || m.what == Marks.ARMED || m.what == Marks.LOOSE) && level.getEntity(m.body) instanceof LivingEntity e && e.position().distanceToSqr(eye) < SEEN * SEEN) want(e, now);
        THROWN.values().removeIf(t -> !(level.getEntity(t.id) instanceof LivingEntity e) || !e.isAlive() && e.deathTime > 12 || !t.tick(e, now));

        for (Under.State s : Under.client()) if (level.getEntity(s.body) instanceof Player p && Under.lying(p) && s.mode != Under.Mode.RIDE) loner(level, s.body, Crawl.spot(p.position(), s.face), s.face, now);
        for (ClientShade.Mark m : ClientShade.marks()) {
            if (m.what == Marks.RUNAWAY) loner(level, -m.body - 1, m.shown, Direction.UP, now);
            else if (m.what == Marks.SCOUT) loner(level, -m.body - 100_000_001, m.shown, Direction.from3DDataValue((int) m.value), now);
        }
        LONERS.values().removeIf(l -> now - l.wanted > 1);
        aim(level, self, now);
        ShadeBeneath.tick(level, self);
    }
    private static boolean casts(LivingEntity e) { return e.isAlive() && !e.isInvisible() && !e.isSpectator() && !(e instanceof ArmorStand) && !Under.is(e); }
    private static void want(LivingEntity e, long now) { THROWN.computeIfAbsent(e.getId(), Thrown::new).wanted = now; }
    private static void loner(ClientLevel level, int key, Vec3 at, Direction face, long now) {
        Loner l = LONERS.computeIfAbsent(key, k -> new Loner(at));
        if (l.at.distanceToSqr(at) > 100) l.at = at;
        l.tick(level, at, face); l.wanted = now;
    }

    /** For the Shade alone: how much light lies between them and whoever they look at, a mark a block, and whether they can get there. */
    private static void aim(ClientLevel level, LocalPlayer self, long now) {
        aimedWas = aimed;
        Held held = ClientReserves.get(self.getId(), "shade");
        boolean may = held != null && !held.surging() && !held.spent() && !Under.is(self) && !held.flag(ShadeService.WAITING);
        if (now % 4 == 0) {
            aim = List.of(); touches = false;
            LivingEntity to = may ? looked(level, self) : null;
            if (to != null) {
                int lv = ClientShade.level();
                double weight = Shadows.weight(level, false), stretch = Shadows.stretch(self, lv);
                Shadows.Way way = Shadows.reach(self, to, lv, stretch, weight);
                touches = way != null;
                if (way == null) way = Shadows.toward(self, Shadows.fall(to).foot(), lv, stretch, weight, ShadeGeometry.DARK);
                List<Vec3> out = new ArrayList<>();
                List<Vec3> pts = way.points();
                double since = .5;
                for (int i = 1; i < pts.size(); i++) {
                    since += pts.get(i).distanceTo(pts.get(i - 1));
                    if (Shadows.lit(level, pts.get(i)) && since >= 1) { out.add(pts.get(i)); since = 0; }
                }
                if (touches) out.add(way.end());
                aim = out;
            }
        }
        aimed = Math.clamp(aimed + (may && !aim.isEmpty() ? .2F : -.2F), 0, 1);
    }
    private static LivingEntity looked(ClientLevel level, LocalPlayer self) {
        Vec3 eye = self.getEyePosition(), look = self.getLookAngle();
        LivingEntity best = null;
        double most = .97;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(30), e -> e != self && casts(e) && !(e instanceof Player o && Allies.allied(self, o)))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double on = to.normalize().dot(look) + Math.min(.02, .06 / Math.max(1, to.length()));
            if (on > most && self.hasLineOfSight(e)) { most = on; best = e; }
        }
        return best;
    }

    // ---- Before anything is drawn

    /** Takes the outlines this frame needs. Called outside the passes, because a renderer may draw as it goes. */
    static void prepare(Canvas c) {
        ShadeOutline.begin();
        if (!live()) return;
        float p = c.partial;
        for (Thrown t : THROWN.values()) if (t.in(p) > 0 && c.level.getEntity(t.id) instanceof LivingEntity e) ShadeOutline.take(e, p, ClientReserves.get(t.id, "shade") != null ? LEAD : 0);
        for (Under.State s : Under.client()) if (c.level.getEntity(s.body) instanceof LivingEntity e) ShadeOutline.take(e, p);
        for (ClientShade.Mark m : ClientShade.marks()) if ((m.what == Marks.DOUBLE || m.what == Marks.LOOSE || m.what == Marks.RUNAWAY) && c.level.getEntity(m.body) instanceof LivingEntity e) ShadeOutline.take(e, p);
        for (int id : SetPieceClient.riding("SHADE_")) if (c.level.getEntity(id) instanceof LivingEntity e) ShadeOutline.take(e, p);
        ClientLevel level = c.level;
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null && eyes(self, p) > 0) for (LivingEntity e : eyed(level, self)) ShadeOutline.take(e, p);
    }

    // ---- Drawing

    /** What a body throws on the ground now, in the world: for the holes in the light, seen from beneath. */
    record Laid(List<double[]> polys, Fallen on, double long_) {}
    static Laid laid(Canvas c, Thrown t, LivingEntity e, ShadeOutline.Cast cast) {
        Vec3 along = t.along(c.partial), foot = foot(t, e, c.partial);
        double cot = t.cot(c.partial), most = 17;
        Active sun = ShadeArt.sunk(e.position());
        if (sun != null && sun.entity() != t.id) {
            // Low Sun: whatever the light was, it lies behind them now, and their shadow runs in under the hand.
            double age = sun.age(c.partial), k = smooth(6, 50, age) * (1 - smooth(ShadeGeometry.LOW_SUN_HEAP - 2, ShadeGeometry.LOW_SUN_HEAP + 12, age));
            Vec3 to = ShadeArt.underPalm(sun).subtract(foot);
            double a = Math.atan2(along.z, along.x), b = Math.atan2(to.z, to.x), turn = a + Mth.wrapDegrees((float) Math.toDegrees(b - a)) * Mth.DEG_TO_RAD * smooth(0, .7, k);
            along = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            cot = mixN(cot, Math.max(.6, (Math.hypot(to.x, to.z) + .3) / Math.max(.4, cast.top)), k); most = 26;
        }
        Active falls = SetPieceClient.boundTo(Piece.SHADE_FALLS_DOWN, t.id);
        // Falls First: the shadow goes down before the one who casts it.
        if (falls != null) cot = Math.max(.2, cot * (1 - .85 * smooth(0, 9, falls.age(c.partial)) * (1 - smooth(30, 40, falls.age(c.partial)))));
        double far = Math.min(most, cast.top * cot + 1.2);
        return new Laid(cast.thrown(along, cot, mixN(t.spreadWas, t.spread, c.partial), most), new Fallen(c, foot, along, 1 / cot, far), far);
    }
    static Vec3 foot(Thrown t, LivingEntity e, float p) { return e.getPosition(p).add(t.offWas.lerp(t.off, p)); }
    static Iterable<Thrown> thrown() { return THROWN.values(); }

    static void drawLive(Canvas c) {
        boolean live = live();
        if (c.soft()) {
            boolean below = ClientShade.down(c.partial) > .5F && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (live && !below) { dusks(c); TogetherArt.shade(c); shadows(c); loners(c); lamps(c); aiming(c); }
            else if (live) ShadeBeneath.edges(c);
            ShadeArt.flush(c, true);
            if (live && !below) standing(c);
            ShadeArt.flush(c, false);
            if (live) ShadeBeneath.arms(c);
        } else if (c.glow() && live) glows(c);
    }

    private static double step(Canvas c, Vec3 at) { return Math.clamp(Math.sqrt(at.distanceToSqr(c.cx, c.cy, c.cz)) * .005, .06, .2); }

    private static void shadows(Canvas c) {
        float p = c.partial;
        boolean pack = EffectShaders.pack();
        for (Thrown t : THROWN.values()) {
            if (t.in(p) <= .01F || !(c.level.getEntity(t.id) instanceof LivingEntity e)) continue;
            Held h = ClientReserves.get(t.id, "shade");
            ShadeOutline.Cast cast = ShadeOutline.taken(t.id, h != null);
            if (cast == null || cast.empty()) continue;
            double a = t.in(p) * (1 - ClientShade.marked(t.id, Marks.PARTED, p)) * (1 - ClientShade.marked(t.id, Marks.SHELTERED, p)) * (1 - ClientShade.marked(t.id, Marks.LOOSE, p));
            if (a <= .01) continue;
            if (h != null) { if (!pounce(c, t, e)) fan(c, t, e, h, cast, a, pack); continue; }
            double strong = t.strong(p);
            float hot = Math.max(ClientShade.marked(t.id, Marks.GRIPPED, p), ShadeArt.hot(t.id, p));
            Active sun = ShadeArt.sunk(e.position());
            if (sun != null) { hot = Math.max(hot, (float) (.85 * bump(sun.age(p), 14, 50, ShadeGeometry.LOW_SUN_HEAP, ShadeGeometry.LOW_SUN_HEAP + 10))); strong = Math.max(strong, .8 * hot); }
            ClientShade.Mark eaten = ClientShade.mark(t.id, Marks.HOLED);
            if (eaten != null && eaten.in(p) <= .01F) eaten = null;
            if (eaten == null && (pack && hot <= .01F || strong * a <= .02 && hot <= .01F)) continue;
            Laid l = laid(c, t, e, cast);
            Rows rows = less(l.polys, eaten == null ? null : holes(l.long_, eaten, p), step(c, l.on.foot), 110);
            if (eaten != null) { rot(c, l.polys, l.on, l.long_, eaten, p, a); if (pack && hot <= .01F) continue; }
            boolean lamp = t.spread > .01;
            double fades = lamp ? 15 : 60, plain = a * strong * (c.daylight > .7 ? .5 : lamp ? .72 : .5);
            if (hot > .01F) {
                double k = hot, lit = Math.max(.45, strong);
                for (int s = -1; s <= 1; s += 2) fill(c, rows, l.on, MOON, null, null, (u, v) -> 1 - smooth(5, 12, v), .8 * k * lit * a, s * .06, -.04, 9);
                fill(c, rows, l.on, INK, null, null, (u, v) -> 1 - smooth(8, 15, v), mixN(plain, .93 * a, k), 0, 0, 9);
            } else fill(c, rows, l.on, PLAIN, null, null, lamp ? (u, v) -> 1 - smooth(fades * .45, fades, v) : null, plain, 0, 0, 9);
        }
    }

    /** Moth-Eaten ({@code entropy/MothEaten}): where rot has gone through a shadow, from the feet as far as it has run. None in one it only goes by. */
    private static List<double[]> holes(double length, ClientShade.Mark eaten, float p) {
        if (eaten.value <= 0) return null;
        List<double[]> out = new ArrayList<>();
        float run = ran(eaten, p);
        for (int i = 0; i < 11; i++) {
            double at = .1 + .84 * (i + .5) / 11, r = (.07 + .12 * Canvas.hash(eaten.body, i)) * smooth(0, .2, run - at) * eaten.in(p) * Math.clamp(length / 2, .7, 1.6), u = (Canvas.hash(eaten.body + 3, i) - .5) * .62, v = at * length;
            if (r < .02) continue;
            double[] q = new double[14];
            for (int j = 0; j < 7; j++) { double g = j * TAU / 7 + i, w = r * (.72 + .56 * Canvas.hash(eaten.body + i, j)); q[j * 2] = u + w * Math.cos(g); q[j * 2 + 1] = v + w * 1.25 * Math.sin(g); }
            out.add(q);
        }
        return out.isEmpty() ? null : out;
    }
    private static float ran(ClientShade.Mark eaten, float p) { return Math.abs(eaten.eased(p)); }
    /** The green front of it, with rust behind: on a friend's shadow this is all there is to see. */
    private static void rot(Canvas c, List<double[]> polys, Lay lay, double length, ClientShade.Mark eaten, float p, double a) {
        double at = ran(eaten, p) * length, k = eaten.in(p) * a * .9;
        Rows rows = rows(polys, .07, 150);
        if (at < length - .02) fill(c, rows, lay, EntropyShapes.VERD_L, EntropyShapes.RUST, (u, v) -> smooth(.06, .5, at - v), (u, v) -> bump(v + .13 * Math.sin(u * 17 + eaten.body), at - .8, at - .2, at, at + .07), k, 0, 0, .12);
        // Round each hole it stays, a rim of rust.
        List<double[]> holes = holes(length, eaten, p);
        if (holes == null) return;
        List<double[]> rims = new ArrayList<>();
        for (double[] q : holes) {
            double u = 0, v = 0;
            for (int i = 0; i < q.length; i += 2) { u += q[i] * 2 / q.length; v += q[i + 1] * 2 / q.length; }
            double[] o = new double[q.length];
            for (int i = 0; i < q.length; i += 2) { o[i] = u + (q[i] - u) * 1.32; o[i + 1] = v + (q[i + 1] - v) * 1.32; }
            rims.add(o);
        }
        fill(c, less(rims, holes, .07, 150), lay, EntropyShapes.RUST_L, .62 * eaten.in(p));
    }

    /** Coming down with Underhand: what they throw on the ground is an open hand, growing. */
    private static boolean pounce(Canvas c, Thrown t, LivingEntity e) {
        if (ClientArmPoseState.get(t.id) != ArmPose.SHADE_POUNCE || e.onGround()) return false;
        Vec3 at = foot(t, e, c.partial);
        double high = e.getPosition(c.partial).y - at.y, big = mixN(2.5, .8, smooth(1, 14, high)), k = smooth(0, 5, ClientArmPoseState.ageTicks(t.id));
        ink(c, handRows(.9, 1, 1, 0), (u, v, o) -> { double x = u * big, z = (v - .5) * big; ground(c, at).at(x, z, o); }, new Ink().a(k).rim(.9).deep((u, v) -> .8 - .5 * Math.hypot(u, v - .5)));
        return true;
    }

    /** The Shade's own: as many as are at home, and in the dark only their edges. */
    private static void fan(Canvas c, Thrown t, LivingEntity e, Held h, ShadeOutline.Cast cast, double a, boolean pack) {
        float p = c.partial;
        Under.State s = Under.of(e);
        if (s != null) {
            if (Under.lying(e)) return;
            float k = Math.clamp((c.level.getGameTime() - s.modeAt + p) / (s.mode == Under.Mode.RISE ? Math.max(1, s.ticks) : ShadeGeometry.DROP), 0, 1);
            a *= s.mode == Under.Mode.RISE ? k : 1 - k;
        }
        a *= 1 - stood(t.id, p);
        float owl = h.eased(ShadeService.GLIDING, p);
        if (owl > .02F) { Vec3 at = foot(t, e, p); wings(c, owl, ground(c, at, side(yaw(e, p)), yaw(e, p)), .85 * owl, .7); a *= 1 - owl; }
        if (a <= .01) return;
        boolean self = e == Minecraft.getInstance().player;
        double strong = t.strong(p), lit = smooth(.05, .4, strong), fold = Mth.lerp(p, t.foldWas, t.fold), time = c.time();
        double base = Math.atan2(t.along(p).z, t.along(p).x), cot = t.cot(p), dist = Math.sqrt(e.distanceToSqr(c.cx, c.cy, c.cz));
        Vec3 foot = foot(t, e, p);
        int up = h.growth >= 3 && fold < .5 && !e.isSprinting() ? 2 : 0, n = Math.min(FAN.length, Mth.ceil(h.shown - .02F));
        for (int j = Math.min(n, FAN.length - up) - 1; j >= 0; j--) {
            if (pack && j == 0 && lit > .4) continue;
            double here = Math.clamp(h.shown - j, 0, 1) * a, sway = j == 0 ? 0 : .1 * Math.sin(time * .05 + j * 2);
            double angle = base + (FAN[j][0] + sway) * (1 - fold), slope = j == 0 ? cot : mixN(Math.clamp(cot, .55, 1.35) * FAN[j][1] * (h.growth >= 2 ? 1.25 : 1), cot, fold);
            // One that has just been sent, or is just home, is further out than it lies.
            Vec3 along = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double away = 1 - Math.clamp(h.shown - j, 0, 1);
            Fallen on = new Fallen(c, foot, along, 1 / slope, Math.min(17, cast.top * slope + 1.2 + 3 * away));
            List<double[]> polys = cast.thrown(along, slope, j == 0 ? t.spread : 0, 17);
            ClientShade.Mark eaten = ClientShade.mark(t.id, Marks.HOLED);
            boolean rots = eaten != null && eaten.in(p) > .01F;
            double length = Math.min(17, cast.top * slope);
            Rows rows = less(polys, rots ? holes(length, eaten, p) : null, step(c, foot), 110);
            Lay lay = away > .01 ? (u, v, o) -> on.at(u, v + 2.4 * away * away, o) : on;
            Ink ink = new Ink().a(here).w(.055).light(.75, -.65).deep((u, v) -> .1 + .6 * smooth(.6, 4, v));
            if (dist > 14) ink.cheap();
            if (j > 0 && fold > .9) continue;
            if (lit > .5) ink(c, rows, lay, ink.rim(j == 0 ? .8 : .72));
            // In the dark there is no telling one shadow from the rest of it: a hint of an edge, for the one who owns it.
            else edge(c, cast.thrown(along, slope, 0, 17), lay, here * mixN(self ? .3 : .1, .7, lit), here * mixN(.3, .9, lit), step(c, foot));
            if (rots && j == 0) rot(c, polys, lay, length, eaten, p, here);
        }
    }
    /** Nothing but the moonlit side of a shape, and hardly any body. */
    static void edge(Canvas c, List<double[]> polys, Lay lay, double rim, double body, double step) {
        if (rim > .01) fill(c, less(move(polys, .05, -.045, 1, 0), polys, step, 110), lay, MOON, rim);
        if (body > .01) fill(c, rows(polys, step), lay, INK, body);
    }

    /** What lies flat on whatever {@code face} of the world {@code at} is on, with its head along {@code heading}. */
    private static Lay flat(Canvas c, Vec3 at, Direction face, Vec3 heading) {
        Vec3 n = normal(face), across = n.cross(heading);
        return face == Direction.UP ? ground(c, at, across, heading) : plane(at.add(n.scale(.02 + .0016 * at.distanceTo(c.camera()))), across, heading);
    }

    private static void loners(Canvas c) {
        float p = c.partial;
        double time = c.time();
        LocalPlayer self = Minecraft.getInstance().player;
        for (Under.State s : Under.client()) {
            if (!(c.level.getEntity(s.body) instanceof Player body)) continue;
            ShadeOutline.Cast cast = ShadeOutline.taken(s.body, false);
            if (s.mode == Under.Mode.RIDE) { passenger(c, s, body, cast); continue; }
            Loner l = LONERS.get(s.body);
            if (l == null || !Under.lying(body)) continue;
            Vec3 at = l.was.lerp(l.at, p);
            if (at.distanceToSqr(c.cx, c.cy, c.cz) > SEEN * SEEN) continue;
            float yaw = Mth.rotLerp(p, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
            List<double[]> polys = cast == null || cast.empty() ? person(2.7, 2.7, .1, .1) : cast.standing(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), 1);
            Lay on = flat(c, at, s.face, l.heading);
            double sp = l.speed;
            Lay lay = (u, v, o) -> on.at(u + .07 * sp * Math.sin(v * 2.4 - time * .6), v - .95, o);
            lone(c, polys, lay, l.lit, body == self ? Math.max(.4, sp) : sp < .06 ? .3 * (l.glare - 1) : (.2 + .5 * sp) * l.glare, 1, at);
        }
        for (ClientShade.Mark m : ClientShade.marks()) {
            float in = m.in(p);
            if (in <= .01F) continue;
            if (m.what == Marks.RUNAWAY || m.what == Marks.SCOUT) {
                Loner l = LONERS.get(m.what == Marks.RUNAWAY ? -m.body - 1 : -m.body - 100_000_001);
                if (l == null) continue;
                Direction face = m.what == Marks.SCOUT ? Direction.from3DDataValue((int) m.value) : Direction.UP;
                Vec3 at = l.was.lerp(l.at, p);
                double w = time * (m.what == Marks.RUNAWAY ? .9 : .5), k = Math.max(.12, l.speed);
                List<double[]> polys = person(2.4 + .6 * Math.sin(w) * k, 2.4 - .6 * Math.sin(w) * k, .7 * Math.sin(w) * k, -.7 * Math.sin(w) * k);
                Lay on = flat(c, at, face, l.heading);
                boolean mine = self != null && m.body == self.getId();
                if (mine && ClientShade.showsYou()) continue;
                lone(c, polys, (u, v, o) -> on.at(u, (v - .95) * 1.12, o), l.lit, mine ? Math.max(.5, l.speed) : .25 + .4 * l.speed, in, at);
            } else if (m.what == Marks.SUNK && c.level.getEntity(m.body) instanceof LivingEntity e) {
                double r = (e.getBbWidth() * .75 + .35) * smooth(0, 1, in);
                pool(c, foot(e, p), r, m.body, 1);
            }
        }
    }
    static Vec3 foot(Entity e, float p) { return e.getPosition(p); }

    static void lone(Canvas c, List<double[]> polys, Lay lay, double lit, double seen, double a, Vec3 at) {
        if (lit > .5) ink(c, rows(polys, step(c, at)), lay, new Ink().a(a).rim(mixN(.42, .95, lit)).w(.06).light(.8, -.4).deep((u, v) -> .75 * smooth(.2, 1.4, v)));
        else edge(c, polys, lay, a * .6 * seen, a * .45 * Math.min(1, seen * 2), step(c, at));
    }

    /** One riding in somebody's shadow: the same feet, one head too many. */
    private static void passenger(Canvas c, Under.State s, Player body, ShadeOutline.Cast cast) {
        if (cast == null || cast.empty() || !(c.level.getEntity(s.ride) instanceof LivingEntity host)) return;
        Thrown t = THROWN.get(s.ride);
        Shadows.Fall fall = Shadows.fall(host);
        float p = c.partial;
        Vec3 along = t == null ? fall.along() : t.along(p);
        double cot = t == null ? 1.1 : Math.clamp(t.cot(p), .6, 3), a = Math.atan2(along.z, along.x) - .55 - .1 * Math.sin(c.time() * .12), lit = t == null ? 0 : smooth(.05, .4, t.strong(p));
        along = new Vec3(Math.cos(a), 0, Math.sin(a));
        Vec3 foot = t == null ? host.getPosition(p) : foot(t, host, p);
        Fallen on = new Fallen(c, foot, along, 1 / cot, Math.min(17, cast.top * cot + 1.2));
        List<double[]> polys = cast.thrown(along, cot, 0, 17);
        boolean self = body == Minecraft.getInstance().player;
        if (lit > .5) ink(c, rows(polys, step(c, foot)), on, new Ink().a(.95).rim(.75).light(.75, -.65).deep((u, v) -> .5 * smooth(.6, 3, v)));
        else edge(c, polys, on, self ? .4 : .14, .4, step(c, foot));
    }

    /** A hole deep enough to go into: midnight blue in the middle, a moonlit lip. */
    static void pool(Canvas c, Vec3 at, double r, int seed, double a) {
        if (r <= .05) return;
        double[] q = new double[56];
        for (int i = 0; i < 28; i++) { double th = i * TAU / 28, w = r * (1 + .05 * Math.sin(th * 3 + seed + c.time() * .07) + .035 * Math.sin(th * 5 - c.time() * .05)); q[i * 2] = w * Math.cos(th); q[i * 2 + 1] = w * Math.sin(th); }
        ink(c, rows(List.of(q), Math.max(.06, r / 26)), ground(c, at), new Ink().a(a).rim(1).w(.07).wide(.5).light(.7, .7).deep((u, v) -> 1.1 - 1.25 * Math.hypot(u, v) / r));
    }

    /** The ones that got up: Turnabout's, the pair behind a grown Shade, a double, a foe's own. */
    private static void standing(Canvas c) {
        float p = c.partial;
        boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        for (Held h : ClientReserves.of("shade")) {
            if (!(c.level.getEntity(h.entity) instanceof LivingEntity e) || !e.isAlive() || e.isSpectator() || Under.is(e)) continue;
            boolean self = e == Minecraft.getInstance().player && first;
            ShadeOutline.Cast cast = ShadeOutline.taken(h.entity, true);
            if (cast == null || cast.empty()) continue;
            Vec3 at = e.getPosition(p), away = level(at.subtract(c.camera()));
            float k = stood(h.entity, p), owl = h.eased(ShadeService.GLIDING, p);
            if (owl > .02F) glide(c, e, owl, self);
            if (k > .01F && !self) {
                double big = 1 + .75 * k;
                figure(c, tall(cast.standing(away, 1)), at, away, 1.5 * k, big, smooth(0, .15, k), h.burning() ? 1 : 0);
            }
            if (h.growth < 3 || k > .01F || self || e.isCrouching() || h.spent() || h.shown < 7) continue;
            float still = Math.clamp(1 - (float) e.getDeltaMovement().multiply(1, 0, 1).length() * 7, 0, 1);
            float yaw = Mth.rotLerp(p, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)), side = new Vec3(-back.z, 0, back.x);
            for (int s = -1; s <= 1; s += 2) {
                if (Math.min(1, h.shown - (s < 0 ? 6 : 7)) <= .02F) continue;
                Vec3 b = at.add(back.scale(.5 + .12 * s)).add(side.scale(s * .9)), look = level(b.subtract(c.camera()));
                figure(c, tall(cast.standing(look, 1)), b, look, mixN(.5, 1.38, still) + .03 * Math.sin(c.time() * .06 + s), 1.42, .96 * Math.min(1, h.shown - (s < 0 ? 6 : 7)), 0);
            }
        }
        for (ClientShade.Mark m : ClientShade.marks()) {
            if (m.what != Marks.DOUBLE && m.what != Marks.LOOSE) continue;
            ShadeOutline.Cast cast = ShadeOutline.taken(m.body, false);
            float in = m.in(p);
            if (cast == null || cast.empty() || in <= .01F) continue;
            Vec3 at = m.at(p), away = level(at.subtract(c.camera()));
            figure(c, tall(cast.standing(away, 1)), at, away, 1.46 * smooth(0, 1, in), m.what == Marks.DOUBLE ? 1.12 : .5 + .55 * Math.max(.4, m.value), smooth(0, .3, in), 0);
        }
        nightEyes(c);
    }
    static Vec3 side(Vec3 dir) { return new Vec3(-dir.z, 0, dir.x); }
    private static Vec3 yaw(LivingEntity e, float p) { float y = Mth.rotLerp(p, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD; return new Vec3(-Math.sin(y), 0, Math.cos(y)); }

    /** An owl from above, its head along v: wings with their ends in fingers, a short tail, two ears. {@code k}: how far they have opened. */
    private static List<double[]> owl(double k) {
        List<double[]> out = new ArrayList<>();
        for (int s = -1; s <= 1; s += 2) {
            List<Double> w = new ArrayList<>(List.of(.1, .55, .6, .82, 1.3, .85, 2., .62, 2.65, .15));
            for (int i = 0; i < 6; i++) { double u = 2.65 - i * .42, v = .12 - .16 * i - (i > 3 ? .08 * (i - 3) : 0); w.addAll(List.of(u + .02, v - .16, u - .18, v - .34, u - .36, v - .12)); }
            w.addAll(List.of(.1, -.75));
            double[] q = new double[w.size()];
            for (int i = 0; i < q.length; i += 2) { q[i] = w.get(i) * s * (.25 + .75 * k); q[i + 1] = w.get(i + 1); }
            out.add(q);
            out.add(new double[]{s * .36, 1, s * .34, 1.42, s * .1, 1.24});
        }
        out.add(new double[]{-.32, -.6, .32, -.6, .45, -1.35, .15, -1.5, -.15, -1.5, -.45, -1.35});
        out.add(round(0, .92, .38, 20));
        return out;
    }
    private static void wings(Canvas c, double k, Lay on, double a, double rim) { ink(c, rows(owl(k), .07), on, new Ink().a(a).rim(rim).w(.05).light(0, .9).wide(.4).deep((u, v) -> .75 * smooth(.6, 2.6, Math.abs(u)))); }
    /** The Owl: open over their back, and not a sound from it. */
    private static void glide(Canvas c, LivingEntity e, float k, boolean first) {
        Vec3 f = yaw(e, c.partial), s = side(f), at = e.getPosition(c.partial).add(0, first ? 1.02 : e.getBbHeight() * .62, 0);
        double flap = .14 * Math.sin(c.time() * .13) + .1;
        Lay on = (u, v, o) -> { double up = flap * Math.pow(Math.abs(u), 1.35) * .7 - .05 * v; o[0] = at.x + s.x * u + f.x * (v + .1); o[1] = at.y + up; o[2] = at.z + s.z * u + f.z * (v + .1); };
        wings(c, k, on, k, 1);
        if (k > .8) fill(c, rows(List.of(round(-.15, 1.05, .06, 12), round(.15, 1.05, .06, 12)), .02), (u, v, o) -> { on.at(u, v, o); o[1] += .012; }, MOON, 1);
    }

    static Vec3 level(Vec3 v) { v = v.multiply(1, 0, 1); return v.lengthSqr() < 1e-5 ? new Vec3(1, 0, 0) : v.normalize(); }
    /** A flat figure that has stood {@code angle} up from the ground, seen flat on. {@code wild}: it has stopped listening, and won't keep still. */
    static void figure(Canvas c, List<double[]> polys, Vec3 at, Vec3 away, double angle, double k, double a, double wild) {
        double t = c.time();
        Lay on = hinge(at, away, angle, k);
        ink(c, rows(polys, step(c, at) * .85, 120), (u, v, o) -> on.at(u + .03 * Math.sin(t * .08) * v + wild * .05 * v * Math.sin(t * .9 + v * 2), v, o),
                new Ink().a(a).rim(1).w(.03).light(-.8, .55).deep((u, v) -> .8 * (1 - smooth(0, 1.1, v))));
    }

    private static float eyes(LocalPlayer self, float p) { Held h = ClientReserves.get(self.getId(), "shade"); return h == null ? 0 : h.eased(ShadeService.NIGHT_EYES, p); }
    private static List<LivingEntity> eyed(ClientLevel level, LocalPlayer self) {
        List<LivingEntity> out = level.getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(18, 8, 18), e -> e != self && casts(e) && self.hasLineOfSight(e) && !Shadows.lit(level, e.position()));
        out.sort(Comparator.comparingDouble(self::distanceToSqr));
        return out.size() > 8 ? out.subList(0, 8) : out;
    }
    /** Night Eyes: whoever stands in the dark has a moonlit edge, for the one who has them. */
    private static void nightEyes(Canvas c) {
        LocalPlayer self = Minecraft.getInstance().player;
        float k = self == null ? 0 : eyes(self, c.partial);
        if (k <= .01F) return;
        for (LivingEntity e : eyed(c.level, self)) {
            ShadeOutline.Cast cast = ShadeOutline.taken(e.getId(), false);
            if (cast == null || cast.empty()) continue;
            Vec3 at = e.getPosition(c.partial), away = level(at.subtract(c.camera()));
            List<double[]> polys = cast.standing(away, 1);
            fill(c, less(move(polys, .045, .035, 1, 0), polys, .05, 70), upright(at.add(away.scale(.1)), new Vec3(-away.z, 0, away.x), 1), MOON, .55 * k * (1 - smooth(11, 18, Math.sqrt(e.distanceToSqr(self)))));
        }
    }

    // ---- Lamps, dusk and the aiming line

    private static void dusks(Canvas c) {
        double now = c.level.getGameTime() + c.partial;
        boolean day = c.daylight > .7;
        for (Dusk.Patch d : Dusk.all(c.level)) {
            Vec3 at = d.was.lerp(d.at, c.partial);
            double r = d.radius * d.open(now);
            if (r < .1 || at.distanceToSqr(c.cx, c.cy, c.cz) > (90 + r) * (90 + r)) continue;
            // A dark that somebody drew: its rim is fingers, drawn in from all round.
            int n = Math.clamp((int) (r * 7), 40, 120);
            double[] q = new double[n * 2];
            for (int i = 0; i < n; i++) {
                double th = i * TAU / n, w = 1 - .055 * (.5 + .5 * Math.cos(th * Math.round(r * 2.2) + d.id)) - .03 * Math.sin(th * 5 + d.id + now * .02);
                q[i * 2] = r * w * Math.cos(th); q[i * 2 + 1] = r * w * Math.sin(th);
            }
            Rows rows = rows(List.of(q), Math.max(.2, r / 34));
            double a = day ? .86 : .62, open = d.open(now);
            Lay lay = ground(c, at);
            fill(c, rows, lay, MOON, null, null, null, (day ? .7 : .35) * open, .13, .13, 1);
            fill(c, rows, lay, INK, DEEP, (u, v) -> .34 + .56 * smooth(.45, 1, Math.hypot(u, v) / r), null, a * open, 0, 0, 1);
        }
    }

    private static final float[] FLAME = Canvas.rgb(0xFFB45E);

    private static void lamps(Canvas c) {
        double now = c.level.getGameTime() + c.partial;
        for (Lights.Held l : Lights.all(c.level)) {
            Vec3 at = Vec3.atCenterOf(l.pos());
            if (at.distanceToSqr(c.cx, c.cy, c.cz) > 60 * 60) continue;
            double age = now - l.since(), left = l.until() - now, k = smooth(-2, 5, age) * smooth(0, 7, left);
            if (k <= .01) continue;
            if (l.now() > 0) {
                // Set down: in a hand held open for it.
                Vec3 way = level(at.subtract(c.camera()));
                double g = Shadows.ground(c.level, at.x, at.y, at.z, .6, 3), high = Double.isNaN(g) ? .5 : at.y - g;
                riser(c, new Vec3(at.x, at.y - high, at.z).add(way.scale(.2)), way.scale(-1), k, 0, .62, new Riser().wrist(Math.max(.2, high / .62 - .75)).open(.8));
                continue;
            }
            // Round whatever size it is, a candle or a whole block: one up behind it that folds over the top, seen closing, and one
            // across its front. Rooted at one fixed distance, both came up inside a block of glowstone.
            var shape = c.level.getBlockState(l.pos()).getShape(c.level, l.pos());
            double wide = shape.isEmpty() ? .15 : Math.max(shape.max(Direction.Axis.X), shape.max(Direction.Axis.Z)) - .5, top = l.pos().getY() + (shape.isEmpty() ? .7 : shape.max(Direction.Axis.Y));
            Vec3 way = level(at.subtract(c.camera()));
            double out = Math.max(.12, wide) * (Math.abs(way.x) + Math.abs(way.z)) + .1, size = .75 + 1.1 * Math.max(.1, wide), g = Shadows.ground(c.level, at.x + way.x * out, l.pos().getY() + .2, at.z + way.z * out, .6, 5), low = Double.isNaN(g) ? l.pos().getY() - .4 : g;
            double shut = smooth(0, 5, Math.min(age, left));
            riser(c, new Vec3(at.x + way.x * out, low, at.z + way.z * out), way.scale(-1), k, .25 + .75 * shut, size, new Riser().wrist(Math.max(.1, (top + .06 - low) / size - .52)).open(.5));
            riser(c, new Vec3(at.x - way.x * out, low, at.z - way.z * out), way, k, .25 + .75 * smooth(1, 6, Math.min(age, left)), size * .9, new Riser().wrist(Math.max(.1, (top - .16 - low) / (size * .9) - .6)).open(.4).side(-1));
        }
    }
    private static void glows(Canvas c) {
        double now = c.level.getGameTime() + c.partial, t = c.time();
        for (Lights.Held l : Lights.all(c.level)) {
            Vec3 at = Vec3.atCenterOf(l.pos());
            if (at.distanceToSqr(c.cx, c.cy, c.cz) > 80 * 80) continue;
            double k = smooth(-1, 6, now - l.since()) * smooth(0, 7, l.until() - now);
            // Still burning in there: it shows red between the fingers.
            if (l.now() == 0) { c.glow(at, .3F, FLAME, (float) ((.16 + .03 * Math.sin(t * .4)) * k)); continue; }
            c.glow(at, .75F, FLAME, (float) (.6 * k)); c.glow(at, .22F, MOON, (float) ((.8 + .08 * Math.sin(t * .7)) * k));
        }
        for (ClientShade.Mark m : ClientShade.marks()) if (m.what == Marks.CARRIES && c.level.getEntity(m.body) instanceof LivingEntity e && !Under.is(e)) {
            var limbs = com.jayptucker.heroesevolved.client.BodyTrace.of(e);
            float yaw = Mth.rotLerp(c.partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 hand = limbs != null ? limbs.hand[0] : e.getPosition(c.partial).add(-Math.cos(yaw) * .32, .8, -Math.sin(yaw) * .32);
            if (hand.distanceToSqr(c.camera()) < .35) continue;
            c.glow(hand, .34F + .06F * m.value, FLAME, .55F * m.in(c.partial)); c.glow(hand, .12F, MOON, .7F * m.in(c.partial));
        }
    }

    /** One moonlit mark for each block of light their shadow would cross, and one round the feet it can get to. */
    private static void aiming(Canvas c) {
        float a = Mth.lerp(c.partial, aimedWas, aimed);
        LocalPlayer self = Minecraft.getInstance().player;
        if (a <= .01F || aim.isEmpty() || self == null) return;
        for (int i = 0; i < aim.size(); i++) {
            Vec3 at = aim.get(i), way = level(at.subtract(self.position()));
            double yaw = Math.atan2(way.x, way.z);
            boolean last = touches && i == aim.size() - 1;
            if (last) crescent(c, at.add(0, .05, 0), Canvas.UP, .5, facing(way), 2.6, .1, .75 * a);
            else crescent(c, at.add(0, .05, 0), Canvas.UP, .42, facing(way), 1.7, .09, (touches ? .5 : .28) * a);
        }
    }
    /** The angle round {@link ShadeShapes#crescent}'s circle that looks along {@code way}, on the ground. */
    static double facing(Vec3 way) { return Math.atan2(way.x, way.z); }
}
