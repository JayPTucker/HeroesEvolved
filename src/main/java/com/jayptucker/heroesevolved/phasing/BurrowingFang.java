package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.BlockDebris;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static com.jayptucker.heroesevolved.phasing.EarthGeometry.*;

/**
 * Burrowing Fang (the Listener lane, December 2026, in Uproot's old slot): a stamp sends fangs of rock off through the
 * ground after up to {@link EarthGeometry#FANG_COUNT} foes the bender feels standing on earth, the one in sight first,
 * then the nearest, behind walls too: Toph's sight turned into a strike. Each runs along under the surface at
 * {@link EarthGeometry#FANG_SPEED}, following its foe, and bursts up under it as a real column of the ground's own rock
 * ({@link BlockDebris}), hurting as a thrown rock does. A foe off the ground when its fang arrives is missed; a boss is hurt
 * but not thrown.
 * <p>
 * The run is drawn a step at a time ({@code EARTH_FANG_RUN}, one short piece per server tick), so the ridge on the
 * ground is always where the server has the fang. Nothing is placed or broken, and a fang that reaches an unloaded
 * chunk bursts where it is.
 */
public final class BurrowingFang {
    private static final class Fang {
        final ServerPlayer owner;
        final ServerLevel level;
        final LivingEntity prey;
        final int tier, delay;
        final float rooted;
        Vec3 pos;
        int age, burst = -1;
        BlockDebris rock;
        Vec3 burstAt;
        boolean struck;
        Fang(ServerPlayer owner, LivingEntity prey, Vec3 pos, int delay, int tier, float rooted) {
            this.owner = owner; this.level = owner.serverLevel(); this.prey = prey; this.pos = pos; this.delay = delay;
            this.tier = tier; this.rooted = rooted;
        }
    }

    private static final List<Fang> FANGS = new ArrayList<>();

    private BurrowingFang() {}

    /** The damage a fang bursts with: {@code FANG_DAMAGE + tier / 2}, before Root. */
    public static float damage(int tier) { return FANG_DAMAGE + tier * .5F; }

    /** How many of {@code p}'s fangs are still running or standing (tests and the preview). */
    public static int running(ServerPlayer p) { return (int) FANGS.stream().filter(f -> f.owner == p).count(); }

    /** The foes {@code p} feels and would send fangs after now: the one in sight first, then the nearest, up to the count. */
    public static List<LivingEntity> prey(ServerPlayer p) {
        boolean metal = SkillTreeService.has(p, GeoNodes.METAL);
        Predicate<LivingEntity> felt = t -> ExpansionSkills.hostile(p, t) && standing(t)
                && Math.abs(t.getY() - p.getY()) <= 8 && t.position().subtract(p.position()).horizontalDistance() <= FANG_REACH
                && EarthGeometry.earthUnder(t.level(), t.position(), metal) != null;
        List<LivingEntity> out = new ArrayList<>();
        LivingEntity seen = Targeting.livingEntityInSight(p, FANG_REACH, felt);
        if (seen != null) out.add(seen);
        p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(FANG_REACH, 8, FANG_REACH), felt).stream()
                .filter(t -> t != seen).sorted(Comparator.comparingDouble(p::distanceToSqr))
                .limit(FANG_COUNT - out.size()).forEach(out::add);
        return out;
    }

    /** On its feet on the ground: footsteps the earth can feel (nothing flying or swimming). */
    private static boolean standing(LivingEntity t) {
        if (t.isInWater() || t.isSpectator() || t.isPassenger()) return false;
        if (t.onGround()) return true;
        BlockPos below = BlockPos.containing(t.getX(), t.getY() - .2, t.getZ());
        return !t.level().getBlockState(below).getCollisionShape(t.level(), below).isEmpty();
    }

    /** The press: a stamp, and the fangs leave the nearest holes (or the feet) one after another. False, and free, with nobody to send them at. */
    static boolean cast(ServerPlayer p, int tier) {
        if (DensityService.sinking(p)) { p.displayClientMessage(Component.translatable("density.heroesevolved.underground"), true); return false; }
        BlockState ground = DensityService.footing(p);
        if (ground == null || !standing(p)) { p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true); return false; }
        List<LivingEntity> prey = prey(p);
        if (prey.isEmpty()) { p.displayClientMessage(Component.translatable("density.heroesevolved.nobody_felt"), true); return false; }
        DensityService.track(p);
        float rooted = DensityService.rooted(p);
        Vec3 feet = p.position();
        for (int i = 0; i < prey.size(); i++) {
            // Out of whichever hole of theirs is nearest to it; from under their own feet with none open.
            LivingEntity t = prey.get(i);
            Vec3 from = Pits.open(p).stream().map(Pits.Pit::middle).filter(m -> Math.abs(m.y - p.getY()) < 8)
                    .min(Comparator.comparingDouble(m -> m.distanceToSqr(t.position()))).orElse(feet);
            FANGS.add(new Fang(p, t, from, i * FANG_EVERY, tier, rooted));
        }
        // The stamp sends them down; the bender feels who they hunt.
        ArmPosePayload.show(p, ArmPose.EARTH_STOMP, 12);
        EarthGeometry.show(p.serverLevel(), Piece.EARTH_STOMP, feet, feet, (float) FANG_REACH, null, ground);
        DensityService.feel(p, FANG_REACH, 8, p.getY() - 8);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.1F, .45F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.PLAYERS, .8F, 1.4F);
        return true;
    }

    static void tick(MinecraftServer server) {
        for (Fang f : List.copyOf(FANGS)) {
            if (!FANGS.contains(f)) continue;
            if (f.owner.isRemoved() || !f.owner.isAlive() || f.owner.level() != f.level) { end(f); continue; }
            f.age++;
            if (f.age <= f.delay) continue;
            if (f.burst < 0) run(f);
            else stand(f);
        }
    }

    /** One step through the ground after its foe; within reach of it (or lost, or tired) it bursts. */
    private static void run(Fang f) {
        LivingEntity t = f.prey;
        boolean lost = !t.isAlive() || t.isRemoved() || t.level() != f.level || f.age - f.delay > FANG_LIFE;
        Vec3 to = lost ? f.pos : new Vec3(t.getX(), f.pos.y, t.getZ());
        Vec3 along = to.subtract(f.pos);
        double d = along.horizontalDistance();
        if (lost || d <= FANG_HIT) { burst(f, lost ? f.pos : to, !lost); return; }
        Vec3 next = f.pos.add(along.scale(Math.min(FANG_SPEED, d) / d));
        BlockPos column = BlockPos.containing(next);
        if (!f.level.hasChunkAt(column)) { burst(f, f.pos, false); return; }
        Double surface = surface(f.level, next.x, next.z, f.pos.y);
        boolean under = surface == null;
        next = new Vec3(next.x, under ? f.pos.y : surface, next.z);
        Vec3 from = f.pos;
        f.pos = next;
        BlockState block = blockUnder(f.level, next);
        EarthGeometry.show(f.level, Piece.EARTH_FANG_RUN, from, next, under ? .5F : 1, null, block);
        if ((f.age - f.delay) % 3 == 0) f.level.playSound(null, column, SoundEvents.ROOTED_DIRT_STEP, SoundSource.PLAYERS, .9F, .6F);
        DensityService.bankEarth(f.owner, Math.min(FANG_SPEED, d) * .25);
    }

    /** The fang bursts up at {@code at}: if its foe still stands there on the ground, it is struck and thrown. */
    private static void burst(Fang f, Vec3 at, boolean reached) {
        Double surface = surface(f.level, at.x, at.z, at.y);
        Vec3 ground = new Vec3(at.x, surface == null ? at.y : surface, at.z);
        BlockState block = blockUnder(f.level, ground);
        f.burst = 0;
        f.burstAt = ground;
        f.rock = new BlockDebris(f.level, EarthGeometry.construct(block), FANG_SIZE, FANG_STRETCH);
        f.rock.setPos(ground.add(0, fangRise(0), 0));
        f.rock.setYRot(f.owner.getRandom().nextFloat() * 360);
        f.rock.setCustomName(Component.translatable("entity.heroesevolved.earth_rock"));
        f.level.addFreshEntity(f.rock);
        LivingEntity t = f.prey;
        f.struck = reached && surface != null && ExpansionSkills.hostile(f.owner, t) && standing(t) && Math.abs(t.getY() - ground.y) < .6
                && t.position().subtract(ground).horizontalDistance() <= FANG_HIT + t.getBbWidth() * .5;
        if (f.struck) {
            StyleHits.hurt(t, f.owner.damageSources().thrown(f.rock, f.owner), damage(f.tier) * f.rooted);
            if (!DensityService.immovable(t) && !Signatures.boss(t) && !DensityService.embedded(t)) {
                t.setDeltaMovement(t.getDeltaMovement().multiply(.3, 0, .3).add(0, FANG_LIFT, 0));
                t.hurtMarked = true;
                if (t instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
            }
            CameraShakePayload.sendAround(f.level, ground, 10, .3F, 5);
        }
        // The first fang to burst: the bender's palms come up with it.
        if (FANGS.stream().noneMatch(o -> o != f && o.owner == f.owner && o.burst >= 0)) ArmPosePayload.show(f.owner, ArmPose.EARTH_RAISE, 10);
        EarthGeometry.show(f.level, Piece.EARTH_FANG, ground, ground.add(0, 1, 0), f.struck ? 1 : .6F, null, block);
        GeoMoves.dust(f.level, block, ground.add(0, .2, 0), f.struck ? 14 : 8, .4);
        f.level.playSound(null, BlockPos.containing(ground), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1.2F, .5F);
        f.level.playSound(null, BlockPos.containing(ground), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1, f.struck ? .6F : .8F);
    }

    /** A burst fang stands a moment and sinks back into the ground it came from. */
    private static void stand(Fang f) {
        f.burst++;
        if (f.rock.isRemoved() || f.burst > FANG_RISE + FANG_HOLD + FANG_SINK) { end(f); return; }
        f.rock.setPos(f.burstAt.add(0, fangRise(f.burst), 0));
    }

    /**
     * The top of the ground at {@code x, z} from {@code nearY}: level ground, one step up, or a drop of up to three
     * blocks (open all the way down, so never into a cave under the floor). Null under a wall or over a deeper drop, where
     * the fang runs on at its depth.
     */
    static Double surface(Level level, double x, double z, double nearY) {
        int base = Mth.floor(nearY + .01);
        BlockPos at = BlockPos.containing(x, base, z);
        if (!level.hasChunkAt(at)) return null;
        if (solid(level, at)) return solid(level, at.above()) ? null : (double) (base + 1);
        for (int d = 0; d <= 3; d++) {
            BlockPos below = at.below(d + 1);
            if (!level.hasChunkAt(below)) return null;
            if (solid(level, below)) return (double) (base - d);
        }
        return null;
    }

    private static boolean solid(Level level, BlockPos pos) { return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); }

    private static BlockState blockUnder(Level level, Vec3 at) {
        BlockPos below = BlockPos.containing(at.x, at.y - .5, at.z);
        BlockState state = level.hasChunkAt(below) ? level.getBlockState(below) : Blocks.STONE.defaultBlockState();
        return state.isAir() ? Blocks.STONE.defaultBlockState() : state;
    }

    private static void end(Fang f) {
        FANGS.remove(f);
        if (f.rock != null && !f.rock.isRemoved()) f.rock.discard();
    }

    static void forget(ServerPlayer p) {
        for (Fang f : List.copyOf(FANGS)) if (f.owner == p) end(f);
    }

    static void clear() {
        for (Fang f : List.copyOf(FANGS)) if (f.rock != null && !f.rock.isRemoved()) f.rock.discard();
        FANGS.clear();
    }
}
