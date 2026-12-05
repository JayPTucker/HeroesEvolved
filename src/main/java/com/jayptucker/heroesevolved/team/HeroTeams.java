package com.jayptucker.heroesevolved.team;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.network.TeamStatePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Teams of players who are allies: their powers spare each other and help each other (see {@link Allies}). A player
 * invites another, the other accepts, and the two share a team; anyone on a team can invite more, up to
 * {@link #MAX_MEMBERS}. The leader can remove members, pass the lead, rename the team and change its colour.
 *
 * <p>Each team is mirrored onto a scoreboard team ({@link #PREFIX} + its id) with friendly fire off, so vanilla and
 * every power that asks {@code isAlliedTo} or {@code canHarmPlayer} agree with it: allies' blows, arrows and guns pass
 * each other by, their names wear the team colour, and an invisible ally shows faintly to the rest. A player already on
 * a scoreboard team of the server's own is left on it and cannot join one of ours.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HeroTeams {
    public static final int MAX_MEMBERS = 8;
    /** How long an invitation stands: two minutes. */
    public static final int INVITE_TICKS = 20 * 120;
    public static final int NAME_LENGTH = 24;
    public static final String PREFIX = "heroes_";
    /** Team colours, in the order new teams take them. */
    public static final List<ChatFormatting> COLORS = List.of(ChatFormatting.AQUA, ChatFormatting.GOLD, ChatFormatting.GREEN,
            ChatFormatting.LIGHT_PURPLE, ChatFormatting.YELLOW, ChatFormatting.RED, ChatFormatting.BLUE, ChatFormatting.WHITE);

    /** What became of a request, for the command, the menu and tests. */
    public enum Result { OK, SELF, ALREADY_ALLIED, FULL, SERVER_TEAM, NOT_INVITED, NOT_LEADER, NOT_ON_TEAM, NO_TEAM, OFFLINE, INVALID }

    /** An invitation from one player to another. Not saved: a restart clears it. */
    public record Invite(UUID from, String fromName, UUID to, String toName, long expires) {}

    private static final List<Invite> INVITES = new ArrayList<>();
    private static TeamData cached;
    private static MinecraftServer cachedFor;

    private HeroTeams() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    public static TeamData data(MinecraftServer server) {
        if (cachedFor != server || cached == null) {
            cached = TeamData.get(server);
            cachedFor = server;
        }
        return cached;
    }

    /** The team this player is on, or null. */
    public static TeamData.Team teamOf(MinecraftServer server, UUID player) {
        return server == null ? null : data(server).of(player);
    }

    /** Whether two players (by UUID) are on the same team. */
    public static boolean sameTeam(MinecraftServer server, UUID a, UUID b) {
        if (server == null || a == null || b == null) return false;
        if (a.equals(b)) return true;
        TeamData.Team team = data(server).of(a);
        return team != null && team.has(b);
    }

    /** Invitations to this player that still stand, newest first. */
    public static List<Invite> invitesTo(ServerPlayer player) {
        prune(player.getServer());
        List<Invite> out = new ArrayList<>();
        for (Invite invite : INVITES) if (invite.to.equals(player.getUUID())) out.addFirst(invite);
        return out;
    }

    /** Invitations this player has sent that still stand. */
    public static List<Invite> invitesFrom(ServerPlayer player) {
        prune(player.getServer());
        return INVITES.stream().filter(invite -> invite.from.equals(player.getUUID())).toList();
    }

    /** The name of the server's own scoreboard team this player is on, or null. */
    static String serverTeam(MinecraftServer server, String scoreboardName) {
        PlayerTeam team = server.getScoreboard().getPlayersTeam(scoreboardName);
        return team == null || team.getName().startsWith(PREFIX) ? null : team.getName();
    }

    // ------------------------------------------------------------------
    // Requests
    // ------------------------------------------------------------------

    /** {@code from} asks {@code to} to join their team (or to start one with them). */
    public static Result invite(ServerPlayer from, ServerPlayer to) {
        MinecraftServer server = from.getServer();
        if (to == null || to.isRemoved() && server.getPlayerList().getPlayer(to.getUUID()) == null) return refuse(from, Result.OFFLINE, "?");
        String name = to.getGameProfile().getName();
        if (to.getUUID().equals(from.getUUID())) return refuse(from, Result.SELF, name);
        if (sameTeam(server, from.getUUID(), to.getUUID())) return refuse(from, Result.ALREADY_ALLIED, name);
        TeamData.Team team = teamOf(server, from.getUUID());
        if (team != null && team.members.size() >= MAX_MEMBERS) return refuse(from, Result.FULL, name);
        if (serverTeam(server, from.getScoreboardName()) != null) return refuse(from, Result.SERVER_TEAM, serverTeam(server, from.getScoreboardName()));
        if (serverTeam(server, to.getScoreboardName()) != null) return refuse(from, Result.SERVER_TEAM, serverTeam(server, to.getScoreboardName()));
        // Asked back by someone who already asked you: that is a yes.
        Invite theirs = pending(to.getUUID(), from.getUUID());
        if (theirs != null) return accept(from, to.getUUID());
        long now = server.getTickCount();
        INVITES.removeIf(invite -> invite.from.equals(from.getUUID()) && invite.to.equals(to.getUUID()));
        INVITES.add(new Invite(from.getUUID(), from.getGameProfile().getName(), to.getUUID(), name, now + INVITE_TICKS));
        String teamName = team == null ? null : team.name;
        tell(from, Component.translatable("team.heroesevolved.invite_sent", name));
        String fromName = from.getGameProfile().getName();
        MutableComponent ask = teamName == null
                ? Component.translatable("team.heroesevolved.invited_new", fromName)
                : Component.translatable("team.heroesevolved.invited", fromName, coloured(team));
        TeamData.Team current = teamOf(server, to.getUUID());
        if (current != null) ask.append(" ").append(Component.translatable("team.heroesevolved.invited_leaves", coloured(current)));
        ask.append(" ").append(button("team.heroesevolved.accept", ChatFormatting.GREEN, "/heroteam accept " + fromName))
                .append(" ").append(button("team.heroesevolved.decline", ChatFormatting.RED, "/heroteam decline " + fromName));
        tell(to, ask);
        sync(from);
        sync(to);
        return Result.OK;
    }

    /** {@code player} accepts the invitation {@code inviter} sent; null takes the newest. */
    public static Result accept(ServerPlayer player, UUID inviter) {
        MinecraftServer server = player.getServer();
        List<Invite> mine = invitesTo(player);
        Invite invite = inviter == null ? (mine.isEmpty() ? null : mine.getFirst()) : pending(inviter, player.getUUID());
        if (invite == null) return refuse(player, Result.NOT_INVITED, "?");
        if (serverTeam(server, player.getScoreboardName()) != null) return refuse(player, Result.SERVER_TEAM, serverTeam(server, player.getScoreboardName()));
        TeamData data = data(server);
        TeamData.Team team = data.of(invite.from);
        if (team != null && team.has(player.getUUID())) {
            INVITES.remove(invite);
            return refuse(player, Result.ALREADY_ALLIED, invite.fromName);
        }
        if (team != null && team.members.size() >= MAX_MEMBERS) return refuse(player, Result.FULL, invite.fromName);
        INVITES.remove(invite);
        // Leaving an old team first, so it closes or passes its lead as leaving always does.
        if (data.of(player.getUUID()) != null) leave(player, false);
        Set<UUID> told = new LinkedHashSet<>();
        if (team == null) {
            ServerPlayer founder = server.getPlayerList().getPlayer(invite.from);
            team = data.create(invite.from, founder != null ? founder.getGameProfile().getName() : invite.fromName);
        }
        told.addAll(team.members.keySet());
        data.add(team, player.getUUID(), player.getGameProfile().getName());
        mirror(server, team);
        // Asked again by someone already on this team: moot now. Other invitations stand.
        TeamData.Team joined = team;
        INVITES.removeIf(other -> other.to.equals(player.getUUID()) && joined.has(other.from));
        tell(player, Component.translatable("team.heroesevolved.joined", coloured(team)).append(" ")
                .append(Component.translatable("team.heroesevolved.joined_hint")));
        for (UUID member : told) tellIfOnline(server, member, Component.translatable("team.heroesevolved.member_joined", player.getGameProfile().getName(), coloured(team)));
        syncTeam(server, team);
        syncIfOnline(server, invite.from);
        return Result.OK;
    }

    /** {@code player} turns down the invitation {@code inviter} sent; null turns down the newest. */
    public static Result decline(ServerPlayer player, UUID inviter) {
        List<Invite> mine = invitesTo(player);
        Invite invite = inviter == null ? (mine.isEmpty() ? null : mine.getFirst()) : pending(inviter, player.getUUID());
        if (invite == null) return refuse(player, Result.NOT_INVITED, "?");
        INVITES.remove(invite);
        tell(player, Component.translatable("team.heroesevolved.declined", invite.fromName));
        tellIfOnline(player.getServer(), invite.from, Component.translatable("team.heroesevolved.declined_them", player.getGameProfile().getName()));
        sync(player);
        syncIfOnline(player.getServer(), invite.from);
        return Result.OK;
    }

    /** {@code player} leaves their team. A team left with one member closes. */
    public static Result leave(ServerPlayer player) { return leave(player, true); }

    private static Result leave(ServerPlayer player, boolean syncAfter) {
        MinecraftServer server = player.getServer();
        TeamData.Team team = teamOf(server, player.getUUID());
        if (team == null) return refuse(player, Result.NO_TEAM, "?");
        drop(server, team, player.getUUID());
        tell(player, Component.translatable("team.heroesevolved.left", coloured(team)));
        if (syncAfter) sync(player);
        return Result.OK;
    }

    /** The leader removes a member (online or not, by UUID). */
    public static Result remove(ServerPlayer leader, UUID member) {
        MinecraftServer server = leader.getServer();
        TeamData.Team team = teamOf(server, leader.getUUID());
        if (team == null) return refuse(leader, Result.NO_TEAM, "?");
        if (!team.leader.equals(leader.getUUID())) return refuse(leader, Result.NOT_LEADER, "?");
        if (member == null || !team.has(member)) return refuse(leader, Result.NOT_ON_TEAM, "?");
        if (member.equals(leader.getUUID())) return leave(leader);
        String name = team.members.get(member);
        drop(server, team, member);
        tellIfOnline(server, member, Component.translatable("team.heroesevolved.removed_you", coloured(team)));
        syncIfOnline(server, member);
        tell(leader, Component.translatable("team.heroesevolved.removed", name));
        return Result.OK;
    }

    /** The leader hands the lead to another member. */
    public static Result lead(ServerPlayer leader, UUID member) {
        MinecraftServer server = leader.getServer();
        TeamData.Team team = teamOf(server, leader.getUUID());
        if (team == null) return refuse(leader, Result.NO_TEAM, "?");
        if (!team.leader.equals(leader.getUUID())) return refuse(leader, Result.NOT_LEADER, "?");
        if (member == null || !team.has(member)) return refuse(leader, Result.NOT_ON_TEAM, "?");
        data(server).lead(team, member);
        for (UUID id : team.members.keySet())
            tellIfOnline(server, id, Component.translatable("team.heroesevolved.new_leader", team.members.get(member)));
        syncTeam(server, team);
        return Result.OK;
    }

    /** The leader renames the team (formatting codes are dropped; at most {@link #NAME_LENGTH} letters). */
    public static Result rename(ServerPlayer leader, String name) {
        MinecraftServer server = leader.getServer();
        TeamData.Team team = teamOf(server, leader.getUUID());
        if (team == null) return refuse(leader, Result.NO_TEAM, "?");
        if (!team.leader.equals(leader.getUUID())) return refuse(leader, Result.NOT_LEADER, "?");
        String clean = clean(name);
        if (clean.isEmpty()) return refuse(leader, Result.INVALID, "?");
        data(server).rename(team, clean);
        mirror(server, team);
        for (UUID id : team.members.keySet()) tellIfOnline(server, id, Component.translatable("team.heroesevolved.renamed", coloured(team)));
        syncTeam(server, team);
        return Result.OK;
    }

    /**
     * The leader turns team PvP on or off. On, members can hurt each other with blows, shots and powers (sparring); help
     * still reaches them and their pets stay spared. It needs the server's own PvP too.
     */
    public static Result friendlyFire(ServerPlayer leader, boolean on) {
        MinecraftServer server = leader.getServer();
        TeamData.Team team = teamOf(server, leader.getUUID());
        if (team == null) return refuse(leader, Result.NO_TEAM, "?");
        if (!team.leader.equals(leader.getUUID())) return refuse(leader, Result.NOT_LEADER, "?");
        if (team.friendlyFire != on) {
            data(server).friendlyFire(team, on);
            mirror(server, team);
            Component said = Component.translatable(on ? "team.heroesevolved.pvp_on" : "team.heroesevolved.pvp_off", leader.getGameProfile().getName())
                    .withStyle(on ? ChatFormatting.RED : ChatFormatting.GREEN);
            for (UUID id : team.members.keySet()) tellIfOnline(server, id, said.copy());
            if (on && !server.isPvpAllowed()) tell(leader, Component.translatable("team.heroesevolved.pvp_server_off").withStyle(ChatFormatting.GRAY));
        }
        syncTeam(server, team);
        return Result.OK;
    }

    /** Whether {@code a} and {@code b} are on the same hero team with team PvP on. */
    public static boolean sparring(MinecraftServer server, UUID a, UUID b) {
        TeamData.Team team = teamOf(server, a);
        return team != null && team.friendlyFire && team.has(b) && !a.equals(b);
    }

    /** The leader changes the team's colour (an index into {@link #COLORS}). */
    public static Result recolor(ServerPlayer leader, int color) {
        MinecraftServer server = leader.getServer();
        TeamData.Team team = teamOf(server, leader.getUUID());
        if (team == null) return refuse(leader, Result.NO_TEAM, "?");
        if (!team.leader.equals(leader.getUUID())) return refuse(leader, Result.NOT_LEADER, "?");
        if (color < 0 || color >= COLORS.size()) return refuse(leader, Result.INVALID, "?");
        data(server).recolor(team, color);
        mirror(server, team);
        syncTeam(server, team);
        return Result.OK;
    }

    // ------------------------------------------------------------------
    // Operators
    // ------------------------------------------------------------------

    /** Closes a team (an operator's tool). */
    public static boolean disband(MinecraftServer server, String id) {
        TeamData data = data(server);
        TeamData.Team team = data.byId(id);
        if (team == null) return false;
        List<UUID> members = List.copyOf(team.members.keySet());
        Component name = coloured(team);
        data.disband(team);
        unmirror(server, team.id);
        for (UUID member : members) {
            tellIfOnline(server, member, Component.translatable("team.heroesevolved.disbanded", name));
            syncIfOnline(server, member);
        }
        return true;
    }

    /** Takes a player off whatever team they are on (an operator's tool). */
    public static boolean kick(MinecraftServer server, UUID member) {
        TeamData.Team team = teamOf(server, member);
        if (team == null) return false;
        drop(server, team, member);
        tellIfOnline(server, member, Component.translatable("team.heroesevolved.removed_you", coloured(team)));
        syncIfOnline(server, member);
        return true;
    }

    // ------------------------------------------------------------------
    // Keeping the scoreboard in step
    // ------------------------------------------------------------------

    private static void drop(MinecraftServer server, TeamData.Team team, UUID member) {
        TeamData data = data(server);
        String name = team.members.get(member);
        data.remove(team, member);
        if (team.members.size() < 2) {
            List<UUID> rest = List.copyOf(team.members.keySet());
            Component title = coloured(team);
            data.disband(team);
            unmirror(server, team.id);
            for (UUID last : rest) {
                tellIfOnline(server, last, Component.translatable("team.heroesevolved.closed", title));
                syncIfOnline(server, last);
            }
        } else {
            mirror(server, team);
            for (UUID id : team.members.keySet()) tellIfOnline(server, id, Component.translatable("team.heroesevolved.member_left", name, coloured(team)));
            syncTeam(server, team);
        }
    }

    /** Makes the scoreboard team match: its look, its rules, its members. */
    static void mirror(MinecraftServer server, TeamData.Team team) {
        ServerScoreboard board = server.getScoreboard();
        PlayerTeam mirror = board.getPlayerTeam(PREFIX + team.id);
        if (mirror == null) mirror = board.addPlayerTeam(PREFIX + team.id);
        mirror.setDisplayName(Component.literal(team.name));
        mirror.setColor(COLORS.get(Math.floorMod(team.color, COLORS.size())));
        mirror.setAllowFriendlyFire(team.friendlyFire);
        mirror.setSeeFriendlyInvisibles(true);
        Set<String> names = new HashSet<>(team.members.values());
        for (String entry : List.copyOf(mirror.getPlayers()))
            if (!names.contains(entry) && board.getPlayersTeam(entry) == mirror) board.removePlayerFromTeam(entry, mirror);
        for (String name : names) {
            PlayerTeam on = board.getPlayersTeam(name);
            // The server's own teams win: an operator who put a member on one meant it.
            if (on != mirror && (on == null || on.getName().startsWith(PREFIX))) board.addPlayerToTeam(name, mirror);
        }
    }

    private static void unmirror(MinecraftServer server, String id) {
        ServerScoreboard board = server.getScoreboard();
        PlayerTeam mirror = board.getPlayerTeam(PREFIX + id);
        if (mirror != null) board.removePlayerTeam(mirror);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        INVITES.clear();
        cached = null;
        TeamData data = data(server);
        // Mirrors whose team is gone (a world edited by hand, an old save) are taken down.
        for (PlayerTeam team : List.copyOf(server.getScoreboard().getPlayerTeams()))
            if (team.getName().startsWith(PREFIX) && data.byId(team.getName().substring(PREFIX.length())) == null)
                server.getScoreboard().removePlayerTeam(team);
        for (TeamData.Team team : data.all()) mirror(server, team);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        INVITES.clear();
        cached = null;
        cachedFor = null;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        TeamData.Team team = teamOf(server, player.getUUID());
        if (team != null) {
            // A renamed account keeps its place (the scoreboard knows players by name), and the mirror is mended if an
            // operator's /team moved it.
            data(server).rememberName(player.getUUID(), player.getGameProfile().getName());
            mirror(server, team);
            syncTeam(server, team);
        } else sync(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        TeamData.Team team = teamOf(server, player.getUUID());
        if (team == null) return;
        for (UUID id : team.members.keySet()) {
            if (id.equals(player.getUUID())) continue;
            ServerPlayer other = server.getPlayerList().getPlayer(id);
            if (other != null) PacketDistributor.sendToPlayer(other, view(other, player.getUUID()));
        }
    }

    // ------------------------------------------------------------------
    // What each player's menu shows
    // ------------------------------------------------------------------

    public static void sync(ServerPlayer player) {
        if (player.connection != null) PacketDistributor.sendToPlayer(player, view(player, null));
    }

    private static void syncIfOnline(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) sync(player);
    }

    private static void syncTeam(MinecraftServer server, TeamData.Team team) {
        for (UUID id : List.copyOf(team.members.keySet())) syncIfOnline(server, id);
    }

    /** The team page for {@code player}; {@code gone} is a member who is logging out this tick. */
    public static TeamStatePayload view(ServerPlayer player, UUID gone) {
        MinecraftServer server = player.getServer();
        TeamData.Team team = teamOf(server, player.getUUID());
        List<TeamStatePayload.Member> members = new ArrayList<>();
        if (team != null) {
            for (var entry : team.members.entrySet()) {
                ServerPlayer online = entry.getKey().equals(gone) ? null : server.getPlayerList().getPlayer(entry.getKey());
                if (online == null && entry.getKey().equals(player.getUUID())) online = player;
                members.add(new TeamStatePayload.Member(entry.getKey(), entry.getValue(), entry.getKey().equals(team.leader),
                        online != null, online == null ? "" : power(online)));
            }
        }
        long now = server.getTickCount();
        List<TeamStatePayload.Invite> incoming = new ArrayList<>();
        for (Invite invite : invitesTo(player)) {
            if (incoming.size() >= TeamStatePayload.MAX_INVITES) break;
            TeamData.Team theirs = teamOf(server, invite.from);
            incoming.add(new TeamStatePayload.Invite(invite.from, invite.fromName, theirs == null ? "" : theirs.name,
                    (int) Math.max(1, (invite.expires - now) / 20)));
        }
        List<TeamStatePayload.Invite> outgoing = new ArrayList<>();
        for (Invite invite : invitesFrom(player)) {
            if (outgoing.size() >= TeamStatePayload.MAX_INVITES) break;
            outgoing.add(new TeamStatePayload.Invite(invite.to, invite.toName, "", (int) Math.max(1, (invite.expires - now) / 20)));
        }
        return new TeamStatePayload(team == null ? "" : team.id, team == null ? "" : team.name, team == null ? -1 : team.color,
                team != null && team.friendlyFire, server.isPvpAllowed(), members, incoming, outgoing);
    }

    private static String power(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getValue().isUnlocked()).map(entry -> entry.getKey().getPath()).orElse("");
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static Invite pending(UUID from, UUID to) {
        for (Invite invite : INVITES) if (invite.from.equals(from) && invite.to.equals(to)) return invite;
        return null;
    }

    private static void prune(MinecraftServer server) {
        if (server == null) return;
        long now = server.getTickCount();
        INVITES.removeIf(invite -> invite.expires < now);
    }

    static String clean(String name) {
        if (name == null) return "";
        String plain = ChatFormatting.stripFormatting(name).replaceAll("[\\p{Cntrl}§]", "").strip().replaceAll("\\s+", " ");
        return plain.length() > NAME_LENGTH ? plain.substring(0, NAME_LENGTH).strip() : plain;
    }

    public static Component coloured(TeamData.Team team) {
        return Component.literal(team.name).withStyle(COLORS.get(Math.floorMod(team.color, COLORS.size())), ChatFormatting.BOLD);
    }

    /** A colour's name as commands take it ("light_purple"). */
    public static String colorName(int index) {
        return COLORS.get(Math.floorMod(index, COLORS.size())).getName().toLowerCase(Locale.ROOT);
    }

    private static Component button(String key, ChatFormatting color, String command) {
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(Style.EMPTY.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    private static Result refuse(ServerPlayer player, Result result, String name) {
        tell(player, Component.translatable("team.heroesevolved.refused." + result.name().toLowerCase(Locale.ROOT), name)
                .withStyle(ChatFormatting.RED));
        return result;
    }

    private static void tell(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    private static void tellIfOnline(MinecraftServer server, UUID id, Component message) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) tell(player, message);
    }

    /** Everyone on this player's team who is online (themselves included). */
    public static Collection<ServerPlayer> onlineTeam(ServerPlayer player) {
        TeamData.Team team = teamOf(player.getServer(), player.getUUID());
        if (team == null) return List.of(player);
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : team.members.keySet()) {
            ServerPlayer member = id.equals(player.getUUID()) ? player : player.getServer().getPlayerList().getPlayer(id);
            if (member != null) out.add(member);
        }
        return out;
    }
}
