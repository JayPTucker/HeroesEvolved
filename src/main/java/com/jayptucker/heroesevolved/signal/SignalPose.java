package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.keeper.KeeperPose.Ease;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * How the Signalman holds himself, as points of him: in blocks, ahead of him, up, and to his right (the sketches' own,
 * tools/effect-sketches/signalman-model.js). {@link SignalRig} works out every joint between. Every number of it is a channel in one row, as the
 * keeper's is ({@code keeper/KeeperPose}): a key of {@link Keys} only names what it changes.
 * <p>
 * His arm is a railway signal's. {@link #ARM} is how far up it is, in radians: 0 is straight out and says stop, {@link SignalGeometry#CLEAR_AT}
 * says clear, {@link SignalGeometry#HANGS_AT} hangs and says nothing. {@link #FRONT} swings it round to before him.
 */
public final class SignalPose {
    static final int HIP = 0, CHEST = 3, HEAD = 6, LOOK = 9, ARM = 11, FRONT = 12, OTHER = 13, HAND = 14, HAMMER = 17, GRIP = 20, FOOT_R = 21, FOOT_L = 24, SWAY = 27, BARE = 28,
            CRACK = 29, TWO = 30, HAS = 31, OPEN = 32, GONE = 33, CHANNELS = 34;

    final double[] is;

    private SignalPose(double[] is) { this.is = is; }

    /** Doing nothing: the arm hanging, and the hammer beside him. */
    public static SignalPose rest() {
        return new SignalPose(new double[CHANNELS]).hip(0, 1.6, 0).chest(.1, 2.62, 0).head(.34, 3.14, 0).look(0, .12).arm(SignalGeometry.HANGS_AT).other(SignalGeometry.HANGS_AT)
                .hand(.42, 1.35, -.8).hammer(.25, -1, -.15).grip(.5).footR(.1, 0, .27).footL(-.1, 0, -.27).has(1);
    }
    public SignalPose copy() { return new SignalPose(is.clone()); }
    /** Between {@code a} and {@code b}, {@code k} of the way. */
    public static SignalPose mix(SignalPose a, SignalPose b, double k) {
        double[] is = new double[CHANNELS];
        Arrays.setAll(is, i -> a.is[i] + (b.is[i] - a.is[i]) * k);
        // (He has the one arm or the other, never half of each; and so for what is in his hand.)
        for (int i : new int[]{TWO, HAS}) is[i] = b.is[i];
        return new SignalPose(is);
    }
    private SignalPose set(int from, double... values) { System.arraycopy(values, 0, is, from, values.length); return this; }

    public SignalPose hip(double ahead, double up, double right) { return set(HIP, ahead, up, right); }
    public SignalPose chest(double ahead, double up, double right) { return set(CHEST, ahead, up, right); }
    public SignalPose head(double ahead, double up, double right) { return set(HEAD, ahead, up, right); }
    /** His face: how far round to his right, and how far down. */
    public SignalPose look(double right, double down) { return set(LOOK, right, down); }
    /** The arm on his right, and the one he takes for his left later. */
    public SignalPose arm(double up) { return set(ARM, up); }
    public SignalPose front(double round) { return set(FRONT, round); }
    public SignalPose other(double up) { return set(OTHER, up); }
    /** His own left hand; which way the hammer points from it, and how much of that is behind the hand. */
    public SignalPose hand(double ahead, double up, double right) { return set(HAND, ahead, up, right); }
    public SignalPose hammer(double ahead, double up, double right) { return set(HAMMER, ahead, up, right); }
    public SignalPose grip(double behind) { return set(GRIP, behind); }
    public SignalPose footR(double ahead, double up, double right) { return set(FOOT_R, ahead, up, right); }
    public SignalPose footL(double ahead, double up, double right) { return set(FOOT_L, ahead, up, right); }
    /** How far the hem of his coat is blown back. */
    public SignalPose sway(double sway) { return set(SWAY, sway); }
    /** 1 while no glass is before the lamp. */
    public SignalPose bare(double bare) { return set(BARE, bare); }
    /** How badly the lamp is cracked: it flickers. */
    public SignalPose crack(double crack) { return set(CRACK, crack); }
    /** 1 once his left is a signal's arm too. */
    public SignalPose two(double two) { return set(TWO, two); }
    /** 1 while the hammer is in his hand. */
    public SignalPose has(double has) { return set(HAS, has); }
    public SignalPose open(double open) { return set(OPEN, open); }
    public SignalPose gone(double gone) { return set(GONE, gone); }
    SignalPose add(int channel, double by) { is[channel] += by; return this; }

    public double arm() { return is[ARM]; }
    public double other() { return is[OTHER]; }
    public double bare() { return is[BARE]; }
    public double crack() { return is[CRACK]; }
    public boolean two() { return is[TWO] > .5; }
    public boolean has() { return is[HAS] > .5; }

    /** What one arm of his says: how red the light is through its glasses, and how teal. */
    public static double red(double arm) { return 1 - SignalGeometry.smooth(.1, .42, Math.abs(arm)); }
    public static double teal(double arm) { return 1 - SignalGeometry.smooth(.1, .42, Math.abs(arm - SignalGeometry.CLEAR_AT)); }

    /** A move of his as keys: a key changes only what it names, and keeps the rest of the one before it. */
    public static final class Keys {
        private record Key(double at, SignalPose pose, Ease ease) {}
        private final List<Key> keys = new ArrayList<>();
        private SignalPose last;

        public static Keys from(SignalPose pose) { Keys k = new Keys(); k.last = pose; k.keys.add(new Key(0, pose, Ease.LINE)); return k; }
        public Keys at(double tick, Consumer<SignalPose> change) { return at(tick, Ease.SOFT, change); }
        public Keys at(double tick, Ease ease, Consumer<SignalPose> change) {
            last = last.copy();
            change.accept(last);
            keys.add(new Key(tick, last, ease));
            return this;
        }
        public Keys holds(double tick) { return at(tick, Ease.LINE, p -> {}); }
        public Keys back(double tick, SignalPose to) { return at(tick, p -> System.arraycopy(to.is, 0, p.is, 0, CHANNELS)); }
        /** His body at this tick; a copy, so what trembles can be added to it. */
        public SignalPose pose(double tick) {
            if (tick <= keys.getFirst().at) return keys.getFirst().pose.copy();
            for (int i = 1; i < keys.size(); i++) {
                Key to = keys.get(i), from = keys.get(i - 1);
                if (tick < to.at) return mix(from.pose, to.pose, to.ease.of((tick - from.at) / (to.at - from.at)));
            }
            return keys.getLast().pose.copy();
        }
    }
}
