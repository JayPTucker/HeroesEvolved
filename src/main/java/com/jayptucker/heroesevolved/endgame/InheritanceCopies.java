package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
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
 * More of Him (the user, December 23, 2026: Sylar "should be able to clone himself and have multiple clones", "with the
 * Space-Time ability now that he figured out how it works"): since the way back he knows that a second can be gone back to
 * (time/wayback/WayBackButterfly), so he fights in several at once. He flickers between the places he means to stand in,
 * faster and faster, a clock turning on the ground in each, until he is in all of them; and one of him is for each of the
 * others, so nobody stands off while a friend fights him. The first time, all of them stop to laugh at you together.
 * <p>
 * While he flickers his copies' bodies are only places: he is in one or another of them ({@link InheritanceGeometry#there}),
 * and whatever reaches the one he is in reaches him ({@link #whole}). Once he is in all of them each copy is a small
 * {@link Duel} of its own on a body of its own: the same marks, the same shields and dodges, shorter strings, half the harm. It is solid and looks like him, with one thing missing: the Dragon's light, along his claws and tail and in his chest. What happens to one
 * happens to him, as the Duplication kit has it (docs/duplication.md): a broken copy costs him health and guard, and breaking
 * the last of a splitting that nobody let home staggers him; one that is left alone goes back into him and mends his guard.
 * He can be stopped at it (a charged blow where he is as he flickers, an Ability Dampener), and they are gone when his guard breaks.
 */
final class InheritanceCopies {
    private InheritanceCopies() {}

    /** One of them. Its guard is all it has: worn through, it breaks. */
    static final class Copy extends Duel {
        final Inheritance f;
        final SylarEntity self;
        final Vec3 to;
        @Nullable ServerPlayer prey;
        /** Whether it is a copy yet, or still only one of the places he flickers between, and which (0 is his own). */
        boolean whole;
        final int place;
        /** Ticks since it was one; into going home, or -1; how many strings it has made; its rest between them. */
        int age, home = -1, turn, rest = COPIES_WAIT;
        /** Who struck it last. */
        @Nullable ServerPlayer by;
        private Swing shown = Swing.NONE;

        Copy(Inheritance f, SylarEntity self, Way way, int place) {
            super(f.level, self);
            this.f = f; this.self = self; this.to = way.to; this.prey = way.prey; this.place = place;
        }

        @Override public List<ServerPlayer> fighters() { return f.fighters(); }
        @Override protected List<ServerPlayer> prefers(List<ServerPlayer> fighters) { return self.unbound().prefers(fighters); }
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
        @Override public void harm(LivingEntity foe, float damage, boolean heavy) { f.harm(foe, damage * copyDamage(fighters().size()), false); }
        @Override protected void push(LivingEntity foe, Vec3 way) { Inheritance.throwOff(foe, way.scale(0.7)); }
        @Override protected void drawTurned(ServerPlayer p, Vec3 at, Vec3 from) { by = p; f.drawTurned(p, at, from); }
        @Override protected void drawSlipped(ServerPlayer p) { by = p; }
        @Override public float whole() { return f.e.damage.effective() * COPY_SHARE; }
        @Override protected float stanceBack() { return 0; }
        @Override protected boolean steady() { return home >= 0; }
        @Override protected void breakOpen() { shatter(this, true); }

        /** Whoever it is for while they can fight; then whoever has fewest of him on them. */
        private @Nullable ServerPlayer prey() {
            List<ServerPlayer> fighters = fighters();
            if (prey != null && prey.isAlive() && fighters.contains(prey)) return prey;
            return prey = InheritanceCopies.spare(f, this);
        }

        void tick() {
            ticks++;
            // (Only somewhere he is, now and then: it turns to whoever it is for, and nothing moves it off its clock.)
            if (!whole) { place(to); turn(prey, 14); return; }
            if (home >= 0) { goHome(); return; }
            age++;
            if (f.mocking > 0) { still(); return; }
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

    /** He plants himself and splits: a clock on the ground marks each place, he flickers round them, and a charged blow where he is stops all of it. */
    static final InheritanceMoves.Move SPLIT_MOVE = new InheritanceMoves.Move("copies", 1, SPLIT, COPIES_AGAIN, true, false, true,
            (f, t, d) -> !f.copies.isEmpty() || f.ticks < COPIES_FROM || f.ending >= 0 ? 0 : 24,
            (f, t) -> {
                if (!f.copies.isEmpty()) return false;
                f.mark = f.body.position();
                f.ways = ways(f);
                int places = f.ways.size() + 1;
                f.swing(Swing.FLICKER, EVERYWHERE);
                f.sylar.flickers(0, places);
                clock(f, f.mark, 0, places);
                for (Way way : f.ways) {
                    SylarEntity body = ModEntities.SYLAR.get().create(f.level);
                    if (body == null) continue;
                    Copy copy = new Copy(f, body, way, f.copies.size() + 1);
                    body.moveTo(way.to.x, way.to.y, way.to.z, f.body.getYRot(), 0);
                    body.beginCopy(f.e.phase);
                    body.flickers(copy.place, places);
                    copy.face(flat((way.prey == null ? way.to : way.prey.position()).subtract(way.prey == null ? f.mark : way.to)));
                    copy.swing(Swing.FLICKER, EVERYWHERE);
                    if (!f.level.addFreshEntity(body)) continue;
                    f.copies.add(copy);
                    clock(f, way.to, copy.place, places);
                }
                if (f.copies.isEmpty()) { f.sylar.flickers(0, 0); return false; }
                f.sound(f.mark, ModSounds.TIME_SLOW_STOP.get(), 1.6F, 0.7F);
                f.sound(f.mark, SoundEvents.BELL_RESONATE, 1.3F, 0.7F);
                f.warnOnce("copies");
                return true;
            },
            f -> {
                f.still();
                f.turn(f.focus, 10);
                // Each time he is somewhere else: a clock's tick there, higher as they come faster.
                int moves = moves(f.castAge), places = f.copies.size() + 1;
                if (f.castAge == EVERYWHERE) for (int i = 0; i < places; i++) f.sound(spot(f, i), ModSounds.TIME_BLINK.get(), 0.9F, 0.8F + 0.06F * i);
                else if (f.castAge < EVERYWHERE && f.castAge == comes(moves)) {
                    f.sound(spot(f, moves % places), SoundEvents.UI_BUTTON_CLICK.value(), 1.1F, 1 + 0.07F * moves);
                    f.sound(spot(f, moves % places), SoundEvents.AMETHYST_BLOCK_HIT, 1.3F, 0.6F + 0.06F * moves);
                }
            },
            InheritanceCopies::split);

    /** The Space-Time clock on the ground at place {@code place}: it turns until he has split, and runs down after. */
    private static void clock(Inheritance f, Vec3 at, int place, int places) {
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, at, f.mark, 1, f.sylar, 0, place << 4 | places << 8 | (f.told("say.copies") ? 1 << 12 : 0));
    }
    private static Vec3 spot(Inheritance f, int place) { return place == 0 ? f.body.position() : f.copies.get(place - 1).to; }

    /** Whom each of them is for: everybody but the one he is on himself, whoever he has left alone longest first; then round again. */
    private static List<ServerPlayer> preys(Inheritance f) {
        List<ServerPlayer> out = new ArrayList<>(f.fighters());
        out.sort(java.util.Comparator.comparingInt((ServerPlayer p) -> f.neglected(p)).reversed());
        if (f.focus != null && out.remove(f.focus)) out.addLast(f.focus);
        return out;
    }

    /** Where one of them stands, and whom it is for. */
    record Way(Vec3 to, @Nullable ServerPlayer prey) {}

    /** Each toward whoever it is for, and never two on one spot. Asked as he begins: that is where their clocks are, wherever anyone has run to since. */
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

    /** He is in all of them at once, and stays in all of them. */
    private static void split(Inheritance f) {
        f.cameHome = 0;
        f.sylar.flickers(0, 0);
        // The first time, all of him stop to laugh at you, in one voice. After that they only come.
        boolean mocks = f.tell("say.copies");
        for (Copy c : f.copies) {
            c.whole = true;
            c.self.flickers(0, 0);
            c.fresh();
            if (!mocks) c.swing(Swing.PROWL, 0);
        }
        f.sound(f.body.position(), SoundEvents.GLASS_BREAK, 1.4F, 0.6F);
        f.sound(f.body.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.4F, 1.5F);
        // (What to do about them comes once his line has had its time in the box, which would be over it.)
        f.tellCopiesAt = f.ticks + (mocks ? MOCKS + 30 : 0);
        if (mocks) mock(f); else f.rest = Math.max(f.rest, COPIES_WAIT + 6);
    }

    /**
     * "Remember? Don't step on a butterfly..." (the user's line: he "would mock himself, all three of them at once saying"
     * it): his own words over the way back's last second (WayBackButterfly: "the butterfly effect... you idiot"), thrown at
     * whoever was there. One box with all of his names over it, one gesture on every body, and a heel brought down on one.
     */
    private static void mock(Inheritance f) {
        f.mocking = MOCKS;
        f.holdSwing = f.ticks + MOCKS + 4;
        int all = f.copies.size() + 1;
        f.swing(Swing.MOCK, HEEL);
        butterfly(f, f.sylar);
        for (Copy c : f.copies) { c.swing(Swing.MOCK, HEEL); butterfly(f, c.self); }
        Component name = Component.translatable("endgame.heroesevolved.sylar.all_of_him", all).withStyle(net.minecraft.ChatFormatting.DARK_RED);
        // (The word on how to stop him has had its use, and lies over the box.)
        for (ServerPlayer p : f.party()) p.displayClientMessage(Component.empty(), true);
        for (ServerPlayer p : f.party()) Speech.say(p, f.sylar, name, SylarVoice.VOICE, Component.translatable("endgame.heroesevolved.sylar.say.copies"), false, 96);
    }
    /** One of light comes down in front of {@code body}, under the foot it is about to put down. */
    private static void butterfly(Inheritance f, SylarEntity body) {
        Vec3 to = underfoot(body.position(), Vec3.directionFromRotation(0, body.getYHeadRot()));
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, new Vec3(to.x, f.stand(to.x, to.y + 0.5, to.z), to.z), body.position(), 1, body, 0, 1);
    }

    /** All of them stand there laughing, him too: wide open, if anyone has the nerve. */
    static void tickMock(Inheritance f) {
        f.still();
        int age = MOCKS - --f.mocking;
        List<Vec3> mouths = new ArrayList<>(List.of(f.body.getEyePosition()));
        for (Copy c : f.copies) mouths.add(c.body.getEyePosition());
        // They laugh on the same beat, none of them quite in tune with the next.
        if (age == HEEL + 5 || age == HEEL + 10 || age == HEEL + 15) for (int i = 0; i < mouths.size(); i++) f.sound(mouths.get(i), SoundEvents.WITCH_CELEBRATE, 1.2F, 0.5F + 0.05F * i);
        if (age == HEEL) for (Vec3 at : mouths) {
            f.sound(at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, 1.5F);
            f.sound(at, SoundEvents.DEEPSLATE_BREAK, 1, 0.7F);
        }
        if (f.mocking <= 0) f.rest = 8;
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    static void tick(Inheritance f) {
        if (f.copies.isEmpty()) return;
        // An Ability Dampener takes the gift; a change, a fall or his last word takes all of him.
        if (f.dampened() || f.changing >= 0 || f.ending >= 0) { gone(f); return; }
        if (f.ticks >= f.tellCopiesAt && whole(f)) f.warnOnce("copies_out");
        for (Copy c : List.copyOf(f.copies)) {
            if (c.self.isRemoved()) { over(c); continue; }
            if (Dampening.dampened(c.self)) {
                // (A round for the place he was in is a round for him: none of them is ever made.)
                if (!c.whole) { f.cancel(); f.rest = 10; return; }
                shatter(c, false);
                continue;
            }
            if (com.jayptucker.heroesevolved.time.TemporalMobTime.advances(c.self)) c.tick();
        }
    }

    /** The copy that stands in {@code body}, or null: for him, and for a place he only flickers through. */
    static @Nullable Copy of(Inheritance f, Entity body) {
        for (Copy c : f.copies) if (c.self == body && c.whole) return c;
        return null;
    }
    /** Whether {@code body} is one of the places he flickers through, other than his own. */
    static boolean place(Inheritance f, Entity body) {
        for (Copy c : f.copies) if (c.self == body) return !c.whole;
        return false;
    }
    /** Whether they are copies of him yet, and not only places. */
    static boolean whole(Inheritance f) { return !f.copies.isEmpty() && f.copies.getFirst().whole; }
    /** While he flickers: whether a blow at {@code body} finds him in it. */
    static boolean reaches(Inheritance f, SylarEntity body) {
        return f.casting != SPLIT_MOVE || caught(f.castAge, body.place(), body.places());
    }

    /** Stopped before he was done: he is in one place again, and there never were any others. */
    static void unsplit(Inheritance f) {
        f.sylar.flickers(0, 0);
        for (Copy c : List.copyOf(f.copies)) if (!c.whole) {
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_COPY, c.to, f.body.position(), 1, null, 0, 3);
            over(c);
        }
        f.sound(f.body.position(), SoundEvents.BEACON_DEACTIVATE, 1.2F, 1.5F);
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
        if (f.copies.isEmpty()) f.ready.put(SPLIT_MOVE.id(), f.ticks + Crowd.rest(COPIES_AGAIN, f.fighters().size()));
    }

    /** All of them at once, and it costs him nothing: his guard broke, he changes, or it is over. */
    static void gone(Inheritance f) {
        if (!whole(f) && !f.copies.isEmpty()) f.cancel();
        for (Copy c : List.copyOf(f.copies)) shatter(c, false);
    }

    /** For the console: how worn each is, and whom it is on. */
    static String status(Inheritance f) {
        List<String> out = new ArrayList<>();
        for (Copy c : f.copies) out.add(String.format(Locale.ROOT, "%s %.0f%%", c.prey == null ? "nobody" : c.prey.getScoreboardName(), 100 * (1 - c.stance)));
        return String.join(", ", out);
    }
}
