package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The new world for admins (the Commands tab finds them under {@code /heroesevolved}; the console's events page has a
 * "New world" row running the same lines, {@link NewWorldAdmin}):
 * <ul>
 *     <li>{@code newworld status}: who has crossed, where they came down, who is falling.</li>
 *     <li>{@code newworld cross [player]}: send a player across now (their power torn out, the fall).</li>
 *     <li>{@code newworld debris [player]}: pieces of the End coming down round a player.</li>
 *     <li>{@code newworld visit [player]}: into the new world with nothing taken, to look round.</li>
 *     <li>{@code newworld oldpowers allow|bar}: whether those who crossed may be given old powers (testing).</li>
 *     <li>{@code newworld undo [player]}: give back their ender chest and power and return them to the old world.</li>
 *     <li>{@code newworld grime [player]}: the fall's dirt and blood on a player as if just landed, or off them again.</li>
 *     <li>{@code newworld land}: every fall still in the sky strikes where it is now.</li>
 *     <li>{@code newworld generation}: what {@code config/heroesevolved-new-world.toml} does: each level's terrain, the seed,
 *     and each mod and thing its generation leaves out (an unknown id is flagged).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NewWorldCommands {
    private NewWorldCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("newworld")
                        .then(Commands.literal("status").executes(c -> {
                            var server = c.getSource().getServer();
                            reply(c.getSource(), NewWorldAdmin.status(server));
                            for (String line : NewWorldAdmin.crossed(server)) reply(c.getSource(), "  " + line);
                            return 1;
                        }))
                        .then(player("cross", 0)).then(player("debris", 1)).then(player("visit", 2)).then(player("undo", 5))
                        .then(player("bearer", 6)).then(player("grime", 8))
                        .then(Commands.literal("nobearer").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 7))))
                        .then(Commands.literal("oldpowers")
                                .then(Commands.literal("allow").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 3))))
                                .then(Commands.literal("bar").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 4)))))
                        .then(Commands.literal("land").executes(c -> reply(c.getSource(), Landfall.endAll())))
                        .then(Commands.literal("generation").executes(c -> {
                            for (String line : NewWorldGen.status(c.getSource().getServer())) reply(c.getSource(), line);
                            return 1;
                        }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> player(String word, int variant) {
        return Commands.literal(word)
                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "newworld", variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "newworld", variant))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
