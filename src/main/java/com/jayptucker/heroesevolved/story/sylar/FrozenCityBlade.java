package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.combat.duel.Duel.Cut;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityMoves.Move;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityMoves.Want;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.HangingCuts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * Sylar with Hiro's sword (the user, December 21, 2026: "make it feel like a Souls-like boss"): strings of cuts he can't be
 * stopped in the middle of, each cut read on the road and in his body before it lands, and a breath after the last one when
 * he is open. How a string plays is the shared duel's ({@link Duel}); these are his sword's strings and how they are drawn.
 * His body for each cut is {@code story/actor/SwordMotion}; the marks and cuts are {@code SylarArt}'s.
 */
public final class FrozenCityBlade {
    private FrozenCityBlade() {}

    /** Added to a lane's seed (its windup) for a cut that waits in stopped time: drawn violet, and nothing breaks it off. */
    public static final int SECOND = 1000;
    /** A cut left standing in stopped time: a lane that lands by itself. */
    static final class Waiting {
        final Vec3 a, b;
        /** Its line in the air, steel, as the sword leaves them for whoever it belongs to ({@code time/HangingCuts}). */
        final int cut;
        int left;
        Waiting(Vec3 a, Vec3 b, int left, int cut) { this.a = a; this.b = b; this.left = left; this.cut = cut; }
    }

    // ------------------------------------------------------------------
    // The strings
    // ------------------------------------------------------------------

    private static final double WIDE = Math.toRadians(62);

    private static Cut right(int at, int windup, float damage) { return new Cut(Swing.RIGHT, Shape.WEDGE, at, windup, damage, 4.3, WIDE, 2.8, false); }
    private static Cut left(int at, int windup, float damage) { return new Cut(Swing.LEFT, Shape.WEDGE, at, windup, damage, 4.3, WIDE, 2.2, false); }
    private static Cut overhead(int at, int windup) { return new Cut(Swing.OVERHEAD, Shape.LANE, at, windup, 13, 5.5, 1.1, 1.6, true); }
    private static Cut lunge(int at, int windup) { return new Cut(Swing.LUNGE, Shape.DASH, at, windup, 11, 9, 1.0, 9, false); }
    private static Cut leap(int at, int windup) { return new Cut(Swing.LEAP, Shape.SLAM, at, windup, 14, 3.2, 0, 15, true); }
    private static Cut round(int at, int windup, double reach) { return new Cut(Swing.SPIN, Shape.ROUND, at, windup, 9, reach, Math.PI, 0, false); }

    /** Three Movements: one, two, and a third he makes you wait for. Cornered, a fourth all the way round. */
    static List<Cut> movement(int phase) {
        List<Cut> out = new ArrayList<>(List.of(right(0, 14, 8), left(16, 10, 8), overhead(28, 22)));
        if (phase == 3) out.add(round(53, 13, 4.4));
        return out;
    }

    /** Quick Hands: left, right, left, close together; from the second place on the last one becomes a run through you. */
    static List<Cut> cadence(int phase) {
        List<Cut> out = new ArrayList<>(List.of(left(0, 13, 7), right(14, 9, 7), left(24, 9, 7)));
        if (phase >= 2) out.add(lunge(35, 16));
        return out;
    }

    /** The Drawn Cut: he folds over the sword, and is past you. Cornered, he turns and comes back through. */
    static List<Cut> drawn(int phase) {
        return phase == 3 ? List.of(lunge(0, 17), lunge(21, 15)) : List.of(lunge(0, phase == 1 ? 19 : 17));
    }

    /** From Above: a leap that comes down where you stood. Cornered, a cut all round as he lands. */
    static List<Cut> above(int phase) {
        return phase == 3 ? List.of(leap(0, 27), round(30, 12, 4.4)) : List.of(leap(0, 28));
    }

    /** Full Circle: everyone round him at once; from the second place on, twice, the second wider. */
    static List<Cut> circle(int phase) {
        return phase == 1 ? List.of(round(0, 14, 4.2)) : List.of(round(0, 14, 4.2), round(17, 13, 5.4));
    }

    interface Strings { List<Cut> of(int phase); }

    /** How long he is open after a string, by phase. */
    private static int breath(Fight f, Strings strings) {
        int base = strings.of(f.phase).getLast().heavy() ? RECOVER_HEAVY : RECOVER;
        return base - 4 * (f.phase - 1);
    }

    private static Move string(String id, int cooldown, Want want, Strings strings) {
        return new Move(id, Pose.NONE, strings.of(1).getLast().lands(), cooldown, false, false, want,
                (f, t) -> {
                    f.cuts = strings.of(f.phase);
                    f.castWindup = f.cuts.getLast().lands();
                    f.facing = SylarEntity.flat(t.position().subtract(f.sylar.position()));
                    f.begin(f.cuts.getFirst(), true);
                    return true;
                },
                FrozenCityBlade::pulse,
                f -> {
                    f.cut = null;
                    f.cuts = List.of();
                    f.spells = 0;
                    f.recover = f.recovering = breath(f, strings);
                    // From the second place on he sometimes cuts his breath short, and something else is already coming.
                    if (f.phase >= 2 && f.level.random.nextInt(10) < (f.phase == 2 ? 2 : 4)) { f.recover = f.recovering = CHAINED; f.chained = true; }
                    f.holdSwing = f.ticks + 6;
                },
                Duel::clearCuts);
    }

    private static int near(Fight f, double reach) {
        int n = 0;
        for (ServerPlayer p : f.fighters()) if (p.distanceTo(f.sylar) <= reach) n++;
        return n;
    }

    static final Move MOVEMENT = string("movement", 70, (f, t, d) -> d <= 6 ? 9 : 0, FrozenCityBlade::movement);
    static final Move CADENCE = string("cadence", 80, (f, t, d) -> d <= 5.5 ? 8 : 0, FrozenCityBlade::cadence);
    static final Move DRAWN = string("drawn", 90, (f, t, d) -> d > 3.5 && d <= 9 && level(f, t) ? t == f.greedy ? 30 : 9 : 0, FrozenCityBlade::drawn);
    static final Move ABOVE = string("above", 130, (f, t, d) -> d > 5 && d <= LEAP_FAR ? t == f.greedy || FrozenCityFight.lifting(f, t) ? 24 : 6 : 0, FrozenCityBlade::above);
    static final Move CIRCLE = string("circle", 110, (f, t, d) -> d > 4.5 ? 0 : near(f, 4.5) >= 2 ? 10 : 2, FrozenCityBlade::circle);

    /** He is on the same ground as {@code t}, near enough: a run down the road means nothing to someone on a roof. */
    private static boolean level(Fight f, ServerPlayer t) { return Math.abs(t.getY() - f.sylar.getY()) < 2; }

    /**
     * Stolen Second (from the second place on): he stops one second, cuts three times inside it, and leaves the cuts standing
     * where someone is going to be. He is free again long before they land, one after another. He has always been able to
     * stop time; it is all he ever learned to do with it.
     */
    static final Move SECOND_CUT = new Move("second", Pose.NONE, 17, 240, false, false,
            (f, t, d) -> f.phase >= 2 && d <= MID ? 6 : 0,
            (f, t) -> {
                f.sylar.swing(Swing.SECOND, 17);
                Vec3 to = SylarEntity.flat(t.position().subtract(f.sylar.position()));
                double base = Math.atan2(to.z, to.x) + (f.level.random.nextBoolean() ? 0.35 : -0.35);
                for (int i = 0; i < 3; i++) hang(f, t, base + i * Math.PI / 3, SECOND_LANDS + i * SECOND_APART);
                int others = 0;
                for (ServerPlayer p : f.fighters()) if (p != t && others++ < 3) hang(f, p, base + Math.PI / 2, SECOND_LANDS + others * SECOND_APART);
                f.sound(f.sylar.position(), SoundEvents.BELL_RESONATE, 1.4F, 1.9F);
                f.sound(f.sylar.position(), SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.7F);
                if (!f.toldSecond) {
                    f.toldSecond = true;
                    for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.second");
                }
                return true;
            },
            f -> {
                f.turn(f.focus, 20);
                f.still();
                if (f.castAge == 7 || f.castAge == 9 || f.castAge == 11) f.sound(f.sylar.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.5F + f.castAge * 0.03F);
            },
            f -> { f.spells++; f.holdSwing = f.ticks + 8; },
            f -> {});

    /** One waiting lane through {@code p}, across the ground at {@code angle}. */
    private static void hang(Fight f, ServerPlayer p, double angle, int lands) {
        Vec3 mid = floor(f, p.position()), dir = new Vec3(Math.cos(angle), 0, Math.sin(angle)).scale(SECOND_LENGTH / 2);
        Vec3 a = mid.subtract(dir), b = mid.add(dir);
        // The edge itself, hanging over the lane it is going to land in: in low, out at the shoulder, bowed the way an arm brings it round.
        Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        for (int i = 0; i <= 12; i++) {
            double k = i / 12.0, bow = Math.sin(k * Math.PI) * SECOND_WIDTH * 0.8;
            Vec3 at = a.lerp(b, k).add(side.scale(bow - SECOND_WIDTH * 0.4)).add(0, 0.6 + 0.9 * k, 0);
            inner.add(at); tip.add(at.add(side.scale(0.1)).add(0, 0.38, 0));
        }
        f.waiting.add(new Waiting(a, b, lands, HangingCuts.left(f.level, f.sylar, inner, tip)));
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_THRUST_MARK, a, b, (float) SECOND_WIDTH, f.sylar, 0, SECOND + lands);
        Telegraphs.lane(f.level, a, b, SECOND_WIDTH, lands);
    }

    /** The cuts he left waiting land as the second runs out. */
    static void tickWaiting(Fight f) {
        for (Waiting w : List.copyOf(f.waiting)) {
            if (--w.left > 0) continue;
            f.waiting.remove(w);
            SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_THRUST, w.a, w.b, 1, null, 0, SECOND);
            HangingCuts.lands(f.level, w.a, f.sylar, w.cut);
            Vec3 mid = w.a.lerp(w.b, 0.5);
            for (LivingEntity foe : f.foes(mid, SECOND_LENGTH / 2 + 1))
                if (Math.abs(foe.getY() - mid.y) < 2.5 && Duel.off(foe.position(), w.a, w.b) <= SECOND_WIDTH + foe.getBbWidth() / 2)
                    f.land(foe, FrozenCityGeometry.SECOND_CUT, false, mid);
            f.sound(mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.3F);
            f.sound(mid, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.7F);
        }
    }

    /** Out of Reach: he hops back when he is crowded, and what comes next comes from there. */
    static final Move BACKSTEP = new Move("backstep", Pose.NONE, 9, 70, false, false,
            (f, t, d) -> d > 4 ? 0 : f.hitsQuick >= 3 ? 14 : 2,
            (f, t) -> {
                Vec3 away = SylarEntity.flat(f.sylar.position().subtract(t.position()));
                Vec3 to = f.safe(SpeedService.swept(f.sylar, away.scale(BACKSTEP_LENGTH)));
                if (to.distanceTo(f.sylar.position()) < 2) return false;
                f.cutFrom = f.sylar.position();
                f.cutTo = floor(f, to);
                f.facing = away.scale(-1);
                f.sylar.swing(Swing.BACKSTEP, 9);
                f.sound(f.cutFrom, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8F, 0.7F);
                f.sound(f.cutFrom, SoundEvents.WOOL_STEP, 1.4F, 0.7F);
                return true;
            },
            f -> {
                float k = Beats.move(f.castAge, 0, 8, Beats.Ease.SNAP);
                f.place(f.cutFrom.lerp(f.cutTo, k).add(0, Math.sin(k * Math.PI) * 0.7, 0));
                f.face(f.facing);
            },
            f -> { f.chained = true; f.holdSwing = f.ticks + 6; },
            f -> {});

    /** His sword's moves, in the order the docs list them. */
    static final List<Move> ALL = List.of(MOVEMENT, CADENCE, DRAWN, ABOVE, CIRCLE, SECOND_CUT, BACKSTEP);

    /** Whether {@code move} is one of these: it turns and moves him itself, and its body is a swing's. */
    static boolean owns(@Nullable Move move) { return move != null && ALL.contains(move); }

    /** Every tick of a string. */
    private static void pulse(Fight f) {
        // Thrown hard enough, even he lets go of a string: a power that moves him answers it.
        if (f.kickUntil >= f.ticks && Math.hypot(f.sylar.getDeltaMovement().x, f.sylar.getDeltaMovement().z) >= CRASH_SPEED) {
            FrozenCityMoves.cancel(f);
            f.rest = 14;
            return;
        }
        f.tickCuts();
    }

    // ------------------------------------------------------------------
    // One cut's drawing (FrozenCityFight.Fight hands these to the duel)
    // ------------------------------------------------------------------

    static void drawMark(Fight f, Cut cut) {
        switch (cut.shape()) {
            case LANE, DASH -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_THRUST_MARK, f.mark, f.laneEnd, (float) cut.width(), f.sylar, 0, cut.windup());
                Telegraphs.lane(f.level, f.mark, f.laneEnd, cut.width(), cut.windup());
            }
            case SLAM -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_SLAM_MARK, f.mark, f.mark.add(0, 1, 0), (float) cut.reach(), f.sylar, 0, cut.windup());
                Telegraphs.circle(f.level, f.mark, cut.reach(), cut.windup());
            }
            default -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_BLADE_MARK, f.mark, f.laneEnd, (float) cut.width(), f.sylar, 0, cut.windup());
                Telegraphs.circle(f.level, f.mark, cut.reach(), cut.windup());
            }
        }
        // Each kind of cut has a sound of its own as it starts: heavy ones low, quick ones high.
        float pitch = switch (cut.shape()) { case SLAM -> 0.6F; case LANE -> 0.8F; case DASH -> 1.2F; case ROUND -> 1.4F; default -> 1.7F; };
        f.sound(f.cutFrom, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F, pitch);
        if (cut.shape() == Shape.DASH) f.sound(f.cutFrom, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.2F, 1.4F);
    }

    static void drawCut(Fight f, Cut cut) {
        Vec3 at = f.mark;
        switch (cut.shape()) {
            case LANE -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_THRUST, at, f.laneEnd, 1, f.sylar, 0, 0);
                SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, at.add(f.facing.scale(2.6)), at.add(f.facing.scale(2.6)).add(0, 1, 0), 1.1F, null);
                CameraShakePayload.sendAround(f.level, at, 18, 0.4F, 7);
                f.sound(at, SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.6F);
                f.sound(at, SoundEvents.DEEPSLATE_BREAK, 1.4F, 0.6F);
            }
            case DASH -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_THRUST, at, f.laneEnd, 1, f.sylar, 0, 0);
                f.sound(f.cutTo, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.9F, 1.6F);
                f.sound(f.cutTo, SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F, 1.1F);
            }
            case SLAM -> {
                SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), (float) cut.reach(), null);
                CameraShakePayload.sendAround(f.level, at, 28, 0.6F, 10);
                f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.8F);
                f.sound(at, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.5F);
                f.sound(at, SoundEvents.ANVIL_LAND, 0.4F, 0.7F);
            }
            default -> {
                boolean fromLeft = cut.swing() != Swing.RIGHT;
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_BLADE, at, f.laneEnd, (float) cut.width(), f.sylar, 0, fromLeft ? 1 : 0);
                f.sound(at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, cut.shape() == Shape.ROUND ? 0.6F : 0.8F);
                f.sound(at, SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.4F);
            }
        }
    }

    static void drawLeap(Fight f) {
        SetPiecePayload.send(f.level, Piece.SYLAR_SHOVE, f.cutFrom, f.cutFrom.add(0, 3, 0), 1, f.sylar);
        f.sound(f.cutFrom, SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 1.2F);
    }

    static Vec3 floor(Fight f, Vec3 at) { return new Vec3(at.x, FrozenCityGeometry.stand(f.level, at.x, at.y + 0.5, at.z), at.z); }
}
