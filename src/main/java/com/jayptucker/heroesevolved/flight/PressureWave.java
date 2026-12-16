package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A flyer's pressure wave off a surface: Meteor Drop's landing and a Skyburst driven into the ground. One rule for who
 * it hits (Flight's {@code hostile}, in sight of the flyer), how it throws them (out along the ground and up) and how it
 * looks (the impact rings on the struck face, chips of that block thrown off it). It never breaks blocks or lights fires.
 */
public final class PressureWave {
    private PressureWave() {}

    /**
     * @param center  where the flyer struck (their feet)
     * @param surface the point on the struck face the rings open from
     * @param normal  the struck face's outward normal
     * @param thrown  outward speed given to each target, in blocks a tick
     * @param lift    upward speed added to it
     * @return the creatures it hit
     */
    public static List<LivingEntity> blast(ServerPlayer player, DamageSource source, Vec3 center, Vec3 surface,
                                           Vec3 normal, double radius, float damage, double thrown, double lift,
                                           float shake) {
        return blast(player, source, center, surface, normal, radius, damage, thrown, lift, shake,
                target -> FlightSkillService.hostile(player, target));
    }

    /** As above, striking only those {@code who} picks (a cruise dive's strike takes only foes). */
    public static List<LivingEntity> blast(ServerPlayer player, DamageSource source, Vec3 center, Vec3 surface,
                                           Vec3 normal, double radius, float damage, double thrown, double lift,
                                           float shake, java.util.function.Predicate<LivingEntity> who) {
        ServerLevel level = player.serverLevel();
        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                target -> who.test(target)
                        && Targeting.reachSqr(target, center) <= radius * radius && player.hasLineOfSight(target));
        for (LivingEntity target : hit) {
            target.hurt(source, damage);
            Vec3 away = target.position().subtract(center).multiply(1, 0, 1);
            if (away.lengthSqr() < .01) away = new Vec3(1, 0, 0);
            target.setDeltaMovement(away.normalize().scale(thrown).add(0, lift, 0));
            target.hurtMarked = true;
        }
        SetPiecePayload.send(level, Piece.FLIGHT_IMPACT, surface, surface.add(normal), (float) radius, null);
        BlockState struck = level.getBlockState(BlockPos.containing(surface.subtract(normal.scale(.3))));
        if (!struck.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, struck), surface.x, surface.y + .1, surface.z,
                    (int) Math.round(radius * 8), radius * .35, .15, radius * .35, .25);
        CameraShakePayload.sendAround(level, center, radius * 4, shake, 12);
        return hit;
    }
}
