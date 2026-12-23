package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.ease;
import static com.jayptucker.heroesevolved.client.hole.LastCutFilm.look;
import static com.jayptucker.heroesevolved.endgame.LastCutGeometry.*;

/**
 * The film's shots from the blade bursting to him down on his knee (docs/the-living-seal.md, "His death and the black
 * hole"): the one it throws, slowed, from beside, from ahead of them and from the ground they come down on; whoever else
 * is here running in, seeing to them, getting them up and looking round at Peter and Claire; then him cracking, and, if
 * Peter came, starting at them again and Peter's hand catching him and holding him up ({@link GripGeometry}). Worked
 * out from places alone, with nothing of the running game in it, so {@code tools/cut-stills.py} can draw them without one.
 */
public final class BurstLens {
    private BurstLens() {}

    /** The last of the look at him from beside them both, and of the look back at him from where they are coming down. */
    private static final int BESIDE = BLAST + 25, AHEAD = BLAST + 47;
    /** Into the others' scene: they are down by them; the look at the wound; getting them up. */
    private static final int FOUND = 24, WOUND = RAISE - 2, UP = TURN - 2;
    /** On the cut's own clock: the look at Peter and Claire, and him cracking, are over. */
    private static final int THEM = TEND_AT + 20, HIM = CRACK + 34;
    /**
     * With Peter there, on the same clock: he is at them by the first; the hand out at him from the second; it has him from
     * the third; past Peter's shoulder from the fourth; the ones he was after; and the two of them walking up under him.
     */
    private static final int LUNGES = CRACK + 9, HAND = GripGeometry.SEIZE - 6, CAUGHT = GripGeometry.SEIZE + 3, HOLDS = GripGeometry.UP + 2,
            SAVED = GripGeometry.UP + 17, WALKS = GripGeometry.UP + 27;

    /**
     * The stage: him at {@code s}, facing {@code f}; the lens's side of it, {@code side} (Peter and Claire are on the
     * other); where the burst throws the stabber; which of the two came; and how long the others see to them.
     */
    public record Stage(Vec3 s, Vec3 f, Vec3 side, Vec3 down, Vec3 land, Cast cast, int tend) {}

    /** The lens at {@code t} on the film's clock, from {@link LastCutGeometry#BLAST} until the cut is over, with the one it threw at {@code body}. */
    public static TempestCamera.Shot shot(Stage on, Vec3 body, float t) {
        Vec3 s = on.s, f = on.f, side = on.side, land = on.land;
        if (t < BESIDE) {
            // Slowed, beside them both: the blade bursts, folds them round it and throws them off it.
            double off = body.subtract(s).horizontalDistance() - FRONT;
            Vec3 at = new Vec3((s.x + body.x) / 2, s.y, (s.z + body.z) / 2);
            return look(at.add(side.scale(2.9 + .5 * off)).add(0, 1.05, 0), at.add(0, 1.15 + .12 * off, 0));
        }
        if (t < AHEAD) {
            // Slowed still, low on the ground ahead of them: over they come toward the lens, the light of it behind them.
            float k = (t - BESIDE) / (AHEAD - BESIDE);
            return look(land.add(f.scale(-1.7 + .8 * k)).add(side.scale(1.3)).add(0, .3, 0), body.add(0, .95 - .15 * k, 0));
        }
        if (t < (on.tend > 0 ? TEND_AT + FOUND : CRACK)) {
            // The ground beside where they come down: they hit it as time comes back, and slide to a stop, and (with
            // anyone else here) the others run in from behind them and drop at their side.
            float near = ease((t - STOPPED) / 26);
            Vec3 at = on.down.lerp(land, .55), eye = at.add(side.scale(3 - .55 * near)).add(f.scale(-.35 * near)).add(0, .3 + .35 * near, 0);
            double high = .55 - .15 * ease((t - AHEAD) / (LANDED + 3 - AHEAD)) + (on.tend > 0 ? .3 * near : 0);
            return look(eye, body.add(0, high, 0));
        }
        if (on.tend > 0 && t < TEND_AT + on.tend) {
            float d = t - TEND_AT;
            if (d < WOUND) {
                // Low past their feet, over the steel standing out of their chest, at their face and the faces over it.
                float k = ease((d - FOUND) / (WOUND - FOUND));
                return look(land.subtract(f.scale(1.3 - .3 * k)).add(side.scale(1.35 - .15 * k)).add(0, 1.25 - .05 * k, 0), land.add(f.scale(.7)).add(0, .48 + .06 * k, 0));
            }
            if (d < UP) {
                // From beside them, rising with them as they are got up onto their knee.
                float k = ease((d - WOUND - 2) / RISEN);
                return look(land.subtract(f.scale(.75)).add(side.scale(2.55)).add(0, .7 + .45 * k, 0), land.add(f.scale(.3)).add(0, .5 + .35 * k, 0));
            }
            // From where the two of them stand off (or he does): one after another, every face comes round to the lens.
            float k = (d - UP) / (on.tend - UP);
            Vec3 n = LastCutGeometry.facing(land, on.cast == Cast.NONE ? s : them(on), f.reverse());
            return look(land.add(n.scale(3.5 - .5 * k)).add(0, 1.25, 0), land.add(f.scale(.3)).add(0, .95, 0));
        }
        float c = LastCutGeometry.cut(t, on.tend);
        boolean met = on.tend > 0 && on.cast != Cast.NONE;
        if (on.cast.peter() && c >= (met ? TEND_AT : CRACK)) return caught(on, body, c, met);
        if (met && c < THEM) {
            // The two of them side by side, looking back; then he starts to crack, and they turn to him.
            Vec3 m = them(on);
            float k = (c - TEND_AT) / (THEM - TEND_AT);
            return look(m.add(side.scale(3.1 - .3 * k)).add(f.scale(.9)).add(0, 1.45, 0), m.add(0, 1.3, 0));
        }
        if (c < HIM) {
            // He cracks, low and off to one side of him (the one he threw lies along the other way).
            float from = met ? THEM : on.tend > 0 ? TEND_AT : CRACK, k = ease((c - from) / (HIM - from));
            return look(s.add(f.scale(1.6)).subtract(side.scale(2.8 - .5 * k)).add(0, .8, 0), s.add(0, 1.4 - .2 * k, 0));
        }
        // The one he cracked on, up on one knee over the shards in their chest.
        if (c < KNELT) return look(body.subtract(f.scale(1.9)).add(side.scale(.9)).add(0, 1.15, 0), body.add(0, .8, 0));
        return look(s.add(f.scale(1.2)).add(side.scale(2.8)).add(0, 1.1, 0), s.add(0, 1, 0));
    }

    /** From him cracking to the two of them before him, with Peter there: he goes for the one he threw, and is caught. */
    private static TempestCamera.Shot caught(Stage on, Vec3 body, float c, boolean met) {
        Vec3 s = on.s, f = on.f, side = on.side, to = side.reverse(), him = GripGeometry.caught(on.cast, s, f, c);
        if (c < LUNGES) {
            if (met) {
                Vec3 m = them(on);
                float k = (c - TEND_AT) / (LUNGES - TEND_AT);
                return look(m.add(side.scale(3.1 - .3 * k)).add(f.scale(.9)).add(0, 1.45, 0), m.add(0, 1.3, 0));
            }
            float k = (c - CRACK) / (LUNGES - CRACK);
            return look(s.add(f.scale(2)).subtract(side.scale(2.5 - .3 * k)).add(0, .8, 0), s.add(0, 1.3, 0));
        }
        if (c < HAND) {
            // Low before him, where the one he is after is: he comes at the lens with a hand out.
            float k = (c - LUNGES) / (HAND - LUNGES);
            return look(s.add(f.scale(3.5 - .2 * k)).add(side.scale(.95)).add(0, .7, 0), him.add(0, 1.25, 0));
        }
        Vec3 peter = ReckoningGeometry.coming(on.cast, Who.PETER, s, f, to, c), in = LastCutGeometry.facing(peter, him, side), across = in.cross(new Vec3(0, 1, 0)).normalize();
        // (On the side of him Claire isn't.)
        if (across.dot(f) > 0) across = across.reverse();
        if (c < CAUGHT) {
            // Peter: the hand comes back past his hip, and out at the lens.
            float k = (c - HAND) / (CAUGHT - HAND);
            return look(peter.add(in.scale(2.5 - .25 * k)).add(across.scale(.95)).add(0, 1.25, 0), peter.add(in.scale(.3)).add(0, 1.35, 0));
        }
        if (c < HOLDS) {
            // Beside him: stopped dead a step short of them, and dragged back and up off his feet.
            float k = ease((c - CAUGHT) / (HOLDS - CAUGHT));
            return look(s.add(f.scale(1.9 - .5 * k)).add(side.scale(3.1)).add(0, .75, 0), him.add(0, 1.1, 0));
        }
        if (c < SAVED) {
            // Beside Peter, along his arm to what he has hold of: his face and Sylar's in one picture.
            float k = ease((c - HOLDS) / (SAVED - HOLDS));
            return look(peter.subtract(in.scale(.5 - .35 * k)).add(across.scale(1.75)).add(0, 1.35, 0), peter.add(in.scale(2.6)).add(across.scale(.25)).add(0, 1.45, 0));
        }
        // The one he was after, and whoever is with them, looking up at him.
        if (c < WALKS) return look(body.subtract(f.scale(2.5)).add(side.scale(1.2)).add(0, 1.2, 0), body.add(0, .85, 0));
        // The two of them walking up to him.
        float k = ease((c - WALKS) / (CUT_TICKS - WALKS));
        return look(s.add(f.scale(4.7 - .5 * k)).add(side.scale(2.1)).add(0, 1.0, 0), s.add(to.scale(1.3)).add(f.scale(.3)).add(0, 1.3, 0));
    }

    /** Where Peter and Claire stand to watch it, or whichever of them came. */
    private static Vec3 them(Stage on) {
        Vec3 to = on.side.reverse(), claire = ReckoningGeometry.watch(on.cast, Who.CLAIRE, on.s, on.f, to), peter = ReckoningGeometry.watch(on.cast, Who.PETER, on.s, on.f, to);
        return on.cast == Cast.BOTH ? claire.lerp(peter, .5) : on.cast == Cast.PETER ? peter : claire;
    }
}
