package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.endgame.Inheritance;
import com.jayptucker.heroesevolved.endgame.InheritanceGeometry;
import com.jayptucker.heroesevolved.endgame.InheritanceView;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * How Sylar's wings move in the End (entity/client/Dragonskin draws them): one pose for each thing his body does
 * (story/actor/DragonskinMotion), on the same clock, so the wings that shut like shears shut on the tick they cut.
 *
 * <p>A wing is worked out in model pixels from his shoulder blade: x outward, y down, z behind him. It has the bones of a
 * real one: an upper arm, a forearm, and three long fingers with skin between them.</p>
 */
public final class DragonWing {
    private DragonWing() {}

    /**
     * @param raise  degrees the whole wing is lifted (positive up)
     * @param open   0 folded down along his back to 1 all the way out
     * @param sweep  degrees it swings forward round him (negative is behind)
     * @param elbow  further degrees forward from the elbow, and {@code wrist} from the wrist: how it closes round something
     * @param size   how big it is
     * @param billow how far its skin is bellied out by the air, in pixels (positive behind)
     */
    public record Pose(float raise, float open, float sweep, float elbow, float wrist, float size, float billow) {
        Pose to(Pose o, float k) {
            return new Pose(Mth.lerp(k, raise, o.raise), Mth.lerp(k, open, o.open), Mth.lerp(k, sweep, o.sweep), Mth.lerp(k, elbow, o.elbow), Mth.lerp(k, wrist, o.wrist),
                    Mth.lerp(k, size, o.size), Mth.lerp(k, billow, o.billow));
        }
        /** Only just out of his back, {@code k} of the way grown. */
        public Pose grown(float k) {
            Pose out = new Pose(46, 1.05F, -20, 0, 0, 1.22F, 5);
            float burst = Beats.ease(Ease.SNAP, Mth.clamp(k / .45F, 0, 1)), settle = Beats.ease(Ease.SMOOTH, Mth.clamp((k - .55F) / .45F, 0, 1));
            return new Pose(10, .1F, -70, 0, 0, .15F, 0).to(out, burst).to(this, settle);
        }
    }

    private static final Pose
            REST = new Pose(4, .3F, -58, 8, 0, .86F, 1.5F),
            LOOSE = new Pose(14, .5F, -48, 6, 0, .9F, 2),
            FLARE = new Pose(26, 1, -34, -8, -6, 1.2F, -4),
            SHEAR = new Pose(-44, 1, 66, 14, 10, 1.7F, 6),
            CROSSED = new Pose(-48, .92F, 104, 22, 18, 1.6F, 3),
            HIGH = new Pose(52, 1, -18, 0, 0, 1.15F, 4),
            LOW = new Pose(-34, 1, 12, 6, 4, 1.2F, -6),
            GLIDE = new Pose(-22, .95F, -26, -4, -6, 1.2F, 4),
            SWEPT = new Pose(10, .62F, -74, -6, 0, 1.05F, 1),
            SPRAWLED = new Pose(-40, .82F, -30, -6, 8, .95F, 0),
            WRAPPED = new Pose(-8, .7F, 58, 66, 78, 1.02F, 1),
            BRACED = new Pose(18, .86F, -52, 0, 0, 1.05F, 3),
            TUCKED = new Pose(0, .12F, -66, 10, 6, .8F, 0);

    private static float move(float t, float from, float to, Ease ease) { return Beats.move(t, from, to, ease); }

    /** The wings {@code t} ticks into {@code doing}, whose blow lands at {@code windup}; {@code now} is his own clock. */
    public static Pose of(Swing doing, int windup, float t, float now, InheritanceView view, int body) {
        float breath = Mth.sin(now * .11F);
        Pose rest = REST.to(LOOSE, .3F + .25F * breath);
        Pose out = switch (doing) {
            // Thrown wide, held wide, and shut: past each other in front of him, then open again.
            case WINGBLADE -> {
                Pose cut = grownTo(SHEAR, body), past = grownTo(CROSSED, body);
                yield rest.to(FLARE, move(t, 0, windup * .45F, Ease.SNAP)).to(cut, move(t, windup - 4, windup, Ease.DRIVE)).to(past, move(t, windup, windup + 4, Ease.SNAP)).to(rest, move(t, windup + 7, windup + 17, Ease.SMOOTH));
            }
            case RISE -> rest.to(HIGH, move(t, 0, windup * .7F, Ease.SNAP)).to(LOW, move(t, windup - 2, windup + 2, Ease.DRIVE)).to(LOOSE, move(t, windup + 6, windup + 16, Ease.SMOOTH));
            case HOVER -> flap(now);
            case DIVE -> flap(now).to(HIGH, move(t, 0, windup * .45F, Ease.SNAP)).to(SWEPT, move(t, windup - 1, windup + 2, Ease.DRIVE)).to(GLIDE, move(t, windup + 3, windup + 6, Ease.SMOOTH))
                    .to(flap(now), move(t, windup + 9, windup + 15, Ease.SMOOTH));
            case POUNCE -> rest.to(TUCKED, move(t, 0, windup * .3F, Ease.SNAP)).to(HIGH, move(t, windup * .45F, windup * .62F, Ease.SNAP)).to(LOW, move(t, windup - 3, windup, Ease.DRIVE)).to(rest, move(t, windup + 6, windup + 16, Ease.SMOOTH));
            case COCOON -> rest.to(FLARE, move(t, 0, windup * .4F, Ease.SNAP)).to(new Pose(WRAPPED.raise, WRAPPED.open, WRAPPED.sweep + 1.5F * breath, WRAPPED.elbow, WRAPPED.wrist, WRAPPED.size, WRAPPED.billow + breath), move(t, windup * .5F, windup, Ease.DRIVE));
            case KNEEL, TUMBLE, FLINCH -> rest.to(SPRAWLED, move(t, 0, 7, Ease.SNAP));
            case SPENT -> rest.to(SPRAWLED, .45F * move(t, 0, 8, Ease.SMOOTH));
            case BREATH -> rest.to(BRACED, move(t, 0, windup * .5F, Ease.SNAP)).to(FLARE, .5F * move(t, windup - 3, windup, Ease.DRIVE));
            case BREATHES -> BRACED.to(FLARE, .5F + .12F * Mth.sin(now * 1.3F));
            case COMMAND, TEAR -> rest.to(HIGH, .85F * move(t, 0, 18, Ease.SMOOTH));
            case TALON_BOTH, REND -> rest.to(BRACED, move(t, 0, windup * .5F, Ease.SNAP)).to(LOW, .6F * move(t, windup - 3, windup + 1, Ease.DRIVE)).to(rest, move(t, windup + 6, windup + 16, Ease.SMOOTH));
            case IMPALE, GRAB -> rest.to(TUCKED, move(t, 0, windup * .5F, Ease.SNAP)).to(SWEPT, move(t, windup - 3, windup, Ease.DRIVE)).to(rest, move(t, windup + 8, windup + 18, Ease.SMOOTH));
            case TAIL -> rest.to(TUCKED, move(t, 0, windup * .5F, Ease.SNAP)).to(rest, move(t, windup + 6, windup + 16, Ease.SMOOTH));
            case TALON_RIGHT, TALON_LEFT, HURL, HAUL -> rest.to(LOOSE, move(t, 0, windup * .5F, Ease.SNAP));
            default -> rest;
        };
        // Torn, they hang.
        return view.has(InheritanceView.TORN) ? out.to(SPRAWLED, .5F) : out;
    }

    /** Holding him up: down hard, up slower, the skin bellied the other way each beat. */
    private static Pose flap(float now) {
        float k = Mth.positiveModulo(now / 17, 1), down = k < .4F ? Beats.ease(Ease.DRIVE, k / .4F) : 1 - Beats.ease(Ease.SMOOTH, (k - .4F) / .6F);
        Pose p = HIGH.to(LOW, down);
        return new Pose(p.raise, p.open - .22F * (k > .4F ? Mth.sin((k - .4F) / .6F * Mth.PI) : 0), p.sweep, p.elbow, p.wrist, 1.15F, k < .4F ? 6 : -4);
    }

    /** A cutting pose as big as the blow it makes: its tips reach the edge the mark showed. */
    private static Pose grownTo(Pose p, int body) {
        float size = (float) (reach(body, 8.8) * 16 / .9375 / SPAN);
        return new Pose(p.raise, p.open, p.sweep, p.elbow, p.wrist, Math.max(p.size, size * .82F), p.billow);
    }

    /** How far the blow being made by {@code body} reaches, from the mark it was given, or {@code or}. */
    public static double reach(int body, double or) {
        var mark = SetPieceClient.boundTo(Piece.INHERIT_MARK, body);
        if (mark == null) mark = SetPieceClient.boundTo(Piece.INHERIT_BLOW, body);
        if (mark == null) return or;
        Duel.Shape shape = Inheritance.shape(mark.seed());
        return shape == Duel.Shape.ROUND ? mark.scale() : shape == Duel.Shape.SCYTHE ? mark.origin().distanceTo(mark.target()) : or;
    }

    // ------------------------------------------------------------------
    // Its bones
    // ------------------------------------------------------------------

    private static final float UPPER = 13, FORE = 17;
    private static final float[] FINGERS = {31, 29, 24};
    /** Which way each bone points, folded and open: degrees below level, outward. */
    private static final float[] FOLDED = {-62, 74}, OPEN = {-46, -8}, FINGERS_FOLDED = {86, 94, 102}, FINGERS_OPEN = {10, 42, 76};
    /** From his spine to the longest finger's tip, wide open. */
    static final float SPAN = 58;

    public record Bones(Vector3f root, Vector3f elbow, Vector3f wrist, Vector3f[] tips, Vector3f flank) {
        /** A point {@code k} of the way along finger {@code i}. */
        public Vector3f finger(int i, float k) { return new Vector3f(wrist).lerp(tips[i], k); }
        /** A point of the skin after finger {@code i}: {@code u} across to the next one, {@code k} down it. */
        public Vector3f skin(int i, float u, float k, float billow) {
            Vector3f a = finger(i, k), b;
            if (i < 2) b = finger(i + 1, k);
            else {
                // The last sheet: from the third finger back along the arm to his shoulder, and down his side.
                float arm = u * 2;
                Vector3f top = arm < 1 ? new Vector3f(wrist).lerp(elbow, arm) : new Vector3f(elbow).lerp(root, arm - 1);
                Vector3f foot = new Vector3f(tips[2]).lerp(flank, u);
                Vector3f p = top.lerp(foot, k);
                return p.add(0, 0, billow * Mth.sin(u * Mth.PI) * Mth.sin(k * Mth.PI));
            }
            return a.lerp(b, u).add(0, 0, billow * Mth.sin(u * Mth.PI) * k);
        }
    }

    public static Bones bones(Pose p) {
        float yaw = p.sweep;
        Vector3f root = new Vector3f(), elbow = step(root, Mth.lerp(p.open, FOLDED[0], OPEN[0]) - p.raise * .6F, yaw, UPPER * p.size);
        Vector3f wrist = step(elbow, Mth.lerp(p.open, FOLDED[1], OPEN[1]) - p.raise, yaw += p.elbow, FORE * p.size);
        Vector3f[] tips = new Vector3f[3];
        for (int i = 0; i < 3; i++) tips[i] = step(wrist, Mth.lerp(p.open, FINGERS_FOLDED[i], FINGERS_OPEN[i]) - p.raise * (1.05F - .12F * i), yaw + p.wrist, FINGERS[i] * p.size);
        return new Bones(root, elbow, wrist, tips, new Vector3f(0, 11 * Math.min(1, p.size), .6F));
    }

    /** On from {@code at}, {@code down} degrees under level and {@code forward} degrees round to the front. */
    private static Vector3f step(Vector3f at, float down, float forward, float length) {
        float d = down * Mth.DEG_TO_RAD, f = forward * Mth.DEG_TO_RAD;
        return new Vector3f(at.x + Mth.cos(d) * Mth.cos(f) * length, at.y + Mth.sin(d) * length, at.z - Mth.cos(d) * Mth.sin(f) * length);
    }
}
