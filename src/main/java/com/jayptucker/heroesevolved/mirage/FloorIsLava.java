package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * The Floor Is Lava, the first signature. For eight seconds all of the ground within sixteen blocks is lava, if you ask
 * them: they get up on anything that stands off the floor, or hop from foot to foot and can do nothing else. Pressed
 * again, or when it has gone on long enough, it is clapped true, and for one blow it is lava under everybody still
 * standing in it.
 */
public final class FloorIsLava extends Signatures.Run {
    public static final String MECHANIC = "the_floor_is_lava";
    /** How far over the floor round it a thing has to stand to be out of it. */
    private static final double UP = .35;
    private final Lie lie;

    private FloorIsLava(ServerPlayer p, int tier) {
        super(p, tier);
        lie = new Lie(p, Shape.LAVA, ground(level, p.position(), 1, 6, p.getY()), p.getYRot());
        lie.life = LAVA_TICKS + 40;
    }

    public static boolean canUse(ServerPlayer p) { return MirageService.wields(p) && !Shimmers.SHIMMERS.spent(p) && p.onGround(); }
    public static boolean activate(ServerPlayer p, int tier) {
        FloorIsLava run = new FloorIsLava(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        Lies.tellFree(p, run.lie);
        run.lie.belief = Math.max(run.lie.belief, 1);
        pose(p, ArmPose.MIRAGE_LAVA, 26);
        sound(p, p.position(), SoundEvents.LAVA_AMBIENT, 1.6F, .7F); sound(p, p.position(), SoundEvents.BUCKET_EMPTY_LAVA, 1.2F, .6F);
        return true;
    }

    @Override protected boolean tick() {
        if (lie.ended()) return false;
        if (age % 25 == 5) sound(player, lie.at.add(level.random.nextGaussian() * 5, 0, level.random.nextGaussian() * 5), SoundEvents.LAVA_POP, 1.2F, .7F);
        if (age >= LAVA_TICKS && !lie.isTrue()) clap();
        return true;
    }
    /** "I said it's lava." */
    @Override protected boolean press() { if (age < FORMS || lie.isTrue()) return false; clap(); return true; }
    private void clap() { ComeTrue.hands(player, ArmPose.MIRAGE_CLAP, 14); lie.clap(); }
    @Override protected void cancel() { lie.end(LiePayload.FADED); }

    // ---- What they do about it

    private record Perch(Vec3 at, long until) {}
    private static final Map<UUID, Perch> PERCHES = new HashMap<>();

    /** Whether whatever {@code t} stands on is out of the lava: higher than the floor on most sides of it. */
    static boolean out(Level level, Vec3 at) {
        int lower = 0;
        for (int i = 0; i < 4; i++) {
            Vec3 by = at.add(Math.cos(i * Math.PI / 2) * 1.2, 0, Math.sin(i * Math.PI / 2) * 1.2);
            double y = floor(level, by, .3, 6);
            if (Double.isNaN(y) || y < at.y - UP) lower++;
        }
        return lower >= 3;
    }

    /** One that believes it: up on to something, or from foot to foot. Whatever swims in lava wades in. */
    static void scramble(Lie lie, PathfinderMob mob) {
        mob.setTarget(null);
        long now = mob.level().getGameTime();
        if (mob.fireImmune()) {
            Vec3 d = lie.at.subtract(mob.position()).multiply(1, 0, 1);
            if (d.length() > 3) mob.getNavigation().moveTo(lie.at.x, lie.at.y, lie.at.z, 1);
            return;
        }
        if (mob.onGround() && out(mob.level(), mob.position())) { mob.getNavigation().stop(); PERCHES.remove(mob.getUUID()); return; }
        Perch perch = PERCHES.get(mob.getUUID());
        if (perch == null || now >= perch.until || now < perch.until - 200) {
            PERCHES.put(mob.getUUID(), perch = new Perch(find(mob), now + 50));
            if (PERCHES.size() > 300) PERCHES.clear();
        }
        if (perch.at != null) {
            mob.getNavigation().moveTo(perch.at.x, perch.at.y, perch.at.z, 1.5);
            Vec3 d = perch.at.subtract(mob.position());
            if (d.horizontalDistance() < 1.6 && d.y > .2 && mob.onGround()) { mob.getJumpControl().jump(); mob.getMoveControl().setWantedPosition(perch.at.x, perch.at.y, perch.at.z, 1.4); }
            return;
        }
        mob.getNavigation().stop();
        if (mob.onGround() && (now + mob.getId()) % 8 == 0) mob.getJumpControl().jump();
    }
    /** Something near to stand on: a fence, a cart, a flower pot. */
    private static Vec3 find(PathfinderMob mob) {
        Level level = mob.level();
        Vec3 best = null; double least = 1e9;
        BlockPos here = mob.blockPosition();
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = 0; y >= -1; y--) {
            BlockPos at = here.offset(x, y, z);
            if (!level.isLoaded(at)) continue;
            var shape = level.getBlockState(at).getCollisionShape(level, at);
            if (shape.isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
            Vec3 top = new Vec3(at.getX() + .5, at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.getZ() + .5);
            double far = top.distanceToSqr(mob.position());
            if (far >= least || top.y > mob.getY() + 1.3 || top.y < mob.getY() - 1.2 || !out(level, top)) continue;
            least = far; best = top;
        }
        return best;
    }

    // ---- And when it's so

    static List<LivingEntity> burns(Lie l, double worth) {
        ServerPlayer p = l.p;
        List<LivingEntity> hit = StyleHits.foes(p, l.at, LAVA_WIDE).stream().filter(t -> t.onGround() && !t.fireImmune() && Math.abs(t.getY() - l.at.y) < 5 && !out(l.level, t.position())).toList();
        for (LivingEntity t : hit) {
            Truths.bite(l, t, worth, false);
            t.igniteForTicks(80);
            if (!Casts.boss(t)) Casts.move(t, new Vec3(0, .55, 0));
        }
        sound(p, l.at, SoundEvents.LAVA_EXTINGUISH, 1.6F, .6F); sound(p, l.at, SoundEvents.GENERIC_EXPLODE.value(), .8F, .5F); sound(p, l.at, SoundEvents.BUCKET_FILL_LAVA, 1.4F, .5F);
        shake(p, l.at, 28, .5F, 12);
        return hit;
    }
}
