package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * What the End portal asks, for admins (the console's "End portal" row does the same; {@link PortalPact}):
 * {@code /heroesevolved portal status}, {@code portal needs <1 to 4>}, {@code portal spacetime <true|false>},
 * {@code portal defaults}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PortalCommands {
    private PortalCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("portal")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), PortalPact.status(c.getSource().getServer()))))
                        .then(Commands.literal("needs").then(Commands.argument("players", IntegerArgumentType.integer(1, PortalGeometry.SIDES)).executes(c -> {
                            PortalPact.get(c.getSource().getServer()).needed(IntegerArgumentType.getInteger(c, "players"));
                            return reply(c.getSource(), PortalPact.status(c.getSource().getServer()));
                        })))
                        .then(Commands.literal("spacetime").then(Commands.argument("needed", BoolArgumentType.bool()).executes(c -> {
                            PortalPact.get(c.getSource().getServer()).time(BoolArgumentType.getBool(c, "needed"));
                            return reply(c.getSource(), PortalPact.status(c.getSource().getServer()));
                        })))
                        .then(Commands.literal("defaults").executes(c -> reply(c.getSource(), PortalPact.reset(c.getSource().getServer()))))));
    }

    private static int reply(CommandSourceStack to, String line) {
        to.sendSuccess(() -> Component.literal(line), true);
        return 1;
    }
}
