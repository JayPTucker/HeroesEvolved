package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.combat.Fists;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Whose fists are up on this client, in real time so nothing outlives a world change. While they are, the renderers
 * draw that body's {@linkplain Fists#stowed stowed} items as empty hands (mixin/FistsHandItemMixin,
 * FistsFirstPersonMixin, FistsArmPoseMixin); {@code client/FistsClient} raises the local player's item again after.
 */
public final class ClientFists {
    private static final Map<Integer, Long> UNTIL = new HashMap<>();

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
        return holder != null && Fists.stowed(stack) && up(holder.getId());
    }

    public static void clear() { UNTIL.clear(); }
}
