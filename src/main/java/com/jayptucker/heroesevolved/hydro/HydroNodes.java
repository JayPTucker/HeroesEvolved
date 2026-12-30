package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The skills that go on a key, and the passives that wait: Water Skin, Spirit Water and the shape left behind by Change Places. */
public final class HydroNodes {
    static final int RAINS = 400, SPOUTS = 120, SKIN = 160, STANDS_IN = 100, SPIRIT = 12000, CLOSED = 400;
    static final double CLOUD = 10, UP = 8;
    private static final Map<UUID, Long> SKINS = new HashMap<>(), DOUBLES = new HashMap<>(), SPIRITS = new HashMap<>();

    private HydroNodes() {}

    static boolean canUse(ServerPlayer p, String node) {
        if (!HydroMoves.mine(p) || !HydroMoves.free(p)) return false;
        if (node.equals("hydro_rain_call")) return true;
        if (Waters.gone(p) || Waters.pick(p) == null) { HydroMoves.say(p, "hydro.heroesevolved.none_left"); return false; }
        return switch (node) {
            case "hydro_0_1" -> { boolean seen = HydroMoves.aimed(p) != null; if (!seen) HydroMoves.say(p, "hydro.heroesevolved.no_foe"); yield seen; }
            case "hydro_change_places" -> { boolean away = Waters.lying(p) != null; if (!away) HydroMoves.say(p, "hydro.heroesevolved.already_home"); yield away; }
            case "hydro_water_spout" -> !p.isPassenger();
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "hydro_0_1" -> geyser(p);
            case "hydro_water_spout" -> spout(p);
            case "hydro_change_places" -> places(p);
            case "hydro_2_1" -> heal(p);
            case "hydro_rain_call" -> rain(p);
            default -> false;
        };
    }

    // ---- Geyser

    static final class Geyser extends HydroMoves.Flow {
        final Vec3 at; int due = HydroGeometry.GEYSER_DELAY;
        Geyser(ServerPlayer p, Waters.Body b, Vec3 at) {
            super(p, b);
            this.at = at;
            Vec3 from = Waters.from(b);
            // Into the ground where it is, and up under them.
            HydroMoves.show(p, Piece.HYDRO_PLUG, from.subtract(0, .4, 0), at, HydroMoves.look(p, 1.2), null, 1);
            HydroMoves.show(p, Piece.HYDRO_GEYSER_MARK, at, at, HydroGeometry.GEYSER_RADIUS, null);
            HydroMoves.sound(p, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.2F, .8F);
            Waters.set(b, Waters.Shape.HELD, from, at, 0, List.of());
        }
        @Override protected boolean tick() {
            if (age < due) return true;
            b.at = at;
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), HydroGeometry.GEYSER_RADIUS + 1.5)) {
                if (t.position().subtract(at).horizontalDistance() > HydroGeometry.GEYSER_RADIUS + t.getBbWidth() * .5 || t.getY() < at.y - 1.5 || t.getY() > at.y + 3) continue;
                HydroService.hit(p, t, HydroMoves.damage(p, 8));
                Casts.move(t, t.getDeltaMovement().multiply(.3, 0, .3).add(0, 1.2, 0));
            }
            HydroMoves.show(p, Piece.HYDRO_GEYSER, at, at, HydroGeometry.GEYSER_RADIUS, null);
            HydroMoves.sound(p, at, SoundEvents.GENERIC_SPLASH, 1.5F, .7F);
            HydroMoves.sound(p, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.5F, 1.1F);
            CameraShakePayload.sendAround(level, at, 12, .2F, 5);
            HydroService.douse(p, at, 1);
            return false;
        }
        @Override void settle() { Waters.lie(b, at); }
    }
    private static boolean geyser(ServerPlayer p) {
        LivingEntity foe = HydroMoves.aimed(p);
        Waters.Body b = Waters.take(p);
        if (foe == null || b == null) return false;
        Vec3 at = HydroGeometry.ground(p.serverLevel(), foe.position().add(0, .3, 0), 1, 24);
        HydroMoves.pose(p, ArmPose.WATER_RAISE, 16);
        Casts.start(new Geyser(p, b, at != null ? at : foe.position()));
        return true;
    }
    /** A wave rolling over a friend's or its owner's geyser sets it off at once. */
    static void over(ServerPlayer p, Vec3 front, double half) {
        for (Geyser g : Casts.all(Geyser.class)) if (g.p == p && g.age < g.due && g.at.subtract(front).horizontalDistance() < half + 1) g.due = g.age + 1;
    }

    // ---- Water Spout

    static final class Spout extends HydroMoves.Flow {
        private int fell = -1;
        Spout(ServerPlayer p, Waters.Body b) {
            super(p, b);
            if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), p.position(), HydroMoves.look(p, 1), null);
            HydroMoves.flag(p, HydroMoves.SPOUT, true);
            HydroMoves.show(p, Piece.HYDRO_RING, p.position(), p.position(), 1.8, null);
            HydroMoves.sound(p, p.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.2F, .7F);
            Waters.set(b, Waters.Shape.HELD, p.position(), p.position(), 0, List.of());
        }
        boolean drop() {
            if (fell >= 0) return false;
            fell = age;
            StyleMotion.push(p, new Vec3(0, -1.5, 0));
            StyleMotion.cushion(p, 60);
            HydroMoves.flag(p, HydroMoves.SPOUT, false);
            return true;
        }
        @Override protected boolean tick() {
            if (!HydroService.canBend(p) || p.isPassenger()) return false;
            b.at = p.position();
            if (fell >= 0) {
                if (age - fell < 2 || !p.onGround() && !p.isInWater()) return age - fell < 60;
                Vec3 feet = p.position();
                for (LivingEntity t : StyleHits.foes(p, feet, 3.5)) { HydroService.hit(p, t, HydroMoves.damage(p, 6)); if (!Casts.boss(t)) StyleHits.away(t, feet, HydroMoves.level(p), .8, .4); }
                HydroMoves.show(p, Piece.HYDRO_RING, feet, feet, HydroMoves.look(p, 3.5), null);
                HydroMoves.sound(p, feet, SoundEvents.GENERIC_SPLASH, 1.3F, .7F);
                CameraShakePayload.sendAround(level, feet, 10, .2F, 5);
                return false;
            }
            if (age >= SPOUTS || age > 10 && p.isShiftKeyDown()) { drop(); return true; }
            if (age % 10 == 1) HydroMoves.pose(p, ArmPose.WATER_CALL, 12);
            Vec3 ground = HydroGeometry.ground(level, p.position(), 0, 12);
            double goal = (ground != null ? ground.y : p.getY() - UP) + UP * Math.min(1, age / 20.0);
            StyleMotion.push(p, HydroMoves.level(p).scale(.32).add(0, Math.clamp((goal - p.getY()) * .3, -.5, .55), 0));
            p.resetFallDistance();
            if (age % 5 == 0 && ground != null) for (LivingEntity t : StyleHits.foes(p, ground, 1.8)) { HydroService.soak(t, 100); if (!Casts.boss(t)) StyleHits.away(t, ground, HydroMoves.level(p), .6, .3); }
            if (age % 8 == 0) HydroMoves.sound(p, p.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, .9F, .8F);
            return true;
        }
        @Override void letGo() { HydroMoves.flag(p, HydroMoves.SPOUT, false); HydroMoves.unpose(p); }
        @Override void settle() { Waters.home(b); }
    }
    private static boolean spout(ServerPlayer p) {
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        Casts.start(new Spout(p, b));
        return true;
    }
    static boolean drop(ServerPlayer p) { Spout s = Casts.running(p, Spout.class); return s != null && s.drop(); }

    // ---- Change Places

    private static boolean places(ServerPlayer p) {
        Waters.Body b = Waters.lying(p);
        if (b == null) return false;
        ServerLevel level = p.serverLevel();
        Vec3 there = HydroGeometry.ground(level, b.at.add(0, .3, 0), 2, 4), here = p.position();
        if (there == null) there = b.at;
        if (!level.noCollision(p, p.getBoundingBox().move(there.subtract(here)))) { HydroMoves.say(p, "hydro.heroesevolved.no_room"); return false; }
        Waters.stopWork(b);
        HydroMoves.show(p, Piece.HYDRO_SELF, here, here.add(HydroMoves.level(p)), p.getBbHeight(), null, p.getId());
        HydroMoves.show(p, Piece.HYDRO_CAUGHT, there, there.add(HydroMoves.level(p)), HydroMoves.look(p, 1.4), p);
        HydroMoves.sound(p, here, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1.2F);
        StyleHits.blink(p, there);
        HydroMoves.pose(p, ArmPose.WATER_CATCH, 14);
        HydroMoves.sound(p, there, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .9F);
        Waters.set(b, Waters.Shape.LYING, here, here, 0, List.of());
        DOUBLES.put(p.getUUID(), Waters.now(p) + STANDS_IN);
        for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(here, here).inflate(8), m -> m.getTarget() == p && !Casts.boss(m))) mob.getNavigation().moveTo(here.x, here.y, here.z, 1);
        return true;
    }

    // ---- Healing Water and Rain Call

    private static boolean heal(ServerPlayer p) {
        LivingEntity friend = Homeward.friend(p);
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        HydroMoves.pose(p, friend == null ? ArmPose.WATER_HEAL : ArmPose.WATER_SEND, 18);
        if (friend != null) { Casts.start(new Homeward.Trip(p, b, Homeward.For.MEND, friend)); return true; }
        if (b.away()) Homeward.call(p, b, Homeward.For.HOME, null); else Waters.home(b);
        mend(p, p);
        return true;
    }
    /** Seven health over three seconds, by their Level. */
    static void mend(ServerPlayer p, LivingEntity t) {
        HydroService.cleanse(t);
        float each = HydroMoves.damage(p, 7) / 12;
        for (int i = 0; i < 12; i++) HydroMoves.after(p, i * 5 + 1, () -> { if (t.isAlive()) t.heal(each); });
        for (int i = 0; i < 3; i++) HydroMoves.after(p, i * 20 + 1, () -> { if (t.isAlive()) HydroMoves.show(p, Piece.HYDRO_MEND, t.position(), t.position(), t.getBbHeight(), t); });
        HydroMoves.sound(p, t.position(), SoundEvents.CONDUIT_AMBIENT_SHORT, 1, 1.4F);
    }

    static final class Rain extends HydroMoves.Flow {
        Rain(ServerPlayer p) { super(p, null); }
        @Override protected boolean tick() {
            if (age % 10 == 1) HydroMoves.show(p, Piece.HYDRO_RAIN, p.position(), p.position(), CLOUD, p);
            if (age % 20 != 0) return age < RAINS;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(p.position(), p.position()).inflate(CLOUD, 5, CLOUD), t -> t.isAlive() && t.position().subtract(p.position()).horizontalDistance() <= CLOUD)) {
                if (t == p || HydroService.friend(p, t)) { t.heal(1); t.clearFire(); } else if (HydroService.hostile(p, t)) HydroService.soak(t, 60);
            }
            double a = age * .7;
            HydroService.douse(p, p.position().add(Math.cos(a) * CLOUD * .6, .5, Math.sin(a) * CLOUD * .6), 1);
            return true;
        }
    }
    private static boolean rain(ServerPlayer p) {
        Casts.stop(p, Rain.class);
        Casts.start(new Rain(p));
        HydroMoves.pose(p, ArmPose.WATER_RAISE, 20);
        HydroMoves.sound(p, p.position(), SoundEvents.WEATHER_RAIN_ABOVE, 1.4F, .9F);
        return true;
    }
    static boolean raining(ServerPlayer p) { return Casts.running(p, Rain.class) != null; }

    // ---- What waits for a blow

    /** Worn, it takes a third off; with Water Skin one blow in eight seconds lands on it first; after Change Places, all of one. */
    public static float shelter(ServerPlayer p, LivingEntity hurt, float amount) {
        if (hurt == p) {
            if (DOUBLES.getOrDefault(p.getUUID(), -1000L) > Waters.now(p)) {
                DOUBLES.remove(p.getUUID());
                Waters.Body b = Waters.lying(p);
                if (b != null) { HydroMoves.show(p, Piece.HYDRO_RING, b.at, b.at, 1.6, null); HydroMoves.sound(p, b.at, SoundEvents.GENERIC_SPLASH, 1, 1.2F); }
                return 0;
            }
            if (Arms.worn(p)) amount *= .65F;
            if (HydroMoves.has(p, "hydro_2_2") && Waters.home(p) && Waters.now(p) >= SKINS.getOrDefault(p.getUUID(), -1000L) && amount > 1) {
                SKINS.put(p.getUUID(), Waters.now(p) + SKIN);
                HydroMoves.flag(p, HydroMoves.SKIN, true);
                HydroMoves.after(p, SKIN, () -> HydroMoves.flag(p, HydroMoves.SKIN, false));
                HydroMoves.show(p, Piece.HYDRO_CAUGHT, p.position(), p.position().add(HydroMoves.level(p)), HydroMoves.look(p, .9), p);
                HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH, .8F, 1.3F);
                amount *= .5F;
            }
        }
        return amount;
    }
    /** The next blow on whoever it is wrapped round lands a third softer. */
    public static float guarded(LivingEntity hurt, float amount) {
        Waters.Body b = Waters.guarding(hurt);
        if (b == null || b.worn) return amount;
        b.worn = true;
        HydroMoves.show(b.owner, Piece.HYDRO_CAUGHT, hurt.position(), hurt.position().add(hurt.getLookAngle()), 1, hurt);
        return amount * .67F;
    }

    /** Spirit Water: it closes over them, they stand up with four hearts, and it is gone for twenty seconds. */
    public static float spirit(ServerPlayer p, float damage) {
        if (!HydroMoves.has(p, "hydro_spirit_water") || !Waters.home(p) || Waters.gone(p) || damage < p.getHealth() + p.getAbsorptionAmount()
                || Waters.now(p) < SPIRITS.getOrDefault(p.getUUID(), -20000L)) return damage;
        SPIRITS.put(p.getUUID(), Waters.now(p) + SPIRIT);
        Waters.lose(p, CLOSED);
        p.setHealth(8);
        p.clearFire();
        HydroMoves.show(p, Piece.HYDRO_SPIRIT, p.position(), p.position(), p.getBbHeight(), p);
        HydroMoves.pose(p, ArmPose.WATER_CATCH, 24);
        HydroMoves.sound(p, p.position(), SoundEvents.CONDUIT_ACTIVATE, 1, 1.4F);
        HydroMoves.sound(p, p.position(), SoundEvents.GENERIC_SPLASH, 1.2F, .6F);
        HydroMoves.say(p, "hydro.heroesevolved.spirit_water");
        return 0;
    }
    public static void resetSpirit(ServerPlayer p) { SPIRITS.remove(p.getUUID()); }

    /** Spirit Water's wait outlasts a death, or it would only be a matter of dying twice. */
    static void forget(ServerPlayer p) { SKINS.remove(p.getUUID()); DOUBLES.remove(p.getUUID()); }
    static void clear() { SKINS.clear(); DOUBLES.clear(); SPIRITS.clear(); }
}
