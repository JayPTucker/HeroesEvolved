package com.jayptucker.heroesevolved.journal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.stream.Stream;

/**
 * The Objectives' admin controls (the Commands tab finds them under {@code /heroesevolved}; the console's events page
 * has an "Objectives" row that calls the same methods):
 * <ul>
 *     <li>{@code objectives list [player]}: what each player has done.</li>
 *     <li>{@code objectives complete <player> <id|all>}: marks objectives done as if earned, rewards and all.</li>
 *     <li>{@code objectives track <player> <id|auto>}: what their tracker follows.</li>
 *     <li>{@code objectives reset <player>}: forgets every objective, done and paid.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ObjectiveCommands {
    private ObjectiveCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("objectives")
                        .then(Commands.literal("list")
                                .executes(c -> list(c.getSource(), c.getSource().getServer().getPlayerList().getPlayers().stream()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> list(c.getSource(), Stream.of(EntityArgument.getPlayer(c, "target"))))))
                        .then(Commands.literal("complete").then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("objective", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of("all"), ids()), b))
                                        .executes(c -> reply(c.getSource(), complete(EntityArgument.getPlayer(c, "target"),
                                                StringArgumentType.getString(c, "objective")))))))
                        .then(Commands.literal("track").then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("objective", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of("auto"), ids()), b))
                                        .executes(c -> reply(c.getSource(), track(EntityArgument.getPlayer(c, "target"),
                                                StringArgumentType.getString(c, "objective")))))))
                        .then(Commands.literal("reset").then(Commands.argument("target", EntityArgument.player())
                                .executes(c -> {
                                    ServerPlayer target = EntityArgument.getPlayer(c, "target");
                                    Objectives.reset(target);
                                    return reply(c.getSource(), "Forgot every objective: " + Objectives.describe(target));
                                })))));
    }

    private static Stream<String> ids() { return Objectives.ALL.stream().map(Objectives.Objective::id); }

    /** Marks one objective done, or every one ({@code all}). */
    public static String complete(ServerPlayer player, String id) {
        if (id.equals("all")) {
            var done = Objectives.progress(player).done();
            var open = Objectives.ALL.stream().map(Objectives.Objective::id).filter(o -> !done.contains(o)).toList();
            Objectives.complete(player, open);
            return open.size() + " objective(s) done. " + Objectives.describe(player);
        }
        if (Objectives.find(id) == null) return "No objective called " + id + ".";
        return (Objectives.complete(player, id) ? "Done: " : "Already done: ") + id + ". " + Objectives.describe(player);
    }

    private static String track(ServerPlayer player, String id) {
        return Objectives.track(player, id.equals("auto") ? Objectives.AUTO : id) ? "Tracker set. " + Objectives.describe(player) : "Can't track " + id + " (unknown or already done).";
    }

    private static int list(CommandSourceStack source, Stream<ServerPlayer> players) {
        var lines = players.map(Objectives::describe).toList();
        return reply(source, lines.isEmpty() ? "Nobody is online." : String.join("\n", lines));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
