package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Jawbreaker (Geokinesis and Quake): the geokinetic stamps and a ring of stone teeth rises round the foe; the quaker
 * punches the ground and a fault splits it from their fist straight through the foe, the two halves of the ring heaving
 * apart with it; then the geokinetic clenches and the teeth snap shut over the foe like a jaw.
 *
 * <p>The teeth are drawn, never placed: {@link #tooth} says where each stands at every tick, for both halves of the
 * drawing.</p>
 */
public final class Jawbreaker implements PowerCombos.Combo {
    public static final Jawbreaker COMBO = new Jawbreaker();

    /**
     * The teeth rise from RISE and are up at UP; the quaker's fist lands at SPLIT and the ring has heaved open by OPEN;
     * the teeth snap shut from SNAP to LAND, and sink back into the ground from SINK.
     */
    public static final int RISE = 4, UP = 10, SPLIT = 15, OPEN = 21, LAND = 29, SNAP = LAND - 3, SINK = LAND + 8, TICKS = LAND + 20;
    /** Teeth in the ring. */
    public static final int TEETH = 8;
    /** How far each half of the ring heaves apart when the ground splits. */
    public static final double PART = .85;

    private Jawbreaker() {}

    /** The ring's radius round a foe this wide. */
    public static double ring(float width) { return Math.max(1.6, width * .5 + 1.1); }

    /** How long a tooth is round a foe this big: long enough that, swung in, the points meet over its head. */
    public static double length(float width, float height) {
        double over = height + .35, in = ring(width) - .15;
        return Math.sqrt(over * over + in * in) + .05;
    }

    /** The way the fault runs: from the quaker, through the foe. */
    public static Vec3 split(Vec3 feet, Vec3 quaker) {
        Vec3 d = feet.subtract(quaker).multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
    }

    /**
     * Tooth {@code i} at {@code t}: its foot and its tip. Each leans a little in as it rises, stands up and rides out with
     * its half of the ground when it splits, then swings in to meet the others over the foe's head as the jaw snaps.
     */
    public static Vec3[] tooth(Vec3 feet, Vec3 quaker, float width, float height, int i, float t) {
        double ring = ring(width), len = length(width, height);
        double a = (i + .5) * Math.PI * 2 / TEETH;
        Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), fault = split(feet, quaker), across = new Vec3(-fault.z, 0, fault.x);
        float risen = Mth.clamp((t - RISE) / (float) (UP - RISE), 0, 1), parted = Mth.clamp((t - SPLIT) / (float) (OPEN - SPLIT), 0, 1),
                shut = Mth.clamp((t - SNAP) / (float) (LAND - SNAP), 0, 1), sunk = Mth.clamp((t - SINK) / 10F, 0, 1);
        risen = 1 - (1 - risen) * (1 - risen);
        parted = parted * parted * (3 - 2 * parted) * (1 - shut);
        shut = shut * shut;
        double side = Math.signum(out.dot(across));
        Vec3 base = feet.add(out.scale(ring)).add(across.scale(side * PART * parted));
        // Leaning: a little in as it stands, upright when the ground parts, then most of the way over the foe.
        double reach = ring + PART * parted, lean = Mth.lerp(shut, Mth.lerp(parted, .22, -.08), Math.asin(Math.min(.95, (reach - .15) / len)));
        double l = len * (1 - .25 * (1 - risen)) * (1 - sunk);
        Vec3 axis = out.scale(-Math.sin(lean)).add(0, Math.cos(lean), 0);
        base = base.add(0, -len * (1 - risen) - len * sunk * .4, 0);
        return new Vec3[]{base, base.add(axis.scale(l))};
    }

    @Override public String id() { return "jawbreaker"; }
    @Override public ResourceLocation first() { return ModAbilities.PHASING_ID; }
    @Override public ResourceLocation second() { return ModAbilities.QUAKE_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }
    @Override public double rise() { return 4; }

    @Override public void start(Run run) {
        ServerPlayer geo = run.first, quake = run.second;
        ArmPosePayload.show(geo, ArmPose.EARTH_STOMP, UP);
        int foe = run.target.getId();
        // Both halves are told where the quaker stood: the fault runs from there. They stand on the ground, under a foe
        // hovering a little way up too, and are tall enough to close over it.
        PowerCombos.show(run.level(), Piece.COMBO_JAW_TEETH, run.ground, quake.position(), run.tall(), geo, foe);
        PowerCombos.show(run.level(), Piece.COMBO_JAW_SPLIT, run.ground, quake.position(), run.tall(), quake, foe);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age == RISE) {
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.BASALT_BREAK, 1.3F, .5F);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.ROOTED_DIRT_BREAK, 1F, .6F);
        }
        if (age == UP) PowerCombos.sound(run.level(), run.anchor, SoundEvents.STONE_PLACE, 1.2F, .6F);
        if (age == SPLIT - 3) ArmPosePayload.show(run.second, ArmPose.QUAKE_PUNCH_DOWN, 12);
        if (age == SPLIT) {
            PowerCombos.sound(run.level(), run.second.position(), SoundEvents.GENERIC_EXPLODE.value(), .9F, .6F);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.DEEPSLATE_BREAK, 1.4F, .5F);
            CameraShakePayload.sendAround(run.level(), run.anchor, 18, .25F, 8);
        }
        if (age > SPLIT && age < OPEN && age % 2 == 0) PowerCombos.sound(run.level(), run.anchor, SoundEvents.GRAVEL_BREAK, 1F, .5F);
        if (age == SNAP - 2) ArmPosePayload.show(run.first, ArmPose.EARTH_CRUSH, 12);
    }

    @Override public void land(Run run) {
        ServerPlayer geo = run.first, quake = run.second;
        // The jaw is the geokinetic's, the split the quaker's.
        PowerCombos.strike(run, geo, damage -> {
            StyleHits.hurt(geo, run.target, damage * .5F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            StyleHits.hurt(quake, run.target, damage * .5F);
        });
        PowerCombos.splash(run, quake, (other, damage) -> StyleHits.hurt(quake, other, damage));
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.DEEPSLATE_BREAK, 1.5F, .7F);
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.ANVIL_LAND, .6F, .5F);
        CameraShakePayload.sendAround(run.level(), run.anchor, 20, .3F, 8);
    }
}
