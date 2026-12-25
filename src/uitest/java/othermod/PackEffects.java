package othermod;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** Somebody else's code, putting an effect on somebody or sending them away: it stands outside this mod's packages, so {@code story/sylar/Meddling} takes it for another mod. */
public final class PackEffects {
    private PackEffects() {}

    public static boolean put(LivingEntity on, Holder<MobEffect> effect, int ticks, int amplifier, Entity by) {
        return on.addEffect(new MobEffectInstance(effect, ticks, amplifier), by);
    }

    /** Sent to another world, as a teleporter or a portal of a mod's sends whoever stands in it. */
    public static Entity send(Entity who, ServerLevel to, Vec3 at) {
        return who.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
    }

    /** The same, by the other way there is. */
    public static boolean teleport(Entity who, ServerLevel to, Vec3 at) {
        return who.teleportTo(to, at.x, at.y, at.z, java.util.Set.of(), 0, 0);
    }
}
