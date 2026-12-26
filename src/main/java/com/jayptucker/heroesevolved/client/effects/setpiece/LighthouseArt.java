package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.MirrorEntity;
import com.jayptucker.heroesevolved.dungeon.MirrorEntity.Kind;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.SealedPayload;
import com.jayptucker.heroesevolved.keeper.KeeperGeometry;
import com.jayptucker.heroesevolved.reborn.Undercroft;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * What is drawn in the lighthouse besides its keeper (docs/volume-two-chapter-two.md). There is one light in it, a warm white, and everything
 * else is what that light does: it stands in the middle of every floor like a pillar with dust in it, brass mirrors bend it, iron goes red under
 * it, and a round of it goes over the boards of the watch room looking for somebody. What comes down after it is the keeper's: dark, and
 * violet at the edge. A light never goes white over the whole screen.
 */
final class LighthouseArt {
    static final float[] LIGHT = rgb(0xFFF0CC), WARM = rgb(0xFFCB74), BRASS = rgb(0xB58A45), BRASS_DARK = rgb(0x6E5226), IRON = rgb(0x39424C), IRON_DARK = rgb(0x20262C),
            GLASS = rgb(0xCFE2E6), BACK = rgb(0x2C353C), VIOLET = rgb(0x9A62FF), VIOLET_HOT = rgb(0xDCC4FF), HIDE = rgb(0x1C1826), HIDE_EDGE = rgb(0x2E2740), DARK = rgb(0x0B1220), HOT = rgb(0xFF6A2A);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private LighthouseArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case LAMP_SPOT -> spot(c, a, t);
            case LAMP_HAND -> hand(c, a, t);
            default -> { }
        }
    }

    static boolean live() { return !MirrorEntity.client().isEmpty() || lamp() != null; }

    /** The foot of its lamp in the world this client is in, while it burns; null besides. */
    private static @Nullable Vec3 lamp() {
        var level = Minecraft.getInstance().level;
        GlobalPos at = SealedPayload.burning().orElse(null);
        return level == null || at == null || level.dimension() != at.dimension() ? null : Vec3.atBottomCenterOf(at.pos());
    }
    /** By night it goes round over the land, slowly and the wrong way, and is seen from as far off as the dome's. (While its keeper is there it is his: {@link KeeperArt}.) */
    private static void abroad(Canvas c) {
        Vec3 foot = lamp();
        if (foot == null || KeeperArt.live()) return;
        double turn = sweep(c.level.getGameTime(), c.partial());
        if (foot.distanceToSqr(c.camera()) < 120 * 120) KeeperArt.glass(c, foot.add(0, KeeperGeometry.LENS, 0), turn, .8, 0, 1, 0);
        float lit = LampArt.lit() * (1 - .55F * c.level.getRainLevel(c.partial()));
        if (!c.soft() || lit <= .01F) return;
        LampArt.round(c, foot.add(0, KeeperGeometry.LENS, 0), turn, .02, WARM, lit, 43);
        // Under its own gallery nobody sees the lens: what they see is the room it is in, lit up behind all its panes.
        float near = clamp(1.4F - (float) foot.distanceTo(c.camera()) / 160, 0, 1);
        if (near > 0) Radiance.glow(c, foot.add(0, 5.5, 0), 11, WARM, .55F * lit * near, .15F, .1F, 45);
    }

    static void drawLive(Canvas c) {
        abroad(c);
        int turned = 0;
        MirrorEntity any = null;
        for (MirrorEntity e : MirrorEntity.client()) {
            if (e.distanceToSqr(c.camera()) > 110 * 110) continue;
            any = e;
            if (e.kind() == Kind.HOUSE && e.turnedRound()) turned++;
            // (The lamp itself is the keeper's: KeeperArt.)
            if (e.kind() == Kind.PLATE) plate(c, e); else if (e.kind() != Kind.LENS) mirror(c, e);
        }
        BlockPos at = any == null ? null : Sealed.origin(any.level(), Lighthouse.NAME);
        if (at != null) shaft(c, Vec3.atLowerCornerOf(at).subtract(CX, GROUND, CZ), turned);
    }

    // ------------------------------------------------------------------ the light down the middle

    /** From the lamp to the hall it is always there; below that, one share of it for each mirror that sends it on. */
    private static void shaft(Canvas c, Vec3 corner, int turned) {
        Vec3 middle = corner.add(MX, 0, MZ);
        if (Math.hypot(c.camera().x - middle.x, c.camera().z - middle.z) > 40) return;
        for (int n = HOUSE.length - 1; n >= 0; n--) pillar(c, middle.add(0, HOUSE[n] + 1, 0), RISE - 1, 1, n * 31);
        float down = (float) Undercroft.strength(turned);
        if (down > 0) for (int n = CELLAR.length - 1; n >= 0; n--) pillar(c, middle.add(0, CELLAR[n] + 1, 0), DEEP_RISE - 1, down, 100 + n * 31);
    }
    private static void pillar(Canvas c, Vec3 foot, double tall, float k, int seed) {
        if (Math.abs(c.camera().y - foot.y - tall / 2) > 34) return;
        float flick = 1 + .05F * sin(c.time() * .21F + seed);
        // Soft at its edges whoever looks at it from wherever: a shaft in the air, and a thinner, whiter one in the middle of it.
        if (c.soft()) {
            float wide = .75F + .25F * k;
            Radiance.column(c, foot, foot.add(0, tall, 0), 1.75F * wide, 1.45F * wide, .30F * k * flick, .24F * k * flick, WARM, .2F, 50 + seed);
            Radiance.column(c, foot, foot.add(0, tall, 0), .62F * wide, .55F * wide, .34F * k * flick, .30F * k * flick, LIGHT, .1F, 51 + seed);
        }
        if (!c.glow()) return;
        c.disc(foot.add(0, .04, 0), UP, 2.6F, WARM, .34F * k, 0);
        c.disc(foot.add(0, .05, 0), UP, 1.5F, LIGHT, .30F * k, .06F * k);
        c.glow(foot.add(0, .5, 0), 2.6F, WARM, .10F * k);
        // Dust, going round in it and nowhere else.
        for (int i = 0; i < 16; i++) {
            float turn = hash(seed, i) * TWO_PI + c.time() * (.006F + .012F * hash(seed, i + 40)), r = 1.55F * sqrt(hash(seed, i + 80)), u = (hash(seed, i + 120) + c.time() * .0016F * (.4F + hash(seed, i + 160))) % 1;
            c.glow(foot.add(cos(turn) * r, u * tall, sin(turn) * r), .045F + .03F * hash(seed, i + 200), LIGHT, .75F * k * sin(u * PI));
        }
    }

    // ------------------------------------------------------------------ the mirrors

    /** How far round a mirror is drawn, 0 with its back to the light to 1 full in it. */
    static float round(Canvas c, MirrorEntity e) { return lerp(c.partial(), e.drawnBefore, e.drawn) / e.notches(); }
    /** Which way its face looks: it starts a third of a turn off the middle of the room, and ends on it. */
    static Vec3 face(MirrorEntity e, float round) {
        float a = (e.getYRot() + 90 + (1 - round) * 118) * DEG_TO_RAD;
        return new Vec3(cos(a), 0, sin(a));
    }

    /** A brass ring on an iron foot with a glass in it as tall as a person; the back of it is painted black. */
    private static void mirror(Canvas c, MirrorEntity e) {
        Vec3 at = e.getPosition(c.partial());
        float round = round(c, e), settling = clamp(e.round() / e.notches() - round, 0, 1);
        Vec3 face = face(e, round), side = new Vec3(-face.z, 0, face.x), mid = at.add(0, 1.42, 0);
        float yaw = (float) Math.atan2(face.z, face.x), shake = settling * .05F * sin(c.time() * 2.3F);
        boolean cracked = e.spent();
        if (c.solid()) {
            c.box(at.add(0, .07, 0), .44F, .07F, .44F, yaw, 0, 0, IRON, 1);
            c.box(at.add(0, .3, 0), .1F, .24F, .1F, yaw, 0, 0, IRON_DARK, 1);
            c.box(at.add(0, .5, 0), .06F, .05F, .5F, yaw, 0, 0, BRASS_DARK, 1);
            for (int way = -1; way <= 1; way += 2) c.box(at.add(side.scale(way * .84)).add(0, .98, 0), .05F, .5F, .05F, yaw, 0, 0, BRASS_DARK, 1);
            for (int i = 0; i < 20; i++) {
                float a = i * TWO_PI / 20;
                Vec3 on = mid.add(side.scale(cos(a) * .82)).add(0, sin(a) * .82 + shake * cos(a), 0);
                c.box(on, .07F, .15F, .06F, yaw, -a, 0, i % 5 == 0 ? BRASS_DARK : BRASS, 1);
            }
            for (int i = 0; i < 9; i++) {
                double y = -.72 + i * .18, half = Math.sqrt(Math.max(0, .78 * .78 - y * y));
                Vec3 on = mid.add(0, y, 0);
                c.box(on.subtract(face.scale(.035)), .02F, .092F, (float) half, yaw, 0, 0, BACK, 1);
                c.box(on.add(face.scale(.005)), .012F, .092F, (float) half, yaw, 0, 0, cracked ? IRON : mix(IRON, GLASS, .35F + .65F * round), 1);
            }
            return;
        }
        if (!c.glow()) return;
        if (cracked) {
            for (int i = 0; i < 6; i++) { float a = hash(e.getId(), i) * TWO_PI; c.bolt(mid.add(face.scale(.03)), mid.add(face.scale(.03)).add(side.scale(cos(a) * .74)).add(0, sin(a) * .74, 0), e.getId() + i, .1F, .012F, GLASS, .5F); }
            return;
        }
        c.disc(mid.add(face.scale(.03)), face, .76F, LIGHT, .10F + .42F * round, .03F + .1F * round);
        // The light it sends: along the wall while it is still turning, and in the end back to the middle of the room.
        if (e.kind() == Kind.HOUSE) {
            Vec3 to = mid.add(face.scale(round > .98 ? 4 : 5.2));
            c.line(mid, to, .42F * (.4F + .6F * round), WARM, .22F + .2F * round, .05F + .25F * round);
            c.line(mid, to, .13F, LIGHT, .4F * (.4F + .6F * round), .1F + .3F * round);
            if (round < .98) c.glow(to, .9F, WARM, .28F);
        }
        c.glow(mid.add(face.scale(.1)), .8F + .3F * settling, LIGHT, .1F + .25F * round + .3F * settling);
    }

    // ------------------------------------------------------------------ the iron over the cellar

    /** Red where it is thin, then white, and drops of it falling. */
    private static void plate(Canvas c, MirrorEntity e) {
        float k = round(c, e);
        if (k <= .01F) return;
        Vec3 at = e.getPosition(c.partial()).add(0, .73, 0);
        if (c.glow()) {
            c.disc(at, UP, .6F + 1.1F * k, mix(HOT, LIGHT, k * .6F), .35F + .55F * k, 0);
            c.glow(at.add(0, -.1, 0), .7F + 1.3F * k, HOT, .25F + .3F * k);
            for (int i = 0; i < 1 + (int) (k * 7); i++) {
                float life = 22 + 9 * hash(e.getId(), i), age = (c.time() + hash(e.getId(), i + 30) * life) % life;
                int beat = (int) ((c.time() + hash(e.getId(), i + 30) * life) / life) * 7 + i;
                float a = hash(beat, 1) * TWO_PI, r = 1.2F * k * hash(beat, 2);
                c.glow(at.add(cos(a) * r, -.012 * age * age, sin(a) * r), .08F, mix(LIGHT, HOT, age / life), 1 - age / life);
            }
        }
    }

    // ------------------------------------------------------------------ the watch room: something upstairs is looking

    private static Vec3 lamp(Canvas c, Vec3 at) {
        BlockPos o = c.level == null ? null : Sealed.origin(c.level, Lighthouse.NAME);
        return o == null ? at.add(0, 13, 0) : Vec3.atLowerCornerOf(o).add(.5, LAMP - GROUND - .1, .5);
    }
    private static void spot(Canvas c, Active a, float t) {
        if (!c.glow() || t > a.seed() + 1) return;
        cone(c, lamp(c, a.origin()), a.origin().lerp(a.target(), Math.min(1, t / Math.max(1, a.seed()))), a.scale(), WARM, .9F, c.time());
    }
    /** A round of light on the boards and the way it comes down; whatever stands in it cuts its shape out of it. */
    private static void cone(Canvas c, Vec3 from, Vec3 at, float radius, float[] colour, float k, float time) {
        int n = 28;
        Vec3[] rim = new Vec3[n + 1];
        var who = Minecraft.getInstance().player;
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n;
            Vec3 to = at.add(cos(ang) * radius, .05, sin(ang) * radius);
            var hit = who == null ? null : c.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
            rim[i] = hit == null || hit.getLocation().distanceToSqr(to) < .1 ? to : hit.getLocation();
        }
        Vec3 mid = at.add(0, .06, 0);
        for (int i = 0; i < n; i++) {
            c.tri(mid, rim[i], rim[i + 1], colour, .55F * k, .30F * k, .30F * k);
            c.tri(from, rim[i], rim[i + 1], colour, .16F * k, .02F * k, .02F * k);
        }
        c.ring(at.add(0, .07, 0), radius, .07F, LIGHT, .55F * k);
        c.glow(at.add(0, .3, 0), radius * .8F, colour, .10F * k + .02F * sin(time * .3F));
    }

    /** It has found somebody: the round shuts to violet, and an arm as long as the room is high comes down through the glass. */
    private static void hand(Canvas c, Active a, float t) {
        float lands = a.seed(), k = t / lands;
        Vec3 at = a.origin(), from = a.target();
        if (c.glow() && t < lands) {
            cone(c, from, at, a.scale(), mix(WARM, VIOLET, smooth(0, .3F, k)), .8F, c.time());
            c.disc(at.add(0, .06, 0), UP, a.scale() * k, VIOLET, .5F, .5F);
            c.ring(at.add(0, .08, 0), a.scale(), .1F, VIOLET_HOT, .9F);
        }
        float down = smooth(lands - 5, lands, t), gone = smooth(lands + 6, lands + 22, t), reach = .12F + .1F * smooth(0, lands - 6, t) + .78F * down;
        if (gone >= 1) return;
        arm(c, from, from.lerp(at.add(0, .3, 0), reach * (1 - gone)), down * (1 - gone), a.seed() + (int) at.x);
        if (c.glow() && t >= lands) {
            float after = (t - lands) / 12;
            if (after < 1) { c.ring(at.add(0, .1, 0), a.scale() * (.5F + 1.1F * after), .16F * (1 - after), VIOLET, .8F * (1 - after)); c.glow(at.add(0, .4, 0), 2.2F, VIOLET, .45F * (1 - after)); }
        }
    }
    /** An Endborn's arm, dark and with one joint too many: from {@code from} to {@code to}, its fingers {@code open} 0 (shut) to 1. */
    static void arm(Canvas c, Vec3 from, Vec3 to, float open, int seed) {
        Vec3 way = to.subtract(from);
        double long_ = way.length();
        if (long_ < .2) return;
        Vec3 dir = way.scale(1 / long_), side = Math.abs(dir.y) > .95 ? new Vec3(1, 0, 0) : dir.cross(UP).normalize(), other = dir.cross(side).normalize();
        Vec3 elbow = from.lerp(to, .42).add(side.scale(.05 * long_)), wrist = from.lerp(to, .86).add(side.scale(-.02 * long_));
        if (c.solid()) {
            limb(c, from, elbow, .17F, .14F);
            limb(c, elbow, wrist, .14F, .1F);
            limb(c, wrist, to, .16F, .13F);
            for (int i = 0; i < 5; i++) {
                double a = (i - 2) * .42, spread = .14 + .55 * open;
                Vec3 out = side.scale(Math.sin(a) * spread * 1.4).add(other.scale((i == 0 ? -1 : 1) * .22 * open)), knuckle = to.add(dir.scale(.28 + .1 * (2 - Math.abs(i - 2)))).add(out), tip = knuckle.add(dir.scale(.42)).add(out.scale(.25));
                limb(c, to, knuckle, .055F, .045F);
                limb(c, knuckle, tip, .045F, .02F);
            }
        } else if (c.glow()) {
            c.line(from, elbow, .3F, VIOLET, .1F, .16F);
            c.line(elbow, to, .24F, VIOLET, .16F, .24F);
        }
    }
    static void limb(Canvas c, Vec3 a, Vec3 b, float thick, float thin) { limb(c, a, b, thick, thin, HIDE, HIDE_EDGE); }
    /** A limb, a pole or a stem, a piece at a time in one colour and the other. */
    static void limb(Canvas c, Vec3 a, Vec3 b, float thick, float thin, float[] one, float[] other) {
        Vec3 d = b.subtract(a);
        double l = d.length();
        if (l < 1e-3) return;
        int n = Math.max(1, (int) Math.ceil(l / .7));
        float yaw = (float) Math.atan2(-d.x, d.z), pitch = (float) -Math.asin(clamp(d.y / l, -1, 1));
        for (int i = 0; i < n; i++) {
            float k = (i + .5F) / n, r = lerp(k, thick, thin);
            c.box(a.lerp(b, k), r, r, (float) (l / n / 2) + .01F, yaw, pitch, 0, i % 2 == 0 ? one : other, 1);
        }
    }
}
