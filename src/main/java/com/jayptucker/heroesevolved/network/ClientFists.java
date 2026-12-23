package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Fists;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Whose fists are up on this client, in real time so nothing outlives a world change. While they are, the renderers
 * draw that body's {@linkplain Fists#stowed stowed} items as empty hands (mixin/FistsHandItemMixin,
 * FistsFirstPersonMixin, FistsArmPoseMixin); {@code client/FistsClient} raises the local player's item again after.
 */
public final class ClientFists {
    private static final Map<Integer, Long> UNTIL = new HashMap<>();

    /** What these wake is in the hands themselves: whatever was in them, a sword too, isn't drawn until it is over. */
    private static final Set<ArmPose> BARE = EnumSet.of(ArmPose.HEAVY_AWAKEN, ArmPose.SHADE_AWAKEN, ArmPose.OG_AWAKEN, ArmPose.ENT_AWAKEN);

    private ClientFists() {}

    public static void raise(int entityId, int ticks) {
        if (ticks <= 0) UNTIL.remove(entityId);
        else UNTIL.put(entityId, Util.getMillis() + ticks * 50L);
    }

    public static boolean up(int entityId) {
        Long until = UNTIL.get(entityId);
        if (until == null) return false;
        if (Util.getMillis() < until) return true;
        UNTIL.remove(entityId);
        return false;
    }

    /** Is {@code stack}, held by {@code holder}, put away right now? */
    public static boolean hides(Entity holder, ItemStack stack) {
        if (holder == null || stack.isEmpty()) return false;
        ArmPose pose = ClientArmPoseState.get(holder.getId());
        return pose != null && BARE.contains(pose) || Fists.stowed(stack) && up(holder.getId());
    }

    public static void clear() { UNTIL.clear(); }
}
