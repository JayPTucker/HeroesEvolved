package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Sheathe: every shard flies home at once, through whatever is between it and you, and the seams it held slam shut on what
 * stands in them. Each foe one goes through closes a crack. Held, they hang first and strike one foe from every side.
 */
public final class Sheathe {
    private static final double THROUGH = 3.2, SLAM = 3.5;

    private Sheathe() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Call.class) != null || Casts.running(p, Hang.class) != null) return false;
        switch (how) {
            case AIR -> leap(p);
            case SPRINT -> { sheathed(p); pose(p, ArmPose.WW_SHEATHE_ON, 14); Casts.start(new Ahead(p)); }
            case SNEAK -> {
                Seams.Seam one = Seams.looked(p, 64, null);
                if (one == null || one.shard < 0) { say(p, "worldwalking.heroesevolved.no_seam"); return false; }
                pose(p, ArmPose.WW_SHEATHE_ONE, 12);
                home(p, List.of(one), new HashSet<>(), null, false);
            }
            case DODGE -> {
                LivingEntity foe = Press.evaded(p);
                pose(p, ArmPose.WW_SHEATHE, 14); sheathed(p);
                home(p, Seams.of(p), new HashSet<>(), foe, true);
                if (foe != null) StepAside.pieces(p, foe, 3);
            }
            default -> Casts.start(new Call(p));
        }
        return true;
    }

    /** The call: the arm goes out and every shard turns to it. Let go they come; held they hang. */
    private static final class Call extends Casts.Cast {
        Call(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            pose(p, ArmPose.WW_SHEATHE, 16);
            sound(p, p.position(), SoundEvents.TRIDENT_RETURN, 1, 1.3F);
        }
        @Override protected boolean tick() {
            if (age < 2) return true;
            if (Press.held(p, Move.SHEATHE.key)) {
                if (age < Press.HOLD) return true;
                Casts.start(new Hang(p));
                return false;
            }
            List<Seams.Seam> out = Seams.of(p);
            sheathed(p);
            if (out.isEmpty()) ring(p); else home(p, out, new HashSet<>(), null, true);
            return false;
        }
    }

    /** Every one of {@code seams} shuts and its shard comes home through what is in the way, {@code first} before all. */
    static void home(ServerPlayer p, List<Seams.Seam> seams, Set<UUID> struck, LivingEntity first, boolean again) {
        List<Vec3[]> hung = new ArrayList<>();
        WorldwalkingNodes.crossing(p, seams);
        for (Seams.Seam s : seams) {
            Vec3 from = s.pin();
            slam(p, s, struck);
            hung.add(new Vec3[]{s.at(), s.along, new Vec3(s.length, s.width, 0)});
            if (s.shard < 0) continue;
            fly(p, from, s.shard, struck, first);
        }
        if (again && WorldwalkingNodes.twice(p)) WorldwalkingNodes.twiceHome(p, hung);
        shake(p, p.position(), 8, .12F, 4);
    }

    /** A shard's way home: hits land as it passes, on the drawing's clock. */
    static void fly(ServerPlayer p, Vec3 from, int shard, Set<UUID> struck, LivingEntity first) {
        show(p, Piece.WW_HOME, from, first == null ? from : Casts.centre(first), 1, p, HOME_TICKS);
        Casts.start(new Casts.Cast(p, NewPowers.WORLDWALKING) {
            private Vec3 was = from;
            private final Set<UUID> mine = new HashSet<>();
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                Vec3 heart = Shards.heart(p);
                double k = Math.min(1, age / (double) HOME_TICKS);
                Vec3 now = path(from, first == null ? null : Casts.centre(first), heart, k * k * (3 - 2 * k));
                along(p, was, now, struck, mine);
                was = now;
                return age < HOME_TICKS;
            }
            @Override protected void end() {
                SHARDS.home(p, shard);
                if (!over() || p.isAlive()) sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_HIT, .7F, 1.1F + p.getRandom().nextFloat() * .5F);
            }
        });
    }
    /** Where a shard is at {@code k} of its way home (the art draws the same): straight, or bent through a foe first. */
    public static Vec3 path(Vec3 from, Vec3 through, Vec3 home, double k) {
        if (through == null) { Vec3 mid = from.lerp(home, .5).add(0, .35 + .05 * from.distanceTo(home), 0); return from.scale((1 - k) * (1 - k)).add(mid.scale(2 * k * (1 - k))).add(home.scale(k * k)); }
        return k < .5 ? from.lerp(through, k * 2) : through.lerp(home, k * 2 - 1);
    }

    private static void along(ServerPlayer p, Vec3 a, Vec3 b, Set<UUID> struck, Set<UUID> mine) {
        for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), a.distanceTo(b) * .5 + HOME_WIDTH + 1)) {
            if (mine.contains(t.getUUID()) || t.getBoundingBox().inflate(HOME_WIDTH * .5).clip(a, b).isEmpty() && !t.getBoundingBox().inflate(HOME_WIDTH * .5).contains(a)) continue;
            mine.add(t.getUUID());
            // Many shards through one body: each after the first does less.
            strike(p, t, damage(p, struck.add(t.getUUID()) ? THROUGH : THROUGH * .4), a);
            SHARDS.mend(p);
            WorldwalkingNodes.drag(p, t);
        }
    }

    /** A seam slams shut: whoever stands in it is cut by its edges. */
    static void slam(ServerPlayer p, Seams.Seam s, Set<UUID> struck) {
        Vec3 at = s.at();
        Seams.shut(s, true);
        for (LivingEntity t : StyleHits.foes(p, at, s.length * .5 + UNDERTOW)) {
            double near = s.distance(Casts.centre(t)) - t.getBbWidth() * .5;
            if (near <= SLAM_REACH || s.on == t) { strike(p, t, damage(p, struck.add(t.getUUID()) ? SLAM : SLAM * .4), at); SHARDS.mend(p); }
            else if (near <= UNDERTOW && has(p, "undertow")) Casts.move(t, at.subtract(Casts.centre(t)).multiply(1, 0, 1).normalize().scale(.75).add(0, .28, 0));
        }
        sound(p, at, SoundEvents.GLASS_BREAK, .8F, .7F);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .6F);
    }

    /** One that ran out its time: it closes softly and its shard drifts home, hurting nobody. */
    static void fade(Seams.Seam s) {
        ServerPlayer p = s.owner;
        Vec3 from = s.pin();
        Seams.shut(s, false);
        if (s.shard < 0) return;
        show(p, Piece.WW_HOME, from, from, .8, p, HOME_TICKS * 2);
        Casts.start(new Casts.Cast(p, NewPowers.WORLDWALKING) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() { return age < HOME_TICKS * 2; }
            @Override protected void end() { SHARDS.home(p, s.shard); }
        });
    }

    /** With none out, the ones at home leave you, turn once round you and are back. */
    private static void ring(ServerPlayer p) {
        show(p, Piece.WW_RING, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 2.6, p, 10);
        Casts.start(later(p, 4, () -> { for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 2.9)) { strike(p, t, damage(p, 2.5), p.position().add(0, 1, 0)); SHARDS.mend(p); } }));
    }

    /** Held: they come out of their seams and hang, all pointing at the foe you look at, then strike it from every side. */
    static final class Hang extends Casts.Cast {
        private final List<Vec3> from = new ArrayList<>();
        private final List<Integer> shard = new ArrayList<>();
        private LivingEntity foe;
        private final Set<UUID> struck = new HashSet<>();
        private int loosed;
        Hang(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            flag(p, HANGING, true);
            pose(p, ArmPose.WW_SHEATHE_HANG, 60);
            for (Seams.Seam s : Seams.of(p)) { if (s.shard >= 0) { from.add(s.pin()); shard.add(s.shard); } slam(p, s, struck); }
            struck.clear();
            // The rest of the blade joins them, out of the body.
            int most = SHARDS.count(p);
            for (int i = 0; i < most && from.size() < most; i++) if (!shard.contains(i)) { from.add(null); shard.add(i); }
            SHARDS.allOut(p);
            foe = StyleHits.aimed(p, 32, 1.6);
            sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .5F, 1.9F);
            aimAll();
        }
        /** Where shard {@code i} of {@code n} hangs: round the foe, or round you with nobody there. */
        private Vec3 place(int i, int n) {
            Vec3 mid = foe != null ? Casts.centre(foe) : p.getEyePosition().add(p.getLookAngle().scale(4));
            double a = Math.PI * 2 * i / n + .4, r = foe != null ? Math.max(2.4, foe.getBbWidth() + 1.9) : 1.8;
            return mid.add(Math.cos(a) * r, .5 + .9 * ((i * 5) % 3 - .4), Math.sin(a) * r);
        }
        private void aimAll() {
            for (int i = 0; i < from.size(); i++) {
                Vec3 start = from.get(i) == null ? Shards.heart(p) : from.get(i), at = place(i, from.size());
                show(p, Piece.WW_HANG, start, at, 1, foe, i);
                from.set(i, at);
            }
        }
        @Override protected boolean tick() {
            if (loosed > 0) return age < loosed + 4;
            if (age < HANG_TICKS || Press.held(p, Move.SHEATHE.key) && age < 50) return true;
            loosed = age;
            Vec3 mid = foe != null && foe.isAlive() ? Casts.centre(foe) : aim(p, 14);
            for (int i = 0; i < from.size(); i++) {
                Vec3 a = from.get(i), b = foe != null && foe.isAlive() ? Casts.centre(foe) : mid;
                show(p, Piece.WW_STRIKE, a, b, 1, p, i);
                int k = i;
                Casts.start(later(p, 1 + i % 3, () -> { if (foe != null && foe.isAlive()) strike(p, foe, damage(p, k == 0 ? 5 : 2.4), a); }));
                Casts.start(later(p, 4 + i % 3, () -> fly(p, b, shard.get(k), struck, null)));
            }
            pose(p, ArmPose.WW_SHEATHE, 14);
            sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), 1, 1.4F);
            return true;
        }
        @Override protected void end() {
            flag(p, HANGING, false);
            if (loosed == 0) SHARDS.allHome(p);
        }
    }

    /** In the air: they gather under your feet and throw you up. */
    private static void leap(ServerPlayer p) {
        pose(p, ArmPose.WW_LEAP, 14);
        List<Seams.Seam> out = Seams.of(p);
        Set<UUID> struck = new HashSet<>();
        for (Seams.Seam s : out) { Vec3 from = s.pin(); slam(p, s, struck); if (s.shard >= 0) fly(p, from, s.shard, struck, null); }
        show(p, Piece.WW_GATHER, p.position(), p.position().add(0, 1, 0), 1, p, Math.max(3, SHARDS.count(p)));
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .8F, 1.4F);
        Casts.start(later(p, 2, () -> {
            Vec3 v = p.getDeltaMovement();
            // Eight blocks up.
            Casts.launch(p, new Vec3(v.x * 1.1, 1.18, v.z * 1.1));
            for (LivingEntity t : StyleHits.foes(p, p.position(), 2.4)) strike(p, t, damage(p, 3), p.position());
        }));
    }

    /** Sprinting: they fly past you and on, clearing the way ahead, then come back. */
    private static final class Ahead extends Casts.Cast {
        private final Vec3 way = p.getLookAngle().multiply(1, .5, 1).normalize();
        private final Set<UUID> struck = new HashSet<>();
        Ahead(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            for (Seams.Seam s : Seams.of(p)) slam(p, s, struck);
            show(p, Piece.WW_AHEAD, p.getEyePosition().add(0, -.4, 0), p.getEyePosition().add(0, -.4, 0).add(way.scale(12)), 1, p, SHARDS.count(p));
            SHARDS.allOut(p);
            sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), 1, 1.2F);
        }
        @Override protected boolean tick() {
            // Six ticks out, eight back.
            if (age <= 6) {
                Vec3 mid = p.getEyePosition().add(0, -.4, 0).add(way.scale(age * 2 - 1));
                for (LivingEntity t : StyleHits.foes(p, mid, 2.2)) if (struck.add(t.getUUID())) { strike(p, t, damage(p, 4.5), p.getEyePosition()); Casts.move(t, StyleHits.right(way).scale((t.getId() & 1) == 0 ? .7 : -.7).add(0, .25, 0)); SHARDS.mend(p); }
                WorldwalkingNodes.split(p, mid, 2);
            }
            return age < 14;
        }
        @Override protected void end() { SHARDS.allHome(p); }
    }
}
