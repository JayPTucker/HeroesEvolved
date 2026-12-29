package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.network.SpeedTurnPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Full Stop, six ways: they stop, and what's behind them doesn't. Being pulled along costs next to nothing. This is the blow: half of
 * it as it leaves, and the rest from whatever it meets.
 */
final class Stops {
    private Stops() {}

    static boolean press(ServerPlayer p, Press how) {
        Wake w = Wake.of(p);
        return switch (how) {
            case AIR -> drop(p, w);
            case SPRINT -> hairpin(p, w);
            case SNEAK -> ease(p, w);
            case DODGE -> behind(p, w);
            default -> { Casts.start(new Skid(p, w)); yield true; }
        };
    }

    // ---- Everything goes on
    /** What a stop's blow is worth to one body. */
    static float blow(ServerPlayer p) { return WakeGeometry.THROWN + SpeedMoves.tier(p); }
    /**
     * It all goes on: {@code way}, as fast as {@code pace}, worth {@code worth} of a blow each, spread this many degrees to either side.
     * In Perception it only hangs there, till that's over.
     */
    static int go(ServerPlayer p, Wake w, Vec3 way, double pace, double worth, double spread, boolean down) {
        SpeedPartners.stops(p, w, way);
        List<Wake.Caught> gone = w.empty();
        int n = gone.size(), i = 0;
        boolean lump = SpeedMoves.has(p, SpeedSkills.ALL_IN_ONE), fan = SpeedMoves.has(p, SpeedSkills.EVERY_WAY);
        if (fan) spread = Math.max(spread, 40);
        double speed = WakeGeometry.thrown(pace) * (fan ? 1.45 : 1);
        boolean hangs = AdvancedTechniques.perceiving(p);
        SpeedHidden.stopped(p, gone, way);
        for (Wake.Caught c : gone) {
            double k = n < 2 ? 0 : i / (n - 1.0) * 2 - 1;
            Vec3 to = c.turned != null ? c.turned : way.yRot((float) Math.toRadians(-k * spread));
            Vec3 v = down ? to.scale(.25).add(0, -1.7, 0) : to.scale(speed).add(0, .2 + (lump ? 0 : (i % 3) * .06), 0);
            if (hangs) HANGING.add(new Hung(p, c.e, c.e.position(), v, worth));
            else send(p, c.e, v, worth, lump);
            i++;
        }
        if (n > 0 && !hangs) {
            Sparks.SPARKS.sync(p, false);
            SpeedSkills.stopped(p, gone, way, speed);
        }
        return n;
    }
    /** One of them on its way. */
    static void send(ServerPlayer p, Entity e, Vec3 v, double worth, boolean lump) {
        if (!e.isAlive()) return;
        if (e instanceof LivingEntity t) {
            float blow = blow(p) * (float) (worth * Sparks.SPARKS.strength(p));
            StyleHits.hurt(p, t, blow * .5F);
            if (t.isAlive()) fling(p, t, blow, v, lump);
        } else if (e instanceof Projectile shot) Shots.turn(shot, v.normalize(), p);
        else if (e instanceof ItemEntity || e instanceof ExperienceOrb) {
            if (SpeedMoves.has(p, SpeedSkills.LOST_PROPERTY)) SpeedSkills.pocket(p, e); else StyleMotion.push(e, v.scale(.7));
        } else StyleMotion.push(e, v);
    }

    static void fling(ServerPlayer p, LivingEntity t, float blow, Vec3 v) { fling(p, t, blow, v, false); }
    /** Off it goes: {@code blow} for whatever it meets, and for itself, half as much again off a wall. */
    static void fling(ServerPlayer p, LivingEntity t, float blow, Vec3 v, boolean lump) {
        StyleHits.shove(t, v);
        Flung.ALL.removeIf(f -> f.body == t);
        Flung f = new Flung(p, t, blow, v, lump);
        Flung.ALL.add(f);
        // Aside at once: it's a stride behind them and going fast, so by the next tick it can be level with them.
        f.round();
        SpeedMoves.show(p, Piece.WAKE_THROWN, SpeedMoves.middle(t), SpeedMoves.middle(t).add(v), t.getBbWidth() + .4, t);
    }

    /** What's been thrown, till it hits something. */
    static final class Flung {
        static final List<Flung> ALL = new ArrayList<>();
        final ServerPlayer p; final LivingEntity body; final float blow; final boolean lump; final long until; final Set<UUID> struck = new HashSet<>();
        Vec3 was; int skips; final Vec3 way; double aside;
        Flung(ServerPlayer p, LivingEntity body, float blow, Vec3 v, boolean lump) { this.p = p; this.body = body; this.blow = blow; this.lump = lump; was = v; way = v.multiply(1, 0, 1).lengthSqr() < .04 ? null : v.multiply(1, 0, 1).normalize(); until = Wake.now(p) + 34; }
        static void tickAll() { for (Flung f : List.copyOf(ALL)) if (ALL.contains(f) && !f.tick()) ALL.remove(f); }
        private boolean tick() {
            long left = until - Wake.now(p);
            if (!body.isAlive() || body.level() != p.level() || left <= 0 || Wake.caught(body)) return false;
            if (left > 22) round();
            Vec3 now = body.getDeltaMovement();
            double speed = was.length();
            if (left > 32) { was = now.lengthSqr() < was.lengthSqr() * .1 && !body.horizontalCollision ? was : now; if (!body.horizontalCollision) return true; }
            // The wall is the rest of the blow, and half as much again.
            if (body.horizontalCollision && was.horizontalDistance() > .3 || body.verticalCollisionBelow && was.y < -.9) {
                StyleHits.hurt(p, body, blow);
                hits(speed);
                return false;
            }
            if (speed > .3) for (LivingEntity o : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(lump ? .9 : .5), o -> o != body && o != p && Casts.foe(p, o))) {
                if (!struck.add(o.getUUID()) || ALL.stream().anyMatch(f -> f.body == o && f.p == p && Wake.now(p) - (f.until - 34) < 5)) continue;
                StyleHits.hurt(p, o, blow * (lump ? 1.4F : 1));
                StyleHits.shove(o, was.scale(.6).add(0, .22, 0));
                StyleHits.hurt(p, body, blow * .5F);
                hits(speed);
            }
            if (SpeedHidden.skims(p) && skips < 3 && was.y < .05 && body.level().getFluidState(BlockPos.containing(body.position().add(0, -.1, 0))).is(FluidTags.WATER) && now.horizontalDistance() > .25) {
                skips++;
                StyleHits.shove(body, new Vec3(was.x, .34, was.z).multiply(.95, 1, .95));
                StyleHits.hurt(p, body, 2);
                SpeedMoves.show(p, Piece.WAKE_HITS, body.position(), body.position().add(was.multiply(1, 0, 1).normalize()), 1.1, null);
                SpeedMoves.sound(p, body.position(), SoundEvents.PLAYER_SPLASH, .8F, 1.4F);
                return true;
            }
            was = now;
            return !body.onGround() || left > 28;
        }
        /** Past either side of whoever let go of it, never through them, and back on its line once it's by. */
        private void round() {
            if (way == null) return;
            Vec3 side = new Vec3(-way.z, 0, way.x), off = body.position().subtract(p.position());
            double along = off.dot(way) / 4, line = off.dot(side) - aside, hand = lump || Math.abs(line) < .05 && body.getId() % 2 == 0 || line > .05 ? 1 : -1;
            double want = hand * Math.max(0, (.95 + body.getBbWidth() * .5) * Math.exp(-along * along) - Math.abs(line)), by = Math.clamp(want - aside, -.7, .7);
            if (Math.abs(by) < .02) return;
            Vec3 to = SpeedService.swept(body, side.scale(by));
            aside += to.subtract(body.position()).dot(side);
            body.setPos(to); body.hasImpulse = true;
        }
        private void hits(double speed) {
            Sparks.hit(p);
            com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SUPERSPEED_ID, 1);
            SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(body), SpeedMoves.middle(body).add(was.normalize()), 1.1 + speed * .4, null);
            SpeedMoves.sound(p, body.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .65F);
        }
    }

    // ---- In Perception it hangs there, leaning, and can be turned
    static final class Hung {
        final ServerPlayer p; final Entity e; final Vec3 at; Vec3 way; final double worth; final long since;
        Hung(ServerPlayer p, Entity e, Vec3 at, Vec3 way, double worth) { this.p = p; this.e = e; this.at = at; this.way = way; this.worth = worth; since = Wake.now(p); }
    }
    static final List<Hung> HANGING = new ArrayList<>();
    static boolean hangs(Entity e) { for (Hung h : HANGING) if (h.e == e) return true; return false; }
    static int hanging(ServerPlayer p) { return (int) HANGING.stream().filter(h -> h.p == p).count(); }
    static void tickHung() {
        for (Hung h : List.copyOf(HANGING)) {
            if (!h.e.isAlive() || h.e.level() != h.p.level()) { HANGING.remove(h); continue; }
            if (AdvancedTechniques.perceiving(h.p) && Wake.now(h.p) - h.since < 400) {
                h.e.setPos(h.at); h.e.setDeltaMovement(Vec3.ZERO); h.e.resetFallDistance();
                if (h.e instanceof net.minecraft.world.entity.Mob m) { m.setTarget(null); m.getNavigation().stop(); }
                if ((Wake.now(h.p) - h.since) % 10 == 0) SpeedMoves.show(h.p, Piece.WAKE_HANGS, h.e.getBoundingBox().getCenter(), h.e.getBoundingBox().getCenter().add(h.way.normalize().scale(2)), h.e.getBbWidth(), h.e);
                continue;
            }
            HANGING.remove(h);
            send(h.p, h.e, h.way, h.worth, false);
        }
    }
    /** A hand on one of them, and it goes the way they're looking instead. */
    static boolean touch(ServerPlayer p, Entity e) {
        for (Hung h : HANGING) if (h.p == p && h.e == e) {
            Vec3 look = p.getLookAngle();
            h.way = look.scale(h.way.length()).add(0, .12, 0);
            SpeedMoves.pose(p, ArmPose.SPEED_TOUCH, 8);
            SpeedMoves.show(p, Piece.WAKE_HANGS, e.getBoundingBox().getCenter(), e.getBoundingBox().getCenter().add(look.scale(2)), e.getBbWidth(), e);
            SpeedMoves.sound(p, e.position(), SoundEvents.AMETHYST_BLOCK_HIT, .6F, 1.5F);
            return true;
        }
        return false;
    }

    // ---- The six
    /** Side on, a knee down, a hand dragging. Let go of the key and that's it; hold it, and they skid, and it all goes wider. */
    static final class Skid extends SpeedMoves.Hands {
        final Wake w; final Vec3 way; final double pace; final Set<UUID> burnt = new HashSet<>();
        Vec3 last;
        Skid(ServerPlayer p, Wake w) {
            super(p);
            this.w = w; way = w.pace > .15 ? w.way : SpeedMoves.forward(p); pace = Math.max(w.pace, .7); last = p.position();
            SpeedMoves.pose(p, ArmPose.SPEED_STOP, 16);
            SpeedService.brake(p);
            StyleMotion.skid(p, way.scale(Math.min(1.6, pace * .55)), 6);
        }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            boolean on = held(Move.STOP) && age < WakeGeometry.SKID;
            if (on && age == 5) { SpeedMoves.pose(p, ArmPose.SPEED_SKIDDING, WakeGeometry.SKID + 4); StyleMotion.skid(p, way.scale(Math.clamp(pace * .8, .5, 1.6)), WakeGeometry.SKID - 5); }
            if (age >= 5) {
                for (LivingEntity t : SpeedMoves.along(p, last, at, WakeGeometry.SKID_WIDE)) if (burnt.add(t.getUUID()) && !Wake.carries(p, t)) {
                    StyleHits.hurt(p, t, 2 + SpeedMoves.tier(p) * .5F);
                    t.igniteForSeconds(2);
                    StyleHits.shove(t, way.scale(.4).add(0, .2, 0));
                }
                if (age % 3 == 0 && at.distanceToSqr(last) > .01) SpeedMoves.show(p, Piece.WAKE_SKID, last, at, 1, null);
                if (age % 4 == 1) SpeedMoves.sound(p, at, SoundEvents.SAND_BREAK, .8F, .6F);
            }
            if (age % 3 == 0) last = at;
            if (on || age < 2) return true;
            double k = Math.clamp((age - 4) / (double) (WakeGeometry.SKID - 4), 0, 1);
            dead(p, w, way, pace, 1.15 + .35 * k, 6 + 32 * k);
            return false;
        }
    }
    /** There. */
    static void dead(ServerPlayer p, Wake w, Vec3 way, double pace, double worth, double spread) {
        StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
        int n = go(p, w, way, pace, worth, spread, false);
        SpeedService.spent(p);
        // With nothing behind them, it's the air that goes on, and whoever's in front of it.
        if (n == 0) for (LivingEntity t : SpeedMoves.foes(p, p.position().add(way.scale(WakeGeometry.AHEAD * .55)).add(0, 1, 0), WakeGeometry.AHEAD * .6)) {
            StyleHits.hurt(p, t, blow(p) * .5F);
            StyleHits.shove(t, way.scale(.8).add(0, .25, 0));
        }
        SpeedMoves.show(p, Piece.WAKE_STOP, p.position(), p.position().add(way), 1 + n * .12, null);
        SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .9F, 1.1F);
        SpeedMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .6F);
        if (n > 2) Wake.shake(p, p.position(), .2F);
    }
    /** In the air: it all goes straight down, and they hang there and watch. */
    private static boolean drop(ServerPlayer p, Wake w) {
        int n = go(p, w, w.way, Math.max(.9, w.pace), 1.4, 20, true);
        SpeedMoves.pose(p, ArmPose.SPEED_DROP, 20);
        if (n == 0) for (LivingEntity t : SpeedMoves.foes(p, p.position().subtract(0, 3, 0), 3.5)) { StyleHits.hurt(p, t, blow(p) * .5F); StyleHits.shove(t, new Vec3(0, -1, 0)); }
        SpeedMoves.show(p, Piece.WAKE_DOWN, p.position(), p.position().subtract(0, 5, 0), 1 + n * .1, null);
        SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .9F, .8F);
        SpeedService.spent(p);
        Casts.start(new SpeedMoves.Hands(p) {
            @Override protected boolean tick() {
                StyleMotion.push(p, new Vec3(0, .02, 0));
                p.resetFallDistance();
                StyleMotion.cushion(p, 60);
                return age < WakeGeometry.HANGS && !p.onGround();
            }
        });
        return true;
    }
    /** Right round, without stopping, and what was behind them comes round after. */
    private static boolean hairpin(ServerPlayer p, Wake w) {
        Vec3 way = w.way, side = StyleHits.right(way).scale(Turning.side(p));
        List<Wake.Caught> in = w.empty();
        int n = in.size(), i = 0;
        for (Wake.Caught c : in) {
            // The one on the end's going fastest.
            double k = (i++ + 1) / (double) n;
            Vec3 v = way.scale(.9 + .5 * k).add(side.scale(-.5 * k)).scale(WakeGeometry.thrown(w.pace) / 1.6).add(0, .22, 0);
            send(p, c.e, v, 1 + .35 * k, false);
        }
        Vec3 at = p.position();
        for (LivingEntity t : SpeedMoves.foes(p, at.add(way.scale(2.5)), WakeGeometry.WHIP * .8)) if (t.position().subtract(at).dot(way) > -1 && in.stream().noneMatch(c -> c.e == t)) {
            StyleHits.hurt(p, t, blow(p) * .7F);
            StyleHits.shove(t, side.scale(-.7).add(way.scale(.4)).add(0, .28, 0));
        }
        SpeedMoves.pose(p, ArmPose.SPEED_HAIRPIN, 14);
        SpeedMoves.show(p, Piece.WAKE_WHIP, at, at.add(way), Turning.side(p) > 0 ? 1 : 2, null);
        SpeedMoves.sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .5F);
        SpeedMoves.sound(p, at, SoundEvents.FIREWORK_ROCKET_BLAST, .8F, 1.2F);
        SpeedTurnPayload.send(p, p.getYRot() + 180, 4, way.scale(-Math.clamp(w.pace, .6, 1.6)));
        w.way = way.reverse();
        return true;
    }
    /** Ease off, and everybody's put down on their feet. */
    private static boolean ease(ServerPlayer p, Wake w) {
        SpeedMoves.pose(p, ArmPose.SPEED_EASE, 16);
        for (Wake.Caught c : w.in) {
            if (c.e instanceof ItemEntity || c.e instanceof ExperienceOrb) c.e.setPos(p.position().add(0, .3, 0));
            else if (!c.willing && c.e instanceof LivingEntity t) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false), p);
        }
        w.ease();
        SpeedService.spent(p);
        SpeedMoves.show(p, Piece.WAKE_STOP, p.position(), p.position().add(w.way), -1, null);
        SpeedMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, .7F, .8F);
        return true;
    }
    /** Behind whoever swung, and they get the lot. */
    private static boolean behind(ServerPlayer p, Wake w) {
        LivingEntity foe = SpeedMoves.attacker(p, 12);
        if (foe == null) return false;
        Vec3 from = p.position(), to = SpeedMoves.behind(p, foe, 1.8);
        SpeedMoves.dash(p, to, 1.6);
        Vec3 at = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        SpeedMoves.face(p, foe);
        List<Wake.Caught> in = w.empty();
        for (Wake.Caught c : in) if (c.e != foe) send(p, c.e, foe.position().subtract(c.e.position()).normalize().scale(1.2).add(0, .2, 0), 1, false);
        StyleHits.hurt(p, foe, blow(p) + Math.min(6, in.size()) * 1.5F);
        StyleHits.shove(foe, at.scale(.9).add(0, .3, 0));
        SpeedMoves.pose(p, ArmPose.SPEED_BEHIND, 14);
        SpeedMoves.show(p, Piece.WAKE_STOP, p.position(), p.position().add(at), 1 + in.size() * .1, null);
        SpeedMoves.sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .8F);
        return true;
    }

    /** Which side of the way they're going they're leaning to: how they've been turning, or how they're stepping. */
    static final class Turning {
        private Turning() {}
        static double side(ServerPlayer p) {
            Wake w = Wake.of(p);
            Vec3 look = SpeedMoves.forward(p), way = w.way;
            double cross = way.x * look.z - way.z * look.x;
            // Looking left of where they're going is stepping right.
            if (Math.abs(cross) > .12) return cross > 0 ? -1 : 1;
            Vec3 was = w.trail.way(3, way);
            double turn = was.x * way.z - was.z * way.x;
            return Math.abs(turn) > .04 ? turn > 0 ? 1 : -1 : p.tickCount % 2 == 0 ? 1 : -1;
        }
    }
    static void clear() { Flung.ALL.clear(); HANGING.clear(); }
    static void forget(ServerPlayer p) { Flung.ALL.removeIf(f -> f.p == p); HANGING.removeIf(h -> h.p == p); }
}
