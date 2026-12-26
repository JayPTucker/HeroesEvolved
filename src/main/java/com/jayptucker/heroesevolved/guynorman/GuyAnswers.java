package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.duplication.One;
import com.jayptucker.heroesevolved.duplication.Selves;
import com.jayptucker.heroesevolved.mirage.Lie;
import com.jayptucker.heroesevolved.mirage.Lies;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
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
        BossLocks.Key key = f.held(p) ? null : BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
        boolean out = key != null && switch (key.role()) {
            case BRACE, WALL -> NuclearShields.canBrace(p) || BossLocks.usedWithin(p, GuyGeometry.DODGE);
            case DODGE, STOP -> BossLocks.usedWithin(p, GuyGeometry.DODGE);
            default -> false;
        };
        if (out) f.sound(p.position(), SoundEvents.SHIELD_BLOCK, 1, 1.4F);
        return out;
    }

    /** Where a blow meant for {@code p} is aimed. Each lie of theirs has him once, and he can't tell which of a Duplicator is the one. */
    static Vec3 aimed(GuyFight f, ServerPlayer p) {
        for (Lie l : lies(p)) if (near(f, l.at) && f.fooled.add(l.id)) return l.at;
        List<LivingEntity> all = bodies(p);
        return all.isEmpty() ? p.position() : f.level.random.nextInt(all.size() + 1) == 0 ? p.position() : all.get(f.level.random.nextInt(all.size())).position();
    }
    /** Everywhere somebody seems to stand: what falls out of the air follows any of it. */
    static List<Vec3> places(GuyFight f) {
        List<Vec3> out = new ArrayList<>();
        for (ServerPlayer p : f.targets()) {
            out.add(p.position());
            for (LivingEntity body : bodies(p)) out.add(body.position());
            for (Lie l : lies(p)) if (near(f, l.at)) out.add(l.at);
        }
        return out;
    }
    /** What lands on one of a Duplicator lands on them. */
    static void struck(GuyFight f, Vec3 at, double wide, float hurt) {
        for (ServerPlayer p : f.targets()) for (LivingEntity body : bodies(p))
            if (GuyGeometry.flat(body.position(), at) <= wide && Math.abs(body.getY() - at.y) < 2.6) body.hurt(body.damageSources().mobAttack(f.him), hurt * f.blows());
    }

    private static boolean near(GuyFight f, Vec3 at) { return GuyGeometry.flat(at, f.him.position()) < GuyGeometry.GROUND && Math.abs(at.y - f.him.getY()) < 6; }
    /** What {@code p} has told that stands somewhere and hasn't come true. */
    private static List<Lie> lies(ServerPlayer p) { return !Lies.any() ? List.of() : Lies.of(p).stream().filter(l -> !l.isTrue() && !l.shape.heard() && !l.shape.worn() && !l.shape.great()).toList(); }
    /** The others of {@code p}, if they are several. */
    private static List<LivingEntity> bodies(ServerPlayer p) {
        if (!BossLocks.has(p, NewPowers.DUPLICATION)) return List.of();
        List<LivingEntity> out = new ArrayList<>();
        for (One o : Selves.of(p).ones()) if (o.here()) out.add(o.body);
        return out;
    }
}
