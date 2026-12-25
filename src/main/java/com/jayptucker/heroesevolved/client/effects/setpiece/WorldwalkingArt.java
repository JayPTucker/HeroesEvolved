package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientSeams;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.worldwalking.Sheathe;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.across;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeIn;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.flat;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.on;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Worldwalking's moves (docs/worldwalking.md) on {@link WorldwalkingShapes}: shards in flight, bodies in pieces, a beat
 * missed, the old land's ground coming up. What stands as long as the server says (the seams) is {@link WorldwalkingBody}.
 * Every tick and size here is {@link WorldwalkingGeometry}'s or the piece's own, which the server strikes by.
 */
final class WorldwalkingArt {
    /** A boulder that has burst, and the age it did: the flight stops there. */
    private static final Map<Active, Float> LANDED = new WeakHashMap<>();
    private static final float[] FIRE = {1, .62F, .25F};

    private WorldwalkingArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case WW_STRUCK -> shatter(c, a.origin(), way(a), a.scale(), t, a.seed(), STRUCK);
            case WW_BREAK -> broken(c, a, t);
            case WW_PASS -> pass(c, a, t);
            case WW_CUT -> cut(c, a, t);
            case WW_PLAN -> plan(c, a.origin(), way(a), a.scale(), smooth(0, Math.max(2, a.seed() * .6F), t) * (1 - smooth(a.seed(), a.seed() + 3, t)), clock(c));
            case WW_THROW -> thrown(c, a, t);
            case WW_ONE_CUT -> oneCut(c, a, t);
            case WW_SCATTER -> scattered(c, a, t);
            case WW_LEFT -> left(c, a, t);
            case WW_HOME -> home(c, a, t);
            case WW_RING -> circling(c, a, t);
            case WW_HANG -> hang(c, a, t);
            case WW_STRIKE -> strike(c, a, t);
            case WW_GATHER -> gather(c, a, t);
            case WW_AHEAD -> ahead(c, a, t);
            case WW_STUCK -> stuck(c, a, t);
            case WW_FORM -> formed(c, a, t);
            case WW_BEAT -> beat(c, a, t);
            case WW_FROZEN -> glassed(c, a, t);
            case WW_FALL -> fall(c, a, t);
            case WW_FAR_BLAST -> farLight(c, a, t);
            case WW_RISE -> rise(c, a, t);
            case WW_SINK -> sink(c, a, t);
            case WW_BOULDER_UP -> { float k = easeOut(t / a.scale()); if (t <= a.scale() + 1) lump(c, a.origin().add(0, -1.3, 0).lerp(a.target(), k), .02F * t, -.4F * k, .38F, state(a)); foot(c, a.origin(), 1.7F, fade(t, 12, 2, 8)); }
            case WW_BOULDER -> boulder(c, a, t);
            case WW_BOULDER_BURST -> burstGround(c, a, t);
            case WW_SLABS -> slabs(c, a, t);
            case WW_LANDSLIDE -> landslide(c, a, t);
            case WW_SPLIT -> split(c, a, t);
            case WW_BURST -> burst(c, a, t);
            case WW_WARM -> warm(c, a, t);
            case WW_HAND -> hand(c, a, t);
            case WW_WAKE -> WorldwalkingWakeArt.draw(c, a, t);
            case WW_SHOP_KEY, WW_SHOP_DOOR, WW_SHOP_SHUT -> WorldwalkingDoorArt.draw(c, a, t);
            default -> WorldwalkingGreatArt.draw(c, a, t);
        }
    }

    // ---- Small helpers

    static Vec3 way(Active a) { return norm(a.target().subtract(a.origin())); }
    static BlockState state(Active a) { BlockState s = Block.stateById(a.seed()); return s.isAir() ? Blocks.STONE.defaultBlockState() : s; }
    /** The middle of the chest of whoever a piece rides on, or where it was cast. */
    static Vec3 chest(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : e.getPosition(c.partial).add(0, e.getBbHeight() * .68, 0); }
    static int shards(Active a) { ClientReserves.Held h = a.entity() < 0 ? null : ClientReserves.get(a.entity(), "worldwalking"); return h == null ? 5 : Math.max(3, Math.round(h.capacity)); }
    private static int salt(Active a) { return (int) (a.start() * 7 + a.seed() * 31) & 1023; }
    /** Out of the way of the eye: what flies past the camera is not drawn across the whole view. */
    private static float clear(Canvas c, Vec3 at) { return smooth(.5F, 1.5F, (float) at.distanceTo(c.camera())); }

    /** Violet and white light on the ground where something of the old land comes through it. */
    static void foot(Canvas c, Vec3 at, float r, float a) { if (c.glow() && a > .01F) { c.glow(at.add(0, .1, 0), r, VIOLET, .55F * a); c.glow(at.add(0, .1, 0), r * .4F, WHITE, .5F * a); } }

    /** Panes of broken time in a ring: they hang, turn a glint round, and are gone. */
    static void stutter(Canvas c, Vec3 at, double r, float k, float t, int seed, int n, double h) {
        if (c.solid() || k <= .01F) return;
        for (int i = 0; i < n; i++) {
            float ang = (i + .7F * hash(seed, i)) / n * TWO_PI;
            double rr = r * (.8 + .4 * hash(seed, i + 9));
            Vec3 p = flat(at, rr, ang, .25 + h * hash(seed, i + 19));
            Vec3[] b = across(new Vec3(cos(ang) + .5 * (hash(seed, i + 29) - .5), .4 * (hash(seed, i + 39) - .5), sin(ang)));
            float s = (float) Math.min(1.4, r / 3) * (.28F + .32F * hash(seed, i + 49)) * (.4F + .6F * k), tilt = hash(seed, i + 59) * TWO_PI;
            Vec3[] q = new Vec3[5];
            for (int j = 0; j < 5; j++) q[j] = on(p, b, tilt + (j + .5 * (hash(seed, i * 7 + j) - .5)) / 5 * TWO_PI, s * (.6 + .6 * hash(seed, i * 11 + j)));
            for (int j = 0; j < 5; j++) if (c.soft()) c.tri(p, q[j], q[(j + 1) % 5], PALE, .34F * k, .22F * k, .22F * k); else c.tri(p, q[j], q[(j + 1) % 5], PALE, .1F * k, .04F * k, .04F * k);
            if (!c.glow()) continue;
            float sw = (t * .06F + hash(seed, i + 69)) % 1;
            c.glow(q[0].lerp(q[2], sw), .22F * s + .05F, WHITE, .6F * k * sin(PI * sw)); c.glow(q[3], .08F, VIOLET, .5F * k);
        }
    }

    // ---- Cuts

    /** The blade's own path is drawn on it (client/ShardBlade); this is the light its cut throws ahead of it. */
    private static void cut(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity body = a.bound(c);
        Vec3 look = way(a), eye = body == null ? a.origin() : body.getEyePosition(c.partial);
        boolean right = !(body instanceof LivingEntity l) || l.getMainArm() == HumanoidArm.RIGHT;
        double slant = a.seed() == 0 ? -48 : a.seed() == 1 ? 52 : 4;
        Vec3 u = WorldwalkingGeometry.slant(look, right ? slant : -slant), mid = eye.add(0, -.25, 0);
        // Rising and across run to the off side, falling runs back.
        float dir = -(right ? 1 : -1), at = WorldwalkingGeometry.CUT_AT, k = unit((t - at + 1) / 3), out = 1 - smooth(at + 1.5F, at + 7, t);
        if (k <= 0 || out <= 0) return;
        double r = Math.min(2.6, a.scale() * .62);
        int n = 18;
        Vec3[] pts = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n * k, ang = (s - .5F) * 1.9F * -dir;
            pts[i] = mid.add(look.scale(Math.cos(ang) * r)).add(u.scale(Math.sin(ang) * r));
            float lead = i / (float) n, end = (float) Math.sqrt(Math.max(0, sin(PI * Math.min(1, s * 1.02F))));
            w[i] = .36F * lead * end * (.4F + .6F * out) + .005F; al[i] = out * (float) Math.sqrt(lead);
        }
        float near = body != null && ConjureArt.self((LivingEntity) body) ? .6F : 1;
        if (c.soft()) { c.ribbon(pts, scaled(w, 1.25F), VIOLET_D, scaled(al, .3F * near)); c.ribbon(pts, w, PALE, scaled(al, .62F * near)); }
        else { c.ribbon(pts, scaled(w, 1.7F), VIOLET, scaled(al, .5F * near)); c.ribbon(pts, scaled(w, .4F), WHITE, scaled(al, .8F * near)); }
    }
    static float[] scaled(float[] v, float k) { float[] out = new float[v.length]; for (int i = 0; i < v.length; i++) out[i] = v[i] * k; return out; }

    /** One shard thrown: it cuts a seam open where it lands, on the tick the server opens it. */
    private static void thrown(Canvas c, Active a, float t) {
        float life = Math.max(1, a.seed());
        double lift = Math.min(1.2, a.origin().distanceTo(a.target()) * .06);
        fly(c, k -> arc(a.origin(), a.target(), lift, k), t / life, 1.8F);
        if (c.glow()) {
            c.glow(a.origin(), .45F, WHITE, .6F * (1 - t / 4));
            float e = t - life;
            if (e >= 0 && e < 8) { c.glow(a.target(), .9F, WHITE, .6F * (1 - e / 5)); c.glow(a.target(), 1.3F, VIOLET, .5F * (1 - e / 8)); }
        }
    }

    /** One Cut: a line drawn through everything at once. */
    private static void oneCut(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 from = a.origin(), to = a.target();
        float run = easeOut(t / 4), fa = 1 - smooth(4, 14, t);
        Vec3 at = from.lerp(to, run);
        Vec3[] pts = {from, from.lerp(at, .5), at};
        if (c.soft()) c.ribbon(pts, new float[]{.02F, .2F, .06F}, PALE, new float[]{.2F * fa, .75F * fa, .9F * fa});
        else {
            c.ribbon(pts, new float[]{.05F, .5F, .2F}, VIOLET, new float[]{0, .6F * fa, .8F * fa});
            c.ribbon(pts, new float[]{.01F, .13F, .06F}, WHITE, new float[]{.2F * fa, fa, fa});
            c.glow(at, 1.3F, WHITE, .8F * (1 - smooth(3, 7, t)));
        }
    }

    /** A shot met by the blade falls in two. */
    private static void split(Canvas c, Active a, float t) {
        Vec3 d = way(a), side = across(d)[0];
        for (int s = -1; s <= 1; s += 2) {
            Vec3 at = a.origin().add(d.scale(.35 * t * (1 - t / 40))).add(side.scale(s * .09 * t)).add(0, -.012 * t * t, 0), f = turn(d, Vec3.ZERO, side, .35 * t * s);
            sliver(c, at.subtract(f.scale(.22)), at.add(f.scale(.22)), .05, side, 1 - smooth(12, 18, t), OLD_HAZE);
        }
        if (c.glow()) { c.glow(a.origin(), .9F, WHITE, .8F * (1 - t / 5)); c.glow(a.origin(), 1.2F, VIOLET, .5F * (1 - t / 9)); }
    }

    /** Two seams crossing where they shut. */
    private static void burst(Canvas c, Active a, float t) {
        for (int i = 0; i < 3; i++) shatter(c, a.origin().add(flat(Vec3.ZERO, .5, i * 2.1, .25 * i)), new Vec3(cos(i * 2.1F), .3, sin(i * 2.1F)), .7F, t, a.seed() + i, BREAKING);
        if (!c.glow()) return;
        c.glow(a.origin(), a.scale(), WHITE, .55F * (1 - t / 7)); c.glow(a.origin(), a.scale() * .8F, VIOLET, .5F * (1 - t / 12));
        c.ring(a.origin(), toEye(c, a.origin()), .3F + easeOut(t / 14) * a.scale(), .22F, 0, TWO_PI, PALE, .7F * (1 - smooth(4, 15, t)));
    }
    static Vec3 toEye(Canvas c, Vec3 at) { return norm(c.camera().subtract(at)); }

    // ---- In pieces

    /** A body's pieces between two places: each leaves its own place on the body, goes wide, and finds it again on the other. */
    static void scatter(Canvas c, LivingEntity body, Vec3 from, float yawFrom, Vec3 to, float yawTo, float k, float t, float wide, float lift) {
        if (k <= 0 || k >= 1 || body == null) return;
        double tall = body.getBbHeight();
        for (int i = 0; i < SkinColours.COUNT; i++) {
            float kk = unit((k - .2F * hash(506, i)) / .8F), e = kk * kk * (3 - 2 * kk);
            Vec3 a = SkinColours.at(from, yawFrom, tall, i), b = SkinColours.at(to, yawTo, tall, i);
            Vec3 out = norm(new Vec3(hash(507, i) - .5, hash(508, i) - .35, hash(509, i) - .5));
            float w = wide * .75F * (.4F + .8F * hash(510, i));
            Vec3 p = place(a, b, out, w, lift, e), before = place(a, b, out, w, lift, Math.max(0, e - .05F)), f = p.subtract(before);
            if (p.distanceToSqr(c.camera()) < .9) continue;
            f = f.lengthSqr() < 1e-6 ? out : f.normalize();
            // Each turns as it goes, and lies flat again on the body.
            Vec3 x = turn(across(f)[0], Vec3.ZERO, f, t * .3 + i);
            double s = .12 + .15 * hash(514, i);
            sliver(c, p.subtract(f.scale(s * .8)), p.add(f.scale(s)), s * .55, x, i % 3 == 0 ? 1 : .35F, i % 3 == 0 ? STEEL : SkinColours.of(body, i));
            if (c.glow() && i % 3 == 1) {
                Vec3[] tail = new Vec3[5];
                for (int j = 0; j < 5; j++) tail[j] = place(a, b, out, w, lift, Math.max(0, e - .16F * (1 - j / 4F)));
                c.ribbon(tail, new float[]{0, .02F, .04F, .05F, .06F}, VIOLET, new float[]{0, .15F, .3F, .45F, .6F});
            }
        }
    }
    private static Vec3 place(Vec3 a, Vec3 b, Vec3 out, float wide, float lift, float e) { double h = Math.sin(Math.PI * e); return a.lerp(b, e).add(out.scale(wide * h)).add(0, lift * h, 0); }

    /** Step Aside: apart where they stood, then through the air to where they come together again. */
    private static void scattered(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity body)) return;
        float yaw = body.yBodyRotO + wrapDegrees(body.yBodyRot - body.yBodyRotO) * c.partial;
        if (a.seed() == 0) {
            // Until the server says where to, they hang about where the body was.
            if (SetPieceClient.superseded(a, java.util.Set.of(Piece.WW_SCATTER, Piece.WW_FORM), c.level.getGameTime())) return;
            float k = .5F * easeOut(t / 7);
            scatter(c, body, a.origin(), yaw, a.origin(), yaw, Math.max(.02F, k), clock(c), 1.05F, .25F);
            shatter(c, a.origin().add(0, 1.1, 0), toEye(c, a.origin().add(0, 1.1, 0)), .75F, t, salt(a), BREAKING);
            return;
        }
        float life = a.seed();
        // Those who were already apart go on from where they hung.
        boolean apart = life <= 6;
        scatter(c, body, a.origin(), yaw, a.target(), yaw, apart ? .5F + .5F * unit(t / life) : unit(t / life), clock(c), 1.05F, .25F);
        if (apart) for (int i = 0; i < 3; i++) if (c.glow()) {
            // The way they went.
            Vec3 lift = new Vec3(0, .5 + .45 * i, 0), p = a.origin().add(lift), q = a.target().add(lift);
            float k = easeOut(t / life);
            c.ribbon(new Vec3[]{p.lerp(q, Math.max(0, k - .7)), p.lerp(q, k - .3 * k), p.lerp(q, k)}, new float[]{0, .09F, .15F}, i == 1 ? PALE : VIOLET, new float[]{0, .25F * (1 - smooth(life, life + 5, t)), .4F * (1 - smooth(life, life + 4, t))});
        }
        form(c, a.target().add(0, 1.05, 0), t - life + 1, 1);
    }

    /** The light a body comes together in. */
    static void form(Canvas c, Vec3 at, float e, float s) {
        if (!c.glow() || e < 0 || e > 10) return;
        c.glow(at, .9F * s, WHITE, .4F * (1 - e / 7)); c.glow(at, 1.6F * s, VIOLET, .5F * (1 - e / 10));
    }

    private static void formed(Canvas c, Active a, float t) {
        Vec3 at = chest(c, a);
        form(c, at, t, a.scale());
        if (!c.glow()) return;
        // Going in, a ring opens out from them; coming back, or mended, one closes.
        float k = a.seed() == 1 ? easeOut(t / 12) : 1 - easeOut(t / 12);
        c.ring(at, toEye(c, at), .2F + 1.9F * a.scale() * k, .14F, 0, TWO_PI, VIOLET, .7F * (1 - smooth(6, 14, t)));
        c.ring(at, toEye(c, at), .2F + 1.9F * a.scale() * k, .05F, 0, TWO_PI, WHITE, .8F * (1 - smooth(6, 14, t)));
    }

    /** Broken, or broken open on purpose. */
    private static void broken(Canvas c, Active a, float t) {
        Vec3 at = chest(c, a);
        Vec3 feet = at.add(0, -1.15, 0);
        shatter(c, at, toEye(c, at), .85F, t, salt(a), BREAKING);
        for (int i = 0; i < 4; i++) shatter(c, flat(at, .7, i * 1.6, .3 * (i % 2)), new Vec3(cos(i * 1.6F), .2, sin(i * 1.6F)), .42F, t, salt(a) + i + 1, BREAKING);
        stutter(c, feet, 1.2 + 2.2 * easeOut(t / 10), 1 - smooth(6, 20, t), clock(c), salt(a), 14, 2.6);
        if (!c.glow()) return;
        c.glow(at, 3.2F, WHITE, .5F * (1 - t / 6)); c.glow(at, 2.4F, VIOLET, .6F * (1 - t / 14));
        c.ring(feet.add(0, .06, 0), UP, .5F + .5F * t, .3F, 0, TWO_PI, a.seed() == 1 ? VIOLET : PALE, .7F * (1 - t / 15));
    }

    /** What was left behind goes through whoever struck at it, and home. */
    private static void left(Canvas c, Active a, float t) {
        Vec3 heart = chest(c, a);
        for (int i = 0; i < a.seed(); i++) {
            Vec3 from = a.origin().add(new Vec3(hash(61, i) - .5, .8 * (hash(62, i) - .5), hash(63, i) - .5).scale(3)), mid = a.origin().add(new Vec3(0, .3 * (hash(64, i) - .5), 0));
            float k = (t - .4F * i) / 9;
            fly(c, q -> q < .4 ? from.lerp(mid, q / .4) : mid.lerp(heart, (q - .4) / .6), k, 1.2F);
        }
        if (c.glow()) c.glow(a.origin(), 1, WHITE, .5F * fade(t - 2, 6, 1, 5));
    }

    // ---- Shards on their way

    /** One coming home, bent through a foe if it was aimed at one: {@link Sheathe#path} is where its hits land. */
    private static void home(Canvas c, Active a, float t) {
        float life = Math.max(1, a.seed()), k = unit(t / life), e = k * k * (3 - 2 * k);
        Vec3 heart = chest(c, a), via = a.target().distanceToSqr(a.origin()) < .01 ? null : a.target();
        fly(c, q -> Sheathe.path(a.origin(), via, heart, q), t <= 0 ? .001 : e, 1.7F * a.scale());
        float done = t - life;
        if (c.glow() && done >= 0 && done < 7) { c.glow(heart, .5F, WHITE, .45F * (1 - done / 5)); c.glow(heart, .7F, VIOLET, .4F * (1 - done / 7)); }
    }

    /** None were out: the ones at home leave, turn once round and are back. */
    private static void circling(Canvas c, Active a, float t) {
        Vec3 heart = chest(c, a);
        int n = shards(a);
        for (int i = 0; i < n; i++) {
            double base = i * Math.PI * 2 / n;
            fly(c, k -> on(heart.add(0, -.25, 0), new Vec3[]{new Vec3(1, .08, 0), new Vec3(0, -.05, 1)}, base + k * Math.PI * 2.2, .35 + (a.scale() - .35) * Math.sin(Math.PI * k)), t / a.seed(), 1.7F);
        }
        if (c.glow()) c.ring(heart.add(0, -.25, 0), UP, .35F + (a.scale() - .35F) * sin(PI * unit(t / a.seed())), .24F, 0, TWO_PI, VIOLET, .4F * sin(PI * unit(t / a.seed())));
    }

    /** Held: out of its seam, it hangs pointing at the foe until it is let go. */
    private static void hang(Canvas c, Active a, float t) {
        for (Active s : SetPieceClient.running(Piece.WW_STRIKE)) if (s.start() >= a.start() && s.origin().distanceToSqr(a.target()) < .02) return;
        float in = WorldwalkingGeometry.HANG_TICKS - 1;
        if (t < in) { float k = unit(t / in), e = k * k * (3 - 2 * k); fly(c, q -> arc(a.origin(), a.target(), .5, q), Math.max(.001, Math.min(.999, e)), 1.7F); return; }
        Entity foe = a.bound(c);
        Vec3 aim = foe == null ? a.target().add(0, -1, 0) : foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5, 0);
        Vec3 f = norm(aim.subtract(a.target())), q = a.target().add(0, .05 * sin(clock(c) * .3F + a.seed()), 0).add(f.scale(-.2 * smooth(in, in + 8, t)));
        float out = 1 - smooth(a.piece().ticks - 6, a.piece().ticks, t);
        sliver(c, q.subtract(f.scale(.34)), q.add(f.scale(.38)), .1, null, out, STEEL);
        if (c.glow()) { c.glow(q, .5F, VIOLET, .55F * out); c.ribbon(new Vec3[]{q, q.add(f.scale(.8))}, .05F, PALE, .4F * out, 0); }
    }
    private static void strike(Canvas c, Active a, float t) {
        Vec3 d = way(a), from = a.origin().subtract(d.scale(.2)), to = a.target().add(d.scale(1.4));
        float at = a.seed() % 3;
        fly(c, k -> from.lerp(to, k), Math.max(.001, (t - at + .5F) / 3.5F), 2.3F);
        if (c.glow() && t > at + 1.5F) c.glow(a.target(), .7F, WHITE, .5F * (1 - (t - at - 1.5F) / 4));
    }

    /** In the air: they gather under the feet and burst. */
    private static void gather(Canvas c, Active a, float t) {
        Vec3 feet = a.origin();
        Entity body = a.bound(c);
        Vec3 now = body == null ? feet : body.getPosition(c.partial);
        int n = a.seed();
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n;
            if (t < 3) fly(c, k -> flat(feet, 1.9 * (1 - k) + .25, ang + 1.4 * k, .3 * (1 - k) - .05), .02 + t / 3 * .96, 1.6F);
            else fly(c, k -> flat(feet.lerp(now, Math.min(1, k * 1.4)), .25 + .7 * k, ang + 1.4 + 2.4 * k, -.2 + .9 * k), (t - 3) / 9, 1.6F);
        }
        if (c.glow()) {
            float e = t - 2.5F;
            c.glow(feet, 1.5F, WHITE, .55F * fade(e, 6, .5F, 5)); c.glow(feet, 1.9F, VIOLET, .5F * fade(e, 10, .5F, 9));
            if (e > 0) c.ring(feet.add(0, .04, 0), UP, .4F + .32F * e, .28F, 0, TWO_PI, PALE, .7F * (1 - e / 12));
        }
        if (c.soft() && t < 5) c.disc(feet.add(0, .02, 0), UP, 1.2F, PALE, .4F * fade(t, 5, 2, 2), 0);
    }

    /** Sprinting: past you and on, clearing the way, then back. */
    private static void ahead(Canvas c, Active a, float t) {
        Vec3 d = way(a), heart = chest(c, a);
        Vec3[] b = across(d);
        int n = Math.max(3, a.seed());
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n + .4, r = .5 + .5 * (i % 2);
            Vec3 start = on(a.origin(), b, ang, r * .8), end = on(a.target(), b, ang + .9, r * 1.5);
            if (t < 6) fly(c, k -> start.lerp(end, k), Math.max(.001, t / 6), 2.2F);
            else { float k = (t - 6) / 8; fly(c, q -> arc(end, heart, 1.6 * Math.cos(ang), q), k <= 0 ? .001 : easeIn(k), 1.8F); }
        }
        if (c.glow() && t < 9) {
            Vec3 at = a.origin().lerp(a.target(), unit(t / 6));
            c.ring(at, d, 1.1F, .3F, 0, TWO_PI, VIOLET, .45F * (1 - smooth(5, 9, t)));
        }
    }

    /** One of the broken pieces, stuck in the ground till it is walked over. */
    private static void stuck(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        if (t < 6) { fly(c, k -> arc(a.target(), at, 1.3, k), Math.max(.001, easeOut(t / 6)), 1.6F); return; }
        for (Active h : SetPieceClient.running(Piece.WW_HOME)) if (h.start() > a.start() && h.target().distanceToSqr(at) < .01) return;
        float ang = a.seed() * 2.4F, last = 1 - smooth(a.piece().ticks - 8, a.piece().ticks, t), pulse = .5F + .5F * sin(clock(c) * .16F + ang);
        Vec3 tilt = norm(new Vec3(.45 * cos(ang), 1, .45 * sin(ang)));
        sliver(c, at.subtract(tilt.scale(.12)), at.add(tilt.scale(.52)), .1, new Vec3(-sin(ang), 0, cos(ang)), last, STEEL);
        if (!c.glow()) return;
        c.glow(at.add(tilt.scale(.3)), .45F, VIOLET, (.4F + .2F * pulse) * last);
        c.ring(at.add(0, .04, 0), UP, .28F + .16F * pulse, .08F, 0, TWO_PI, VIOLET, (.3F + .3F * pulse) * last);
        float land = t - 6;
        c.glow(at, .8F, WHITE, .6F * (1 - land / 4));
    }

    // ---- The heart that skips

    private static void beat(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 heart = chest(c, a), feet = e == null ? a.origin().add(0, -1.2, 0) : e.getPosition(c.partial);
        float r = a.scale();
        boolean self = e instanceof LivingEntity body && ConjureArt.self(body);
        if (a.seed() > 0) {
            // Heard first: a thump in the chest and a ring of light out over the ground it will reach.
            if (c.glow() && t < 12 && !self) { c.glow(heart, .5F + .05F * t, WHITE, .8F * (1 - t / 7)); c.glow(heart, 1.2F + .1F * t, VIOLET, .6F * (1 - t / 12)); }
            if (t < 13) {
                float at = .4F + (r - .4F) * easeOut(t / 11), fa = 1 - smooth(5, 13, t);
                if (c.soft()) c.ring(feet.add(0, .05, 0), UP, at, .34F, 0, TWO_PI, VIOLET_D, .45F * fa);
                else if (c.glow()) { c.ring(feet.add(0, .06, 0), UP, at, .28F, 0, TWO_PI, VIOLET, .6F * fa); c.ring(feet.add(0, .07, 0), UP, at, .06F, 0, TWO_PI, WHITE, .7F * fa); }
            }
            // The panes gather out of nothing, closing in to where the beat will stop.
            if (a.seed() > 14 && t < a.seed()) { float g = smooth(4, a.seed(), t); stutter(c, feet, r * (.62 + .4 * (1 - g)), .8F * g, clock(c), 7, 16, 2.6); }
            return;
        }
        float hold = WorldwalkingGeometry.BEAT_HOLDS, k = 1 - smooth(hold, hold + 5, t);
        stutter(c, feet, r * .62, k, 40, 7, 16, 2.6);
        if (!c.glow()) return;
        if (!self) c.glow(heart, 4.5F, WHITE, .4F * (1 - t / 4));
        c.ring(feet.add(0, .06, 0), UP, r * .98F, .22F, 0, TWO_PI, PALE, .6F * k);
        // It goes on again.
        float on = t - hold;
        if (on > 0 && on < 10) c.ring(feet.add(0, .06, 0), UP, r + .3F * on, .3F, 0, TWO_PI, VIOLET, .6F * (1 - on / 10));
    }

    /** One stopped mid-step: glass over it, till the beat goes on. */
    private static void glassed(Canvas c, Active a, float t) {
        float life = a.seed(), k = smooth(0, 1.5F, t) * (1 - smooth(life - 1, life + 1, t));
        Vec3 mid = a.origin(), feet = a.target();
        float h = a.scale();
        Entity e = a.bound(c);
        double wide = e == null ? .4 : Math.max(.25, e.getBbWidth() * .75);
        if (k > 0 && !c.solid()) {
            for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + hash(a.entity(), i);
                Vec3 out = new Vec3(cos(ang), .15 * (hash(a.entity(), i + 9) - .5), sin(ang)), at = flat(feet, wide, ang, h * (.2 + .62 * hash(a.entity(), i + 19)));
                Vec3[] b = across(out);
                float s = h * (.2F + .1F * hash(a.entity(), i + 29));
                for (int j = 0; j < 5; j++) c.tri(at, on(at, b, j * TWO_PI / 5, s), on(at, b, (j + 1) * TWO_PI / 5, s), PALE, (c.soft() ? .32F : .1F) * k, (c.soft() ? .2F : .05F) * k, (c.soft() ? .2F : .05F) * k);
                if (c.glow()) { float sw = (t * .04F + hash(a.entity(), i + 39)) % 1; c.glow(on(at, b, 0, s).lerp(on(at, b, 2.5, s), sw), .1F + .06F * h, WHITE, .55F * k * sin(PI * sw)); }
            }
            if (c.glow()) c.glow(mid, h * .6F, PALE, .22F * k);
        }
        shatter(c, mid, toEye(c, mid), .34F * h + .15F, t - life, a.entity() & 1023, EDGES);
    }

    // ---- Through the glass

    /** A seam as something goes through it. */
    private static void pass(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Vec3 n = toEye(c, a.origin());
        float k = easeOut(t / 10), fa = 1 - smooth(3, 13, t);
        c.glow(a.origin(), .8F + .3F * a.scale(), PALE, .5F * (1 - t / 8));
        for (int i = 0; i < 2; i++) c.ring(a.origin(), n, (a.seed() == 0 ? 1 - k : k) * (.5F + .35F * a.scale()) + .1F + .22F * i, .12F, 0, TWO_PI, i == 0 ? WHITE : VIOLET, .6F * fa);
    }

    /** A body falling through, or thrown back out. */
    private static void fall(Canvas c, Active a, float t) {
        Vec3 d = way(a);
        float s = a.scale();
        shatter(c, a.origin(), d, s * .8F, t, salt(a), BREAKING);
        if (!c.glow()) return;
        c.glow(a.origin(), 1.6F * s, OLD_HAZE, .5F * (1 - t / 10)); c.glow(a.origin(), 1.1F * s, WHITE, .5F * (1 - t / 5));
        c.ring(a.origin(), d, s * (.4F + 1.3F * easeOut(t / 12)), .16F, 0, TWO_PI, VIOLET, .7F * (1 - smooth(4, 14, t)));
        if (a.seed() == 1) for (int i = 0; i < 5; i++) {
            // Thrown: streaks behind it.
            Vec3[] b = across(d);
            Vec3 at = on(a.origin(), b, i * 1.26, .3 * s).add(d.scale(.9 * t));
            c.ribbon(new Vec3[]{at.subtract(d.scale(1.8)), at}, .09F, PALE, 0, .5F * (1 - smooth(3, 9, t)));
        }
    }

    /** What went off in the old land lights every seam onto it. */
    private static void farLight(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        for (ClientSeams.Seam s : ClientSeams.all()) if (s.land == a.entity()) c.glow(s.at(c.partial), .8F + .4F * s.length, FIRE, .7F * fade(t, 24, 2, 20) * s.open(c.partial));
    }
    /** And there it is, seen through them ({@link OldWalkView}). */
    static void farBlast(Canvas c, Vec3 at, float t) {
        if (t < 0 || t > 30) return;
        float r = 3.4F * easeOut(t / 12), fa = 1 - smooth(8, 28, t);
        if (c.glow()) { c.glow(at, r * 1.6F, FIRE, .8F * fa); c.glow(at, r * .8F, WHITE, .9F * (1 - smooth(2, 12, t))); c.ring(at, toEye(c, at), r * 1.3F, .5F, 0, TWO_PI, OLD_HAZE, .6F * (1 - smooth(4, 20, t))); }
        if (c.soft()) for (int i = 0; i < 14; i++) {
            Vec3 d = norm(new Vec3(hash(71, i) - .5, hash(72, i) - .3, hash(73, i) - .5));
            c.glow(at.add(d.scale(r * (.6 + .5 * hash(74, i)))).add(0, .03 * t, 0), 1 + .05F * t, mix(FIRE, STEEL_D, smooth(3, 14, t)), .6F * fa);
        }
    }

    // ---- Borrowed ground

    /** One block on its way up out of the seam; the server sets the real one down as it arrives. */
    private static void rise(Canvas c, Active a, float t) {
        float life = Math.max(1, a.scale()), k = easeOut(t / life);
        // Its last pose is a hair inside the real block, so it waits there while that one comes and is drawn: a client busy
        // with new land can take half a second over it. Broken or gone before then, it goes too.
        if (t < life + 4 || Minecraft.getInstance().level.getBlockState(BlockPos.containing(a.origin())).is(state(a).getBlock())) c.block(state(a), a.target().lerp(a.origin(), k), .498F, .498F, .498F, 0, 0, 0);
        foot(c, a.target().add(0, .6, 0), .9F, fade(t, 11, 2, 7));
        if (c.glow() && t > life - 1) c.glow(a.origin(), .9F, WHITE, .22F * (1 - (t - life + 1) / 4));
    }
    private static void sink(Canvas c, Active a, float t) {
        float k = easeIn(t / a.scale());
        if (t < a.scale()) c.block(state(a), a.origin().lerp(a.target(), k), .497F * (1 - .3F * k), .497F, .497F * (1 - .3F * k), 0, 0, 0);
        foot(c, a.target().add(0, .6, 0), .7F, .7F * fade(t, 13, 2, 8));
    }

    /** A torn-out lump of the old land, turned as one: turf on top, what it was cut from below. */
    static void lump(Canvas c, Vec3 at, float yaw, float pitch, float s, BlockState of) {
        if (!c.solid()) return;
        BlockState top = of.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || of.is(net.minecraft.tags.BlockTags.DIRT) ? Blocks.GRASS_BLOCK.defaultBlockState() : of, mid = top == of ? of : Blocks.DIRT.defaultBlockState();
        float cy = cos(yaw), sy = sin(yaw), cp = cos(pitch), sp = sin(pitch);
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 2 || y < 0 && Math.abs(x) + Math.abs(z) > 1) continue;
            // As Canvas.box turns: tipped about its own x, then round.
            double py = y * cp - z * sp, pz = y * sp + z * cp, px = x * cy - pz * sy;
            c.block(y > 0 ? top : y == 0 ? mid : of, at.add(px * 2 * s, py * 2 * s, (x * sy + pz * cy) * 2 * s), s, s, s, yaw, pitch, 0);
        }
    }

    private static Vec3 flight(Active a, float t) { return a.origin().add(a.target().subtract(a.origin()).scale(t)).add(0, -.025 * t * t, 0); }
    private static void boulder(Canvas c, Active a, float t) {
        Float landed = LANDED.get(a);
        if (landed == null) for (Active b : SetPieceClient.running(Piece.WW_BOULDER_BURST)) {
            float when = b.start() - a.start();
            if (when > 0 && flight(a, when).distanceToSqr(b.origin()) < 16) LANDED.put(a, landed = when);
        }
        if (landed != null && t > landed) return;
        Vec3 d = a.target().subtract(a.origin()), at = flight(a, t);
        float yaw = (float) Math.atan2(-d.x, d.z);
        lump(c, at, yaw, -.35F * t, .38F, state(a));
        if (c.glow()) c.ribbon(new Vec3[]{flight(a, Math.max(0, t - 5)), flight(a, Math.max(0, t - 2.5F)), at}, new float[]{0, .5F, .9F}, VIOLET, new float[]{0, .15F, .3F});
    }

    private static void burstGround(Canvas c, Active a, float t) {
        BlockState of = state(a);
        Vec3 d = way(a);
        for (int i = 0; i < 20; i++) {
            Vec3 v = new Vec3(hash(81, i) - .5, .25 + .6 * hash(82, i), hash(83, i) - .5).scale(.55).add(d.scale(-.08)), p = a.origin().add(v.scale(t)).add(0, -.032 * t * t, 0);
            float s = (.1F + .16F * hash(84, i)) * (1 - smooth(14, 24, t));
            c.block(i % 4 == 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : i % 4 == 1 ? Blocks.DIRT.defaultBlockState() : of, p, s, s, s, t * .3F + i, t * .2F * (hash(85, i) - .3F), 0);
        }
        if (c.glow()) {
            c.glow(a.origin(), 2.2F, WHITE, .5F * (1 - t / 6)); c.glow(a.origin(), 1.9F, VIOLET, .45F * (1 - t / 11));
            c.ring(a.origin().add(0, .1, 0), UP, .6F + .28F * t, .3F, 0, TWO_PI, PALE, .7F * (1 - t / 14));
        }
        if (c.soft()) for (int i = 0; i < 9; i++) c.glow(flat(a.origin(), .4 + .14 * t, i * .7, .2 + .03 * t), .5F + .05F * t, STEEL_D, .3F * (1 - smooth(4, 20, t)));
    }

    /** Two slabs of it close on a foe like a pair of hands. */
    private static void slabs(Canvas c, Active a, float t) {
        Vec3 side = way(a);
        float up = easeOut(t / 4), shut = easeIn((t - 3) / 3), hold = 1 - smooth(26, 36, t), yaw = (float) Math.atan2(-side.x, side.z), h = Math.max(1.6F, a.scale() * 1.15F);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 foot = a.origin().add(side.scale(s * (lerp(shut, 2.4F, .55F))));
            for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x++) {
                Vec3 along = new Vec3(-side.z, 0, side.x);
                BlockState of = y == 2 ? Blocks.GRASS_BLOCK.defaultBlockState() : y == 1 ? Blocks.DIRT.defaultBlockState() : state(a);
                c.block(of, foot.add(along.scale(x * .62)).add(0, h * (y + .5) / 3 - (h + .3) * (1 - up * hold), 0), .31F, h / 6, .24F, yaw, 0, 0);
            }
            foot(c, foot, .9F, fade(t, 12, 2, 8));
        }
        if (c.glow() && t > 6) {
            Vec3 mid = a.origin().add(0, h * .5, 0);
            float e = t - 6;
            c.glow(mid, 1.7F, WHITE, .5F * (1 - e / 5)); c.ring(mid, side, .4F + .28F * e, .2F, 0, TWO_PI, PALE, .7F * (1 - e / 10));
        }
    }

    /** A slope of the old land pours out of the seam, rolling over itself, and settles into the ground. */
    private static void landslide(Canvas c, Active a, float t) {
        Vec3 d = way(a), side = new Vec3(-d.z, 0, d.x);
        float front = .85F * Math.min(t, 16), sink = smooth(20, 46, t);
        for (int i = 0; i < 84; i++) {
            float born = 13 * hash(91, i), e = t - born * 1.1F;
            if (e < 0) continue;
            double go = Math.min(front, .85 * e * (1 + .25 * hash(92, i))), across = (hash(93, i) - .5) * 2 * a.scale() * (.7 + .05 * go);
            float hump = (float) Math.max(0, 1 - Math.abs(front - go - 1.8) / 6) * (1 - .55F * smooth(16, 26, t)), roll = (float) go * 1.15F + i, s = .24F + .26F * hash(94, i);
            Vec3 p = a.origin().add(d.scale(go)).add(side.scale(across)).add(0, (hash(95, i) * 1.5 + .15) * hump + .1 - 1.1 * sink, 0);
            int kind = i % 5;
            c.block(kind < 2 ? Blocks.DIRT.defaultBlockState() : kind == 2 ? Blocks.GRASS_BLOCK.defaultBlockState() : kind == 3 ? Blocks.STONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState(), p, s, s, s, (float) Math.atan2(-d.x, d.z), roll, .3F * hash(96, i));
        }
        if (c.soft() && t < 34) for (int i = 0; i < 12; i++) c.glow(a.origin().add(d.scale(front - .3 * i)).add(side.scale((hash(97, i) - .5) * 4.4)).add(0, .7 + .7 * hash(98, i), 0), 1.1F + .03F * t, new float[]{.62F, .55F, .45F}, .34F * (1 - smooth(14, 34, t)));
        foot(c, a.origin(), 2.2F, fade(t, 24, 2, 12));
        if (c.glow() && t < 20) c.ring(a.origin().add(d.scale(front)).add(0, .3, 0), d, 1.6F, .4F, 0, TWO_PI, OLD_HAZE, .2F * (1 - smooth(12, 20, t)));
    }

    // ---- Friends

    /** Old Sun: an evening's warmth reaches a friend out of the seam. */
    private static void warm(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Vec3 friend = chest(c, a), from = a.target();
        for (int j = 0; j < 3; j++) {
            Vec3[] pts = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            float head = easeOut(t / 14), fa = 1 - smooth(12, 23, t);
            for (int i = 0; i < 9; i++) {
                float k = Math.max(0, head - .5F * (1 - i / 8F));
                pts[i] = arc(from, friend, .5 + .3 * j, k).add(.16 * sin(k * 7 + j * 2.1F + t * .2F), .1 * cos(k * 6 + j), .16 * cos(k * 7 + j * 2.1F));
                w[i] = .13F * i / 8; al[i] = .4F * fa * i / 8;
            }
            c.ribbon(pts, w, OLD_HAZE, al);
        }
        c.glow(friend, .9F, OLD_HAZE, .35F * fade(t, 24, 9, 10));
    }

    /** A hand taken: a loop of light ties the two together until they step. */
    private static void hand(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Vec3 friend = chest(c, a), from = a.origin();
        float k = easeOut(t / 6), fa = 1 - smooth(15, 23, t);
        for (int s = -1; s <= 1; s += 2) {
            Vec3[] pts = new Vec3[13];
            Vec3 side = across(norm(friend.subtract(from)))[1];
            for (int i = 0; i < 13; i++) { double q = i / 12.0 * k; pts[i] = from.lerp(friend, q).add(side.scale(s * .22 * Math.sin(q * Math.PI * 2 + t * .35))); }
            c.ribbon(pts, .09F, s < 0 ? VIOLET : PALE, .6F * fa, .6F * fa);
        }
        c.ring(friend.add(0, -.3, 0), UP, .55F, .12F, 0, TWO_PI, VIOLET, .5F * fa * k); c.glow(from, .4F, WHITE, .5F * fa);
    }

    /** The seam opened behind a move's own drawing, for pieces that aren't seams the server keeps. */
    static void opening(Canvas c, Vec3 at, Vec3 along, @Nullable Vec3 normal, float length, float wide, float open, float t, int seed) { seam(c, eye(c.camera(), at, along, normal, length, wide, open, seed), open, t, 1, 0, seed); }
}
