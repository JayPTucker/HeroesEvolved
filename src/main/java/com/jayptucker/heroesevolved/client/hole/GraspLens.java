package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.effects.CameraClearance;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endgame.GraspGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.endgame.GraspGeometry.*;

/**
 * The opening of Sylar's death when nobody beat him ({@link GraspGeometry}), as {@link LastCutFilm} plays it: from behind them,
 * on their knees, up at him; along their faces; wide, as his arm goes up and all of them with it; and close on the one who
 * is about to be gone. Everyone in it is moved and turned here, on every screen alike, by the shared places.
 */
final class GraspLens {
    private GraspLens() {}

    /** Which way the film last had each of them turned. */
    private static final Map<Integer, FilmBodies.Body> TURNED = new HashMap<>();
    private static LastCutPayload of;

    private static Entity entity(int id) { return Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id); }

    /** One tick of it, {@code t} on the film's clock: until they run to whoever the blade threw. */
    static void hold(LastCutPayload cut, float t) {
        if (cut.grasp() == 0 || t >= LastCutGeometry.RUN) { TURNED.clear(); of = null; return; }
        if (of == null || of.sylar() != cut.sylar()) { TURNED.clear(); of = cut; }
        int drops = cut.drops();
        for (Held h : cut.held()) {
            Entity e = entity(h.who());
            if (e == null || h.who() == cut.stabber() && t >= LastCutGeometry.BLINK_OUT) continue;
            if (t < drops + FALLS + 2) {
                FilmBodies.put(e, at(h, t, drops), at(h, t + 1, drops));
                e.setDeltaMovement(Vec3.ZERO);
                e.fallDistance = 0;
                if (e instanceof LivingEntity body) body.walkAnimation.setSpeed(0);
            }
            if (!(e instanceof Player)) continue;
            // Their faces are his from first to last (at a man as tall as they are, from a knee or from over his head).
            float yaw = LastCutGeometry.yaw(LastCutGeometry.facing(e.position(), cut.ground(), cut.facing().reverse()));
            FilmBodies.Body b = TURNED.computeIfAbsent(h.who(), id -> new FilmBodies.Body(e.position(), yaw));
            double eye = e.getY() + (t + GRASP < SHUT || t > drops + FALLS ? 1.0 : 1.5), far = Math.max(1, e.position().subtract(cut.ground()).horizontalDistance());
            FilmBodies.turn(e, b, yaw, yaw, (float) -Math.toDegrees(Math.atan2(cut.ground().y + 1.55 - eye, far)), .4F);
        }
    }

    private static float k(float u, float from, float to) { return LastCutFilm.ease((u - from) / (to - from)); }

    /** The lens, {@code t} on the film's clock, with {@code side} the side the last cut is filmed from. */
    static TempestCamera.Shot shot(LastCutPayload cut, float t, Vec3 side, float partial) {
        float u = t + GRASP;
        Vec3 s = cut.ground(), way = toward(cut.held(), s, cut.facing()), across = way.cross(new Vec3(0, 1, 0)).normalize();
        // To the last cut's side of him, so nobody changes places when it comes.
        if (across.dot(side) < 0) across = across.reverse();
        // The middle of those on the arc before him, and how wide it is.
        Vec3 them = Vec3.ZERO;
        double near = 100, wide = 0;
        int count = 0;
        for (Held h : cut.held()) if (entity(h.who()) instanceof Player || cut.held().size() == 1) { them = them.add(h.mark()); count++; near = Math.min(near, h.mark().distanceTo(s)); }
        if (count == 0) them = s.add(way.scale(5.4)); else them = them.scale(1.0 / count);
        for (Held h : cut.held()) wide = Math.max(wide, Math.abs(h.mark().subtract(them).dot(across)));
        wide = Math.min(wide, 3.2);
        double out = them.subtract(s).horizontalDistance();
        if (u < FACES) {
            // Behind them, over their heads as they kneel: their backs, and him standing over them.
            float in = k(u, 0, FACES);
            return clear(s, s.add(way.scale(out + 4 - .8 * in)).add(across.scale(1.1 + .3 * wide - .5 * in)).add(0, 2.05 - .15 * in, 0), s.add(0, 1.3, 0).lerp(them.add(0, .9, 0), .2));
        }
        if (u < RAISES + 4) {
            // Along their faces, from where he looks at them.
            float by = k(u, FACES, RAISES + 4);
            Vec3 face = them.add(across.scale(wide * (.7 - 1.2 * by)));
            return clear(them, them.subtract(way.scale(Math.min(3.5, Math.max(out - near + 2.6, out - 2)))).add(across.scale(1.4 - 1.5 * by)).add(0, .95, 0), face.add(0, .85, 0));
        }
        Entity one = entity(cut.stabber());
        if (u < EYES || one == null) {
            // From the side, low, both ends of it: his arm, and what it does to all of them.
            float in = k(u, SHUT - 4, UP + 6), on = k(u, UP + 6, GRASP);
            Vec3 mid = s.lerp(them, .52);
            return clear(mid.add(0, 1.6, 0), mid.add(across.scale(6.4 + .5 * wide + .25 * out - .5 * on)).subtract(way.scale(.6)).add(0, .75 + .35 * in, 0), mid.add(0, 1.2 + .6 * in, 0));
        }
        // Close on the one he has picked, over the end of his finger. (The clock is on the ground under them.)
        float in = k(u, EYES, GRASP + LastCutGeometry.BLINK_OUT);
        Vec3 p = one.getPosition(partial), to = LastCutGeometry.facing(p, s, way.reverse());
        return clear(p.add(0, 1.5, 0), p.add(to.scale(2.7 - .5 * in)).add(across.scale(.95)).add(0, 1.75, 0), p.add(0, 1.0 + .25 * in, 0));
    }

    /** From {@code from} (or as near it as {@code anchor} can be seen from) at {@code at}. */
    private static TempestCamera.Shot clear(Vec3 anchor, Vec3 from, Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.level == null ? null : CameraClearance.eye(mc.level, anchor.add(0, anchor.y < from.y ? 1.2 : 0, 0), from, mc.player);
        return LastCutFilm.look(eye == null ? from : eye, at);
    }
}
