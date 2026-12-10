package com.jayptucker.heroesevolved.radio;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.commands.Commands;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /radio silence}: anyone may silence the distress calls that reached them (Trello #268). The [Silence] button on
 * a call's chat line runs it. See {@link EmergencyBand#silence}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RadioCommands {
    private RadioCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("radio")
                .then(Commands.literal("silence").executes(context -> EmergencyBand.silence(context.getSource().getPlayerOrException()))));
    }
}
