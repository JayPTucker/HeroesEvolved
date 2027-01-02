package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.combo.TrueBlueGeometry;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.stream.Collectors;

/**
 * True Blue's admin controls (the Commands tab finds them under {@code /heroesevolved}, and the console's "True Blue" row calls the same
 * methods):
 * <ul>
 *     <li>{@code combo list}: whoever is firing it, every hand held out, and each online player's wait.</li>
 *     <li>{@code combo start <player> [partner]}: an Aurora and a Sunborn take hands where they stand, and it goes where the Aurora looks;
 *     with the nearest player who fits, or the one named, who need have neither power. No stamina, no wait.</li>
 *     <li>{@code combo stop [player]}: lets theirs go (or everybody's, and takes every hand back).</li>
 *     <li>{@code combo reset [player]}: forgets the player's wait.</li>
 *     <li>{@code combo toggle [player]}: switches it off or on for them, as Shift + the Combo key does.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ComboCommands {
    private ComboCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("combo")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), status(c.getSource().getServer(), null), true)))
                        .then(Commands.literal("start")
                                .executes(c -> reply(c.getSource(), start(c.getSource().getPlayerOrException(), null), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), start(EntityArgument.getPlayer(c, "target"), null), false))
                                        .then(Commands.argument("partner", EntityArgument.player())
                                                .executes(c -> reply(c.getSource(), start(EntityArgument.getPlayer(c, "target"),
                                                        EntityArgument.getPlayer(c, "partner")), false)))))
                        .then(Commands.literal("stop")
                                .executes(c -> reply(c.getSource(), stopAll(), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), stop(EntityArgument.getPlayer(c, "target")), false))))
                        .then(Commands.literal("reset")
                                .executes(c -> reply(c.getSource(), reset(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), reset(EntityArgument.getPlayer(c, "target")), false))))
                        .then(Commands.literal("toggle")
                                .executes(c -> reply(c.getSource(), toggle(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), toggle(EntityArgument.getPlayer(c, "target")), false))))));
    }

    private static int reply(CommandSourceStack source, String text, boolean quiet) {
        source.sendSuccess(() -> Component.literal(text), !quiet);
        return 1;
    }

    private static String name(ServerPlayer p) { return p.getGameProfile().getName(); }
    private static String trueBlue() { return Component.translatable("combo.heroesevolved." + TrueBlue.ID).getString(); }

    /** One line for the console: who is firing and whose hand is out (everyone), and one player's own state. */
    public static String status(MinecraftServer server, ServerPlayer target) {
        var live = TrueBlue.live();
        String playing = live.isEmpty() ? "Nobody is firing it." : live.stream()
                .map(r -> name(r.aurora) + " + " + name(r.sunborn) + ": " + r.age() + "/" + (TrueBlueGeometry.SPENT + TrueBlueGeometry.PARTS)
                        + (r.fires() ? ", firing " + (int) r.reach() + " blocks" : ""))
                .collect(Collectors.joining("; ", "Now: ", "."));
        String waiting = server.getPlayerList().getPlayers().stream().filter(TrueBlue::offering).map(ComboCommands::name).collect(Collectors.joining(", "));
        String out = playing + (waiting.isEmpty() ? "" : " A hand out: " + waiting + ".");
        if (target == null) return out;
        long left = PowerCombos.readyAt(target) - target.serverLevel().getGameTime();
        return out + " " + name(target) + ": " + (PowerCombos.enabled(target) ? "on" : "off")
                + (left > 0 ? ", waits " + (left + 19) / 20 + " s" : ", ready")
                + (TrueBlue.theirs(target) ? ", theirs from Power Level " + TrueBlue.LEVEL + "." : ", not their power's.");
    }

    /** {@code p} fires it now, with {@code partner} or the nearest player who fits. Whoever is the Aurora of the two aims it; with neither, the first named. */
    public static String start(ServerPlayer p, ServerPlayer partner) {
        double far = TrueBlueGeometry.NEAR * 2;
        if (partner == null) partner = p.serverLevel().players().stream().filter(o -> o != p && o.distanceTo(p) <= far && TrueBlue.match(p, o) != null)
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(p))).orElse(null);
        if (partner == null) return "No partner near " + name(p) + " whose power fits theirs; name one.";
        if (partner == p) return trueBlue() + " needs two players.";
        if (p.serverLevel() != partner.serverLevel() || p.distanceTo(partner) > far)
            return trueBlue() + " needs the two within " + (int) far + " blocks of each other.";
        boolean turned = PowerCombos.wields(p, NewPowers.SUNBORN) || PowerCombos.wields(partner, NewPowers.AURORA);
        TrueBlue.Run run = TrueBlue.start(turned ? new TrueBlue.Pair(partner, p) : new TrueBlue.Pair(p, partner));
        return "Playing " + trueBlue() + " for " + name(run.aurora) + " and " + name(run.sunborn) + "; it goes where " + name(run.aurora) + " looks.";
    }

    public static String stop(ServerPlayer p) {
        return TrueBlue.stop(p) ? "Broke " + trueBlue() + " for " + name(p) + "." : name(p) + " isn't firing it.";
    }

    /** Lets every one go and takes every hand back. */
    public static String stopAll() {
        int runs = 0;
        for (TrueBlue.Run run : TrueBlue.live()) if (TrueBlue.stop(run.aurora)) runs++;
        return "Broke " + runs + " and took " + TrueBlue.withdrawAll() + " hand(s) back.";
    }

    public static String reset(ServerPlayer p) {
        PowerCombos.resetCooldown(p);
        return name(p) + "'s wait is cleared.";
    }

    public static String toggle(ServerPlayer p) {
        PowerCombos.toggle(p);
        return trueBlue() + " is " + (PowerCombos.enabled(p) ? "on" : "off") + " for " + name(p) + ".";
    }
}
