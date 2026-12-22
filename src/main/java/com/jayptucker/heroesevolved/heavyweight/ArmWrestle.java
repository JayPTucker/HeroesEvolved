package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** The hidden technique for two: whoever presses Take Hold faster puts the other on the ground, and nobody is hurt. */
final class ArmWrestle extends Casts.Cast {
    private static final int LASTS = 100, WINS = 12;
    private final ServerPlayer other;
    /** How far it has gone the first one's way. */
    private int lean;
    private ArmWrestle(ServerPlayer p, ServerPlayer other) { super(p, NewPowers.HEAVYWEIGHT); this.other = other; }

    static void start(ServerPlayer a, ServerPlayer b) {
        if (of(a) != null || of(b) != null) return;
        Casts.start(new ArmWrestle(a, b));
        for (ServerPlayer who : new ServerPlayer[]{a, b}) {
            Techniques.find(who, NewPowers.HEAVYWEIGHT, "arm_wrestle");
            say(who, "heavyweight.heroesevolved.wrestle");
        }
    }
    private static ArmWrestle of(ServerPlayer p) {
        for (ArmWrestle w : Casts.all(ArmWrestle.class)) if (w.p == p || w.other == p) return w;
        return null;
    }
    /** A press of Take Hold during one; false when there is none. */
    static boolean pull(ServerPlayer p) {
        ArmWrestle w = of(p);
        if (w == null) return false;
        w.lean += w.p == p ? 1 : -1;
        sound(p, w.middle(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .6F + Math.abs(w.lean) * .04F);
        return true;
    }
    private Vec3 middle() { return p.position().add(other.position()).scale(.5).add(0, 1.1, 0); }

    @Override protected boolean tick() {
        if (!other.isAlive() || other.level() != level || other.distanceTo(p) > 6) return false;
        if (age % 16 == 1) for (ServerPlayer who : new ServerPlayer[]{p, other}) pose(who, ArmPose.HEAVY_PUSH, 18);
        // Hand to hand, leaning whichever way it is going.
        Vec3 way = other.position().subtract(p.position()).multiply(1, 0, 1);
        double gap = way.length();
        Vec3 dir = gap < .1 ? StyleHits.level(p) : way.scale(1 / gap);
        double close = (gap - 1.5) * .25;
        StyleMotion.push(p, dir.scale(close + lean * .006).add(0, -.08, 0));
        StyleMotion.push(other, dir.scale(-close + lean * .006).add(0, -.08, 0));
        if (age % 10 == 0) shake(p, middle(), 4, .2F, 5);
        if (Math.abs(lean) < WINS && age < LASTS) return true;
        if (lean == 0) return false;
        ServerPlayer won = lean > 0 ? p : other, lost = lean > 0 ? other : p;
        pose(won, ArmPose.HEAVY_OVER, 18);
        pose(lost, ArmPose.HEAVY_TUCK, 20);
        StyleMotion.push(lost, new Vec3(0, .28, 0)); StyleMotion.cushion(lost, 40);
        show(p, Piece.HEAVY_DENT, lost.position(), lost.position(), 1.8, null, 2);
        thud(p, lost.position(), 2);
        say(won, "heavyweight.heroesevolved.wrestle_won"); say(lost, "heavyweight.heroesevolved.wrestle_lost");
        return false;
    }
}
