package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossAnswers;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.mirage.Lie;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * What one power can do to Guynorman and another can't, past the key every power has to his blades and his split ({@link BossLocks}): slowed
 * light keeps the split open, a cut sends his own fist back at him, he goes for a lie, or for the wrong one of somebody who is several.
 */
final class GuyAnswers {
    private GuyAnswers() {}

    /** A power used as his blow lands carries its user out of it, or lets them stand through it (what {@link BossLocks} calls a timed answer). */
    static boolean spared(GuyFight f, ServerPlayer p) {
        boolean out = !f.held(p) && BossAnswers.spared(p, GuyGeometry.DODGE);
        if (out) f.sound(p.position(), SoundEvents.SHIELD_BLOCK, 1, 1.4F);
        return out;
    }

    /** Where a blow meant for {@code p} is aimed. Each lie of theirs has him once, and he can't tell which of a Duplicator is the one. */
    static Vec3 aimed(GuyFight f, ServerPlayer p) {
        for (Lie l : BossAnswers.lies(p)) if (near(f, l.at) && f.fooled.add(l.id)) return l.at;
        List<LivingEntity> all = BossAnswers.bodies(p);
        return all.isEmpty() ? p.position() : f.level.random.nextInt(all.size() + 1) == 0 ? p.position() : all.get(f.level.random.nextInt(all.size())).position();
    }
    /** Everywhere somebody seems to stand: what falls out of the air follows any of it. */
    static List<Vec3> places(GuyFight f) {
        List<Vec3> out = new ArrayList<>();
        for (ServerPlayer p : f.targets()) {
            out.add(p.position());
            for (LivingEntity body : BossAnswers.bodies(p)) out.add(body.position());
            for (Lie l : BossAnswers.lies(p)) if (near(f, l.at)) out.add(l.at);
        }
        return out;
    }
    /** What lands on one of a Duplicator lands on them. */
    static void struck(GuyFight f, Vec3 at, double wide, float hurt) {
        for (ServerPlayer p : f.targets()) for (LivingEntity body : BossAnswers.bodies(p))
            if (GuyGeometry.flat(body.position(), at) <= wide && Math.abs(body.getY() - at.y) < 2.6) body.hurt(body.damageSources().mobAttack(f.him), hurt * f.blows());
    }

    private static boolean near(GuyFight f, Vec3 at) { return GuyGeometry.flat(at, f.him.position()) < GuyGeometry.GROUND && Math.abs(at.y - f.him.getY()) < 6; }
}
