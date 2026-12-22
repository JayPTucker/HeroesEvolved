package com.jayptucker.heroesevolved.story.sylar;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Stages Sylar's throw through a building for WayBackPreview, which can't see the fight's own state. */
public final class ThrowStage {
    private ThrowStage() {}

    /** The city as it was when the throw began: the lane, and when. */
    private static Vec3 mark = Vec3.ZERO, dir = new Vec3(1, 0, 0);
    private static int began;

    /** Puts Sylar on the road and {@code p} a few blocks down it, near a building on the {@code side} of the road (1 east, -1 west). */
    public static boolean beside(ServerPlayer p, int side) {
        FrozenCityFight.Fight f = FrozenCityFight.state();
        for (int z = 66; z <= 90; z++) {
            double x = side > 0 ? 6.5 : 1.5;
            Vec3 him = new Vec3(4, FrozenCityGeometry.stand(f.level, 4, 65.5, z - 6.0), z - 6.0), at = new Vec3(x, FrozenCityGeometry.stand(f.level, x, 65.5, z + 0.5), z + 0.5);
            f.sylar.teleportTo(him.x, him.y, him.z);
            p.moveTo(at.x, at.y, at.z, 180, 0);
            p.setYHeadRot(180);
            p.setYBodyRot(180);
            p.setOnGround(true);
            if (!f.level.noCollision(p)) continue;
            Vec3 into = FrozenCityThrow.into(f, p);
            if (into == null || into.x * side < 0.8) continue;
            f.sylar.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
            mark = at;
            dir = into;
            began = f.ticks + 14;
            return true;
        }
        return false;
    }

    /** From across the road, a little up it, at the front of the building: whichever spot sees it. */
    public static Vec3[] camera(int side) {
        FrozenCityFight.Fight f = FrozenCityFight.state();
        began = f.ticks;
        mark = f.mark;
        dir = f.throwDir;
        Vec3 eye = mark.add(0, 1.1, 0), across = new Vec3(-dir.z, 0, dir.x);
        double off = f.level.clip(new ClipContext(eye, eye.add(dir.scale(14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f.sylar)).getLocation().distanceTo(eye);
        Vec3 wall = mark.add(dir.scale(off - 0.4)), look = wall.add(0, 4.5, 0);
        // Everything that matters seen from it: them, the wall they go into, and as much of the front as there is of it.
        for (double back : new double[] {8, 6, 4, 2.5, 10}) for (double aside : new double[] {6, -6, 8, -8, 4, -4, 10, -10, 2, -2}) for (double up : new double[] {2.4, 4, 6, 8}) {
            Vec3 cam = wall.add(dir.scale(-back)).add(across.scale(aside)).add(0, up, 0);
            boolean clear = true;
            for (Vec3 at : new Vec3[] {mark.add(0, 1, 0), wall.add(0, 1.5, 0), wall.add(0, 5, 0), wall.add(0, 9, 0), wall.add(across.scale(2)).add(0, 3, 0), wall.add(across.scale(-2)).add(0, 3, 0)})
                clear &= f.level.clip(new ClipContext(cam, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, f.sylar)).getType() == HitResult.Type.MISS;
            if (clear) return new Vec3[] {cam, look};
        }
        return new Vec3[] {mark.add(dir.scale(-4)).add(across.scale(7)).add(0, 3, 0), look};
    }

    /** Ticks since the throw's hand came up. */
    public static int since() { FrozenCityFight.Fight f = FrozenCityFight.state(); return f == null ? 1000 : f.ticks - began; }
}
