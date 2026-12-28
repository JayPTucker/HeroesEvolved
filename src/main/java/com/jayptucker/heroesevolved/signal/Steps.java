package com.jayptucker.heroesevolved.signal;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * Somebody's own steps: where they went in the red, an image of them every two blocks, and how those come home when it clears. The server
 * that says whom one has hit and the screen that draws it both ask {@link #at}.
 *
 * @param owner whose they are, by entity id
 * @param till  where they stopped, as the arm began to drop; or, for steps that go for him instead, where he was
 * @param home  the tick they set off, or -1 while they hang
 * @param his   whether they go for him: whoever leaves them has light that was always late
 * @param used  a bit for each that has hit somebody
 */
public record Steps(int owner, List<Step> steps, Vec3 till, long home, boolean his, int used) {
    /** One image: where their feet were, which way they looked, and how far along the stride was. */
    public record Step(Vec3 at, float yaw, float stride) {}
    /** Steps that go for him go straight, and faster. */
    public static final double FOR_HIM = 1.7;

    public boolean used(int i) { return (used >> i & 1) != 0; }
    /** Where image {@code i} is, {@code age} ticks after they set off; null once it has got there. */
    public @Nullable Vec3 at(int i, double age) {
        double left = Math.max(0, age) * HOME * (his ? FOR_HIM : 1);
        Vec3 at = steps.get(i).at;
        for (int n = his ? steps.size() : i + 1; n <= steps.size(); n++) {
            Vec3 to = n < steps.size() ? steps.get(n).at : till;
            double d = at.distanceTo(to);
            if (left <= d) return d < 1e-4 ? to : at.lerp(to, left / d);
            left -= d;
            at = to;
        }
        return left <= HOME ? till : null;
    }
    /** Which way it is going then. */
    public Vec3 way(int i, double age) {
        Vec3 a = at(i, age), b = at(i, age + .5);
        if (a == null) a = till;
        if (b == null || b.distanceToSqr(a) < 1e-6) { b = a; a = at(i, Math.max(0, age - .5)); if (a == null) a = steps.get(i).at; }
        Vec3 way = b.subtract(a);
        return way.lengthSqr() < 1e-8 ? till.subtract(steps.get(i).at).normalize() : way.normalize();
    }
    /** How long the last of them takes. */
    public double lasts() {
        double d = 0;
        if (his) { for (Step s : steps) d = Math.max(d, s.at.distanceTo(till)); return d / (HOME * FOR_HIM) + 1; }
        for (int i = 0; i < steps.size(); i++) d += steps.get(i).at.distanceTo(i + 1 < steps.size() ? steps.get(i + 1).at : till);
        return d / HOME + 1;
    }

    void write(FriendlyByteBuf buf) {
        buf.writeVarInt(owner); buf.writeVec3(till); buf.writeVarLong(home + 1); buf.writeBoolean(his); buf.writeVarInt(used);
        buf.writeCollection(steps, (b, s) -> { b.writeVec3(s.at); b.writeFloat(s.yaw); b.writeFloat(s.stride); });
    }
    static Steps read(FriendlyByteBuf buf) {
        int owner = buf.readVarInt();
        Vec3 till = buf.readVec3();
        long home = buf.readVarLong() - 1;
        boolean his = buf.readBoolean();
        int used = buf.readVarInt();
        return new Steps(owner, buf.readList(b -> new Step(b.readVec3(), b.readFloat(), b.readFloat())), till, home, his, used);
    }
}
