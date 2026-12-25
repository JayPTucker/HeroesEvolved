package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vibe Blast. A tap is one ring off the palm; still held as it leaves, it pours ({@link VibeService#stream}), and finds the beat
 * for itself by its third ring. The other four are thrown with more of the body: straight down, off the shoulder at a run, both
 * palms low and wide, and point blank at whoever just missed.
 */
final class Rings {
    static final double SLAM = 4, SHOULDER = 6, WIDE = 6, POINT = 5;

    private Rings() {}

    static boolean press(ServerPlayer p, Press how, int tier) {
        Beats.Moment m = VibeService.takePrime(p) ? Beats.sure(p) : Beats.moment(p);
        return switch (how) {
            case TAP -> {
                if (!VibeService.ring(p, tier, m)) yield false;
                Casts.start(new Palm(p, tier));
                yield true;
            }
            case AIR -> slam(p, tier, m);
            case SPRINT -> shoulder(p, tier, m);
            case SNEAK -> wide(p, tier, m);
            case DODGE -> point(p, tier);
        };
    }

    /** The palm that threw the ring: held, it goes on into the steady blast. */
    static final class Palm extends VibeMoves.Shake {
        private final int tier;
        Palm(ServerPlayer p, int tier) { super(p); this.tier = tier; }
        @Override protected boolean tick() {
            if (!Press.held(p, VibeMoves.Move.BLAST.key)) return false;
            if (age < Press.HOLD) return true;
            VibeService.stream(p, tier);
            return false;
        }
    }

    static float damage(int tier) { return 4 + tier; }

    /** Straight down: the ground takes the ring, they go up, and everyone near where it lands is shaken. */
    private static boolean slam(ServerPlayer p, int tier, Beats.Moment m) {
        Vec3 ground = StyleOps.ground(p.serverLevel(), p.position());
        boolean near = ground.distanceToSqr(p.position()) < 16 * 16 && !ground.equals(p.position());
        VibeMoves.pose(p, ArmPose.VIBE_SLAM, 16);
        Vec3 go = p.getDeltaMovement().multiply(1, 0, 1).add(VibeMoves.pace(p).multiply(.4, 0, .4));
        Casts.launch(p, new Vec3(go.x, .86 + .24 * Bands.BANDS.share(p), go.z));
        VibeMoves.show(p, Piece.VIBE_SLAM, near ? ground : p.position().subtract(0, 3, 0), p.position(), SLAM, p);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_PULSE.get(), 1.1F, .75F);
        if (!near) return true;
        int falls = (int) Math.max(1, Math.round(ground.distanceTo(p.position()) / 4));
        VibeMoves.after(p, falls, () -> {
            for (LivingEntity t : StyleHits.foes(p, ground, SLAM)) {
                Beats.Blow blow = Beats.strike(p, t, damage(tier) * .9, m, true);
                if (blow.landed() && !blow.through()) StyleHits.away(t, ground, StyleHits.level(p), .55 * VibeMoves.thrown(p), blow.inTime() ? .5 : .3);
            }
            Plates.strike(p, ground);
            CameraShakePayload.sendAround(p.serverLevel(), ground, 14, .25F, 6);
            VibeMoves.sound(p, ground, ModSounds.VIBE_COLLAPSE.get(), .6F, 1.3F);
        });
        return true;
    }

    /** Off the shoulder, and they never break stride. Doors and gates fly open ahead of it. */
    private static boolean shoulder(ServerPlayer p, int tier, Beats.Moment m) {
        Vec3 way = StyleHits.level(p), from = StyleHits.chest(p);
        VibeMoves.pose(p, ArmPose.VIBE_SHOULDER, 12);
        VibeMoves.show(p, Piece.VIBE_BURST, from.add(way.scale(.6)), from.add(way.scale(SHOULDER)), 1.6, p);
        VibeMoves.sound(p, from, ModSounds.VIBE_PULSE.get(), 1, 1.1F);
        fling(p, from, way, SHOULDER);
        Set<LivingEntity> struck = new HashSet<>();
        VibeMoves.each(p, 3, age -> {
            double far = SHOULDER * age / 3.0;
            for (LivingEntity t : StyleHits.foes(p, from.add(way.scale(far * .6)), 2.4 + far * .3)) {
                Vec3 to = Casts.centre(t).subtract(from);
                double along = to.dot(way);
                if (along < 0 || along > far + .8 || to.subtract(way.scale(along)).length() > 1.2 + along * .2 + t.getBbWidth() * .5 || !struck.add(t)) continue;
                Beats.Blow blow = Beats.strike(p, t, damage(tier), m, true);
                if (blow.landed() && !blow.through()) StyleHits.shove(t, way.scale((blow.inTime() ? 1.4 : .8) * VibeMoves.thrown(p)).add(0, .28, 0));
            }
        });
        return true;
    }

    /** Doors, gates and trapdoors in front fly open, iron ones too. */
    static void fling(ServerPlayer p, Vec3 from, Vec3 way, double reach) {
        Set<BlockPos> seen = new HashSet<>();
        for (double d = .5; d <= reach; d += .5) for (int side = -1; side <= 1; side++) for (int y = -1; y <= 1; y++) {
            BlockPos at = BlockPos.containing(from.add(way.scale(d)).add(StyleHits.right(way).scale(side * .8)).add(0, y * .9, 0));
            if (!seen.add(at) || !p.level().hasChunkAt(at)) continue;
            BlockState s = p.level().getBlockState(at);
            if (!s.hasProperty(BlockStateProperties.OPEN) || s.getValue(BlockStateProperties.OPEN) || !WorldMutationPolicy.mayAffect(p, p.serverLevel(), at)) continue;
            if (s.getBlock() instanceof DoorBlock door) door.setOpen(p, p.level(), s, at, true);
            else if (s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock) p.level().setBlock(at, s.setValue(BlockStateProperties.OPEN, true), 10);
            else continue;
            VibeMoves.sound(p, Vec3.atCenterOf(at), SoundEvents.IRON_DOOR_OPEN, .8F, 1.3F);
        }
    }

    /** Both palms, low and wide: everyone near falls into one beat. */
    private static boolean wide(ServerPlayer p, int tier, Beats.Moment m) {
        VibeMoves.pose(p, ArmPose.VIBE_WIDE, 18);
        VibeMoves.show(p, Piece.VIBE_WIDE, p.position().add(0, .5, 0), p.position().add(StyleHits.level(p)), WIDE, p);
        VibeMoves.sound(p, p.position(), ModSounds.VIBE_PULSE.get(), 1.2F, .6F);
        VibeMoves.after(p, 4, () -> {
            List<LivingEntity> near = StyleHits.foes(p, p.position(), WIDE);
            for (LivingEntity t : near) Beats.strike(p, t, damage(tier) * .6, m, true);
            Beats.share(p, near.stream().filter(LivingEntity::isAlive).toList());
        });
        return true;
    }

    /** Point blank, and always in time. */
    private static boolean point(ServerPlayer p, int tier) {
        LivingEntity t = VibeMoves.attacker(p, POINT + 1);
        Vec3 hand = VibeMoves.hand(p), to = t == null ? hand.add(p.getLookAngle().scale(2.5)) : Casts.centre(t);
        VibeMoves.pose(p, ArmPose.VIBE_POINT, 13);
        VibeMoves.show(p, Piece.VIBE_POINT, hand, to, 1, p);
        VibeMoves.sound(p, hand, ModSounds.VIBE_PULSE.get(), 1.2F, 1.4F);
        if (t == null) return true;
        Beats.Blow blow = Beats.strike(p, t, damage(tier) * 1.4, Beats.sure(p), true);
        if (blow.landed() && !blow.through()) StyleHits.away(t, p.position(), p.getLookAngle(), 1.25 * VibeMoves.thrown(p), .4);
        CameraShakePayload.sendAround(p.serverLevel(), to, 10, .3F, 5);
        return true;
    }

    /** How far a ring goes with this many bands on. */
    static double range(ServerPlayer p) { return ProjectileRanges.VIBE_PALM * (1 + .35 * Bands.BANDS.share(p)); }
}
