package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

/**
 * Space-Time's dial and hanging cuts for operators (the Commands tab finds them under {@code /heroesevolved}):
 * {@code dial status [targets]} reports each one's seconds, cuts and Thirteenth Hour; {@code dial fill [targets]} lights every mark;
 * {@code dial set <seconds> [targets]} sets how many are lit; {@code dial clear [targets]} puts them all out;
 * {@code dial thirteenth [targets]} fills it and lights the thirteenth; {@code dial wake [targets]} ends an Hour, or what is owed for
 * one; {@code dial cuts [targets]} takes their hanging cuts out of the air, landing none.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DialCommands {
    private DialCommands() {}

    private interface Action { boolean apply(ServerPlayer player); }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("dial")
                        .then(Commands.literal("status")
                                .executes(c -> status(c.getSource(), self(c)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> status(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(acting("fill", "Lit every mark on the dial of", p -> { Dial.DIAL.fill(p); return true; }))
                        .then(Commands.literal("set").then(Commands.argument("seconds", IntegerArgumentType.integer(0, 12))
                                .executes(c -> act(c.getSource(), self(c), "Set the dial of", setTo(c)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> act(c.getSource(), EntityArgument.getPlayers(c, "targets"), "Set the dial of", setTo(c))))))
                        .then(acting("clear", "Put out every mark on the dial of", p -> set(p, 0)))
                        .then(acting("thirteenth", "Lit the thirteenth mark for", p -> { wake(p); Dial.DIAL.fill(p); Dial.DIAL.add(p); return true; }))
                        .then(acting("wake", "Ended the Thirteenth Hour of", DialCommands::wake))
                        .then(acting("cuts", "Took every cut out of the air for", p -> { boolean any = !HangingCuts.hanging(p).isEmpty(); HangingCuts.forget(p); return any; }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> acting(String name, String done, Action action) {
        return Commands.literal(name)
                .executes(c -> act(c.getSource(), self(c), done, action))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(c -> act(c.getSource(), EntityArgument.getPlayers(c, "targets"), done, action)));
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException { return List.of(c.getSource().getPlayerOrException()); }

    private static Action setTo(CommandContext<CommandSourceStack> c) {
        int seconds = IntegerArgumentType.getInteger(c, "seconds");
        return p -> set(p, seconds);
    }

    static boolean set(ServerPlayer p, int seconds) {
        Dial.DIAL.spend(p, Dial.DIAL.count(p));
        for (int i = Math.min(seconds, (int) Dial.DIAL.capacity(p)); i > 0; i--) Dial.DIAL.add(p);
        return true;
    }

    /** Ends the Hour, and lets go of whoever is standing still for one. */
    static boolean wake(ServerPlayer p) {
        boolean any = Dial.DIAL.surging(p) || Dial.DIAL.spent(p);
        if (Dial.DIAL.surging(p)) Dial.DIAL.endSurge(p);
        if (ThirteenthHour.owing(p)) SpaceTimeSkills.letGo(p.getServer(), p);
        if (any) Dial.DIAL.woken(p);
        return any;
    }

    private static int status(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int shown = 0;
        for (ServerPlayer p : targets) {
            if (!can(source, p)) continue;
            String state = Dial.DIAL.surging(p) ? "in the Thirteenth Hour" : ThirteenthHour.owing(p) ? "paying for the Thirteenth Hour" : Dial.DIAL.ready(p) ? "the thirteenth is lit" : "the thirteenth is dark";
            source.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": " + Dial.DIAL.count(p) + "/" + (int) Dial.DIAL.capacity(p) + " seconds, "
                    + HangingCuts.hanging(p).size() + " cuts hanging (" + state + ")."), false);
            shown++;
        }
        return shown;
    }

    private static boolean can(CommandSourceStack source, ServerPlayer p) {
        if (Dial.DIAL.authorized(p)) return true;
        source.sendFailure(Component.literal(p.getGameProfile().getName() + " doesn't have Space-Time."));
        return false;
    }

    private static int act(CommandSourceStack source, Collection<ServerPlayer> targets, String done, Action action) {
        int changed = 0;
        for (ServerPlayer p : targets) if (can(source, p) && action.apply(p)) {
            changed++;
            source.sendSuccess(() -> Component.literal(done + " " + p.getGameProfile().getName() + "."), true);
        }
        if (changed == 0) source.sendFailure(Component.literal("Nothing changed."));
        return changed;
    }
}
