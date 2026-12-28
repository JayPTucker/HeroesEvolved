package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.shade.ShadeNodes;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;

/**
 * The Lighthouse Lens for somebody who isn't a Sunborn, its Flash: they hold it up over their head and are the lighthouse. The beam goes round
 * once, and whoever it passes over can't see, on the tick it is seen to pass; the dead burn in it. Walls keep it off.
 */
public final class OnceRound extends RelicMoves.Use {
    /** The way they faced as they raised it: the beam starts and ends there. */
    private final double from;
    private final Set<UUID> passed = new HashSet<>();

    OnceRound(ServerPlayer p) {
        super(p, RelicMoves.Move.LENS);
        Vec3 way = StyleHits.level(p);
        from = Math.atan2(way.z, way.x);
    }

    @Override void begins() {
        ArmPosePayload.show(p, ArmPose.RELIC_LENS, LAMP_TICKS);
        SetPiecePayload.send(level, Piece.RELIC_LENS, p.position(), p.position().add(Math.cos(from), 0, Math.sin(from)), (float) LAMP_REACH, p);
        stands(Piece.RELIC_LENS, p.position(), LAMP_TICKS);
        StyleHits.sound(p, SoundEvents.BEACON_ACTIVATE, .8F, 1.7F);
    }

    @Override protected boolean tick() {
        if (age == LAMP_RAISED) { StyleHits.sound(p, SoundEvents.BEACON_POWER_SELECT, 1, 1.2F); StyleHits.sound(p, SoundEvents.TRIDENT_THROW.value(), .7F, .5F); }
        if (age == LAMP_RAISED + LAMP_ROUND / 2) ShadeNodes.flash(level, p.position(), LAMP_REACH, p);
        if (age > LAMP_RAISED && age <= LAMP_RAISED + LAMP_ROUND) round(turned(age - 1), turned(age));
        return age < LAMP_TICKS;
    }

    /** Whoever stands between where the beam was and where it is now. */
    private void round(double was, double now) {
        Vec3 lamp = p.position().add(0, LAMP_HIGH, 0);
        for (LivingEntity foe : StyleHits.foes(p, p.position(), LAMP_REACH)) {
            if (passed.contains(foe.getUUID())) continue;
            Vec3 to = foe.position().subtract(p.position());
            double far = to.horizontalDistance(), wide = Math.atan2(foe.getBbWidth() * .5 + .2, Math.max(.3, far));
            double at = Math.floorMod((long) Math.round((Math.atan2(to.z, to.x) - from) * 1e6), (long) Math.round(Math.PI * 2e6)) / 1e6;
            // (Right under it, all of it is on them; and what stands across the way it starts is lit as it starts.)
            boolean under = far < 1, lit = at >= was - wide && at <= now + wide || at - Math.PI * 2 >= was - wide && at - Math.PI * 2 <= now + wide;
            if (!under && !lit || !StyleHits.exposed(p, lamp, foe.getEyePosition())) continue;
            passed.add(foe.getUUID());
            Captives.hold(p, foe, Captives.How.BLIND, LAMP_BLIND);
            SetPiecePayload.sendSeeded(level, Piece.SUN_BLIND, foe.getEyePosition(), foe.getEyePosition().add(0, 1, 0), Math.max(.6F, foe.getBbWidth()), foe, 0, LAMP_BLIND);
            if (Places.undead(foe)) foe.igniteForSeconds(LAMP_BURNS);
        }
    }
}
