package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.duplication.One;
import com.jayptucker.heroesevolved.duplication.Selves;
import com.jayptucker.heroesevolved.mirage.Lie;
import com.jayptucker.heroesevolved.mirage.Lies;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** What a boss has to ask of somebody past the lock table ({@link BossLocks}): whether a power has just got them out of its blow, and where else they seem to be. */
public final class BossAnswers {
    private BossAnswers() {}

    /** A power used in the last {@code within} ticks carries its user out of a blow, or lets them stand through it (a timed answer). */
    public static boolean spared(ServerPlayer p, int within) {
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
        return key != null && switch (key.role()) {
            case BRACE, WALL -> NuclearShields.canBrace(p) || BossLocks.usedWithin(p, within);
            case DODGE, STOP -> BossLocks.usedWithin(p, within);
            default -> false;
        };
    }
    /** What {@code p} has told that stands somewhere and hasn't come true. */
    public static List<Lie> lies(ServerPlayer p) { return !Lies.any() ? List.of() : Lies.of(p).stream().filter(l -> !l.isTrue() && !l.shape.heard() && !l.shape.worn() && !l.shape.great()).toList(); }
    /** The others of {@code p}, if they are several. */
    public static List<LivingEntity> bodies(ServerPlayer p) {
        if (!BossLocks.has(p, NewPowers.DUPLICATION)) return List.of();
        List<LivingEntity> out = new ArrayList<>();
        for (One o : Selves.of(p).ones()) if (o.here()) out.add(o.body);
        return out;
    }
}
