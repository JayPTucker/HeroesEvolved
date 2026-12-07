package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.sound.DroneHum;
import com.jayptucker.heroesevolved.company.CompanyDrone;
import com.jayptucker.heroesevolved.company.CompanyGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The Company's drones (December 2026; {@link CompanyDrone}): a flat grey body on four arms, a blurred disc spinning at
 * each motor, a lens under the nose and a red lamp that blinks once a second, steady once it has someone. At night its
 * searchlight is a faint cone down to a pool of light on the ground, exactly where {@link CompanyGeometry#inPool} says
 * it sees, and the pool runs red over whoever it has found. Shot down, its rotors stop and it tumbles, trailing smoke and
 * sparks. Shapes, not particles: one palette, every part in the drone's own frame.
 */
final class CompanyArt {
    private static final float[] BODY = rgb(0x3B4048), ARM = rgb(0x24282D), POD = rgb(0x5A6068), ROTOR = rgb(0xC9D0D6),
            LENS = rgb(0x0E1216), GLINT = rgb(0x9FD2FF), RED = rgb(0xFF2A1E), LIGHT = rgb(0xFFF2D6), CAUGHT = rgb(0xFF6248),
            SMOKE = rgb(0x2A2A2C), SPARK = rgb(0xFFC46A);
    /** Arms out at the corners: half the body's diagonal plus the arm. */
    private static final float ARM_OUT = .36F, ROTOR_R = .19F;

    private CompanyArt() {}

    static boolean live() { return !CompanyDrone.client().isEmpty(); }

    static void drawLive(Canvas c) {
        for (CompanyDrone d : CompanyDrone.client()) {
            if (d.distanceToSqr(c.cx, c.cy, c.cz) > 192 * 192) continue;
            if (c.solid()) DroneHum.follow(d);
            draw(c, d);
        }
    }

    /** One drone, in its own frame: {@code yaw} about the vertical, nose tipped by its speed forward, rolled by its speed across. */
    private static void draw(Canvas c, CompanyDrone d) {
        float p = c.partial(), time = d.tickCount + p;
        Vec3 at = d.getPosition(p).add(0, d.getBbHeight() / 2, 0);
        float yaw = (float) Math.toRadians(Mth.rotLerp(p, d.yRotO, d.getYRot()));
        Vec3 v = d.getDeltaMovement();
        double fwd = -Math.sin(yaw) * v.x + Math.cos(yaw) * v.z, side = Math.cos(yaw) * v.x + Math.sin(yaw) * v.z;
        float pitch = (float) Mth.clamp(fwd * 1.1, -.45, .45), roll = (float) Mth.clamp(-side * 1.1, -.45, .45);
        boolean dying = d.deathTime > 0 || !d.isAlive();
        if (dying) {
            // Tumbling: its frame spins as it falls.
            float k = d.deathTime + p;
            roll += k * .35F;
            pitch += k * .22F;
            yaw += k * .18F;
        }
        Frame f = new Frame(at, yaw, pitch, roll);
        if (c.solid()) body(c, f);
        if (c.soft()) {
            if (!dying) for (int i = 0; i < 4; i++) rotor(c, f, i, time);
            if (dying) smoke(c, d, at, time);
        }
        if (c.glow()) {
            float lamp = dying ? 0 : CompanyGeometry.lamp(time, d.spotted());
            c.glow(f.at(0, .05F, .2F), .14F + .1F * lamp, RED, .9F * lamp);
            c.glow(f.at(0, -.09F, .17F), .06F, GLINT, .35F);
            if (d.lit() && !dying) searchlight(c, d, f, time);
            if (dying) sparks(c, d, at, time);
        }
    }

    private static void body(Canvas c, Frame f) {
        c.box(f.at(0, 0, 0), .16F, .05F, .22F, f.yaw, f.pitch, f.roll, BODY, 1);
        c.box(f.at(0, .055F, -.03F), .1F, .025F, .12F, f.yaw, f.pitch, f.roll, POD, 1);
        for (int i = 0; i < 4; i++) {
            float a = (float) (Math.PI / 4 + i * Math.PI / 2), x = Mth.sin(a) * ARM_OUT, z = Mth.cos(a) * ARM_OUT;
            // The arm from the body to the motor, turned along its own diagonal.
            c.box(f.at(x * .55F, 0, z * .55F), .025F, .02F, .2F, f.yaw - a, f.pitch, f.roll, ARM, 1);
            c.box(f.at(x, .03F, z), .045F, .04F, .045F, f.yaw, f.pitch, f.roll, POD, 1);
        }
        // The lens under the nose, and two skids.
        c.box(f.at(0, -.08F, .17F), .055F, .05F, .055F, f.yaw, f.pitch, f.roll, LENS, 1);
        c.box(f.at(.12F, -.11F, 0), .012F, .012F, .2F, f.yaw, f.pitch, f.roll, ARM, 1);
        c.box(f.at(-.12F, -.11F, 0), .012F, .012F, .2F, f.yaw, f.pitch, f.roll, ARM, 1);
    }

    /** A rotor: a pale blurred disc over its motor, its blades two darker spokes turning through it. */
    private static void rotor(Canvas c, Frame f, int i, float time) {
        float a = (float) (Math.PI / 4 + i * Math.PI / 2);
        Vec3 hub = f.at(Mth.sin(a) * ARM_OUT, .07F, Mth.cos(a) * ARM_OUT), axis = f.up();
        c.disc(hub, axis, ROTOR_R, ROTOR, .22F, .1F);
        float spin = time * CompanyGeometry.ROTOR_TURNS * Mth.TWO_PI * (i % 2 == 0 ? 1 : -1);
        c.spoke(hub, axis, spin, 0, ROTOR_R, .025F, ROTOR, .3F);
        c.spoke(hub, axis, spin + Mth.PI, 0, ROTOR_R, .025F, ROTOR, .3F);
    }

    /**
     * Its searchlight at night: a faint cone from the lens to the pool where it lies on the ground, a brighter core, the
     * pool itself and its rim. Red where it has someone.
     */
    private static void searchlight(Canvas c, CompanyDrone d, Frame f, float time) {
        Vec3 lens = f.at(0, -.1F, .17F), pool = d.beam().add(0, .06, 0);
        float night = Mth.clamp(1.25F - c.daylight, .25F, 1);
        float[] col = d.spotted() ? CAUGHT : LIGHT;
        float r = (float) CompanyGeometry.POOL;
        cone(c, lens, pool, r, col, .09F * night, .025F * night);
        cone(c, lens, pool, r * .45F, col, .12F * night, .05F * night);
        c.disc(pool, UP, r, col, .34F * night, .08F * night);
        c.ring(pool, r, .14F, col, .42F * night);
        c.glow(lens, .3F, col, .8F);
        // Motes drifting through the beam.
        int seed = d.getId();
        for (int i = 0; i < 6; i++) {
            float u = (hash(seed, i) + time * .004F * (1 + hash(seed, i + 9))) % 1;
            Vec3 at = lens.lerp(pool, u).add((hash(seed, i + 20) - .5) * r * u, 0, (hash(seed, i + 30) - .5) * r * u);
            c.glow(at, .05F, col, .35F * night * Mth.sin(u * Mth.PI));
        }
    }

    /**
     * A Company camp's floodlights at night ({@code company/Camp}): a beam from each of its four corner masts' lamps
     * ({@code CampLayout.lamps}, where the blueprint puts them), sweeping
     * the sky slowly, neighbours the opposite ways round, seen from a long way off. Each piece fades in and out over its
     * first and last second; the camp sends the next a second before this one ends, so the two cross-fade.
     */
    static void campLights(Canvas c, SetPieceClient.Active a, float t) {
        // Light only: drawn in the solid pass too, the beams came out as opaque cream posts.
        if (!c.glow()) return;
        float night = Mth.clamp(1.25F - c.daylight, 0, 1);
        if (night <= .05F) return;
        float ticks = a.piece().ticks, fade = Mth.clamp(t / 20F, 0, 1) * Mth.clamp((ticks - t) / 20F, 0, 1);
        if (fade <= 0) return;
        float time = c.level.getGameTime() + c.partial();
        Vec3 o = a.origin();
        Vec3[] lamps = com.jayptucker.heroesevolved.company.CampLayout.lamps();
        for (int i = 0; i < lamps.length; i++) {
            Vec3 lamp = o.add(lamps[i]);
            float sweep = time * .012F * (i % 2 == 0 ? 1 : -1) + i * Mth.HALF_PI;
            float tilt = .32F + .12F * Mth.sin(time * .007F + i);
            Vec3 end = lamp.add(Mth.cos(sweep) * Mth.sin(tilt) * 90, Mth.cos(tilt) * 90, Mth.sin(sweep) * Mth.sin(tilt) * 90);
            // Fading to nothing up the sky, so a beam has no end to see.
            beam(c, lamp, end, 5.5F, LIGHT, .06F * night * fade);
            beam(c, lamp, end, 2.2F, LIGHT, .12F * night * fade);
            c.glow(lamp, .9F, LIGHT, .9F * fade);
        }
    }

    /** A beam from {@code from} widening to {@code radius} at {@code to}, its far circle square to it and unlit. */
    private static void beam(Canvas c, Vec3 from, Vec3 to, float radius, float[] col, float alpha) {
        Vec3 dir = to.subtract(from).normalize();
        Vec3 u = dir.cross(Math.abs(dir.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), w = dir.cross(u);
        int n = 24;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            Vec3 p0 = to.add(u.scale(Mth.cos(a0) * radius)).add(w.scale(Mth.sin(a0) * radius));
            Vec3 p1 = to.add(u.scale(Mth.cos(a1) * radius)).add(w.scale(Mth.sin(a1) * radius));
            c.tri(from, p0, p1, col, alpha, 0, 0);
        }
    }

    /** A cone of light from {@code apex} to a flat circle round {@code base}. */
    private static void cone(Canvas c, Vec3 apex, Vec3 base, float radius, float[] col, float top, float bottom) {
        int n = 24;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            Vec3 p0 = base.add(Mth.cos(a0) * radius, 0, Mth.sin(a0) * radius), p1 = base.add(Mth.cos(a1) * radius, 0, Mth.sin(a1) * radius);
            c.tri(apex, p0, p1, col, top, bottom, bottom);
        }
    }

    private static void smoke(Canvas c, CompanyDrone d, Vec3 at, float time) {
        float k = Mth.clamp((d.deathTime + c.partial()) / 20F, 0, 1);
        for (int i = 0; i < 3; i++) {
            float up = .25F + i * .35F + k * .4F;
            c.cloud(at.add(0, up, 0), .18F + i * .1F, .16F + i * .08F, .18F + i * .1F, d.getId() + i, time * .03F + i,
                    .55F * (1 - i * .25F), Shades.smoke(c, SMOKE, i == 0 ? .5F : 0));
        }
    }

    private static void sparks(Canvas c, CompanyDrone d, Vec3 at, float time) {
        int seed = d.getId() * 31 + d.deathTime;
        for (int i = 0; i < 5; i++) {
            Vec3 dir = new Vec3(hash(seed, i) - .5, hash(seed, i + 7) * .6, hash(seed, i + 13) - .5).normalize();
            float len = .2F + .3F * hash(seed, i + 21);
            c.line(at.add(dir.scale(.1)), at.add(dir.scale(.1 + len)), .03F, SPARK, .9F, 0);
        }
        c.glow(at, .35F, SPARK, .5F * (1 - Mth.clamp(d.deathTime / 20F, 0, 1)));
    }

    /** The drone's own frame, turned the way {@link Canvas#box} turns its corners. */
    private record Frame(Vec3 origin, float yaw, float pitch, float roll) {
        Vec3 at(float x, float y, float z) {
            float cy0 = Mth.cos(yaw), sy0 = Mth.sin(yaw), cp = Mth.cos(pitch), sp = Mth.sin(pitch), cr = Mth.cos(roll), sr = Mth.sin(roll);
            float x1 = x * cr - y * sr, y1 = x * sr + y * cr;
            float y2 = y1 * cp - z * sp, z2 = y1 * sp + z * cp;
            float x3 = x1 * cy0 - z2 * sy0, z3 = x1 * sy0 + z2 * cy0;
            return origin.add(x3, y2, z3);
        }

        Vec3 up() { return at(0, 1, 0).subtract(origin).normalize(); }
    }
}
