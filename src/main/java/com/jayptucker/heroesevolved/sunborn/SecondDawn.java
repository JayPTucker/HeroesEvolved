package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornService.*;

/**
 * Second Dawn, Sunborn's first signature: held, every light near runs into you and the ground goes dark; fire, lightning
 * and beams meant for you are drunk too. Let go looking up and it all goes back as a pillar into the sky that blinds
 * what is near; let go looking at something and it is one huge beam.
 */
public final class SecondDawn extends Signatures.Run {
    public static final String MECHANIC = "second_dawn";
    private static final int LEAST = 16, GIVES = 34;
    private final Map<UUID, Integer> burnt = new HashMap<>();
    private double drunk;
    private int gaveAt = -1;
    private boolean pillar, let;
    private Vec3 from, way;

    private SecondDawn(ServerPlayer p, int tier) { super(p, tier); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.SUNBORN); }

    public static boolean activate(ServerPlayer p, int tier) {
        if (!Signatures.start(MECHANIC, new SecondDawn(p, tier))) return false;
        flag(p, DRINKING, true);
        pose(p, ArmPose.SUN_DRINK, DRINK_MOST + 10);
        show(p, Piece.SUN_DRINK, p.position(), p.position().add(0, 1, 0), DRINK_RADIUS, p, DRINK_MOST);
        sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1.4F, .6F);
        return true;
    }

    /** Light, fire or lightning aimed at them while they drink. */
    boolean drink(float amount) {
        if (gaveAt >= 0) return false;
        drunk = Math.min(1, drunk + amount * .03);
        Daylight.DAYLIGHT.give(player, amount * 2, true);
        sound(player, player.position(), SoundEvents.BEACON_AMBIENT, 1.4F, 2);
        return true;
    }

    @Override protected boolean tick() {
        if (gaveAt < 0) {
            if (age % 4 == 0) for (Projectile shot : Shots.near(player, player.position().add(0, 1, 0), 5)) if (shot.isOnFire() || shot instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile) { shot.discard(); drink(6); }
            if (age % 5 == 0) Daylight.DAYLIGHT.give(player, 1.5, false);
            if (age % 16 == 0) sound(player, player.position(), SoundEvents.BEACON_AMBIENT, 1, .7F + age * .01F);
            StyleHits.foes(player, player.position(), 5).forEach(t -> com.jayptucker.heroesevolved.styles.StyleOps.effect(t, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 10, 0));
            if (let && age >= LEAST || age >= DRINK_MOST) give();
            return true;
        }
        int t = age - gaveAt;
        if (pillar) return t < 24;
        from = player.getEyePosition(); way = way.lerp(player.getLookAngle(), .12).normalize();
        if (t % 2 == 0) {
            Vec3 end = Light.clip(level, from, from.add(way.scale(48)), false).getLocation();
            show(player, Piece.SUN_DAWN_BEAM, from.add(way.scale(.8)), end, 1.6, player, t);
            if (t % 4 == 0) for (LivingEntity foe : StyleHits.foes(player, from.lerp(end, .5), from.distanceTo(end) * .5 + 3)) {
                var box = foe.getBoundingBox().inflate(1.5);
                if (!box.contains(from) && box.clip(from, end).isEmpty()) continue;
                int n = burnt.merge(foe.getUUID(), 1, Integer::sum);
                Casts.hurt(player, foe, damage(player, (1.4 + .2 * tier) * power()));
                Casts.move(foe, way.multiply(1, 0, 1).scale(.35).add(0, .06, 0));
                if (n % 2 == 1) Light.strike(player, Casts.centre(foe), way.scale(-1), 1.4, foe);
            }
            shake(player, player.position(), 20, .25F, 4);
        }
        return t < GIVES;
    }

    private double power() { return .5 + .5 * Math.min(1, gaveAt / (double) DRINK_MOST) + .4 * drunk; }

    private void give() {
        gaveAt = age;
        flag(player, DRINKING, false);
        way = player.getLookAngle(); from = player.getEyePosition();
        pillar = way.y > .7;
        shake(player, player.position(), 36, .7F, 12);
        sound(player, player.position(), SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.4F);
        sound(player, player.position(), SoundEvents.BEACON_ACTIVATE, 1.6F, 1.2F);
        if (!pillar) { pose(player, ArmPose.SUN_BLAST_HOLD, GIVES); return; }
        pose(player, ArmPose.SUN_CALL, 26);
        show(player, Piece.SUN_PILLAR, player.position(), player.position().add(0, 90, 0), 2.6 + 2 * power(), player);
        for (LivingEntity t : StyleHits.foes(player, player.position(), 24)) {
            Flash.blind(player, t, (int) (80 + 80 * power()));
            double near = 1 - t.distanceTo(player) / 30;
            Casts.hurt(player, t, damage(player, (8 + tier) * power() * near));
            Casts.move(t, t.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(.9 * near).add(0, .3, 0));
        }
    }

    @Override protected void released() { let = true; }
    @Override protected boolean press() { let = true; return true; }
    @Override protected void cancel() { flag(player, DRINKING, false); }
}
