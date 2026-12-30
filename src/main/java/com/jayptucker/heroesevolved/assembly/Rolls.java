package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** How anything with a wheel on it goes: along the ground, up a step, off an edge, and (if it's been told how) up a wall and over the top. */
final class Rolls {
    static final double HALF = .28, TALL = .7;
    /** How much of a wall it'll go up. */
    static final int CLIMBS = 16;
    private Rolls() {}

    private static AABB box(Vec3 at) { return new AABB(at.x - HALF, at.y + .02, at.z - HALF, at.x + HALF, at.y + TALL, at.z + HALF); }
    private static boolean free(Work w, Vec3 at) { return w.level.hasChunkAt(BlockPos.containing(at)) && w.level.noCollision(null, box(at)); }

    /** One tick of going {@code way} (flat, a unit long) at {@code speed}. False if there's something in the way it can't get up. */
    static boolean go(Work w, Vec3 way, double speed) {
        boolean ok = true;
        if (speed > 0) {
            // A step at a time, so nothing's gone through.
            int steps = (int) Math.ceil(speed / .4);
            for (int i = 0; i < steps && ok; i++) ok = step(w, way.scale(speed / steps), speed / steps);
        }
        if (w.climbed == 0 || !ok) fall(w);
        w.turn += (float) (speed / .45);
        return ok;
    }
    private static boolean step(Work w, Vec3 by, double speed) {
        Vec3 to = w.at.add(by);
        if (free(w, to)) { w.at = to; if (w.climbed > 0) w.climbed = 0; return true; }
        for (double up : new double[]{.5, 1.02}) if (free(w, w.at.add(0, up, 0)) && free(w, to.add(0, up, 0))) { w.at = to.add(0, up, 0); return true; }
        if (!AssemblySkills.has(w.owner, AssemblySkills.UP_THE_WALL) || w.climbed > CLIMBS * 3 || !free(w, w.at.add(0, speed, 0))) return false;
        w.at = w.at.add(0, speed, 0);
        w.climbed++;
        return true;
    }
    private static void fall(Work w) {
        w.climbed = 0;
        if (w.hung) { w.hung = false; w.falls = 0; }
        if (!free(w, w.at.add(0, -.06, 0))) { if (w.falls > 0) w.falls = 0; settle(w); return; }
        w.falls = Math.min(1.4, w.falls + .08);
        for (double left = w.falls; left > 0; left -= .2) {
            Vec3 to = w.at.add(0, -Math.min(.2, left), 0);
            if (!free(w, to)) { w.falls = 0; settle(w); return; }
            w.at = to;
        }
    }
    /** Right down onto it. */
    private static void settle(Work w) { for (int i = 0; i < 4 && free(w, w.at.add(0, -.02, 0)); i++) w.at = w.at.add(0, -.02, 0); }

    /** Everybody it goes over: hurt, and knocked aside. Each of them once a second. */
    static int over(Work w, Vec3 way, float damage, double shove) {
        int n = 0;
        for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(.7, .3, .7).expandTowards(0, 1.1, 0), t -> Casts.foe(w.owner, t))) {
            Long last = w.had.get(t);
            if (last != null && w.now() - last < 20) continue;
            w.had.put(t, w.now());
            Machines.hit(w, t, damage);
            if (shove > 0 && t.isAlive()) {
                Vec3 side = t.position().subtract(w.at).multiply(1, 0, 1);
                Casts.move(t, way.scale(shove).add(side.lengthSqr() < 1e-4 ? Vec3.ZERO : side.normalize().scale(shove * .4)).add(0, .3, 0));
            }
            n++;
        }
        return n;
    }

    /** Tow Bar: friends and animals just behind when it sets off come along, four of them at the most. */
    static void tow(Entity puller, ServerPlayer owner, Vec3 at, Vec3 way, List<Entity> behind) {
        if (!AssemblySkills.has(owner, AssemblySkills.TOW_BAR)) return;
        behind.removeIf(e -> !e.isAlive() || e.level() != owner.level() || e.isShiftKeyDown() || e.position().distanceToSqr(at) > 100);
        if (behind.size() < 4) for (LivingEntity e : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.4), e -> e != puller && e.isAlive() && !e.isShiftKeyDown() && !e.isPassenger()
                && (e instanceof Animal || Throws.friend(owner, e)))) if (behind.size() < 4 && !behind.contains(e)) behind.add(e);
        Vec3 ahead = at;
        for (Entity e : new ArrayList<>(behind)) {
            Vec3 to = ahead.subtract(e.position());
            double far = to.horizontalDistance();
            if (far > 1.8) {
                Vec3 pull = to.multiply(1, 0, 1).normalize().scale(Math.min(.95, (far - 1.6) * .5));
                com.jayptucker.heroesevolved.combat.StyleMotion.push(e, new Vec3(pull.x, to.y > .6 ? .42 : Math.min(0, e.getDeltaMovement().y), pull.z));
                e.resetFallDistance();
            }
            ahead = e.position();
        }
    }
}
