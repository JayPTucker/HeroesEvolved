package com.jayptucker.heroesevolved.client.aerolite;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.aerolite.AeroliteArmorItem;
import com.jayptucker.heroesevolved.aerolite.AeroliteLift;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aerolite's motion for the player at this keyboard. Players are moved by their own client (the server takes the
 * position it is sent), so the lift's climb and the full armour set's drift are applied here, before the player's tick
 * moves them, from the keys held: Sneak sinks in a lift, Jump held while falling drifts. The rules themselves are in
 * {@link AeroliteLift#carry} and {@link AeroliteArmorItem#glide}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class AeroliteClient {
    private AeroliteClient() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player.input == null) return;
        if (!AeroliteLift.carry(player, player.input.shiftKeyDown))
            AeroliteArmorItem.glide(player, player.input.jumping);
    }
}
