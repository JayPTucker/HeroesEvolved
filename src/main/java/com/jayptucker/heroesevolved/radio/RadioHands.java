package com.jayptucker.heroesevolved.radio;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Talking into a handset, or letting go of one, never crashes the game. Simple Radio looks its frequency up and uses it
 * without asking whether it is there, and for one tick it isn't: a radio new in the hand, or just retuned, reaches the
 * player's game with its id a tick before that game has the frequency. A click (or a release) in that tick closed the whole
 * game. So the frequency is made first, on whichever side this is.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadioHands {
    private RadioHands() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void press(PlayerInteractEvent.RightClickItem event) {
        RadioLink.known(event.getItemStack(), event.getLevel().isClientSide);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void letGo(LivingEntityUseItemEvent.Stop event) {
        RadioLink.known(event.getItem(), event.getEntity().level().isClientSide);
    }
}
