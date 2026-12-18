package com.jayptucker.heroesevolved.story.sylar;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;

/**
 * Operator commands: move the prisoner's story on a step, give a ticket, open the Collection for someone now, end a
 * fight, start the story over, and see where it stands. {@code /heroesevolved sylar next|ticket|fight <player>},
 * {@code /heroesevolved sylar end|reset|status}, and the Ultimatum: {@code /heroesevolved sylar ultimatum <player>
 * [clockwork|hostage|lie]}, {@code ultimatum expire|calloff}, {@code ultimatum undo <player>}.
 */
public final class SylarCommands {
    private SylarCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> branch() {
        return Commands.literal("sylar").requires(source -> source.hasPermission(2))
                .then(Commands.literal("ticket").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    var player = EntityArgument.getPlayer(context, "player");
                    RepairTicketItem.give(player);
                    context.getSource().sendSuccess(() -> Component.literal("A Repair Ticket is in " + player.getName().getString() + "'s pocket."), true);
                    return 1;
                })))
                .then(Commands.literal("next").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    String said = SylarStory.next(EntityArgument.getPlayer(context, "player"));
                    context.getSource().sendSuccess(() -> Component.literal(said), true);
                    return 1;
                })))
                // The stalker: a sighting or the duel now, one player's record, forgetting it, calling off what runs.
                .then(Commands.literal("sighting").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    String said = SylarStalk.next(EntityArgument.getPlayer(context, "player"));
                    context.getSource().sendSuccess(() -> Component.literal(said), true);
                    return 1;
                }).then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((context, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(SylarStalk.Kind.values()).map(SylarStalk.Kind::key), builder))
                        .executes(context -> {
                            String key = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "kind");
                            SylarStalk.Kind kind = java.util.Arrays.stream(SylarStalk.Kind.values()).filter(k -> k.key().equals(key)).findFirst().orElse(null);
                            if (kind == null) { context.getSource().sendFailure(Component.literal("No such sighting: " + key)); return 0; }
                            String said = SylarStalk.show(EntityArgument.getPlayer(context, "player"), kind);
                            context.getSource().sendSuccess(() -> Component.literal(said), true);
                            return 1;
                        }))))
                // A friend's face now, asking, mining or chatting as chosen.
                .then(Commands.literal("friend").then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> friend(context, null))
                        .then(Commands.literal("ask").executes(context -> friend(context, "ask")))
                        .then(Commands.literal("mine").executes(context -> friend(context, "mine")))
                        .then(Commands.literal("chat").executes(context -> friend(context, "chat")))))
                // The Ultimatum: started for a player (its threat chosen or rolled), run out, undone, called off.
                .then(Commands.literal("ultimatum")
                        .then(Commands.argument("player", EntityArgument.player()).executes(context -> ultimatum(context, null))
                                .then(Commands.literal("clockwork").executes(context -> ultimatum(context, SylarUltimatum.Threat.BOMB)))
                                .then(Commands.literal("hostage").executes(context -> ultimatum(context, SylarUltimatum.Threat.HOSTAGE)))
                                .then(Commands.literal("lie").executes(context -> ultimatum(context, SylarUltimatum.Threat.LIE))))
                        .then(Commands.literal("expire").executes(context -> {
                            boolean was = SylarUltimatum.expire();
                            context.getSource().sendSuccess(() -> Component.literal(was ? "The clock runs out now." : "No Ultimatum is counting down."), true);
                            return was ? 1 : 0;
                        }))
                        .then(Commands.literal("undo").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            boolean was = SylarUltimatum.defuse(EntityArgument.getPlayer(context, "player"));
                            context.getSource().sendSuccess(() -> Component.literal(was ? "Undone." : "Nothing to undo (none counting down, or it was a lie)."), true);
                            return was ? 1 : 0;
                        })))
                        .then(Commands.literal("calloff").executes(context -> {
                            String was = SylarUltimatum.describe();
                            SylarUltimatum.cancel(context.getSource().getServer());
                            context.getSource().sendSuccess(() -> Component.literal("Called off the Ultimatum (" + was + ")."), true);
                            return 1;
                        })))
                .then(Commands.literal("duel").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    String said = SylarStalk.duel(EntityArgument.getPlayer(context, "player"));
                    context.getSource().sendSuccess(() -> Component.literal(said), true);
                    return 1;
                })))
                .then(Commands.literal("stalk")
                        .then(Commands.literal("status").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            String said = SylarStalk.status(EntityArgument.getPlayer(context, "player")) + " Now: " + SylarStalk.running() + ".";
                            context.getSource().sendSuccess(() -> Component.literal(said), false);
                            return 1;
                        })))
                        .then(Commands.literal("forget").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            var player = EntityArgument.getPlayer(context, "player");
                            SylarStalk.reset(player);
                            context.getSource().sendSuccess(() -> Component.literal("Forgot " + player.getName().getString() + "'s sightings."), true);
                            return 1;
                        })))
                        .then(Commands.literal("calloff").executes(context -> {
                            String was = SylarStalk.cancel(context.getSource().getServer());
                            context.getSource().sendSuccess(() -> Component.literal("Called off " + was + "."), true);
                            return 1;
                        })))
                // "Too fast": his one visit to drain a player back down to sylar.drainToLevel (SylarDrain).
                .then(Commands.literal("drain")
                        .then(Commands.literal("status").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            String said = SylarDrain.status(EntityArgument.getPlayer(context, "player")) + " Now: " + SylarDrain.describe() + ".";
                            context.getSource().sendSuccess(() -> Component.literal(said), false);
                            return 1;
                        })))
                        .then(Commands.literal("now").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            var player = EntityArgument.getPlayer(context, "player");
                            String refused = SylarDrain.begin(player, true);
                            if (!refused.isEmpty()) { context.getSource().sendFailure(Component.literal(refused)); return 0; }
                            context.getSource().sendSuccess(() -> Component.literal("He has come for " + player.getName().getString() + "."), true);
                            return 1;
                        })))
                        .then(Commands.literal("due").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            String said = SylarDrain.dueNow(EntityArgument.getPlayer(context, "player"));
                            context.getSource().sendSuccess(() -> Component.literal(said), true);
                            return 1;
                        })))
                        .then(Commands.literal("forget").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                            var player = EntityArgument.getPlayer(context, "player");
                            SylarDrain.forget(player);
                            context.getSource().sendSuccess(() -> Component.literal("Forgot " + player.getName().getString() + "'s drain; he may come again."), true);
                            return 1;
                        })))
                        .then(Commands.literal("calloff").executes(context -> {
                            String was = SylarDrain.cancel(context.getSource().getServer());
                            context.getSource().sendSuccess(() -> Component.literal(was == null ? "He isn't draining anyone." : "Called off " + was + "."), true);
                            return 1;
                        })))
                .then(Commands.literal("reset").executes(context -> {
                    var server = context.getSource().getServer();
                    SylarStory.reset();
                    SylarData.get(server).resetStory();
                    LevelFive.refresh(server);
                    context.getSource().sendSuccess(() -> Component.literal("The prisoner is asleep again, and his list is gone. (A hatch already placed stays.)"), true);
                    return 1;
                }))
                .then(Commands.literal("fight").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    var player = EntityArgument.getPlayer(context, "player");
                    Component refused = CollectionArena.operatorRefusal(player);
                    if (refused != null) { context.getSource().sendFailure(refused); return 0; }
                    boolean started = CollectionArena.open(player, true) != null;
                    context.getSource().sendSuccess(() -> Component.literal(started ? "Gray & Sons is open." : "The Collection couldn't be opened."), true);
                    return started ? 1 : 0;
                })))
                .then(Commands.literal("end").executes(context -> {
                    boolean was = CollectionArena.open();
                    CollectionArena.end(context.getSource().getServer(), CollectionArena.Outcome.ABANDONED);
                    context.getSource().sendSuccess(() -> Component.literal(was ? "Gray & Sons is closed." : "No fight is on."), true);
                    return was ? 1 : 0;
                }))
                .then(Commands.literal("status").executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(status(context.getSource().getServer())), false);
                    return 1;
                }));
    }

    private static int ultimatum(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, SylarUltimatum.Threat threat)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "player");
        SylarUltimatum.force(threat);
        String said = SylarStalk.show(player, SylarStalk.Kind.ULTIMATUM);
        if (!SylarUltimatum.running()) SylarUltimatum.force(null);
        context.getSource().sendSuccess(() -> Component.literal(said), true);
        return SylarUltimatum.running() ? 1 : 0;
    }

    private static int friend(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, String script)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "player");
        if (script != null) SylarSightings.friendWill(script);
        String said = SylarStalk.show(player, SylarStalk.Kind.FRIEND);
        if (!SylarSightings.running()) SylarSightings.friendWillNot();
        context.getSource().sendSuccess(() -> Component.literal(said), true);
        return SylarSightings.running() ? 1 : 0;
    }

    /** One line on the fight and the story's state. */
    public static String status(net.minecraft.server.MinecraftServer server) {
        SylarEntity boss = CollectionArena.sylar();
        SylarData data = SylarData.get(server);
        String fight = boss == null ? "No fight is on." : "Fighting in the Collection: phase " + boss.phase() + ", "
                + Math.round(boss.getHealth()) + "/" + Math.round(boss.getMaxHealth()) + " health, " + Integer.bitCount(boss.cases()) + " cases standing. "
                + boss.gear.describe(boss.fighters());
        return SylarStory.status(server) + " " + fight + " Beaten " + data.defeats() + " times. Claire's case "
                + (SylarData.holds(server, com.jayptucker.heroesevolved.ability.registry.ModAbilities.REGENERATION_ID) ? "full" : "dark")
                + ", Sprague's case " + (SylarData.holds(server, com.jayptucker.heroesevolved.ability.registry.ModAbilities.RADIATION_ID) ? "full." : "dark.");
    }
}
