package com.jayptucker.heroesevolved.formula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The Shanti strain in one body ({@link ShantiService}), kept through death: whether it is there, how long it has been
 * there (in ticks of play, so a logged-out body doesn't worsen), and until when a cure keeps it from coming back.
 *
 * @param infected    the strain is in the blood
 * @param ticks       ticks of play since it took hold (a Regeneration owner's count runs at half speed)
 * @param immuneUntil the calendar time ({@code village/Days.clock}) until which a cure protects this body, or -1
 */
public record ShantiInfection(boolean infected, int ticks, long immuneUntil) {
    public static final ShantiInfection NONE = new ShantiInfection(false, 0, -1);

    public static final Codec<ShantiInfection> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("infected", false).forGetter(ShantiInfection::infected),
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(ShantiInfection::ticks),
            Codec.LONG.optionalFieldOf("immune_until", -1L).forGetter(ShantiInfection::immuneUntil)
    ).apply(instance, ShantiInfection::new));

    public ShantiInfection caught() { return new ShantiInfection(true, 0, immuneUntil); }
    public ShantiInfection worse(int by) { return new ShantiInfection(infected, Math.max(0, ticks + by), immuneUntil); }
    public ShantiInfection cleared(long immuneUntil) { return new ShantiInfection(false, 0, immuneUntil); }
}
