package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientSupercharge;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Red lightning on a supercharged body ({@code combat/Supercharge}): a ring at the feet as it takes hold ({@link #surge}), then arcs
 * crawling over them for as long as it lasts ({@link #drawLive}).
 */
final class SuperchargeArt {
    private static final float[] DEEP = rgb(0x8E1424), RED = rgb(0xE0263A), HOT = rgb(0xFF6A5A), CORE = rgb(0xFFE6DE);

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SuperchargeArt() {}

    static boolean live() { return !ClientSupercharge.charged().isEmpty(); }

    static void drawLive(Canvas c) {
        if (c.level == null) return;
        Minecraft mc = Minecraft.getInstance();
        double now = c.now();
        for (Map.Entry<Integer, ClientSupercharge.Charged> e : ClientSupercharge.charged().entrySet()) {
            Entity body = c.level.getEntity(e.getKey());
            if (body == null || body.isInvisible() || body == mc.getCameraEntity() && firstPerson()) continue;
            ClientSupercharge.Charged charged = e.getValue();
            float strength = clamp((float) (now - charged.start()) / 8, 0, 1) * clamp((float) (charged.until() - now) / 12, 0, 1);
            if (strength > .01F) crackle(c, body, strength, e.getKey());
        }
    }

    /**
     * It takes hold: a ring flashes at the feet. The body wears the lightning ({@link #crackle}) and the red sheen under it
     * ({@code client/SuperchargeField}) from then on.
     */
    static void surge(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        Vec3 feet = a.at(c);
        float width = body != null ? body.getBbWidth() : .6F, alpha = fade(t, a.piece().ticks, 0, 8);
        if (t < 10) ring(c, feet.add(0, .05, 0), UP, width * (.6F + t * .12F), .06F, alpha * (1 - t / 10F));
    }

    /**
     * A supercharged body's red lightning (Trello, December 2026: the old field was a creeper swirl scrolling one way,
     * "bland"). Short jagged arcs crawl over the body every way round, up and down, each struck for two ticks and the
     * next ones elsewhere; every few ticks one grounds itself at a spot round the feet, any side, with a flash and a ring
     * where it lands.
     */
    private static void crackle(Canvas c, Entity body, float strength, int seed) {
        Vec3 feet = body.getPosition(c.partial);
        float h = body.getBbHeight(), r = Math.max(.3F, body.getBbWidth() * .62F);
        float now = c.tick() % 24000 + c.tickPartial();
        int flick = (int) (now / 2);
        float flash = 1 - (now / 2 - flick) * .45F;
        int count = minimal() ? 2 : 4;
        for (int i = 0; i < count; i++) {
            int s = seed * 31 + flick * 7 + i * 101;
            float ang = TWO_PI * hash(s, 1), y = h * (.04F + .92F * hash(s, 2));
            float ang2 = ang + (hash(s, 3) - .5F) * 2.6F, y2 = clamp(y + (hash(s, 4) - .5F) * .9F, .02F, h);
            float r2 = r * (1 + .3F * hash(s, 5));
            Vec3 a = feet.add(cos(ang) * r, y, sin(ang) * r), b = feet.add(cos(ang2) * r2, y2, sin(ang2) * r2);
            fork(c, a, b, .03F, strength * flash * (.55F + .45F * hash(s, 6)), s, 0, 2.5F);
        }
        int strike = (int) (now / 6);
        float age = now / 6 - strike;
        if (age < .5F && hash(seed * 17 + strike, 9) < .5F) {
            int s = seed * 17 + strike;
            float ang = TWO_PI * hash(s, 10), out = r + .6F + .7F * hash(s, 12), fade = strength * (1 - age * 2);
            Vec3 from = feet.add(cos(ang) * r * .8, h * (.2 + .35 * hash(s, 11)), sin(ang) * r * .8);
            Vec3 to = feet.add(cos(ang) * out, .04, sin(ang) * out);
            fork(c, from, to, .036F, fade, s, 1, 1.8F);
            ring(c, to, UP, .12F + .5F * age, .025F, fade);
            if (c.glow()) c.glow(to, .4F, HOT, .5F * fade);
        }
        if (c.glow()) c.glow(feet.add(0, h * .55, 0), h * .55F, RED, strength * .1F);
    }

    private static void ring(Canvas c, Vec3 at, Vec3 axis, float r, float width, float alpha) {
        if (alpha < .01F || r < .02F) return;
        if (c.soft()) c.ring(at, axis, r, width * 2.2F, 0, TWO_PI, RED, alpha * .7F);
        if (c.glow()) {
            c.ring(at, axis, r, width, 0, TWO_PI, HOT, alpha * .6F);
            c.ring(at, axis, r, width * .3F, 0, TWO_PI, CORE, alpha * .7F);
        }
    }

    /** A jagged arc from one place to another, its zig-zag scaled by {@code jag}: short arcs need two or three times a long bolt's jitter. */
    private static void fork(Canvas c, Vec3 start, Vec3 end, float width, float alpha, int seed, int branches, float jag) {
        double distance = start.distanceTo(end);
        if (distance < .025 || alpha < .008F) return;
        Vec3 axis = end.subtract(start).normalize(), right = side(axis), up = axis.cross(right);
        Vec3[] channel = new Vec3[clamp(3 + (int) (distance * (jag > 1 ? 6 : 1.6)), 4, 24)];
        float jitter = (float) Math.min(1.4, distance * .1 * jag);
        for (int i = 0; i < channel.length; i++) {
            float u = i / (float) (channel.length - 1), edge = sin(PI * u);
            channel[i] = start.lerp(end, u).add(right.scale((hash(seed, i * 2) - .5) * jitter * edge))
                    .add(up.scale((hash(seed, i * 2 + 1) - .5) * jitter * edge));
        }
        stroke(c, channel, width, alpha);
        if (minimal()) return;
        for (int i = 0; i < branches; i++) {
            int node = 1 + (int) (hash(seed, 201 + i) * (channel.length - 2));
            Vec3 joint = channel[node];
            float angle = TWO_PI * hash(seed, 214 + i);
            Vec3 tip = joint.add(right.scale(cos(angle)).add(up.scale(sin(angle))).scale(jitter * (1.2 + hash(seed, 234 + i))))
                    .add(axis.scale(jitter * (.8 + hash(seed, 259 + i))));
            stroke(c, new Vec3[]{joint, joint.lerp(tip, .45).add(up.scale(jitter * .2)), tip}, width * .45F, alpha * .65F);
        }
    }

    private static void stroke(Canvas c, Vec3[] points, float width, float alpha) {
        if (c.soft()) {
            c.ribbon(points, width * 2.8F, DEEP, alpha * .5F, alpha * .2F);
            c.ribbon(points, width * 1.6F, RED, alpha * .85F, alpha * .5F);
        }
        if (c.glow()) {
            c.ribbon(points, width * 1.15F, HOT, alpha * .55F, alpha * .3F);
            c.ribbon(points, width * .35F, CORE, alpha, alpha * .6F);
        }
    }

    private static Vec3 side(Vec3 axis) { return (abs((float) axis.y) > .93F ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(); }

    private static boolean firstPerson() { return Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON; }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
}
