package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.admin.OfflineCommands;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The new world for admins (the Commands tab finds them under {@code /heroesevolved}; the console's events page has a
 * "New world" row running the same lines, {@link NewWorldAdmin}):
 * <ul>
 *     <li>{@code newworld status}: who has crossed, where they came down, who is falling.</li>
 *     <li>{@code newworld cross [player]}: send a player across now (their power torn out, the fall).</li>
 *     <li>{@code newworld debris [player]}: pieces of the End coming down round a player.</li>
 *     <li>{@code newworld visit [player]}: into the new world with nothing taken, to look round.</li>
 *     <li>{@code newworld oldpowers allow|bar}: whether those who crossed may be given old powers (testing).</li>
 *     <li>{@code newworld undo [player]}: give back their ender chest and power and return them to the old world.</li>
 *     <li>{@code newworld eclipse start|totality|stop|tomorrow|status}: that world's own Eclipse.</li>
 *     <li>{@code newworld power status}, {@code newworld power sleep|wake|forget [player]}, {@code newworld power sleep <player> <power>}:
 *     what sleeps in those who crossed ({@code newpower/Sleepers}).</li>
 *     <li>{@code newworld power set <player> <power>}, {@code mark|unmark|clear <player>}, {@code clearall}: who gets which,
 *     before they cross or until theirs has woken, for players who aren't here too ({@code newpower/Choices}).</li>
 *     <li>{@code newworld grime [player]}: the fall's dirt and blood on a player as if just landed, or off them again.</li>
 *     <li>{@code newworld knowsdoor [player]}: whether a Worldwalker knows what Hiro's hilt opens; {@code hilt [player]}: the one hilt,
 *     to them; {@code shutdoor [player]}: their door to Peter's shop, shut ({@code worldwalking/ShopDoor}).</li>
 *     <li>{@code newworld land}: every fall still in the sky strikes now, right below where it is.</li>
 *     <li>{@code newworld generation}: what {@code config/heroesevolved-new-world.toml} does: each level's terrain, the seed,
 *     and each mod and thing its generation leaves out (an unknown id is flagged).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NewWorldCommands {
    private NewWorldCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("newworld")
                        .then(Commands.literal("status").executes(c -> {
                            var server = c.getSource().getServer();
                            reply(c.getSource(), NewWorldAdmin.status(server));
                            for (String line : NewWorldAdmin.crossed(server)) reply(c.getSource(), "  " + line);
                            return 1;
                        }))
                        .then(player("cross", 0)).then(player("debris", 1)).then(player("visit", 2)).then(player("undo", 5))
                        .then(player("bearer", 6)).then(player("grime", 8)).then(player("knowsdoor", 9)).then(player("hilt", 10)).then(player("shutdoor", 11))
                        .then(Commands.literal("nobearer").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 7))))
                        .then(Commands.literal("oldpowers")
                                .then(Commands.literal("allow").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 3))))
                                .then(Commands.literal("bar").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, "newworld", 4)))))
                        .then(eclipse())
                        .then(Commands.literal("power")
                                .then(Commands.literal("status").executes(c -> {
                                    for (String line : Choices.overview(c.getSource().getServer())) reply(c.getSource(), line);
                                    return 1;
                                }))
                                .then(Commands.literal("set").then(anyone().then(Commands.argument("power", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(NewPowers.all().stream().map(ResourceLocation::getPath), b))
                                        .executes(c -> choose(c, Action.NEW_POWER_SET, StringArgumentType.getString(c, "power"), 0)))))
                                .then(Commands.literal("mark").then(anyone().executes(c -> choose(c, Action.NEW_POWER_MARK, "", 1))))
                                .then(Commands.literal("unmark").then(anyone().executes(c -> choose(c, Action.NEW_POWER_MARK, "", 2))))
                                .then(Commands.literal("clear").then(anyone().executes(c -> choose(c, Action.NEW_POWER_CLEAR, "", 0))))
                                .then(Commands.literal("clearall").executes(c -> choose(c, Action.NEW_POWER_CLEAR_ALL, "", 0)))
                                .then(power("sleep", p -> Sleepers.sleep(p, null), true))
                                .then(power("wake", Sleepers::wakeNow, false))
                                .then(power("forget", Sleepers::forget, false)))
                        .then(Commands.literal("land").executes(c -> reply(c.getSource(), Landfall.endAll())))
                        .then(Commands.literal("generation").executes(c -> {
                            for (String line : NewWorldGen.status(c.getSource().getServer())) reply(c.getSource(), line);
                            return 1;
                        }))));
    }

    /** A player by name or UUID, here or not. */
    private static RequiredArgumentBuilder<CommandSourceStack, String> anyone() {
        return Commands.argument("player", StringArgumentType.word()).suggests(OfflineCommands.PLAYERS);
    }

    /** Who gets which of the new powers: the same requests as the menu's, checked and written down in the same place. */
    private static int choose(CommandContext<CommandSourceStack> c, Action action, String argument, int value) {
        var source = c.getSource();
        UUID id = new UUID(0, 0);
        if (action != Action.NEW_POWER_CLEAR_ALL) {
            String who = StringArgumentType.getString(c, "player");
            id = OfflineCommands.resolve(source.getServer(), who);
            if (id == null) { source.sendFailure(Component.literal("No player called " + who + " is online or saved on this server.")); return 0; }
        }
        return reply(source, AdminService.request(source.getServer(), source.getPlayer(), source.getTextName(), new AdminActionPayload(action, id, argument, value)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> eclipse() {
        String row = com.jayptucker.heroesevolved.events.WorldEventSettings.NEW_ECLIPSE;
        var out = Commands.literal("eclipse").executes(c -> reply(c.getSource(), EclipseService.describe(c.getSource().getServer(), EclipseSky.NEW).getString()));
        out.then(Commands.literal("status").executes(c -> reply(c.getSource(), EclipseService.describe(c.getSource().getServer(), EclipseSky.NEW).getString())));
        out.then(Commands.literal("start").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 0))));
        out.then(Commands.literal("totality").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 1))));
        out.then(Commands.literal("ring").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 3)))
                .then(Commands.literal("next").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 4)))));
        out.then(Commands.literal("tomorrow").executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), null, row, 2))));
        out.then(Commands.literal("stop").executes(c -> reply(c.getSource(), AdminEvents.cancel(c.getSource().getServer(), null, row))));
        return out;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> power(String word, Function<ServerPlayer, String> act, boolean which) {
        var target = Commands.argument("target", EntityArgument.player()).executes(c -> reply(c.getSource(), act.apply(EntityArgument.getPlayer(c, "target"))));
        if (which) for (var power : NewPowers.DRAWN)
            target.then(Commands.literal(power.getPath()).executes(c -> reply(c.getSource(), Sleepers.sleep(EntityArgument.getPlayer(c, "target"), power))));
        return Commands.literal(word).executes(c -> reply(c.getSource(), act.apply(c.getSource().getPlayerOrException()))).then(target);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> player(String word, int variant) {
        return Commands.literal(word)
                .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayerOrException(), "newworld", variant)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> reply(c.getSource(), AdminEvents.start(c.getSource().getServer(), EntityArgument.getPlayer(c, "target"), "newworld", variant))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
