package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Hands;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Resonant Note: what's to be done with one that's already hanging there. Turned round, its rings close in and pull; held, it's turned
 * up, and gone in three seconds; in the air it's hung up high; on the run it comes too; crouching it's a chord, for friends; after a
 * dodge it goes down where they stand.
 */
final class Turns {
    private Turns() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                Note n = aimed(p);
                if (n == null) { put(p, spot(p, SonicGeometry.PUT)); return true; }
                pose(p, ArmPose.SONIC_TURN, 14);
                Casts.start(new Turning(p, n));
            }
            case AIR -> {
                Note n = Notes.put(new Note(p, Kind.BELL, p.position().add(0, .8, 0), SonicGeometry.SUNG));
                pose(p, ArmPose.SONIC_HANG, 14);
                sent(p, n);
                sound(p, n.at, SoundEvents.BELL_BLOCK, 1, .8F);
            }
            case SPRINT -> {
                Note n = Notes.left(p).stream().filter(q -> q.on == null && q.at.distanceToSqr(p.position()) < 64).min(Comparator.comparingDouble(q -> q.at.distanceToSqr(p.position()))).orElse(null);
                if (n != null) Notes.end(n, false);
                n = new Note(p, Kind.CARRIED, p.position(), SonicGeometry.CARRIED).on(p);
                Notes.put(n);
                pose(p, ArmPose.SONIC_SHOULDER, 12);
                sent(p, n);
                sound(p, n.at, SoundEvents.NOTE_BLOCK_CHIME.value(), 1, 1.3F);
            }
            case SNEAK -> {
                Note n = Notes.put(new Note(p, Kind.CHORD, spot(p, SonicGeometry.PUT), SonicGeometry.SUNG));
                pose(p, ArmPose.SONIC_CHORD, 18);
                sent(p, n);
                for (float k : new float[] {.84F, 1.06F, 1.26F}) sound(p, n.at, SoundEvents.NOTE_BLOCK_HARP.value(), .8F, k);
            }
            case DODGE -> {
                LivingEntity t = attacker(p, 8);
                if (t == null) return false;
                Note n = put(p, t.position().add(0, .3, 0));
                hold(t, SonicGeometry.HOLDS);
                pose(p, ArmPose.SONIC_STAMP, 14);
                SonicGeometry.show(p.serverLevel(), Piece.NOTE_HOLDS, n.base, n.base, t.getBbWidth() + .6, t);
                SonicService.graze(p, t, 2);
            }
        }
        return true;
    }
    private static Note put(ServerPlayer p, Vec3 at) {
        Note n = Notes.sing(p, at);
        pose(p, ArmPose.SONIC_PLUCK, 12);
        sent(p, n);
        sound(p, at, SoundEvents.NOTE_BLOCK_BELL.value(), 1, .7F);
        return n;
    }
    private static void sent(ServerPlayer p, Note n) { SonicGeometry.show(p.serverLevel(), Piece.NOTE_SENT, SonicGeometry.mouth(p, 1), n.at, 1, p); }

    /** The one of theirs they're looking at, more or less; or the nearest, if there's only one it could be. */
    static Note aimed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Note best = null;
        double most = .55;
        for (Note n : Notes.left(p)) {
            if (n.kind == Kind.CARRIED || n.at.distanceToSqr(eye) > SonicGeometry.TURN * SonicGeometry.TURN) continue;
            Vec3 to = n.at.subtract(eye);
            double on = to.length() < 2 ? .9 : to.normalize().dot(look);
            if (on > most) { most = on; best = n; }
        }
        return best;
    }

    /** The hand's round it. Let go, and it's turned; keep hold, and it's turned up. */
    private static final class Turning extends Hands {
        final Note n;
        Turning(ServerPlayer p, Note n) { super(p); this.n = n; }
        @Override protected boolean tick() {
            if (n.gone || !n.sounding()) return false;
            if (!held(Move.NOTE)) { round(p, n); return false; }
            if (age < Press.HOLD) return true;
            up(p, n);
            return false;
        }
    }
    /** Its rings run the other way. */
    static void round(ServerPlayer p, Note n) {
        boolean in = n.way == SonicGeometry.IN;
        double left = Math.max(80, n.stops - n.phase);
        Notes.turn(n, in ? SonicGeometry.OUT : SonicGeometry.IN, Math.max(SonicGeometry.REACH, n.reach), SonicGeometry.PERIOD, left);
        SonicGeometry.show(n.level, Piece.NOTE_TURNS, n.at, n.at.add(0, in ? 1 : -1, 0), 1, null);
        sound(p, n.at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.1F, in ? 1.3F : .7F);
    }
    /** Three rings a second, for three seconds, and then it's gone. */
    static void up(ServerPlayer p, Note n) {
        pose(p, ArmPose.SONIC_TURN_UP, 16);
        n.again = n.kept = true;
        n.loud = Math.max(n.loud, 1.5F);
        Notes.turn(n, n.way == SonicGeometry.IN ? SonicGeometry.IN : SonicGeometry.OUT, SonicGeometry.REACH, SonicGeometry.LOUD_PERIOD, SonicGeometry.LOUD_TICKS);
        SonicGeometry.show(n.level, Piece.NOTE_TURNS, n.at, n.at.add(0, 1, 0), 2, null);
        sound(p, n.at, SoundEvents.BELL_RESONATE, 1.3F, 1.3F);
    }
}
