package com.jayptucker.heroesevolved.team;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * {@code /heroteam}: the Team page's controls in chat, for every player. The invitation's [Accept] and [Decline] run
 * these. Operators also get {@code /heroesevolved teams} to list every team, close one or take a player off theirs.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TeamCommands {
    public static final String ROOT = "heroteam";

    private TeamCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(ROOT)
                .executes(c -> show(c.getSource().getPlayerOrException()))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> done(HeroTeams.invite(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player"))))))
                .then(Commands.literal("accept")
                        .executes(c -> done(HeroTeams.accept(c.getSource().getPlayerOrException(), null)))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(INVITERS)
                                .executes(c -> done(HeroTeams.accept(c.getSource().getPlayerOrException(), inviter(c))))))
                .then(Commands.literal("decline")
                        .executes(c -> done(HeroTeams.decline(c.getSource().getPlayerOrException(), null)))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(INVITERS)
                                .executes(c -> done(HeroTeams.decline(c.getSource().getPlayerOrException(), inviter(c))))))
                .then(Commands.literal("leave").executes(c -> done(HeroTeams.leave(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("remove").then(Commands.argument("player", StringArgumentType.word()).suggests(MEMBERS)
                        .executes(c -> done(HeroTeams.remove(c.getSource().getPlayerOrException(), member(c))))))
                .then(Commands.literal("leader").then(Commands.argument("player", StringArgumentType.word()).suggests(MEMBERS)
                        .executes(c -> done(HeroTeams.lead(c.getSource().getPlayerOrException(), member(c))))))
                .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(c -> done(HeroTeams.rename(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "name"))))))
                .then(Commands.literal("color").then(Commands.argument("color", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(HeroTeams.COLORS.stream().map(f -> f.getName()), b))
                        .executes(c -> done(HeroTeams.recolor(c.getSource().getPlayerOrException(), color(StringArgumentType.getString(c, "color")))))))
                .then(Commands.literal("pvp")
                        .then(Commands.literal("on").executes(c -> done(HeroTeams.friendlyFire(c.getSource().getPlayerOrException(), true))))
                        .then(Commands.literal("off").executes(c -> done(HeroTeams.friendlyFire(c.getSource().getPlayerOrException(), false))))));

        event.getDispatcher().register(Commands.literal(HeroesEvolved.MOD_ID).requires(source -> source.hasPermission(2))
                .then(Commands.literal("teams")
                        .then(Commands.literal("list").executes(c -> list(c.getSource())))
                        .then(Commands.literal("disband").then(Commands.argument("team", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(HeroTeams.data(c.getSource().getServer()).all().stream().map(TeamData.Team::id), b))
                                .executes(c -> {
                                    String id = StringArgumentType.getString(c, "team");
                                    if (!HeroTeams.disband(c.getSource().getServer(), id)) {
                                        c.getSource().sendFailure(Component.literal("No team " + id + "."));
                                        return 0;
                                    }
                                    c.getSource().sendSuccess(() -> Component.literal("Team " + id + " closed."), true);
                                    return 1;
                                })))
                        .then(Commands.literal("kick").then(Commands.argument("player", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(everyMember(c.getSource().getServer()), b))
                                .executes(c -> {
                                    String name = StringArgumentType.getString(c, "player");
                                    UUID id = byName(c.getSource().getServer(), name);
                                    if (id == null || !HeroTeams.kick(c.getSource().getServer(), id)) {
                                        c.getSource().sendFailure(Component.literal(name + " is not on a team."));
                                        return 0;
                                    }
                                    c.getSource().sendSuccess(() -> Component.literal(name + " taken off their team."), true);
                                    return 1;
                                })))));
    }

    // ------------------------------------------------------------------

    private static final SuggestionProvider<CommandSourceStack> INVITERS = (c, b) -> {
        ServerPlayer player = c.getSource().getPlayer();
        return SharedSuggestionProvider.suggest(player == null ? Stream.<String>empty()
                : HeroTeams.invitesTo(player).stream().map(HeroTeams.Invite::fromName), b);
    };

    private static final SuggestionProvider<CommandSourceStack> MEMBERS = (c, b) -> {
        ServerPlayer player = c.getSource().getPlayer();
        TeamData.Team team = player == null ? null : HeroTeams.teamOf(player.getServer(), player.getUUID());
        return SharedSuggestionProvider.suggest(team == null ? Stream.<String>empty() : team.members().values().stream(), b);
    };

    private static UUID inviter(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "player");
        for (HeroTeams.Invite invite : HeroTeams.invitesTo(c.getSource().getPlayerOrException()))
            if (invite.fromName().equalsIgnoreCase(name)) return invite.from();
        return UUID.nameUUIDFromBytes(("nobody:" + name).getBytes());
    }

    private static UUID member(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "player");
        TeamData.Team team = HeroTeams.teamOf(player.getServer(), player.getUUID());
        if (team != null) for (Map.Entry<UUID, String> member : team.members().entrySet())
            if (member.getValue().equalsIgnoreCase(name)) return member.getKey();
        return null;
    }

    private static int color(String name) {
        for (int i = 0; i < HeroTeams.COLORS.size(); i++) if (HeroTeams.COLORS.get(i).getName().equalsIgnoreCase(name)) return i;
        return -1;
    }

    private static Stream<String> everyMember(MinecraftServer server) {
        return HeroTeams.data(server).all().stream().flatMap(team -> team.members().values().stream());
    }

    private static UUID byName(MinecraftServer server, String name) {
        for (TeamData.Team team : HeroTeams.data(server).all())
            for (Map.Entry<UUID, String> member : team.members().entrySet())
                if (member.getValue().equalsIgnoreCase(name)) return member.getKey();
        return null;
    }

    private static int done(HeroTeams.Result result) { return result == HeroTeams.Result.OK ? 1 : 0; }

    /** Your team and invitations, in chat. */
    private static int show(ServerPlayer player) {
        TeamData.Team team = HeroTeams.teamOf(player.getServer(), player.getUUID());
        if (team == null) player.sendSystemMessage(Component.translatable("team.heroesevolved.none"));
        else {
            MutableComponent line = Component.translatable("team.heroesevolved.summary", HeroTeams.coloured(team), team.members().size(), HeroTeams.MAX_MEMBERS);
            if (team.friendlyFire()) line.append(" ").append(Component.translatable("team.heroesevolved.pvp_tag").withStyle(ChatFormatting.RED));
            player.sendSystemMessage(line);
            team.members().forEach((id, name) -> {
                boolean online = player.getServer().getPlayerList().getPlayer(id) != null;
                player.sendSystemMessage(Component.literal("  " + name).withStyle(online ? ChatFormatting.WHITE : ChatFormatting.GRAY)
                        .append(id.equals(team.leader()) ? Component.literal(" ★").withStyle(ChatFormatting.GOLD) : Component.empty())
                        .append(online ? Component.empty() : Component.translatable("team.heroesevolved.offline").withStyle(ChatFormatting.DARK_GRAY)));
            });
        }
        for (HeroTeams.Invite invite : HeroTeams.invitesTo(player))
            player.sendSystemMessage(Component.translatable("team.heroesevolved.pending", invite.fromName()).withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(Component.translatable("team.heroesevolved.usage").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int list(CommandSourceStack source) {
        var teams = HeroTeams.data(source.getServer()).all();
        if (teams.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No teams."), false);
            return 0;
        }
        for (TeamData.Team team : teams) {
            String leader = team.members().get(team.leader());
            source.sendSuccess(() -> Component.literal(team.id() + " ").withStyle(ChatFormatting.GRAY).append(HeroTeams.coloured(team))
                    .append(Component.literal(": " + String.join(", ", team.members().values()) + " (leads: " + leader + (team.friendlyFire() ? ", PvP on" : "") + ")").withStyle(ChatFormatting.WHITE)), false);
        }
        return teams.size();
    }
}
