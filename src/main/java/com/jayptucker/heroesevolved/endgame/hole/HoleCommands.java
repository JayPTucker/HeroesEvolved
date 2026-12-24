package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Map;
import java.util.UUID;

/**
 * Sylar's black hole and the End's beats, for admins (2.0 part one; the Commands tab finds them under
 * {@code /heroesevolved}; the console's events page has a "Black hole" row and the End's row runs the same lines):
 * <ul>
 *     <li>{@code hole status}: the hole, who is held (since when, how), and whether time is cracked.</li>
 *     <li>{@code hole release <name>}: let one held player go, online or not (offline: at their next login);
 *     {@code hole releaseall}: everyone.</li>
 *     <li>{@code hole take [player]}: send a player in now (the film, then the fall into the new world), to test it.</li>
 *     <li>{@code hole open} / {@code hole reset}: a hole over the island now / everyone let go and no hole.</li>
 *     <li>{@code hole mend} / {@code hole crack}: time whole again / cracked now (the sword shatters).</li>
 *     <li>{@code hole eat}: the open hole begins eating the End now, as Sylar's death makes it (what it eats never comes
 *     back; {@code hole reset} stops it).</li>
 *     <li>{@code end beat change|sylar|finish|strike|hole}: move a running End fight on to that beat (the fall itself is
 *     the End row's Finish Dragon, {@code end beat fall}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HoleCommands {
    private HoleCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("hole")
                        .then(Commands.literal("status").executes(c -> {
                            var server = c.getSource().getServer();
                            reply(c.getSource(), BlackHole.status(server) + " " + com.jayptucker.heroesevolved.time.TimeCrack.status(server));
                            for (String line : BlackHole.held(server)) reply(c.getSource(), "  " + line);
                            return 1;
                        }))
                        .then(Commands.literal("release").then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(HoleData.get(c.getSource().getServer()).held().values().stream().map(HoleData.Held::name), b))
                                .executes(c -> {
                                    var server = c.getSource().getServer();
                                    String name = StringArgumentType.getString(c, "name");
                                    for (Map.Entry<UUID, HoleData.Held> e : HoleData.get(server).held().entrySet())
                                        if (e.getValue().name().equalsIgnoreCase(name)) {
                                            boolean online = server.getPlayerList().getPlayer(e.getKey()) != null;
                                            BlackHole.release(server, e.getKey());
                                            return reply(c.getSource(), e.getValue().name() + (online ? " is let go." : " will be let go at their next login."));
                                        }
                                    return reply(c.getSource(), "Nobody called " + name + " is held.");
                                })))
                        .then(hole("releaseall", 1)).then(hole("open", 3)).then(hole("reset", 4)).then(hole("mend", 5)).then(hole("crack", 6)).then(hole("eat", 7)).then(hole("island", 8))
                        .then(Commands.literal("take")
                                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "hole", 2)))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "hole", 2))))))
                .then(Commands.literal("end").then(Commands.literal("beat")
                        .then(beat("fall", 4)).then(beat("change", 6)).then(beat("sylar", 7)).then(beat("finish", 8))
                        .then(beat("strike", 9)).then(beat("hole", 10)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> hole(String word, int variant) {
        return Commands.literal(word).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "hole", variant)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> beat(String word, int variant) {
        return Commands.literal(word).executes(c -> reply(c.getSource(),
                com.jayptucker.heroesevolved.endgame.EndBattle.operatorStart(c.getSource().getPlayerOrException(), variant)));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
