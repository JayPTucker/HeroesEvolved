package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The admin console's player edits from chat, for online and offline players alike.
 * <ul>
 * <li>{@code /heroesevolved player <name|uuid> <action> [input]}: any player action of the menu, through
 * {@link AdminService#request}: at once for an online player, waiting for their login for an offline one.</li>
 * <li>{@code /heroesevolved player <name> reset_skill_tree [all|<power>] [clear_class]}: the console's skill tree
 * reset (a full respec; points earned stay; the class stays unless {@code clear_class}).</li>
 * <li>{@code /heroesevolved offline list|cancel|find}: what is waiting, and dropping it.</li>
 * <li>Every other {@code /heroesevolved} command that names one player ({@code power give Bob ...},
 * {@code power level Bob 10}, {@code ultimate super set Bob ...}) works with an offline name too: {@link #offline}
 * sees the name before the command runs and queues the whole command, which runs as typed at their login.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OfflineCommands {
    private OfflineCommands() {}

    /** The menu's player actions by their chat name, and nothing that isn't one. */
    private static final Set<AdminActionPayload.Action> NOT_PLAYER = Set.of(AdminActionPayload.Action.OPEN,
            AdminActionPayload.Action.REFRESH, AdminActionPayload.Action.START_ECLIPSE, AdminActionPayload.Action.STOP_ECLIPSE,
            AdminActionPayload.Action.ECLIPSE_TOTALITY, AdminActionPayload.Action.SYLAR_DISMISS,
            AdminActionPayload.Action.MELTDOWN_CANCEL, AdminActionPayload.Action.SKIP_TO_POD,
            AdminActionPayload.Action.EVENT_START, AdminActionPayload.Action.EVENT_CANCEL,
            AdminActionPayload.Action.CANCEL_ALL_EVENTS, AdminActionPayload.Action.RAID_START,
            AdminActionPayload.Action.RAID_STOP, AdminActionPayload.Action.CANCEL_PENDING,
            AdminActionPayload.Action.NEW_POWER_CLEAR_ALL);

    static String chatName(AdminActionPayload.Action action) { return action.name().toLowerCase(Locale.ROOT); }

    private static List<String> actionNames() {
        return Stream.of(AdminActionPayload.Action.values()).filter(a -> !NOT_PLAYER.contains(a)).map(OfflineCommands::chatName).toList();
    }

    /** Every player online, and those this server knows who aren't. */
    public static final SuggestionProvider<CommandSourceStack> PLAYERS = (context, builder) -> {
        MinecraftServer server = context.getSource().getServer();
        List<String> names = new ArrayList<>(List.of(server.getPlayerList().getPlayerNamesArray()));
        for (UUID id : OfflinePlayers.list(server, builder.getRemaining())) names.add(OfflinePlayers.name(server, id));
        return SharedSuggestionProvider.suggest(names, builder);
    };

    /** {@code player <name|uuid> <action> [input]}. */
    public static LiteralArgumentBuilder<CommandSourceStack> player() {
        return Commands.literal("player").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYERS)
                .then(Commands.argument("action", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(actionNames(), b))
                        .executes(c -> act(c, ""))
                        .then(Commands.argument("input", StringArgumentType.greedyString())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(inputs(StringArgumentType.getString(c, "action")), b))
                                .executes(c -> act(c, StringArgumentType.getString(c, "input"))))));
    }

    private static List<String> inputs(String action) {
        return switch (action) {
            case "move_power" -> List.of("<who gets it>");
            case "give_power", "give_dormant_power" -> com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES
                    .keySet().stream().map(Object::toString).sorted().toList();
            case "set_class" -> com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES;
            case "new_power_set" -> com.jayptucker.heroesevolved.newpower.NewPowers.all().stream().map(net.minecraft.resources.ResourceLocation::getPath).toList();
            case "new_power_mark" -> List.of("on", "off", "toggle");
            case "toggle_god_mode", "toggle_unlimited_energy" -> List.of("on", "off", "toggle");
            case "set_level" -> List.of("1", "10", "20", "30");
            case "add_mastery" -> List.of("100", "1000", "10000");
            case "set_attention" -> List.of("0", "25", "50", "100");
            case "take_skill_points" -> List.of("1", "5", "-1");
            case "reset_skill_tree" -> {
                List<String> scopes = new ArrayList<>(List.of("all", "all clear_class", "clear_class"));
                for (var power : com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.keySet().stream().sorted().toList()) {
                    scopes.add(power.getPath());
                    scopes.add(power.getPath() + " clear_class");
                }
                yield scopes;
            }
            default -> List.of();
        };
    }

    /** {@code offline list [name]}, {@code offline cancel <name> [number|all]}, {@code offline find <text>}. */
    public static LiteralArgumentBuilder<CommandSourceStack> offline() {
        return Commands.literal("offline")
                .then(Commands.literal("list").executes(c -> list(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYERS)
                                .executes(c -> list(c.getSource(), StringArgumentType.getString(c, "player")))))
                .then(Commands.literal("cancel").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYERS)
                        .executes(c -> cancel(c, -1))
                        .then(Commands.literal("all").executes(c -> cancel(c, -1)))
                        .then(Commands.argument("number", IntegerArgumentType.integer(1, OfflineEdits.MAX_PER_PLAYER))
                                .executes(c -> cancel(c, IntegerArgumentType.getInteger(c, "number") - 1)))))
                .then(Commands.literal("find").then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(c -> find(c.getSource(), StringArgumentType.getString(c, "text")))));
    }

    /** A player online by name or UUID, or one this server knows offline. */
    public static UUID resolve(MinecraftServer server, String who) {
        var online = server.getPlayerList().getPlayerByName(who);
        if (online != null) return online.getUUID();
        UUID id = OfflinePlayers.uuid(who);
        if (id != null && server.getPlayerList().getPlayer(id) != null) return id;
        return OfflinePlayers.find(server, who).map(com.mojang.authlib.GameProfile::getId).orElse(null);
    }

    private static int act(CommandContext<CommandSourceStack> c, String input) {
        var source = c.getSource();
        MinecraftServer server = source.getServer();
        String who = StringArgumentType.getString(c, "player");
        UUID id = resolve(server, who);
        if (id == null) { source.sendFailure(Component.literal("No player called " + who + " is online or saved on this server.")); return 0; }
        AdminActionPayload.Action action;
        try { action = AdminActionPayload.Action.valueOf(StringArgumentType.getString(c, "action").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { action = null; }
        if (action == null || NOT_PLAYER.contains(action)) {
            source.sendFailure(Component.literal("Unknown player action. Try one of: " + String.join(", ", actionNames())));
            return 0;
        }
        String argument = "";
        int value = 0;
        String text = input.trim().toLowerCase(Locale.ROOT);
        switch (action) {
            // give_power <power> [shared]: beside whoever has it already.
            case GIVE_POWER, GIVE_DORMANT_POWER -> {
                String[] words = text.split(" +");
                argument = words[0].contains(":") ? words[0] : HeroesEvolved.MOD_ID + ":" + words[0];
                value = words.length > 1 && words[1].equals("shared") ? 1 : 0;
            }
            // move_power <who gets it>
            case MOVE_POWER -> {
                UUID to = resolve(server, input.trim());
                if (to == null) { source.sendFailure(Component.literal("No player called " + input.trim() + " is online.")); return 0; }
                argument = to.toString();
            }
            case SET_CLASS -> argument = text;
            case TOGGLE_GOD_MODE, TOGGLE_UNLIMITED_ENERGY, NEW_POWER_MARK -> value = switch (text) {
                case "on", "true" -> 1;
                case "off", "false" -> 2;
                default -> 0;
            };
            // reset_skill_tree [all|<power>] [clear_class]: no power means the one they hold.
            case RESET_SKILL_TREE -> {
                for (String word : text.split(" +")) {
                    if (word.equals("clear_class") || word.equals("class")) value = 1;
                    else if (!word.isEmpty() && !word.equals("keep_class")) argument = word;
                }
                if (AdminService.treeScope(argument) == null) {
                    source.sendFailure(Component.literal("Unknown power: " + argument + ". Try all, a power such as pyrokinesis, and clear_class to clear the class too."));
                    return 0;
                }
            }
            // mimic_set_level <power> <level>, mimic_set_reset <power>, mimic_set_reset_tree <power>: an empath's copied set.
            case MIMIC_SET_LEVEL, MIMIC_SET_RESET, MIMIC_SET_RESET_TREE -> {
                String[] words = text.split(" +");
                argument = words[0].contains(":") ? words[0] : HeroesEvolved.MOD_ID + ":" + words[0];
                if (action == AdminActionPayload.Action.MIMIC_SET_LEVEL) {
                    try { value = Integer.parseInt(words.length > 1 ? words[1] : ""); }
                    catch (NumberFormatException e) { source.sendFailure(Component.literal("Give a power and a Set Level, such as superspeed 6.")); return 0; }
                } else value = 1;
            }
            case SET_LEVEL, ADD_MASTERY, SET_ATTENTION, MELTDOWN_START, TAKE_SKILL_POINTS -> {
                try { value = Integer.parseInt(text); }
                catch (NumberFormatException e) { source.sendFailure(Component.literal(chatName(action) + " needs a number.")); return 0; }
            }
            default -> argument = text;
        }
        String result = AdminService.request(server, source.getPlayer(), source.getTextName(),
                new AdminActionPayload(action, id, argument, value));
        source.sendSuccess(() -> Component.literal(result), true);
        return 1;
    }

    private static int list(CommandSourceStack source, String who) {
        MinecraftServer server = source.getServer();
        var data = OfflineEdits.get(server);
        List<UUID> players;
        if (who == null) players = List.copyOf(data.players());
        else {
            UUID id = resolve(server, who);
            if (id == null) { source.sendFailure(Component.literal("No player called " + who + " is known here.")); return 0; }
            players = List.of(id);
        }
        if (players.stream().allMatch(id -> data.pending(id).isEmpty())) {
            source.sendSuccess(() -> Component.literal("No edits are waiting" + (who == null ? "." : " for " + who + ".")), false);
            return 0;
        }
        for (UUID id : players) {
            var edits = data.pending(id);
            if (edits.isEmpty()) continue;
            source.sendSuccess(() -> Component.literal(OfflinePlayers.name(server, id) + " (" + OfflinePlayers.lastSeen(server, id) + "):"), false);
            for (int i = 0; i < edits.size(); i++) {
                String line = "  " + (i + 1) + ". " + edits.get(i).label() + "  by " + edits.get(i).by();
                source.sendSuccess(() -> Component.literal(line), false);
            }
        }
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> c, int index) {
        var source = c.getSource();
        MinecraftServer server = source.getServer();
        String who = StringArgumentType.getString(c, "player");
        UUID id = resolve(server, who);
        if (id == null) { source.sendFailure(Component.literal("No player called " + who + " is known here.")); return 0; }
        String result = AdminService.request(server, source.getPlayer(), source.getTextName(),
                new AdminActionPayload(AdminActionPayload.Action.CANCEL_PENDING, id, "", index));
        source.sendSuccess(() -> Component.literal(result), true);
        return 1;
    }

    private static int find(CommandSourceStack source, String text) {
        MinecraftServer server = source.getServer();
        var online = Stream.of(server.getPlayerList().getPlayerNamesArray())
                .filter(n -> n.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))).toList();
        var offline = OfflinePlayers.list(server, text);
        for (String name : online) source.sendSuccess(() -> Component.literal(name + "  online"), false);
        for (UUID id : offline.stream().limit(20).toList())
            source.sendSuccess(() -> Component.literal(OfflinePlayers.name(server, id) + "  " + id + "  " + OfflinePlayers.lastSeen(server, id)), false);
        if (online.isEmpty() && offline.isEmpty()) source.sendFailure(Component.literal("Nobody matches " + text + "."));
        return online.size() + offline.size();
    }

    /**
     * A {@code /heroesevolved} command naming one player who is offline but known waits for their login instead of
     * failing with "No player was found". The command has already parsed (so its permission and syntax were checked
     * for this source), and it runs as typed when they join, at the permission level it was typed with.
     */
    @SubscribeEvent
    public static void offline(CommandEvent event) {
        var parse = event.getParseResults();
        if (!parse.getExceptions().isEmpty() || parse.getReader().canRead()) return;
        CommandContextBuilder<CommandSourceStack> context = parse.getContext();
        var nodes = context.getNodes();
        if (nodes.isEmpty() || !nodes.getFirst().getNode().getName().equals(HeroesEvolved.MOD_ID)) return;
        if (nodes.size() > 1 && Set.of("player", "offline").contains(nodes.get(1).getNode().getName())) return;
        CommandContextBuilder<CommandSourceStack> last = context;
        while (last.getChild() != null) last = last.getChild();
        if (last.getCommand() == null) return;

        String input = parse.getReader().getString();
        var source = context.getSource();
        MinecraftServer server = source.getServer();
        List<com.mojang.brigadier.context.StringRange> selectors = new ArrayList<>();
        for (var argument : context.getArguments().values())
            if (argument.getResult() instanceof EntitySelector) selectors.add(argument.getRange());
        UUID waiting = null;
        com.mojang.brigadier.context.StringRange where = null;
        for (var range : selectors) {
            String raw = range.get(input);
            UUID id = raw.startsWith("@") ? null : resolve(server, raw);
            if (id == null || OfflinePlayers.online(server, id)) continue;
            waiting = id;
            where = range;
        }
        if (waiting == null) return;
        event.setCanceled(true);
        if (selectors.size() > 1) {
            source.sendFailure(Component.literal("That command names more than one player and " + OfflinePlayers.name(server, waiting)
                    + " is offline: run it when they're online, or one player at a time."));
            return;
        }
        int permission = 0;
        for (int level = 4; level >= 0; level--) if (source.hasPermission(level)) { permission = level; break; }
        String name = OfflinePlayers.name(server, waiting);
        // It waits with a stand-in for their name (a player argument takes no UUID), filled in with the name they join
        // under, so a renamed player is still found.
        String stored = input.substring(0, where.getStart()) + OfflineEdits.NAME + input.substring(where.getEnd());
        var edit = OfflineEdits.command(stored, input, permission, source.getTextName());
        if (!OfflineEdits.get(server).queue(waiting, name, edit)) {
            source.sendFailure(Component.literal(name + " already has " + OfflineEdits.MAX_PER_PLAYER + " edits waiting."));
            return;
        }
        HeroesEvolved.LOGGER.info("[Admin] {} queued /{} for {} (offline)", source.getTextName(), input, name);
        source.sendSuccess(() -> Component.literal(name + " is offline: /" + input + " will run when they join. "
                + "/heroesevolved offline list " + name + " shows what is waiting; offline cancel drops it."), true);
    }
}
