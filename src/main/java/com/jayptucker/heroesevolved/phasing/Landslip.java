package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.phasing.EarthGeometry.*;

/**
 * Landslip (the Mountain lane, December 2026, in Set in Stone's old slot): the ground at a spot fixed at the press warns,
 * then slumps into a bowl, and every foe standing on it slides down its own line into the middle ({@link EarthGeometry#slipAt})
 * and is slowed. The free second press heaves the bowl back up under everyone gathered in it.
 * <p>
 * Nothing is placed or broken: the bowl is drawn ({@code EARTH_SLIP}), and only bodies move, each swept so it never
 * passes through a wall and set on the ground where it ends. A boss (or anything already held in the ground) never
 * slides; a boss in the bowl still takes the heave, but is not thrown. The heave is the ground thrown at them
 * ({@code thrown}), never a punch.
 */
public final class Landslip {
    private static final class Slide {
        final LivingEntity body;
        final Vec3 start;
        Slide(LivingEntity body, Vec3 start) { this.body = body; this.start = start; }
    }

    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final Vec3 centre;
        final BlockState block;
        final int tier;
        final List<Slide> slides = new ArrayList<>();
        int age;
        boolean heaveAsked;
        Run(ServerPlayer owner, Vec3 centre, BlockState block, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.centre = centre; this.block = block; this.tier = tier;
        }
        /** Ticks since the ground gave way (negative while the ring still warns). */
        int slid() { return age - SLIP_WARN; }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Landslip() {}

    /** The heave's damage: {@code HEAVE_DAMAGE + tier / 2}, before Root. */
    public static float heaveDamage(int tier) { return HEAVE_DAMAGE + tier * .5F; }

    /** Whether {@code p} has a Landslip warning, sliding or open (tests and the preview). */
    public static boolean active(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** Where {@code p}'s bowl is, or null. */
    public static Vec3 centre(ServerPlayer p) { Run run = RUNS.get(p.getUUID()); return run == null ? null : run.centre; }

    /** The press: the spot under the foe in sight, or the earth aimed at, starts to warn. False, and free, if it can't. */
    static boolean cast(ServerPlayer p, int tier) {
        if (RUNS.containsKey(p.getUUID())) return false;
        if (DensityService.sinking(p)) { p.displayClientMessage(Component.translatable("density.heroesevolved.underground"), true); return false; }
        ServerLevel level = p.serverLevel();
        boolean metal = SkillTreeService.has(p, DensitySkills.METAL);
        LivingEntity foe = Targeting.livingEntityInSight(p, SLIP_RANGE, t -> ExpansionSkills.hostile(p, t));
        BlockPos ground = foe == null ? null : EarthGeometry.ground(level, foe.position().add(0, .5, 0));
        if (ground == null) {
            // The ground aimed at: a floor, or the foot of a wall (in front of the face that was hit).
            BlockPos front = p.pick(SLIP_RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    ? hit.getBlockPos().relative(hit.getDirection()) : null;
            ground = front == null || !level.hasChunkAt(front) ? null : EarthGeometry.ground(level, Vec3.atCenterOf(front), 4);
            if (ground == null) {
                p.displayClientMessage(Component.translatable("density.heroesevolved.no_ground_there"), true);
                return false;
            }
        }
        BlockState state = level.hasChunkAt(ground) ? level.getBlockState(ground) : null;
        if (state == null || !level.getBlockState(ground.above()).getCollisionShape(level, ground.above()).isEmpty()
                || !Passage.passable(p, ground) || !EarthGeometry.earth(state, metal)) {
            p.displayClientMessage(Component.translatable("density.heroesevolved.no_earth_there"), true);
            return false;
        }
        Vec3 centre = Vec3.atBottomCenterOf(ground.above());
        RUNS.put(p.getUUID(), new Run(p, centre, state, tier));
        DensityService.track(p);
        ArmPosePayload.show(p, ArmPose.DENSITY_PRESS, 14);
        EarthGeometry.show(level, Piece.EARTH_SLIP_MARK, centre, centre.add(0, 1, 0), (float) SLIP_RADIUS, null, state);
        level.playSound(null, ground, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2F, .45F);
        level.playSound(null, ground, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1, .5F);
        return true;
    }

    /**
     * The free second press: the bowl heaves back up. Asked while it still warns or slides, it waits for the slide to end;
     * false with no bowl at all, so the key casts a new Landslip.
     */
    static boolean heave(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (run.slid() < SLIP_PULL) { run.heaveAsked = true; return true; }
        heaveNow(run);
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Run run : List.copyOf(RUNS.values())) {
            if (RUNS.get(run.owner.getUUID()) != run) continue;
            ServerPlayer p = run.owner;
            if (p.isRemoved() || !p.isAlive() || p.level() != run.level || !run.level.hasChunkAt(BlockPos.containing(run.centre))) { end(run); continue; }
            run.age++;
            int slid = run.slid();
            if (slid == 0) give(run);
            if (slid > 0 && slid <= SLIP_PULL) slide(run, slid);
            if (slid == SLIP_PULL) settle(run);
            if (slid >= SLIP_PULL && run.heaveAsked) { heaveNow(run); continue; }
            if (slid >= SLIP_PULL + SLIP_OPEN) end(run);
        }
    }

    /** The ring is full: the ground gives, and everyone standing on it starts to slide. */
    private static void give(Run run) {
        ServerPlayer p = run.owner;
        Vec3 c = run.centre;
        for (LivingEntity t : run.level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(SLIP_RADIUS + 1, 2, SLIP_RADIUS + 1),
                t -> ExpansionSkills.hostile(p, t) && !t.isPassenger() && Math.abs(t.getY() - c.y) < 1.5
                        && t.position().subtract(c).horizontalDistance() <= SLIP_RADIUS
                        && !DensityService.immovable(t) && !Signatures.boss(t) && !DensityService.embedded(t)))
            run.slides.add(new Slide(t, t.position()));
        ArmPosePayload.show(p, ArmPose.EARTH_CRUSH, 12);
        EarthGeometry.show(run.level, Piece.EARTH_SLIP, c, c.add(0, 1, 0), (float) SLIP_RADIUS, null, run.block);
        run.level.playSound(null, BlockPos.containing(c), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.6F, .35F);
        run.level.playSound(null, BlockPos.containing(c), SoundEvents.GRAVEL_STEP, SoundSource.PLAYERS, 1.4F, .4F);
        CameraShakePayload.sendAround(run.level, c, 20, .35F, SLIP_PULL);
    }

    /** One tick of the slide: each body a step further down its own line, never through a wall, on the ground where it is. */
    private static void slide(Run run, int slid) {
        for (Slide s : run.slides) {
            LivingEntity t = s.body;
            if (!t.isAlive() || t.isRemoved() || t.level() != run.level || DensityService.embedded(t)) continue;
            Vec3 goal = slipAt(run.centre, s.start, slid);
            Vec3 step = new Vec3(goal.x - t.getX(), 0, goal.z - t.getZ());
            if (step.lengthSqr() < 1.0E-4) continue;
            Vec3 next = SpeedService.swept(t, step);
            if (!run.level.hasChunkAt(BlockPos.containing(next))) continue;
            // Down the slope on the ground: a step up or a short drop is followed, never a fall through the floor.
            BlockPos floor = EarthGeometry.ground(run.level, next.add(0, 1.1, 0), 3);
            if (floor != null) next = new Vec3(next.x, floor.getY() + run.level.getBlockState(floor).getCollisionShape(run.level, floor).max(net.minecraft.core.Direction.Axis.Y), next.z);
            Earthworks.carry(t, next);
            t.setDeltaMovement(Vec3.ZERO);
            t.resetFallDistance();
            if (t instanceof Mob mob) mob.getNavigation().stop();
            if (slid % 3 == 0) Stones.dust(run.level, run.block, next.add(0, .1, 0), 3, .3);
        }
    }

    /** At the bottom: everyone who slid is slowed, sprawled in the bowl. */
    private static void settle(Run run) {
        for (Slide s : run.slides)
            if (s.body.isAlive() && !s.body.isRemoved()) s.body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLIP_SLOW, 1));
        run.level.playSound(null, BlockPos.containing(run.centre), SoundEvents.MUD_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
    }

    /** The heave: the bowl snaps back up under everyone in it, who takes the blow and is thrown up (a boss only takes it). */
    private static void heaveNow(Run run) {
        ServerPlayer p = run.owner;
        Vec3 c = run.centre;
        float damage = heaveDamage(run.tier) * DensityService.rooted(p);
        for (LivingEntity t : run.level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(HEAVE_REACH + 1, 2, HEAVE_REACH + 1),
                t -> ExpansionSkills.hostile(p, t) && Math.abs(t.getY() - c.y) < 2
                        && t.position().subtract(c).horizontalDistance() <= HEAVE_REACH + t.getBbWidth() * .5)) {
            StyleHits.hurt(t, p.damageSources().thrown(p, p), damage);
            if (DensityService.immovable(t) || Signatures.boss(t) || DensityService.embedded(t)) continue;
            Vec3 out = t.position().subtract(c).multiply(1, 0, 1);
            out = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(.15);
            t.setDeltaMovement(out.add(0, HEAVE_LIFT, 0));
            t.hurtMarked = true;
            if (t instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
        }
        ArmPosePayload.show(p, ArmPose.EARTH_RAISE, 12);
        EarthGeometry.show(run.level, Piece.EARTH_SLIP_HEAVE, c, c.add(0, 1, 0), (float) SLIP_RADIUS, null, run.block);
        Stones.dust(run.level, run.block, c.add(0, .3, 0), 30, HEAVE_REACH * .5);
        run.level.playSound(null, BlockPos.containing(c), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.4F, .5F);
        run.level.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, .6F, .7F);
        CameraShakePayload.sendAround(run.level, c, 20, .5F, 8);
        DensityService.bankEarth(p, SLIP_RADIUS * 2);
        end(run);
    }

    private static void end(Run run) { RUNS.remove(run.owner.getUUID(), run); }

    static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    static void clear() { RUNS.clear(); }
}
