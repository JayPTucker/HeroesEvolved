package com.jayptucker.heroesevolved.keeper;

import net.minecraft.nbt.CompoundTag;

import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/**
 * What the lamp was last told to do, so that a screen and the server have it in the same place at the same moment without a word more
 * between them: which way it looks and how fast it goes round from then on, how wide its light is, and how much of it there is.
 *
 * @param angle which way it is to look, at {@code since}, and {@code turned} how far off that it still was (it eases over)
 * @param speed how far round it goes in a tick
 * @param half  half of how wide its light is to be, and {@code was} what it was
 * @param power how much light there is to be, 0 to 1, and {@code had} what there was
 * @param eases how long it takes over each of those
 */
public record KeeperLamp(double angle, double turned, double speed, double half, double was, double power, double had, int eases, long since) {
    public static final KeeperLamp DARK = new KeeperLamp(0, 0, 0, HALF, HALF, 0, 0, EASES, 0);

    private double k(double now) { return smooth(0, eases, now - since); }
    public double angle(double now) { return angle + turned * (1 - k(now)) + speed * Math.max(0, now - since); }
    public double half(double now) { return was + (half - was) * k(now); }
    public double power(double now) { return had + (power - had) * k(now); }

    /** Told something new at {@code now}: it goes there from wherever it is. */
    public KeeperLamp to(long now, double angle, double speed, double half, double power, int eases) {
        return new KeeperLamp(angle, wrap(angle(now) - angle), speed, half, half(now), power, power(now), eases, now);
    }
    /** It goes on as it is, a tick later: time stood still round it. */
    public KeeperLamp later() { return new KeeperLamp(angle, turned, speed, half, was, power, had, eases, since + 1); }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("angle", angle); t.putDouble("turned", turned); t.putDouble("speed", speed); t.putDouble("half", half); t.putDouble("was", was);
        t.putDouble("power", power); t.putDouble("had", had); t.putInt("eases", eases); t.putLong("since", since);
        return t;
    }
    static KeeperLamp load(CompoundTag t) {
        return t.isEmpty() ? DARK : new KeeperLamp(t.getDouble("angle"), t.getDouble("turned"), t.getDouble("speed"), t.getDouble("half"), t.getDouble("was"), t.getDouble("power"), t.getDouble("had"),
                Math.max(1, t.getInt("eases")), t.getLong("since"));
    }
}
