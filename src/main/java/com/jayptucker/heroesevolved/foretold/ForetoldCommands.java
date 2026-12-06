package com.jayptucker.heroesevolved.foretold;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * {@code /heroesevolved foretell meteor|fugitive|trouble [days]} gives the player one of Isaac's canvases painted where
 * they stand; {@code foretell list}, {@code foretell now} (every waiting one due this hour) and {@code foretell clear}.
 */
public final class ForetoldCommands {
    private ForetoldCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> foretell() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("foretell");
        for (Foretold.Kind kind : Foretold.Kind.values()) {
            String name = kind.name().toLowerCase(Locale.ROOT);
            root.then(Commands.literal(name)
                    .executes(c -> say(c, paintFor(c.getSource().getPlayerOrException(), kind, 1)))
                    .then(Commands.argument("days", IntegerArgumentType.integer(0, 7))
                            .executes(c -> say(c, paintFor(c.getSource().getPlayerOrException(), kind, IntegerArgumentType.getInteger(c, "days"))))));
        }
        return root
                .then(Commands.literal("list").executes(c -> {
                    var level = c.getSource().getServer().overworld();
                    var all = Foretold.all(level);
                    if (all.isEmpty()) return say(c, "Isaac has painted nothing yet.");
                    for (Foretold.Prophecy p : all)
                        c.getSource().sendSuccess(() -> Component.literal(p.kind().name().toLowerCase(Locale.ROOT) + " at "
                                + p.at().toShortString() + ", day " + p.day() + " (" + p.from() + " to " + p.to() + "), "
                                + p.state().name().toLowerCase(Locale.ROOT)), false);
                    return all.size();
                }))
                .then(Commands.literal("now").executes(c -> say(c, dueNow(c.getSource().getServer()))))
                .then(Commands.literal("clear").executes(c -> say(c, "Forgot " + Foretold.clear(c.getSource().getServer().overworld())
                        + " painting(s) still waiting.")));
    }

    private static int say(CommandContext<CommandSourceStack> c, String line) {
        c.getSource().sendSuccess(() -> Component.literal(line), true);
        return 1;
    }

    /** A canvas of {@code kind}, {@code days} from now, in view of where {@code p} stands, put in their hands. */
    public static String paintFor(ServerPlayer p, Foretold.Kind kind, int days) {
        ServerLevel level = p.serverLevel();
        if (level != level.getServer().overworld()) return "Isaac only painted the Overworld.";
        ItemStack painting = Foretold.foretell(level, p.blockPosition(), level.random, kind, days);
        if (painting.isEmpty()) return "Nothing to paint here: no open, loaded ground 50 to 110 blocks off"
                + (kind == Foretold.Kind.METEOR ? "" : " (a fugitive or trouble needs a village within 256 blocks)")
                + ", or eight paintings are already waiting.";
        if (!p.getInventory().add(painting)) p.drop(painting, false);
        return "Gave " + p.getName().getString() + " a canvas of " + kind.name().toLowerCase(Locale.ROOT) + " "
                + (days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days") + ".";
    }

    /** Every waiting painting due this hour. */
    public static String dueNow(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int n = 0;
        for (Foretold.Prophecy p : Foretold.all(level))
            if (p.state() == Foretold.State.WAITING) { Foretold.hurry(level, p.id()); n++; }
        return n == 0 ? "No painting is waiting to come true." : n + " painting(s) due now; each happens once someone is within "
                + (int) Foretold.WITNESS + " blocks of its place.";
    }

    /** How many paintings are still waiting to come true. */
    public static int waiting(MinecraftServer server) {
        return (int) Foretold.all(server.overworld()).stream().filter(p -> p.state() == Foretold.State.WAITING).count();
    }

    /** For the admin status. */
    public static String status(MinecraftServer server) {
        var all = Foretold.all(server.overworld());
        long happened = all.stream().filter(p -> p.state() == Foretold.State.HAPPENED).count();
        long lapsed = all.stream().filter(p -> p.state() == Foretold.State.LAPSED).count();
        return waiting(server) + " painting(s) waiting, " + happened + " came true, " + lapsed + " went unseen.";
    }
}
