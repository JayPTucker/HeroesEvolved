package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Thunderstrike: a spot is pointed at, a leader steps down to it for {@link ElectroGeometry#STRIKE_DELAY} ticks, and the sky
 * closes the circuit, harder than a palm can. Held, it is Storm Surge: one strike drawn in for each second, all along the line.
 */
final class SkyStrike {
    private static final int DRAWN = 60, WALKS = 60;
    /** What the sky's closing is worth beside a palm's, and what one strike does to whoever is under it. */
    private static final double HARDER = 1.5, STRIKE = 7.2;

    private SkyStrike() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                Vec3 spot = aim(p);
                if (spot == null) { ElectroMoves.say(p, "electro.heroesevolved.nothing_there"); return false; }
                ElectroMoves.pose(p, ArmPose.ELECTRO_CALL, STRIKE_DELAY + 6);
                Casts.start(new Call(p, spot));
            }
            case AIR -> {
                // It picks them up and throws them down with it.
                Vec3 spot = aim(p);
                if (spot == null) spot = Knots.ground(p, p.position());
                Casts.start(new Thrown(p, spot));
            }
            case SPRINT -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_TRAIL, 14);
                Casts.start(new Walking(p));
            }
            case SNEAK -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_COIL, 14);
                ElectroMoves.show(p, Piece.ELECTRO_WARN, p.position(), p.position(), 4, null);
                ElectroMoves.later(p, 10, () -> self(p));
            }
            case DODGE -> {
                LivingEntity foe = ElectroMoves.attacker(p, 24);
                Vec3 spot = foe == null ? aim(p) : foe.position();
                if (spot == null) return false;
                ElectroMoves.pose(p, ArmPose.ELECTRO_CALL, 16);
                mark(p, spot, 8, true, 0);
            }
        }
        return true;
    }

    private static Vec3 aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        double reach = AbilityRanges.ranged(48);
        LivingEntity foe = StyleHits.aimed(p, reach, .6);
        if (foe != null) return ElectroService.ground(p.serverLevel(), foe.position().add(0, .5, 0));
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
    }

    /** Points at a spot: the ring shows, and it lands there {@code ticks} on, whatever has moved. */
    static void mark(ServerPlayer p, Vec3 at, int ticks, boolean closes, int again) {
        ElectroMoves.show(p, Piece.ELECTRO_WARN, at, at, STRIKE_RADIUS, null);
        ElectroMoves.sound(p, at, ModSounds.ELECTRO_POWER_UP.get(), 1, 1.1F);
        Casts.start(new Strike(p, at, ticks, closes, again));
    }

    /** On its way down: nothing done to its caller stops it. */
    static final class Strike extends ElectroMoves.Current {
        final Vec3 at;
        private final int due, again;
        private final boolean closes;
        Strike(ServerPlayer p, Vec3 at, int due, boolean closes, int again) { super(p); this.at = at; this.due = due; this.closes = closes; this.again = again; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age < due) return true;
            if (!level.hasChunkAt(BlockPos.containing(at))) return false;
            land(p, at, again > 0 || closes ? 1 : .8);
            if (closes) Circuit.close(p, HARDER, Circuit.How.SKY, null);
            if (again > 0) mark(p, at, again, false, 0);
            return false;
        }
    }
    public static int pending(ServerPlayer p) { return (int) Casts.all(Strike.class).stream().filter(s -> s.p == p).count(); }

    private static void land(ServerPlayer p, Vec3 at, double share) {
        var level = p.serverLevel();
        // Deep underground there is no sky: it comes off the ceiling, and smaller.
        boolean sky = level.canSeeSky(BlockPos.containing(at.add(0, 1, 0))) || level.clip(new ClipContext(at.add(0, 1, 0), at.add(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
        double size = sky ? 1 : .7, radius = STRIKE_RADIUS * (sky ? 1 : .8);
        LightningBolt bolt = ElectroService.reactionBolt(level, at, p);
        ElectroService.skyBolt(p, at, 28, size, 0);
        ElectroService.thunder(level, at, (float) size);
        float damage = (float) (ElectroMoves.damage(p, STRIKE) * share * size);
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), t -> StyleHits.hostile(p, t)
                && Targeting.reachSqr(t, at) <= radius * radius && ElectroService.visible(p, at.add(0, .08, 0), Casts.centre(t)))) {
            // Vanilla's lightning reactions: witches, zombified piglins and the rest.
            if (bolt != null) t.thunderHit(level, bolt);
            ElectroService.shock(p, t, damage);
            StyleMotion.push(t, t.getDeltaMovement().add(0, .35, 0));
            Circuit.link(p, t, 1, false);
        }
        // A real strike is a lot of current: ten bolts' worth into whatever it lands on, and on through metal and water.
        BlockPos floor = BlockPos.containing(at.subtract(0, .1, 0));
        ElectroService.energize(level, floor, p, COMMON.gridLightningCharge.get() * 10);
        Conduction.intoBlock(p, level, floor, at, damage);
        Sparks.fulgurite(p, at, floor);
        ElectroService.flashLight(level, at.add(0, 1, 0), 5);
        CameraShakePayload.sendAround(level, at, 24, (float) (1.2 * size), 10);
        ScreenTintPayload.sendAround(level, at, 24, 0x20FFFFFF, 4, ScreenTintPayload.Style.FLASH);
    }

    /** On themselves: every rung comes home, and everyone near is thrown. */
    private static void self(ServerPlayer p) {
        Vec3 at = p.position();
        ElectroService.skyBolt(p, at, 28, 1, 0);
        ElectroService.thunder(p.serverLevel(), at, 1);
        Circuit c = Circuit.of(p);
        if (c != null) c.clear(true);
        Rungs.RUNGS.fill(p);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 4.5)) {
            ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT * 1.3));
            StyleHits.away(t, at, StyleHits.level(p), 1.1, .5);
        }
        ElectroMoves.show(p, Piece.ELECTRO_PULSE, at, at, 4.5, null);
        ElectroMoves.pose(p, ArmPose.ELECTRO_RELEASE, 12);
        ElectroService.flashLight(p.serverLevel(), at.add(0, 1, 0), 5);
        CameraShakePayload.sendAround(p.serverLevel(), at, 16, .7F, 8);
    }

    /** The spot is fixed as the key goes down; the ring shows at once, and only holding on turns it into the storm. */
    static final class Call extends ElectroMoves.Busy {
        private final Vec3 spot;
        private int drawn;
        private boolean coils;
        Call(ServerPlayer p, Vec3 spot) { super(p); this.spot = spot; }

        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.STRIKE.key);
            if (!coils) {
                if (!held) {
                    boolean storm = ElectroMoves.has(p, "bring_the_weather");
                    mark(p, spot, STRIKE_DELAY - age, true, ElectroMoves.has(p, "strikes_twice") ? 20 : 0);
                    if (storm) weather();
                    return false;
                }
                if (age < Press.HOLD) return true;
                coils = true;
                ElectroMoves.flag(p, ElectroMoves.CALLING, true);
                ElectroMoves.pose(p, ArmPose.ELECTRO_COIL, DRAWN + 10);
                Vec3 floor = ElectroService.ground(level, p.position(), .04, 4);
                ElectroMoves.show(p, Piece.ELECTRO_FIELD, floor, floor, 5, p);
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, DRAWN + 20, 0, false, false));
                StyleMotion.push(p, new Vec3(0, .42, 0));
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_UP.get(), 1, 1);
            }
            int held2 = age - Press.HOLD;
            if (held2 % 20 == 1) { drawn++; ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .7F, .8F + .15F * drawn); }
            if (held2 % 4 == 0) ElectroMoves.show(p, Piece.ELECTRO_COIL, p.position(), p.position(), Math.min(1, held2 / (double) DRAWN), p);
            if (held && held2 < DRAWN && OverexertionService.drain(p, .25)) return true;
            release();
            return false;
        }

        /** One strike for each second, a third of a second apart, all along the line; the last of them closes it. */
        private void release() {
            ElectroMoves.pose(p, ArmPose.ELECTRO_RELEASE, 14);
            List<Vec3> spots = new ArrayList<>();
            for (LivingEntity t : Circuit.foes(p)) spots.add(ElectroService.ground(level, t.position().add(0, .5, 0)));
            if (spots.isEmpty()) spots.add(spot);
            for (int i = 0; i < drawn; i++) {
                Vec3 at = i < spots.size() ? spots.get(i * spots.size() / Math.max(1, Math.min(drawn, spots.size()))) : spots.get(i % spots.size()).add(level.random.nextGaussian() * 1.5, 0, level.random.nextGaussian() * 1.5);
                mark(p, at, 12 + i * 7, i == drawn - 1, 0);
            }
            if (ElectroMoves.has(p, "bring_the_weather")) weather();
        }

        private void weather() {
            Rungs.RUNGS.storm(p, 1200);
            if (level.dimensionType().hasSkyLight() && !level.isThundering()) level.setWeatherParameters(0, 1200, true, true);
            ElectroMoves.say(p, "electro.heroesevolved.weather");
        }

        @Override protected void end() {
            if (!coils) return;
            ElectroMoves.flag(p, ElectroMoves.CALLING, false);
            p.removeEffect(MobEffects.SLOW_FALLING);
        }
    }

    /** Picked up by it, and thrown down with it. */
    static final class Thrown extends ElectroMoves.Busy {
        private final Vec3 spot;
        Thrown(ServerPlayer p, Vec3 spot) {
            super(p); this.spot = spot;
            ElectroMoves.pose(p, ArmPose.ELECTRO_COIL, 10);
            StyleMotion.push(p, new Vec3(0, .9, 0));
            StyleMotion.cushion(p, 60);
            mark(p, spot, STRIKE_DELAY, true, 0);
        }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age == STRIKE_DELAY - DIVE_TICKS) {
                ElectroMoves.pose(p, ArmPose.ELECTRO_GROUND, DIVE_TICKS + 8);
                ElectroMoves.show(p, Piece.ELECTRO_DIVE, p.position().add(0, 1, 0), spot, STRIKE_RADIUS, null);
                StyleMotion.push(p, Vec3.ZERO); StyleMotion.evade(p, DIVE_TICKS + 4);
            }
            if (age < STRIKE_DELAY) return true;
            if (com.jayptucker.heroesevolved.speed.SpeedService.safe(p, spot)) StyleHits.blink(p, spot);
            StyleMotion.cushion(p, 20);
            return false;
        }
    }

    /** Strikes walk along behind a runner, one every four blocks. */
    static final class Walking extends ElectroMoves.Current {
        private Vec3 last;
        private int left = 6;
        Walking(ServerPlayer p) { super(p); last = p.position(); }
        @Override protected boolean tick() {
            if (p.position().distanceToSqr(last) >= 16) {
                Vec3 at = ElectroService.ground(level, last.add(0, .5, 0));
                Casts.start(new Strike(p, at, 6, false, 0));
                ElectroMoves.show(p, Piece.ELECTRO_WARN, at, at, STRIKE_RADIUS * .8, null);
                last = p.position(); left--;
            }
            return left > 0 && age < WALKS;
        }
    }
}
