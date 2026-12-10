package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Live Water (Hydrokinesis and Electrokinesis): the waterbender draws water up out of the ground in ropes and closes it
 * into a sphere round the foe; the electrokinetic drives a lance of lightning into it; the current fills the water, and
 * the sphere bursts, soaking everyone near, and the current runs on through every soaked foe in reach, one to the next.
 *
 * <p>The water is drawn by {@code HydroArt}, the lance, the charged water and the chain by {@code ElectroArt}, on these
 * beats; {@link #center} and {@link #radius} place the sphere for both.</p>
 */
public final class LiveWater implements PowerCombos.Combo {
    public static final LiveWater COMBO = new LiveWater();

    /** Ropes of water rise from the ground until DRAWN, close round the foe by CLOSED; the lance strikes at BOLT. */
    public static final int DRAWN = 10, CLOSED = 18, BOLT = 24, LAND = 32, TICKS = 50;
    /** How far the current runs on through soaked foes after the burst, and through how many. */
    public static final double CHAIN_RADIUS = 8;
    public static final int CHAIN_COUNT = 6;
    /** Ticks between one hop of the chain and the next. */
    public static final int HOP = 2;

    private LiveWater() {}

    /** The sphere's middle: the foe's waist. */
    public static Vec3 center(Vec3 feet, float height) { return feet.add(0, height * .5, 0); }

    /** The sphere's size round a foe this tall and wide. */
    public static float radius(float height, float width) { return Math.max(height * .62F, width * .8F) + .35F; }

    @Override public String id() { return "live_water"; }
    @Override public ResourceLocation first() { return ModAbilities.HYDROKINESIS_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer hydro = run.first, electro = run.second;
        ArmPosePayload.show(hydro, ArmPose.WATER_RAISE, CLOSED);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CUP, BOLT - 3);
        // Scale: the foe's height (the art reads its width from the foe, whose id is in the seed).
        float height = run.height();
        PowerCombos.show(run.level(), Piece.COMBO_WATER_SPHERE, run.anchor, electro.position(), height, hydro, run.target.getId());
        PowerCombos.show(run.level(), Piece.COMBO_WATER_BOLT, run.anchor, hydro.position(), height, electro, run.target.getId());
        PowerCombos.sound(run.level(), run.anchor, SoundEvents.BUCKET_FILL, 1F, .7F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        if (age < DRAWN && age % 3 == 0) PowerCombos.sound(run.level(), run.anchor, SoundEvents.WATER_AMBIENT, .6F, 1.4F);
        if (age == CLOSED) {
            HydroService.soak(run.target, 200);
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .9F, .8F);
            ArmPosePayload.show(run.first, ArmPose.WATER_PUSH, LAND - CLOSED);
        }
        if (age == BOLT - 3) ArmPosePayload.show(run.second, ArmPose.ELECTRO_LANCE, 14);
        if (age == BOLT) {
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.4F);
            PowerCombos.shudder(run.target);
        }
        if (age > BOLT && age < LAND && age % 2 == 0)
            PowerCombos.sound(run.level(), run.anchor, SoundEvents.BEEHIVE_WORK, .8F, 1.2F + (age - BOLT) * .06F);
    }

    @Override public void land(Run run) {
        ServerPlayer hydro = run.first, electro = run.second;
        ArmPosePayload.show(hydro, ArmPose.WATER_BURST, 10);
        // Water carries current: a soaked foe takes half again from a shock, so the blow is sent in at two thirds. Only if
        // it is wet: the Wither and the Ender Dragon take no effects, so the sphere never soaks them, and at two thirds
        // they took a third less than from any other combo.
        PowerCombos.strike(run, electro, damage -> ElectroService.shock(electro, run.target, wet(run.target) ? damage / 1.5F : damage));
        // The sphere bursts over everyone near...
        for (LivingEntity near : PowerCombos.others(run, hydro, PowerCombos.SPLASH_RADIUS, 12))
            if (StyleHits.hostile(hydro, near)) HydroService.soak(near, 160);
        // ...and the current runs on through every soaked foe in reach, from each to the next nearest, one hop every HOP
        // ticks; each hop's bolt and its blow happen on the same tick.
        List<LivingEntity> wet = PowerCombos.others(run, electro, CHAIN_RADIUS, 24).stream()
                .filter(LiveWater::wet).limit(CHAIN_COUNT).toList();
        List<LivingEntity> order = chain(run.foe(), wet);
        float share = run.damage * PowerCombos.SPLASH;
        for (int k = 0; k < order.size(); k++) {
            LivingEntity from = k == 0 ? run.target : order.get(k - 1), to = order.get(k);
            int seed = run.target.getId() * 31 + k;
            PowerCombos.later(electro.getServer(), HOP * (k + 1), () -> hop(electro, from, to, share, seed));
        }
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.GENERIC_SPLASH, 1.4F, .7F);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.LIGHTNING_BOLT_THUNDER, .9F, 1.6F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .3F, 9);
    }

    /** One hop of the current: a bolt from one foe's waist to the next, and its blow. */
    private static void hop(ServerPlayer electro, LivingEntity from, LivingEntity to, float damage, int seed) {
        if (!to.isAlive() || electro.isRemoved() || !(to.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        Vec3 a = PowerCombos.middle(from, 1), b = PowerCombos.middle(to, 1);
        PowerCombos.show(level, Piece.COMBO_WATER_CHAIN, a, b, 1, null, seed);
        to.invulnerableTime = 0;
        // Wet foes take half again from a shock; the share is sent in at two thirds so it lands as the share.
        ElectroService.shock(electro, to, wet(to) ? damage / 1.5F : damage);
        PowerCombos.sound(level, b, SoundEvents.BEEHIVE_WORK, .9F, 1.8F);
    }

    /** Whether a shock on {@code body} takes half again ({@code ElectroService.shock} asks the same). */
    static boolean wet(LivingEntity body) { return HydroService.soaked(body) || body.isInWaterRainOrBubble(); }

    /** The order the current takes: from the struck foe to the nearest soaked one, then from that one to the next. */
    static List<LivingEntity> chain(Vec3 start, List<LivingEntity> wet) {
        List<LivingEntity> left = new java.util.ArrayList<>(wet), out = new java.util.ArrayList<>();
        Vec3 at = start;
        while (!left.isEmpty()) {
            LivingEntity next = left.getFirst();
            for (LivingEntity e : left) if (e.position().distanceToSqr(at) < next.position().distanceToSqr(at)) next = e;
            left.remove(next);
            out.add(next);
            at = next.position();
        }
        return out;
    }
}
