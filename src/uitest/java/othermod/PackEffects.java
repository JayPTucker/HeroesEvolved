package othermod;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Somebody else's code putting an effect on somebody: it stands outside this mod's packages, so {@code story/sylar/Meddling} takes it for another mod. */
public final class PackEffects {
    private PackEffects() {}

    public static boolean put(LivingEntity on, Holder<MobEffect> effect, int ticks, int amplifier, Entity by) {
        return on.addEffect(new MobEffectInstance(effect, ticks, amplifier), by);
    }
}
