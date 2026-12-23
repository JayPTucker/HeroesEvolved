package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Borrowed Ground: a piece of the old land's own ground comes up out of a seam lying flat and stands here a while: a wall,
 * a bridge, a platform, a ramp, a boulder. It is what really lies there (turf, dirt, stone), never anything that holds
 * items, it drops nothing, and it sinks back. Each block is drawn on its way until the tick the server sets it down.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BorrowedGround {
    private BorrowedGround() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> platform(p);
            case SPRINT -> ramp(p);
            case SNEAK -> Casts.start(new Boulder(p));
            case DODGE -> {
                LivingEntity foe = Press.evaded(p) != null ? Press.evaded(p) : StyleHits.aimed(p, 10, 1.2);
                if (foe == null) { say(p, "worldwalking.heroesevolved.no_foe"); return false; }
                slabs(p, foe);
            }
            default -> { if (Casts.running(p, Draw.class) != null) return false; Casts.start(new Draw(p)); }
        }
        return true;
    }

    // ---- What it is made of

    /** The old land's ground under {@code at}, from its top down: {@code n} blocks of turf, dirt and stone. */
    static List<BlockState> strata(ServerPlayer p, BlockPos at, int n) {
        List<BlockState> out = new ArrayList<>();
        boolean old = has(p, "old_stone");
        if (old) for (int i = 0; i < n; i++) out.add((i * 7 + at.getX() * 3 + at.getZ() & 3) == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState());
        for (int y = 3; y >= -14 && out.size() < n; y--) {
            BlockState s = OldLand.state(p, at.above(y));
            if (s == null) break;
            if (ground(s)) out.add(s); else if (!out.isEmpty()) break;
        }
        while (out.size() < n) out.add((out.isEmpty() ? Blocks.GRASS_BLOCK : out.size() < 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState());
        return out;
    }
    private static boolean ground(BlockState s) {
        return !s.hasBlockEntity() && !(s.getBlock() instanceof FallingBlock) && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                && (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
                || s.is(Blocks.CALCITE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.END_STONE) || s.is(BlockTags.NYLIUM));
    }

    // ---- Coming up and going back

    private static final Set<Placed> UP = new HashSet<>();
    private record Placed(ServerLevel level, BlockPos pos) {}

    /** A stand of borrowed ground: each block set down on its own tick, all taken back together. */
    static final class Stand extends Casts.Cast {
        private record Part(BlockPos pos, BlockState state, Vec3 from, int at) {}
        private final List<Part> parts = new ArrayList<>();
        private final List<Part> up = new ArrayList<>(), down = new ArrayList<>();
        /** The turf it stood on, which goes to dirt under a solid block: put back with everything else. */
        private final java.util.Map<BlockPos, BlockState> turf = new java.util.HashMap<>();
        private final int ticks;
        private int last;
        /** It gives way to whoever called it: a ramp mustn't catch the runner that it is throwing. */
        private boolean yields;
        Stand(ServerPlayer p, int ticks) { super(p, NewPowers.WORLDWALKING); this.ticks = has(p, "old_stone") ? Math.max(ticks, STONE_TICKS) : ticks; }
        /** One block that will be at {@code pos} by tick {@code at}, come from {@code from}. */
        void add(BlockPos pos, BlockState state, Vec3 from, int at) { parts.add(new Part(pos.immutable(), state, from, Math.max(1, at))); last = Math.max(last, at); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (Part part : parts) {
                if (age == Math.max(1, part.at - RISES)) {
                    show(p, Piece.WW_RISE, Vec3.atCenterOf(part.pos), part.from, Math.min(RISES, part.at), null, Block.getId(part.state));
                }
                if (age < part.at || age > part.at + 12 || down.contains(part)) continue;
                if (yields && p.getBoundingBox().inflate(.1).intersects(new AABB(part.pos))) continue;
                // Whoever stands where it comes up is thrown clear; under a low roof they can't be, and it waits for them to move.
                List<Entity> on = level.getEntities((Entity) null, new AABB(part.pos), x -> x instanceof LivingEntity);
                if (on.stream().anyMatch(e -> !level.noCollision(e, e.getBoundingBox().move(over(e, part.pos).subtract(e.position()))))) continue;
                down.add(part);
                for (Entity e : on) {
                    Vec3 up = over(e, part.pos);
                    if (e instanceof ServerPlayer sp) StyleHits.blink(sp, up); else e.teleportTo(up.x, up.y, up.z);
                    if (e instanceof LivingEntity t && Casts.foe(p, t)) Casts.move(t, new Vec3(0, .55, 0));
                }
                if (TemporaryBlocks.place(level, part.pos, part.state, ticks + 60, p)) {
                    up.add(part); UP.add(new Placed(level, part.pos));
                    BlockState under = level.getBlockState(part.pos.below());
                    if (under.getBlock() instanceof net.minecraft.world.level.block.SpreadingSnowyDirtBlock) turf.putIfAbsent(part.pos.below(), under);
                }
            }
            if (age <= last && age % 2 == 1) sound(p, Vec3.atCenterOf(parts.getFirst().pos), SoundEvents.ROOTED_DIRT_PLACE, 1, .7F);
            return age < ticks && !(age > last && up.isEmpty());
        }
        private static Vec3 over(Entity e, BlockPos pos) { return new Vec3(e.getX(), pos.getY() + 1.02, e.getZ()); }
        @Override protected void end() {
            for (Part part : up) {
                UP.remove(new Placed(level, part.pos));
                if (level.isLoaded(part.pos) && TemporaryBlocks.isTemporary(level, part.pos)) show(p, Piece.WW_SINK, Vec3.atCenterOf(part.pos), part.from, 10, null, Block.getId(part.state));
                TemporaryBlocks.restore(level, part.pos, null);
            }
            turf.forEach((at, was) -> {
                if (level.isLoaded(at) && level.getBlockState(at).is(Blocks.DIRT) && !level.getBlockState(at.above()).isSolidRender(level, at.above())) level.setBlockAndUpdate(at, was);
            });
            if (!up.isEmpty()) sound(p, Vec3.atCenterOf(up.getFirst().pos), SoundEvents.ROOTED_DIRT_BREAK, 1, .6F);
        }
    }

    /** Borrowed: nothing is kept of it. */
    @SubscribeEvent public static void drops(BlockDropsEvent event) { if (!UP.isEmpty() && UP.contains(new Placed(event.getLevel(), event.getPos()))) event.setCanceled(true); }

    // ---- The wall, or held, the bridge

    private static final class Draw extends Casts.Cast {
        private final Vec3 look = p.getLookAngle(), way = StyleHits.level(p), right = StyleHits.right(way);
        private final Vec3 at;
        private Stand bridge;
        private int row;
        private Vec3 base, dir;
        Draw(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            Vec3 aimed = aim(p, GROUND_REACH);
            Vec3 on = StyleOps.ground(level, aimed.subtract(look.scale(.4)).add(0, .3, 0));
            at = on.distanceTo(p.position()) < 1.9 ? StyleOps.ground(level, p.position().add(way.scale(2.4)).add(0, .6, 0)) : on;
            pose(p, ArmPose.WW_RAISE, 18);
            show(p, Piece.WW_PLAN, at.add(0, .06, 0), at.add(0, .06, 0).add(right), 5.6, null, 6);
        }
        @Override protected boolean loose() { return bridge != null; }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.GROUND.key);
            if (bridge == null) {
                if (age < 2) return true;
                if (!held) { if (has(p, "landslide")) Casts.start(new Slide(p, StyleOps.ground(level, p.position().add(way.scale(1.6)).add(0, .6, 0)), way)); else wall(p, at, way); return false; }
                if (age < Press.HOLD) return true;
                bridge = Casts.start(new Stand(p, GROUND_TICKS));
                pose(p, ArmPose.WW_DRAW_OUT, 60);
                base = new Vec3(p.getX(), Math.floor(p.getY() + .01) - .5, p.getZ());
                // Over solid ground there is nothing to bridge at that height: it comes up out of it, a step higher.
                boolean buried = true;
                for (int i = 1; i <= 3; i++) if (level.getBlockState(BlockPos.containing(base.add(way.scale(i + .2)))).canBeReplaced()) buried = false;
                if (buried) base = base.add(0, 1, 0);
                Seams.lay(p, base.add(way.scale(1.1)).add(0, .53, 0), right, 3.6, 1.1, -1, 40);
            }
            if (!held || row >= 16 || !p.isAlive() || bridge.over()) return false;
            // A row every other tick, each a step along your aim.
            if (age % 2 == 0) {
                Vec3 l = p.getLookAngle();
                dir = StyleHits.level(p).add(0, Math.clamp(l.y / Math.max(.2, l.horizontalDistance()), -.5, .5), 0);
                base = base.add(row == 0 ? dir.scale(1.2) : dir);
                row++;
                Vec3 side = StyleHits.right(StyleHits.level(p));
                Set<BlockPos> done = new HashSet<>();
                for (int i = -1; i <= 1; i++) {
                    BlockPos pos = BlockPos.containing(base.add(side.scale(i)));
                    if (done.add(pos) && level.getBlockState(pos).canBeReplaced()) bridge.add(pos, strata(p, pos, 1).getFirst(), Vec3.atCenterOf(pos).subtract(dir.scale(1.6)).add(0, -.6, 0), bridge.age + 4);
                }
                sound(p, base, SoundEvents.ROOTED_DIRT_PLACE, .8F, .8F);
            }
            return true;
        }
    }

    private static void wall(ServerPlayer p, Vec3 at, Vec3 way) {
        // Square to the world's own grid, whichever way is nearest to across your look.
        boolean x = Math.abs(way.x) > Math.abs(way.z);
        Vec3 along = x ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        Seams.lay(p, at, along, 5.8, 1.1, -1, 34);
        Stand stand = new Stand(p, GROUND_TICKS);
        int high = 3;
        for (int i = -2; i <= 2; i++) {
            Vec3 foot = StyleOps.ground(p.serverLevel(), at.add(along.scale(i)).add(0, 1.2, 0));
            if (Math.abs(foot.y - at.y) > 2.5) continue;
            BlockPos pos = BlockPos.containing(foot.add(0, .01, 0));
            List<BlockState> made = strata(p, pos, high);
            for (int h = 0; h < high; h++) stand.add(pos.above(h), made.get(high - 1 - h), Vec3.atCenterOf(pos).add(0, h - high, 0), 3 + h * 2 + Math.abs(i));
        }
        Casts.start(stand);
        sound(p, at, SoundEvents.DEEPSLATE_BREAK, 1.2F, .5F);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .6F);
        shake(p, at, 10, .2F, 8);
    }

    /** In the air: ground under your feet. */
    private static void platform(ServerPlayer p) {
        pose(p, ArmPose.WW_RAISE, 16);
        BlockPos under = BlockPos.containing(p.position().add(p.getDeltaMovement().multiply(2, 0, 2)).add(0, -.35, 0));
        Stand stand = new Stand(p, GROUND_TICKS);
        Seams.lay(p, Vec3.atCenterOf(under).add(0, -.62, 0), new Vec3(1, 0, 0), 4, 1.3, -1, 30);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos pos = under.offset(dx, 0, dz);
            if (p.level().getBlockState(pos).canBeReplaced()) stand.add(pos, strata(p, pos, 1).getFirst(), Vec3.atCenterOf(pos).add(0, -1.6, 0), 1 + Math.abs(dx) + Math.abs(dz));
        }
        Casts.start(stand);
        StyleMotion.push(p, new Vec3(p.getDeltaMovement().x * .4, Math.max(.05, p.getDeltaMovement().y * .1), p.getDeltaMovement().z * .4));
        StyleMotion.cushion(p, 40);
        p.resetFallDistance();
        sound(p, p.position(), SoundEvents.DEEPSLATE_BREAK, 1, .7F);
    }

    /** Sprinting: a ramp comes up under you and throws you off its end. */
    private static void ramp(ServerPlayer p) {
        pose(p, ArmPose.WW_LEAP, 16);
        Vec3 way = StyleHits.level(p), right = StyleHits.right(way), from = p.position();
        Stand stand = new Stand(p, GROUND_TICKS / 4);
        stand.yields = true;
        Seams.lay(p, from.add(way.scale(2.4)).add(0, .02, 0), way, 5, 1.2, -1, 26);
        Set<BlockPos> done = new HashSet<>();
        for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s++) {
            Vec3 foot = from.add(way.scale(1.3 + i)).add(right.scale(s));
            for (int h = 0; h <= i / 2; h++) {
                BlockPos pos = BlockPos.containing(foot.x, from.y + h + .01, foot.z);
                if (done.add(pos) && p.level().getBlockState(pos).canBeReplaced()) stand.add(pos, strata(p, pos, 2).get(h == i / 2 ? 0 : 1), Vec3.atCenterOf(pos).add(0, -2, 0), 4 + i);
            }
        }
        Casts.start(stand);
        Casts.start(later(p, 2, () -> { Casts.launch(p, way.scale(1.25).add(0, .92, 0)); StyleMotion.cushion(p, 80); }));
        sound(p, from, SoundEvents.DEEPSLATE_BREAK, 1.1F, .6F);
        shake(p, from, 8, .2F, 5);
    }

    /** Sneaking: a boulder torn out and hurled. */
    static final class Boulder extends Casts.Cast {
        static final int UP = 9;
        private final Vec3 way = StyleHits.level(p), at = StyleOps.ground(level, p.position().add(way.scale(2)).add(0, .6, 0));
        private Vec3 pos, v;
        private final Set<UUID> struck = new HashSet<>();
        private final int state = Block.getId(strata(p, BlockPos.containing(at), 5).get(3));
        Boulder(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            pose(p, ArmPose.WW_HEAVE, UP + 14);
            Seams.lay(p, at, StyleHits.right(way), 2.8, 1.2, -1, 24);
            show(p, Piece.WW_BOULDER_UP, at, hold(), UP, p, state);
            sound(p, at, SoundEvents.DEEPSLATE_BREAK, 1.3F, .5F);
        }
        private Vec3 hold() { return p.getEyePosition().add(way.scale(1.5)).add(0, .75, 0); }
        @Override protected boolean loose() { return v != null; }
        @Override protected boolean tick() {
            if (age < UP) return true;
            if (v == null) {
                pos = hold();
                LivingEntity foe = StyleHits.aimed(p, 32, 1.6);
                Vec3 to = foe != null ? Casts.centre(foe) : aim(p, 32);
                double d = Math.max(3, to.distanceTo(pos)), t = d / 1.5;
                // Thrown so that it falls onto what you look at.
                v = to.subtract(pos).scale(1 / t).add(0, .5 * .05 * t, 0);
                show(p, Piece.WW_BOULDER, pos, pos.add(v), 1, null, state);
                sound(p, pos, SoundEvents.TRIDENT_THROW.value(), 1, .6F);
                return true;
            }
            Vec3 next = pos.add(v);
            v = v.add(0, -.05, 0);
            HitResult hit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            boolean land = hit.getType() != HitResult.Type.MISS;
            for (LivingEntity t : StyleHits.foes(p, pos.lerp(next, .5), 1.7)) if (struck.add(t.getUUID())) land = true;
            if (land || age > 90) {
                Vec3 there = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next;
                show(p, Piece.WW_BOULDER_BURST, there, there.add(v), 1, null, state);
                sound(p, there, SoundEvents.DEEPSLATE_BREAK, 1.6F, .5F);
                sound(p, there, SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.3F);
                shake(p, there, 14, .35F, 7);
                for (LivingEntity t : StyleHits.foes(p, there, 2.8)) { Casts.hurt(p, t, damage(p, struck.contains(t.getUUID()) ? 9 : 5)); Casts.move(t, t.position().subtract(there).multiply(1, 0, 1).normalize().scale(.7).add(0, .4, 0)); }
                return false;
            }
            pos = next;
            return true;
        }
    }

    /** Right after a dodge: two slabs of it close on whoever struck at you. */
    private static void slabs(ServerPlayer p, LivingEntity foe) {
        pose(p, ArmPose.WW_CLAP, 16);
        Vec3 at = foe.position(), side = StyleHits.right(StyleHits.level(p));
        for (int s : new int[]{-1, 1}) Seams.lay(p, StyleOps.ground(p.serverLevel(), at.add(side.scale(s * 2.4)).add(0, .6, 0)), StyleHits.right(side), 2.4, .8, -1, 22);
        show(p, Piece.WW_SLABS, at, at.add(side), Math.max(1, foe.getBbHeight()), null, Block.getId(strata(p, foe.blockPosition(), 4).get(3)));
        Captives.hold(p, foe, Captives.How.ROOTED, 34);
        Casts.start(later(p, 6, () -> {
            if (!foe.isAlive()) return;
            strike(p, foe, damage(p, 7), foe.position().add(side));
            sound(p, foe.position(), SoundEvents.DEEPSLATE_BREAK, 1.5F, .5F);
            shake(p, foe.position(), 10, .25F, 6);
        }));
    }

    /** Landslide: a whole slope pours out and carries foes away on it. */
    private static final class Slide extends Casts.Cast {
        static final int TICKS = 16;
        private final Vec3 at, way;
        private final Set<UUID> struck = new HashSet<>();
        Slide(ServerPlayer p, Vec3 at, Vec3 way) {
            super(p, NewPowers.WORLDWALKING);
            this.at = at; this.way = way;
            Seams.lay(p, at, StyleHits.right(way), 5.4, 1.4, -1, 40);
            show(p, Piece.WW_LANDSLIDE, at, at.add(way.scale(13)), 2.4, null, p.getRandom().nextInt(900));
            sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .6F, .6F);
            shake(p, at, 18, .35F, TICKS);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 front = at.add(way.scale(age * .85));
            for (LivingEntity t : StyleHits.foes(p, front.add(0, .8, 0), 2.9)) {
                if (struck.add(t.getUUID())) Casts.hurt(p, t, damage(p, 6));
                Casts.move(t, way.scale(.95).add(0, .16, 0));
            }
            if (age % 3 == 0) sound(p, front, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .5F);
            return age < TICKS;
        }
    }

    static void clear() { UP.clear(); }
}
