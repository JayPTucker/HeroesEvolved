package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/**
 * The cutscenes' admin controls, for the Commands tab and chat (the Events page's two "Cutscenes" rows do the same):
 * <ul>
 *     <li>{@code cutscene list}: who is being shown what, and which are switched off.</li>
 *     <li>{@code cutscene play <scene>|ending [player]}: plays it for a player; nothing in it counts ({@link Cutscenes}).</li>
 *     <li>{@code cutscene stop [player]}, {@code cutscene stopall}: stops it, and they are back where they stood.</li>
 *     <li>{@code cutscene again [player]}: the first volume's chapter titles are shown to them again when they next come to each ({@link ChapterTitles}).</li>
 *     <li>{@code cutscene on|off <scene>}, {@code cutscene defaults}: whether the story plays it, for the server ({@link CutsceneSettings}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CutsceneCommands {
    private CutsceneCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var play = Commands.literal("play").then(play("ending", Cutscenes.ENDING));
        for (Cutscene c : Cutscene.values()) play.then(play(c.id, List.of(c)));
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("cutscene")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), Cutscenes.status() + " " + CutsceneSettings.describe())))
                        .then(play)
                        .then(Commands.literal("stop")
                                .executes(c -> reply(c.getSource(), Cutscenes.stop(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), Cutscenes.stop(EntityArgument.getPlayer(c, "target"))))))
                        .then(Commands.literal("stopall").executes(c -> reply(c.getSource(), Cutscenes.stopAll())))
                        .then(Commands.literal("again")
                                .executes(c -> reply(c.getSource(), ChapterTitles.forget(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), ChapterTitles.forget(EntityArgument.getPlayer(c, "target"))))))
                        .then(turn("on", true))
                        .then(turn("off", false))
                        .then(Commands.literal("defaults").executes(c -> reply(c.getSource(), CutsceneSettings.defaults())))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> play(String name, List<Cutscene> scenes) {
        return Commands.literal(name)
                .executes(c -> reply(c.getSource(), Cutscenes.play(c.getSource().getPlayerOrException(), scenes)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), Cutscenes.play(EntityArgument.getPlayer(c, "target"), scenes))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> turn(String name, boolean on) {
        var node = Commands.literal(name);
        for (Cutscene scene : Cutscene.values()) node.then(Commands.literal(scene.id).executes(c -> reply(c.getSource(), CutsceneSettings.set(scene, on))));
        return node;
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
