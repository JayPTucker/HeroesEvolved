package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Call the Tide, sprinting: it meets them as they run and they ride it, for as long as they have the stamina, faster on real
 * water. The key again leaps off the crest; the landing splashes everybody near.
 */
final class Riding {
    static final int EVERY = 5, COSTS = 2;
    private static final ResourceLocation STEP = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hydro_ride_step");

    private Riding() {}

    static boolean start(ServerPlayer p) {
        if (p.isPassenger() || p.isFallFlying() || Casts.running(p, Ride.class) != null) return false;
        Waters.Body b = Waters.take(p);
        if (b == null) return false;
        Casts.start(new Ride(p, b));
        return true;
    }
    static boolean leap(ServerPlayer p) {
        Ride ride = Casts.running(p, Ride.class);
        return ride != null && ride.leap();
    }
    static boolean riding(ServerPlayer p) { return Casts.running(p, Ride.class) != null; }
    static void stand(ServerPlayer p) {
        var step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) step.removeModifier(STEP);
    }
    static boolean onWater(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        return p.isInWater() || p.level().getFluidState(feet.below()).is(FluidTags.WATER) || p.level().getFluidState(feet).is(FluidTags.WATER);
    }

    static final class Ride extends HydroMoves.Flow {
        private Vec3 dir; private double vy; private int leapt = -1; private final Set<UUID> struck = new HashSet<>();
        Ride(ServerPlayer p, Waters.Body b) {
            super(p, b);
            dir = HydroMoves.level(p);
            if (b.away()) HydroMoves.show(p, Piece.HYDRO_CRACK, Waters.from(b), p.position().add(0, .3, 0), HydroMoves.look(p, 1), p);
            var step = p.getAttribute(Attributes.STEP_HEIGHT);
            if (step != null) step.addOrUpdateTransientModifier(new AttributeModifier(STEP, .65, AttributeModifier.Operation.ADD_VALUE));
            HydroMoves.flag(p, HydroMoves.RIDING, true);
            HydroMoves.pose(p, ArmPose.WATER_SURF, 12);
            HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, .8F);
            Waters.set(b, Waters.Shape.HELD, p.position(), p.position(), 0, List.of());
        }
        boolean leap() {
            if (leapt >= 0) return false;
            leapt = age;
            dir = HydroMoves.level(p);
            Casts.launch(p, dir.scale(.95).add(0, 1.2, 0));
            StyleMotion.cushion(p, 80);
            HydroMoves.flag(p, HydroMoves.LEAPING, true);
            HydroMoves.show(p, Piece.HYDRO_VAULT, p.position(), p.position().add(dir), 1.4, p);
            HydroMoves.pose(p, ArmPose.WATER_LEAP, 16);
            HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1.1F);
            return true;
        }
        @Override protected boolean tick() {
            if (!HydroService.canBend(p) || p.isPassenger()) return false;
            b.at = p.position();
            if (leapt >= 0) {
                int air = age - leapt;
                if (air > 3 && (p.onGround() || p.isInWater())) { land(); return false; }
                return air <= 60;
            }
            if (p.isShiftKeyDown()) return false;
            boolean sea = onWater(p);
            if (age % EVERY == 0 && !(sea && HydroMoves.has(p, "hydro_1_2")) && !OverexertionService.drain(p, COSTS)) return false;
            if (age % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_SURF, 12);
            // Steering turns toward the look a little at a time, like a board carving.
            Vec3 turn = dir.lerp(HydroMoves.level(p), .22);
            if (turn.lengthSqr() > 1e-4) dir = turn.normalize();
            vy = p.isInWater() ? .12 : p.onGround() ? 0 : (vy - .08) * .98;
            StyleMotion.push(p, dir.scale(sea ? HydroGeometry.RIDE_WATER_SPEED : HydroGeometry.RIDE_SPEED).add(0, vy, 0));
            p.resetFallDistance();
            Vec3 right = StyleHits.right(dir);
            for (LivingEntity t : StyleHits.foes(p, p.position().add(dir), 1.9)) {
                if (!struck.add(t.getUUID())) continue;
                HydroService.hit(p, t, HydroMoves.damage(p, 3.5));
                Casts.move(t, right.scale((t.position().subtract(p.position()).dot(right) >= 0 ? 1 : -1) * .85).add(dir.scale(.3)).add(0, .32, 0));
            }
            if (age % 6 == 0) HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SWIM, .6F, .7F);
            return true;
        }
        private void land() {
            Vec3 feet = p.position();
            for (LivingEntity t : StyleHits.foes(p, feet, 3.4)) {
                if (Math.abs(t.getY() - feet.y) > 2) continue;
                HydroService.hit(p, t, HydroMoves.damage(p, 5));
                StyleHits.away(t, feet, dir, Casts.boss(t) ? 0 : .7, Casts.boss(t) ? 0 : .38);
            }
            HydroMoves.show(p, Piece.HYDRO_RING, feet, feet.add(dir), 3.4, null);
            HydroMoves.sound(p, feet, SoundEvents.GENERIC_SPLASH, 1.2F, .8F);
            CameraShakePayload.sendAround(level, feet, 10, .14F, 4);
        }
        @Override void letGo() { stand(p); HydroMoves.flag(p, HydroMoves.RIDING, false); HydroMoves.flag(p, HydroMoves.LEAPING, false); HydroMoves.unpose(p); }
        @Override void settle() { Waters.home(b); }
    }
}
