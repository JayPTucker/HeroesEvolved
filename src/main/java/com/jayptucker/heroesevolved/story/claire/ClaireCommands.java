package com.jayptucker.heroesevolved.story.claire;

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
 * Claire and the solar flare, for admins (the Commands tab finds them under {@code /heroesevolved}; the console's events
 * page has "Claire" and "Solar flare" rows that run the same lines):
 * <ul>
 *     <li>{@code claire status}: her stage, her breach, her fight, and Claire at home.</li>
 *     <li>{@code claire call [player]}: her call comes now, beside the player.</li>
 *     <li>{@code claire cage}: she is caged at once (no call), in every Wither fight from now.</li>
 *     <li>{@code claire free [player]}: she is freed and lands beside the player.</li>
 *     <li>{@code claire here [player]} / {@code claire home} / {@code claire reset}.</li>
 *     <li>{@code claire stolen}: the timeline changes now, as if the way back's theft had been seen (her books fade).</li>
 *     <li>{@code claire book [player]}: the first day of her log, to watch it fade.</li>
 *     <li>{@code flare status|start|close|last|hit|day|worst|clear}: the solar flare (close: its last day, as its heat
 *     reaches the ground; day and worst: a day and three days after it hit, the land as it is by then);
 *     {@code flare eruption [player]} plays its film again for one player.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireCommands {
    private ClaireCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("claire")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), ClaireStory.status(c.getSource().getServer()))))
                        .then(player("call", 0)).then(player("free", 2)).then(player("here", 3))
                        .then(Commands.literal("cage").executes(c -> reply(c.getSource(), ClaireStory.cageNow(c.getSource().getServer()))))
                        .then(Commands.literal("home").executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(), null, "claire"))))
                        .then(Commands.literal("reset").executes(c -> reply(c.getSource(), ClaireStory.reset(c.getSource().getServer()))))
                        .then(Commands.literal("stolen").executes(c -> reply(c.getSource(), ClaireStory.stealNow(c.getSource().getServer()))))
                        .then(player("book", 6)))
                .then(Commands.literal("flare")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), com.jayptucker.heroesevolved.flare.SolarFlare.status(c.getSource().getServer()))))
                        .then(flare("start", 0)).then(flare("last", 1)).then(flare("hit", 2)).then(flare("clear", 4))
                        .then(flare("close", 5)).then(flare("day", 6)).then(flare("worst", 7))
                        .then(Commands.literal("eruption")
                                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "flare", 3)))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "flare", 3)))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> player(String word, int variant) {
        return Commands.literal(word)
                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "claire", variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "claire", variant))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> flare(String word, int variant) {
        return Commands.literal(word).executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayer(), "flare", variant)));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
