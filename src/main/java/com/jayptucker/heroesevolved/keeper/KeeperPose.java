package com.jayptucker.heroesevolved.keeper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * How the keeper holds himself, as points of him: in blocks, ahead of him, up, and to his right (the sketches' own,
 * tools/effect-sketches/keeper-model.js). {@link KeeperRig} works out every joint between. Every number of it is a channel in one row, so
 * one pose turns into another by moving each channel, and a key of {@link Keys} only names what it changes.
 */
public final class KeeperPose {
    static final int HIP = 0, CHEST = 3, HEAD = 6, LOOK = 9, HAND_R = 11, HAND_L = 14, FOOT_R = 17, FOOT_L = 20, POLE = 23, GRIP = 26, OPEN = 27, SWAY = 28, HAS = 29,
            BARE = 30, HAT = 31, EYE = 34, GONE = 35, CHANNELS = 36;

    final double[] is;

    private KeeperPose(double[] is) { this.is = is; }

    /** Doing nothing: his weight on the back foot, and the pole beside him. */
    public static KeeperPose rest() {
        return new KeeperPose(new double[CHANNELS]).hip(0, 1.72, 0).chest(.2, 2.78, 0).head(.55, 3.2, 0).look(0, .25).right(.95, 1.75, .75).left(.35, 1.35, -.7)
                .footR(.1, 0, .26).footL(-.1, 0, -.26).pole(.45, -1, .1).grip(.9);
    }
    /** The same with the lens in the crook of his left arm. */
    public static KeeperPose holding() { return rest().left(1, 1.72, -.12).open(.4); }

    public KeeperPose copy() { return new KeeperPose(is.clone()); }
    /** Between {@code a} and {@code b}, {@code k} of the way. */
    public static KeeperPose mix(KeeperPose a, KeeperPose b, double k) {
        double[] is = new double[CHANNELS];
        Arrays.setAll(is, i -> a.is[i] + (b.is[i] - a.is[i]) * k);
        return new KeeperPose(is);
    }
    private KeeperPose set(int from, double... values) { System.arraycopy(values, 0, is, from, values.length); return this; }

    public KeeperPose hip(double ahead, double up, double right) { return set(HIP, ahead, up, right); }
    public KeeperPose chest(double ahead, double up, double right) { return set(CHEST, ahead, up, right); }
    public KeeperPose head(double ahead, double up, double right) { return set(HEAD, ahead, up, right); }
    /** His face: how far round to his right, and how far down. */
    public KeeperPose look(double right, double down) { return set(LOOK, right, down); }
    public KeeperPose right(double ahead, double up, double right) { return set(HAND_R, ahead, up, right); }
    public KeeperPose left(double ahead, double up, double right) { return set(HAND_L, ahead, up, right); }
    public KeeperPose footR(double ahead, double up, double right) { return set(FOOT_R, ahead, up, right); }
    public KeeperPose footL(double ahead, double up, double right) { return set(FOOT_L, ahead, up, right); }
    /** Which way the pole points from his right hand, and how much of it is behind the hand. */
    public KeeperPose pole(double ahead, double up, double right) { return set(POLE, ahead, up, right); }
    public KeeperPose grip(double behind) { return set(GRIP, behind); }
    /** His left hand: 0 shut to 1 spread. */
    public KeeperPose open(double open) { return set(OPEN, open); }
    /** How far the hem of his coat is blown back. */
    public KeeperPose sway(double sway) { return set(SWAY, sway); }
    /** 1 while the pole isn't in his hand (it is in the lamp, or in the light). */
    public KeeperPose has(double has) { return set(HAS, has); }
    /** 1 with his hat off, and then where it is. */
    public KeeperPose bare(double bare) { return set(BARE, bare); }
    public KeeperPose hat(double ahead, double up, double right) { return set(HAT, ahead, up, right); }
    /** The one that was a man's: 0 shut to 1 open. */
    public KeeperPose eye(double open) { return set(EYE, open); }
    /** 1 once there is only the coat. */
    public KeeperPose gone(double gone) { return set(GONE, gone); }
    KeeperPose add(int channel, double by) { is[channel] += by; return this; }

    public double eye() { return is[EYE]; }
    public double gone() { return is[GONE]; }
    public double has() { return is[HAS]; }

    /** How he gets to a key from the one before. */
    public enum Ease {
        LINE, SOFT, OUT, HIT;
        public double of(double k) {
            return switch (this) { case LINE -> k; case SOFT -> k * k * (3 - 2 * k); case OUT -> 1 - Math.pow(1 - k, 3); case HIT -> k * k * k * k; };
        }
    }
    /** A move of his as keys: a key changes only what it names, and keeps the rest of the one before it. */
    public static final class Keys {
        private record Key(double at, KeeperPose pose, Ease ease) {}
        private final List<Key> keys = new ArrayList<>();
        private KeeperPose last;

        public static Keys from(KeeperPose pose) { Keys k = new Keys(); k.last = pose; k.keys.add(new Key(0, pose, Ease.LINE)); return k; }
        public Keys at(double tick, Consumer<KeeperPose> change) { return at(tick, Ease.SOFT, change); }
        public Keys at(double tick, Ease ease, Consumer<KeeperPose> change) {
            last = last.copy();
            change.accept(last);
            keys.add(new Key(tick, last, ease));
            return this;
        }
        public Keys holds(double tick) { return at(tick, Ease.LINE, p -> {}); }
        /** His body at this tick; a copy, so what trembles can be added to it. */
        public KeeperPose pose(double tick) {
            if (tick <= keys.getFirst().at) return keys.getFirst().pose.copy();
            for (int i = 1; i < keys.size(); i++) {
                Key to = keys.get(i), from = keys.get(i - 1);
                if (tick < to.at) return mix(from.pose, to.pose, to.ease.of((tick - from.at) / (to.at - from.at)));
            }
            return keys.getLast().pose.copy();
        }
    }
}
