package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
 * Time fields' admin controls (the Commands tab finds them under {@code /heroesevolved}; the console's events page has
 * a "Time fields" row that runs the same {@link AdminEvents} lines):
 * <ul>
 *     <li>{@code timefields list}: the settings and every running field (whose, how slow, where).</li>
 *     <li>{@code timefields slow|stop [player]}: a timed Between Seconds or Still World round a player, power or not.</li>
 *     <li>{@code timefields end [player]}: ends a player's fields; {@code timefields endall} ends every one and sets off
 *     every blast bent time was holding or pacing ({@link TimeBlasts#release}).</li>
 *     <li>{@code timefields settings|reach area|server|radius <blocks>|perception <blocks>|catches always|pvp|never|defaults}:
 *     the server settings, changed and saved to the config file ({@link TimeFieldSettings}); the console's "Time field
 *     settings" row does the same.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeFieldCommands {
    private TimeFieldCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("timefields")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), TimeFlow.status(c.getSource().getServer()))))
                        .then(start("slow", 0))
                        .then(start("stop", 1))
                        .then(Commands.literal("end")
                                .executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(),
                                        c.getSource().getPlayerOrException(), "timefields")))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(),
                                                EntityArgument.getPlayer(c, "target"), "timefields")))))
                        .then(Commands.literal("endall").executes(c -> reply(c.getSource(),
                                AdminEvents.cancel(c.getSource().getServer(), null, "timefields"))))
                        .then(Commands.literal("settings").executes(c -> reply(c.getSource(), TimeFieldSettings.describe())))
                        .then(Commands.literal("reach")
                                .then(Commands.literal("area").executes(c -> reply(c.getSource(), TimeFieldSettings.reach(TimeFlow.Reach.AREA))))
                                .then(Commands.literal("server").executes(c -> reply(c.getSource(), TimeFieldSettings.reach(TimeFlow.Reach.SERVER)))))
                        .then(Commands.literal("radius").then(Commands.argument("blocks", IntegerArgumentType.integer(8, 256))
                                .executes(c -> reply(c.getSource(), TimeFieldSettings.radius(IntegerArgumentType.getInteger(c, "blocks"))))))
                        .then(Commands.literal("perception").then(Commands.argument("blocks", IntegerArgumentType.integer(8, 256))
                                .executes(c -> reply(c.getSource(), TimeFieldSettings.perception(IntegerArgumentType.getInteger(c, "blocks"))))))
                        .then(catches())
                        .then(Commands.literal("defaults").executes(c -> reply(c.getSource(), TimeFieldSettings.defaults())))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> catches() {
        var node = Commands.literal("catches");
        for (TimeFlow.Catches rule : TimeFlow.Catches.values())
            node.then(Commands.literal(rule.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c -> reply(c.getSource(), TimeFieldSettings.catches(rule))));
        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> start(String name, int variant) {
        return Commands.literal(name)
                .executes(c -> reply(c.getSource(), begin(c.getSource(), c.getSource().getPlayerOrException(), variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), begin(c.getSource(), EntityArgument.getPlayer(c, "target"), variant))));
    }

    private static String begin(CommandSourceStack source, ServerPlayer target, int variant) {
        return AdminEvents.start(source.getServer(), target, "timefields", variant);
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
