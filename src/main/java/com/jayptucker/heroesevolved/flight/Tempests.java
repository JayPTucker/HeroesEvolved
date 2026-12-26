package com.jayptucker.heroesevolved.flight;

import static com.jayptucker.heroesevolved.flight.FlightGeometry.*;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.SpeedCyclonePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.TornadoWind;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tempest: the air goes on turning when they've left. One hard turn makes a small one; lap after lap builds one that stands by itself
 * ({@link FlightService#startCyclone}); on a string it goes where they go; flown down through, it goes out flat along the ground; and
 * sneaking it's a column of air that doesn't move at all.
 */
public final class Tempests {
    /** The ring every twister's shape is drawn on, before it's scaled. */
    private static final int HOLDS = 12;
    private static int keys = -1000;
    private Tempests() {}

    static List<Twister> of(ServerPlayer p) { return Casts.all(Twister.class).stream().filter(t -> t.p == p).toList(); }
    /** The biggest thing they've got standing. */
    static Twister nearest(ServerPlayer p, double reach) {
        return of(p).stream().filter(t -> t.at.distanceToSqr(p.position()) < reach * reach).max(Comparator.comparingDouble(t -> t.scale)).orElse(null);
    }

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> { Casts.start(new Down(p)); yield true; }
            case SPRINT -> string(p);
            case SNEAK -> { Casts.start(new Column(p, FlightMoves.ground(p, p.position(), 24))); FlightMoves.pose(p, ArmPose.FLIGHT_CALL, 12); yield true; }
            case DODGE -> wind(p);
            default -> { Casts.start(new Lean(p)); yield true; }
        };
    }
    /** Twins: turning hard the other way with a great one standing splits it. */
    static boolean again(ServerPlayer p) {
        if (!FlightMoves.has(p, FlightNodes.TWINS)) return false;
        Twister big = of(p).stream().filter(t -> t.scale >= .45F && t.left() > 20).findFirst().orElse(null);
        if (big == null) return false;
        big.stop();
        Vec3 side = StyleHits.right(FlightMoves.forward(p));
        for (int s = -1; s <= 1; s += 2) {
            Twister t = new Twister(p, big.at.add(side.scale(2.2 * s)), .36F, 120);
            t.seeks = true; t.age = FORMS; t.fire = big.fire;
            Casts.start(t);
        }
        FlightMoves.pose(p, ArmPose.FLIGHT_CAST, 9);
        FlightMoves.sound(p, big.at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, 1.2F);
        return true;
    }

    /** One hard turn: let go, there's a small one where they turned; still held, they go on lapping it. */
    private static final class Lean extends FlightMoves.Wind {
        Lean(ServerPlayer p) { super(p); FlightMoves.pose(p, ArmPose.FLIGHT_TURN, 10); FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_WHIRL, .8F, 1.3F); }
        @Override protected boolean loose() { return false; }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return true;
            if (held(FlightMoves.Move.TEMPEST)) { FlightService.startCyclone(p); return false; }
            Vec3 at = FlightMoves.ground(p, p.position().add(FlightMoves.forward(p).scale(3)), 16);
            leave(p, at, FlightGeometry.SMALL, FlightGeometry.SMALL_LIFE);
            return false;
        }
    }
    /** Leaves one standing, or (Kite) coming along behind. */
    static Twister leave(ServerPlayer p, Vec3 at, float scale, int life) {
        Twister t = new Twister(p, at, scale, p.level().isThundering() ? life * 3 / 2 : life);
        if (FlightMoves.has(p, FlightNodes.KITE)) { t.behind = FlightGeometry.KITE; t.life = Math.max(t.life, 200); }
        // Three at once is a storm. Four's a mess.
        List<Twister> mine = of(p);
        if (mine.size() >= 3) mine.getFirst().stop();
        return Casts.start(t);
    }
    /** What the laps have built stands by itself now. */
    static void stand(ServerPlayer p, Vec3 at, double built) {
        float scale = (float) (FlightGeometry.SMALL + (FlightGeometry.GREAT - FlightGeometry.SMALL) * Math.clamp(built, 0, 1));
        leave(p, at, scale, (int) (FlightGeometry.SMALL_LIFE + (FlightGeometry.GREAT_LIFE - FlightGeometry.SMALL_LIFE) * Math.clamp(built, 0, 1)));
    }
    private static boolean string(ServerPlayer p) {
        Twister t = nearest(p, 24);
        if (t == null) { t = leave(p, FlightMoves.ground(p, p.position(), 16), FlightGeometry.SMALL, 120); }
        t.behind = Math.max(t.behind, FlightGeometry.STRING);
        t.life = Math.max(t.life, t.age + 120);
        FlightMoves.pose(p, ArmPose.FLIGHT_CALL, 10);
        FlightMoves.sound(p, t.at, SoundEvents.BREEZE_WHIRL, 1, 1);
        return true;
    }
    /** Round whoever swung, until they've had enough. */
    private static boolean wind(ServerPlayer p) {
        LivingEntity foe = FlightMoves.attacker(p, 8);
        if (foe == null) return press(p, Press.TAP);
        Twister t = new Twister(p, FlightMoves.ground(p, foe.position(), 6), FlightGeometry.SMALL * .8F, 50);
        t.on = foe; t.age = FORMS - 4;
        Casts.start(t);
        FlightMoves.pose(p, ArmPose.FLIGHT_CAST, 9);
        FlightMoves.sound(p, foe.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, 1.3F);
        return true;
    }

    /** Has this player a Twister standing within {@code radius} and a bit of {@code at}? */
    public static boolean near(ServerPlayer p, Vec3 at, double radius) {
        for (Twister t : Casts.all(Twister.class)) if (t.p == p && t.at.distanceTo(at) < radius + 2 + t.radius()) return true;
        return false;
    }

    /** Air that's still turning. */
    static final class Twister extends FlightMoves.Wind {
        final int key = keys--; final float scale;
        final Set<UUID> caught = new HashSet<>(), thrown = new HashSet<>();
        final Map<UUID, Integer> since = new HashMap<>();
        Vec3 at; int life; double behind; boolean seeks; LivingEntity on;
        /** It has been through something burning. */
        int fire;
        Twister(ServerPlayer p, Vec3 at, float scale, int life) {
            super(p); this.at = at; this.scale = scale; this.life = life;
            if (keys < -2_000_000) keys = -1000;
        }
        int left() { return life - age; }
        double radius() { return RING * scale; }
        @Override protected boolean tick() {
            if (!level.hasChunkAt(net.minecraft.core.BlockPos.containing(at))) return false;
            move();
            if (age > FORMS) { blow(); if (age % 5 == 0) catchFire(); }
            if (age % (behind > 0 || seeks || on != null ? 3 : 10) == 1) sync(false);
            if (age % 24 == 1) FlightMoves.sound(p, at, SoundEvents.BREEZE_WHIRL, .5F + scale, 1.5F - scale);
            return age < life;
        }
        private void move() {
            Vec3 want = null; double most = .45;
            if (on != null) { if (!on.isAlive() || on.level() != level) { life = age; return; } want = on.position(); most = 1.5; }
            else if (seeks) {
                LivingEntity foe = FlightMoves.foes(p, at.add(0, 1, 0), 16).stream().filter(t -> !thrown.contains(t.getUUID())).min(Comparator.comparingDouble(t -> t.distanceToSqr(at))).orElse(null);
                if (foe != null) want = foe.position();
            } else if (behind > 0) {
                Vec3 way = FlightMoves.flat(Height.heading(p), p.getYRot());
                want = p.position().subtract(way.scale(behind)); most = 1.8;
            }
            if (want == null) return;
            Vec3 step = want.subtract(at).multiply(1, 0, 1);
            if (step.length() > most) step = step.normalize().scale(most);
            Vec3 next = FlightService.ground(level, at.add(step), 4, 12);
            if (next != null) at = new Vec3(next.x, at.y + (next.y - at.y) * .4, next.z);
        }
        private void catchFire() {
            // Fire Season: it takes the fire up with it.
            var block = net.minecraft.core.BlockPos.containing(at);
            boolean lit = false;
            int r = (int) Math.ceil(radius());
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(block.offset(-r, -1, -r), block.offset(r, 2, r)))
                if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) { lit = true; break; }
            for (UUID id : caught) if (level.getEntity(id) instanceof LivingEntity t && t.isOnFire()) lit = true;
            if (lit) { if (fire == 0) FlightMoves.sound(p, at, SoundEvents.FIRECHARGE_USE, 1.2F, .6F); fire = 60; }
            if (fire > 0) {
                fire -= 5;
                for (UUID id : caught) if (level.getEntity(id) instanceof LivingEntity t) t.igniteForSeconds(4);
                if (age % 10 == 0) FlightMoves.show(p, Piece.FLIGHT_FIRE, at, at.add(0, 26 * scale * .8, 0), radius(), null);
            }
        }
        private void blow() {
            Set<UUID> before = new HashSet<>(caught);
            // Each foe is drawn in and thrown once: it trips them, it doesn't juggle.
            TornadoWind.storm(level, at, age, RING, scale, draws(radius()), 0, 0,
                    e -> e instanceof Projectile shot ? !(shot.getOwner() instanceof LivingEntity by && FlightMoves.foe(p, by))
                            : !(e instanceof LivingEntity t) || thrown.contains(e.getUUID()) || Signatures.boss(t) || !FlightMoves.foe(p, t) || !TornadoWind.exposed(p, at, t),
                    level.damageSources().generic(), caught, level.getGameTime());
            for (UUID id : before) if (!caught.contains(id)) { thrown.add(id); since.remove(id); }
            int holds = on != null ? 34 : (int) (HOLDS + 40 * (scale - FlightGeometry.SMALL));
            for (UUID id : List.copyOf(caught)) {
                Integer first = since.putIfAbsent(id, age);
                if (!(level.getEntity(id) instanceof LivingEntity t)) { caught.remove(id); continue; }
                if (first == null || (age - first) % 10 == 9) { Casts.hurt(p, t, FlightMoves.damage(p, first == null ? 1 + 3 * scale : 1)); Height.fought(p); }
                if (first == null || age - first < holds) continue;
                // Long enough: out of the side it was carried round to, and left to fall.
                caught.remove(id); since.remove(id); thrown.add(id);
                Vec3 out = FlightMoves.flat(t.position().subtract(at), 0);
                Signatures.fling(t, out.scale(.6 + scale).add(0, .3 + scale * .4, 0));
                if (t instanceof ServerPlayer q) q.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(q));
            }
        }
        private void sync(boolean ended) { SpeedCyclonePayload.sendWake(level, key, at, (float) radius(), age, ended); }
        @Override protected void end() { sync(true); }
    }

    /** Down through the eye, with all of it behind them, and out flat along the ground. */
    static final class Down extends FlightMoves.Body {
        final Vec3 way = Height.heading(p).multiply(.5, 1, .5).add(0, -.6, 0).normalize();
        double with;
        Down(ServerPlayer p) {
            super(p);
            Twister t = nearest(p, 14);
            if (t != null) { with = t.scale; t.stop(); }
            FlightMoves.pose(p, ArmPose.FLIGHT_FOLD, 60);
            FlightMoves.sound(p, p.position(), SoundEvents.ELYTRA_FLYING, .8F, 1.4F);
        }
        @Override boolean folded() { return true; }
        @Override boolean lands() { return true; }
        @Override protected boolean tick() {
            Vec3 spot = FlightMoves.ground(p, p.position().add(way.scale(3)), FlightGeometry.LINE);
            if (age % 4 == 1) FlightMoves.show(p, Piece.FLIGHT_MARK, spot.add(0, .06, 0), p.position(), FlightGeometry.FLAT, null);
            if (age % 3 == 1) FlightMoves.show(p, Piece.FLIGHT_SHOVE, p.position().add(0, 3, 0), p.position(), 2.2, p);
            double above = FlightMoves.above(p, 8);
            if (above > 1.2 && age < 60) { if (go(way.scale(Math.min(2.6, Math.max(.6, above - .4))))) return true; }
            out();
            return false;
        }
        private void out() {
            Vec3 floor = FlightMoves.ground(p, p.position(), 3);
            double blow = FlightMoves.damage(p, 3) + Height.blow(p) * .5 + with * 8;
            boolean any = false;
            for (LivingEntity t : FlightMoves.foes(p, floor.add(0, .6, 0), FlightGeometry.FLAT)) {
                if (!StyleHits.exposed(p, floor.add(0, .8, 0), Casts.centre(t))) continue;
                any = true;
                FlightMoves.strike(p, t, blow, FlightMoves.flat(t.position().subtract(floor), p.getYRot()).scale(1.6).add(0, .3, 0));
            }
            if (any) Height.spend(p);
            FlightMoves.show(p, Piece.FLIGHT_GUST, floor.add(0, .1, 0), floor.add(0, 1.1, 0), FlightGeometry.FLAT, null);
            FlightMoves.pose(p, ArmPose.FLIGHT_SPEND, 14);
            FlightMoves.sound(p, floor, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.6F, .6F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, floor, 24, .7F, 10);
            com.jayptucker.heroesevolved.ability.service.Elements.blowOut(p, level, com.jayptucker.heroesevolved.ability.service.Elements.groundRing(floor, FlightGeometry.FLAT), 40);
            DiveBombService.cushion(p, 40);
        }
    }

    /** Still air: shots and rain slide off it, and friends come down in it as if it were water. */
    static final class Column extends FlightMoves.Wind {
        final Vec3 at; final int life = level.isThundering() ? FlightGeometry.STILL_LIFE * 3 / 2 : FlightGeometry.STILL_LIFE;
        final Set<UUID> bent = new HashSet<>();
        Column(ServerPlayer p, Vec3 at) {
            super(p); this.at = at;
            Column was = Casts.running(p, Column.class);
            if (was != null) was.stop();
            FlightMoves.show(p, Piece.FLIGHT_STILL, at, at.add(0, 12, 0), FlightGeometry.STILL, null);
            stands(Piece.FLIGHT_STILL, at, life);
            FlightMoves.sound(p, at, SoundEvents.BREEZE_WHIRL, .9F, .7F);
        }
        @Override protected boolean tick() {
            AABB box = new AABB(at, at).inflate(FlightGeometry.STILL, 0, FlightGeometry.STILL).expandTowards(0, 14, 0).move(0, -.5, 0);
            if (age % 5 == 1) for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, box, t -> t.isAlive() && (t == p || FlightSkillService.isFriend(p, t)) && inside(t.position()))) {
                t.resetFallDistance();
                t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 25, 0, false, false));
            }
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box.inflate(1.5), s -> s.isAlive() && s.getOwner() != p && !(s.getOwner() instanceof LivingEntity by && FlightSkillService.isFriend(p, by)))) {
                Vec3 next = shot.position().add(shot.getDeltaMovement());
                if (!inside(next) && !inside(shot.position()) || !bent.add(shot.getUUID())) continue;
                Vec3 out = FlightMoves.flat(shot.position().subtract(at), 0), v = shot.getDeltaMovement();
                Vec3 slid = v.subtract(out.scale(v.dot(out))).add(out.scale(.35 * v.length()));
                shot.setDeltaMovement(slid.lengthSqr() < .01 ? out.scale(.4) : slid);
                shot.hurtMarked = true;
                FlightMoves.show(p, Piece.FLIGHT_GUST, shot.position(), shot.position().add(out), .7, null);
            }
            return age < life;
        }
        private boolean inside(Vec3 v) { return v.subtract(at).horizontalDistance() < FlightGeometry.STILL && v.y > at.y - 1 && v.y < at.y + 14; }
    }
    static boolean still(ServerPlayer p) { return Casts.running(p, Column.class) != null; }

}
