package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.hole.RevealFilm;
import com.jayptucker.heroesevolved.entity.client.Dragonskin;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.endgame.RevealGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * What is seen of Sylar's reveal that isn't somebody ({@code client/hole/RevealFilm}, on its clock): what is left of the Dragon going to
 * dust out of his hand; the Eclipse he fed himself, hung behind his head, and its light coming down into him; and the ring in the air as
 * each more of him is there. Drawn with the change's own drawing ({@link EndChangeArt}).
 */
final class RevealArt {
    private static final float[] HIDE = rgb(0x2A1C3A), VIOLET = rgb(0xB04CFF), GOLD = rgb(0xFFB45A), HOT = rgb(0xFF6426);

    private RevealArt() {}

    static void draw(Canvas c, Vec3 him, float t) {
        dust(c, him, t);
        fed(c, him, t);
        more(c, him, t);
    }

    /** It comes apart in his open hand, and what comes off it falls, and drifts. */
    private static void dust(Canvas c, Vec3 him, float t) {
        float x = t - LETS_GO;
        if (x < 0 || x > 44) return;
        Vec3 hand = EndClientState.view().boss() >= 0 && c.level.getEntity(EndClientState.view().boss()) instanceof SylarEntity ? Dragonskin.drawn(EndClientState.view().boss(), Dragonskin.Point.RIGHT_CLAW) : null;
        if (hand == null) hand = him.add(0, 1.2, 0);
        if (!c.solid()) {
            if (x < 16) Radiance.glow(c, hand, .22F * (1 - x / 16), VIOLET, .8F * (1 - x / 16), .8F, .5F, .2F);
            return;
        }
        // Flakes of it, each let go in its own moment.
        for (int i = 0; i < 46; i++) {
            float from = 15 * hash(i, 1), age = x - from;
            if (age < 0 || age > 26) continue;
            float drift = age * (.012F + .02F * hash(i, 2)), fall = .022F * age + .0016F * age * age * (.5F + hash(i, 3)), a = hash(i, 4) * TWO_PI;
            Vec3 at = hand.add(cos(a) * (.1F + drift) , .12F * hash(i, 5) - fall, sin(a) * (.1F + drift));
            if (at.y < him.y + .02) at = new Vec3(at.x, him.y + .02, at.z);
            float s = .045F * (1 - .6F * age / 26) * (.5F + hash(i, 6));
            c.box(at, s, s * .5F, s, a + age * .1F, age * .2F * hash(i, 7), a, HIDE, 1);
        }
    }

    /** The ring of fire behind his head; and everything it was going into the middle of his chest. */
    private static void fed(Canvas c, Vec3 him, float t) {
        Vec3 at = RevealFilm.sun(c.partial, c.camera());
        if (at == null) return;
        float x = t - LIGHT, on = smooth(4, 30, x), out = smooth(WATCHED - LIGHT - 34, WATCHED - LIGHT - 8, x), r = 3.1F * (1 - .55F * out), a = on * (1 - out);
        if (a <= .01F) return;
        Radiance.corona(c, at, null, r, r * 3.1F, mix(GOLD, VIOLET, .8F * smooth(30, 90, x)), .75F * a, .7F, on, .4F);
        Radiance.eclipse(c, at, null, r, a, t * .004F, .3F + .5F * out, mix(GOLD, HOT, .3F), .3F);
        // It comes off the rim of it in ropes, round behind him, and in at his chest.
        Vec3 chest = him.add(0, 1.28, 0), way = at.subtract(c.camera()).normalize(), left = way.cross(UP).normalize(), over = left.cross(way);
        float pours = smooth(26, 56, x);
        if (pours <= 0) return;
        for (int i = 0; i < 7; i++) {
            float ang = i * TWO_PI / 7 + t * .01F, late = smooth(26 + 5 * hash(i, 1), 54 + 6 * hash(i, 1), x);
            if (late <= 0) continue;
            Vec3 rim = at.add(left.scale(cos(ang) * r)).add(over.scale(sin(ang) * r));
            Vec3 bend = chest.add(left.scale(cos(ang) * 1.5)).add(0, .5 + 1.1 * Math.max(0, sin(ang)), 0).add(way.scale(1.2));
            int n = 20;
            Vec3[] l = new Vec3[n];
            float[] w = new float[n], al = new float[n];
            for (int j = 0; j < n; j++) {
                float u = j / (n - 1F) * late;
                l[j] = rim.lerp(bend, u).lerp(bend.lerp(chest, u), u);
                w[j] = lerp(u, .34F, .05F);
                al[j] = (1 - out) * (.35F + .5F * Math.max(0, sin((u * 3 - t * .07F + i * .37F) * TWO_PI))) * smooth(0, .08F, u + .01F);
            }
            Radiance.plasma(c, l, w, al, mix(GOLD, VIOLET, .35F + .1F * i % 1), .35F, .6F, i * .13F);
        }
        Radiance.glow(c, chest, .3F + .25F * pours, VIOLET, pours * (1 - .6F * out), .9F, .6F, .5F);
        Radiance.lamp(c, chest.subtract(way.scale(.9)), 7, mix(GOLD, VIOLET, .5F), .45F * pours * (1 - out), false, 0, .3F);
    }

    /** The air rings where there is one more of him; and all of them shut up into the one. */
    private static void more(Canvas c, Vec3 him, float t) {
        Vec3 lay = RevealFilm.lay(), to = RevealFilm.to();
        if (lay == null) return;
        if (t >= SECOND && t < MORE + 66) for (int i = 0; i < crowd(t); i++) {
            float x = t - came(i);
            if (x < 0 || x > 9) continue;
            Refraction.halo(c, second(i, lay, to).add(0, 1, 0), .3F + 1.3F * easeOut(x / 9), .5F, 1 - x / 9, .5F, .25F, 1 - x / 9);
        }
        float x = t - ONE;
        if (x >= 0 && x < 14) Refraction.halo(c, him.add(0, 1.1, 0), 7 * (1 - easeOut(x / 14)) + .4F, 1, 1 - x / 14, .5F, .25F, 1 - x / 14);
    }
}
