package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The Dragon changing back into Sylar (EndBattle.CHANGE; docs/the-living-seal.md, "The change"): Shapeshifting's own
 * change (ShapeArt.shell), scaled up to the coiled Dragon and run from the head down, as a Shapeshifter going back to
 * their own body does; and the Living Seal's three violet rings, broken as they were round its chest, knitting whole
 * as they close on his. Everything runs on the change's own clock (EndGeometry), the one the server keeps.
 *
 * <p>Origin: where the Dragon lay (the shell's feet). Target: the Seal's centre as the change began. Seed: bit 0 his
 * return after a wipe (no shell, the rings close on him from above), bit 1 no Dragon to change (the shell from his own
 * size), the Dragon's yaw in degrees above them.
 */
final class EndChangeArt {
    private static final float[] SEAL = SealArt.SEAL, FRACTURE = SealArt.FRACTURE, PALE = rgb(0xE8E3FF);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** Sylar's own outline (his hitbox), what the shell shrinks to. */
    private static final float HIS_WIDTH = .6F, HIS_HEIGHT = 1.8F;
    /** The plates at the Dragon's size, a little more than twice a Shapeshifter's. */
    private static final float PLATES = 2.2F;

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
                ShapeArt.shell(c, feet, yaw, fromW, fromH, HIS_WIDTH, HIS_HEIGHT, true, 7177, u, false, 0, unmasked ? 1 : PLATES);
            }
            // The swap: a breath of pale light inside the shell as the Dragon's body goes and his stands in it.
            float swap = EndGeometry.SYLAR_AT;
            if (c.glow() && age > swap - 6 && age < swap + 16) {
                float k = age < swap ? smooth(swap - 6, swap, age) : 1 - smooth(swap, swap + 16, age);
                c.glow(his, 1.6F + 1.4F * k, PALE, .5F * k);
            }
        }
        rings(c, a, age, back, his, fade);
    }

    /** The Seal's three rings: from round the Dragon's chest (or above him, on his return), knitting whole round his. */
    private static void rings(Canvas c, Active a, float age, boolean back, Vec3 his, float fade) {
        if (!c.glow()) return;
        float k = back ? smooth(0, 60, age) : EndGeometry.ringsClosed(age);
        Vec3 from = back ? his.add(0, 4, 0) : a.target();
        Vec3 at = from.lerp(his, k);
        float time = c.time();
        // As they lock round him, a flash runs round them.
        float locked = back ? 60 : EndGeometry.RINGS_TO, flash = age < locked ? 0 : (float) Math.exp(-(age - locked) / 6);
        for (int i = 0; i < 3; i++) {
            float spin = time * (.035F + .012F * i) * (i == 1 ? -1 : 1) * (1 - .6F * k);
            Vec3 axis = new Vec3(sin(spin + i * 2.1F) * .55, 1, cos(spin * .7F + i) * .55).normalize();
            float r = lerp(k, 3.3F + i * .7F, .78F + i * .17F);
            float whole = .45F + .55F * smooth(.35F, .95F, k);
            float alpha = fade * (.7F + .3F * flash);
            if (whole >= .999F) {
                c.ring(at, axis, r, lerp(k, .05F, .03F), 0, TWO_PI, SEAL, alpha * .85F);
                c.ring(at, axis, r, .012F, 0, TWO_PI, FRACTURE, alpha * (.4F + .6F * flash));
            } else for (int piece = 0; piece < 3; piece++) {
                float start = piece * TWO_PI / 3 + spin, to = start + TWO_PI / 3 * whole;
                c.ring(at, axis, r, lerp(k, .05F, .03F), start, to, SEAL, alpha * .75F);
            }
        }
        if (flash > .02F) c.glow(at, .9F + .6F * flash, SEAL, .35F * flash * fade);
        // While they travel, a thread of the Seal's light runs back to where they came from.
        if (k > .02F && k < .98F) c.line(from, at, .03F * (1 - k), SEAL, 0, .45F * fade);
    }
}
