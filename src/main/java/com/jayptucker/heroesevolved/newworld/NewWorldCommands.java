package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.function.Function;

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
 *     <li>{@code newworld eclipse start|totality|stop|tomorrow|status}: that world's own Eclipse.</li>
 *     <li>{@code newworld power status}, {@code newworld power sleep|wake|forget [player]}, {@code newworld power sleep <player> <power>}:
 *     what sleeps in those who crossed ({@code newpower/Sleepers}).</li>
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
                        .then(player("bearer", 6))
                        .then(Commands.literal("nobearer").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 7))))
                        .then(Commands.literal("oldpowers")
                                .then(Commands.literal("allow").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 3))))
                                .then(Commands.literal("bar").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 4)))))
                        .then(eclipse())
                        .then(Commands.literal("power")
                                .then(Commands.literal("status").executes(c -> {
                                    List<String> lines = Sleepers.status(c.getSource().getServer());
                                    for (String line : lines.isEmpty() ? List.of("Nobody who crossed is online.") : lines) reply(c.getSource(), line);
                                    return 1;
                                }))
                                .then(power("sleep", p -> Sleepers.sleep(p, null), true))
                                .then(power("wake", Sleepers::wakeNow, false))
                                .then(power("forget", Sleepers::forget, false)))
                        .then(Commands.literal("land").executes(c -> reply(c.getSource(), Landfall.endAll())))
                        .then(Commands.literal("generation").executes(c -> {
                            for (String line : NewWorldGen.status(c.getSource().getServer())) reply(c.getSource(), line);
                            return 1;
                        }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> eclipse() {
        String row = com.jayptucker.heroesevolved.events.WorldEventSettings.NEW_ECLIPSE;
        var out = Commands.literal("eclipse").executes(c -> reply(c.getSource(), EclipseService.describe(c.getSource().getServer(), EclipseSky.NEW).getString()));
        out.then(Commands.literal("status").executes(c -> reply(c.getSource(), EclipseService.describe(c.getSource().getServer(), EclipseSky.NEW).getString())));
        out.then(Commands.literal("start").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 0))));
        out.then(Commands.literal("totality").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 1))));
        out.then(Commands.literal("tomorrow").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 2))));
        out.then(Commands.literal("stop").executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(), null, row))));
        return out;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> power(String word, Function<ServerPlayer, String> act, boolean which) {
        var target = Commands.argument("target", EntityArgument.player()).executes(c -> reply(c.getSource(), act.apply(EntityArgument.getPlayer(c, "target"))));
        if (which) for (var power : NewPowers.DRAWN)
            target.then(Commands.literal(power.getPath()).executes(c -> reply(c.getSource(), Sleepers.sleep(EntityArgument.getPlayer(c, "target"), power))));
        return Commands.literal(word).executes(c -> reply(c.getSource(), act.apply(c.getSource().getPlayerOrException()))).then(target);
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
