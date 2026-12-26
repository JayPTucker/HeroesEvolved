package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Glacial Sculpt, six ways: walls, slides, ramps and stairs of real ice ({@link TemporaryBlocks}, so it all goes back as it was).
 * Whatever runs into a wall sticks in it, still running; {@link Stills} has it, and the wall only remembers what is its.
 */
public final class Sculpts {
    /** Three of them at a time; the oldest melts. */
    static final int MOST = 3, LASTS = 320, LENGTH = 24;
    private record Cell(BlockPos pos, BlockState state, long at) {}

    /** One piece of their ice: a wall that keeps what runs into it, or a way to somewhere, which doesn't. */
    static final class Built {
        final ServerPlayer owner; final ServerLevel level; final boolean wall; final Vec3 facing;
        final Deque<Cell> queue = new ArrayDeque<>(); final Set<BlockPos> cells = new LinkedHashSet<>(); final Set<Integer> returned = new HashSet<>();
        long until;
        Built(ServerPlayer p, boolean wall, Vec3 facing) { owner = p; level = p.serverLevel(); this.wall = wall; this.facing = facing; until = level.getGameTime() + LASTS; }
        Vec3 middle() { Vec3 sum = Vec3.ZERO; for (BlockPos c : cells) sum = sum.add(c.getCenter()); return cells.isEmpty() ? owner.position() : sum.scale(1.0 / cells.size()); }
        AABB box() { AABB b = null; for (BlockPos c : cells) b = b == null ? new AABB(c) : b.minmax(new AABB(c)); return b; }
    }
    private static final List<Built> BUILT = new ArrayList<>();

    private Sculpts() {}

    public static List<BlockPos> blocks(ServerPlayer p) { return BUILT.stream().filter(b -> b.owner == p).flatMap(b -> b.cells.stream()).toList(); }
    static List<Built> of(ServerPlayer p) { return BUILT.stream().filter(b -> b.owner == p).toList(); }
    static Built at(ServerLevel level, BlockPos pos) { for (Built b : BUILT) if (b.level == level && b.cells.contains(pos)) return b; return null; }

    static boolean press(ServerPlayer p, Press how) {
        Vec3 fwd = CryoMoves.forward(p);
        return switch (how) {
            case AIR -> slope(p, p.position(), down(p), "slide");
            case SPRINT -> ramp(p, fwd);
            case SNEAK -> stair(p, fwd);
            case DODGE -> shut(p);
            default -> raise(p, fwd);
        };
    }

    private static BlockState ice(ServerPlayer p, FrostConstructBlock.Form form) {
        // Glass House: seen through, and shot through by their side ({@link #passes}).
        return form == FrostConstructBlock.Form.WALL && CryoMoves.has(p, CryoNodes.GLASS_HOUSE) ? Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState() : CryoBridge.state(form);
    }
    private static Built start(ServerPlayer p, boolean wall, Vec3 facing) {
        Built b = new Built(p, wall, facing);
        List<Built> mine = new ArrayList<>(of(p));
        while (mine.size() >= MOST) end(mine.removeFirst());
        BUILT.add(b);
        CryoMoves.pose(p, ArmPose.CRYO_SCULPT, 18);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_PLACE, 1, .7F);
        return b;
    }
    /** The floor by {@code at}, a few blocks up or down; null over a drop. */
    private static BlockPos floor(ServerLevel level, BlockPos at, int depth) {
        for (int d = 2; d >= -depth; d--) {
            BlockPos q = at.above(d);
            if (!level.hasChunkAt(q)) return null;
            if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()) return q;
        }
        return null;
    }

    // ---- The wall

    /** {@code width} across and three high, squarely across {@code fwd}, growing from the middle out. */
    private static int wall(Built b, Vec3 mid, Vec3 fwd, int half, int high) {
        Direction way = Direction.getNearest(fwd.x, 0, fwd.z), side = way.getClockWise();
        long now = b.level.getGameTime();
        int added = 0;
        for (int row = 0; row < high; row++) for (int i = -half; i <= half; i++) {
            BlockPos on = floor(b.level, BlockPos.containing(mid).relative(side, i).below(), 4);
            if (on == null) continue;
            BlockPos cell = on.above(1 + row);
            if (new AABB(cell).intersects(b.owner.getBoundingBox())) continue;
            b.queue.add(new Cell(cell, ice(b.owner, row == high - 1 && Math.abs(i) == half ? FrostConstructBlock.Form.CROWN : FrostConstructBlock.Form.WALL), now + row * 2L + Math.abs(i)));
            added++;
        }
        return added;
    }
    private static boolean raise(ServerPlayer p, Vec3 fwd) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(CryoGeometry.SCULPTS)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 mid = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(fwd.scale(.1)).add(0, .1, 0) : p.position().add(fwd.scale(3)).add(0, .1, 0);
        if (mid.subtract(p.position()).horizontalDistance() < 1.6) mid = p.position().add(fwd.scale(1.8)).add(0, .1, 0);
        Built b = start(p, true, fwd);
        if (wall(b, mid, fwd, CryoMoves.level(p) >= 15 ? 3 : 2, 3) == 0) { BUILT.remove(b); return CryoMoves.refuse(p, "cryo.heroesevolved.nothing_there"); }
        CryoMoves.show(p, Piece.CRYO_GROW, mid, mid.add(fwd), 2.5, p);
        Vec3 from = mid;
        Casts.start(new CryoMoves.Busy(p) {
            Vec3 tip = from; int grown;
            @Override protected boolean tick() {
                if (!held(Move.SCULPT)) return false;
                if (age < Press.HOLD + 2) return true;
                if (age == Press.HOLD + 2) CryoMoves.pose(p, ArmPose.CRYO_SCULPT, LENGTH * 2 + 20);
                if (age % 2 != 0) return true;
                // Growing on toward wherever they look; up a slope, if they look up.
                Vec3 want = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), CryoGeometry.SCULPTS).subtract(tip).multiply(1, 0, 1);
                if (want.length() < .7) return grown < LENGTH;
                Vec3 step = want.normalize();
                tip = tip.add(step);
                if (p.getLookAngle().y > .25) CryoBridge.lay(p, CryoBridge.atHeight(BlockPos.containing(tip), (int) Math.round(tip.y * 2) + grown), (int) Math.round(tip.y * 2) + grown, LASTS);
                else wall(b, tip, StyleHits.right(step), 0, 3);
                if (++grown % 3 == 0) CryoMoves.sound(p, tip, SoundEvents.GLASS_PLACE, .8F, .7F + grown * .02F);
                return grown < LENGTH;
            }
            @Override protected void end() { com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.CRYO_SCULPT); }
        });
        return true;
    }
    /** Shut over the blow that has just missed, with the blow in it. */
    private static boolean shut(ServerPlayer p) {
        LivingEntity foe = CryoMoves.attacker(p, 10);
        if (foe == null) return CryoMoves.refuse(p, "cryo.heroesevolved.no_foe");
        Vec3 to = CryoMoves.flat(foe.position().subtract(p.position()), p.getYRot());
        Built b = start(p, true, to);
        Still s = Press.evaded(p) == null && foe.distanceTo(p) > 5 ? null : Catches.missed(p, foe);
        Vec3 mid = s == null ? p.position().add(to.scale(1.8)) : s.at();
        wall(b, mid.add(0, .1, 0), to, 1, 3);
        if (s != null) stick(b, s);
        CryoMoves.show(p, Piece.CRYO_GROW, mid, mid.add(to), 1.6, p);
        return true;
    }

    // ---- Ways to go

    private static Vec3 down(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(aim.scale(LENGTH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getLocation();
    }
    /** One long run of ice from {@code from} to {@code to}, half a block at a step, and they are already on it. */
    private static boolean slope(ServerPlayer p, Vec3 from, Vec3 to, String what) {
        Vec3 flat = to.subtract(from).multiply(1, 0, 1);
        if (flat.length() < 2) to = from.add(CryoMoves.forward(p).scale(6)).with(Direction.Axis.Y, to.y);
        Built b = start(p, false, CryoMoves.flat(to.subtract(from), p.getYRot()));
        long now = b.level.getGameTime();
        double length = Math.max(1, to.subtract(from).horizontalDistance());
        int i = 0;
        for (BlockPos c : CryoBridge.route(from, to)) {
            double k = Math.clamp(c.getCenter().subtract(from).horizontalDistance() / length, 0, 1);
            int top = (int) Math.floor((from.y + (to.y - from.y) * k) * 2);
            BlockPos cell = CryoBridge.atHeight(c, top);
            if (b.level.getBlockState(cell).canBeReplaced()) b.queue.add(new Cell(cell, CryoBridge.state(CryoBridge.form(top)), now + i / 2));
            i++;
        }
        Vec3 way = CryoMoves.flat(to.subtract(from), p.getYRot());
        double fall = Math.clamp((from.y - to.y) / length, 0, 1);
        int ticks = (int) Math.min(26, length / .75);
        CryoMoves.show(p, Piece.CRYO_GROW, from, from.add(way), 1.4, p);
        StyleMotion.cushion(p, ticks + 40);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                CryoMoves.pose(p, ArmPose.CRYO_SURF, 6);
                StyleMotion.push(p, way.scale(.8).add(0, -fall * .8, 0));
                p.resetFallDistance();
                return age < ticks && !p.horizontalCollision;
            }
        });
        return true;
    }
    /** It comes up ahead of them as they run, and they go straight up it. */
    private static boolean ramp(ServerPlayer p, Vec3 fwd) {
        Built b = start(p, false, fwd);
        long now = b.level.getGameTime();
        Vec3 from = p.position();
        int i = 0;
        Direction side = CryoBridge.side(fwd);
        for (BlockPos c : CryoBridge.route(from.add(fwd), from.add(fwd.scale(9)))) {
            int top = (int) Math.floor(from.y * 2 + Math.max(0, i - 1));
            for (int w = -1; w <= 1; w++) {
                BlockPos cell = CryoBridge.atHeight(c.relative(side, w), top);
                if (b.level.getBlockState(cell).canBeReplaced()) b.queue.add(new Cell(cell, CryoBridge.state(CryoBridge.form(top)), now + i / 3));
            }
            i++;
        }
        CryoMoves.show(p, Piece.CRYO_GROW, from, from.add(fwd), 1.4, p);
        StyleMotion.cushion(p, 60);
        Casts.start(new CryoMoves.Busy(p) {
            @Override protected boolean tick() {
                if (age < 2) return true;
                CryoMoves.pose(p, ArmPose.CRYO_SURF, 6);
                StyleMotion.push(p, fwd.scale(.75).add(0, age < 13 ? .36 : .5, 0));
                return age < 13;
            }
        });
        return true;
    }
    /** One block of a stair, a step up from the last, wherever they are looking. */
    private static boolean stair(ServerPlayer p, Vec3 fwd) {
        Vec3 at = p.position().add(fwd);
        int top = (int) Math.floor(p.getY() * 2) + 1;
        BlockPos cell = CryoBridge.atHeight(BlockPos.containing(at), top);
        if (!p.level().getBlockState(cell).canBeReplaced()) { top++; cell = CryoBridge.atHeight(BlockPos.containing(at), top); }
        if (!TemporaryBlocks.place(p.serverLevel(), cell, CryoBridge.state(CryoBridge.form(top)), LASTS, p)) return CryoMoves.refuse(p, "cryo.heroesevolved.nothing_there");
        Built b = of(p).stream().filter(k -> !k.wall && k.queue.isEmpty()).reduce((x, y) -> y).orElseGet(() -> start(p, false, fwd));
        b.cells.add(cell);
        b.until = b.level.getGameTime() + LASTS;
        CryoMoves.pose(p, ArmPose.CRYO_SCULPT, 10);
        CryoMoves.sound(p, cell.getCenter(), SoundEvents.GLASS_PLACE, 1, 1.2F);
        return true;
    }

    // ---- What sticks

    private static void stick(Built b, Still s) {
        if (s == null) return;
        if (CryoMoves.has(b.owner, CryoNodes.MEMORY)) s.wall = b;
        s.slide = Vec3.ZERO;
        s.stuck = true;
        // Back out of the front: the streak in the ice already says so.
        if (s.way().dot(b.middle().subtract(s.at())) > 0 || s.kind != Still.Kind.FOE) Stills.turn(s, s.way().scale(-1));
        s.turned = false;
    }
    /** Something shot has met a wall of theirs: true if that is dealt with, and it doesn't land. */
    static boolean hit(Projectile shot, BlockPos pos) {
        if (!(shot.level() instanceof ServerLevel level) || BUILT.isEmpty()) return false;
        Built b = at(level, pos);
        if (b == null || !b.wall) return false;
        boolean friend = shot.getOwner() == b.owner || shot.getOwner() != null && Allies.allied(b.owner, shot.getOwner());
        if (friend) return CryoMoves.has(b.owner, CryoNodes.GLASS_HOUSE);
        if (CryoMoves.has(b.owner, CryoNodes.HALFPIPE)) {
            shot.setDeltaMovement(shot.getDeltaMovement().scale(-1).add(0, .15, 0));
            shot.setOwner(b.owner);
            shot.hurtMarked = true;
            CryoMoves.sound(b.owner, shot.position(), SoundEvents.GLASS_HIT, 1, 1.4F);
            return true;
        }
        Still s = Stills.thing(b.owner, shot);
        stick(b, s);
        return s != null;
    }

    static void tick(MinecraftServer server) {
        for (Built b : List.copyOf(BUILT)) {
            long now = b.level.getGameTime();
            if (now >= b.until || b.owner.level() != b.level || b.owner.isRemoved() && !b.owner.isAlive()) { end(b); continue; }
            for (int n = 0; n < 12 && !b.queue.isEmpty(); n++) {
                Cell c = b.queue.stream().filter(k -> k.at <= now).findFirst().orElse(null);
                if (c == null) break;
                b.queue.remove(c);
                if (TemporaryBlocks.place(b.level, c.pos, c.state, (int) (b.until - now), b.owner)) b.cells.add(c.pos);
            }
            if (b.wall && !b.cells.isEmpty() && now % 2 == 0) runInto(b);
            // Their own ice carries them.
            if (now % 10 == 0 && b.owner.onGround() && b.cells.contains(b.owner.getOnPos()) && CryoMoves.has(b.owner, CryoNodes.FOOTING))
                b.owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15, 0, false, false, true));
        }
    }
    private static void runInto(Built b) {
        for (LivingEntity t : b.level.getEntitiesOfClass(LivingEntity.class, b.box().inflate(.6, .2, .6), t -> StyleHits.hostile(b.owner, t) && t instanceof Mob && Stills.holding(t) == null && !CryoService.isFrozen(t))) {
            if (Stills.doing(t) == Still.Act.NONE) continue;
            AABB near = t.getBoundingBox().inflate(.22, -.1, .22);
            if (b.cells.stream().noneMatch(c -> new AABB(c).intersects(near)) || b.returned.contains(t.getId())) continue;
            if (CryoMoves.has(b.owner, CryoNodes.HALFPIPE)) {
                // Up, over, and back the way it came.
                b.returned.add(t.getId());
                Vec3 back = CryoMoves.flat(t.position().subtract(b.middle()), t.getYRot());
                Casts.hurl(b.owner, t, back.scale(1.1).add(0, .8, 0), 5);
                CryoMoves.sound(b.owner, t.position(), SoundEvents.GLASS_HIT, 1, .8F);
                continue;
            }
            stick(b, Stills.foe(b.owner, t));
        }
    }

    /** The wall of theirs they are looking at. */
    static Built looked(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(CryoGeometry.CRACKS)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Built b = hit.getType() == HitResult.Type.BLOCK ? at(p.serverLevel(), hit.getBlockPos()) : null;
        return b != null && b.wall && b.owner == p ? b : null;
    }
    /** It breaks, and whatever was stuck in it goes back out of the front. */
    static void shatter(Built b) {
        for (Still s : Stills.of(b.owner)) if (s.wall == b || s.stuck && s.box().inflate(1).intersects(b.box())) { s.wall = null; Stills.crack(s, 1); }
        CryoMoves.show(b.owner, Piece.CRYO_KNOCK, b.owner.getEyePosition(), b.middle(), 2, null);
        CryoMoves.sound(b.owner, b.middle(), SoundEvents.GLASS_BREAK, 1.4F, .6F);
        CryoNodes.cracked(b.owner, b.middle());
        end(b);
    }
    static void end(Built b) {
        BUILT.remove(b);
        for (Still s : Stills.of(b.owner)) if (s.wall == b) { s.wall = null; Stills.melt(s); }
        for (BlockPos c : b.cells) TemporaryBlocks.restore(b.level, c, b.owner);
    }
    /** An ally standing on somebody's ice, for Follow the Leader. */
    static boolean on(Entity e, ServerPlayer owner) { return BUILT.stream().anyMatch(b -> b.owner == owner && b.level == e.level() && b.cells.contains(e.getOnPos())); }

    static void forget(ServerPlayer p) { for (Built b : of(p)) end(b); }
    static void clear() { for (Built b : List.copyOf(BUILT)) end(b); }
}
