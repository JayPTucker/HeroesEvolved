package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Lode Volley: the iron off your own orbit, thrown as spinning blades that come home. Each blade flies the curve
 * {@link AuroraGeometry#lode} that the art draws, strikes who it meets on the tick it is seen to, and turns back; the
 * way home cuts too. Nothing thrown is lost.
 */
public final class LodeVolley {
    public static final double GRIND_DRAIN = 3;

    private LodeVolley() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> down(p);
            case SPRINT -> fan(p);
            case SNEAK -> mine(p);
            case DODGE -> close(p);
            default -> { Casts.stop(p, Grind.class); Casts.start(new Throw(p)); pose(p, ArmPose.AURORA_THROW, 16); }
        }
        return true;
    }

    /** The wind-up: let go in time it throws; still down when a tap would be over, the Lodes close in and grind. */
    private static final class Throw extends Casts.Cast {
        Throw(ServerPlayer p) { super(p, NewPowers.AURORA); }
        @Override protected boolean tick() {
            if (age < VOLLEY_THROW) return true;
            if (Press.held(p, Move.VOLLEY.key)) { if (age < Press.HOLD) return true; Casts.start(new Grind(p)); return false; }
            volley(p, 3);
            return false;
        }
    }

    static void volley(ServerPlayer p, int blades) {
        boolean needles = has(p, "flechettes");
        int n = Lodes.LODES.take(p, blades);
        if (n == 0) { say(p, "aurora.heroesevolved.no_lodes"); return; }
        double range = needles ? FLECHETTE_RANGE : LODE_RANGE;
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        LivingEntity foe = StyleHits.aimed(p, range, needles ? .35 : .7);
        Vec3 end = StyleHits.reach(p, eye, aim, range);
        // True North: with nobody under the aim, a magnetized foe draws them.
        if (foe == null) foe = drawn(p, end);
        for (int i = 0; i < n; i++) {
            double side = i - (n - 1) / 2.0;
            Casts.start(new Blade(p, hand(p).add(StyleHits.right(StyleHits.level(p)).scale(side * .25)), end.add(StyleHits.right(StyleHits.level(p)).scale(side * (needles ? .1 : .5))),
                    foe, needles ? 0 : side == 0 ? .35 : side, needles, needles ? 3.2 : 2.6, 1, i * (needles ? 2 : 1)));
        }
        sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .9F, needles ? 1.8F : 1.3F);
    }

    /** Who a throw is drawn to: near where it lands with Magnetize, and anywhere in reach with True North. */
    private static LivingEntity drawn(ServerPlayer p, Vec3 end) {
        return has(p, "true_north") ? AuroraField.nearestMagnetized(p, p.position(), LODE_RANGE) : AuroraField.nearestMagnetized(p, end, 5);
    }

    /** One Lode in flight. Its curve is fixed when it leaves the hand, toward a foe (who may move) or a point. */
    static final class Blade extends Casts.Cast {
        private static int ids;
        private final Vec3 from, to;
        private final LivingEntity foe;
        private final double bow, damage;
        private final boolean needle;
        private final int id = ids++ & 0xFFFF, wait, lodes;
        private final int flight;
        private final Set<UUID> struck = new HashSet<>();
        private Vec3 at;
        private int home = -1, homeTicks;
        private Vec3 turned;
        private boolean paid;

        Blade(ServerPlayer p, Vec3 from, Vec3 to, LivingEntity foe, double bow, boolean needle, double damage, int lodes, int wait) {
            super(p, NewPowers.AURORA);
            this.from = from; this.to = to; this.foe = foe; this.bow = bow; this.needle = needle; this.damage = damage; this.lodes = lodes; this.wait = wait;
            at = from;
            flight = AuroraGeometry.lodeTicks(from, foe == null ? to : Casts.centre(foe), needle);
            com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(p.serverLevel(), needle ? Piece.AURORA_NEEDLE : Piece.AURORA_LODE, from, foe == null ? to : Casts.centre(foe),
                    (float) flight, foe, wait, seed(id, bow));
        }
        /** The blade's number and its bow in one seed, as the art unpacks them. */
        static int seed(int id, double bow) { return id | (int) Math.round((bow + 8) * 8) << 16; }

        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            int t = age - wait;
            if (t < 0) return true;
            if (home >= 0) return back();
            Vec3 aim = foe != null && foe.isAlive() ? Casts.centre(foe) : to;
            Vec3 next = AuroraGeometry.lode(from, aim, bow, t / (double) flight);
            LivingEntity met = met(at, next);
            if (met != null) {
                double hurt = damage * (AuroraNodes.hot(p, from, next) ? 1.5 : 1);
                // Flechettes find the weak spot: high on the body strikes harder.
                if (needle && next.y > met.getY() + met.getBbHeight() * .72) { hurt *= 1.6; sound(p, next, SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.4F); }
                Casts.hurt(p, met, AuroraField.damage(p, hurt));
                com.jayptucker.heroesevolved.overgrowth.OvergrowthService.cut(p, met);
                if (hurt > damage * 1.45 && !needle) met.igniteForSeconds(3);
                Casts.move(met, next.subtract(at).normalize().scale(needle ? .12 : .28).add(0, .08, 0));
                AuroraField.magnetize(p, met);
                impact(p, Casts.centre(met), next.subtract(at).normalize(), needle ? .6 : .8);
                sound(p, next, SoundEvents.CHAIN_HIT, .9F, 1.5F);
                struck.add(met.getUUID());
                turn(next);
                return true;
            }
            at = next;
            if (t >= flight) { if (!needle) impact(p, at, at.subtract(from).normalize(), .4); turn(at); }
            return true;
        }
        private LivingEntity met(Vec3 a, Vec3 b) {
            Vec3 way = b.subtract(a);
            double length = way.length();
            for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), length * .5 + 2)) {
                if (struck.contains(t.getUUID())) continue;
                var box = t.getBoundingBox().inflate(needle ? .15 : .4);
                if (box.contains(a) || box.contains(b) || box.clip(a, b).isPresent()) return t;
            }
            return null;
        }
        private void turn(Vec3 where) {
            turned = where; home = age;
            homeTicks = AuroraGeometry.lodeTicks(where, p.position(), needle);
            // The Ship's Compass in her hand calls them home twice as fast; the drawing is told the same ticks below.
            if (com.jayptucker.heroesevolved.item.ShipsCompassItem.answers(p)) homeTicks = Math.max(3, homeTicks / 2);
            struck.clear();
            com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(level, Piece.AURORA_LODE_HOME, where, p.position().add(0, 1, 0), (float) homeTicks, p, 0, seed(id, bow));
        }
        private boolean back() {
            int t = age - home;
            Vec3 next = AuroraGeometry.lode(turned, p.position().add(0, 1, 0), -bow * .7, t / (double) homeTicks);
            LivingEntity met = met(at, next);
            if (met != null) {
                struck.add(met.getUUID());
                Casts.hurt(p, met, AuroraField.damage(p, damage * .5));
                AuroraField.magnetize(p, met);
                impact(p, Casts.centre(met), next.subtract(at).normalize(), .5);
            }
            at = next;
            return t < homeTicks;
        }
        @Override protected void end() { if (!paid) { paid = true; Lodes.LODES.returned(p, lodes); } }
    }

    // ---- Held: the grind

    static final class Grind extends Casts.Cast {
        private final Map<UUID, Integer> cut = new HashMap<>();
        private final boolean saw;
        private boolean on;
        Grind(ServerPlayer p) { super(p, NewPowers.AURORA); saw = has(p, "sawring"); }
        @Override protected boolean tick() {
            if (!on) {
                on = true; flag(p, GRINDING, true); flag(p, AuroraService.SAWRING, saw);
                pose(p, saw ? ArmPose.AURORA_SPIN : ArmPose.AURORA_GUARD, 1200);
                sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, 1.8F);
            }
            if (!Press.held(p, Move.VOLLEY.key) || age > 400 || age % 5 == 0 && !OverexertionService.drain(p, GRIND_DRAIN / 4 * (saw ? 1.4 : 1))) return false;
            double radius = saw ? SAWRING_REACH : GRIND;
            Vec3 heart = p.position().add(0, 1, 0);
            for (LivingEntity foe : StyleHits.foes(p, heart, radius + .6)) {
                if (Math.abs(foe.getY() + foe.getBbHeight() * .5 - heart.y) > 2.2 || age - cut.getOrDefault(foe.getUUID(), -100) < (saw ? 7 : 9)) continue;
                cut.put(foe.getUUID(), age);
                Casts.hurt(p, foe, AuroraField.damage(p, saw ? 2.2 : 1.4));
                com.jayptucker.heroesevolved.overgrowth.OvergrowthService.cut(p, foe);
                AuroraField.magnetize(p, foe);
                Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                // The ring turns: it throws whoever touches it round and off.
                Casts.move(foe, StyleHits.right(out).scale(.3).add(out.scale(saw ? .2 : .34)).add(0, .1, 0));
                impact(p, Casts.centre(foe), StyleHits.right(out), .6);
                sound(p, foe.position(), SoundEvents.GRINDSTONE_USE, .6F, 1.7F);
            }
            if (age % 14 == 0) sound(p, heart, SoundEvents.ELYTRA_FLYING, .12F, 2);
            return true;
        }
        private static final double SAWRING_REACH = AuroraGeometry.SAWRING;
        @Override protected void end() { if (on) { flag(p, GRINDING, false); flag(p, AuroraService.SAWRING, false); ArmPosePayload.clear(p); } }
    }

    // ---- The other presses

    /** In the air: five Lodes driven into the ground in a line ahead, each spot ringed before it lands. */
    private static void down(ServerPlayer p) {
        int n = Lodes.LODES.take(p, 5);
        pose(p, ArmPose.AURORA_SLAM, 16);
        Vec3 aim = StyleHits.level(p);
        for (int i = 0; i < n; i++) {
            Vec3 at = StyleOps.ground(p.serverLevel(), p.position().add(aim.scale(1.5 + i * 2.1)).add(0, .5, 0));
            int lands = 9 + i * 2;
            com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(p.serverLevel(), Piece.AURORA_DRIVE, hand(p), at, 1.5F, null, 0, lands);
            Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
                @Override protected boolean loose() { return true; }
                @Override protected boolean tick() {
                    if (age < lands) return true;
                    for (LivingEntity foe : StyleHits.foes(p, at.add(0, .8, 0), 2)) {
                        Casts.hurt(p, foe, AuroraField.damage(p, 3.2));
                        com.jayptucker.heroesevolved.overgrowth.OvergrowthService.cut(p, foe);
                        Casts.move(foe, foe.position().subtract(at).multiply(1, 0, 1).normalize().scale(.25).add(0, .32, 0));
                        AuroraField.magnetize(p, foe);
                    }
                    impact(p, at.add(0, .1, 0), new Vec3(0, -1, 0), 1.1);
                    sound(p, at, SoundEvents.ANVIL_LAND, .35F, 1.7F);
                    Lodes.LODES.returned(p, 1);
                    show(p, Piece.AURORA_HOME, at, p.position(), 1, p);
                    return false;
                }
            });
        }
        if (n > 0) StyleHits.sound(p, SoundEvents.TRIDENT_THROW.value(), 1, .8F);
    }

    /** Sprinting: a fan that clears the way ahead. */
    private static void fan(ServerPlayer p) {
        int n = Lodes.LODES.take(p, 5);
        pose(p, ArmPose.AURORA_CAST, 14);
        Vec3 aim = StyleHits.level(p), from = p.position().add(0, 1.1, 0);
        for (int i = 0; i < n; i++) {
            double a = (i - (n - 1) / 2.0) * .26;
            Vec3 way = aim.yRot((float) a);
            Casts.start(new Blade(p, from, StyleHits.reach(p, from, way, 13), null, a * .8, false, 2.2, 1, 2));
        }
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .6F, 1.7F);
    }

    /** After a dodge: four, point blank, into whoever you slipped. */
    private static void close(ServerPlayer p) {
        LivingEntity foe = target(p, 10, Press.DODGE);
        int n = Lodes.LODES.take(p, 4);
        pose(p, ArmPose.AURORA_THROW, 12);
        Vec3 to = foe != null ? Casts.centre(foe) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 8);
        for (int i = 0; i < n; i++) Casts.start(new Blade(p, hand(p), to, foe, (i - 1.5) * 1.1, false, 2.6, 1, i));
        sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), 1, 1.1F);
    }

    /** Sneaking: three Lodes laid under the ground's skin; the first foe near draws the iron up, and everyone round it in. */
    private static void mine(ServerPlayer p) {
        int n = Lodes.LODES.take(p, 3);
        pose(p, ArmPose.AURORA_ANCHOR, 14);
        Vec3 aim = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 6);
        Vec3 at = StyleOps.ground(p.serverLevel(), aim.add(0, .3, 0));
        java.util.List<Mine> laid = Casts.all(Mine.class).stream().filter(m -> m.p == p).toList();
        if (laid.size() >= 3) laid.getFirst().stop();
        Casts.start(new Mine(p, at, n));
        sound(p, at, SoundEvents.CHAIN_PLACE, .8F, .6F);
    }

    static final class Mine extends Casts.Cast {
        private final Vec3 at; private final int lodes;
        private int sprung = -1;
        Mine(ServerPlayer p, Vec3 at, int lodes) { super(p, NewPowers.AURORA); this.at = at; this.lodes = lodes; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (sprung < 0) {
                if (age % 60 == 1) show(p, Piece.AURORA_MINE, at, at.add(0, 1, 0), 1, null);
                if (age > 14 && !StyleHits.foes(p, at.add(0, .5, 0), 2.6).isEmpty()) {
                    sprung = age;
                    show(p, Piece.AURORA_MINE_BURST, at, at.add(0, 1, 0), 5, null);
                    sound(p, at, SoundEvents.CHAIN_BREAK, 1.2F, .7F);
                }
                return age < 1200;
            }
            int t = age - sprung;
            if (t <= 6) {
                for (LivingEntity foe : StyleHits.foes(p, at.add(0, .5, 0), 5)) Casts.move(foe, at.subtract(foe.position()).multiply(.24, 0, .24).add(0, .06, 0));
                return true;
            }
            for (LivingEntity foe : StyleHits.foes(p, at.add(0, .5, 0), 3)) {
                Casts.hurt(p, foe, AuroraField.damage(p, 2 + 1.4 * lodes));
                com.jayptucker.heroesevolved.overgrowth.OvergrowthService.cut(p, foe);
                Casts.move(foe, new Vec3(0, .55, 0));
                AuroraField.magnetize(p, foe);
                impact(p, Casts.centre(foe), new Vec3(0, 1, 0), 1);
            }
            sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.6F);
            return false;
        }
        @Override protected void end() { Lodes.LODES.returned(p, lodes); if (lodes > 0) show(p, Piece.AURORA_HOME, at, p.position(), lodes, p); }
    }
}
