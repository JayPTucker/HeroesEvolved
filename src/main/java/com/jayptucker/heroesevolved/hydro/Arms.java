package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Octopus Form. Eight arms come up out of the water, wherever that is, and swat at whoever is near. Held, they come up round its
 * owner instead: worn, it takes a third off every blow, and the key again throws every arm out at once.
 */
final class Arms {
    static final int STANDS = 100, WORN = 200, LEGS = 160, HOLDS = 30;
    static final double REACH = 5, FETCH = 16;
    private static final ResourceLocation STEP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hydro_legs_step"),
            PACE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hydro_legs_pace");

    private Arms() {}

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SNEAK && fetched(p) == null) { HydroMoves.say(p, "hydro.heroesevolved.nothing_to_fetch"); return false; }
        LivingEntity missed = how == Press.DODGE ? HydroMoves.attacker(p, HydroGeometry.LEASH) : null;
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        switch (how) {
            case AIR -> Casts.start(new Catch(p, b));
            case SPRINT -> Casts.start(new Legs(p, b));
            case SNEAK -> Casts.start(new Fetch(p, b, fetched(p)));
            case DODGE -> { if (missed != null) Casts.start(new All(p, b, missed)); else Casts.start(new Stand(p, b)); }
            default -> Casts.start(new Stand(p, b));
        }
        HydroMoves.sound(p, b.at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .7F);
        HydroMoves.sound(p, b.at, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1, .8F);
        return true;
    }

    static boolean worn(ServerPlayer p) { Stand s = Casts.running(p, Stand.class); return s != null && s.worn; }
    static boolean legged(ServerPlayer p) { return Casts.running(p, Legs.class) != null; }

    /** The key again while it is worn: every arm out at once. */
    static boolean burst(ServerPlayer p) {
        Stand s = Casts.running(p, Stand.class);
        if (s == null || !s.worn || s.age < Press.HOLD + 6) return false;
        Vec3 feet = p.position();
        for (LivingEntity t : StyleHits.foes(p, feet.add(0, 1, 0), HydroGeometry.OCTOPUS_BURST + 1)) {
            if (!HydroService.exposed(p, feet.add(0, 1.2, 0), Casts.centre(t))) continue;
            HydroService.hit(p, t, HydroMoves.damage(p, 7));
            if (!Casts.boss(t)) StyleHits.away(t, feet, HydroMoves.level(p), 1.1, .45);
        }
        HydroMoves.show(p, Piece.HYDRO_ALL_ARMS, feet, feet, HydroMoves.look(p, HydroGeometry.OCTOPUS_BURST), p);
        HydroMoves.pose(p, ArmPose.WATER_BURST, 12);
        HydroMoves.sound(p, feet, SoundEvents.GENERIC_SPLASH, 1.3F, .55F);
        HydroMoves.sound(p, feet, SoundEvents.TRIDENT_RIPTIDE_3.value(), .9F, .8F);
        CameraShakePayload.sendAround(p.serverLevel(), feet, 14, .2F, 6);
        s.thrown = true;
        s.stop();
        return true;
    }

    /** One arm's slap at one of them, from {@code root}. */
    static void slap(ServerPlayer p, Waters.Body b, LivingEntity t, Vec3 root, double base, Map<LivingEntity, Integer> held, int age) {
        HydroService.hit(p, t, HydroMoves.damage(p, base));
        HydroMoves.show(p, Piece.HYDRO_ARM, root, Casts.centre(t), HydroMoves.look(p, 1), t);
        HydroMoves.sound(p, t.position(), SoundEvents.TRIDENT_THROW.value(), .5F, 1.6F);
        // Suckers: it doesn't let go again.
        if (held != null && HydroMoves.has(p, "hydro_suckers") && !Casts.boss(t) && held.size() < 3) held.putIfAbsent(t, age + HOLDS);
        else if (!Casts.boss(t)) StyleHits.away(t, root, HydroMoves.level(p), .5, .25);
    }
    private static void hold(Map<LivingEntity, Integer> held, int age) {
        held.entrySet().removeIf(e -> !e.getKey().isAlive() || age > e.getValue());
        for (LivingEntity t : held.keySet()) { Casts.move(t, new Vec3(0, t.onGround() ? 0 : -.08, 0)); t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 6, true, false)); }
    }
    /** Ink: whoever is in it can't see out. */
    private static void ink(ServerPlayer p, Vec3 at, double reach, int age) {
        if (age % 10 != 0 || !HydroMoves.has(p, "hydro_ink")) return;
        HydroMoves.show(p, Piece.HYDRO_INK, at, at, reach, null);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), reach)) {
            t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, true), p);
            if (t instanceof Mob mob && !Casts.boss(t) && t.distanceToSqr(p) > 9) { mob.setTarget(null); mob.getNavigation().stop(); }
        }
    }

    /** The eight of them, standing where the water is, or worn. */
    static final class Stand extends HydroMoves.Flow {
        boolean worn, thrown; private Vec3 at; private final Map<LivingEntity, Integer> held = new HashMap<>();
        Stand(ServerPlayer p, Waters.Body b) {
            super(p, b);
            LivingEntity foe = HydroMoves.aimed(p);
            Vec3 from = Waters.from(b, foe == null ? null : foe.position());
            // From the waist, it goes out to where they look first.
            if (!b.away() && from.distanceToSqr(HydroGeometry.waist(p, 1)) < .1) {
                from = foe != null && foe.distanceTo(p) < 10 ? foe.position().lerp(p.position(), Math.min(.6, 1.8 / Math.max(1.8, foe.distanceTo(p)))) : HydroMoves.ground(p, 7);
                HydroMoves.show(p, Piece.HYDRO_CRACK, HydroGeometry.waist(p, 1), from, HydroMoves.look(p, .8), p);
            }
            Vec3 floor = HydroGeometry.ground(level, from.add(0, .3, 0), 2, 8);
            at = floor != null ? floor : from;
            HydroMoves.pose(p, ArmPose.WATER_LIFT, 12);
            Waters.set(b, Waters.Shape.ARMS, at, at, STANDS, List.of());
        }
        @Override protected boolean tick() {
            if (age == Press.HOLD && Press.held(p, HydroMoves.Move.OCTOPUS.key)) {
                worn = true;
                HydroMoves.show(p, Piece.HYDRO_CRACK, at.add(0, .5, 0), HydroGeometry.waist(p, 1), HydroMoves.look(p, 1), p);
                HydroMoves.flag(p, HydroMoves.OCTOPUS, true);
                Waters.set(b, Waters.Shape.HELD, p.position(), p.position(), 0, List.of());
            }
            if (!worn) return stands();
            if (age > WORN || !HydroService.canBend(p)) return false;
            if (age % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_OCTOPUS, 12);
            b.at = p.position();
            Vec3 chest = HydroGeometry.chest(p.position());
            swat(chest, REACH, 2);
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(chest, chest).inflate(HydroGeometry.OCTOPUS_CATCH))) if (Undertows.theirs(p, shot)) Undertows.sink(p, b, shot);
            ink(p, p.position(), 3.5, age);
            hold(held, age);
            return true;
        }
        private boolean stands() {
            if (age > STANDS || at.distanceToSqr(p.position()) > HydroGeometry.LEASH * HydroGeometry.LEASH) return false;
            // High Tide: eight places at once.
            swat(at.add(0, 1.6, 0), REACH * HydroMoves.wide(p) + (Tides.TIDES.surging(p) ? 6 : 0), Tides.TIDES.surging(p) ? 4 : 2);
            ink(p, at, 4, age);
            hold(held, age);
            return true;
        }
        private void swat(Vec3 root, double reach, int most) {
            if (age < 6 || age % HydroGeometry.LASH_EVERY != 0) return;
            StyleHits.foes(p, root, reach).stream().filter(t -> HydroService.exposed(p, root, Casts.centre(t)) && !held.containsKey(t))
                    .sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(root))).limit(most)
                    .forEach(t -> slap(p, b, t, root.add(Casts.centre(t).subtract(root).normalize().scale(.8)), 2.4, held, age));
        }
        @Override void letGo() { if (worn) { HydroMoves.flag(p, HydroMoves.OCTOPUS, false); if (!thrown) HydroMoves.unpose(p); } }
        @Override void settle() { if (worn) Waters.home(b); else Waters.lie(b, at); }
    }

    /** They catch their owner in the air, slap whoever is underneath, and put them down. */
    static final class Catch extends HydroMoves.Flow {
        Catch(ServerPlayer p, Waters.Body b) {
            super(p, b);
            HydroMoves.show(p, Piece.HYDRO_CAUGHT, p.position(), p.position().add(HydroMoves.level(p)), HydroMoves.look(p, 1.6), p);
            HydroMoves.pose(p, ArmPose.WATER_CATCH, 14);
            HydroMoves.flag(p, HydroMoves.LEGS, true);
            Waters.set(b, Waters.Shape.HELD, p.position(), p.position(), 0, List.of());
        }
        @Override protected boolean tick() {
            b.at = p.position();
            Vec3 v = p.getDeltaMovement();
            StyleMotion.push(p, new Vec3(v.x * .9, Math.max(-.42, Math.min(v.y, -.2)), v.z * .9));
            p.resetFallDistance(); StyleMotion.cushion(p, 20);
            if (!p.onGround() && !p.isInWater() && age < 80) return true;
            for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .6, 0), 4)) slap(p, b, t, HydroGeometry.chest(p.position()), 4, null, age);
            return false;
        }
        @Override void letGo() { HydroMoves.flag(p, HydroMoves.LEGS, false); }
        @Override void settle() { Waters.home(b); }
    }

    /** They run on eight of them: up walls three blocks high, and over gaps. */
    static final class Legs extends HydroMoves.Flow {
        private int over;
        Legs(ServerPlayer p, Waters.Body b) {
            super(p, b);
            if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), p.position().add(0, .3, 0), HydroMoves.look(p, 1), p);
            var step = p.getAttribute(Attributes.STEP_HEIGHT); var pace = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (step != null) step.addOrUpdateTransientModifier(new AttributeModifier(STEP, 2.5, AttributeModifier.Operation.ADD_VALUE));
            if (pace != null) pace.addOrUpdateTransientModifier(new AttributeModifier(PACE, .4, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            HydroMoves.flag(p, HydroMoves.LEGS, true);
            HydroMoves.pose(p, ArmPose.WATER_LEGS, 12);
            Waters.set(b, Waters.Shape.HELD, p.position(), p.position(), 0, List.of());
        }
        @Override protected boolean tick() {
            if (age > LEGS || !HydroService.canBend(p) || p.isPassenger() || age > 10 && p.isShiftKeyDown()) return false;
            b.at = p.position();
            if (age % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_LEGS, 12);
            // The legs reach the other side before they do.
            if (p.onGround()) over = 0;
            else if (over < 24 && p.getDeltaMovement().y < .05 && HydroGeometry.ground(level, p.position(), 0, 3) == null) {
                over++;
                Vec3 v = p.getDeltaMovement().multiply(1, 0, 1);
                StyleMotion.push(p, (v.lengthSqr() < .02 ? HydroMoves.level(p).scale(.34) : v.normalize().scale(Math.max(.34, v.length()))));
            }
            p.resetFallDistance();
            if (age % 8 == 0) for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .8, 0), 2.6).stream().limit(2).toList()) slap(p, b, t, HydroGeometry.chest(p.position()), 2.4, null, age);
            if (age % 7 == 0) HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SWIM, .4F, 1.3F);
            return true;
        }
        @Override void letGo() {
            var step = p.getAttribute(Attributes.STEP_HEIGHT); var pace = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (step != null) step.removeModifier(STEP);
            if (pace != null) pace.removeModifier(PACE);
            StyleMotion.cushion(p, 40);
            HydroMoves.flag(p, HydroMoves.LEGS, false); HydroMoves.unpose(p);
        }
        @Override void settle() { Waters.home(b); }
    }

    /** What two long arms could go and get: whoever or whatever they look at, or what is lying about there. */
    private static Entity fetched(ServerPlayer p) {
        LivingEntity friend = Homeward.friend(p);
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Entity best = null;
        double near = .9;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(FETCH), e -> e instanceof ItemEntity || e instanceof Boat || e == friend)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double on = to.normalize().dot(look);
            if (to.length() > FETCH || on < near || !HydroService.exposed(p, eye, e.getBoundingBox().getCenter().add(0, .2, 0))) continue;
            near = on; best = e;
        }
        return best;
    }

    static final class Fetch extends HydroMoves.Flow {
        private final Entity what; private final List<Entity> with; private final Vec3 from;
        Fetch(ServerPlayer p, Waters.Body b, Entity what) {
            super(p, b);
            this.what = what; from = Waters.from(b);
            // Everything lying round it comes too.
            with = what instanceof ItemEntity ? level.getEntities(p, what.getBoundingBox().inflate(3), e -> e instanceof ItemEntity).stream().limit(32).toList() : List.of(what);
            HydroMoves.pose(p, ArmPose.WATER_GATHER, 22);
            HydroMoves.show(p, Piece.HYDRO_FETCH, HydroGeometry.waist(p, 1), what.getBoundingBox().getCenter(), HydroMoves.look(p, 1), what);
            Waters.set(b, Waters.Shape.HELD, from, what.position(), 0, List.of());
        }
        @Override protected boolean tick() {
            b.at = what.position();
            if (age < 6) return true;
            Vec3 to = p.position().add(HydroMoves.level(p).scale(1.4)).add(0, .3, 0);
            boolean there = true;
            for (Entity e : with) {
                if (e.isRemoved()) continue;
                Vec3 way = to.subtract(e.position());
                if (way.length() < 1.4) { if (e instanceof ItemEntity item) item.setNoPickUpDelay(); continue; }
                there = false;
                Vec3 v = way.normalize().scale(Math.min(1.1, .25 + way.length() * .16)).add(0, .08, 0);
                if (e instanceof LivingEntity t) { Casts.move(t, v); t.fallDistance = 0; } else StyleMotion.push(e, v);
            }
            return !there && age < 40;
        }
        @Override void settle() { Waters.home(b); }
    }

    /** All eight at the one who missed. */
    static final class All extends HydroMoves.Flow {
        private final LivingEntity foe; private final Vec3 from;
        All(ServerPlayer p, Waters.Body b, LivingEntity foe) {
            super(p, b);
            this.foe = foe;
            Vec3 at = Waters.from(b, foe.position());
            if (at.distanceTo(foe.position()) > 12) at = HydroGeometry.waist(p, 1);
            from = at;
            HydroMoves.pose(p, ArmPose.WATER_BURST, 16);
            Waters.set(b, Waters.Shape.HELD, from, foe.position(), 0, List.of());
            HydroMoves.show(p, Piece.HYDRO_CRACK, from, Casts.centre(foe), HydroMoves.look(p, .8), null);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive()) return false;
            b.at = foe.position();
            if (age < 4) return true;
            // One after another, from all round, and the last knocks them flat.
            if (age % 2 == 0) {
                double a = age * 2.4;
                Vec3 root = foe.position().add(Math.cos(a) * 2.2, .4, Math.sin(a) * 2.2);
                HydroMoves.show(p, Piece.HYDRO_ARM, root, Casts.centre(foe), HydroMoves.look(p, 1), foe);
                HydroMoves.sound(p, foe.position(), SoundEvents.PLAYER_SPLASH, .7F, 1 + age * .03F);
                HydroService.hit(p, foe, HydroMoves.damage(p, 1.15));
                Casts.move(foe, new Vec3(0, .06, 0));
            }
            if (age < 19) return true;
            if (!Casts.boss(foe)) StyleHits.away(foe, p.position(), HydroMoves.level(p), .9, .4);
            return false;
        }
        @Override void settle() { Waters.lie(b, foe.position()); }
    }
}
