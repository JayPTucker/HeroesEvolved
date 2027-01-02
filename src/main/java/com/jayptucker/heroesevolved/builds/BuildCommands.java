package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Marking the builds that come along into the new world, for admins (docs/falling-builds.md; the console's Builds row):
 * <ul>
 *     <li>{@code builds mark}: an empty hand marks corners, until run again; {@code pos1}, {@code pos2}: the block looked at,
 *     or underfoot.</li>
 *     <li>{@code builds save <name> [player | everyone]}: that box is theirs, copied now (offline players too).</li>
 *     <li>{@code builds share | unshare <name> <player>}: who else it is for.</li>
 *     <li>{@code builds list}, {@code show <name>}, {@code tp <name>}, {@code refresh [name]}, {@code remove <name>}.</li>
 *     <li>{@code builds space [player]}: see them all adrift; {@code drop <name> [player]}: bring one down nearby as a test;
 *     {@code again <name>}: one that has come down may come again.</li>
 *     <li>{@code builds import}: the old worlds there are to read ({@link BuildImport}); {@code import <world>}: what is in one; then
 *     {@code all}, {@code bring <name> [player]}, or {@code box <dimension> <from> <to> <name> [player]} for what nobody marked.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildCommands {
    private BuildCommands() {}

    @FunctionalInterface private interface Does { String run(CommandContext<CommandSourceStack> c, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException; }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("builds")
                        .then(Commands.literal("list").executes(c -> { for (String line : BuildAdmin.list(c.getSource().getServer())) reply(c, line); return 1; }))
                        .then(Commands.literal("mark").executes(c -> reply(c, BuildMarking.toggle(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("pos1").executes(c -> reply(c, BuildMarking.corner(c.getSource().getPlayerOrException(), aimed(c.getSource().getPlayerOrException()), false))))
                        .then(Commands.literal("pos2").executes(c -> reply(c, BuildMarking.corner(c.getSource().getPlayerOrException(), aimed(c.getSource().getPlayerOrException()), true))))
                        .then(Commands.literal("save").then(Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(names(c), b))
                                .executes(c -> reply(c, BuildAdmin.save(c.getSource().getPlayerOrException(), name(c), null, false)))
                                .then(Commands.literal("everyone").executes(c -> reply(c, BuildAdmin.save(c.getSource().getPlayerOrException(), name(c), null, true))))
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(c -> reply(c, BuildAdmin.save(c.getSource().getPlayerOrException(), name(c), GameProfileArgument.getGameProfiles(c, "player"), false))))))
                        .then(Commands.literal("share").then(named((c, name) -> null).then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .executes(c -> reply(c, BuildAdmin.share(c.getSource().getServer(), name(c), GameProfileArgument.getGameProfiles(c, "player"), true))))))
                        .then(Commands.literal("unshare").then(named((c, name) -> null).then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .executes(c -> reply(c, BuildAdmin.share(c.getSource().getServer(), name(c), GameProfileArgument.getGameProfiles(c, "player"), false))))))
                        .then(Commands.literal("show").then(named((c, name) -> BuildAdmin.show(c.getSource().getPlayerOrException(), name))))
                        .then(Commands.literal("tp").then(named((c, name) -> BuildAdmin.visit(c.getSource().getPlayerOrException(), name))))
                        .then(Commands.literal("refresh").executes(c -> reply(c, BuildAdmin.refresh(c.getSource().getServer(), null)))
                                .then(named((c, name) -> BuildAdmin.refresh(c.getSource().getServer(), name))))
                        .then(Commands.literal("remove").then(named((c, name) -> BuildAdmin.remove(c.getSource().getServer(), name))))
                        .then(Commands.literal("again").then(named((c, name) -> BuildAdmin.again(c.getSource().getServer(), name))))
                        .then(Commands.literal("import").executes(c -> reply(c, BuildImport.status(c.getSource().getServer())))
                                .then(Commands.argument("world", StringArgumentType.string()).suggests((c, b) -> SharedSuggestionProvider.suggest(BuildImport.names(c.getSource().getServer()).stream().map(StringArgumentType::escapeIfRequired), b))
                                        .executes(c -> reply(c, BuildImport.look(c.getSource().getServer(), world(c), later(c))))
                                        .then(Commands.literal("all").executes(c -> reply(c, world(c).equals(BuildImport.looked()) ? BuildImport.all(c.getSource().getServer(), later(c)) : "Look in it first: run this without \"all\".")))
                                        .then(Commands.literal("bring").then(Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(BuildImport.found().stream().map(BuildImport.Found::name), b))
                                                .executes(c -> reply(c, BuildImport.bring(c.getSource().getServer(), world(c), name(c), null, later(c))))
                                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                                        .executes(c -> reply(c, BuildImport.bring(c.getSource().getServer(), world(c), name(c), GameProfileArgument.getGameProfiles(c, "player"), later(c)))))))
                                        .then(Commands.literal("box").then(Commands.argument("dimension", DimensionArgument.dimension()).then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                                .then(Commands.argument("name", StringArgumentType.word())
                                                        .executes(c -> box(c, null))
                                                        .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(c -> box(c, GameProfileArgument.getGameProfiles(c, "player")))))))))))
                        .then(Commands.literal("space").executes(c -> reply(c, BuildAdmin.space(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("target", EntityArgument.player()).executes(c -> reply(c, BuildAdmin.space(EntityArgument.getPlayer(c, "target"))))))
                        .then(Commands.literal("drop").then(named((c, name) -> BuildAdmin.drop(c.getSource().getPlayerOrException(), name))
                                .then(Commands.argument("target", EntityArgument.player()).executes(c -> reply(c, BuildAdmin.drop(EntityArgument.getPlayer(c, "target"), name(c)))))))));
    }

    /** A saved build's name, doing {@code does} with it on its own ({@code null} back: it needs more after it). */
    private static RequiredArgumentBuilder<CommandSourceStack, String> named(Does does) {
        return Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(names(c), b))
                .executes(c -> { String said = does.run(c, name(c)); return reply(c, said == null ? "Name a player as well." : said); });
    }

    private static String world(CommandContext<CommandSourceStack> c) { return StringArgumentType.getString(c, "world"); }

    private static int box(CommandContext<CommandSourceStack> c, @org.jetbrains.annotations.Nullable java.util.Collection<com.mojang.authlib.GameProfile> owners) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return reply(c, BuildImport.box(c.getSource().getServer(), world(c), DimensionArgument.getDimension(c, "dimension").dimension(), BlockPosArgument.getBlockPos(c, "from"), BlockPosArgument.getBlockPos(c, "to"), name(c), owners, later(c)));
    }

    /** What is said once it is done, to whoever asked. */
    private static java.util.function.Consumer<String> later(CommandContext<CommandSourceStack> c) { return said -> c.getSource().sendSuccess(() -> Component.literal(said), false); }

    private static String name(CommandContext<CommandSourceStack> c) { return StringArgumentType.getString(c, "name"); }

    private static java.util.stream.Stream<String> names(CommandContext<CommandSourceStack> c) { return Builds.get(c.getSource().getServer()).all().stream().map(b -> b.name); }

    /** The block {@code p} looks at, up to 64 blocks off; or the one they stand on. */
    private static BlockPos aimed(ServerPlayer p) {
        BlockHitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(64)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? p.blockPosition().below() : hit.getBlockPos();
    }

    private static int reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
