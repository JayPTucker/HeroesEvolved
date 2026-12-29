package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.hole.RevealFilm;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The Dragon changing back into Sylar (EndBattle.CHANGE; docs/the-living-seal.md, "The change"): Shapeshifting's own
 * change (ShapeArt.shell), scaled up to the coiled Dragon and run from the head down, as a Shapeshifter going back to
 * their own body does; and everything that burned in the Dragon goes into him. The island lights under it as it coils;
 * then the light lifts out of the cracks and off its back in ropes, winds round the shrinking shell and is drawn into his
 * chest, the cracks going dark from the edge in as it goes. What he fights with next is that. Everything runs on the
 * change's own clock (EndGeometry), the one the server keeps.
 *
 * <p>Origin: where the Dragon lay (the shell's feet). Target: its chest as the change began. Seed: bit 0 his return after
 * a wipe (no shell: it comes back to him from the altars), bit 1 no Dragon to change (the shell from his own size), the
 * Dragon's yaw in degrees above them.
 */
final class EndChangeArt {
    private static final float[] DUST = rgb(0xB9B48A), HOT = rgb(0xFF6426), VIOLET = rgb(0xB04CFF);
    /** Sylar's own outline (his hitbox), what the shell shrinks to. */
    private static final float HIS_WIDTH = .6F, HIS_HEIGHT = 1.8F;
    /** The plates at the Dragon's size, a little more than twice a Shapeshifter's. */
    private static final float PLATES = 2.2F;
    private static final int ROPES = 9;
    /** Its shell is its own hide, black and violet, and everything in it burns behind the plates (entity/client/SealBody). */
    private static final ShapeArt.Hide HIDE = new ShapeArt.Hide(rgb(0x140C20), rgb(0x3A2650), rgb(0xB98CE0), HOT, rgb(0xE9C8FF), true, true);

    private EndChangeArt() {}

    static void draw(Canvas c, Active a, float t) {
        boolean back = (a.seed() & 1) != 0, unmasked = (a.seed() & 2) != 0;
        float yaw = (a.seed() >>> 2) * DEG_TO_RAD;
        var view = EndClientState.view();
        // The change's clock, as the server keeps it; the piece's own while the view hasn't caught up.
        float age = view.stage() == EndBattle.CHANGE ? EndClientState.age(c.partial) : t + (unmasked ? EndGeometry.SYLAR_AT : 0);
        int end = back ? EndGeometry.RETURN_TICKS : EndGeometry.CHANGE_TICKS;
        float fade = 1 - smooth(end - 20, end + 6, age);
        if (fade <= 0) return;
        Vec3 feet = a.origin(), his = feet.add(0, 1.25, 0);
        if (!back) {
            float u = EndGeometry.shell(age);
            if (u > 0 && u < 1) {
                float fromW = unmasked ? HIS_WIDTH * 1.4F : EndGeometry.SHELL_WIDTH, fromH = unmasked ? HIS_HEIGHT * 1.15F : EndGeometry.SHELL_HEIGHT;
                ShapeArt.shell(c, feet, yaw, fromW, fromH, HIS_WIDTH, HIS_HEIGHT, true, 7177, u, false, 0, unmasked ? 1 : PLATES, HIDE);
            }
            // The swap: light through every seam of the shell as the Dragon's body goes and his stands in it.
            float swap = EndGeometry.SYLAR_AT;
            if (age > swap - 12 && age < swap + 20) {
                float k = age < swap ? smooth(swap - 12, swap, age) : 1 - smooth(swap, swap + 20, age);
                Radiance.glow(c, his, 1.4F + 2 * k, VIOLET, k, 1, .7F, .3F);
                Radiance.lamp(c, his, 18, VIOLET, k, true, 0, .3F);
                if (age > swap) Refraction.halo(c, his, .5F + 9 * easeOut((age - swap) / 20), 1, 1 - (age - swap) / 20, .5F, .25F, 1 - (age - swap) / 20);
            }
        }
        if (!unmasked) taken(c, a, age, back, feet, his);
        // (It is in him wherever he goes: he walks about, in the film of it.)
        Vec3 walks = RevealFilm.drawnAt(c.partial);
        drawn(c, age, back, walks == null ? his : walks.add(0, 1.25, 0), fade);
        if (walks != null) RevealArt.draw(c, walks, RevealFilm.t(c.partial));
    }

    /** All of its light going into him: out of the ground it lay on, off its back, or, the second time, from the altars. */
    private static void taken(Canvas c, Active a, float age, boolean back, Vec3 feet, Vec3 his) {
        float from = back ? 0 : EndGeometry.RINGS_FROM, to = back ? 60 : EndGeometry.RINGS_TO;
        float closed = smooth(from + 14, to + 8, age), r = lerp(closed, 9.5F, 1.1F);
        if (!back && age < to + 14) {
            // The island under it, lit from the middle out as it coils, dark from the edge in as he takes it.
            float open = smooth(0, 34, age);
            Radiance.rift(c, feet, r, 0, .97F * open, mix(HOT, VIOLET, smooth(from, to, age)), 1 - smooth(to, to + 14, age), .37F);
        }
        var anchors = EndClientState.view().anchors();
        int n = back ? anchors.size() : ROPES;
        for (int i = 0; i < n; i++) {
            float late = (back ? 6 : 22) * hash(i, 11), k = smooth(from + late, from + late + 26, age), done = smooth(to - 16 + late * .3F, to + 6, age);
            if (k <= 0 || done >= 1) continue;
            // One rope: from where it starts, up, round him, and in at his chest. Its tail end runs in after it.
            float turn = i * 2.399F + age * .035F, high = 2.5F + 3.5F * hash(i, 7), out = 5.5F + 3 * hash(i, 3);
            // It is rooted in the lit ground, near the edge of what is still lit: as that closes, its root is dragged in after it.
            float root = Math.min(out, r * (.72F + .2F * hash(i, 5)));
            Vec3 start = back ? anchors.get(i) : EndBattleArt.ground(c, feet.add(cos(i * 2.399F) * root, .1, sin(i * 2.399F) * root));
            int m = 22;
            Vec3[] l = new Vec3[m]; float[] w = new float[m], al = new float[m];
            for (int j = 0; j < m; j++) {
                float u = j / (m - 1F), at = lerp(u, done, Math.max(done, k)), round = (1 - at) * (1 - at) * (back ? 3 : out * .8F) + .15F, ang = turn + at * 4.6F;
                Vec3 far = start.lerp(his, smooth(0, .75F, at)), near = his.add(cos(ang) * round, high * (1 - at) * sin(Math.min(1, at * 1.6F) * PI * .8F), sin(ang) * round);
                l[j] = far.lerp(near, smooth(.05F, .55F, at));
                w[j] = .34F * (1 - .55F * at) * smooth(0, .12F, u) * smooth(0, .1F, 1 - u + .06F);
                al[j] = (.5F + .5F * Math.max(0, sin((u * 3 - age * .10F + i) * TWO_PI))) * smooth(0, .1F, u + .02F);
            }
            // The Dragon's fire where it leaves the ground, and his by the time it reaches him.
            Radiance.plasma(c, l, w, al, mix(HOT, VIOLET, clamp(k * .35F + smooth(from, to, age) * .8F + (i % 3 == 0 ? .3F : 0), 0, 1)), .5F, .55F + .3F * k, i * .17F);
        }
        // The last of it goes in, and he takes the weight of it.
        float in = age - to;
        if (in >= 0 && in < 26) {
            float k = easeOut(in / 14);
            if (in < 14) Refraction.halo(c, his, 5 * (1 - k) + .4F, 1, 1 - k * .5F, .5F, .25F, 1 - k * .6F);
            InheritanceArt.dust(c, feet, .6F, 4.5F, in, 26, 16, .8F, .45F, DUST, 31);
            InheritanceArt.sparks(c, his, new Vec3(0, .3, 0), in, 14, 20, .35F, VIOLET, 5);
        }
    }

    /** It stays lit in him: a slow beat under his coat while he talks, on until the fight takes it up. */
    private static void drawn(Canvas c, float age, boolean back, Vec3 his, float fade) {
        float on = smooth(back ? 50 : EndGeometry.RINGS_TO - 10, back ? 64 : EndGeometry.RINGS_TO + 4, age) * fade;
        if (on <= 0) return;
        float beat = (float) Math.exp(-Math.floorMod((int) age, 34) / 7.0) * (.9F + .1F * sin(age));
        Radiance.glow(c, his.add(0, .05, 0), .38F + .22F * beat, VIOLET, on * (.35F + .65F * beat), .8F, .8F, .9F);
        Radiance.lamp(c, his, 6, VIOLET, on * (.2F + .35F * beat), false, 0, .2F);
    }
}
