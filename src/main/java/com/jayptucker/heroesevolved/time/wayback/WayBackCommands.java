package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The way back's admin controls (the Commands tab finds them under {@code /heroesevolved}; the console's events page has
 * a "The way back" row that runs the same {@link AdminEvents} lines):
 * <ul>
 *     <li>{@code wayback start [player]}: takes a player into the past as if they held Hiro's sword and pressed Freeze.</li>
 *     <li>{@code wayback vision [player]}: shows a player the Vibe owner's vision of the trip now.</li>
 *     <li>{@code wayback status}, {@code wayback cancel} (everyone home), {@code wayback reset [player]},
 *     {@code wayback finish} (marks it won, which opens the End).</li>
 *     <li>{@code wayback next}: moves the frozen moment on to its next beat (the earlier visit, the reach, the stab).</li>
 *     <li>{@code wayback slip}: the holder's grip slips once (after the stab); {@code wayback lose}: the hold gives out,
 *     time runs and everyone goes home.</li>
 *     <li>{@code wayback peter}: once Sylar is beaten and Peter lies in the road, the holder's touch brings him in and he
 *     talks (then everyone votes in the box).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WayBackCommands {
    private WayBackCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("wayback")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), WayBack.status(c.getSource().getServer()))))
                        .then(onPlayer("start", 0))
                        .then(onPlayer("vision", 1))
                        .then(onPlayer("reset", 2))
                        // Marks the way back won without playing it: the End opens (wayback reset closes it again).
                        .then(Commands.literal("finish").executes(c -> {
                            WayBackData.get(c.getSource().getServer()).win();
                            return reply(c.getSource(), "The way back is marked won (Sylar beaten): the End portal can open.");
                        }))
                        .then(Commands.literal("next").executes(c -> reply(c.getSource(), WayBack.next(c.getSource().getServer()))))
                        .then(Commands.literal("slip").executes(c -> reply(c.getSource(), WayBack.slip(c.getSource().getServer()))))
                        .then(Commands.literal("lose").executes(c -> reply(c.getSource(), WayBack.lose(c.getSource().getServer()))))
                        // The Peter scene, once Sylar is beaten (WayBackPeter): the holder's touch, wherever they stand.
                        .then(Commands.literal("peter").executes(c -> reply(c.getSource(), WayBack.touchPeter(c.getSource().getServer()))))
                        // Sylar's second fight, from the stab on (story/sylar/FrozenCityFight).
                        .then(Commands.literal("sylar")
                                .then(Commands.literal("phase").executes(c -> reply(c.getSource(), FrozenCityFight.nextPhase())))
                                .then(Commands.literal("stagger").executes(c -> reply(c.getSource(), FrozenCityFight.staggerNow())))
                                .then(Commands.literal("guard").executes(c -> reply(c.getSource(), FrozenCityFight.breakGuardNow())))
                                .then(Commands.literal("pin").executes(c -> reply(c.getSource(), FrozenCityFight.pinNow())))
                                .then(Commands.literal("knockdown").executes(c -> reply(c.getSource(), FrozenCityFight.knockDownAll())))
                                .then(Commands.literal("lift").executes(c -> reply(c.getSource(), FrozenCityFight.liftAll())))
                                .then(Commands.literal("pause").executes(c -> reply(c.getSource(), FrozenCityFight.pause(true))))
                                .then(Commands.literal("resume").executes(c -> reply(c.getSource(), FrozenCityFight.pause(false))))
                                .then(Commands.literal("cast").then(Commands.argument("move", StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(FrozenCityFight.moves(), b))
                                        .executes(c -> reply(c.getSource(), FrozenCityFight.castNow(StringArgumentType.getString(c, "move")))))))
                        .then(Commands.literal("cancel").executes(c -> reply(c.getSource(),
                                AdminEvents.cancel(c.getSource().getServer(), null, "wayback"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> onPlayer(String name, int variant) {
        return Commands.literal(name)
                .executes(c -> reply(c.getSource(), run(c.getSource(), c.getSource().getPlayerOrException(), variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), run(c.getSource(), EntityArgument.getPlayer(c, "target"), variant))));
    }

    private static String run(CommandSourceStack source, ServerPlayer target, int variant) {
        return AdminEvents.start(source.getServer(), target, "wayback", variant);
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
