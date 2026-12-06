package com.jayptucker.heroesevolved.sky;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /heroesevolved clouds shot|blast|ring|eye|clear|status}: tears each kind of hole over the operator (as the
 * admin console's "Holes in the clouds" does over the selected player), fills every hole, or says what was torn.
 */
public final class CloudHoleCommands {
    private CloudHoleCommands() {}

    /** The kinds of hole an operator can tear, in the admin console's order. */
    public static final String[] STARTS = {"Shot overhead", "Blast", "Shockwave ring", "Storm's eye"};

    public static LiteralArgumentBuilder<CommandSourceStack> clouds() {
        return Commands.literal("clouds")
                .then(Commands.literal("shot").executes(c -> tear(c, 0)))
                .then(Commands.literal("blast").executes(c -> tear(c, 1)))
                .then(Commands.literal("ring").executes(c -> tear(c, 2)))
                .then(Commands.literal("eye").executes(c -> tear(c, 3)))
                .then(Commands.literal("clear").executes(c -> {
                    int n = CloudHoles.clear(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Filled every hole in the clouds for " + n + " player(s)."), true);
                    return n;
                }))
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(CloudHoles.describe()), false);
                    return 1;
                }));
    }

    private static int tear(CommandContext<CommandSourceStack> c, int kind) {
        String done = tear(c.getSource().getLevel(), c.getSource().getPosition(), kind);
        if (!CloudHoles.hasSky(c.getSource().getLevel())) {
            c.getSource().sendFailure(Component.literal(done));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal(done), true);
        return 1;
    }

    /** Tears hole {@code kind} ({@link #STARTS}) over {@code at}; says what it did. */
    public static String tear(ServerLevel level, Vec3 at, int kind) {
        if (!CloudHoles.hasSky(level)) return "This world has no sky to tear.";
        switch (kind) {
            case 0 -> CloudHoles.shot(level, at, at.add(0, 16, 0), 10, 34);
            case 1 -> CloudHoles.blast(level, at, 24, false);
            case 2 -> CloudHoles.blast(level, at, 48, true);
            default -> CloudHoles.storm(level, -1 - level.random.nextInt(1 << 20), at, 20);
        }
        return "Tore a " + STARTS[kind].toLowerCase(java.util.Locale.ROOT) + " in the clouds over "
                + net.minecraft.core.BlockPos.containing(at).toShortString() + ". Look up: it widens, drifts with the wind and fills back in.";
    }
}
