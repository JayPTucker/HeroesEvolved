package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel.Cut;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.endgame.Inheritance.Burn;
import com.jayptucker.heroesevolved.endgame.Inheritance.Furrow;
import com.jayptucker.heroesevolved.endgame.Inheritance.Pile;
import com.jayptucker.heroesevolved.endgame.Inheritance.Stone;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.combat.duel.Duel.flat;
import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;

/**
 * What Sylar does with the Dragon in him ({@link Inheritance}). His strings are his claws' and wings' (the shared duel makes
 * each blow); the rest are the Dragon's own (the furrows, the breath, the dive, the cocoon), what he always had (his hand, a
 * second of his own), and what the island gives him (the towers' tops). Everything is marked where it will land, fixed as its
 * windup starts, and has one answer anyone can give and others a power can.
 */
final class InheritanceMoves {
    private InheritanceMoves() {}

    interface Want { int of(Inheritance f, ServerPlayer target, double distance); }
    interface Start { boolean run(Inheritance f, ServerPlayer target); }
    interface Act { void run(Inheritance f); }

    /**
     * One move: its id (tests, the console, the docs), the phase it comes from, its windup and cooldown, whether a charged blow
     * breaks it off, whether it is one of his strings and whether it is a gift he took (an Ability Dampener switches those off),
     * when he wants it, and what it does as it starts, each tick of its windup and as it lands.
     */
    record Move(String id, int from, int windup, int cooldown, boolean breakable, boolean string, boolean gift, Want want, Start start, Act pulse, Act land) {}

    private static final Act NOTHING = f -> {};

    // ------------------------------------------------------------------
    // The claws, the tail and the wings: his strings
    // ------------------------------------------------------------------

    interface Strings { List<Cut> of(int phase); }

    private static Move string(String id, int from, int cooldown, Want want, Strings strings) {
        return new Move(id, from, length(strings.of(from)), cooldown, false, true, false, want,
                (f, t) -> {
                    f.newString();
                    f.cuts = strings.of(f.e.phase);
                    f.castWindup = length(f.cuts);
                    f.facing = flat(t.position().subtract(f.body.position()));
                    f.begin(f.cuts.getFirst(), true);
                    return true;
                },
                Inheritance::tickCuts,
                f -> {
                    boolean heavy = f.cuts.getLast().heavy();
                    f.clearCuts();
                    f.spells = 0;
                    f.recover = f.recovering = Crowd.breath((heavy ? RECOVER_HEAVY : RECOVER) - 3 * (f.e.phase - 1), f.fighters().size());
                    // From the second phase on he sometimes cuts his breath short, and something else is already coming.
                    if (f.e.phase >= 2 && f.level.random.nextInt(10) < f.e.phase - 1) { f.recover = f.recovering = CUT_SHORT; f.chained = true; }
                    f.holdSwing = f.ticks + 5;
                    // The Dragon behind him does it too.
                    ServerPlayer t = f.focus != null && f.fighters().contains(f.focus) ? f.focus : f.nearest();
                    if (f.e.phase == 3 && t != null && f.ghost == null) {
                        // At somebody else, if there is anybody: it and he are two to be watched.
                        ServerPlayer other = f.another(t, GHOST_REACH);
                        f.went(other);
                        again(f, id, other == null ? t : other);
                    }
                });
    }

    /** What the Dragon makes of the string he just finished, at {@code t}. */
    private static void again(Inheritance f, String id, ServerPlayer t) {
        Vec3 me = f.body.position(), way = flat(t.position().subtract(me));
        switch (id) {
            case "tail", "scissors" -> f.ghost(Ghost.TAIL, me, way);
            case "flay" -> f.ghost(Ghost.JAWS, me.subtract(way.scale(4)), way);
            default -> f.ghost(Ghost.CLAW, t.position(), way);
        }
    }

    private static int near(Inheritance f, double reach) {
        int n = 0;
        for (ServerPlayer p : f.fighters()) if (p.distanceTo(f.body) <= reach) n++;
        return n;
    }

    /** On the same ground as he is, near enough: a run through the air means nothing to him. */
    private static boolean level(Inheritance f, ServerPlayer t) { return Math.abs(t.getY() - f.body.getY()) < 2.6; }

    static final Move TALONS = string("talons", 1, 60, (f, t, d) -> d <= 7 && level(f, t) ? 9 : 0, InheritanceGeometry::talons);
    static final Move FLAY = string("flay", 1, 90, (f, t, d) -> d <= 6.5 && level(f, t) ? 8 : 0, InheritanceGeometry::flay);
    static final Move POUNCE = string("pounce", 1, 120, (f, t, d) -> d > 5 && d <= 18 && t.getY() - f.body.getY() < 7 ? t == f.greedy ? 26 : 7 : 0, InheritanceGeometry::pounces);
    static final Move TAIL = string("tail", 1, 130, (f, t, d) -> d > 5.5 || !level(f, t) ? 0 : near(f, 5) >= 2 ? 12 : 4, InheritanceGeometry::tails);
    static final Move SCISSORS = string("scissors", 2, 120, (f, t, d) -> d <= 10 && level(f, t) ? near(f, 9) >= 2 ? 11 : 8 : 0, InheritanceGeometry::scissors);

    // ------------------------------------------------------------------
    // Rend
    // ------------------------------------------------------------------

    /** Rend: both claws into the ground, and three furrows run out from them, one at you and one either side. Stand between. */
    static final Move REND_MOVE = new Move("rend", 1, REND, 170, true, false, false, (f, t, d) -> d > 4.5 && d <= 18 && level(f, t) ? 6 : 0,
            (f, t) -> {
                f.facing = flat(t.position().subtract(f.body.position()));
                f.mark = f.floor(f.body.position());
                f.swing(Swing.REND, REND);
                for (int i = 0; i < 3; i++) {
                    Vec3 to = furrow(f.mark, f.facing, i);
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, f.mark, to, (float) REND_HALF, f.sylar, 0, Inheritance.seed(Shape.LANE, REND, 0, false));
                    Telegraphs.lane(f.level, f.mark, to, REND_HALF, REND + (int) (REND_LENGTH / REND_SPEED));
                }
                f.sound(f.mark, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, 0.4F);
                f.sound(f.mark, SoundEvents.RAVAGER_AMBIENT, 1, 0.7F);
                return true;
            },
            f -> { f.still(); f.face(f.facing); },
            f -> {
                var hit = new HashSet<UUID>();
                for (int i = 0; i < 3; i++) {
                    Vec3 to = furrow(f.mark, f.facing, i);
                    f.furrows.add(new Furrow(f.mark, to, hit));
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_FURROW, f.mark, to, (float) REND_HALF, null, 0, i);
                }
                CameraShakePayload.sendAround(f.level, f.mark, 34, 0.5F, 14);
                f.sound(f.mark, SoundEvents.GENERIC_EXPLODE.value(), 1, 0.6F);
                f.sound(f.mark, SoundEvents.RAVAGER_ROAR, 1.2F, 0.8F);
                f.recover = f.recovering = RECOVER;
            });

    private static void tickFurrows(Inheritance f) {
        for (Furrow w : List.copyOf(f.furrows)) {
            double before = w.age * REND_SPEED, now = ++w.age * REND_SPEED, all = w.from.distanceTo(w.to);
            Vec3 way = w.to.subtract(w.from).normalize();
            Vec3 a = w.from.add(way.scale(Math.min(all, Math.max(0, before - 0.4)))), b = w.from.add(way.scale(Math.min(all, now + 0.4)));
            for (LivingEntity foe : f.inLane(a, b, REND_HALF, 1.6)) {
                if (!w.hit.add(foe.getUUID())) continue;
                if (f.land(foe, REND_DAMAGE, false, w.from)) Inheritance.throwOff(foe, way.scale(0.35).add(0, 0.62, 0));
            }
            if (w.age % 3 == 0) f.sound(b, SoundEvents.DEEPSLATE_BREAK, 1.2F, 0.6F);
            if (now >= all) f.furrows.remove(w);
        }
    }

    // ------------------------------------------------------------------
    // By the throat
    // ------------------------------------------------------------------

    /**
     * By the Throat: a claw held open, and a rush down a lane. Whoever it closes on hangs from it until a friend hurts him
     * enough, or until they use any power of their own; or he throws them.
     */
    static final Move THROAT = new Move("throat", 1, GRAB, 380, false, false, false, (f, t, d) -> d > 2.5 && d <= GRAB_REACH + 1 && level(f, t) && f.ticks > 200 ? 4 : 0,
            (f, t) -> {
                f.facing = flat(t.position().subtract(f.body.position()));
                f.cutFrom = f.body.position();
                f.cutTo = f.safe(f.stride(f.facing.scale(GRAB_REACH)));
                f.mark = f.floor(f.cutFrom);
                f.laneEnd = f.mark.add(f.facing.scale(Math.hypot(f.cutTo.x - f.cutFrom.x, f.cutTo.z - f.cutFrom.z) + 1));
                f.swing(Swing.GRAB, GRAB);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, f.mark, f.laneEnd, (float) GRAB_HALF, f.sylar, 0, Inheritance.seed(Shape.DASH, GRAB, 0, false));
                Telegraphs.lane(f.level, f.mark, f.laneEnd, GRAB_HALF, GRAB);
                f.sound(f.mark, SoundEvents.RAVAGER_AMBIENT, 1.2F, 0.5F);
                return true;
            },
            f -> {
                f.face(f.facing);
                float k = Beats.move(f.castAge, GRAB - 5, GRAB, Beats.Ease.DRIVE);
                if (k <= 0) { f.still(); return; }
                Vec3 at = f.cutFrom.lerp(f.cutTo, k);
                f.place(new Vec3(at.x, Math.max(at.y, f.stand(at.x, at.y + 0.6, at.z) - 0.01), at.z));
            },
            f -> {
                ServerPlayer got = null;
                for (LivingEntity foe : f.inLane(f.mark, f.laneEnd, GRAB_HALF, 2)) if (foe instanceof ServerPlayer p && (got == null || p.distanceToSqr(f.mark) < got.distanceToSqr(f.mark))) got = p;
                BossLocks.Key slip = got == null ? null : BossLocks.key(got, BossLocks.Lock.UNBLOCKABLE);
                if (slip != null && BossLocks.usedWithin(got, GRAB - 4)) {
                    // It closes on nothing: a wall, a dodge, a second that wasn't there. A strong one jars him as well.
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, got.getEyePosition(), f.body.getEyePosition(), 1.2F, got, 0, 5);
                    f.sound(got.position(), SoundEvents.SHIELD_BLOCK, 1.2F, 0.8F);
                    f.recover = f.recovering = RECOVER_HEAVY;
                    f.holdSwing = f.ticks + 6;
                    if (slip.strong()) f.wear(com.jayptucker.heroesevolved.combat.duel.Duel.GUARD_WEARS);
                    return;
                }
                if (got == null || !f.land(got, SQUEEZE, false, f.body.position()) || !got.isAlive()) { f.recover = f.recovering = RECOVER_HEAVY; f.holdSwing = f.ticks + 6; return; }
                f.held = got;
                f.heldAge = 0;
                f.heldHurt = 0;
                got.stopUsingItem();
                got.stopRiding();
                f.swing(Swing.HOLD, 6);
                SetPiecePayload.send(f.level, Piece.INHERIT_HELD, f.body.position(), got.position(), 1, got);
                f.sound(got.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.5F);
                f.sound(got.position(), SoundEvents.RAVAGER_ROAR, 0.9F, 1.3F);
                if (f.tell("warn.throat")) for (ServerPlayer p : f.party())
                    SylarVoice.warn(p, p == got ? "endgame.heroesevolved.sylar.warn.throat_you" : "endgame.heroesevolved.sylar.warn.throat");
            });

    static void tickHeld(Inheritance f) {
        ServerPlayer p = f.held;
        f.stay();
        if (p == null || !p.isAlive() || p.level() != f.level || !f.fighters().contains(p)) { f.held = null; f.rest = 14; return; }
        f.heldAge++;
        f.face(f.facing);
        Vec3 at = f.body.position().add(f.facing.scale(HELD_OUT)).add(0, HELD_UP * Beats.settled(f.heldAge, 0), 0);
        Inheritance.put(p, at);
        // Any power at all gets them out of his hand.
        if (f.heldAge > 5 && BossLocks.gifted(p) && BossLocks.usedWithin(p, f.heldAge - 2)) { letGo(f, true); return; }
        if (f.heldAge % 20 == 0) {
            EndMoves.hit(f.e, p, SQUEEZE * f.strength(), false);
            f.sound(at, SoundEvents.RAVAGER_AMBIENT, 1, 0.6F);
            if (!p.isAlive() || f.held == null) { f.held = null; f.rest = 14; return; }
        }
        if (f.heldAge == HOLDS - 12) f.swing(Swing.HURL, 12);
        if (f.heldAge < HOLDS) return;
        f.held = null;
        EndMoves.hit(f.e, p, THROWN * f.strength(), true);
        Inheritance.throwOff(p, f.facing.scale(1.5).add(0, 0.55, 0));
        f.sound(at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4F, 0.5F);
        f.recover = f.recovering = RECOVER_HEAVY;
        f.holdSwing = f.ticks + 8;
    }

    /** They are out of his hand: {@code broken}, because somebody saw to it, and it costs him. */
    static void letGo(Inheritance f, boolean broken) {
        ServerPlayer p = f.held;
        f.held = null;
        if (p == null) return;
        Inheritance.throwOff(p, f.facing.scale(0.35).add(0, 0.2, 0));
        if (!broken) return;
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, p.getEyePosition(), f.body.getEyePosition(), 1.2F, f.sylar, 0, 2);
        f.sound(p.position(), SoundEvents.SHIELD_BREAK, 1, 1.1F);
        f.reeling = REELS + 10;
        f.swing(Swing.FLINCH, REELS + 10);
        f.wear(0.3F);
        f.sayOnce("let_go");
    }

    // ------------------------------------------------------------------
    // Reach
    // ------------------------------------------------------------------

    /**
     * Stolen Second: you ran, so he takes the time it would have cost him. A tear opens behind you, and stands there long enough
     * to be seen; he steps out of it with his claw already moving.
     */
    static final Move SECOND_MOVE = new Move("second", 1, SECOND, 170, false, false, true,
            (f, t, d) -> d > 12 && f.grounded(t.position()) && f.within(t.position(), 3) ? 16 : t == f.greedy && d > 5 ? 14 : 0,
            (f, t) -> {
                Vec3 behind = f.safe(t.position().subtract(flat(t.getLookAngle()).scale(SECOND_BEHIND)));
                if (behind.distanceTo(t.position()) > 7) return false;
                f.mark = f.floor(behind);
                f.swing(Swing.VANISH, SECOND);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_TEAR, f.mark, f.body.position(), 1, f.sylar, 0, SECOND);
                f.sound(f.mark, SoundEvents.BELL_RESONATE, 1.6F, 1.9F);
                f.sound(f.body.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.7F);
                f.warnOnce("second");
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 20); },
            f -> {
                f.step(f.mark);
                ServerPlayer t = f.focus;
                if (t == null || !f.fighters().contains(t) || t.distanceTo(f.body) > 9) { f.rest = 8; return; }
                f.facing = flat(t.position().subtract(f.mark));
                f.face(f.facing);
                begin(f, t, TALONS);
            });

    /** His hand: whoever is up out of his reach is drawn down to him. It closes on where they were, so moving beats it. */
    static final Move HAUL_MOVE = new Move("haul", 1, HAUL, 110, true, false, true,
            (f, t, d) -> d > HAUL_REACH ? 0 : t.getY() - f.body.getY() >= 5.5 ? 22 : 0,
            (f, t) -> {
                f.mark = t.position().add(0, 1, 0);
                f.swing(Swing.HAUL, HAUL);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_HAUL, f.mark, f.body.position().add(0, 1.4, 0), 1, f.sylar, 0, HAUL);
                f.sound(t.position(), SoundEvents.CHAIN_PLACE, 1.6F, 0.5F);
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 16); },
            f -> {
                ServerPlayer t = f.focus;
                if (t == null || !f.fighters().contains(t) || t.position().add(0, 1, 0).distanceTo(f.mark) > HAUL_MISS
                        || !EndMoves.seen(f.level, f.body.getEyePosition(), t.getEyePosition())) { f.rest = 16; return; }
                f.hauled = t;
                f.haulAge = 0;
                f.haulFrom = t.position();
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_HAUL, t.position().add(0, 1, 0), f.body.position().add(0, 1.4, 0), 1, t, 0, 1);
                f.sound(t.position(), SoundEvents.CHAIN_BREAK, 1.4F, 0.6F);
            });

    static void tickHaul(Inheritance f) {
        ServerPlayer p = f.hauled;
        f.stay();
        if (p == null || !p.isAlive() || !f.fighters().contains(p)) { f.haulAge = -1; f.hauled = null; return; }
        Vec3 way = flat(p.position().subtract(f.body.position())), to = f.floor(f.safe(f.body.position().add(way.scale(3.4))));
        float k = ++f.haulAge / (float) HAUL_PULL;
        Inheritance.put(p, f.haulFrom.lerp(to, k * k));
        f.face(way);
        if (f.haulAge < HAUL_PULL) return;
        f.haulAge = -1;
        f.hauled = null;
        EndMoves.hit(f.e, p, HAUL_DAMAGE * f.strength(), false);
        CameraShakePayload.sendAround(f.level, to, 14, 0.5F, 8);
        f.sound(to, SoundEvents.DEEPSLATE_BREAK, 1.4F, 0.6F);
        f.facing = way;
        if (p.isAlive()) { f.focus = p; begin(f, p, TALONS); }
    }

    // ------------------------------------------------------------------
    // The wings: the Stoop
    // ------------------------------------------------------------------

    /** The Stoop: up out of reach, and down in long lanes. Pull him out of the air, or cut him as he goes by; after the last he lands. */
    static final Move STOOP = new Move("stoop", 2, 12, 560, false, false, false, (f, t, d) -> f.ticks < f.tornUntil ? 0 : 6,
            (f, t) -> {
                f.swing(Swing.RISE, 12);
                f.sound(f.body.position(), SoundEvents.ENDER_DRAGON_FLAP, 2, 0.9F);
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 12); },
            f -> {
                f.aloft = 0;
                f.dives = 0;
                f.diveAge = -1;
                f.drag = 0;
                f.diveFrom = f.body.position();
                f.body.setNoGravity(true);
                f.swing(Swing.HOVER, 0);
                SetPiecePayload.send(f.level, Piece.INHERIT_LEAP, f.body.position(), f.body.position().add(0, ALOFT, 0), 1.6F, f.sylar);
                f.sound(f.body.position(), SoundEvents.ENDER_DRAGON_FLAP, 2.4F, 0.7F);
                f.warnOnce("stoop");
                f.e.broadcast();
            });

    static void tickAloft(Inheritance f) {
        f.aloft++;
        Vec3 now = f.body.position();
        if (f.aloft <= RISES) {
            f.place(f.diveFrom.add(0, ALOFT * Beats.ease(Beats.Ease.SMOOTH, f.aloft / (float) RISES), 0));
            f.turn(f.nearest(), 12);
            return;
        }
        if (f.diveAge >= 0) { tickDive(f); return; }
        List<ServerPlayer> fighters = f.fighters();
        if (fighters.isEmpty()) { f.drop(0); return; }
        // Between dives he hangs where he came up, a little restless.
        f.place(new Vec3(now.x, f.anchor().y + ALOFT + Math.sin(f.aloft * 0.12) * 0.5, now.z));
        // Each of them in turn: a dive for everyone.
        ServerPlayer t = fighters.get(f.dives % fighters.size());
        f.turn(t, 14);
        if (f.aloft % 14 == 0) f.sound(now, SoundEvents.ENDER_DRAGON_FLAP, 1.4F, 1.1F);
        if ((f.aloft - RISES) % 10 != 0) return;
        if (f.dives >= dives(fighters.size())) {
            // He comes down on somebody, and has to get his breath back.
            f.aloft = -1;
            f.body.setNoGravity(false);
            f.focus = t;
            f.newString();
            begin(f, t, POUNCE);
            f.e.broadcast();
            return;
        }
        // The lane: through where they stand, from this side to the far one.
        f.dives++;
        f.went(t);
        f.diveAge = 0;
        f.diveHit.clear();
        // (Where they are running to, once there is a crowd of them.)
        Vec3 at = Crowd.press(f.fighters().size()) > 0 ? f.ahead(t, DIVE + DIVE_PASS / 2) : t.position();
        Vec3 way = flat(at.subtract(now)), mid = f.floor(at);
        f.diveFrom = now;
        f.diveIn = mid.subtract(way.scale(DIVE_BEFORE * 0.7));
        Vec3 out = mid.add(way.scale(DIVE_AFTER));
        f.diveOut = out;
        Vec3 there = f.safe(new Vec3(out.x, mid.y, out.z).add(way.scale(3)));
        f.diveTo = new Vec3(there.x, f.anchor().y + ALOFT, there.z);
        f.facing = way;
        f.swing(Swing.DIVE, DIVE);
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, f.diveIn, f.diveOut, (float) DIVE_HALF, f.sylar, 0, Inheritance.seed(Shape.DASH, DIVE, 0, false));
        Telegraphs.lane(f.level, f.diveIn, f.diveOut, DIVE_HALF, DIVE + DIVE_PASS);
        f.sound(now, SoundEvents.PHANTOM_SWOOP, 2, 0.6F);
    }

    private static void tickDive(Inheritance f) {
        int age = ++f.diveAge;
        f.face(f.facing);
        if (age <= DIVE) { f.place(f.diveFrom.add(0, Math.sin(age / (double) DIVE * Math.PI) * 0.8, 0)); return; }
        float k = (age - DIVE) / (DIVE_PASS / 0.7F), was = Math.max(0, (age - 1 - DIVE) / (DIVE_PASS / 0.7F));
        Vec3 from = dive(f.diveFrom, f.diveIn.add(0, 0.4, 0), f.diveOut.add(0, 0.4, 0), f.diveTo, was), to = dive(f.diveFrom, f.diveIn.add(0, 0.4, 0), f.diveOut.add(0, 0.4, 0), f.diveTo, Math.min(1, k));
        f.place(to);
        if (k >= 0.26F && was <= 0.74F) for (LivingEntity foe : f.inLane(from, to, DIVE_HALF, 2.4)) {
            if (!f.diveHit.add(foe.getUUID())) continue;
            if (f.land(foe, DIVE_DAMAGE, true, from)) Inheritance.throwOff(foe, f.facing.scale(0.9).add(0, 0.4, 0));
        }
        if (age == DIVE + 1) {
            f.sound(to, SoundEvents.PHANTOM_SWOOP, 2.4F, 0.8F);
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_DIVE, f.diveIn, f.diveOut, (float) DIVE_HALF, f.sylar, 0, 0);
        }
        if (was < 0.5F && k >= 0.5F) {
            CameraShakePayload.sendAround(f.level, to, 20, 0.5F, 9);
            f.sound(to, SoundEvents.ENDER_DRAGON_FLAP, 2.4F, 0.9F);
        }
        if (k < 1) return;
        f.diveAge = -1;
        f.aloft = RISES + 1;
        f.swing(Swing.HOVER, 0);
    }

    /** Enough of it: he comes down out of the sky, and not the way he meant to. */
    static void draggedDown(Inheritance f) {
        f.sayOnce("dragged");
        f.tornUntil = f.ticks + 500;
        f.sound(f.body.position(), SoundEvents.RAVAGER_HURT, 1.6F, 0.6F);
        f.drop(CAUGHT);
    }

    // ------------------------------------------------------------------
    // The wings: the Breath
    // ------------------------------------------------------------------

    /** The Dragon's breath, out of a man: a flame that sweeps half round him and leaves the ground burning. Go with it, or get behind him. */
    static final Move BREATH_MOVE = new Move("breath", 2, BREATH, 240, true, false, false, (f, t, d) -> d <= 14 && level(f, t) ? 6 : 0,
            (f, t) -> {
                f.facing = flat(t.position().subtract(f.body.position()));
                f.breathSide = f.level.random.nextBoolean() ? 1 : -1;
                f.mark = f.floor(f.body.position());
                f.swing(Swing.BREATH, BREATH);
                double half = BREATH_TURN / 2 + BREATH_HALF;
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, f.mark, f.mark.add(f.facing.scale(BREATH_REACH)), (float) half, f.sylar, 0, Inheritance.seed(Shape.WEDGE, BREATH, 0, false));
                Vec3 at = f.mark, way = f.facing;
                Telegraphs.area(f.level, at, BREATH_REACH + 1, p -> { Vec3 to = p.subtract(at); return to.horizontalDistance() <= BREATH_REACH + 0.5 && flat(to).dot(way) >= Math.cos(half + 0.1); }, BREATH + BREATH_SWEEPS);
                f.sound(f.mark, SoundEvents.ENDER_DRAGON_AMBIENT, 1.6F, 1.4F);
                f.sound(f.mark, SoundEvents.FIRECHARGE_USE, 1.2F, 0.5F);
                return true;
            },
            f -> { f.still(); f.face(f.facing); },
            f -> {
                f.breathAge = 0;
                f.scorched.clear();
                f.swing(Swing.BREATHES, BREATH_SWEEPS);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_BREATH, f.mark, f.mark.add(f.facing.scale(BREATH_REACH)), 1, f.sylar, 0, f.breathSide);
                f.sound(f.mark, SoundEvents.ENDER_DRAGON_SHOOT, 1.8F, 0.7F);
            });

    static void tickBreath(Inheritance f) {
        f.stay();
        int age = ++f.breathAge;
        Vec3 way = breath(f.facing, f.breathSide, age), at = f.mark, mouth = f.body.getEyePosition();
        f.face(way);
        for (LivingEntity foe : f.foes(at, BREATH_REACH)) {
            Vec3 to = foe.position().subtract(at);
            double flat = to.horizontalDistance();
            if (flat > BREATH_REACH || Math.abs(to.y) > 4 || flat > 1.2 && flat(to).dot(way) < Math.cos(BREATH_HALF + 0.5 / flat)) continue;
            if (f.ticks - f.scorched.getOrDefault(foe.getUUID(), -100) < 12 || !EndMoves.seen(f.level, mouth, foe.getEyePosition()) && !EndMoves.seen(f.level, mouth, foe.position().add(0, 0.4, 0))) continue;
            f.scorched.put(foe.getUUID(), f.ticks);
            if (f.land(foe, BREATH_DAMAGE, false, at)) foe.igniteForSeconds(3);
        }
        if (age % 7 == 3) for (double out : new double[] {5.5, 10.5}) {
            Vec3 spot = f.floor(at.add(way.scale(out)));
            if (!f.grounded(spot) || !EndMoves.seen(f.level, mouth, spot.add(0, 0.8, 0))) continue;
            f.burns.add(new Burn(spot));
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_BURN, spot, spot.add(0, 1, 0), (float) BURN, null, 0, f.burns.size());
            Telegraphs.circle(f.level, spot, BURN, BURNS);
        }
        if (age % 9 == 0) f.sound(mouth, SoundEvents.FIRECHARGE_USE, 1.4F, 0.6F);
        if (age < BREATH_SWEEPS) return;
        f.breathAge = -1;
        f.recover = f.recovering = RECOVER_HEAVY;
        f.holdSwing = f.ticks + 4;
    }

    static void tickBurns(Inheritance f) {
        for (Burn b : List.copyOf(f.burns)) {
            if (!f.e.runs(b.at)) continue;
            if (--b.left <= 0) { f.burns.remove(b); continue; }
            if (b.left % BURN_EVERY != 0 || b.left > BURNS - 8) continue;
            for (LivingEntity foe : f.foes(b.at, BURN + 1))
                if (Math.hypot(foe.getX() - b.at.x, foe.getZ() - b.at.z) <= BURN + 0.2 && Math.abs(foe.getY() - b.at.y) < 1.2 && foe instanceof ServerPlayer p
                        && f.ticks - f.scorched.getOrDefault(p.getUUID(), -100) >= BURN_EVERY) {
                    f.scorched.put(p.getUUID(), f.ticks);
                    EndMoves.hit(f.e, p, BURN_DAMAGE, false);
                }
        }
    }

    // ------------------------------------------------------------------
    // The wings: the Cocoon
    // ------------------------------------------------------------------

    /** The Cocoon: his wings close and his guard mends. Break them, or be somewhere else when they open. */
    static final Move COCOON_MOVE = new Move("cocoon", 2, 14, 620, false, false, false, (f, t, d) -> f.ticks < f.tornUntil || f.stance < 0.45F ? 0 : 12,
            (f, t) -> { f.swing(Swing.COCOON, 14); f.sound(f.body.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.6F, 0.6F); return true; },
            f -> f.still(),
            f -> {
                f.cocoon = 0;
                f.shell = 0;
                f.warnOnce("cocoon");
                f.sound(f.body.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.6F, 0.5F);
                f.e.broadcast();
            });

    static void tickCocoon(Inheritance f) {
        f.stay();
        f.stance = Math.max(0, f.stance - COCOON_MENDS);
        f.showStance(f.stance);
        int age = ++f.cocoon;
        Vec3 at = f.body.position();
        if (age % 20 == 0) f.sound(at, SoundEvents.WARDEN_HEARTBEAT, 1.8F, 0.7F + age / 300F);
        if (age == COCOON - COCOON_TELLS) {
            f.mark = f.floor(at);
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, f.mark, f.mark.add(f.facing.scale(COCOON_BURST)), (float) COCOON_BURST, f.sylar, 0, Inheritance.seed(Shape.SLAM, COCOON_TELLS, 0, false));
            Telegraphs.circle(f.level, f.mark, COCOON_BURST, COCOON_TELLS);
        }
        if (age < COCOON) return;
        f.cocoon = -1;
        f.shell = 0;
        f.swing(Swing.RISE, 1);
        f.holdSwing = f.ticks + 12;
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_WINGS, f.mark, f.mark.add(f.facing), (float) COCOON_BURST, f.sylar, 0, 0);
        for (LivingEntity foe : f.foes(f.mark, COCOON_BURST))
            if (Math.hypot(foe.getX() - f.mark.x, foe.getZ() - f.mark.z) <= COCOON_BURST && foe.getY() - f.mark.y < 5 && f.land(foe, COCOON_DAMAGE, true, f.mark))
                Inheritance.throwOff(foe, flat(foe.position().subtract(f.mark)).scale(1.1).add(0, 0.5, 0));
        CameraShakePayload.sendAround(f.level, f.mark, 40, 0.7F, 12);
        f.sound(f.mark, SoundEvents.ENDER_DRAGON_FLAP, 3, 0.5F);
        f.rest = 14;
        f.e.broadcast();
    }

    /** His wings are torn open: he is on his knees, and they won't carry him for a while. */
    static void shellBreaks(Inheritance f) {
        f.tornUntil = f.ticks + 500;
        f.e.roomDamage(COCOON_TAKES * 0.2F, null);
        if (f.e.stage != EndBattle.SYLAR || f.changing >= 0) return;
        f.sayOnce("torn");
        f.down(CAUGHT, 1);
    }

    // ------------------------------------------------------------------
    // Towerfall
    // ------------------------------------------------------------------

    /** Towerfall: he takes the tops off the towers and drops one on everybody. A power that moves things sends one back; what lands stands. */
    static final Move TOWERFALL = new Move("towerfall", 2, TEARS, 430, true, false, true,
            (f, t, d) -> f.e.phase == 3 && f.piles.size() < 2 ? 40 : near(f, 4) >= 2 ? 0 : 5,
            (f, t) -> {
                f.swing(Swing.TEAR, TEARS);
                int n = 0;
                for (ServerPlayer p : f.others(t)) if (n < STONES_MOST) { tear(f, f.floor(p.position()), TEARS + STONES_APART * n++); f.went(p); }
                // And one or two for the ground between them.
                while (n < Math.min(5, f.fighters().size() + 1)) {
                    double a = f.level.random.nextDouble() * Math.PI * 2, r = 6 + f.level.random.nextDouble() * 5;
                    Vec3 at = f.floor(f.safe(t.position().add(Math.cos(a) * r, 0, Math.sin(a) * r)));
                    tear(f, at, TEARS + STONES_APART * n++);
                }
                f.warnOnce("towerfall");
                f.sound(f.body.position(), SoundEvents.WARDEN_DIG, 2, 0.6F);
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 10); },
            f -> { f.recover = f.recovering = RECOVER; f.holdSwing = f.ticks + 8; });

    /** One stone, from the tower nearest where it is to land, or from over his head if there are none. */
    static void tear(Inheritance f, Vec3 to, int lands) {
        Vec3 from = null;
        double best = Double.MAX_VALUE;
        for (var spike : net.minecraft.world.level.levelgen.feature.SpikeFeature.getSpikesForLevel(f.level)) {
            Vec3 top = new Vec3(spike.getCenterX() + 0.5, spike.getHeight() - 2, spike.getCenterZ() + 0.5);
            double d = top.distanceToSqr(to) * (0.8 + f.level.random.nextDouble() * 0.5);
            if (d < best) { best = d; from = top; }
        }
        Vec3 me = f.body.position();
        if (from == null) from = me.add(0, 24, 0);
        double a = f.stoneSeed * 2.4;
        Vec3 hang = me.add(Math.cos(a) * 5, 11 + f.stoneSeed % 3, Math.sin(a) * 5);
        int seed = f.stoneSeed++ & 255;
        f.stones.add(new Stone(f, from, hang, to, lands, seed));
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_STONE, from, to, 1, f.sylar, 0, seed | lands << 8);
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, to, to.add(0, 0, STONE), (float) STONE, null, Math.max(0, lands - 40), Inheritance.seed(Shape.SLAM, Math.min(40, lands), 0, false));
        Telegraphs.circle(f.level, to, STONE, lands);
    }

    private static void tickStones(Inheritance f) {
        for (Stone s : List.copyOf(f.stones)) {
            if (s.returning >= 0) {
                if (++s.returning < RETURNS) continue;
                f.stones.remove(s);
                ServerPlayer by = f.returnedBy.remove(s);
                Vec3 at = f.body.position().add(0, 1.2, 0);
                CameraShakePayload.sendAround(f.level, at, 30, 0.7F, 12);
                f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
                f.sayOnce("returned");
                f.e.roomDamage(RETURNED, by);
                if (f.e.stage != EndBattle.SYLAR) return;
                if (f.aloft >= 0) f.drag(1);
                else if (f.changing < 0 && f.broken == 0) { f.wear(RETURNED_WEARS); if (f.broken == 0 && f.undoing < 0) f.stagger(REELS); }
                continue;
            }
            if (++s.age < s.lands) continue;
            f.stones.remove(s);
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_LANDED, s.to, s.to.add(0, 1, 0), (float) STONE, null, 0, s.seed);
            for (LivingEntity foe : f.foes(s.to, STONE + 1)) {
                double flat = Math.hypot(foe.getX() - s.to.x, foe.getZ() - s.to.z), up = foe.getY() - s.to.y;
                if (flat > STONE + foe.getBbWidth() / 2 || up > 4.5 || up < -3 || !f.land(foe, STONE_DAMAGE, true, s.to)) continue;
                Inheritance.throwOff(foe, flat(foe.position().subtract(s.to)).scale(0.8).add(0, 0.45, 0));
            }
            CameraShakePayload.sendAround(f.level, s.to, 34, 0.7F, 11);
            f.sound(s.to, SoundEvents.GENERIC_EXPLODE.value(), 1.3F, 0.55F);
            f.sound(s.to, SoundEvents.DEEPSLATE_BREAK, 2, 0.45F);
            stand(f, s);
        }
    }

    /** What is left of a stone stands where it fell: something to put between you and him. */
    private static void stand(Inheritance f, Stone s) {
        for (Pile pile : f.piles) if (pile.at().distanceTo(s.to) < 5) return;
        // Clear of anyone it landed beside: nobody is ever walled in by one.
        var box = new net.minecraft.world.phys.AABB(s.to, s.to).inflate(2.4, 4, 2.4);
        for (ServerPlayer p : f.fighters()) if (p.getBoundingBox().intersects(box)) return;
        if (f.body.getBoundingBox().intersects(box)) return;
        List<net.minecraft.core.BlockPos> cells = EndScenery.stone(f.level, f.e.data, net.minecraft.core.BlockPos.containing(s.to.x, s.to.y + 0.1, s.to.z), s.seed);
        if (cells.isEmpty()) return;
        f.piles.add(new Pile(s.to, cells));
        while (f.piles.size() > PILES) f.crumble(f.piles.getFirst());
    }

    // ------------------------------------------------------------------
    // All the Endings
    // ------------------------------------------------------------------

    /**
     * All the Endings: over the middle of the island, with the Dragon round him, he holds every ending he has seen until they
     * are bright enough to let go of. It ends what he can see. Put a fallen stone between you; answer it with a power as it
     * comes; or have an altar's chains pull him out of the air.
     */
    static final Move ENDINGS_MOVE = new Move("endings", 3, 8, 760, false, false, false, (f, t, d) -> f.piles.isEmpty() ? 0 : 60,
            (f, t) -> { f.swing(Swing.VANISH, 8); return true; },
            f -> f.still(),
            f -> {
                Vec3 c = f.floor(f.anchor().add(0, 4, 0));
                f.step(new Vec3(c.x, Math.max(c.y, f.anchor().y), c.z));
                f.body.setNoGravity(true);
                f.ending = 0;
                f.diveFrom = f.body.position();
                f.swing(Swing.COMMAND, 20);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_ENDINGS, f.diveFrom.add(0, ENDINGS_UP + 1.2, 0), f.anchor(), 1, f.sylar, 0, ENDINGS);
                f.sound(f.diveFrom, SoundEvents.BEACON_POWER_SELECT, 3, 0.5F);
                f.sound(f.diveFrom, SoundEvents.ENDER_DRAGON_GROWL, 3, 0.7F);
                for (ServerPlayer p : f.party()) SylarVoice.warn(p, "endgame.heroesevolved.sylar.warn.endings");
                f.sayOnce("endings");
                f.e.broadcast();
            });

    static void tickEnding(Inheritance f) {
        int age = ++f.ending;
        f.place(f.diveFrom.add(0, ENDINGS_UP * Beats.move(age, 0, 26, Beats.Ease.SMOOTH), 0));
        f.turn(f.nearest(), 6);
        Vec3 at = f.body.getEyePosition();
        if (age < ENDINGS && age % Math.max(4, 22 - age / 6) == 0) f.sound(at, SoundEvents.WARDEN_HEARTBEAT, 2.6F, 0.6F + age / 160F);
        if (age == ENDINGS - 20) f.sound(at, SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.8F);
        if (age < ENDINGS) return;
        var used = new HashSet<Pile>();
        for (ServerPlayer p : f.fighters()) {
            boolean seen = EndMoves.seen(f.level, at, p.getEyePosition()) || EndMoves.seen(f.level, at, p.getBoundingBox().getCenter());
            if (!seen) { for (Pile pile : f.piles) if (pile.at().distanceTo(p.position()) < 12) used.add(pile); continue; }
            BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
            float left = key == null || !BossLocks.usedWithin(p, 24) ? 1 : key.strong() ? 0 : 0.5F;
            if (left <= 0) {
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, p.getEyePosition(), at, 1.4F, p, 0, 5);
                continue;
            }
            EndMoves.hit(f.e, p, ENDINGS_DAMAGE * f.strength() * left, left == 1);
            if (p.isAlive()) Inheritance.throwOff(p, flat(p.position().subtract(at)).scale(1.1).add(0, 0.5, 0));
        }
        CameraShakePayload.sendAround(f.level, at, 160, 1, 26);
        f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.4F);
        f.sound(at, SoundEvents.WARDEN_SONIC_BOOM, 4, 0.6F);
        // A stone that stood in the way of that doesn't stand after it.
        for (Pile pile : used) f.crumble(pile);
        // It took everything he had.
        f.drop(EMPTIED);
    }

    // ------------------------------------------------------------------
    // Choosing
    // ------------------------------------------------------------------

    static final List<Move> ALL = List.of(TALONS, FLAY, POUNCE, TAIL, SCISSORS, REND_MOVE, THROAT, SECOND_MOVE, HAUL_MOVE, STOOP, BREATH_MOVE, COCOON_MOVE, TOWERFALL, ENDINGS_MOVE,
            InheritanceGifts.CATCH, InheritanceGifts.HURL_MOVE, InheritanceGifts.SIPHON_MOVE, InheritanceCopies.SPLIT_MOVE,
            InheritanceCrowd.FINGER_MOVE, InheritanceCrowd.HUNGER_MOVE);

    static @Nullable Move byId(String id) { for (Move m : ALL) if (m.id().equals(id)) return m; return null; }

    /** What is next: never what he just did, never three tricks without his claws between them, and after a breath cut short never a string. */
    static void choose(Inheritance f, List<ServerPlayer> fighters) {
        // Whoever he would rather have, or the next of them if he has nothing now that reaches that one.
        for (ServerPlayer target : targets(f, fighters)) if (choose(f, target)) return;
        f.chained = false;
        f.rest = 6;
    }

    /** What is next for {@code target}: false if nothing he has now would reach them. */
    private static boolean choose(Inheritance f, ServerPlayer target) {
        double d = target.distanceTo(f.body);
        boolean dampened = f.dampened();
        int sum = 0;
        int[] weights = new int[ALL.size()];
        for (int i = 0; i < weights.length; i++) {
            Move m = ALL.get(i);
            if (m.from() > f.e.phase || m.id().equals(f.last) || f.ready.getOrDefault(m.id(), 0) > f.ticks || dampened && m.gift()) continue;
            int w = Math.max(0, m.want().of(f, target, d));
            if (f.chained) w = m.string() ? 0 : w * 2;
            else if (f.spells >= 2 && w > 0 && w < 20) w = m.string() ? w * 3 : 1;
            weights[i] = w;
            sum += w;
        }
        if (sum <= 0) return false;
        f.chained = false;
        int roll = f.level.random.nextInt(sum);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll >= 0) continue;
            if (!begin(f, target, ALL.get(i))) { f.ready.put(ALL.get(i).id(), f.ticks + 40); f.rest = 5; }
            return true;
        }
        return false;
    }

    /**
     * Whoever eats in front of him; then whoever is nearest and weakest, and not always the same one. Anyone he has left alone
     * draws him more the longer it lasts, so nobody stands off at a bow's length and is forgotten.
     */
    private static List<ServerPlayer> targets(Inheritance f, List<ServerPlayer> fighters) {
        var scores = new java.util.HashMap<ServerPlayer, Double>();
        fighters = f.sylar.unbound().prefers(fighters);
        for (ServerPlayer p : fighters)
            scores.put(p, p == f.greedy ? -1000 : p.getHealth() / Math.max(1, p.getMaxHealth()) * 10 + Math.min(30, p.distanceTo(f.body)) + (p == f.focus ? 7 : 0)
                    - Math.min(NEGLECTED_MOST, f.neglected(p) / 20.0 * NEGLECTED) + f.level.random.nextDouble() * 6);
        return fighters.stream().sorted(java.util.Comparator.comparingDouble(scores::get)).toList();
    }

    /** Starts {@code move} at {@code target}: its mark goes down now. False if it couldn't. */
    static boolean begin(Inheritance f, ServerPlayer target, Move move) {
        f.focus = target;
        f.casting = move;
        f.heavies.clear();
        f.castWindup = move.windup();
        f.castAge = 0;
        f.recover = 0;
        f.body.getNavigation().stop();
        if (!move.start().run(f, target)) { f.casting = null; return false; }
        if (!move.string()) f.spells++;
        f.went(target);
        f.last = move.id();
        f.ready.put(move.id(), f.ticks + (move.string() ? move.cooldown() : Crowd.rest(move.cooldown(), f.fighters().size())));
        return true;
    }

    static void tickCast(Inheritance f) {
        Move move = f.casting;
        if (move == null) return;
        if (move.gift() && f.dampened()) {
            // An Ability Dampener round: the gift goes out of his hands mid-windup.
            f.cancel();
            f.rest = 10;
            f.sound(f.body.position(), SoundEvents.BEACON_DEACTIVATE, 1.2F, 0.8F);
            return;
        }
        f.body.getNavigation().stop();
        f.castAge++;
        move.pulse().run(f);
        if (f.casting != move || f.castAge < f.castWindup) return;
        f.casting = null;
        // Somebody tried to stop it, and there weren't enough of them on him.
        if (move.breakable() && !f.heavies.isEmpty()) f.warnOnce("together");
        f.rest = f.chained ? 3 : Crowd.rest(rest(f.e.phase, f.level.random), f.fighters().size());
        f.holdSwing = Math.max(f.holdSwing, f.ticks + 9);
        f.fresh();
        move.land().run(f);
    }

    /** What is still running, falling and burning, whatever he is doing himself. */
    static void tickLanding(Inheritance f) {
        tickFurrows(f);
        tickStones(f);
        tickBurns(f);
        InheritanceGifts.tickRounds(f);
        InheritanceGifts.tickRocks(f);
    }
}
