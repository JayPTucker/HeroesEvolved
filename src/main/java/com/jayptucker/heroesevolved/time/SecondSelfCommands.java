package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The Other You's admin controls (the Commands tab finds them under {@code /heroesevolved}; the console's events page
 * has a "The Other You" row that runs the same {@link AdminEvents} lines):
 * <ul>
 *     <li>{@code otherself list}: every split player, the other self's job, where it stands, time left, what it mined.</li>
 *     <li>{@code otherself split [player]}: splits a player in two for the configured time, power or not.</li>
 *     <li>{@code otherself stop [player]}: folds a player's other self back (what it mined is handed over);
 *     {@code otherself stopall} folds back every one.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SecondSelfCommands {
    private SecondSelfCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("otherself")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), SecondSelf.status())))
                        .then(onPlayer("split", true))
                        .then(onPlayer("stop", false))
                        .then(Commands.literal("stopall").executes(c -> reply(c.getSource(),
                                AdminEvents.cancel(c.getSource().getServer(), null, "otherself"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> onPlayer(String name, boolean start) {
        return Commands.literal(name)
                .executes(c -> reply(c.getSource(), run(c.getSource(), c.getSource().getPlayerOrException(), start)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), run(c.getSource(), EntityArgument.getPlayer(c, "target"), start))));
    }

    private static String run(CommandSourceStack source, ServerPlayer target, boolean start) {
        return start ? AdminEvents.start(source.getServer(), target, "otherself", 0)
                : AdminEvents.cancel(source.getServer(), target, "otherself");
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
