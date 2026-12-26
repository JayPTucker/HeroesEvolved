package com.jayptucker.heroesevolved.guynorman;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A move of his body as keys: at this tick, this much of him is here. A key changes only what it names and keeps the rest of the one
 * before it, so a slam says where the arm goes and leaves his feet where they stand.
 */
public final class GuyKeys {
    /** How he gets to a key from the one before. */
    public enum Ease {
        LINE, SOFT, IN, OUT, HIT;

        public double of(double k) {
            return switch (this) {
                case LINE -> k;
                case SOFT -> k * k * (3 - 2 * k);
                case IN -> k * k * k;
                case OUT -> 1 - Math.pow(1 - k, 3);
                case HIT -> k * k * k * k;
            };
        }
    }

    private record Key(double at, GuyPose pose, Ease ease) {}

    private final List<Key> keys = new ArrayList<>();
    private GuyPose last;

    private GuyKeys(GuyPose from) {
        last = from;
    }

    public static GuyKeys from(GuyPose pose) {
        return new GuyKeys(pose.copy());
    }

    public GuyKeys at(double tick, Consumer<GuyPose> change) {
        return at(tick, Ease.SOFT, change);
    }

    public GuyKeys at(double tick, Ease ease, Consumer<GuyPose> change) {
        last = last.copy();
        change.accept(last);
        keys.add(new Key(tick, last, ease));
        return this;
    }

    /** He stays as he is until tick. */
    public GuyKeys holds(double tick) {
        return at(tick, Ease.SOFT, pose -> {});
    }

    /** His body at this tick; a copy, so what trembles can be added to it. */
    public GuyPose pose(double tick) {
        if (keys.isEmpty() || tick <= keys.getFirst().at) return keys.isEmpty() ? last.copy() : keys.getFirst().pose.copy();
        for (int i = 1; i < keys.size(); i++) {
            Key to = keys.get(i), from = keys.get(i - 1);
            if (tick < to.at) return GuyPose.mix(from.pose, to.pose, to.ease.of((tick - from.at) / (to.at - from.at)));
        }
        return keys.getLast().pose.copy();
    }
}
