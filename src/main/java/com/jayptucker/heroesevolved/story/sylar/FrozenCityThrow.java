package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * Through the Wall, in the frozen city (the user, December 21, 2026: "he throws people into buildings with telekinesis
 * destroying them. It's ok to have destructive powers here"): his grip closes on where someone stands and a lane runs from
 * it into the nearest building; still in it when it seats, they go down it, through every wall in the way, and the front
 * of the building comes down after them. Its numbers are in {@link FrozenCityGeometry}.
 * <p>
 * Everything it breaks goes through {@link #take}, which remembers the ground it stood on ({@code Fight.dented}), so the
 * city is whole again when everyone goes home. The road itself is never broken.
 */
final class FrozenCityThrow {
    /** A block knocked loose and falling: real to look at, and nothing to stand on. */
    static final class Rubble {
        final SylarMoves.Debris display;
        final BlockState state;
        Vec3 speed;
        final int lies;
        int age, down = -1;
        Rubble(SylarMoves.Debris display, BlockState state, Vec3 speed, int lies) { this.display = display; this.state = state; this.speed = speed; this.lies = lies; }
    }

    /** At most this many loose blocks at once, and how long one lies where it landed, at least and at most. */
    private static final int MOST_RUBBLE = 90, LIES = 50, LIES_MOST = 110;

    private FrozenCityThrow() {}

    // ------------------------------------------------------------------
    // Where to
    // ------------------------------------------------------------------

    /** Whether a column stands on a building's lot (never a road, a sidewalk or what stands on one). */
    static boolean lot(int x, int z) {
        if (CityGrid.terminus(x, z)) return x >= CityGrid.PRIMATECH_X0 && x <= CityGrid.PRIMATECH_X1 && z >= CityGrid.PRIMATECH_Z0 && z <= CityGrid.PRIMATECH_Z1;
        int lx = CityGrid.lx(x), lz = CityGrid.lz(z);
        return CityGrid.inCity(x, z) && lx >= CityGrid.LOT_MIN && lx <= CityGrid.LOT_MAX && lz >= CityGrid.LOT_MIN && lz <= CityGrid.LOT_MAX;
    }

    /**
     * The way he would throw {@code t} to put them through a building: the nearest wall with nothing before it, sideways to
     * him or away from him, never back over his own head. Null with none in reach.
     */
    static @Nullable Vec3 into(Fight f, ServerPlayer t) {
        Vec3 away = SylarEntity.flat(t.position().subtract(f.sylar.position())), from = t.position().add(0, 1.1, 0), best = null;
        double score = Double.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            Vec3 dir = new Vec3(Math.cos(i * Math.PI / 8), 0, Math.sin(i * Math.PI / 8));
            double off = dir.dot(away);
            if (off < -0.35) continue;
            var hit = f.level.clip(new ClipContext(from, from.add(dir.scale(THROW_FINDS)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t));
            if (hit.getType() != HitResult.Type.BLOCK || !lot(hit.getBlockPos().getX(), hit.getBlockPos().getZ())) continue;
            double s = hit.getLocation().distanceTo(from) - 2 * off;
            if (s < score) { score = s; best = dir; }
        }
        return best;
    }

    /** They go: from where they stand, down the lane fixed when his hand came up. */
    static void begin(Fight f, ServerPlayer t) {
        f.thrown = t;
        f.throwFrom = t.position();
        f.throwAge = 0;
        f.throwSpeed = THROW_SPEED;
        f.throwWalls = 0;
        f.throwBurst = -10;
    }

    private static double across(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    private static void stop(Fight f) { f.throwAge = -1; f.thrown = null; }

    /** Put away with everything else still landing. The holes stay; what is still falling out of them doesn't. */
    static void clear(Fight f) {
        stop(f);
        f.rubble.forEach(r -> r.display.discard());
        f.rubble.clear();
        f.crumbling.clear();
    }

    // ------------------------------------------------------------------
    // Going through
    // ------------------------------------------------------------------

    static void tick(Fight f) {
        crumble(f);
        rubble(f);
        if (f.throwAge < 0) return;
        ServerPlayer t = f.thrown;
        if (t == null || !t.isAlive() || t.level() != f.level || f.kneels(t)) { stop(f); return; }
        double gone = across(t.position(), f.throwFrom), step = Math.min(f.throwSpeed, THROW_LENGTH - gone);
        // Up off their feet at first, and down again.
        Vec3 want = f.throwDir.scale(step).add(0, f.throwAge < 5 ? 0.14 : -0.04, 0);
        Vec3 to = SpeedService.swept(t, want, at -> true, false);
        double moved = across(to, t.position());
        boolean stopped = moved < step - 0.3;
        if (stopped && open(f, to)) {
            // Only the floor under them: over it, not into it.
            to = SpeedService.swept(t, f.throwDir.scale(step).add(0, 0.3, 0), at -> true, false);
            moved = across(to, t.position());
            stopped = moved < step - 0.3;
        }
        SylarMoves.place(t, to);
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance = 0;
        f.throwAge++;
        gone += moved;
        if (stopped && !burst(f, t, to, gone) || gone >= THROW_LENGTH - 0.2 || f.throwAge > THROW_TICKS || f.throwSpeed < THROW_SLOWEST) land(f, t);
    }

    /** Whether nothing solid stands in front of a body at {@code at}, from its knees up. */
    private static boolean open(Fight f, Vec3 at) {
        for (double y : new double[] {0.6, 1.5})
            if (f.level.clip(new ClipContext(at.add(0, y, 0), at.add(f.throwDir.scale(1.2)).add(0, y, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f.sylar)).getType() != HitResult.Type.MISS)
                return false;
        return true;
    }

    /**
     * Something in the way at {@code at}: it bursts, wider than they are, and they go on through it slower. A wall hurts;
     * what stands in a room a step behind one (a counter, a shelf) only breaks. False if nothing there would.
     */
    private static boolean burst(Fight f, ServerPlayer t, Vec3 at, double gone) {
        Vec3 dir = f.throwDir, side = new Vec3(-dir.z, 0, dir.x), wall = at.add(dir.scale(0.8)).add(0, 1, 0);
        // A wall is a building's: a bench or a railing on the way there only goes with them.
        boolean building = lot((int) Math.floor(wall.x + dir.x * 0.6), (int) Math.floor(wall.z + dir.z * 0.6));
        boolean fresh = building && gone - f.throwBurst >= THROW_WALL_APART;
        int feet = (int) Math.floor(at.y + 0.05);
        List<BlockPos> hole = new ArrayList<>();
        for (double ahead = 0.4; ahead <= 2.4; ahead += 0.5) for (double across = -2; across <= 2; across += 0.5) for (int up = 0; up <= 3; up++) {
            BlockPos pos = BlockPos.containing(at.x + dir.x * ahead + side.x * across, feet + up, at.z + dir.z * ahead + side.z * across);
            // Ragged past the width of them.
            boolean edge = Math.abs(across) > 1.1 || up == 3;
            if (hole.contains(pos) || edge && CityGrid.hash(pos.getX(), pos.getY(), pos.getZ()) % 5 < 2) continue;
            hole.add(pos);
        }
        List<BlockState> broken = take(f, hole);
        if (broken.isEmpty()) return false;
        if (building) f.throwBurst = gone;
        f.throwSpeed *= fresh ? 0.82 : 0.94;
        // Out ahead of them, and some of it back the way they came.
        for (int i = 0; i < Math.min(broken.size(), fresh ? 11 : 5); i++) {
            var r = f.level.random;
            Vec3 out = dir.scale(i % 4 == 0 ? -0.22 : 0.3 + 0.35 * r.nextDouble()).add(side.scale((r.nextDouble() - 0.5) * 0.5)).add(0, 0.12 + 0.3 * r.nextDouble(), 0);
            loose(f, broken.get(i), wall.add(side.scale((r.nextDouble() - 0.5) * 2.4)).add(0, (r.nextDouble() - 0.5) * 2, 0), out);
        }
        if (!fresh) {
            f.sound(wall, SoundEvents.DEEPSLATE_BREAK, 1, 0.8F);
            return true;
        }
        f.throwWalls++;
        FrozenCityMoves.hit(f, t, f.throwWalls == 1 ? THROWN_INTO_WALL : THROWN_THROUGH, false);
        SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, wall, wall.add(0, 1, 0), 2, null);
        CameraShakePayload.sendAround(f.level, wall, 32, 0.7F, 11);
        f.sound(wall, SoundEvents.GENERIC_EXPLODE.value(), 1.1F, 0.7F);
        f.sound(wall, SoundEvents.DEEPSLATE_BREAK, 1.8F, 0.55F);
        // The front of the building doesn't stay up without it.
        if (f.throwWalls == 1) undermine(f, at, feet);
        return true;
    }

    /** Down: a crater of whatever they landed among. */
    private static void land(Fight f, ServerPlayer t) {
        Vec3 at = t.position();
        if (f.throwWalls > 0) {
            int feet = (int) Math.floor(at.y + 0.05);
            crack(f, new Vec3(at.x, feet, at.z), 2.3, feet);
            SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), 2.4F, null);
            CameraShakePayload.sendAround(f.level, at, 24, 0.5F, 9);
            f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F);
        } else f.sound(at, SoundEvents.PLAYER_BIG_FALL, 1.2F, 0.7F);
        stop(f);
    }

    /** Breaks what stands within {@code radius} of {@code at} from {@code feet} up, on a building's lot only. */
    static void crack(Fight f, Vec3 at, double radius, int feet) {
        List<BlockPos> round = new ArrayList<>();
        int r = (int) Math.ceil(radius);
        BlockPos middle = BlockPos.containing(at.x, feet, at.z);
        for (int x = -r; x <= r; x++) for (int y = 0; y <= r; y++) for (int z = -r; z <= r; z++) {
            BlockPos pos = middle.offset(x, y, z);
            double d = Math.sqrt(x * x + y * y + z * z);
            if (lot(pos.getX(), pos.getZ()) && d <= radius - (CityGrid.hash(pos.getX(), pos.getY(), pos.getZ()) % 3) * 0.3) round.add(pos);
        }
        List<BlockState> broken = take(f, round);
        for (int i = 0; i < Math.min(8, broken.size()); i++) {
            double a = f.level.random.nextDouble() * Math.PI * 2;
            loose(f, broken.get(i), at.add(Math.cos(a), 0.8, Math.sin(a)), new Vec3(Math.cos(a) * 0.2, 0.25 + 0.15 * f.level.random.nextDouble(), Math.sin(a) * 0.2));
        }
    }

    // ------------------------------------------------------------------
    // The front coming down
    // ------------------------------------------------------------------

    /**
     * Marks the front over the hole to come down, and the floors behind it: a ragged gash {@code THROW_FRONT} blocks up,
     * narrower and shallower as it goes, from the bottom. The ground floor goes with it, wider than they went through.
     */
    private static void undermine(Fight f, Vec3 at, int feet) {
        Vec3 dir = f.throwDir, side = new Vec3(-dir.z, 0, dir.x);
        var marked = new java.util.LinkedHashSet<BlockPos>();
        for (int up = 0; up <= THROW_FRONT; up++) {
            double k = up / (double) (THROW_FRONT + 2), half = THROW_GASH * (1 - k * k), deep = THROW_DEEP * (1 - 0.6 * k);
            // (From a little before the hole: a corner stands out toward the road, and would be left hanging.)
            for (double ahead = -1.6; ahead <= deep; ahead += 0.5) for (double across = -half; across <= half; across += 0.5) {
                BlockPos pos = BlockPos.containing(at.x + dir.x * ahead + side.x * across, feet + up, at.z + dir.z * ahead + side.z * across);
                boolean edge = Math.abs(across) > half - 1.2 || ahead > deep - 1 || up >= THROW_FRONT - 1;
                if (edge && CityGrid.hash(pos.getX(), pos.getY(), pos.getZ()) % 2 == 0) continue;
                if (lot(pos.getX(), pos.getZ()) && !f.level.getBlockState(pos).isAir()) marked.add(pos);
            }
        }
        List<BlockPos> front = new ArrayList<>(marked);
        front.sort(Comparator.comparingInt(BlockPos::getY));
        f.crumbling.addAll(front);
        f.crumbleAt = f.ticks + 4;
        f.crumbleRate = Math.max(4, front.size() / CRUMBLES);
    }

    /** About how many ticks the front takes to come down. */
    private static final int CRUMBLES = 24;

    /** More of it every tick, a piece in every few seen to fall out into the road, in its own dust. */
    private static void crumble(Fight f) {
        if (f.crumbling.isEmpty() || f.ticks < f.crumbleAt) return;
        List<BlockPos> now = new ArrayList<>();
        for (int i = 0; i < f.crumbleRate && !f.crumbling.isEmpty(); i++) now.add(f.crumbling.removeFirst());
        List<BlockState> states = now.stream().map(f.level::getBlockState).toList();
        take(f, now);
        for (int i = 0; i < now.size(); i += 4)
            if (!states.get(i).isAir()) loose(f, states.get(i), Vec3.atCenterOf(now.get(i)),
                    f.throwDir.scale(-0.06 - 0.2 * f.level.random.nextDouble()).add(0, -0.05, 0));
        Vec3 dust = Vec3.atCenterOf(now.get(now.size() / 2));
        f.level.sendParticles(net.minecraft.core.particles.ParticleTypes.DUST_PLUME, dust.x, dust.y, dust.z, 6, 1.6, 0.6, 1.6, 0.05);
        if (f.ticks % 2 == 0) f.level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                dust.x - f.throwDir.x * 1.5, dust.y - 1, dust.z - f.throwDir.z * 1.5, 2, 1.4, 0.8, 1.4, 0.01);
        if (f.ticks % 3 == 0) f.sound(Vec3.atCenterOf(now.getFirst()), SoundEvents.DEEPSLATE_BREAK, 1.3F, 0.5F + 0.2F * f.level.random.nextFloat());
        if (f.crumbling.isEmpty()) {
            Vec3 foot = Vec3.atCenterOf(now.getFirst());
            f.sound(foot, SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.5F);
            CameraShakePayload.sendAround(f.level, foot, 28, 0.35F, 10);
        }
    }

    private static void loose(Fight f, BlockState state, Vec3 at, Vec3 speed) {
        if (f.rubble.size() >= MOST_RUBBLE || state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return;
        SylarMoves.Debris display = new SylarMoves.Debris(f.level, state);
        display.setPos(at.add(-0.5, -0.5, -0.5));
        f.level.addFreshEntity(display);
        f.rubble.add(new Rubble(display, state, speed, LIES + f.level.random.nextInt(LIES_MOST - LIES)));
    }

    /** Every loose block falls until something is under it, lies there a moment, and breaks up. */
    private static void rubble(Fight f) {
        f.rubble.removeIf(r -> {
            r.age++;
            if (r.down >= 0 ? ++r.down < r.lies : r.age < 80) {
                if (r.down >= 0) return false;
                r.speed = r.speed.scale(0.98).add(0, -0.055, 0);
                Vec3 next = r.display.position().add(r.speed);
                BlockPos under = BlockPos.containing(next.x + 0.5, next.y, next.z + 0.5);
                if (r.speed.y < 0 && f.level.hasChunkAt(under) && !f.level.getBlockState(under).getCollisionShape(f.level, under).isEmpty()) {
                    next = new Vec3(next.x, under.getY() + 1, next.z);
                    r.down = 0;
                }
                r.display.setPos(next);
                return false;
            }
            Vec3 at = r.display.position().add(0.5, 0.4, 0.5);
            f.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, r.state), at.x, at.y, at.z, 7, 0.25, 0.2, 0.25, 0.05);
            r.display.discard();
            return true;
        });
    }

    // ------------------------------------------------------------------
    // Breaking it, and remembering
    // ------------------------------------------------------------------

    /**
     * Takes blocks out of the city, a few with their break seen and heard, and remembers the ground they stood on. What
     * can't be broken, the road, and anything below it stay. Returns what went.
     */
    private static List<BlockState> take(Fight f, List<BlockPos> blocks) {
        List<BlockState> out = new ArrayList<>();
        ServerLevel level = f.level;
        Predicate<BlockPos> may = pos -> pos.getY() >= CityGrid.STREET_Y && level.hasChunkAt(pos);
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos pos : blocks) {
            if (!may.test(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(level, pos) < 0) continue;
            // Nothing spills: what is in a shop's chest is the city's, and comes back with it.
            Clearable.tryClear(level.getBlockEntity(pos));
            if (out.size() % 5 == 0) level.levelEvent(2001, pos, Block.getId(state));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            out.add(state);
            x0 = Math.min(x0, pos.getX()); z0 = Math.min(z0, pos.getZ()); x1 = Math.max(x1, pos.getX()); z1 = Math.max(z1, pos.getZ());
        }
        if (!out.isEmpty()) dent(f, x0, z0, x1, z1);
        return out;
    }

    /** Remembers a patch to put back, as part of one it overlaps if there is one: the same wall is often broken twice. */
    static void dent(Fight f, int x0, int z0, int x1, int z1) {
        for (int[] p : f.dented) {
            if (x0 > p[2] || x1 < p[0] || z0 > p[3] || z1 < p[1]) continue;
            p[0] = Math.min(p[0], x0); p[1] = Math.min(p[1], z0); p[2] = Math.max(p[2], x1); p[3] = Math.max(p[3], z1);
            return;
        }
        f.dented.add(new int[] {x0, z0, x1, z1});
    }
}
