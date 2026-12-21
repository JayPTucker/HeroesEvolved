package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.client.effects.PowerParticle;
import com.jayptucker.heroesevolved.client.effects.TimedParticle;
import com.jayptucker.heroesevolved.client.effects.intro.FrozenDebris;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * A particle's own clock: in slowed time it ticks once every few client ticks and draws the time between with a slowed
 * partial tick, so smoke, splashes, sparks and dust drift at the field's rate; stopped, it hangs still. Our own power
 * particles do the same (Trello #292: a jolt's sparks, a frost blast's frost, embers hang in stopped time and crawl in
 * slowed time, area or server-wide), except near someone who moves in bent time (they keep that one's pace) and the
 * time power's own ({@link PowerParticle#isTimeless}: its field and pulses). They follow server fields, not a scene's
 * film, which times its own. A breaking block's debris in the way back's frozen moment slows and hangs too
 * ({@link FrozenDebris}).
 */
@Mixin(Particle.class)
public abstract class TemporalParticleMixin implements TimedParticle {
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;
    @Shadow protected int age;
    @Shadow protected int lifetime;
    /** Starts due, so a particle's first tick (an explosion's first puff, a splash) happens the moment it appears. */
    @Unique private double heroes$progress = 1;
    @Unique private float heroes$rate = 1;
    /** A breaking block's debris: in the way back's frozen moment it slows and hangs where time takes it. */
    @Unique private boolean heroes$debris;

    @Override
    public void heroes$debris() { heroes$debris = true; }

    @Override
    public boolean heroes$advance() {
        float rate = (Object) this instanceof PowerParticle power
                ? !ClientTimeFlow.active() || power.isTimeless() || ClientTimeFlow.moverNear(x, y, z, 2.5) ? 1 : ClientTimeFlow.fieldRate(x, y, z)
                : ClientTimeFlow.rate(x, y, z);
        if (heroes$debris && FrozenDebris.hangs()) rate = Math.min(rate, FrozenDebris.rate(age, lifetime));
        heroes$rate = rate;
        if (rate >= 1) {
            heroes$progress = 0;
            return true;
        }
        heroes$progress += rate;
        if (heroes$progress < 1) return false;
        heroes$progress -= 1;
        return true;
    }

    @Override
    public float heroes$partial(float partial) {
        if (heroes$rate >= 1) return partial;
        // Past 1 it carries on along the last step, which is where the next real tick will start from.
        return (float) Math.min(1 + heroes$rate, heroes$progress + partial * heroes$rate);
    }
}
