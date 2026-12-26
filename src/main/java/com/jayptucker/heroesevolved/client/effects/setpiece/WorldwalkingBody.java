package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.ClientSeams;
import com.jayptucker.heroesevolved.client.ClientWaymarks;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.WorldwalkingShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * What lasts as long as the server says it does: every seam's rim, the shard that pins it and the panes that fall when it
 * shuts ({@link ClientSeams}; the land behind it is {@link OldLandView}'s), and the light round a Worldwalker who is
 * surging, listening to their own heart or holding a seam's far end in their fist. The shards in the skin and the blade in
 * the hand are {@code client/ShardBlade}'s.
 */
final class WorldwalkingBody {
    private WorldwalkingBody() {}

    static boolean live() { return ClientSeams.any() || ClientWaymarks.any() || ClientReserves.any("worldwalking"); }

    static void drawLive(Canvas c) {
        float t = clock(c), p = c.partial;
        LivingEntity self = Minecraft.getInstance().player;
        for (ClientSeams.Seam s : ClientSeams.all()) {
            Vec3 at = s.at(p);
            double far = at.distanceToSqr(c.camera());
            if (far > 200 * 200) continue;
            float open = s.open(p), gone = s.gone(p);
            // The one its bearer looks at brightens, so they know which they would come out of.
            float look = 0;
            if (self != null && s.land == self.getId() && !s.shut() && !s.door() && far > 9) {
                Vec3 to = at.subtract(self.getEyePosition(p));
                double off = to.normalize().dot(self.getViewVector(p)), wide = Math.atan2(s.length * .5 + .4, to.length());
                look = smooth((float) Math.cos(wide * 1.25), (float) Math.cos(wide * .6), (float) off);
            }
            if (open > .003F) seam(c, eye(c.camera(), at, s.along, s.flat() ? UP : null, s.length, s.width, open, s.seed), open, t, 1, .5F * look, s.seed);
            if (c.glow()) {
                if (look > .01F) c.glow(at, s.length * .5F + .5F, PALE, .22F * look * open);
                // A flash as it is cut.
                float cut = 1 - s.age(p) / 6;
                if (cut > 0) c.glow(at, .5F + .25F * s.length, WHITE, .55F * cut);
            }
            if (s.shard >= 0 && !s.shut()) pin(c, at.add(s.along.scale(s.length / 2)), s.along, t);
            if (s.shut()) { if (s.slam) snap(c, at, s.length, gone - 2.5F, s.seed, 1); else if (c.glow()) c.glow(at, .5F * s.length, VIOLET, .3F * (1 - gone / 12)); }
        }
        for (ClientWaymarks.Mark m : ClientWaymarks.marks()) if (m.at().distanceToSqr(c.camera()) < 160 * 160) mark(c, m, t);
        if (!ClientWaymarks.choosing().isEmpty()) {
            ClientWaymarks.keep(id -> { Held h = ClientReserves.get(id, "worldwalking"); return c.level.getEntity(id) != null && (h == null || h.flag(WorldwalkingService.CHOOSING) || h.since(WorldwalkingService.CHOOSING, 0) == 0 && c.level.getGameTime() - ClientWaymarks.choosing().get(id).since() < 8); });
            ClientWaymarks.choosing().forEach((id, w) -> { if (c.level.getEntity(id) instanceof LivingEntity body) choices(c, body, w, t); });
        }
        for (Held held : ClientReserves.drawn("worldwalking")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.isInvisible()
                    || body.position().distanceToSqr(c.camera()) > 200 * 200) continue;
            bearer(c, held, body, t);
        }
    }

    /** The tip of the blade left standing in the ground: steel in a small seam of its own, and a light that can be found from far off. */
    private static void mark(Canvas c, ClientWaymarks.Mark m, float t) {
        long now = c.level.getGameTime();
        float k = smooth(0, 6, now - m.since() + c.partial) * (m.gone() == Long.MAX_VALUE ? 1 : 1 - smooth(0, 14, now - m.gone() + c.partial));
        if (k <= .01F) return;
        Vec3 at = m.at().add(0, .03, 0), tip = at.add(.05, .72, .03);
        double far = Math.sqrt(at.distanceToSqr(c.camera()));
        seam(c, eye(c.camera(), at, new Vec3(1, 0, .4).normalize(), UP, 1.25F, .3F, k, m.id()), k, t, k, 0, m.id());
        sliver(c, at.add(0, -.05, 0), tip.subtract(0, .72 * (1 - k), 0), .1, new Vec3(.4, 0, -1), k, STEEL);
        // Up from it, a tall blade of cracked light, taller and broader the farther off it is looked for.
        double tall = Math.min(26, 3.4 + far * .22);
        Vec3 up = at.add(0, .3, 0);
        Vec3[] pts = new Vec3[9];
        float[] w = new float[9], al = new float[9];
        for (int i = 0; i < 9; i++) {
            float s = i / 8F;
            pts[i] = up.add(0, tall * s, 0);
            w[i] = (.3F + .006F * (float) far) * smooth(0, .12F, s + .04F) * (1 - s) * (1 - .25F * s);
            al[i] = k * (1 - .7F * s) * (.8F + .2F * sin(t * .1F + i));
        }
        // Splinters of it climb the light and are gone.
        for (int i = 0; i < 6; i++) {
            float s = (t * .012F + i / 6F) % 1, turn = i * 2.4F + s * 5, r = (.34F + .008F * (float) far) * (1 - s * .7F), size = (.13F + .004F * (float) far) * smooth(0, .15F, s) * (1 - s);
            Vec3 p = up.add(Math.cos(turn) * r, tall * .8 * s, Math.sin(turn) * r);
            sliver(c, p.subtract(0, size, 0), p.add(.3 * size * Math.cos(turn), size * 1.3, .3 * size * Math.sin(turn)), size * .5, null, k, i % 2 == 0 ? STEEL : PALE);
        }
        if (c.soft()) { c.ribbon(pts, w, VIOLET_D, scaled(al, .5F)); c.ribbon(pts, scaled(w, .5F), VIOLET, scaled(al, .55F)); return; }
        if (!c.glow()) return;
        c.ribbon(pts, scaled(w, 1.5F), VIOLET, scaled(al, .3F)); c.ribbon(pts, scaled(w, .45F), PALE, scaled(al, .55F));
        c.glow(tip, .4F, VIOLET, .7F * k); c.glow(tip, .16F, WHITE, .9F * k);
        // A slow beat along the ground, so it is seen to be awake.
        float beat = (t % 36) / 22;
        if (beat < 1) c.ring(at.add(0, .03, 0), UP, .3F + 1.5F * beat, .16F, 0, TWO_PI, VIOLET, .5F * k * (1 - beat));
    }

    /** The places a door may lead, hung in an arc before whoever is choosing: a small opening on each one's own light. */
    private static void choices(Canvas c, LivingEntity body, ClientWaymarks.Choosing w, float t) {
        long now = c.level.getGameTime();
        Vec3 eyes = body.getEyePosition(c.partial);
        int n = w.colours().length;
        for (int i = 0; i < n; i++) {
            float in = smooth(1 + i * .9F, 6 + i * .9F, now - w.since() + c.partial), meant = i == w.picked() ? smooth(0, 4, now - w.meant() + c.partial) : 0;
            if (in <= .01F) continue;
            float[] col = rgb(w.colours()[i]);
            Vec3 at = com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.choice(eyes, w.yaw(), i, n).add(0, .03 * sin(t * .09F + i * 1.9F), 0);
            float size = .7F + .3F * meant;
            Eye e = eye(c.camera(), at, UP, null, size, .2F + .09F * meant, in, i + 3);
            Vec3 toEye = norm(c.camera().subtract(at));
            // A little window: the place's own light over the place's own ground.
            float[] sky = mix(col, WHITE, .3F), haze = mix(col, WHITE, .62F), ground = mix(col, rgb(0x120A1E), .62F);
            int last = e.up().length - 1;
            if (c.soft()) for (int j = 0; j < last; j++) {
                float s0 = j / (float) last, s1 = (j + 1F) / last;
                float[] tint = s0 < .42F ? ground : mix(haze, sky, smooth(.42F, .8F, s0));
                quad(c, e.up()[j], e.down()[j], e.down()[j + 1], e.up()[j + 1], tint, in, in, in, in);
            }
            Vec3 front = toEye.scale(.02);
            for (Vec3[] side : new Vec3[][]{e.up(), e.down()}) {
                Vec3[] edge = new Vec3[side.length];
                float[] wide = new float[side.length], al = new float[side.length];
                for (int j = 0; j < edge.length; j++) { edge[j] = side[j].add(front); wide[j] = .016F + .012F * meant; al[j] = in * (.8F + .2F * meant); }
                if (c.soft()) c.ribbon(edge, scaled(wide, 1.7F), VIOLET_D, al);
                if (c.glow()) { c.ribbon(edge, scaled(wide, 1.6F), VIOLET, scaled(al, .6F)); c.ribbon(edge, scaled(wide, .4F), WHITE, scaled(al, .8F)); }
            }
            if (meant <= .02F) continue;
            // The one that is meant stands forward in a turning ring of slivers.
            for (int j = 0; j < 8; j++) {
                double turn = t * .05 + j * Math.PI / 4;
                Vec3[] b = AuroraShapes.across(toEye);
                Vec3 way = b[0].scale(Math.cos(turn)).add(b[1].scale(Math.sin(turn))), from = at.add(way.scale(.6)), to = at.add(way.scale(.6 + .13 * meant));
                sliver(c, from, to, .035 * meant, toEye.cross(way), in * meant, STEEL);
            }
            if (c.glow()) c.glow(at, .75F, col, .16F * meant * in);
        }
    }
    private static float[] scaled(float[] v, float k) { return WorldwalkingArt.scaled(v, k); }

    private static void bearer(Canvas c, Held h, LivingEntity body, float t) {
        if (c.solid()) return;
        float p = c.partial;
        boolean self = ConjureArt.self(body);
        Vec3 feet = body.getPosition(p), chest = feet.add(0, body.getBbHeight() * .62, 0);
        BodyTrace.Limbs l = self ? null : BodyTrace.of(body);
        // Shatterpoint: time breaks in panes all round them for as long as it lasts.
        if (h.surging() && !com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()) {
            float k = Math.min(1, h.lit(p) + .35F);
            WorldwalkingArt.stutter(c, feet, self ? 5.2 : 4.2, .4F * k, t, 51, 16, 2.6);
            if (!self && c.glow()) { c.glow(chest, 1, VIOLET, .35F * k); c.glow(chest, .4F, WHITE, .3F * k); }
        }
        if (self) return;
        // Every shard cracked: what comes next breaks them, and it shows.
        int n = Math.max(1, Math.round(h.capacity)), cracked = Integer.bitCount(Math.round(h.away) >> 9 & 511);
        if (cracked >= n && !h.surging() && c.glow()) c.glow(chest, .8F, VIOLET, .3F + .2F * sin(t * .8F));
        // Somebody held in there: the fist that holds them.
        if (h.flag(WorldwalkingService.HOLDING) && l != null && c.glow()) {
            Vec3 fist = l.hand[0].lerp(l.hand[1], .5);
            c.glow(fist, .5F, VIOLET, .7F); c.glow(fist, .2F, WHITE, .7F);
            c.ring(fist, norm(body.getViewVector(p)), .3F + .04F * sin(t * .5F), .07F, 0, TWO_PI, PALE, .55F);
        }
        if (h.flag(WorldwalkingService.UNBROKEN) && c.glow()) c.glow(chest, .9F, OLD_HAZE, .45F);
    }
}
