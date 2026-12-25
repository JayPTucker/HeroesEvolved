package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.events.ElectroEvents;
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
 * Electrokinesis's rungs and line for operators (the Commands tab finds them under {@code /heroesevolved}):
 * {@code charge status [targets]} reports each electrokinetic's rungs, line and arc; {@code charge fill [targets]} brings every
 * rung home; {@code charge set <rungs> [targets]} sets how many are; {@code charge clear [targets]} takes them all;
 * {@code charge flash [targets]} fills the arc between the palms, ready for Arc Flash; {@code charge fuse [targets]} blows the
 * fuse, and {@code charge mend [targets]} mends it; {@code charge unlink [targets]} takes everyone off the line.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ElectroCommands {
    private ElectroCommands() {}

    private interface Action { boolean apply(ServerPlayer player); }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("charge")
                        .then(Commands.literal("status")
                                .executes(c -> status(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> status(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(acting("fill", "Brought every rung home for", p -> { Rungs.RUNGS.jumpStart(p); Rungs.RUNGS.fill(p); return true; }))
                        .then(Commands.literal("set").then(Commands.argument("rungs", IntegerArgumentType.integer(0, 7))
                                .executes(c -> act(c.getSource(), self(c), "Set the rungs of", setTo(c)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> act(c.getSource(), EntityArgument.getPlayers(c, "targets"), "Set the rungs of", setTo(c))))))
                        .then(acting("clear", "Took every rung from", p -> set(p, 0)))
                        .then(acting("flash", "Filled the arc between the palms of", p -> { Rungs.RUNGS.jumpStart(p); Rungs.RUNGS.glow(p, 1); Rungs.RUNGS.sync(p, true); return true; }))
                        .then(acting("fuse", "Blew the fuse of", p -> { Rungs.RUNGS.blow(p, 100); return true; }))
                        .then(acting("mend", "Mended the fuse of", Rungs.RUNGS::jumpStart))
                        .then(acting("unlink", "Took everyone off the line of", p -> { Circuit c = Circuit.of(p); if (c == null) return false; c.clear(true); return true; }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> acting(String name, String done, Action action) {
        return Commands.literal(name)
                .executes(c -> act(c.getSource(), self(c), done, action))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(c -> act(c.getSource(), EntityArgument.getPlayers(c, "targets"), done, action)));
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return List.of(c.getSource().getPlayerOrException());
    }

    private static Action setTo(CommandContext<CommandSourceStack> c) {
        int rungs = IntegerArgumentType.getInteger(c, "rungs");
        return p -> set(p, rungs);
    }

    static boolean set(ServerPlayer player, int rungs) {
        Rungs.RUNGS.pool(player).amount = Math.min(rungs, Rungs.RUNGS.capacity(player));
        Rungs.RUNGS.sync(player, true);
        return true;
    }

    private static int status(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int shown = 0;
        for (ServerPlayer p : targets) {
            if (!ElectroEvents.hasAwakenedElectrokinesis(p)) {
                source.sendFailure(Component.literal(p.getGameProfile().getName() + " is not an electrokinetic."));
                continue;
            }
            int home = Rungs.RUNGS.home(p), all = (int) Rungs.RUNGS.capacity(p), on = Circuit.posts(p).size();
            String state = Rungs.RUNGS.surging(p) ? "in Arc Flash" : Rungs.RUNGS.spent(p) ? "fuse blown" : Rungs.RUNGS.ready(p) ? "Arc Flash ready" : "arc " + Math.round(Rungs.RUNGS.pool(p).glow * 100) + "%";
            source.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": " + home + "/" + all + " rungs home, " + on + " on the line (" + state + ")."), false);
            shown++;
        }
        return shown;
    }

    private static int act(CommandSourceStack source, Collection<ServerPlayer> targets, String done, Action action) {
        int changed = 0;
        for (ServerPlayer p : targets) {
            if (!ElectroEvents.hasAwakenedElectrokinesis(p)) {
                source.sendFailure(Component.literal(p.getGameProfile().getName() + " is not an electrokinetic."));
                continue;
            }
            if (action.apply(p)) changed++;
        }
        int count = changed;
        if (count > 0) source.sendSuccess(() -> Component.literal(done + " " + count + " electrokinetic" + (count == 1 ? "." : "s.")), true);
        return changed;
    }
}
