package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * A gesture's arms as a score: two short lists of keys on the same ticks, one for the body others see and one for the hands
 * in your own view. Heavyweight's and Mirage's gestures are written this way ({@link HeavyweightPoses}, {@link MiragePoses}).
 */
final class ArmScores {
    private ArmScores() {}

    /** Both arms at one moment: raised (negative, ahead and up), turned in across the body, held off the side. */
    record Arms(float mx, float my, float mz, float ox, float oy, float oz) {
        Arms to(Arms b, float k) { return new Arms(Mth.lerp(k, mx, b.mx), Mth.lerp(k, my, b.my), Mth.lerp(k, mz, b.mz), Mth.lerp(k, ox, b.ox), Mth.lerp(k, oy, b.oy), Mth.lerp(k, oz, b.oz)); }
    }
    record Hands(FirstHand main, FirstHand off) {
        Hands to(Hands b, float k) { return new Hands(main.to(b.main, k), off.to(b.off, k)); }
    }
    /** Where it is at {@code age}, and how it got there; with no ease it was there already. */
    record Key<T>(float age, T shape, Ease ease) { Key { if (ease == null) ease = Ease.SMOOTH; } }
    /** One gesture: how much of it follows the look, and the two scores. */
    static final class Score {
        final float look;
        final List<Key<Arms>> arms = new ArrayList<>();
        final List<Key<Hands>> hands = new ArrayList<>();
        Score(double look) { this.look = (float) look; }
        Score arms(double age, Arms at, Ease ease) { arms.add(new Key<>((float) age, at, ease)); return this; }
        Score hands(double age, FirstHand main, FirstHand off, Ease ease) { hands.add(new Key<>((float) age, new Hands(main, off), ease)); return this; }
        Arms arms(float age) {
            Key<Arms> was = arms.get(0);
            for (Key<Arms> k : arms) { if (k.age > age) return was == k ? k.shape : was.shape.to(k.shape, Beats.move(age, was.age, k.age, k.ease)); was = k; }
            return was.shape;
        }
        Hands hands(float age) {
            Key<Hands> was = hands.get(0);
            for (Key<Hands> k : hands) { if (k.age > age) return was == k ? k.shape : was.shape.to(k.shape, Beats.move(age, was.age, k.age, k.ease)); was = k; }
            return was.shape;
        }
    }
    static Arms both(double x, double in, double out) { return new Arms((float) x, (float) in, (float) out, (float) x, (float) in, (float) out); }
    static Arms arms(double mx, double my, double mz, double ox, double oy, double oz) { return new Arms((float) mx, (float) my, (float) mz, (float) ox, (float) oy, (float) oz); }

    /** Puts both arms where they are now: what follows the look is only an arm that is out in front. {@code work}: a tremor or a breath, against each other. */
    static void pose(Score s, Arms a, float aimX, float aimY, ModelPart main, ModelPart off, float in, float work) {
        float up = s.look * (aimX + Mth.HALF_PI), turn = s.look * aimY, mk = front(a.mx), ok = front(a.ox);
        main.setRotation(a.mx + up * mk + work, turn * mk + in * a.my, -in * a.mz);
        off.setRotation(a.ox + up * ok - work, turn * ok - in * a.oy, in * a.oz);
    }
    private static float front(float x) { return Mth.clamp(-x / 1.2F, 0, 1); }
}
