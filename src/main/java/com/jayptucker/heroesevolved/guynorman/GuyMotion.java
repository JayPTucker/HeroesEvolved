package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.guynorman.GuyGeometry.smooth;
import static com.jayptucker.heroesevolved.guynorman.GuyKeys.Ease.HIT;
import static com.jayptucker.heroesevolved.guynorman.GuyKeys.Ease.IN;
import static com.jayptucker.heroesevolved.guynorman.GuyKeys.Ease.OUT;

/**
 * How Guynorman moves: his body at any tick of anything he does. The keys are the sketches' own (tools/effect-sketches/guynorman.js),
 * the arm's heights made as big as the arm is. Where a blow has a place in the world the hand goes there, whatever way he has turned
 * since. The server reads it for where his blades are, the client draws it.
 */
public final class GuyMotion {
    private GuyMotion() {}

    /**
     * What he is doing at one moment.
     *
     * @param age    ticks into {@code act}, as it was designed ({@link GuyAct#drawn})
     * @param size   how big his arm is, and {@code was} before it last grew
     * @param broke  the blade that was broken, in {@link GuyAct#BROKEN}
     * @param aim    where {@code act} is meant for, in his own pixels, or null
     * @param walked how far he has gone on his feet, in blocks, and {@code pace} how much of a walk it is now, 0 to 1
     * @param clock  his own ticks, for all that never stops
     */
    public record Show(GuyAct act, double age, double size, double was, int part, int gone, @Nullable GuyBlade broke, @Nullable Vec3 aim, double walked, double pace, double clock) {}

    /** Where his fist comes down in {@link GuyAct#SLAM} if nobody says, in his own pixels. */
    public static final Vec3 SLAM_AT = new Vec3(-14, 0, 68);

    /** Standing, the arm on its knuckles. */
    static GuyPose rest(double f) { return GuyPose.rest().size(f).hand(-34, 23 * f, 34); }

    /** All of him. */
    public static GuyPose pose(Show s) {
        double f = s.act == GuyAct.SPLIT || s.act == GuyAct.GROW ? s.was : s.size, t = s.age;
        Vec3 aim = s.aim == null ? SLAM_AT : s.aim;
        GuyPose p = switch (s.act) {
            case STAND -> s.pace <= 0 ? rest(f) : GuyPose.mix(rest(f), walk(s.walked, f), Math.min(1, s.pace));
            case SLAM -> slam(aim, f).pose(t);
            case CLOSE -> closes(rest(f), 0, f).pose(t);
            case SWEEP -> sweep(t, f);
            case YARD -> yard(f).pose(t);
            case RODS -> rods(f).pose(t);
            case COLD -> cold(f).pose(t);
            case STILL -> still(aim, f).pose(t);
            case SHOVE -> shove(f).pose(t);
            case HURL -> hurl(f).pose(t);
            case HAUL -> haul(t, aim, f);
            case SPLIT -> split(f).pose(Math.min(t, GuyGeometry.SPLIT_CLOSES));
            case GROW -> grow(t, s.was, s.size);
            case WEDGED -> wedged(t, f);
            case BROKEN -> broken(t, f, s.broke == null ? GuyBlade.TIME : s.broke);
            case DROPPED -> dropped(f).pose(t);
            case SHOCKED -> shocked(t, f);
            case FROZEN -> frozen(f).pose(t);
            case SPENT -> spent(f).pose(t);
            case DARK -> dark(f).pose(t);
            case DOWN -> down(f).pose(t);
            case KNOCK -> knock(f).pose(t);
            case ASK -> ask(f).pose(t);
            case SORRY -> sorry(f).pose(t);
            case REACH -> reach(f).pose(t);
            case HEARS -> hears(f).pose(t);
            case SIX -> six(f).pose(t);
            case MENDS -> mends(f).pose(t);
            case WINDS -> winds(t, f);
            case NOBODY -> nobody(f).pose(t);
            case WATCHES -> watches(f).pose(t);
        };
        light(p, s, t);
        if (s.part == 3 && s.act != GuyAct.DOWN) carried(p, s.clock, s.act == GuyAct.HAUL ? .3 : 1);
        return alive(p, s.clock, s.act);
    }

    /** Which blade is lit, and how much of the light is on. */
    private static void light(GuyPose p, Show s, double t) {
        GuyBlade blade = s.act.blade;
        if (blade == null || blade.in(s.gone)) return;
        double off = switch (s.act) {
            case SLAM -> 1 - smooth(32, 46, t);
            case CLOSE -> 1 - smooth(20, 34, t);
            case SWEEP -> 1 - smooth(38, 52, t);
            case YARD -> 1 - smooth(168, 180, t);
            case RODS -> 1 - smooth(104, 116, t);
            case COLD -> 1 - smooth(116, 130, t);
            case STILL -> 1 - smooth(84, 98, t);
            case HURL -> 1 - smooth(32, 42, t);
            case GROW -> 1 - smooth(42, 56, t);
            default -> 1;
        };
        p.lit(blade, smooth(0, 10, t) * off);
    }

    // ---------------------------------------------------------------- what never stops

    /** He breathes, his arm shudders, and now and then the time in him skips: his head is back where it was half a second ago. */
    private static GuyPose alive(GuyPose p, double t, GuyAct act) {
        double much = act == GuyAct.DOWN ? .5 : 1, breath = Math.sin(t * .11), shudder = Math.sin(t * 1.9) * Math.sin(t * .31);
        double skip = Math.floor(t / 47), s = t - skip * 47, back = s > 30 && s < 33 && act != GuyAct.DOWN ? 1 : 0;
        double turn = .16 * Math.sin((t - back * 10) * .07 + skip), nod = .05 * Math.sin((t - back * 10) * .19);
        p.add(GuyPose.CHEST, .025 * breath * much).add(GuyPose.CHEST + 2, .01 * shudder);
        p.add(GuyPose.HEAD, nod - .02 * breath).add(GuyPose.HEAD + 1, (turn + back * .5) * much).add(GuyPose.HEAD + 2, -back * .35);
        p.add(GuyPose.SCARF, .08 * Math.sin(t * .09)).add(GuyPose.SCARF + 1, .05 * Math.sin(t * .13));
        return p.glow(p.glow() * (.82 + .18 * Math.sin(t * .35) + .1 * shudder));
    }

    /** In part three the arm holds him up: his feet only touch the ground when it lets them. */
    private static void carried(GuyPose p, double t, double much) {
        p.add(GuyPose.LIFT, (12 + 2 * Math.sin(t * .1)) * much);
        p.add(GuyPose.FOOT_L + 1, (6 + Math.sin(t * .1)) * much).add(GuyPose.FOOT_L + 2, -8 * much).add(GuyPose.FOOT_R + 1, (4 + Math.sin(t * .1 + 1)) * much).add(GuyPose.FOOT_R + 2, -11 * much);
        p.add(GuyPose.HEEL_L, .5 * much).add(GuyPose.HEEL_R, .6 * much);
    }

    // ---------------------------------------------------------------- how he gets about

    /** How far a step of each foot is: two of them and a pull of the arm go to this many blocks. */
    static final double STRIDE = 2.2;

    /** A foot that stays where it was put down until it is lifted: how far ahead of him it is, and how high. */
    private static double[] step(double walked, double late, double at) {
        double k = Mth.positiveModulo(walked / STRIDE - late, 1), on = smooth(0, .375, k);
        return new double[] {STRIDE * on - STRIDE / 2 - STRIDE * k + at + STRIDE * .3, 5 * Math.sin(on * Math.PI)};
    }

    /** He walks, and the arm comes after him like something heavy on a rope. */
    private static GuyPose walk(double walked, double f) {
        double[] left = step(walked, 0, .1), right = step(walked, .5, -.15);
        double k = Mth.positiveModulo(walked / STRIDE - .2, 1), drags = Mth.clamp((k - .2) / .45, 0, 1), sway = Math.sin(walked / STRIDE * Math.PI * 2);
        double hand = 1.2 + STRIDE * drags * drags * drags - STRIDE * k + STRIDE * .3;
        return rest(f).side(2 * sway).lift(-1 + 1.2 * Math.abs(sway)).roll(.05 * sway).hand(-36, 21 * f, hand * 16)
            .chest(.46, .14 * Math.sin(walked / STRIDE * Math.PI * 2 - 1), .08 * sway).footL(9, left[1], left[0] * 16).footR(-10, right[1], right[0] * 16)
            .heels(.08 * left[1], .08 * right[1]).scarf(.16 * sway, .1 * sway);
    }

    /** The arm reaches out, takes hold of the ground and pulls him along behind it. aim: where it takes hold. */
    private static GuyPose haul(double t, Vec3 aim, double f) {
        double go = smooth(4, 24, t), up = Math.sin(go * Math.PI) * 44, pull = smooth(30, 44, t) * (1 - smooth(50, 72, t)), back = smooth(62, 80, t);
        Vec3 from = new Vec3(-34, 23 * f, 34), to = new Vec3(aim.x, aim.y + 23 * f, aim.z);
        return rest(f).lift(5 * pull).hand(from.lerp(to, go).lerp(from, back).add(0, up, 0)).curl(t > 24 && t < 60 ? .35 : 0)
            .chest(.42 + .3 * pull, 0, .1 * pull).waist(.32 - .5 * pull, 0, 0).head(-.62 - .3 * pull, .35 * Math.sin(t * .5) * pull, .16 + .2 * Math.sin(t * .7) * pull)
            .footL(9, 4 + 7 * pull, -14 - 12 * pull).footR(-8, 3 + 7 * pull, -8 - 14 * pull).heels(.6 + .5 * pull, .7 + .5 * pull)
            .scarf(-.7 * pull, .2 * pull).handL(-1.6, 0, -.62 - pull).armL(-1.05 - .7 * pull, -.05, .1);
    }

    // ---------------------------------------------------------------- his blows

    /** Back to standing, the arm on its knuckles. */
    private static void stands(GuyPose p, double f) {
        p.lift(0).side(0).twist(0).waist(.32, 0, 0).chest(.42, 0, 0).head(-.62, -.12, .16).hand(-34, 23 * f, 34).grip(0, 0, 0).curl(0).pole(-.75, .55, -.5)
            .footL(9, 0, -5).footR(-10, 0, 7).scarf(0, 0).glow(1);
    }

    /** Up for 26 ticks, down in 4, held for 8, and then the arm drags back. */
    private static GuyKeys slam(Vec3 at, double f) {
        double high = Math.min(1.12, f);
        return GuyKeys.from(rest(f)).holds(0).at(6, p -> p.hand(-40, 30 * f, 14).chest(.5, 0, .05).waist(.42, 0, 0).curl(.4))
            .at(21, p -> p.hand(-34, 104 * high, -6).chest(.02, 0, -.1).waist(-.06, 0, 0).head(-.35, -.2, .1).curl(1).lift(1).pole(-.95, -.1, -.5).scarf(-.3, .2).footR(-11, 0, 0).glow(1.4))
            .at(26, p -> p.hand(-32, 108 * high, -12).chest(-.04, 0, -.12))
            .at(30, HIT, p -> p.hand(at.x, at.y + 15 * f, at.z).chest(.86, .1, .06).waist(.62, 0, 0).head(-1.05, -.1, .2).lift(-3).pole(-.75, .75, -.4).scarf(.7, 0).footR(-11, 0, 3).footL(9, 0, 6))
            .at(38, p -> p.hand(at.x, at.y + 14 * f, at.z).glow(1)).at(56, p -> stands(p, f));
    }

    /** He holds his arm out and closes the hand. */
    private static GuyKeys closes(GuyPose from, double t0, double f) {
        return GuyKeys.from(from).holds(t0)
            .at(t0 + 9, p -> p.hand(-30, 62 * f, 44).grip(-.9, 0, 0).curl(-.1).chest(.24, .1, 0).waist(.16, 0, 0).head(-.3, -.35, .1).pole(-.9, -.3, -.3))
            .at(t0 + 14, IN, p -> p.hand(-30, 58 * f, 40).curl(1.05).chest(.36, .1, 0).glow(1.7)).at(t0 + 24, p -> p.hand(-30, 56 * f, 40)).at(t0 + 42, p -> stands(p, f));
    }

    /** Where the sweep's fist is, {@code t} ticks in: radians to his right. */
    public static double sweeps(double t) {
        double from = GuyGeometry.SWEEP_FROM + .35 * smooth(4, 22, t), k = Mth.clamp((t - GuyGeometry.SWEEP_STARTS) / (GuyGeometry.SWEEP_ENDS - GuyGeometry.SWEEP_STARTS), 0, 1);
        return t < GuyGeometry.SWEEP_STARTS ? from : from + (GuyGeometry.SWEEP_TO - from) * k * k * (3 - 2 * k);
    }

    private static GuyPose sweep(double t, double f) {
        double a = sweeps(t), on = smooth(2, 18, t) * (1 - smooth(42, 62, t)), far = 3.9 * 16 * Math.min(1.1, .5 + .5 * f);
        GuyPose p = GuyKeys.from(rest(f)).holds(0).at(22, q -> q.twist(-.75).chest(.34, -.25, .05).curl(.5).head(-.5, .75, .1).footR(-14, 0, -4).glow(1.4)).holds(27)
            .at(35, q -> q.twist(.7).chest(.5, .3, 0).waist(.4, 0, 0).head(-.6, -.5, .1).scarf(0, .9).footR(-12, 0, 8)).holds(42).at(62, q -> stands(q, f)).pose(t);
        double[] is = p.is;
        double[] want = {-Math.sin(a) * far, 20, Math.cos(a) * far, -.6, .8, -.4};
        for (int i = 0; i < 3; i++) {
            is[GuyPose.HAND + i] = Mth.lerp(on, is[GuyPose.HAND + i], want[i]);
            is[GuyPose.POLE + i] = Mth.lerp(on, is[GuyPose.POLE + i], want[i + 3]);
        }
        return p;
    }

    /** His fingers go in and lift, and he drops the pieces one by one. */
    private static GuyKeys yard(double f) {
        GuyKeys k = lifts(f).holds(60);
        for (int i = 0; i < GuyGeometry.SLABS.length; i++) {
            int lands = GuyGeometry.drops(i);
            k.at(lands - 5, p -> p.hand(-36, 80 * f, 38)).at(lands, IN, p -> p.hand(-36, 62 * f, 44));
        }
        return k.at(186, p -> stands(p, f));
    }
    private static GuyKeys lifts(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(12, p -> p.hand(-30, 15 * f, 52).chest(.72, 0, 0).waist(.52, 0, 0).head(-.95, 0, .1).lift(-3).curl(-.25))
            .at(18, IN, p -> p.hand(-30, 11 * f, 52).curl(.35))
            .at(40, p -> p.hand(-36, 76 * f, 40).grip(-.5, 0, 0).chest(.2, .05, 0).waist(.12, 0, 0).head(-.15, 0, .1).lift(0).curl(.5).pole(-.95, -.2, -.4).glow(1.4));
    }

    /** Four blades fly out of the arm, and then his palm goes down. */
    private static GuyKeys rods(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(16, p -> p.twist(-.6).hand(-66 * Math.min(1, f + .1), 52, -18).chest(.2, -.2, 0).curl(.7).head(-.5, .6, .1).pole(-.8, .7, -.6).footR(-14, 0, -4).glow(1.3))
            .at(22, IN, p -> p.twist(.45).hand(-10, 70 * f, 62).chest(.5, .2, 0).waist(.42, 0, 0).curl(-.2).head(-.6, -.4, .1).scarf(.1, .8)).at(34, p -> p.twist(.55))
            .at(56, p -> p.twist(0).hand(-34, 34 * f, 34).chest(.42, 0, 0).waist(.32, 0, 0).scarf(0, 0).footR(-10, 0, 7).head(-.62, -.12, .16))
            .at(82, p -> p.hand(-30, 78 * f, 34).grip(-.3, 0, 0).curl(-.35).chest(.12, 0, 0).waist(.05, 0, 0).head(-.3, 0, .1).pole(-.95, -.2, -.4).glow(1.5))
            .at(92, HIT, p -> p.hand(-28, 11 * f, 52).grip(0, 0, 0).chest(.78, 0, 0).waist(.56, 0, 0).head(-1, 0, .1).lift(-4).pole(-.75, .75, -.4)).holds(112).at(138, p -> stands(p, f));
    }

    /** His palm goes down flat, and the cold goes from it. */
    private static GuyKeys cold(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(12, p -> p.hand(-26, 62 * f, 34).grip(-.3, 0, 0).chest(.2, 0, 0).waist(.16, 0, 0).curl(-.35).pole(-.95, -.2, -.4).glow(1.3))
            .at(20, IN, p -> p.hand(-20, 11 * f, 48).grip(0, 0, 0).chest(.8, 0, 0).waist(.6, 0, 0).head(-1.1, 0, .1).lift(-4).pole(-.75, .75, -.4)).holds(118).at(146, p -> stands(p, f));
    }

    /** His hand closes on the floor, and once somebody is in it the arm comes down there. */
    private static GuyKeys still(Vec3 at, double f) {
        double high = Math.min(1.12, f);
        return GuyKeys.from(rest(f)).holds(0).at(14, p -> p.hand(-20, 70, 60).grip(-.8, 0, 0).curl(-.4).chest(.3, 0, 0).glow(1.4)).at(26, IN, p -> p.curl(1).hand(-22, 60, 54)).holds(46)
            .at(66, p -> p.hand(-30, 104 * high, -6).grip(0, 0, 0).chest(0, 0, -.1).waist(-.06, 0, 0).head(-.35, -.2, .1).pole(-.95, -.1, -.5)).holds(74)
            .at(GuyGeometry.PATCH_LANDS, HIT, p -> p.hand(at.x, at.y + 15 * f, at.z).chest(.86, .1, .06).waist(.62, 0, 0).head(-1.05, -.1, .2).lift(-3).pole(-.75, .75, -.4)).holds(88).at(112, p -> stands(p, f));
    }

    /** The elbow comes round at whoever is beside him. */
    private static GuyKeys shove(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(6, p -> p.twist(.4).hand(-8, 40 * f, 40).chest(.3, .2, 0).curl(.8).pole(-.9, 0, .2).head(-.4, -.4, .1))
            .at(10, IN, p -> p.twist(-.8).hand(-52, 44 * f, 30).chest(.34, -.35, .1).waist(.3, 0, 0).pole(-1, .1, .3).head(-.4, .5, .1).scarf(0, -.8)).holds(14).at(28, p -> stands(p, f));
    }

    /** Back over his shoulder, and out: what leaves his hand is the blow itself. */
    private static GuyKeys hurl(double f) {
        double high = Math.min(1.12, f);
        return GuyKeys.from(rest(f)).holds(0).at(18, p -> p.twist(-.5).hand(-46, 92 * high, -22).chest(.02, -.2, -.1).waist(-.06, 0, 0).head(-.1, .4, .1).curl(1).pole(-.95, -.1, -.5).footR(-13, 0, -5).glow(1.6)).holds(24)
            .at(HURL, HIT, p -> p.twist(.4).hand(-16, 84 * high, 58).chest(.5, .2, .05).waist(.36, 0, 0).head(-.2, -.3, .1).curl(-.3).scarf(0, .7)).holds(34).at(50, p -> stands(p, f));
    }
    private static final int HURL = GuyGeometry.HURL_LANDS;

    // ---------------------------------------------------------------- what is done to him

    /** The arm comes open and hangs there. */
    private static GuyKeys split(double f) {
        return GuyKeys.from(rest(f)).holds(6).at(12, OUT, p -> p.hand(-44, 40 * f, 40).chest(.2, -.2, .16).head(-.2, .4, .3).curl(-.3).split(2.6).hurt(.8).glow(1.9))
            .at(24, p -> p.hand(-34, 17 * f, 36).chest(.62, 0, .12).waist(.5, 0, 0).head(-.8, .5, .2).lift(-5).curl(.1).split(3.6).hurt(0));
    }
    private static GuyPose open(double f) { return split(f).pose(GuyGeometry.SPLIT_CLOSES); }

    /** It knits, and it is bigger than it was. */
    private static GuyPose grow(double t, double was, double size) {
        double k = smooth(8, 36, t) + .12 * Math.sin(Mth.clamp((t - 30) / 12, 0, 1) * Math.PI), f = was + (size - was) * k;
        return GuyKeys.from(open(was)).holds(0).at(26, p -> p.hand(-36, 30 * was, 38).chest(.4, 0, .05).head(-.7, .4, .2)).at(38, p -> p.hand(-42, 46 * size, 34).chest(.12, -.1, 0).waist(.1, 0, 0).head(-.2, .2, .1).lift(0).curl(-.4).glow(1.6))
            .at(54, p -> stands(p, size)).pose(t).size(f).split(3.6 * (1 - smooth(0, 30, t)));
    }

    /** It pulls, and it can't: he is on his knees until he has it out. */
    private static GuyPose wedged(double t, double f) {
        double pull = t < 92 ? .65 * (.5 + .5 * Math.sin(t * .55)) : 0, out = smooth(92, 104, t);
        GuyPose p = GuyKeys.from(open(f)).holds(0).at(26, q -> q.chest(.7, 0, .16).waist(.6, 0, 0).head(-.6, .7, .3).lift(-8).footR(-11, 0, -9).heels(0, .6)).holds(92).at(120, q -> { stands(q, f); q.heels(0, 0); }).pose(t);
        return p.split((3.6 - 1.2 * smooth(0, 22, t) - pull) * (1 - out)).hurt(.35 * Math.max(0, Math.sin(t * .7)) * (1 - out)).glow(1 + .9 * (1 - out));
    }

    /** What the blade was for goes off in his own arm. */
    private static GuyPose broken(double t, double f, GuyBlade blade) {
        double[] reel = switch (blade) {
            case TIME -> new double[] {-52, 92, 34};
            case LIFT -> new double[] {-26, 122, 0};
            case VOLT -> new double[] {-56, 56, 18};
            case COLD -> new double[] {-40, 34, 44};
            case HEAL -> new double[] {-46, 48, 30};
        };
        boolean up = blade == GuyBlade.TIME || blade == GuyBlade.LIFT;
        double high = Math.min(1.1, f), on = smooth(0, 6, t) * (1 - smooth(68, 82, t)), much = blade == GuyBlade.TIME ? 0 : blade == GuyBlade.VOLT ? 2.6 : 1;
        GuyPose p = GuyKeys.from(rest(f).hand(-42, 66 * high, 34).chest(.16, -.1, 0).waist(.1, 0, 0).head(-.35, 0, .1).curl(-.2).pole(-.95, .1, -.4)).holds(0)
            .at(6, OUT, q -> q.hand(reel[0], reel[1] * high, reel[2]).chest(.1, -.35, .24).waist(0, 0, .1).head(0, .6, .45).curl(blade == GuyBlade.COLD ? 1 : -.5).footL(13, 0, -10).scarf(.1, .9)).at(14, q -> q.scarf(0, .2))
            .at(70, q -> { if (up) q.chest(.34, -.2, .2).waist(.2, 0, 0).head(-.1, -.7, -.1); else q.hand(reel[0], reel[1] * .6 * f, reel[2]).chest(.66, -.1, .16).waist(.5, 0, 0).head(-.6, .4, .4).lift(-5); })
            .at(94, q -> stands(q, f)).pose(t);
        return tremble(p, t, much * on).hurt(1 - smooth(0, 12, t));
    }
    private static GuyPose tremble(GuyPose p, double t, double much) {
        return p.add(GuyPose.HAND, Math.sin(t * 3) * much).add(GuyPose.HAND + 1, Math.cos(t * 3.4) * much).add(GuyPose.HAND + 2, Math.sin(t * 2.6) * much);
    }

    /** One hard hit and he loses all of it, and one piece comes down on him. */
    private static GuyKeys dropped(double f) {
        return GuyKeys.from(lifts(f).pose(60)).holds(0).at(5, OUT, p -> p.hand(-54, 40 * f, 10).chest(.3, -.35, .3).waist(.2, 0, .14).head(-.4, .5, .5).curl(-.2).side(5).scarf(.2, .9).hurt(1))
            .at(22, p -> p.hand(-40, 20 * f, 40).chest(.8, 0, .1).waist(.6, 0, 0).head(-.8, 0, .3).lift(-5).side(3).curl(.2).glow(.35).hurt(0)).holds(66).at(88, p -> stands(p, f));
    }

    /** It had nowhere to go but back. */
    private static GuyPose shocked(double t, double f) {
        GuyPose p = GuyKeys.from(rods(f).pose(GuyGeometry.CIRCUIT)).holds(0).at(4, p1 -> {}).at(8, OUT, q -> q.hand(-60, 60 * f, 4).chest(.1, -.3, .3).waist(0, 0, .1).head(.1, .5, .5).curl(-.4).lift(0))
            .at(28, q -> q.hand(-44, 24 * f, 34).chest(.8, 0, .12).waist(.6, 0, 0).head(-.8, 0, .3).lift(-5).curl(.2).glow(.3)).holds(50).at(72, q -> stands(q, f)).pose(t);
        return tremble(p, t, 2.2 * smooth(3, 6, t) * (1 - smooth(26, 34, t))).hurt(.7 * smooth(3, 5, t) * (1 - smooth(5, 32, t)));
    }

    /** His own hand is frozen to the step, and he pulls at it. */
    private static GuyKeys frozen(double f) {
        return GuyKeys.from(cold(f).pose(60)).holds(0).at(5, OUT, p -> p.chest(.5, -.2, .1).waist(.3, 0, 0).head(-.5, .3, .3).hurt(1)).at(18, p -> p.chest(.7, .1, 0).hurt(0)).at(30, p -> p.chest(.46, -.2, .14))
            .at(42, p -> p.chest(.74, .1, 0)).at(54, p -> p.chest(.5, -.1, .1)).at(76, p -> stands(p, f));
    }

    /** It lies where it fell, and he leans on it. */
    private static GuyKeys spent(double f) {
        return GuyKeys.from(closes(rest(f), 0, f).pose(24)).holds(0).at(12, IN, p -> p.hand(-30, 12 * f, 50).grip(.5, 0, 0).curl(.1).chest(.78, 0, .1).waist(.56, 0, 0).head(-.75, .2, .3).lift(-5).pole(-.75, .55, -.5).glow(.4)).holds(30).at(45, p -> stands(p, f));
    }

    /** The light goes out of the arm, and it is only an arm. */
    private static GuyKeys dark(double f) {
        return GuyKeys.from(rest(f).hand(-30, 62 * f, 44).grip(-.9, 0, 0).curl(.7).chest(.24, .1, 0).waist(.16, 0, 0).pole(-.9, -.3, -.3)).holds(0)
            .at(16, p -> p.hand(-34, 34 * f, 34).grip(-.4, 0, 0).curl(.1).chest(.6, 0, .12).waist(.44, 0, 0).head(-.7, .95, .1).lift(-3).glow(0)).at(30, p -> p.hand(-36, 13 * f, 34).grip(0, 0, 0).head(-.5, .9, .2).pole(-.75, .55, -.5)).holds(100)
            .at(118, p -> stands(p, f));
    }

    /** On his knees, the arm lying out beside him, looking at the scarf in his other hand. */
    private static GuyKeys down(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(8, OUT, p -> p.hand(-50, 40 * f, 20).chest(.1, -.3, .25).waist(.1, 0, .1).head(-.1, .4, .4).curl(-.4).hurt(.8))
            .at(34, IN, p -> p.hand(-46, 9 * f, 40).grip(.4, 0, 0).curl(.2).chest(.6, 0, .1).waist(.42, 0, 0).head(-.4, .1, .2).lift(-14).footL(9, 0, 2).footR(-10, 1, -14).heels(0, 1.1).glow(.25).hurt(0))
            .at(64, p -> p.head(-.15, .7, .2).handL(-1.8, 0, -.7).armL(-1.15, -.05, .1).glow(.12));
    }

    // ---------------------------------------------------------------- the night he comes to town

    /** Down to somebody's door, the arm behind him where it is in nobody's way, and his own hand up to knock: drawn back, and on the wood. */
    private static void raised(GuyPose p, double f) {
        p.lift(0).side(0).forward(0).twist(0).waist(.69, -.07, 0).chest(.72, .14, .18).head(-1.15, -.3, .25).armL(-1.75, -.8, -.03).handL(-1.55, 0, 0)
            .hand(-46, 23 * f, -14).grip(0, 0, 0).curl(0).pole(-.9, .5, -.4).footL(9, 0, -5).footR(-10, 0, 7).scarf(0, 0);
    }
    private static void knocks(GuyPose p) { p.chest(.75, .19, .18).head(-1.2, -.3, .25).armL(-2.02, -.9, -.03).handL(-.99, 0, 0).scarf(.35, 0); }
    /** His head as low as the latch, and on its side to get into the gap. */
    private static void bent(GuyPose p, double f) {
        p.side(-4).forward(6).waist(1, 0, 0).chest(.72, -.1, .1).head(-1.45, .1, 1.3).armL(-.6, 0, -.2).handL(-.6, 0, -.3).hand(-46, 23 * f, -16).footL(9, 0, -10).footR(-10, 0, -2).scarf(0, 0);
    }

    private static GuyKeys knock(double f) {
        GuyKeys k = GuyKeys.from(rest(f)).holds(0).at(GuyGeometry.KNOCKS[0] - 4, p -> raised(p, f));
        for (int at : GuyGeometry.KNOCKS) k.at(at, HIT, GuyMotion::knocks).at(at + 5, p -> raised(p, f));
        return k.holds(46);
    }
    private static GuyKeys ask(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> raised(p, f)).at(GuyGeometry.BENDS, p -> bent(p, f));
    }
    /** Up out of it, with his hand on the door. */
    private static GuyKeys sorry(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> bent(p, f)).at(GuyGeometry.SHUTS - 6, p -> { raised(p, f); p.head(-.95, -.3, .1); }).at(GuyGeometry.SHUTS, p -> p.armL(-1.35, -.7, 0).handL(-1.35, 0, 0))
            .at(26, p -> p.head(-.8, -.2, .3)).at(44, p -> { stands(p, f); p.armL(-1.05, -.05, .1).handL(-1, 0, -.62).forward(0); });
    }
    /** The arm goes in past the door, has a feel round, takes hold and comes out; and he puts down what is in it. */
    private static GuyKeys reach(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> bent(p, f))
            .at(12, p -> p.side(0).forward(-4).waist(.5, .1, 0).chest(.4, .5, 0).head(-.8, -.3, .1).armL(-.8, 0, -.1).handL(-.8, 0, -.3).hand(-40, 42 * f, 4).grip(-1.2, 0, 0).curl(-.3).pole(-.9, .4, -.4).footR(-12, 0, -8).glow(1.4))
            .at(GuyGeometry.REACHES, IN, p -> p.forward(4).waist(.6, 0, 0).chest(.6, -.5, 0).head(-1, .6, .2).armL(-.7, 0, -.1).hand(2, 25 * f, 78).grip(-1.1, 0, 0).curl(0).pole(-.9, .6, -.2).footR(-10, 0, -8))
            .at(23, p -> p.hand(8, 20 * f, 78)).at(28, p -> p.hand(-5, 28 * f, 78)).at(GuyGeometry.HAS, IN, p -> p.hand(0, 24 * f, 78).curl(.7))
            .at(42, p -> p.forward(-2).waist(.36, 0, 0).chest(.4, -.2, .05).head(-.7, .1, .1).hand(-18, 40 * f, 40).grip(-.8, .3, 0).glow(1))
            .at(GuyGeometry.LETS, p -> p.forward(0).twist(-.5).hand(-34, 24 * f, 46).grip(-.4, 0, 0).curl(-.2).chest(.5, 0, 0).head(-.75, .2, .15))
            .at(74, p -> { stands(p, f); p.armL(-1.05, -.05, .1).handL(-1, 0, -.62); });
    }
    /** His head comes up and round to it, and his own hand beats the time. */
    private static GuyKeys hears(double f) {
        return GuyKeys.from(rest(f)).holds(0).at(4, OUT, p -> p.waist(.18, 0, 0).chest(.2, .1, 0).head(-.35, .35, -.25).armL(-1.5, -.3, .1).handL(-1.5, 0, -.3))
            .at(GuyGeometry.COUNTS, IN, p -> p.armL(-1.25, -.3, .1).handL(-1.1, 0, -.3).head(-.25, .35, -.25).scarf(.4, 0)).at(14, p -> p.scarf(0, 0)).at(26, p -> { stands(p, f); p.armL(-1.05, -.05, .1).handL(-1, 0, -.62); });
    }

    /** When, in {@link GuyAct#SIX}, he looks at the arm, sees nothing of his in it, and has laid it down; and when, in {@link GuyAct#MENDS}, the door stands and he knocks on it. */
    public static final int LOOKS_AT_IT = 34, LAYS_IT = 86, LAID = 138, STANDS_IT = 30, LEAVES_IT = 46;
    public static final int[] TWICE = {66, 77};

    private static GuyKeys six(double f) {
        double high = Math.min(1.12, f);
        return GuyKeys.from(slam(SLAM_AT, f).pose(26)).holds(12)
            // his face first: it isn't the same face any more. Then the arm, up there over all of them.
            .at(24, p -> p.head(-.15, .35, -.2)).at(LOOKS_AT_IT, p -> p.head(-.2, -.75, .1)).at(LOOKS_AT_IT + 8, p -> p.head(-.55, -.95, .2).glow(1.2)).holds(LAYS_IT)
            .at(LAYS_IT + 30, p -> p.hand(-46, 60 * high, 34).grip(-.7, 0, 0).curl(-.25).chest(.24, -.1, 0).waist(.2, 0, 0).head(-.55, -.8, .2).glow(.6).pole(-.95, .1, -.4).scarf(0, 0))
            .at(LAID, p -> p.hand(-48, 13 * f, 38).grip(0, 0, 0).curl(-.1).chest(.5, -.1, 0).waist(.4, 0, 0).head(-.85, -.7, .2).glow(.35).pole(-.75, .55, -.5).lift(-2)).holds(LAID + 14)
            .at(LAID + 34, p -> { stands(p, f); p.glow(.3).head(-.4, .3, .1); });
    }
    /** The big hand has the door by its edge, and pushes it home as if it might break. */
    private static GuyKeys mends(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> p.glow(.3).twist(0).waist(.6, 0, 0).chest(.6, -.4, 0).head(-1, .5, .2).hand(-30, 34 * f, 62).grip(-1.2, .5, 0).curl(.6).pole(-.9, .6, -.2).footR(-10, 0, -8))
            .at(STANDS_IT, p -> p.hand(-6, 32 * f, 60)).at(LEAVES_IT, p -> p.hand(-40, 30 * f, 14).curl(0).grip(-.4, 0, 0).chest(.6, 0, .1))
            .at(TWICE[0] - 4, p -> { raised(p, f); p.glow(.3); }).at(TWICE[0], HIT, GuyMotion::knocks).at(TWICE[0] + 5, p -> raised(p, f)).at(TWICE[1], HIT, GuyMotion::knocks).at(TWICE[1] + 5, p -> raised(p, f))
            .holds(110).at(134, p -> { stands(p, f); p.glow(.3).armL(-1.05, -.05, .1).handL(-1, 0, -.62); });
    }

    // ---------------------------------------------------------------- the third mast

    /** One pull of the light: down with it in the big hand, and up for more of it while his own holds on. */
    public static final int PULL = 26, PULLED = 14;
    /** When, in {@link GuyAct#NOBODY}, he looks up from his empty hand, sees them, sees the arm go up by itself, and it comes down; and when, in {@link GuyAct#WATCHES}, he has found where the light goes and looks at her scarf. */
    public static final int LOOKS_UP = 58, SEES_THEM = 96, SEES_IT = 168, FALLS = 214, FOUND = 96, HERS = 150;

    /** So high over him that {@code much} of the arm's 62 pixels are above his shoulder, however big it is. */
    private static double high(double f, double much) { return 64 + much * Math.min(1.12, f); }
    /** Up as far as he goes, his face after it. */
    private static void reaches(GuyPose p, double f) {
        p.twist(-.12).waist(.02, 0, 0).chest(.04, -.1, -.08).head(-1.05, -.25, .12).lift(1).hand(-22, high(f, 50), 22).grip(-.4, 0, 0).curl(.75).pole(-.95, -.1, -.5)
            .armL(-1.95, -.55, -.05).handL(-1.05, 0, -.2).footL(9, 0, -3).footR(-11, 0, 8).scarf(.1, 0).glow(1.25);
    }
    /** And down with it to his own hand, all of him going back with the pull. */
    private static void hauled(GuyPose p, double f) {
        p.twist(.1).waist(.2, 0, 0).chest(.3, .1, .06).head(-1.15, -.05, .16).lift(-3).hand(-13, 62 * f, 40).grip(-.7, 0, 0).curl(.95).pole(-.9, .3, -.5)
            .armL(-1.6, -.5, -.05).handL(-1.35, 0, -.2).footL(9, 0, -7).scarf(-.25, .1);
    }
    /** Hand over hand, as you would for a child who has let out too much of it. */
    private static GuyPose winds(double t, double f) {
        if (t < GuyGeometry.TAKES) return GuyKeys.from(rest(f)).holds(0).at(GuyGeometry.TAKES, p -> reaches(p, f)).pose(t);
        return GuyKeys.from(rest(f)).at(0, p -> reaches(p, f)).at(PULLED, p -> hauled(p, f)).at(PULLED + 3, p -> p.curl(-.1).armL(-1.85, -.55, -.05)).at(PULL - 2, p -> { reaches(p, f); p.curl(0); }).at(PULL, p -> p.curl(.75))
            .pose((t - GuyGeometry.TAKES) % PULL);
    }

    /** The end of it lies in his palm. He turns it over; he looks up where it came from. Then there are people there: and behind his shoulder the arm goes up by itself. */
    private static GuyKeys nobody(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> hauled(p, f))
            .at(16, p -> p.twist(0).waist(.26, 0, 0).chest(.36, 0, .04).head(-.5, -.3, .1).hand(-15, 58 * f, 48).grip(-1.3, 3, 0).curl(-.15).armL(-1.35, -.35, 0).handL(-1.1, 0, -.4).lift(-1).scarf(0, 0).glow(.9)).holds(30)
            .at(40, p -> p.head(-.48, -.3, .42)).holds(LOOKS_UP)
            .at(LOOKS_UP + 14, p -> p.head(-1.4, -.2, .1).waist(.14, 0, 0).chest(.16, 0, 0).hand(-18, 52 * f, 46)).holds(SEES_THEM)
            // his own face, and his own hand, as you would stop somebody stepping off a kerb
            .at(SEES_THEM + 10, OUT, p -> p.head(-.52, .1, .04).waist(.24, 0, 0).chest(.3, 0, 0).hand(-34, 30 * f, 28).grip(0, 0, 0).curl(.2).armL(-1.75, -.2, .05).handL(-.35, 0, 0).glow(1))
            .at(SEES_THEM + 50, p -> p.hand(-40, 66 * f, 6).curl(.8).pole(-.95, .1, -.5).glow(1.3))
            .at(SEES_IT - 8, p -> p.hand(-32, high(f, 56), -8).curl(1).pole(-.95, -.1, -.5).glow(1.5))
            // he sees it, and gets hold of nothing
            .at(SEES_IT + 4, OUT, p -> p.head(-.75, -.95, .15).chest(.1, -.25, -.1).waist(.05, 0, 0).armL(-2.2, -1.15, .1).handL(-.7, 0, 0))
            .at(FALLS - 4, p -> p.hand(-30, high(f, 58), -14))
            .at(FALLS, HIT, p -> p.hand(SLAM_AT.x, SLAM_AT.y + 15 * f, SLAM_AT.z).chest(.86, .1, .06).waist(.62, 0, 0).head(-1.05, -.1, .2).lift(-3).pole(-.75, .75, -.4).armL(-1.2, -.2, .1).scarf(.7, 0));
    }

    /** It goes up through his fingers; his hand stays where it was; and once he has seen where it comes down he looks at her scarf, on his wrist. */
    private static GuyKeys watches(double f) {
        return GuyKeys.from(rest(f)).at(0, p -> hauled(p, f)).at(7, OUT, p -> { reaches(p, f); p.hand(-26, high(f, 55), 14).curl(-.45).head(-1.35, -.15, .1).armL(-2.1, -.4, 0); }).holds(24)
            .at(62, p -> p.twist(0).hand(-34, 58 * f, 40).grip(-.5, 0, 0).curl(-.1).pole(-.9, .2, -.5).head(-1.3, 0, .05).waist(.12, 0, 0).chest(.14, 0, 0).armL(-1.05, -.05, .1).handL(-1, 0, -.62).glow(.7))
            .at(FOUND, p -> { stands(p, f); p.head(-.86, 0, .08).glow(.55); }).holds(HERS - 14)
            .at(HERS, p -> p.head(-.22, .7, .22).handL(-1.8, 0, -.7).armL(-1.15, -.05, .1).chest(.4, 0, .04)).holds(HERS + 34).at(HERS + 50, p -> { stands(p, f); p.head(-.8, 0, .06).armL(-1.05, -.05, .1).handL(-1, 0, -.62).glow(.6); });
    }
}
