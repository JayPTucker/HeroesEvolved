package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.endgame.InheritanceMoves.Move;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.combat.duel.Duel.flat;
import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;

/**
 * What Sylar does about a crowd (the user, December 23, 2026: "we may have 6 people fighting him... if you need to come up with
 * more things feel free"). Six people who keep running are never where a mark went down, and six people always have somebody
 * free to hit him, so he has one thing for each. One Finger: he lifts it, and a line runs out from it through every one of them
 * at once, to where they are running. The Hunger: he picks out one of them and draws the power out of them on
 * a thread, and only the others can stop it.
 */
final class InheritanceCrowd {
    private InheritanceCrowd() {}

    // ------------------------------------------------------------------
    // One Finger
    // ------------------------------------------------------------------

    /** One line, from the ground under his hand out past whoever it was drawn at, and the tick of the move it lands on. */
    record Line(Vec3 from, Vec3 to, int lands) {}

    /** When set {@code i} is drawn, and when it lands. */
    static int drawn(int i) { return i * FINGER_AGAIN; }
    static int lands(int i) { return drawn(i) + FINGER; }

    /**
     * One Finger: a line for every one of them, all landing together, and then again. Each goes where they are running to, or
     * where they stand if they aren't, so the answer is to do something else once it is drawn: stop, turn, step aside.
     * Whatever stands between him and one of them stops that line, and enough charged blows ({@link Crowd#together}) stop it all.
     */
    static final Move FINGER_MOVE = new Move("finger", 1, FINGER, 300, true, false, true,
            (f, t, d) -> d > FINGER_REACH || f.fighters().size() < 2 ? 0 : 3 + 2 * Math.min(6, f.fighters().size()),
            (f, t) -> {
                f.lines.clear();
                f.castWindup = lands(fingers(f.e.phase) - 1);
                f.facing = flat(t.position().subtract(f.body.position()));
                f.swing(Swing.FINGER, FINGER);
                if (draw(f, 0) == 0) return false;
                f.sound(f.body.position(), SoundEvents.TRIDENT_RETURN, 1.5F, 0.6F);
                f.warnOnce("finger");
                return true;
            },
            f -> {
                f.still();
                f.face(f.facing);
                for (int i = 1; i < fingers(f.e.phase); i++) {
                    if (f.castAge == drawn(i)) draw(f, i);
                    // (The last lands as the move does.)
                    if (f.castAge == lands(i - 1)) {
                        cut(f, lands(i - 1));
                        ServerPlayer t = f.focus != null && f.fighters().contains(f.focus) ? f.focus : f.nearest();
                        if (t != null) f.facing = flat(t.position().subtract(f.body.position()));
                        f.swing(Swing.FINGER, lands(i) - lands(i - 1));
                    }
                }
            },
            f -> {
                cut(f, lands(fingers(f.e.phase) - 1));
                f.lines.clear();
                f.recover = f.recovering = Crowd.breath(RECOVER_HEAVY, f.fighters().size());
                f.holdSwing = f.ticks + 8;
            });

    /** Set {@code i} goes down: how many lines. */
    private static int draw(Inheritance f, int i) {
        Vec3 from = f.floor(f.body.position()), eye = f.body.getEyePosition();
        int n = 0;
        for (ServerPlayer p : f.fighters()) {
            Vec3 at = f.ahead(p, FINGER);
            double far = at.subtract(from).horizontalDistance();
            if (far > FINGER_REACH || Math.abs(p.getY() - from.y) > 5.5 || !EndMoves.seen(f.level, eye, p.getEyePosition())) continue;
            Vec3 to = f.floor(from.add(flat(at.subtract(from)).scale(Math.min(FINGER_REACH, far) + FINGER_PAST)));
            f.lines.add(new Line(from, to, lands(i)));
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, from, to, (float) FINGER_HALF, f.sylar, 0, Inheritance.seed(Shape.LANE, FINGER, 0, false));
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_FINGER, from.add(0, 1.35, 0), to.add(0, 1.35, 0), 1, f.sylar, 0, FINGER);
            Telegraphs.lane(f.level, from, to, FINGER_HALF, FINGER);
            f.sound(p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.5F + 0.1F * i);
            f.went(p);
            n++;
        }
        return n;
    }

    /** Every line that lands at {@code tick} does, on anyone still standing in one of them: once, however many cross there. */
    private static void cut(Inheritance f, int tick) {
        Set<UUID> hit = new HashSet<>();
        Vec3 eye = f.body.getEyePosition();
        boolean any = false;
        for (Line line : List.copyOf(f.lines)) {
            if (line.lands() != tick) continue;
            f.lines.remove(line);
            any = true;
            Vec3 way = flat(line.to().subtract(line.from()));
            for (LivingEntity foe : f.inLane(line.from(), line.to(), FINGER_HALF, 2.4))
                if (EndMoves.seen(f.level, eye, foe.getEyePosition()) && hit.add(foe.getUUID()) && f.land(foe, FINGER_DAMAGE, false, line.from()))
                    Inheritance.throwOff(foe, way.scale(0.3).add(0, 0.16, 0));
        }
        if (!any) return;
        f.sound(f.body.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.6F, 1.6F);
        f.sound(f.body.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, 0.5F);
        CameraShakePayload.sendAround(f.level, f.body.position(), 26, 0.35F, 6);
    }

    // ------------------------------------------------------------------
    // The Hunger
    // ------------------------------------------------------------------

    private static boolean sees(Inheritance f, ServerPlayer p) {
        return p.distanceTo(f.body) <= HUNGER_REACH && EndMoves.seen(f.level, f.body.getEyePosition(), p.getEyePosition());
    }
    /** Whether {@code p} has something he could take, and still has it. */
    private static boolean feeds(Inheritance f, ServerPlayer p) { return BossLocks.gifted(p) && !EndBattle.interference(p); }

    /**
     * The Hunger: a hand held out, and a thread from one of them to it. Nothing stops the thread reaching them (with six people
     * hitting him it never once did), but it takes nothing until it has drawn all of it, and then
     * their power is his for a while and he hits harder for it. Their friends' blows cut it, charged ones soonest; or they
     * get something between them and him. It gives back what it took as soon as his guard breaks.
     */
    static final Move HUNGER_MOVE = new Move("hunger", 1, HUNGER, 640, false, false, true,
            (f, t, d) -> f.fighters().size() < 3 || f.ticks < 300 || !feeds(f, t) || !sees(f, t) ? 0 : 8,
            (f, t) -> {
                f.facing = flat(t.position().subtract(f.body.position()));
                f.swing(Swing.DRINK, HUNGER);
                var power = PlayerAbilityService.getData(t).assignedPower().map(k -> k.getKey().getPath()).orElse("");
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_HUNGER, t.getEyePosition(), f.body.position().add(0, 1.4, 0), 1, f.sylar, 0, t.getId() << 6 | MimicColors.index(power) + 1 & 63);
                f.sound(t.position(), SoundEvents.SOUL_ESCAPE.value(), 2, 0.6F);
                f.sound(f.body.position(), SoundEvents.WARDEN_HEARTBEAT, 1.8F, 0.8F);
                // Whoever it is gets told every time; the others what to do about it, once.
                SylarVoice.warn(t, "endgame.heroesevolved.sylar.warn.hunger_you");
                if (f.tell("warn.hunger")) for (ServerPlayer p : f.party()) if (p != t) SylarVoice.warn(p, "endgame.heroesevolved.sylar.warn.hunger");
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 14); },
            f -> {
                ServerPlayer t = f.focus;
                if (t == null || !f.fighters().contains(t) || !sees(f, t)) { lost(f); return; }
                f.prey = t;
                f.preyAge = f.preyHidden = 0;
                f.preyHurt = 0;
                f.heavies.clear();
                f.sayOnce("hunger");
            });

    /** While he draws it out of them: he stands there with his arm out, and his guard mends on it. */
    static void tickHunger(Inheritance f) {
        ServerPlayer p = f.prey;
        f.stay();
        if (p == null || !p.isAlive() || !f.fighters().contains(p) || !feeds(f, p) || f.dampened()) { lost(f); return; }
        f.preyAge++;
        f.turn(p, 14);
        f.preyHidden = sees(f, p) ? 0 : f.preyHidden + 1;
        if (f.preyHidden > HUNGER_BLIND) { lost(f); return; }
        f.stance = Math.max(0, f.stance - HUNGER_MENDS);
        f.showStance(f.stance);
        if (f.preyAge % 15 == 0) f.sound(p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.6F, 0.8F + 0.8F * f.preyAge / HUNGER_TAKES);
        if (f.preyAge < HUNGER_TAKES) return;
        f.prey = null;
        // It is his: they have nothing until he has used it up, or somebody knocks it back out of him.
        f.e.suppressed.put(p.getUUID(), f.e.clock + HUNGER_KEEPS);
        f.robbed = p;
        f.robbedUntil = f.e.clock + HUNGER_KEEPS;
        f.chargedUntil = Math.max(f.chargedUntil, f.ticks + HUNGER_KEEPS);
        EndMoves.hit(f.e, p, HUNGER_DAMAGE * f.strength(), false);
        Vec3 chest = f.body.position().add(0, 1.3, 0);
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, chest, chest.add(0, 1, 0), 1.6F, f.sylar, 0, 3);
        f.sound(chest, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.8F, 0.6F);
        f.sound(chest, SoundEvents.RAVAGER_ROAR, 1.2F, 1.2F);
        SylarVoice.warn(p, "endgame.heroesevolved.sylar.warn.hunger_taken");
        for (ServerPlayer q : f.party()) SylarVoice.sayNow(q, "endgame.heroesevolved.sylar.say.hunger_taken");
        f.swing(Swing.LAUGH, 20);
        f.holdSwing = f.ticks + 22;
        f.rest = 16;
    }

    /** Somebody else's blow while he draws it: {@code share} of his health, or a charged one (as many as break off any move of his). */
    static void struck(Inheritance f, ServerPlayer by, float share, boolean charged) {
        f.preyHurt += share;
        if (f.preyHurt < HUNGER_CUT && !(charged && f.together(by))) return;
        ServerPlayer p = f.prey;
        f.prey = null;
        gone(f);
        Vec3 hand = f.body.position().add(f.facing.scale(0.8)).add(0, 1.3, 0);
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, hand, p == null ? hand.add(f.facing) : p.getEyePosition(), 1.4F, f.sylar, 0, 2);
        f.sound(hand, SoundEvents.CHAIN_BREAK, 1.6F, 1.4F);
        f.sound(hand, SoundEvents.RAVAGER_HURT, 1.2F, 0.8F);
        f.reeling = REELS + 10;
        f.swing(Swing.FLINCH, REELS + 10);
        f.wear(HUNGER_WEARS);
        f.sayOnce("hunger_cut");
    }

    /** They got out of his sight, or he has nothing to draw on: his hand closes on nothing. */
    private static void lost(Inheritance f) {
        f.prey = null;
        gone(f);
        f.recover = f.recovering = RECOVER;
        f.holdSwing = f.ticks + 4;
    }
    private static void gone(Inheritance f) { SetPiecePayload.send(f.level, Piece.INHERIT_CANCEL, f.body.position(), f.body.position(), 1, f.sylar); }

    /** What he took goes home: his guard broke, he changes, or it is over. */
    static void giveBack(Inheritance f) {
        ServerPlayer p = f.robbed;
        f.robbed = null;
        if (p == null || f.e.suppressed.remove(p.getUUID()) == null || f.e.clock >= f.robbedUntil) return;
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_CLASH, p.getEyePosition(), p.getEyePosition().add(0, 1, 0), 1.2F, p, 0, 3);
        f.sound(p.position(), SoundEvents.BEACON_ACTIVATE, 1.2F, 1.6F);
        SylarVoice.warn(p, "endgame.heroesevolved.sylar.warn.hunger_back");
    }
    /** Every tick: once he has used it up they have it again, and are told so. */
    static void tick(Inheritance f) {
        if (f.robbed == null || f.e.clock < f.robbedUntil - 1) return;
        giveBack(f);
    }
}
