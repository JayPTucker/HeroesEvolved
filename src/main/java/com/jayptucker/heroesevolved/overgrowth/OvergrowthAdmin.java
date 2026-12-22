package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;

/**
 * What is growing, for admins: the console's "Overgrowth: gardens" row and {@code /heroesevolved garden
 * status|ripen|bark|wild|open|clear}, which run the same lines.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OvergrowthAdmin {
    private OvergrowthAdmin() {}

    /** The row's buttons, in the order {@link #start} knows them by. */
    public static final String[] STARTS = {"Ripen selected's plants", "Fill selected's bark and buds", "Selected goes wild now", "Open selected's wood",
            "Clear selected's plants"};

    public static boolean any() { return Garden.any(); }

    public static String status(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Plant> mine = Garden.of(p);
            if (mine.isEmpty() && !BARK.authorized(p)) continue;
            out.add(p.getGameProfile().getName() + ": " + mine.size() + (mine.size() == 1 ? " plant" : " plants") + " (" + mine.stream().filter(Plant::ripe).count() + " ripe), "
                    + (int) BARK.of(p) + " of " + (int) BARK.capacity(p) + " rings" + (Wild.wooden(p) ? ", shut in the wood" : BARK.surging(p) ? ", gone wild" : ""));
        }
        return out.isEmpty() ? "Nobody online has Overgrowth." : String.join("; ", out) + ".";
    }

    /** The row's buttons: ripen, fill, wild, open and clear. */
    public static String start(ServerPlayer p, int variant) {
        String name = p.getGameProfile().getName();
        List<Plant> mine = Garden.of(p);
        if (variant != 4 && !BARK.authorized(p)) return name + " doesn't have Overgrowth.";
        return switch (variant) {
            case 0 -> { mine.forEach(OvergrowthAdmin::ripen); yield mine.size() + " of " + name + "'s plants are ripe."; }
            case 1 -> { BARK.fill(p); for (int i = 0; i < GrowthGeometry.BUDS; i++) BARK.bud(p); BARK.sync(p, true); yield name + " has every ring of bark and three buds."; }
            case 2 -> BARK.surge(p, true) ? name + " has gone wild." : name + " can't go wild now.";
            case 3 -> { boolean shut = Wild.wooden(p); Wild.stop(p); yield shut ? "The wood opens round " + name + "." : name + " isn't shut in the wood."; }
            default -> { mine.forEach(g -> g.wither(0)); yield name + "'s " + mine.size() + " plants wither."; }
        };
    }

    private static void ripen(Plant g) { while (!g.ripe() && g.feed()) { } g.tell(); }

    /** Everything everyone has growing withers, and every wood opens. */
    public static String cancel(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) { List<Plant> mine = Garden.of(p); n += mine.size(); mine.forEach(g -> g.wither(0)); Wild.stop(p); }
        return n + (n == 1 ? " plant withers." : " plants wither.");
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("garden")
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), status(c.getSource().getServer()))))
                        .then(player("ripen", 0)).then(player("bark", 1)).then(player("wild", 2)).then(player("open", 3)).then(player("clear", 4))
                        .then(Commands.literal("clearall").executes(c -> reply(c.getSource(), cancel(c.getSource().getServer()))))));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> player(String word, int variant) {
        return Commands.literal(word)
                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "garden", variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "garden", variant))));
    }
    private static int reply(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
