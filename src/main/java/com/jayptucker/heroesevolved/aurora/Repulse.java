package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Repulse: the field lets go of everything at once. A curtain of aurora runs out from the body and throws each foe on
 * the tick it reaches them, turning shots aside as it passes; held, it gathers and grows. In the air it throws the
 * wielder instead, sneaking it anchors them, sprinting it drives ahead.
 */
public final class Repulse {
    private static final ResourceLocation ANCHOR = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "aurora_anchor");
    public static final int ANCHOR_TICKS = 100;

    private Repulse() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> leap(p);
            case SPRINT -> shove(p);
            case SNEAK -> anchor(p, p, ANCHOR_TICKS);
            case DODGE -> {
                pose(p, ArmPose.AURORA_RING, 14);
                Lodes.LODES.returned(p, 2);
                wave(p, p.position().add(0, .1, 0), 6, 5, 1.7, Press.evaded(p), 0);
            }
            default -> {
                if (has(p, "recoil")) { recoil(p); return true; }
                Casts.stop(p, Charge.class);
                Casts.start(new Charge(p));
            }
        }
        return true;
    }

    /** Gathered while the key is down; the ring lets go when it is released (a tap at its first beat). */
    static final class Charge extends Casts.Cast {
        private boolean gathering;
        Charge(ServerPlayer p) {
            super(p, NewPowers.AURORA);
            pose(p, ArmPose.AURORA_GATHER, 60);
        }
        @Override protected boolean tick() {
            if (age < REPULSE_FIRES) return true;
            boolean held = Press.held(p, Move.REPULSE.key);
            if (held && age < REPULSE_FULL + 40) {
                if (age >= Press.HOLD && !gathering) {
                    gathering = true; flag(p, GATHERING, true);
                    sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .7F, .7F);
                }
                return age % 10 != 0 || age > REPULSE_FULL || OverexertionService.drain(p, 2.5) || release();
            }
            return release();
        }
        private boolean release() {
            int held = gathering ? Math.min(REPULSE_FULL, age) : 0;
            double k = held / (double) REPULSE_FULL, reach = repulse(held);
            pose(p, ArmPose.AURORA_RING, 14);
            if (has(p, "shockfront")) cone(p, reach * 1.6, AuroraField.damage(p, 3.5 + 4.5 * k), 1.5 + .8 * k);
            else wave(p, p.position().add(0, .1, 0), reach, 3 + 4 * k, 1.1 + .6 * k, null, k > .9 ? 1 : 0);
            return false;
        }
        @Override protected void end() { if (gathering) flag(p, GATHERING, false); }
    }

    /**
     * The ring itself: {@code base} damage and {@code throwing} blocks a tick at its heart, less at its edge. Each foe is
     * thrown on the tick the drawn curtain reaches it. {@code second} runs a second ring behind it.
     */
    static void wave(ServerPlayer p, Vec3 at, double reach, double base, double throwing, LivingEntity most, int second) {
        double grown = reach * (Lodes.LODES.surging(p) ? 1.35 : 1), damage = AuroraField.damage(p, base);
        show(p, Piece.AURORA_REPULSE, at, at.add(0, 1, 0), grown, null, second);
        shake(p, at, grown * 2.5, (float) Math.min(.5, .12 + reach * .03), 7);
        sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.1F, .6F);
        sound(p, at, SoundEvents.CONDUIT_ACTIVATE, .7F, 1.5F);
        Set<UUID> struck = new HashSet<>();
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                double radius = AuroraGeometry.wave(grown, age);
                for (Entity e : level.getEntities(p, new AABB(at, at).inflate(radius + 1, Math.min(6, radius * .8), radius + 1))) {
                    Vec3 out = e.getBoundingBox().getCenter().subtract(at);
                    double d = out.horizontalDistance();
                    if (d > radius + e.getBbWidth() * .5 || struck.contains(e.getUUID())) continue;
                    if (e instanceof Projectile shot && Shots.hostile(p, shot)) {
                        struck.add(e.getUUID());
                        Shots.turn(shot, out.normalize().add(0, .25, 0), null);
                        Shots.counted(p, shot);
                        show(p, Piece.AURORA_RIPPLE, shot.position(), shot.position().add(out.normalize()), 1, null);
                        continue;
                    }
                    if (e instanceof AbstractMinecart cart) { struck.add(e.getUUID()); cannon(p, cart, out); continue; }
                    if (Iron.loose(e)) { struck.add(e.getUUID()); e.setDeltaMovement(out.normalize().scale(1.1).add(0, .35, 0)); e.hurtMarked = true; continue; }
                    if (!(e instanceof LivingEntity foe) || !Casts.foe(p, foe)) continue;
                    struck.add(e.getUUID());
                    double near = 1 - .45 * Math.min(1, d / grown), more = foe == most ? 1.35 : 1;
                    Casts.hurt(p, foe, damage * near * more);
                    Vec3 away = d < .1 ? StyleHits.level(p) : out.multiply(1, 0, 1).normalize();
                    Casts.hurl(p, foe, away.scale(throwing * near * more * (.8 + .3 * Iron.grip(foe))).add(0, .36, 0), damage * .5);
                    impact(p, Casts.centre(foe), away, .9);
                }
                return age < WAVE_TICKS;
            }
        });
    }

    /** Minecart Cannon: a cart in the ring flies like a battering ram. */
    private static void cannon(ServerPlayer p, AbstractMinecart cart, Vec3 out) {
        Techniques.find(p, NewPowers.AURORA, "minecart_cannon");
        Vec3 aim = p.getLookAngle().dot(out.normalize()) > .3 ? p.getLookAngle() : out.normalize();
        Vec3 flat = aim.multiply(1, 0, 1).normalize();
        Set<UUID> rammed = new HashSet<>();
        sound(p, cart.position(), SoundEvents.ANVIL_LAND, .7F, .6F);
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (cart.isRemoved() || age > 24) return false;
                cart.setDeltaMovement(flat.scale(1.7 * (1 - age / 40.0)).add(0, age < 5 ? .12 : -.06, 0));
                cart.move(net.minecraft.world.entity.MoverType.SELF, cart.getDeltaMovement());
                cart.hurtMarked = true;
                for (LivingEntity foe : StyleHits.foes(p, cart.position(), 2.2)) if (rammed.add(foe.getUUID())) {
                    Casts.hurt(p, foe, AuroraField.damage(p, 7));
                    Casts.hurl(p, foe, flat.scale(1.4).add(0, .5, 0), AuroraField.damage(p, 3));
                    impact(p, Casts.centre(foe), flat, 1.3);
                }
                if (age % 4 == 0) show(p, Piece.AURORA_TRAIL, cart.position(), cart.position().subtract(flat.scale(3)), 1.2, null);
                return !cart.horizontalCollision;
            }
        });
    }

    /** Shockfront: a cone that drives a line of foes into whatever is behind them. */
    private static void cone(ServerPlayer p, double reach, double damage, double throwing) {
        Vec3 aim = StyleHits.level(p), at = p.position().add(0, .1, 0);
        show(p, Piece.AURORA_SHOVE, at, at.add(aim.scale(reach)), reach, null);
        sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .5F);
        shake(p, at, reach * 2, .3F, 7);
        ahead(p, at, aim, reach, damage, throwing, .6);
    }

    /** Foes in a cone along {@code aim}, each thrown along it as the front gets there. */
    private static void ahead(ServerPlayer p, Vec3 at, Vec3 aim, double reach, double damage, double throwing, double cone) {
        Set<UUID> struck = new HashSet<>();
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                double front = AuroraGeometry.wave(reach, age);
                for (Projectile shot : Shots.near(p, at.add(aim.scale(front)), 3.5)) { Shots.turn(shot, aim.add(0, .3, 0), null); Shots.counted(p, shot); }
                for (LivingEntity foe : StyleHits.foes(p, at.add(0, 1, 0), front + 1)) {
                    Vec3 out = foe.position().subtract(at).multiply(1, 0, 1);
                    if (out.length() > 1.2 && out.normalize().dot(aim) < cone || struck.contains(foe.getUUID())) continue;
                    struck.add(foe.getUUID());
                    Casts.hurt(p, foe, damage);
                    Casts.hurl(p, foe, aim.scale(throwing * (.8 + .3 * Iron.grip(foe))).add(0, .28, 0), damage * .8);
                    impact(p, Casts.centre(foe), aim, 1);
                }
                return age < WAVE_TICKS;
            }
        });
    }

    /** Sprinting: a shove ahead that bowls foes over, without breaking your stride. */
    private static void shove(ServerPlayer p) {
        Vec3 aim = StyleHits.level(p), at = p.position().add(0, .1, 0);
        pose(p, ArmPose.AURORA_PUSH, 14);
        show(p, Piece.AURORA_SHOVE, at, at.add(aim.scale(7)), 7, null);
        sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, .8F);
        ahead(p, at, aim, 7, AuroraField.damage(p, 3), 1.25, .55);
    }

    /** In the air: a leap off the ground's field; with the key still down, it holds you there. */
    private static void leap(ServerPlayer p) {
        Vec3 look = StyleHits.level(p);
        pose(p, ArmPose.AURORA_LEAP, 14);
        show(p, Piece.AURORA_LEAP, p.position(), p.position().add(0, 1, 0), 1.6, null);
        sound(p, p.position(), SoundEvents.BREEZE_JUMP, 1, .9F);
        if (has(p, "recoil")) { recoil(p); return; }
        haul(p, new Vec3(look.x * .55, 1.02 * Iron.field(p.level()), look.z * .55));
        for (LivingEntity foe : StyleHits.foes(p, p.position(), 3.2)) Casts.move(foe, new Vec3(0, -.8, 0));
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            private boolean on;
            private double at;
            @Override protected boolean tick() {
                if (!Press.held(p, Move.REPULSE.key) || p.onGround()) return false;
                if (age < 11) return true;
                if (!on) { on = true; at = p.getY(); flag(p, HOVER, true); pose(p, ArmPose.AURORA_HOVER, 1200); }
                if (age % 5 == 0 && !OverexertionService.drain(p, 1)) return false;
                // The hover drifts where you walk it and sinks a little as the ground falls away.
                Vec3 v = p.getDeltaMovement();
                haul(p, new Vec3(v.x * .94, Math.clamp((at - p.getY()) * .3, -.2, .2) + Math.sin(age * .12) * .015, v.z * .94));
                return age < 220;
            }
            @Override protected void end() { if (on) { flag(p, HOVER, false); ArmPosePayload.clear(p); StyleMotion.cushion(p, 80); } }
        });
    }

    /** Recoil: foes one way, you the other. Chains in the air, each launch a little weaker until you touch down. */
    private static void recoil(ServerPlayer p) {
        Vec3 aim = p.getLookAngle().normalize(), at = p.getEyePosition().add(0, -.4, 0);
        pose(p, ArmPose.AURORA_PUSH, 14);
        show(p, Piece.AURORA_SHOVE, at, at.add(aim.scale(7)), 6, null);
        sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2F, .7F);
        ahead(p, at.subtract(0, 1, 0), aim.multiply(1, 0, 1).lengthSqr() < .02 ? StyleHits.level(p) : aim.multiply(1, 0, 1).normalize(), 7,
                AuroraField.damage(p, 4), 1.5, .5);
        haul(p, aim.scale(-1.55).add(0, .25, 0));
    }

    /** Anchor: nothing can move {@code who}, and foes' iron weapons near them swing slower. */
    static void anchor(ServerPlayer p, LivingEntity who, int ticks) {
        pose(p, ArmPose.AURORA_ANCHOR, 20);
        show(p, Piece.AURORA_ANCHOR, who.position(), who.position().add(0, 1, 0), ticks / 20.0, who);
        sound(p, who.position(), SoundEvents.ANVIL_PLACE, .5F, .6F);
        if (who == p) flag(p, ANCHORED, true);
        AttributeInstance resist = who.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (resist != null) resist.addOrUpdateTransientModifier(new AttributeModifier(ANCHOR, 1, AttributeModifier.Operation.ADD_VALUE));
        ANCHORED_BODIES.put(who.getUUID(), who.level().getGameTime() + ticks);
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            private Vec3 stand = who.position();
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (!who.isAlive() || age >= ticks) return false;
                // Thrown harder than anyone walks: it wasn't their own feet, so they stay where they were.
                Vec3 v = who.getDeltaMovement();
                if (who != p || !com.jayptucker.heroesevolved.newpower.Soaring.riding(p, com.jayptucker.heroesevolved.newpower.Soaring.Kind.SURF))
                    if (v.horizontalDistance() > .7 && !(who instanceof ServerPlayer sp && StyleMotion.dashing(sp))) StyleMotion.push(who, new Vec3(0, Math.min(0, v.y), 0));
                stand = who.position();
                if (age % 10 == 0) for (LivingEntity foe : StyleHits.foes(p, stand, 6)) if (Iron.armed(foe))
                    foe.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 24, 2, false, false, true), p);
                return true;
            }
            @Override protected void end() {
                if (resist != null) resist.removeModifier(ANCHOR);
                ANCHORED_BODIES.remove(who.getUUID());
                if (who == p) flag(p, ANCHORED, false);
            }
        });
    }
    private static final java.util.Map<UUID, Long> ANCHORED_BODIES = new java.util.HashMap<>();
    static boolean anchored(LivingEntity who) { Long until = ANCHORED_BODIES.get(who.getUUID()); return until != null && who.level().getGameTime() < until; }
}
