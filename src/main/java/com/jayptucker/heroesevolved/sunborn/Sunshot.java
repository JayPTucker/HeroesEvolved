package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Sunshot: a slug of light drawn from the hip. Held, a lens grows before the palm and gathers a heavy one; sneaking it is
 * aimed slow and far; in the air you hang and fire down; sprinting it fans; after a flash step your afterimage fires too.
 */
public final class Sunshot {
    private Sunshot() {}

    static boolean press(ServerPlayer p, Press how, double power) {
        boolean crit = drawn(p, how);
        switch (how) {
            case AIR -> hang(p, power, crit);
            case SPRINT -> fan(p, power, crit);
            case SNEAK -> { Casts.stop(p, Gather.class); Casts.start(new Gather(p, power, crit, true)); }
            case DODGE -> { quick(p, power, crit, 0); echo(p, power); }
            default -> { Casts.stop(p, Gather.class); Casts.start(new Gather(p, power, crit, false)); }
        }
        return true;
    }

    /** The plain shot, from alternating hands. */
    static void quick(ServerPlayer p, double power, boolean crit, int n) {
        boolean main = side(p);
        pose(p, main ? ArmPose.SUN_DRAW : ArmPose.SUN_DRAW_OFF, 10);
        shoot(p, hand(p, main), new Light.Shot(4 * power, SHOT_RANGE, 0, .25, has(p, "halo_rounds"), crit, false), .5);
        sound(p, p.position(), SoundEvents.FIREWORK_ROCKET_BLAST, .6F, 1.9F);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .7F, 1.6F + n * .06F);
    }

    private static final java.util.Map<java.util.UUID, Boolean> SIDES = new java.util.HashMap<>();
    private static boolean side(ServerPlayer p) { boolean main = !SIDES.getOrDefault(p.getUUID(), false); SIDES.put(p.getUUID(), main); return main; }

    /** Sends one shot from a hand to where the eye looks, with whatever the tree adds to it. */
    static void shoot(ServerPlayer p, Vec3 from, Light.Shot shot, double help) {
        LivingEntity foe = StyleHits.aimed(p, shot.range(), help * (golden(p) ? 3.5 : 1));
        show(p, Piece.SUN_MUZZLE, from, from.add(p.getLookAngle()), shot.heavy() ? 1.6 : 1, p);
        if (foe != null) { SunbornNodes.mark(p, foe); Light.fire(p, from, foe, shot); }
        else Light.fire(p, from, aim(p, shot.range()), shot);
        // The mock suns fire with you, at the same mark.
        if (SunbornNodes.dogs(p)) for (int s = -1; s <= 1; s += 2) {
            Vec3 dog = SunbornNodes.dog(p, s);
            Light.Shot half = new Light.Shot(shot.damage() * .4, shot.range(), 0, .25, false, false, false);
            if (foe != null) Light.fire(p, dog, foe, half); else Light.fire(p, dog, aim(p, shot.range()), half);
        }
    }

    /** The hour after sunrise and before sunset, with Golden Hour. */
    static boolean golden(ServerPlayer p) {
        if (!has(p, "golden_hour")) return false;
        long t = p.level().getDayTime() % 24000;
        return p.level().dimensionType().hasSkyLight() && (t < 1000 || t > 11000 && t < 13000 || t > 23000);
    }

    /** Held (or aimed): the lens gathers. */
    static final class Gather extends Casts.Cast {
        private final double power;
        private final boolean crit, aimed, six, lone;
        private boolean open;
        private int fired, dry = -1;
        Gather(ServerPlayer p, double power, boolean crit, boolean aimed) {
            super(p, NewPowers.SUNBORN);
            this.power = power; this.crit = crit; this.aimed = aimed; six = !aimed && has(p, "six_gun"); lone = has(p, "long_gun");
        }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.SUNSHOT.key);
            if (six) return six(held);
            if (age < DRAW) return true;
            if (!aimed && !lone && !held && age < Press.HOLD) { quick(p, power, crit, 0); return false; }
            if (!open && age >= (aimed || lone ? DRAW : Press.HOLD)) {
                open = true;
                flag(p, aimed ? AIMING : CHARGING, true);
                pose(p, aimed ? ArmPose.SUN_AIM : ArmPose.SUN_GATHER, 1200);
                sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .4F, 1.9F);
            }
            int full = aimed ? AIM_FULL : lone ? 12 : HEAVY_FULL;
            if (age == full) sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1, 1.8F);
            if (held && age < 100 || lone && age < 7) return true;
            double k = Math.clamp((age - DRAW) / (double) full, .15, 1);
            Light.Shot shot = aimed
                    ? new Light.Shot((3 + 6 * k) * power, LONG_RANGE, 0, .15, has(p, "halo_rounds"), crit || k >= 1 && weak(), true)
                    : new Light.Shot((4 + 6 * k) * power, lone ? LONG_RANGE : SHOT_RANGE * 1.2, lone || k >= .9 ? 4 : 1, .3, has(p, "halo_rounds"), crit, true);
            pose(p, ArmPose.SUN_BLAST, 14);
            shoot(p, StyleHits.hand(p, 1, true), shot, .5);
            sound(p, p.position(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1, 1.5F);
            sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .8F, .8F);
            shake(p, p.position(), 8, (float) (.1 + .15 * k), 5);
            if (!p.onGround()) StyleMotion.push(p, p.getDeltaMovement().subtract(p.getLookAngle().scale(.3 * k)));
            return false;
        }
        /** Aimed at the head: the weak spot. */
        private boolean weak() {
            LivingEntity foe = StyleHits.aimed(p, LONG_RANGE, .2);
            if (foe == null) return false;
            Vec3 eye = p.getEyePosition(), to = Casts.centre(foe).subtract(eye);
            return eye.y + p.getLookAngle().y * to.length() > foe.getY() + foe.getBbHeight() * .7;
        }
        private boolean six(boolean held) {
            if (dry >= 0) return age < dry + SIX_RELOAD;
            if (fired < 6 && age >= SIX[fired]) {
                if (fired > 0) { if (!held) return false; if (Daylight.DAYLIGHT.pay(p, 1.6) < .6) return false; }
                quick(p, power * .8, crit && fired == 0, fired);
                if (++fired == 6) { dry = age; pose(p, ArmPose.SUN_HOLSTER, SIX_RELOAD); sound(p, p.position(), SoundEvents.CROSSBOW_LOADING_END.value(), .8F, 1.4F); }
            }
            return held || fired < 1;
        }
        @Override protected void end() { if (open) { flag(p, AIMING, false); flag(p, CHARGING, false); } }
    }

    static boolean reloading(ServerPlayer p) { Gather g = Casts.running(p, Gather.class); return g != null && g.dry >= 0; }

    /** In the air: you hang a moment, and fire down. */
    private static void hang(ServerPlayer p, double power, boolean crit) {
        boolean flying = Soaring.ride(p) != null;
        quick(p, power * 1.1, crit, 0);
        if (flying) return;
        flag(p, HANGING, true);
        Casts.start(new Casts.Cast(p, NewPowers.SUNBORN) {
            @Override protected boolean tick() {
                Vec3 v = p.getKnownMovement();
                Casts.launch(p, new Vec3(v.x * .8, age < 3 ? .12 : -.015, v.z * .8));
                return age < AIR_HANG && !p.onGround();
            }
            @Override protected void end() { flag(p, HANGING, false); }
        });
    }

    private static void fan(ServerPlayer p, double power, boolean crit) {
        pose(p, ArmPose.SUN_FAN, 12);
        Vec3 from = hand(p, true), to = aim(p, SHOT_RANGE).subtract(from).normalize();
        for (int i = 0; i < 3; i++) Light.fire(p, from, from.add(Light.fan(to, i, 3, .2).scale(20)), new Light.Shot(3 * power, 26, 0, .35, has(p, "halo_rounds"), crit, false));
        show(p, Piece.SUN_MUZZLE, from, from.add(to), 1.4, p);
        sound(p, p.position(), SoundEvents.FIREWORK_ROCKET_BLAST, .9F, 1.6F);
    }

    /** The afterimage left by the flash step fires as well. */
    private static void echo(ServerPlayer p, double power) {
        Vec3 from = SunshotStyle.STYLE.afterimage(p);
        if (from == null) return;
        LivingEntity foe = target(p);
        Light.Shot shot = new Light.Shot(3.5 * power, SHOT_RANGE, 0, .3, has(p, "halo_rounds"), false, false);
        Vec3 hand = from.add(0, 1.3, 0);
        show(p, Piece.SUN_MUZZLE, hand, foe != null ? Casts.centre(foe) : aim(p, SHOT_RANGE), 1, null);
        if (foe != null) Light.fire(p, hand, foe, shot); else Light.fire(p, hand, aim(p, SHOT_RANGE), shot);
    }

    static LivingEntity target(ServerPlayer p) {
        LivingEntity evaded = Press.evaded(p);
        return evaded != null ? evaded : StyleHits.aimed(p, SHOT_RANGE, 1);
    }

    static void forget(ServerPlayer p) { SIDES.remove(p.getUUID()); }
}
