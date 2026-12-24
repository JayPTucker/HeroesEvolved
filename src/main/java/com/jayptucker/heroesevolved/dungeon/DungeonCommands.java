package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.landfalls.Landfalls;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

/** {@code /heroesevolved dungeon ...} and {@code /heroesevolved endborn spawn ...} (the table is in docs/relics-and-dungeons.md). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DungeonCommands {
    private DungeonCommands() {}
    private interface Does { String run(CommandContext<CommandSourceStack> c, Dungeon plan) throws CommandSyntaxException; }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("dungeon")
                        .then(Commands.literal("status").executes(c -> reply(c, DungeonAdmin.status(c.getSource().getServer()))))
                        .then(named("go", (c, d) -> DungeonAdmin.go(c.getSource().getPlayerOrException(), d)))
                        .then(named("build", (c, d) -> DungeonAdmin.build(c.getSource().getPlayerOrException(), d)))
                        .then(named("open", (c, d) -> DungeonAdmin.open(d)))
                        .then(named("reset", (c, d) -> DungeonAdmin.reset(d)))
                        .then(named("remove", (c, d) -> DungeonAdmin.remove(c.getSource().getServer(), d)))
                        .then(Commands.literal("landfalls").executes(c -> reply(c, Landfalls.status(c.getSource().getServer())))
                                .then(Commands.literal("go").executes(c -> reply(c, DungeonAdmin.chart(c.getSource().getPlayerOrException()))))
                                .then(Commands.literal("book").executes(c -> reply(c, Landfalls.give(c.getSource().getPlayerOrException())))))
                        .then(Commands.literal("sendout").executes(c -> reply(c, DungeonAdmin.sendOut(c.getSource().getServer())))))
                .then(Commands.literal("endborn").then(Commands.literal("spawn")
                        .then(kind(EndbornEntity.Kind.STRIDER)).then(kind(EndbornEntity.Kind.HAULER)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> named(String word, Does does) {
        return Commands.literal(word).then(Commands.argument("name", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(Dungeons.ALL.stream().map(Dungeon::name), b))
                .executes(c -> {
                    Dungeon plan = Dungeons.byName(StringArgumentType.getString(c, "name"));
                    if (plan == null) { c.getSource().sendFailure(Component.literal("No dungeon has that name.")); return 0; }
                    return reply(c, does.run(c, plan));
                }));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> kind(EndbornEntity.Kind kind) {
        return Commands.literal(kind.name().toLowerCase(Locale.ROOT))
                .executes(c -> reply(c, DungeonAdmin.spawn(c.getSource().getPlayerOrException(), kind, null, null)))
                .then(Commands.argument("power", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(GiftedMobs.powers(), b))
                        .executes(c -> gifted(c, kind, Rarity.RARE))
                        .then(Commands.argument("rarity", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Rarity.values()).map(r -> r.name().toLowerCase(Locale.ROOT)), b))
                                .executes(c -> {
                                    String word = StringArgumentType.getString(c, "rarity");
                                    for (Rarity r : Rarity.values()) if (r.name().equalsIgnoreCase(word)) return gifted(c, kind, r);
                                    c.getSource().sendFailure(Component.literal("No rarity has that name."));
                                    return 0;
                                })));
    }
    private static int gifted(CommandContext<CommandSourceStack> c, EndbornEntity.Kind kind, Rarity rarity) throws CommandSyntaxException {
        ResourceLocation power = ResourceLocationArgument.getId(c, "power");
        if (power.getNamespace().equals("minecraft")) power = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, power.getPath());
        if (!GiftedMobs.powers().contains(power)) { c.getSource().sendFailure(Component.literal("An Endborn can't carry that power (only the old twenty).")); return 0; }
        return reply(c, DungeonAdmin.spawn(c.getSource().getPlayerOrException(), kind, power, rarity));
    }
    private static int reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
