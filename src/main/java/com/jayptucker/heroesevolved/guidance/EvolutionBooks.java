package com.jayptucker.heroesevolved.guidance;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.LifelongFlags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Everybody's first copy of <i>Activating Evolution</i>, the player's guide ({@link EvolutionBookItem}): in their pack the first
 * time they come into a world, and with them as they fall (nothing of a pack burns). Another is crafted.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EvolutionBooks {
    /** Set on a player once they were handed theirs. */
    public static final String SETTLED = "heroesevolved_evolution_book";

    private EvolutionBooks() {}

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) hand(player); }

    /** Hands {@code player} their copy, once. True if it was given now. */
    public static boolean hand(ServerPlayer player) {
        if (LifelongFlags.has(player, SETTLED)) return false;
        LifelongFlags.set(player, SETTLED);
        ItemStack book = EvolutionBookItem.copies(1);
        if (!player.getInventory().add(book)) player.drop(book, false);
        return true;
    }
}
