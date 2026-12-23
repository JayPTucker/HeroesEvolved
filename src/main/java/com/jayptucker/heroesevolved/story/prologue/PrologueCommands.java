package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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

import java.util.Collection;

/**
 * {@code /lastday ready}: anyone in the Last Day's lobby says they are ready to go out (the chat button runs it).
 * {@code /lastday go}: once the ready ones have waited long enough, go out without whoever hasn't readied.
 * {@code /heroesevolved prologue replay|skip <players>}, {@code /heroesevolved prologue snatch <player>} (Sylar comes for them
 * now) and {@code /heroesevolved prologue jump <phase> [ticks]}: for
 * admins and previews.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PrologueCommands {
    private PrologueCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("lastday")
                .then(Commands.literal("ready").executes(context -> {
                    PrologueService.ready(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("go").executes(context -> {
                    PrologueService.goWithout(context.getSource().getPlayerOrException());
                    return 1;
                }))
                // Answering Guynorman at the market (the chat buttons run it).
                .then(Commands.literal("reply").then(Commands.argument("choice",
                        com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, LastDayFamily.REPLIES.length)).executes(context -> {
                    PrologueService.reply(context.getSource().getPlayerOrException(),
                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "choice"));
                    return 1;
                }))));
        event.getDispatcher().register(Commands.literal("heroesevolved")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("prologue")
                        .then(Commands.literal("replay").then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> replay(context.getSource(), EntityArgument.getPlayers(context, "targets")))))
                        .then(Commands.literal("skip").then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> skip(context.getSource(), EntityArgument.getPlayers(context, "targets")))))
                        .then(Commands.literal("snatch").then(Commands.argument("target", EntityArgument.player())
                                .executes(context -> snatch(context.getSource(), EntityArgument.getPlayer(context, "target")))))
                        .then(Commands.literal("jump").then(Commands.argument("phase", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        new String[] {"evening", "light", "wave", "fight", "crater", "breach", "finale", "pods"}, builder))
                                .executes(context -> jump(context.getSource(), StringArgumentType.getString(context, "phase"), 0))
                                .then(Commands.argument("ticks", IntegerArgumentType.integer(0))
                                        .executes(context -> jump(context.getSource(), StringArgumentType.getString(context, "phase"),
                                                IntegerArgumentType.getInteger(context, "ticks"))))))));
    }

    /** {@code player} lives the Last Day again (also the admin menu's "Go to here"). False if they are in it already. */
    public static boolean again(ServerPlayer player) {
        if (PrologueService.isMember(player) || PrologueService.isWaiting(player)) return false;
        com.jayptucker.heroesevolved.data.LifelongFlags.clear(player, PrologueService.SLEPT);
        player.setData(ModDataAttachments.BUNKER_AWOKEN, false);
        PrologueService.join(player);
        return true;
    }

    /** Lives the Last Day again from the apartment, then wakes in the bunker as a new player would. */
    private static int replay(CommandSourceStack source, Collection<ServerPlayer> players) {
        int done = 0;
        for (ServerPlayer player : players) {
            if (again(player)) done++;
        }
        int count = done;
        source.sendSuccess(() -> Component.literal("Replaying the Last Day for " + count + " player(s)."), true);
        return done;
    }

    private static int skip(CommandSourceStack source, Collection<ServerPlayer> players) {
        int done = 0;
        for (ServerPlayer player : players) {
            if (!PrologueService.isMember(player) && !PrologueService.isWaiting(player)) continue;
            PrologueService.skip(player);
            done++;
        }
        int count = done;
        source.sendSuccess(() -> Component.literal("Woke " + count + " player(s) in the bunker."), true);
        return done;
    }

    /** Sylar breaks off from the fight for {@code target} now (once a day, at a moment the fight can be held). */
    private static int snatch(CommandSourceStack source, net.minecraft.server.level.ServerPlayer target) {
        if (!PrologueService.snatch(target)) {
            source.sendFailure(Component.literal("Sylar can't come for them now: once a day, while the light is up and the fight can"
                    + " be held (the plaza passes, after Peter pulls free of the wall, or once the fight is over)."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Sylar comes for " + target.getGameProfile().getName() + "."), true);
        return 1;
    }

    private static int jump(CommandSourceStack source, String phase, int ticks) {
        if (!PrologueService.skipTo(source.getServer(), phase, ticks)) {
            source.sendFailure(Component.literal("No Last Day is playing, or no such phase."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("The Last Day: " + PrologueService.phase()), false);
        return 1;
    }
}
