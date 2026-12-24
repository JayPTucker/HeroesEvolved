package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.jayptucker.heroesevolved.combat.duel.Duel.flat;
import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;

/**
 * More of Him (the user, December 23, 2026: Sylar "should be able to clone himself and have multiple clones"): a gift he took
 * from somebody. He splits, and one of him steps out for each of the others, so nobody stands off while a friend fights him.
 * <p>
 * Each copy is a small {@link Duel} of its own on a body of its own: the same marks, the same shields and dodges, shorter
 * strings, half the harm. It is solid and looks like him, with one thing missing: the Dragon's light, along his claws and tail and in his chest. What happens to one
 * happens to him, as the Duplication kit has it (docs/duplication.md): a broken copy costs him health and guard, and breaking
 * the last of a splitting that nobody let home staggers him; one that is left alone goes back into him and mends his guard.
 * He can be stopped at it (a charged blow as he splits, an Ability Dampener), and they are gone when his guard breaks.
 */
final class InheritanceCopies {
    private InheritanceCopies() {}

    /** One of them. Its guard is all it has: worn through, it breaks. */
    static final class Copy extends Duel {
        final Inheritance f;
        final SylarEntity self;
        final Vec3 from, to;
        @Nullable ServerPlayer prey;
        /** Ticks since it began to step out; into going home, or -1; how many strings it has made; its rest between them. */
        int age, home = -1, turn, rest = 6;
        /** Who struck it last. */
        @Nullable ServerPlayer by;
        private Swing shown = Swing.NONE;

        Copy(Inheritance f, SylarEntity self, Vec3 from, Vec3 to, @Nullable ServerPlayer prey) {
            super(f.level, self);
            this.f = f; this.self = self; this.from = from; this.to = to; this.prey = prey;
        }

        @Override public List<ServerPlayer> fighters() { return f.fighters(); }
        @Override public List<LivingEntity> foes(Vec3 at, double radius) { return f.foes(at, radius); }
        @Override protected void swing(Swing swing, int windup) { shown = swing; self.swing(swing, windup); }
        private void pose(Swing swing) { if (shown != swing) swing(swing, 0); }
        /** (Its health is what is left of its guard, for whatever reads health bars.) */
        @Override protected void showStance(float share) { self.setHealth(Math.max(1, self.getMaxHealth() * (1 - share))); }
        @Override public Vec3 floor(Vec3 at) { return f.floor(at); }
        @Override protected double stand(double x, double y, double z) { return f.stand(x, y, z); }
        @Override protected boolean within(Vec3 next, double margin) { return f.within(next, margin); }
        @Override protected Vec3 anchor() { return f.anchor(); }
        @Override public Vec3 safe(Vec3 to) {
            Vec3 here = body.position();
            for (int i = 0; i <= 8; i++) { Vec3 at = to.lerp(here, i / 8.0); if (within(at, 1)) return at; }
            return here;
        }
        @Override protected void drawMark(Cut cut) { f.warn(cut, mark, facing, laneEnd, self, false); }
        @Override protected void drawCut(Cut cut) { f.blow(cut, mark, facing, laneEnd, self, false); }
        @Override protected void drawLeap() {
            SetPiecePayload.send(level, Piece.INHERIT_LEAP, body.position(), cutTo, 1, self);
            sound(body.position(), SoundEvents.DEEPSLATE_BREAK, 1, 0.8F);
        }
        @Override public void harm(LivingEntity foe, float damage, boolean heavy) { f.harm(foe, damage * COPY_DAMAGE, false); }
        @Override protected void push(LivingEntity foe, Vec3 way) { Inheritance.throwOff(foe, way.scale(0.7)); }
        @Override protected void drawTurned(ServerPlayer p, Vec3 at, Vec3 from) { by = p; f.drawTurned(p, at, from); }
        @Override protected void drawSlipped(ServerPlayer p) { by = p; }
        @Override public float whole() { return f.e.damage.effective() * COPY_SHARE; }
        @Override protected float stanceBack() { return 0; }
        @Override protected boolean steady() { return home >= 0; }
        @Override protected void breakOpen() { shatter(this, true); }

        /** Whoever it stepped out for while they can fight; then whoever has fewest of him on them. */
        private @Nullable ServerPlayer prey() {
            List<ServerPlayer> fighters = fighters();
            if (prey != null && prey.isAlive() && fighters.contains(prey)) return prey;
            return prey = InheritanceCopies.spare(f, this);
        }

        void tick() {
            ticks++;
            if (home >= 0) { goHome(); return; }
            if (++age <= STEPS_OUT) {
                // Out of him, already turned to whoever it is for.
                float k = Beats.ease(Beats.Ease.SMOOTH, age / (float) STEPS_OUT);
                Vec3 at = from.lerp(to, k);
                place(new Vec3(at.x, Math.max(at.y, stand(at.x, at.y + 0.6, at.z) - 0.01), at.z));
                face(flat((prey == null ? to : prey.position()).subtract(from)));
                return;
            }
            if (body.getY() < anchor().y - 9) { home(); return; }
            if (!cuts.isEmpty()) {
                body.getNavigation().stop();
                castAge++;
                tickCuts();
                if (self.isRemoved() || cuts.isEmpty() || castAge < cuts.getLast().lands()) return;
                clearCuts();
                recover = recovering = RECOVER;
                rest = copyRests(level.random);
                fresh();
                return;
            }
            if (age >= COPIES_STAY) { home(); return; }
            ServerPlayer t = prey();
            if (recover > 0) { still(); if (--recover == RECOVER - 6) pose(Swing.SPENT); return; }
            if (t == null || f.e.still) { still(); pose(Swing.PROWL); return; }
            pose(Swing.PROWL);
            circle(t, COPY_KEEPS, 0.1, COPY_RUNS);
            if (--rest > 0) return;
            double d = t.distanceTo(body);
            boolean level = Math.abs(t.getY() - body.getY()) < 2.6, far = d > 7 && d <= 16 && t.getY() - body.getY() < 7;
            if (!far && !(d <= 6.5 && level)) { rest = 4; return; }
            focus = t;
            castAge = 0;
            cuts = copyString(turn++, far);
            f.went(t);
            begin(cuts.getFirst(), true);
        }

        /** Its time is up, or he calls it: it runs back into him. */
        void home() {
            if (home >= 0) return;
            clearCuts();
            SetPiecePayload.send(level, Piece.INHERIT_CANCEL, body.position(), body.position(), 1, self);
            home = 0;
            goFrom = body.position();
            body.getNavigation().stop();
            body.setNoGravity(true);
            pose(Swing.VANISH);
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_COPY, goFrom, f.body.position(), 1, null, 0, 3);
            sound(goFrom, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.6F);
        }
        private Vec3 goFrom = Vec3.ZERO;
        private void goHome() {
            float k = Beats.ease(Beats.Ease.DRIVE, ++home / (float) FOLDS);
            place(goFrom.lerp(f.body.position(), k));
            face(flat(f.body.position().subtract(goFrom)));
            if (home < FOLDS) return;
            over(this);
            f.cameHome++;
            if (f.broken <= 0 && f.changing < 0) { f.stance = Math.max(0, f.stance - COPY_MENDS); f.showStance(f.stance); }
            sound(f.body.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, 1.4F);
        }
    }

    // ------------------------------------------------------------------
    // The move
    // ------------------------------------------------------------------

    /** He plants himself and splits: where each will step out is marked on the ground, and a charged blow stops all of it. */
    static final InheritanceMoves.Move SPLIT_MOVE = new InheritanceMoves.Move("copies", 1, SPLIT, COPIES_AGAIN, true, false, true,
            (f, t, d) -> !f.copies.isEmpty() || f.ticks < COPIES_FROM || f.ending >= 0 ? 0 : 24,
            (f, t) -> {
                if (!f.copies.isEmpty()) return false;
                f.swing(Swing.COMMAND, SPLIT);
                f.mark = f.body.position();
                f.ways = ways(f);
                for (Way way : f.ways) {
                    Vec3 at = way.to;
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, at, f.mark, SPLIT / 20F, f.sylar, 0, 0);
                    Telegraphs.circle(f.level, at, 1, SPLIT);
                }
                f.sound(f.mark, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.8F, 0.6F);
                f.sound(f.mark, SoundEvents.BELL_RESONATE, 1.3F, 0.7F);
                f.warnOnce("copies");
                return true;
            },
            f -> { f.still(); f.turn(f.focus, 10); },
            InheritanceCopies::split);

    /** Whom each of them is for: everybody but the one he is on himself, whoever he has left alone longest first; then round again. */
    private static List<ServerPlayer> preys(Inheritance f) {
        List<ServerPlayer> out = new ArrayList<>(f.fighters());
        out.sort(java.util.Comparator.comparingInt((ServerPlayer p) -> f.neglected(p)).reversed());
        if (f.focus != null && out.remove(f.focus)) out.addLast(f.focus);
        return out;
    }

    /** Where one of them steps out, and whom it is for. */
    record Way(Vec3 to, @Nullable ServerPlayer prey) {}

    /** Each toward whoever it is for, and never two on one spot. Asked as he begins: they step out where that was marked, wherever anyone has run to since. */
    private static List<Way> ways(Inheritance f) {
        List<ServerPlayer> preys = preys(f);
        List<Way> out = new ArrayList<>();
        Vec3 me = f.body.position();
        int n = copies(f.e.phase, preys.size());
        for (int i = 0; i < n; i++) {
            Vec3 toward = preys.isEmpty() ? me.add(f.facing) : preys.get(i % preys.size()).position(), at = me;
            for (int side = 0; side < 8; side++) {
                Vec3 way = stepsOut(me, toward).subtract(me).yRot((float) ((side + 1) / 2 * (side % 2 == 0 ? 1 : -1) * Math.PI / 4));
                at = f.safe(f.floor(me.add(way)));
                Vec3 here = at;
                if (at.distanceTo(me) > 1.5 && out.stream().noneMatch(o -> o.to.distanceTo(here) < 2)) break;
            }
            out.add(new Way(at, preys.isEmpty() ? null : preys.get(i % preys.size())));
        }
        return out;
    }

    private static void split(Inheritance f) {
        f.cameHome = 0;
        Vec3 me = f.body.position();
        for (Way way : f.ways) {
            SylarEntity body = ModEntities.SYLAR.get().create(f.level);
            if (body == null) continue;
            body.moveTo(me.x, me.y, me.z, f.body.getYRot(), 0);
            body.beginCopy(f.e.phase);
            if (!f.level.addFreshEntity(body)) continue;
            Copy copy = new Copy(f, body, me, way.to, way.prey);
            f.copies.add(copy);
            copy.swing(Swing.PROWL, 0);
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, me, copy.to, 1, body, 0, 1);
        }
        f.sound(me, SoundEvents.GLASS_BREAK, 1.4F, 0.6F);
        f.sound(me, SoundEvents.ENDER_DRAGON_FLAP, 1.4F, 1.5F);
        f.sayOnce("copies");
        f.warnOnce("copies_out");
        // He lets them go first.
        f.rest = Math.max(f.rest, STEPS_OUT + 10);
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    static void tick(Inheritance f) {
        if (f.copies.isEmpty()) return;
        // An Ability Dampener takes the gift; a change, a fall or his last word takes all of him.
        if (f.dampened() || f.changing >= 0 || f.ending >= 0) { gone(f); return; }
        for (Copy c : List.copyOf(f.copies)) {
            if (c.self.isRemoved()) { over(c); continue; }
            if (Dampening.dampened(c.self)) { shatter(c, false); continue; }
            if (com.jayptucker.heroesevolved.time.TemporalMobTime.advances(c.self)) c.tick();
        }
    }

    static @Nullable Copy of(Inheritance f, Entity body) {
        for (Copy c : f.copies) if (c.self == body) return c;
        return null;
    }

    /** Whoever has fewest of them on them, him included. */
    private static @Nullable ServerPlayer spare(Inheritance f, Copy but) {
        ServerPlayer out = null;
        int least = Integer.MAX_VALUE;
        for (ServerPlayer p : f.fighters()) {
            int on = f.focus == p ? 1 : 0;
            for (Copy c : f.copies) if (c != but && c.prey == p) on++;
            if (on < least) { least = on; out = p; }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // What lands on them
    // ------------------------------------------------------------------

    static boolean hit(Copy c, DamageSource source, float amount) {
        Inheritance f = c.f;
        if (!Float.isFinite(amount) || amount <= 0 || c.home >= 0 || f.e.stage != EndBattle.SYLAR) return false;
        if (BossGear.unstoppable(source)) { shatter(c, false); return true; }
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING)) return false;
        if (source.getEntity() instanceof ServerPlayer p) {
            if (!f.e.fighters().contains(p)) return false;
            c.by = p;
        }
        // The same hide he has: plain steel wears it at half, a power that opens things faster.
        float factor = source.getEntity() == null ? BossLocks.PLAIN : BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
        if (factor <= 0) return false;
        f.level.broadcastDamageEvent(c.self, source);
        c.sound(c.self.position(), SoundEvents.RAVAGER_HURT, 0.6F, 1.5F);
        c.wear(Math.min(COPY_CAP, amount * factor / c.whole()));
        return true;
    }

    /** An aimed power reached one. */
    static void answered(Copy c, ServerPlayer player, BossLocks.Key key) {
        if (c.home >= 0) return;
        c.by = player;
        c.wear(key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED);
    }

    /** One of them breaks. {@code costs}: somebody broke it, so he pays; the last of them, if nobody let one home, staggers him. */
    static void shatter(Copy c, boolean costs) {
        Inheritance f = c.f;
        if (!f.copies.contains(c)) return;
        over(c);
        Vec3 chest = c.self.position().add(0, 1.2, 0);
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, chest, costs ? f.body.position().add(0, 1.3, 0) : chest.add(c.facing), 1, null, 0, 2);
        f.sound(chest, SoundEvents.GLASS_BREAK, 1.6F, 0.8F);
        f.sound(chest, SoundEvents.SHIELD_BREAK, 1, 1.4F);
        if (!costs) return;
        CameraShakePayload.sendAround(f.level, chest, 14, 0.35F, 7);
        f.e.roomDamage(COPY_COSTS, c.by);
        // (That may have been the last of him.)
        if (f.e.stage != EndBattle.SYLAR || f.changing >= 0) return;
        boolean last = f.copies.isEmpty() && f.cameHome == 0;
        f.wear(COPY_WEARS);
        if (last && f.broken <= 0 && f.undoing < 0 && f.falling < 0 && f.aloft < 0 && f.cocoon < 0 && f.held == null) { f.stagger(COPIES_REEL); f.sayOnce("copies_broken"); }
    }

    /** Its body goes, and with the last of them he starts to be able to do it again. */
    private static void over(Copy c) {
        Inheritance f = c.f;
        if (!f.copies.remove(c)) return;
        SetPiecePayload.send(f.level, Piece.INHERIT_CANCEL, c.self.position(), c.self.position(), 1, c.self);
        c.self.discard();
        if (f.copies.isEmpty()) f.ready.put(SPLIT_MOVE.id(), f.ticks + COPIES_AGAIN);
    }

    /** All of them at once, and it costs him nothing: his guard broke, he changes, or it is over. */
    static void gone(Inheritance f) { for (Copy c : List.copyOf(f.copies)) shatter(c, false); }

    /** For the console: how worn each is, and whom it is on. */
    static String status(Inheritance f) {
        List<String> out = new ArrayList<>();
        for (Copy c : f.copies) out.add(String.format(Locale.ROOT, "%s %.0f%%", c.prey == null ? "nobody" : c.prey.getScoreboardName(), 100 * (1 - c.stance)));
        return String.join(", ", out);
    }
}
