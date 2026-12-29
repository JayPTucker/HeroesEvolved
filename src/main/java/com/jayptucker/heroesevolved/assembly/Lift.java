package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.combat.StyleMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Going Up: a plate, a spring and a wheel against a wall is a lift. It takes them and three others to the top, steps them off onto it, and
 * waits there; stepped on at the top, it comes down again.
 */
final class Lift {
    static final int LEVEL = 10, RIDERS = 4, TALLEST = 48, WAITS = 8;
    static final double SPEED = .32, HALF = .95;
    /** The wall it's against, how high that goes, whether it's going up or down, and how long they've been stood on it. */
    private static final class Way { Direction wall; double top, bottom; int going, stood; boolean up; }
    private static final Map<Work, Way> WAYS = new WeakHashMap<>();
    private Lift() {}

    private static boolean solid(Work w, BlockPos at) { return !w.level.getBlockState(at).getCollisionShape(w.level, at).isEmpty(); }
    static void locked(Work w) {
        if (w.bits.size() < 3 || !w.has(BitKind.PLATE) || !w.has(BitKind.SPRING) || !w.has(BitKind.WHEEL) || AssemblyMoves.level(w.owner) < LEVEL) return;
        BlockPos foot = BlockPos.containing(w.at.x, w.at.y + .1, w.at.z);
        for (Direction d : Direction.Plane.HORIZONTAL) for (int off = 1; off <= 2; off++) {
            BlockPos wall = foot.relative(d, off);
            int high = 0;
            while (high < TALLEST && solid(w, wall.above(high)) && !solid(w, foot.above(high))) high++;
            if (high < 3 || high >= TALLEST) continue;
            Way way = new Way();
            way.wall = d; way.bottom = w.at.y; way.top = wall.getY() + high;
            WAYS.put(w, way);
            w.turned = Work.Turn.LIFT; w.aim = w.at; w.rider = null; w.phase = 0; w.yaw = d.toYRot(); w.tell = true;
            AssemblyMoves.say(w.owner, "assembly.heroesevolved.lift");
            AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.PISTON_EXTEND, 1, 1.4F);
            return;
        }
    }
    static void tick(Work w) {
        Way way = WAYS.get(w);
        if (way == null) { w.turned = Work.Turn.NOTHING; return; }
        List<LivingEntity> on = w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(HALF, 0, HALF).setMinY(w.at.y - .5).setMaxY(w.at.y + 1.2),
                t -> Throws.friend(w.owner, t) && !t.isShiftKeyDown() && !t.isPassenger()).stream().limit(RIDERS).toList();
        if (way.going == 0) {
            way.stood = on.isEmpty() ? 0 : way.stood + 1;
            if (way.stood >= WAITS) { way.going = way.up ? -1 : 1; way.stood = 0; w.wentAt = w.now(); w.tell = true; Chips.went(w.owner); AssemblyMoves.sound(w.owner, w.at, SoundEvents.PISTON_EXTEND, .8F, 1.2F); }
            return;
        }
        double to = way.going > 0 ? way.top : way.bottom, left = to - w.at.y, by = Math.signum(left) * Math.min(Math.abs(left), Math.min(Math.min(SPEED, .06 + (w.now() - w.wentAt) * .04), .1 + Math.abs(left) * .2));
        w.at = w.at.add(0, by, 0);
        w.turn += .3F;
        for (LivingEntity t : on) {
            // It keeps them on it: its own speed, and a little of however far off it they seem. All of that at once had a player, whose place
            // we hear of late, well above it and going twice as fast by the time it stopped.
            StyleMotion.push(t, new Vec3(t.getDeltaMovement().x * .4, by + Math.clamp((w.at.y + by - t.getY()) * .3, -.15, .18), t.getDeltaMovement().z * .4));
            t.resetFallDistance(); Throws.cushion(t, 20);
            if (t instanceof ServerPlayer p) StyleMotion.cushion(p, 20);
        }
        if (w.now() % 2 == 0) w.tell = true;
        if (Math.abs(to - w.at.y) > .01) return;
        way.up = way.going > 0;
        way.going = 0; way.stood = -30;
        w.home = w.at; w.tell = true;
        // Up over the edge and down on top of the wall, however thin it is: about a block and a half.
        if (way.up) for (LivingEntity t : on) {
            StyleMotion.push(t, Vec3.atLowerCornerOf(way.wall.getNormal()).scale(.24).add(0, .32, 0));
            Throws.cushion(t, 60);
            if (t instanceof ServerPlayer p) StyleMotion.cushion(p, 60);
        }
        AssemblyMoves.sound(w.owner, w.at, SoundEvents.PISTON_CONTRACT, .8F, 1.2F);
    }
    static void clear() { WAYS.clear(); }
}
