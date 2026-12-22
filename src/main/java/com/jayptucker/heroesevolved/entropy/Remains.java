package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** What's Left: a foe that fell to ash leaves its own shape standing. The others go on following it; knocked, it comes down on them. */
final class Remains {
    private record Shape(ServerPlayer owner, ServerLevel level, Vec3 at, float yaw, double high, LivingEntity was, long until) {}
    private static final List<Shape> SHAPES = new ArrayList<>();

    private Remains() {}

    static void stand(ServerPlayer p, LivingEntity t, Vec3 at, float yaw) {
        SHAPES.add(new Shape(p, p.serverLevel(), at, yaw, t.getBbHeight(), t, p.serverLevel().getGameTime() + EntropyGeometry.STATUE));
        EntropyService.show(p, Piece.ENT_STATUE, at, at.add(Vec3.directionFromRotation(0, yaw)), Math.clamp(t.getBbHeight(), .3, 12), t);
    }

    static void tick(MinecraftServer server) {
        SHAPES.removeIf(s -> s.level.getGameTime() > s.until);
        for (Shape s : SHAPES) if (s.level.getGameTime() % 10 == 0)
            for (LivingEntity t : StyleHits.foes(s.owner, s.at.add(0, 1, 0), 10)) if (t instanceof Mob mob && t.getType() == s.was.getType() && !Casts.boss(t) && (mob.getTarget() == null || mob.getTarget().distanceToSqr(mob) > 25)) {
                mob.setTarget(null);
                if (mob.position().distanceToSqr(s.at) > 4) mob.getNavigation().moveTo(s.at.x, s.at.y, s.at.z, 1);
            }
    }

    /** A knock on the one in front of them: it comes down on whoever is behind it. */
    static boolean knock(ServerPlayer p) {
        Vec3 way = StyleHits.level(p);
        for (Shape s : SHAPES) {
            Vec3 to = s.at.subtract(p.position()).multiply(1, 0, 1);
            if (s.level != p.serverLevel() || to.length() > EntropyGeometry.REACH + 1 || to.normalize().dot(way) < .5) continue;
            SHAPES.remove(s);
            Vec3 end = s.at.add(way.scale(s.high));
            EntropyService.show(p, Piece.ENT_STATUE_FALLS, s.at, end, Math.clamp(s.high, .3, 12), s.was);
            EntropyService.sound(p, s.at, SoundEvents.GRAVEL_FALL, 1.4F, .6F);
            EntropyService.after(p, 8, () -> {
                for (LivingEntity t : StyleHits.foes(p, s.at.add(way.scale(s.high * .6)).add(0, .8, 0), 1 + s.high * .6)) { StyleHits.hurt(p, t, (float) EntropyService.damage(p, 6)); Places.print(p, t, Place.HEAD, Places.How.QUIET); }
                EntropyService.shake(p, end, 9, .3F, 7);
                EntropyService.sound(p, end, SoundEvents.SAND_BREAK, 1.6F, .5F);
            });
            return true;
        }
        return false;
    }
    static int standing(ServerPlayer p) { int n = 0; for (Shape s : SHAPES) if (s.owner == p) n++; return n; }
    static void forget(ServerPlayer p) { SHAPES.removeIf(s -> s.owner == p); }
    static void clear() { SHAPES.clear(); }
}
