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
 * Electrokinesis's Charge for operators (the Commands tab finds them under {@code /heroesevolved}):
 * {@code charge status [targets]} reports each electrokinetic's Charge; {@code charge fill [targets]} fills it to
 * Overcharged; {@code charge set <amount> [targets]} sets it; {@code charge clear [targets]} empties it; and
 * {@code charge refuse [targets]} shakes their meter as a move refused for lack of Charge would.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ElectroCommands {
    private ElectroCommands() {}

    private interface Action {
        boolean apply(ServerPlayer player);
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("charge")
                        .then(Commands.literal("status")
                                .executes(c -> status(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> status(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(acting("fill", "Filled the Charge of", p -> set(p, ElectroGeometry.MAX_CHARGE)))
                        .then(Commands.literal("set").then(Commands.argument("amount", IntegerArgumentType.integer(0, ElectroGeometry.MAX_CHARGE))
                                .executes(c -> act(c.getSource(), self(c), "Set the Charge of", setTo(c)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> act(c.getSource(), EntityArgument.getPlayers(c, "targets"), "Set the Charge of", setTo(c))))))
                        .then(acting("clear", "Emptied the Charge of", p -> set(p, 0)))
                        .then(acting("refuse", "Shook the Charge meter of", p -> { ElectroService.refuseCharge(p); return true; }))));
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
        int amount = IntegerArgumentType.getInteger(c, "amount");
        return p -> set(p, amount);
    }

    /** Sets the Charge through the service's own path, so the HUD, the field and the thresholds' messages all follow. */
    static boolean set(ServerPlayer player, int amount) {
        ElectroService.addCharge(player, amount - ElectroService.charge(player));
        return true;
    }

    private static int status(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int shown = 0;
        for (ServerPlayer p : targets) {
            if (!ElectroEvents.hasAwakenedElectrokinesis(p)) {
                source.sendFailure(Component.literal(p.getGameProfile().getName() + " is not an electrokinetic."));
                continue;
            }
            int charge = ElectroService.charge(p);
            String state = charge >= ElectroGeometry.MAX_CHARGE ? "Overcharged" : charge >= ElectroGeometry.CHARGED ? "Charged" : "building";
            source.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": " + charge + "/" + ElectroGeometry.MAX_CHARGE
                    + " Charge (" + state + ")."), false);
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
