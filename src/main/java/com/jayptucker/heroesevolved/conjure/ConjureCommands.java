package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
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
 * Admin controls for coats and conjured armour (the Commands tab finds them under {@code /heroesevolved}):
 * {@code conjure status [targets]} reports each player's coat and every piece of their armour;
 * {@code conjure coat [targets]} and {@code conjure armor [targets]} start them for free with the player's own element
 * (the upkeep still runs); {@code conjure clear [targets]} ends both.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ConjureCommands {
    private ConjureCommands() {}

    private static final String[] PIECES = {"feet", "legs", "chest", "head"};

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("conjure")
                        .then(each("status", ConjureCommands::status))
                        .then(each("coat", ConjureCommands::coat))
                        .then(each("armor", ConjureCommands::armor))
                        .then(each("clear", ConjureCommands::clear))));
    }

    private interface Run { int run(CommandSourceStack source, Collection<ServerPlayer> targets); }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> each(String name, Run run) {
        return Commands.literal(name)
                .executes(c -> run.run(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(c -> run.run(c.getSource(), EntityArgument.getPlayers(c, "targets"))));
    }

    private static String name(ServerPlayer p) { return p.getGameProfile().getName(); }

    /** One line a player: the coat (element, tool) and each armour piece (worn, what it can still take, or regrowing). */
    public static String describe(ServerPlayer p) {
        StringBuilder line = new StringBuilder(name(p)).append(": ");
        Imbue.Coat coat = Imbue.coat(p);
        line.append(coat == null ? "no coat" : coat.element.name().toLowerCase(java.util.Locale.ROOT) + " coat on "
                + p.getMainHandItem().getHoverName().getString());
        ConjuredArmor.Suit suit = ConjuredArmor.suit(p);
        if (suit == null) return line.append(", no armour").toString();
        line.append(", ").append(suit.element.name().toLowerCase(java.util.Locale.ROOT)).append(" armour:");
        for (int i = 0; i < 4; i++) {
            line.append(' ').append(PIECES[i]).append(' ');
            if (suit.worn(i)) line.append(String.format(java.util.Locale.ROOT, "%.0f/%.0f", suit.left(i), ConjuredArmor.plate(suit.element, i).integrity()));
            else if (suit.has(i)) line.append("forming");
            else if (suit.regrow[i] >= 0) line.append("regrowing");
            else line.append("-");
        }
        return line.toString();
    }

    private static int status(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) source.sendSuccess(() -> Component.literal(describe(p)), false);
        return targets.size();
    }

    private static int coat(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int started = 0;
        for (ServerPlayer p : targets) {
            Element e = Element.of(ConjureRules.power(p));
            if (e == null || !e.gift()) { source.sendFailure(Component.literal(name(p) + "'s power has no coat.")); continue; }
            Imbue.end(p, true);
            if (Imbue.start(p, e)) started++;
            else source.sendFailure(Component.literal(name(p) + " isn't holding a tool or weapon that can be coated (or is underwater, for fire)."));
        }
        int done = started;
        source.sendSuccess(() -> Component.literal("Coated " + done + " tool" + (done == 1 ? "." : "s.")), true);
        return started;
    }

    private static int armor(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int started = 0;
        for (ServerPlayer p : targets) {
            Element e = Element.of(ConjureRules.power(p));
            if (e == null || !e.armors) { source.sendFailure(Component.literal(name(p) + "'s power has no armour.")); continue; }
            ConjuredArmor.end(p, true);
            if (ConjuredArmor.start(p, e)) started++;
            else source.sendFailure(Component.literal(name(p) + " is already wearing armour on every slot."));
        }
        int done = started;
        source.sendSuccess(() -> Component.literal("Armoured " + done + " player" + (done == 1 ? "." : "s.")), true);
        return started;
    }

    private static int clear(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int ended = 0;
        for (ServerPlayer p : targets) {
            if (Imbue.end(p, false)) ended++;
            if (ConjuredArmor.end(p, false)) ended++;
        }
        int done = ended;
        source.sendSuccess(() -> Component.literal("Ended " + done + " coat" + (done == 1 ? "" : "s") + " and suits of armour."), true);
        return ended;
    }
}
