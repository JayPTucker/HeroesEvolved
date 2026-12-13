package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.BlockDebris;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.phasing.EarthGeometry.*;

/**
 * Rockfall (the Boulder lane, December 2026, in Shatterpoint's old slot): the bender heaves a boulder out of the ground
 * over the head and hurls it high at a spot fixed at the press, which a ring on the ground marks while it flies. It comes
 * down over walls and cover: the one earth move that reaches round a corner.
 * <p>
 * The boulder is a real block in flight ({@link BlockDebris}, made of the ground it came from), moved every server tick
 * along {@link EarthGeometry#rockfallAt}: the same path the drawing traces as its plan, so the warning ring fills exactly
 * as it lands. It hurts as a thrown rock does ({@code thrown}, never a punch), with the Root it was thrown with.
 */
public final class Rockfall {
    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final BlockDebris boulder;
        final BlockState block;
        final Vec3 from, over, land, centre;
        final double peak;
        final int tier;
        final float rooted;
        final boolean molten;
        int age;
        Run(ServerPlayer owner, BlockDebris boulder, BlockState block, Vec3 from, Vec3 over, Vec3 land, double peak, int tier,
            float rooted, boolean molten) {
            this.owner = owner; this.level = owner.serverLevel(); this.boulder = boulder; this.block = block; this.from = from;
            this.over = over; this.land = land; this.centre = land.add(0, ROCKFALL_SIZE * .5, 0); this.peak = peak;
            this.tier = tier; this.rooted = rooted; this.molten = molten;
        }
        Vec3 at(float t) { return rockfallAt(from, over, centre, peak, t); }
    }

    private static final List<Run> RUNS = new ArrayList<>();

    private Rockfall() {}

    /** The damage the boulder lands with: {@code ROCKFALL_DAMAGE + tier / 2}, before Root. */
    public static float damage(int tier) { return ROCKFALL_DAMAGE + tier * .5F; }

    /** Whether one of {@code p}'s boulders is in the air (tests and the preview). */
    public static boolean flying(ServerPlayer p) { return RUNS.stream().anyMatch(r -> r.owner == p); }

    /** Where {@code p}'s boulder will land, or null (tests). */
    public static Vec3 landing(ServerPlayer p) { return RUNS.stream().filter(r -> r.owner == p).map(r -> r.land).findFirst().orElse(null); }

    /** The press: tear up a boulder and throw it at the spot aimed at (under a foe in sight). False, and free, if it can't. */
    static boolean cast(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        if (DensityService.sinking(p)) { p.displayClientMessage(Component.translatable("density.heroesevolved.underground"), true); return false; }
        BlockState ground = DensityService.footing(p);
        if (ground == null) { p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true); return false; }
        Vec3 land = target(p);
        if (land == null) { p.displayClientMessage(Component.translatable("density.heroesevolved.no_ground_there"), true); return false; }
        // Torn out of the ground in front, as a lifted stone is, and over the head.
        Vec3 hover = hover(p, 1);
        BlockPos under = EarthGeometry.ground(level, hover.subtract(0, ROCK_HEIGHT, 0));
        Vec3 from = under == null ? hover.subtract(0, ROCK_HEIGHT, 0) : Vec3.atCenterOf(under).add(0, .2, 0);
        Vec3 over = p.position().add(forward(p.getYRot()).scale(.35)).add(0, ROCKFALL_OVERHEAD, 0);
        if (!open(level, over)) { p.displayClientMessage(Component.translatable("density.heroesevolved.no_room_overhead"), true); return false; }
        Vec3 centre = land.add(0, ROCKFALL_SIZE * .5, 0);
        int step = -1;
        for (int i = 0; i < ROCKFALL_PEAKS.length && step < 0; i++) if (clear(p, over, centre, ROCKFALL_PEAKS[i])) step = i;
        if (step < 0) { p.displayClientMessage(Component.translatable("density.heroesevolved.no_clear_throw"), true); return false; }
        if (p.level().dimensionType().ultraWarm() && Material.of(ground) != Material.METAL) ground = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockDebris boulder = new BlockDebris(level, EarthGeometry.construct(ground), ROCKFALL_SIZE * .45F);
        boulder.setPos(from);
        boulder.setCustomName(Component.translatable("entity.heroesevolved.earth_rock"));
        level.addFreshEntity(boulder);
        boulder.resize(ROCKFALL_SIZE, ROCKFALL_RISE);
        DensityService.track(p);
        Run run = new Run(p, boulder, ground, from, over, land, ROCKFALL_PEAKS[step], tier, DensityService.rooted(p), ground.is(Blocks.MAGMA_BLOCK));
        RUNS.add(run);
        // Arms straining overhead as it climbs; the hurl comes when it is up (tick).
        ArmPosePayload.show(p, ArmPose.EARTH_HEAVE, ROCKFALL_RISE + 2);
        EarthGeometry.show(level, Piece.EARTH_LIFT, from, from.add(0, 1, 0), 1.4F, null, ground);
        EarthGeometry.show(level, Piece.EARTH_ROCKFALL_MARK, land, over, (float) (ROCKFALL_RADIUS + 10 * step), null, ground);
        level.playSound(null, BlockPos.containing(from), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.1F, .5F);
        level.playSound(null, BlockPos.containing(from), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, .9F, .45F);
        Stones.dust(level, ground, from, 10, .5);
        return true;
    }

    /** Where the boulder lands: under the foe in sight, else the ground aimed at (feet level, on top of it). */
    private static Vec3 target(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        LivingEntity foe = Targeting.livingEntityInSight(p, ROCKFALL_RANGE, t -> ExpansionSkills.hostile(p, t));
        BlockPos ground = foe == null ? null : EarthGeometry.ground(level, foe.position().add(0, .5, 0));
        if (ground == null) {
            // The ground aimed at: on top of a floor, or at the foot of a wall (in front of the face that was hit).
            if (!(p.pick(ROCKFALL_RANGE, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
            BlockPos front = hit.getBlockPos().relative(hit.getDirection());
            if (!level.hasChunkAt(front)) return null;
            ground = EarthGeometry.ground(level, Vec3.atCenterOf(front), 4);
        }
        if (ground == null || !level.hasChunkAt(ground) || !open(level, Vec3.atBottomCenterOf(ground.above()).add(0, .5, 0))) return null;
        return Vec3.atBottomCenterOf(ground.above());
    }

    /** True if nothing solid stands at {@code at}. */
    private static boolean open(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return level.hasChunkAt(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** True if an arc {@code peak} high from {@code over} to {@code centre} meets no block on the way. */
    private static boolean clear(ServerPlayer p, Vec3 over, Vec3 centre, double peak) {
        Vec3 last = over;
        for (int i = 1; i <= 16; i++) {
            Vec3 next = rockfallAt(Vec3.ZERO, over, centre, peak, ROCKFALL_RISE + ROCKFALL_FLIGHT * i / 16F);
            if (!p.level().hasChunkAt(BlockPos.containing(next))) return false;
            if (p.level().clip(new ClipContext(last, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.BLOCK)
                return false;
            last = next;
        }
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Run run : List.copyOf(RUNS)) {
            if (!RUNS.contains(run)) continue;
            ServerPlayer p = run.owner;
            if (p.isRemoved() || !p.isAlive() || p.level() != run.level || run.boulder.isRemoved()) { end(run); continue; }
            run.age++;
            Vec3 at = run.at(run.age);
            run.boulder.setPos(at);
            if (run.age > ROCKFALL_RISE) {
                run.boulder.setYRot(run.age * 13);
                run.boulder.setXRot(run.age * 9);
                if (run.age % 3 == 0) Stones.dust(run.level, run.block, at, 3, ROCKFALL_SIZE * .3);
            }
            if (run.age == ROCKFALL_RISE) hurl(run);
            if (run.age >= ROCKFALL_LANDS) land(run);
        }
    }

    /** The boulder is up: both fists bring it over and down, and it leaves the hands. */
    private static void hurl(Run run) {
        ServerPlayer p = run.owner;
        ArmPosePayload.show(p, ArmPose.EARTH_SLAM, 10);
        run.level.playSound(null, BlockPos.containing(run.over), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, .5F);
        run.level.playSound(null, BlockPos.containing(run.over), SoundEvents.WARDEN_DIG, SoundSource.PLAYERS, .7F, 1.2F);
        DensityService.bankEarth(p, run.over.distanceTo(run.land) * .25);
    }

    /** It comes down: everyone within the ring is hurt, thrown back off the spot and slowed; the boulder breaks. */
    private static void land(Run run) {
        ServerPlayer p = run.owner;
        Vec3 land = run.land;
        float damage = damage(run.tier) * run.rooted;
        for (LivingEntity t : run.level.getEntitiesOfClass(LivingEntity.class, new AABB(land, land).inflate(ROCKFALL_RADIUS + 1, 2.5, ROCKFALL_RADIUS + 1),
                t -> ExpansionSkills.hostile(p, t) && Math.abs(t.getY() - land.y) < 2.5
                        && t.position().subtract(land).horizontalDistance() <= ROCKFALL_RADIUS + t.getBbWidth() * .5)) {
            StyleHits.hurt(t, p.damageSources().thrown(run.boulder, p), damage);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ROCKFALL_SLOW, 1));
            if (run.molten) t.igniteForSeconds(4);
            if (DensityService.immovable(t) || Signatures.boss(t)) continue;
            Vec3 away = t.position().subtract(land).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? forward(p.getYRot()) : away.normalize();
            StyleHits.shove(t, away.scale(.55).add(0, .35, 0));
        }
        EarthGeometry.show(run.level, Piece.EARTH_ROCKFALL, land, land.add(0, 1, 0), (float) ROCKFALL_RADIUS, null, run.block);
        Stones.dust(run.level, run.block, land.add(0, .4, 0), 40, ROCKFALL_RADIUS * .5);
        run.level.playSound(null, BlockPos.containing(land), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, .9F, .6F);
        run.level.playSound(null, BlockPos.containing(land), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .8F, .4F);
        run.level.playSound(null, BlockPos.containing(land), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
        CameraShakePayload.sendAround(run.level, land, 22, .55F, 10);
        end(run);
    }

    private static void end(Run run) {
        RUNS.remove(run);
        if (!run.boulder.isRemoved()) run.boulder.discard();
    }

    static void forget(ServerPlayer p) {
        for (Run run : List.copyOf(RUNS)) if (run.owner == p) end(run);
    }

    static void clear() {
        for (Run run : List.copyOf(RUNS)) if (!run.boulder.isRemoved()) run.boulder.discard();
        RUNS.clear();
    }
}
