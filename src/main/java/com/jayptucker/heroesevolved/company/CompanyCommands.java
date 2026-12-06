package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.village.Villages;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /heroesevolved company attention [player] [value]}, {@code company investigate|convoy|raid [player]},
 * {@code company calm}.
 */
public final class CompanyCommands {
    private CompanyCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> company() {
        return Commands.literal("company")
                .then(Commands.literal("attention")
                        .executes(c -> describe(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> describe(c, EntityArgument.getPlayer(c, "player")))
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0, CompanyAttention.MAX))
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            CompanyAttention.set(p, FloatArgumentType.getFloat(c, "value"));
                                            return describe(c, p);
                                        }))))
                .then(operation("investigate"))
                .then(operation("convoy"))
                .then(operation("raid"))
                .then(Commands.literal("taken")
                        .executes(c -> taken(c))
                        .then(Commands.literal("bring").executes(c -> bringTaken(c, c.getSource().getPlayerOrException())))
                        .then(Commands.literal("release").executes(c -> {
                            int n = Taken.clear(c.getSource().getLevel());
                            c.getSource().sendSuccess(() -> Component.literal("Released " + n + " person(s) the Company took."), true);
                            return n;
                        })))
                .then(Commands.literal("calm").executes(c -> {
                    int n = CompanyOps.callOffAll();
                    c.getSource().sendSuccess(() -> Component.literal(n + " Company operation(s) called off."), true);
                    return n;
                }));
    }

    /** Who the Company has taken, and who is with it now as one of its own. */
    private static int taken(CommandContext<CommandSourceStack> c) {
        var people = Taken.all(c.getSource().getLevel());
        String list = people.isEmpty() ? "nobody" : String.join(", ", people.stream()
                .map(p -> p.name() + " of " + (p.village() != null ? p.village() : "a village")).toList());
        c.getSource().sendSuccess(() -> Component.literal("The Company has taken " + list + "; " + Taken.assets().size()
                + " with it now as one of its own."), false);
        return people.size();
    }

    /** The first person the Company took comes for {@code p} now, as one of its own (no wait for a raid). */
    public static String bringTakenFor(ServerPlayer p) {
        var people = Taken.all(p.serverLevel());
        if (people.isEmpty()) return "The Company has taken nobody.";
        Taken.Person person = people.getFirst();
        Vec3 at = p.position().add(p.getLookAngle().multiply(6, 0, 6));
        var mob = Taken.bring(p.serverLevel(), null, person, at, p);
        return mob != null ? person.name() + " comes for " + p.getName().getString() + " as one of the Company's own."
                : "Couldn't bring " + person.name() + " here.";
    }

    private static int bringTaken(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        String line = bringTakenFor(p);
        c.getSource().sendSuccess(() -> Component.literal(line), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> operation(String name) {
        return Commands.literal(name)
                .executes(c -> start(c, name, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> start(c, name, EntityArgument.getPlayer(c, "player"))));
    }

    private static int describe(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        float a = CompanyAttention.of(p);
        CompanyOps.Op op = CompanyOps.current(p);
        String doing = op == null ? "nothing under way" : op.kind().name().toLowerCase() + " under way";
        c.getSource().sendSuccess(() -> Component.literal(p.getName().getString() + ": Company attention " + Math.round(a) + " ("
                + CompanyAttention.band(a).name().toLowerCase() + "), " + doing + "."), false);
        return Math.round(a);
    }

    /** Shared by the command and the operator menu. */
    public static CompanyOps.Op startFor(String name, ServerPlayer p) {
        var level = p.serverLevel();
        BlockPos at = p.blockPosition();
        CompanyOps.Op op = switch (name) {
            case "investigate" -> Investigation.start(level, p, at, Villages.bell(level, at), null);
            case "convoy" -> {
                BlockPos bell = CompanyOps.convoyVillage(p);
                yield bell == null ? null : Convoy.start(level, p, bell, null);
            }
            default -> {
                BlockPos home = CompanyOps.home(p);
                Raid r = Raid.start(level, p, home != null && home.distSqr(at) <= 64L * 64 ? home : at, null);
                if (r != null) r.now();
                yield r;
            }
        };
        return op;
    }

    private static int start(CommandContext<CommandSourceStack> c, String name, ServerPlayer p) throws CommandSyntaxException {
        CompanyOps.Op op = startFor(name, p);
        if (op == null) {
            c.getSource().sendFailure(Component.literal("The Company can't do that now (already busy with " + p.getName().getString()
                    + ", or no village near enough with someone to take)."));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("Company " + name + " started for " + p.getName().getString() + "."), true);
        return 1;
    }
}
