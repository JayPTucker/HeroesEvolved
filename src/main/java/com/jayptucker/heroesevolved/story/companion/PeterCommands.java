package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Peter at home, for admins (the Commands tab finds them under {@code /heroesevolved}; the console's events page has a
 * "Peter (brought home)" row that runs the same lines):
 * <ul>
 *     <li>{@code peter status}: whether he was left or taken, where he is, and what he's doing.</li>
 *     <li>{@code peter here [player]}: a taken Peter beside a player, following them.</li>
 *     <li>{@code peter home}: sends him home now.</li>
 *     <li>{@code peter reset}: no Peter, as if the way back had never reached him.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PeterCommands {
    private PeterCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("peter")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), PeterHome.status(c.getSource().getServer()))))
                        .then(Commands.literal("here")
                                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "peter", 0)))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "peter", 0)))))
                        .then(Commands.literal("home").executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(), null, "peter"))))
                        .then(Commands.literal("reset").executes(c -> reply(c.getSource(), PeterHome.reset(c.getSource().getServer()))))
                        // What the world remembers of the way back, without a trip (the console's Remember taken / left).
                        .then(Commands.literal("remember")
                                .then(Commands.literal("taken").executes(c -> reply(c.getSource(),
                                        PeterHome.remember(c.getSource().getServer(), c.getSource().getPlayer(), true))))
                                .then(Commands.literal("left").executes(c -> reply(c.getSource(),
                                        PeterHome.remember(c.getSource().getServer(), c.getSource().getPlayer(), false)))))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
