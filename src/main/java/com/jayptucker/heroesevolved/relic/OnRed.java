package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.item.RedSignalLampItem;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.redshift.RedLight;
import com.jayptucker.heroesevolved.redshift.SlowLight;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;

/**
 * The Red Signal Lamp for somebody who isn't a runner: a rap on its cap and the other arm straight out, as a signal's is on red, and nothing that is on its way to them
 * hurries any more. It goes where they go. What it is to be in red light, and whom it spares, {@link SlowLight} says: it is the same light a runner holds.
 */
public final class OnRed extends RelicMoves.Use implements RedLight {
    /** How far they go before the light is said to have moved with them (blocks). */
    private static final double STEP = .75;
    private Vec3 middle;
    private boolean lit;

    OnRed(ServerPlayer p) { super(p, RelicMoves.Move.LAMP); middle = p.position(); }

    @Override void begins() {
        ArmPosePayload.show(p, ArmPose.RELIC_LAMP, RED_POSE);
        SetPiecePayload.send(level, Piece.RELIC_LAMP, p.position(), p.position().add(StyleHits.level(p)), (float) RED_REACH, p);
        stands(Piece.RELIC_LAMP, p.position(), RED_TICKS);
        StyleHits.sound(p, SoundEvents.CHAIN_HIT, .7F, 1.3F);
    }

    @Override protected boolean tick() {
        if (age == RED_TAPPED) {
            lit = true;
            middle = p.position();
            RedSignalLampItem.burns(RedSignalLampItem.on(p), level, RED_LASTS);
            SlowLight.lit(this);
            StyleHits.sound(p, SoundEvents.BELL_BLOCK, .9F, .8F);
            StyleHits.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .5F);
        } else if (lit && p.position().distanceToSqr(middle) > STEP * STEP) { middle = p.position(); TimeFlow.regather(); }
        if (age == RED_TICKS - RED_CLOSES) { StyleHits.sound(p, SoundEvents.BELL_BLOCK, .6F, 1.5F); StyleHits.sound(p, SoundEvents.CHAIN_FALL, .5F, .8F); }
        return age < RED_TICKS;
    }
    @Override protected void end() {
        SlowLight.out(this);
        RedSignalLampItem.burns(RedSignalLampItem.on(p), level, 0);
    }

    @Override public ServerPlayer owner() { return p; }
    @Override public ServerLevel where() { return level; }
    @Override public List<Vec3> centres() { return List.of(middle); }
    @Override public double reach() { return RED_REACH; }
    @Override public int slows() { return RED_SLOWS; }
}
