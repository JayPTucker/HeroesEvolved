package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.AbilityProgress;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionData;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.story.sylar.CollectionArena;
import com.jayptucker.heroesevolved.story.sylar.SylarCommands;
import com.jayptucker.heroesevolved.story.sylar.SylarData;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of the operator admin menu. Every request is permission
 * checked here, logged to the server console, and answered with fresh
 * state so the menu always shows what really happened.
 */
public final class AdminService {
    /** Vanilla's game-master level: the same requirement as /heroesevolved. */
    public static final int REQUIRED_PERMISSION_LEVEL = 2;
    private static final int MAXIMUM_MASTERY_GRANT = 1_000_000;

    private AdminService() {
    }

    public static boolean isAdmin(ServerPlayer player) {
        return player.hasPermissions(REQUIRED_PERMISSION_LEVEL);
    }

    /** The search each operator last typed into the player list, so a refresh after an action keeps it. */
    private static final Map<UUID, String> FILTERS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void open(ServerPlayer admin) {
        sendState(admin, true, admin.getUUID(), "");
    }

    public static void handle(ServerPlayer admin, AdminActionPayload request) {
        if (!isAdmin(admin)) {
            HeroesEvolved.LOGGER.warn(
                    "{} sent an admin menu request without permission.",
                    admin.getName().getString()
            );
            return;
        }

        MinecraftServer server = admin.getServer();
        if (server == null) {
            return;
        }

        AdminActionPayload.Action action = request.action();
        if (action == AdminActionPayload.Action.OPEN
                || action == AdminActionPayload.Action.REFRESH) {
            FILTERS.put(admin.getUUID(), request.argument().length() > 40 ? request.argument().substring(0, 40) : request.argument());
            sendState(admin, action == AdminActionPayload.Action.OPEN, request.target(), "");
            return;
        }

        // "Go to here" asks first: what it would change comes back with the state, and nothing is done.
        if (action == AdminActionPayload.Action.STORY_GO && request.value() == 0) {
            PacketDistributor.sendToPlayer(admin, state(admin, false, request.target(), "",
                    AdminStory.ask(server, server.getPlayerList().getPlayer(request.target()), request.argument())));
            return;
        }

        String result = request(server, admin, admin.getName().getString(), request);
        // (The menu closes to take them there, so why it didn't is said where they can see it.)
        if (action == AdminActionPayload.Action.STORY_GO && (request.value() == AdminStory.TAKE || request.value() == AdminStory.TAKE_ALL) && !AdminJump.busy())
            admin.sendSystemMessage(net.minecraft.network.chat.Component.literal(result).withStyle(net.minecraft.ChatFormatting.RED));
        sendState(admin, false, request.target(), result);
    }

    /**
     * One operator request, from the menu ({@code admin} is who sent it) or a command ({@code admin} may be null for
     * the console). An online target is edited at once; an offline one gets the edit queued in {@link OfflineEdits}.
     * (Who gets which new power, and moving one, need nobody here: {@link #CHOICES}, {@link PowerMove}.) Permission is the
     * caller's to check. Returns the feedback line.
     */
    public static String request(MinecraftServer server, ServerPlayer admin, String by, AdminActionPayload request) {
        AdminActionPayload.Action action = request.action();
        if (action == AdminActionPayload.Action.CANCEL_PENDING) return cancelPending(server, by, request.target(), request.value());
        ServerPlayer target = server.getPlayerList().getPlayer(request.target());
        if (admin == null && usesOperator(action)) return "That needs an operator in the world: use the admin menu.";
        String result = CHOICES.contains(action) ? choose(server, request)
                : action == AdminActionPayload.Action.MOVE_POWER ? PowerMove.move(server, request.target(), OfflinePlayers.uuid(request.argument()))
                : target == null && needsTarget(action)
                ? offline(server, by, request)
                : perform(server, admin, target, request);
        HeroesEvolved.LOGGER.info("[Admin] {} -> {} on {}: {}", by, action,
                target == null ? needsTarget(action) ? OfflinePlayers.name(server, request.target()) + " (offline)" : "-"
                        : target.getName().getString(), result);
        return result;
    }

    /** Who gets which of the new world's powers: kept with the world, not with the player, so it acts at once whether they are here or not. */
    public static final java.util.Set<AdminActionPayload.Action> CHOICES = java.util.EnumSet.of(
            AdminActionPayload.Action.NEW_POWER_SET, AdminActionPayload.Action.NEW_POWER_MARK,
            AdminActionPayload.Action.NEW_POWER_CLEAR, AdminActionPayload.Action.NEW_POWER_CLEAR_ALL);

    private static String choose(MinecraftServer server, AdminActionPayload request) {
        if (request.action() == AdminActionPayload.Action.NEW_POWER_CLEAR_ALL) return Choices.clearAll(server);
        UUID id = request.target();
        if (com.jayptucker.heroesevolved.worldwalking.Bearer.online(server, id) == null && !OfflinePlayers.known(server, id)) return "This server doesn't know that player.";
        return switch (request.action()) {
            case NEW_POWER_SET -> {
                ResourceLocation power = ResourceLocation.tryParse(request.argument().contains(":") ? request.argument() : HeroesEvolved.MOD_ID + ":" + request.argument());
                yield power == null ? "Unknown power: " + request.argument() : Choices.set(server, id, power);
            }
            case NEW_POWER_MARK -> Choices.mark(server, id, request.value() == 0 ? !com.jayptucker.heroesevolved.newpower.SleeperData.get(server).marked().containsKey(id) : request.value() == 1);
            default -> Choices.clear(server, id);
        };
    }

    private static boolean usesOperator(AdminActionPayload.Action action) {
        return action == AdminActionPayload.Action.TELEPORT_TO || action == AdminActionPayload.Action.BRING_HERE || action == AdminActionPayload.Action.OPEN_INVENTORY;
    }

    /**
     * Rows "Cancel all events" passes over: it stops what is running and never takes progress away. Until December 2026
     * it forgot the selected player's Journal objectives, drained their Eclipse armour and, through the End's row,
     * marked the End as never won and cleared its checkpoint even with no fight running (Sylar's Collection re-fight
     * needs it won); and it forgot the masts, the Director's defeat and the new world's countdown, whose rows cancel the
     * world's story, not a run. The prologue and raids are cancelled their own way below; the End and Noonday only while
     * they run. (The flare is cleared, and the held let go, only on purpose.)
     */
    static final java.util.Set<String> KEPT_BY_CANCEL_ALL = java.util.Set.of("prologue", "raid", "objectives", "eclipse_armour", "dragon", "dragon_moves", "inheritance", "flare", "hole", "turning", "meridian");

    /**
     * Menu actions that can wait for an offline player's login: they change what is saved with the player (power,
     * progress, build, flags, things in their pockets). Anything that needs them standing somewhere (travel, a
     * meltdown near them, a fight) cannot.
     */
    public static final java.util.Set<AdminActionPayload.Action> WAITS = java.util.EnumSet.of(
            AdminActionPayload.Action.GIVE_POWER, AdminActionPayload.Action.GIVE_DORMANT_POWER,
            AdminActionPayload.Action.REMOVE_POWER, AdminActionPayload.Action.AWAKEN,
            AdminActionPayload.Action.SET_LEVEL, AdminActionPayload.Action.ADD_MASTERY,
            AdminActionPayload.Action.RESET_PROGRESS, AdminActionPayload.Action.REFILL_ENERGY,
            AdminActionPayload.Action.TOGGLE_UNLIMITED_ENERGY, AdminActionPayload.Action.RESET_COOLDOWNS,
            AdminActionPayload.Action.FULL_HEAL, AdminActionPayload.Action.TOGGLE_GOD_MODE,
            AdminActionPayload.Action.SET_ATTENTION, AdminActionPayload.Action.RESET_GUIDANCE,
            AdminActionPayload.Action.GIVE_SURVIVOR_JOURNAL, AdminActionPayload.Action.GIVE_RADIO,
            AdminActionPayload.Action.SYLAR_TICKET, AdminActionPayload.Action.SYLAR_NEXT,
            AdminActionPayload.Action.SET_CLASS, AdminActionPayload.Action.RESPEC_SKILLS,
            AdminActionPayload.Action.RESET_LOADOUT, AdminActionPayload.Action.ADD_TRAINING,
            AdminActionPayload.Action.RESET_RANKS, AdminActionPayload.Action.TAKE_SKILL_POINTS,
            AdminActionPayload.Action.RESET_SKILL_TREE, AdminActionPayload.Action.MIMIC_SET_LEVEL,
            AdminActionPayload.Action.MIMIC_SET_RESET, AdminActionPayload.Action.MIMIC_SET_RESET_TREE,
            AdminActionPayload.Action.RESET_FORMULA, AdminActionPayload.Action.SHANTI_INFECT,
            AdminActionPayload.Action.SHANTI_CURE, AdminActionPayload.Action.SHANTI_WORSEN,
            AdminActionPayload.Action.ABSORPTION_RETURN, AdminActionPayload.Action.FRESH_DAY,
            AdminActionPayload.Action.COMPLETE_OBJECTIVE);

    /** An edit for a player who isn't online: queued for their login, done now if it needs no body, or refused. */
    private static String offline(MinecraftServer server, String by, AdminActionPayload request) {
        UUID id = request.target();
        AdminActionPayload.Action action = request.action();
        if (!OfflinePlayers.known(server, id)) return "That player is no longer online, and this server has no saved data for them.";
        String name = OfflinePlayers.name(server, id);
        if (action == AdminActionPayload.Action.REMOVE_FROM_TEAM)
            return com.jayptucker.heroesevolved.team.HeroTeams.kick(server, id)
                    ? "Took " + name + " off their team. Their allies are no longer spared." : name + " is not on a team.";
        String label = label(action, request.argument(), request.value());
        if (!WAITS.contains(action))
            return name + " is offline. \"" + label + "\" needs them in the world, so it can't wait for their login.";
        int value = request.value();
        String argument = request.argument();
        String note = "";
        switch (action) {
            case GIVE_POWER, GIVE_DORMANT_POWER -> {
                ResourceLocation power = ResourceLocation.tryParse(argument);
                if (power == null || !AbilityRegistry.ABILITIES.containsKey(power)) return "Unknown power: " + argument;
                value = value == 1 ? 1 : 0;
                List<String> others = PowerMove.names(server, power, id);
                if (!others.isEmpty())
                    note = " " + com.jayptucker.heroesevolved.reborn.Reborn.names(others) + (others.size() == 1 ? " has" : " have") + " that power now: "
                            + (value == 1 ? "they will share it." : "free it first, or it will be refused at login.");
            }
            case SET_CLASS -> {
                if (!com.jayptucker.heroesevolved.skills.SkillCatalog.ROLES.contains(argument)) return "Unknown class: " + argument;
            }
            case COMPLETE_OBJECTIVE -> {
                if (!argument.equals("all") && com.jayptucker.heroesevolved.journal.Objectives.find(argument) == null)
                    return "No objective called " + argument + ".";
            }
            case RESET_SKILL_TREE -> {
                argument = treeScope(argument);
                if (argument == null) return "Unknown power: " + request.argument() + ". Name a power, or \"all\".";
                value = value == 1 ? 1 : 0;
            }
            // The player's own power says how far it goes (setLevel); a new-world power goes on to 30.
            case SET_LEVEL -> value = Math.clamp(value, 1, PowerLevels.NEW_MAX);
            case MIMIC_SET_LEVEL, MIMIC_SET_RESET, MIMIC_SET_RESET_TREE -> {
                ResourceLocation power = ResourceLocation.tryParse(argument);
                if (power == null || !AbilityRegistry.ABILITIES.containsKey(power)) return "Unknown power: " + argument;
                value = Math.clamp(value, 1, PowerLevels.maxLevel(power.getPath()));
            }
            case ADD_MASTERY -> value = Math.clamp(value, 1, MAXIMUM_MASTERY_GRANT);
            case SET_ATTENTION -> value = Math.clamp(value, 0, 100);
            case TAKE_SKILL_POINTS -> {
                value = Math.clamp(value, -com.jayptucker.heroesevolved.progression.PowerJourney.MAX_TAKEN,
                        com.jayptucker.heroesevolved.progression.PowerJourney.MAX_TAKEN);
                if (value == 0) return "Take how many skill points?";
            }
            case TOGGLE_GOD_MODE, TOGGLE_UNLIMITED_ENERGY -> {
                // A flip waits as the state it flips to, read from what is saved and what is already waiting.
                if (value == 0) value = toggled(server, id, action) ? 2 : 1;
            }
            default -> { }
        }
        label = label(action, argument, value);
        var edit = OfflineEdits.action(action, argument, value, by, label);
        if (!OfflineEdits.get(server).queue(id, name, edit))
            return name + " already has " + OfflineEdits.MAX_PER_PLAYER + " edits waiting. Cancel some first.";
        int waiting = OfflineEdits.get(server).pending(id).size();
        return name + " is offline: \"" + label + "\" will apply when they join (" + waiting + " waiting)." + note;
    }

    /** Whether a toggle is on for an offline player, counting a change already waiting. */
    private static boolean toggled(MinecraftServer server, UUID id, AdminActionPayload.Action action) {
        for (var edit : OfflineEdits.get(server).pending(id))
            if (edit.action().equals(action.name())) return edit.value() == 1;
        return OfflinePlayers.read(server, id).map(body -> action == AdminActionPayload.Action.TOGGLE_GOD_MODE
                ? GodModeService.enabled(body) : PlayerEnergyService.hasUnlimitedEnergy(body)).orElse(false);
    }

    private static String cancelPending(MinecraftServer server, String by, UUID id, int index) {
        String name = OfflinePlayers.name(server, id);
        var dropped = OfflineEdits.get(server).cancel(id, index);
        if (dropped.isEmpty())
            return OfflinePlayers.online(server, id) ? name + " is online: their waiting edits were already applied." : "Nothing like that is waiting for " + name + ".";
        HeroesEvolved.LOGGER.info("[Admin] {} cancelled {} waiting edit(s) for {}", by, dropped.size(), name);
        return dropped.size() == 1 ? "Cancelled \"" + dropped.getFirst().label() + "\" for " + name + "."
                : "Cancelled all " + dropped.size() + " edits waiting for " + name + ".";
    }

    /** Applies a queued edit to a player who has just joined, through the same code as an online edit. */
    static String applyWaiting(ServerPlayer target, OfflineEdits.Edit edit) {
        AdminActionPayload.Action action;
        try { action = AdminActionPayload.Action.valueOf(edit.action()); }
        catch (IllegalArgumentException e) { return "no longer a menu action"; }
        if (!WAITS.contains(action)) return "can't be applied at login";
        return perform(target.getServer(), null, target, new AdminActionPayload(action, target.getUUID(), edit.argument(), edit.value()));
    }

    /** An objective's English title, for labels; its id if it has none. */
    private static String objectiveName(String id) {
        var objective = com.jayptucker.heroesevolved.journal.Objectives.find(id);
        return objective == null ? id : objective.title().getString();
    }

    /** What the menu calls an edit, for the waiting list and feedback. */
    public static String label(AdminActionPayload.Action action, String argument, int value) {
        return switch (action) {
            case GIVE_POWER -> "Give " + powerName(argument) + " (awake" + (value == 1 ? ", shared)" : ")");
            case GIVE_DORMANT_POWER -> "Give " + powerName(argument) + " (dormant" + (value == 1 ? ", shared)" : ")");
            case MOVE_POWER -> "Move their power";
            case OPEN_INVENTORY -> "Open inventory";
            case REMOVE_POWER -> "Remove power";
            case AWAKEN -> "Awaken";
            case SET_LEVEL -> "Set Level " + value;
            case ADD_MASTERY -> "+" + value + " Mastery";
            case FRESH_DAY -> "Fresh day of Mastery";
            case COMPLETE_OBJECTIVE -> argument.equals("all") ? "Complete every objective" : "Complete objective: " + objectiveName(argument);
            case RESET_PROGRESS -> "Reset progress";
            case REFILL_ENERGY -> "Refill stamina";
            case TOGGLE_UNLIMITED_ENERGY -> "Free stamina " + (value == 1 ? "on" : value == 2 ? "off" : "toggle");
            case TOGGLE_GOD_MODE -> "God mode " + (value == 1 ? "on" : value == 2 ? "off" : "toggle");
            case RESET_COOLDOWNS -> "Reset cooldowns";
            case FULL_HEAL -> "Full heal";
            case SET_ATTENTION -> "Company attention " + value;
            case RESET_GUIDANCE -> "Replay tips";
            case GIVE_SURVIVOR_JOURNAL -> "Give civilian journal";
            case GIVE_RADIO -> "Give tuned radio";
            case SYLAR_TICKET -> "Give Repair Ticket";
            case SYLAR_NEXT -> "Advance Sylar's story";
            case SET_CLASS -> "Class: " + (argument.isEmpty() ? "?" : argument.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + argument.substring(1));
            case RESPEC_SKILLS -> "Respec skills";
            case RESET_SKILL_TREE -> (argument.equals("all") ? "Reset every skill tree"
                    : "Reset " + (argument.isEmpty() ? "their power's" : powerName(argument)) + " skill tree")
                    + (value == 1 ? " and class" : ", keep class");
            case RESET_LOADOUT -> "Reset loadout";
            case ADD_TRAINING -> "+2 training points";
            case RESET_RANKS -> "Reset ranks";
            case TAKE_SKILL_POINTS -> value >= 0 ? "Take " + value + " skill point" + (value == 1 ? "" : "s")
                    : "Give back " + -value + " taken skill point" + (value == -1 ? "" : "s");
            case MIMIC_SET_LEVEL -> "Copied " + powerName(argument) + " to Set Level " + value;
            case MIMIC_SET_RESET -> "Reset copied " + powerName(argument) + " to Set Level 1";
            case MIMIC_SET_RESET_TREE -> "Reset copied " + powerName(argument) + "'s tree and class";
            case RESET_FORMULA -> "Reset Formula history";
            case SHANTI_INFECT -> "Give the Shanti strain";
            case SHANTI_CURE -> "Cure the Shanti strain";
            case SHANTI_WORSEN -> "Worsen the Shanti strain";
            case ABSORPTION_RETURN -> "Give back a taken power";
            case RESET_RELICS -> "Let the relics be found again";
            case NEW_POWER_SET -> "Set " + powerName(argument) + " for the new world";
            case STORY_GO -> "Go to " + (AdminStory.line(argument) == null ? argument : AdminStory.line(argument).title());
            case NEW_POWER_MARK -> value == 2 ? "Unmark as a priority player" : "Mark as a priority player";
            default -> action.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        };
    }

    private static String powerName(String power) {
        ResourceLocation id = ResourceLocation.tryParse(power);
        return id == null ? power : net.minecraft.network.chat.Component.translatable("ability." + id.getNamespace() + "." + id.getPath()).getString();
    }

    private static boolean needsTarget(AdminActionPayload.Action action) {
        return switch (action) {
            case START_ECLIPSE, STOP_ECLIPSE, ECLIPSE_TOTALITY, SYLAR_DISMISS, MELTDOWN_CANCEL, SKIP_TO_POD,
                    EVENT_START, EVENT_CANCEL, CANCEL_ALL_EVENTS, RESET_RELICS, NEW_POWER_CLEAR_ALL, STORY_GO, STORY_WAIT -> false;
            default -> true;
        };
    }

    /** The longest and shortest meltdown the menu starts, in seconds. */
    private static final int MELTDOWN_MIN = 5, MELTDOWN_MAX = 600;

    /** {@code admin} is null when a waiting edit is applied at login or a command runs from the console. */
    private static String perform(
            MinecraftServer server,
            ServerPlayer admin,
            ServerPlayer target,
            AdminActionPayload request
    ) {
        String name = target == null ? "" : target.getName().getString();
        return switch (request.action()) {
            // (Asked before this, whoever is here: see request.)
            case NEW_POWER_SET, NEW_POWER_MARK, NEW_POWER_CLEAR, NEW_POWER_CLEAR_ALL -> choose(server, request);
            case MOVE_POWER -> PowerMove.move(server, request.target(), OfflinePlayers.uuid(request.argument()));
            case STORY_GO -> AdminStory.go(server, admin, target, request.argument(), request.value());
            case STORY_WAIT -> AdminStory.waitFor(server, request.argument(), request.value() == 1);
            case EVENT_START -> AdminEvents.start(server, target, request.argument(), request.value());
            // (With nobody selected who is here, a cancel about one player would fall on everybody.)
            case EVENT_CANCEL -> target == null && AdminLayout.onePlayer(request.argument()) ? "Select an online player: that is about one player."
                    : AdminEvents.cancel(server, target, request.argument());
            case CANCEL_ALL_EVENTS -> {
                // Showings first: what they borrow (Odessa, the new End) isn't a story to end.
                com.jayptucker.heroesevolved.cutscene.Cutscenes.stopAll();
                for (var event : AdminEvents.describe(server, target))
                    if (!KEPT_BY_CANCEL_ALL.contains(event.id()) && !AdminEvents.setting(event.id()) && !AdminEvents.tool(event.id()))
                        // (For nobody in particular: every player's Super, combo and time field, not only the selected one's.)
                        AdminEvents.cancel(server, null, event.id());
                // A running End fight stops, but where it got to and whether the End was ever won stay.
                if (com.jayptucker.heroesevolved.endgame.EndBattle.active()) com.jayptucker.heroesevolved.endgame.EndBattle.reset(server, true);
                // So does Noonday's; the masts and the Director's defeat stay.
                com.jayptucker.heroesevolved.turning.NoonFight.stop();
                for (var player : List.copyOf(server.getPlayerList().getPlayers())) {
                    com.jayptucker.heroesevolved.intro.PowerIntroService.forget(player);
                    AdminEvents.cancel(server, player, "prologue");
                }
                AdminEvents.cancelAllRaids(server);
                com.jayptucker.heroesevolved.time.intro.TimeIntroService.shutdown(server);
                yield "Cancelled world events, queued incidents and active stories. Surviving mobs and existing world damage remain.";
            }
            case SET_ATTENTION -> {
                com.jayptucker.heroesevolved.company.CompanyAttention.set(target, Math.clamp(request.value(), 0, 100));
                yield "Set " + name + "'s Company attention to " + Math.clamp(request.value(), 0, 100) + ".";
            }
            case CANCEL_INTRO -> {
                com.jayptucker.heroesevolved.intro.PowerIntroService.forget(target);
                yield "Cancelled " + name + "'s awakening. A vision of Odessa is cancelled on the Story page.";
            }
            case RESET_GUIDANCE -> {
                target.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.GUIDANCE,
                        com.jayptucker.heroesevolved.guidance.GuidanceData.empty());
                com.jayptucker.heroesevolved.guidance.GuidanceService.sync(target);
                yield "Enabled tips and reset " + name + "'s field-note history. Notes wait for quiet play.";
            }
            case GIVE_SURVIVOR_JOURNAL -> {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chests/survivor_journals"));
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(target.serverLevel())
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, target.position())
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                var books = target.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
                for (var book : books) if (!target.getInventory().add(book)) target.drop(book, false);
                yield books.isEmpty() ? "No journal in the configured survivor loot table." : "Gave " + name + " a recovered civilian journal.";
            }
            case REMOVE_FROM_TEAM -> com.jayptucker.heroesevolved.team.HeroTeams.kick(target.getServer(), target.getUUID())
                    ? "Took " + name + " off their team. Their allies are no longer spared."
                    : name + " is not on a team.";
            case GIVE_POWER -> givePower(target, request.argument(), true, request.value() == 1);
            case GIVE_DORMANT_POWER -> givePower(target, request.argument(), false, request.value() == 1);
            case TOGGLE_GOD_MODE -> {
                boolean enabled = request.value() == 0 ? !GodModeService.enabled(target) : request.value() == 1;
                GodModeService.set(target, enabled);
                yield "God mode " + (enabled ? "enabled" : "disabled") + " for " + name + ".";
            }
            case BRING_HERE -> {
                if (admin == null) yield "That needs an operator in the world.";
                if (target == admin) yield "That's you.";
                target.teleportTo(admin.serverLevel(), admin.getX(), admin.getY(), admin.getZ(), admin.getYRot(), admin.getXRot());
                yield "Brought " + name + " here.";
            }
            case INCIDENT_AWAKENING -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.AWAKENING);
            case INCIDENT_RENEGADE -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.RENEGADE);
            case INCIDENT_GUARDIAN -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.GUARDIAN);
            case INCIDENT_MELTDOWN -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.MELTDOWN);
            case RAID_STOP -> AdminEvents.cancel(server, target, "raid");
            case REMOVE_POWER -> PlayerAbilityService.removeAssignedAbility(target)
                    ? "Removed " + name + "'s power."
                    : name + " has no power to remove.";
            case AWAKEN -> awaken(target);
            case SET_LEVEL -> setLevel(target, request.value());
            case ADD_MASTERY -> {
                int amount = Math.clamp(request.value(), 1, MAXIMUM_MASTERY_GRANT);
                MasteryService.grantMastery(target, amount);
                yield "Gave " + name + " " + amount + " Mastery.";
            }
            case COMPLETE_OBJECTIVE -> com.jayptucker.heroesevolved.journal.ObjectiveCommands.complete(target, request.argument());
            case FRESH_DAY -> {
                MasteryService.freshDay(target);
                yield "Gave " + name + " a fresh day: " + MasteryService.todayStatus(target) + ".";
            }
            case RESET_PROGRESS -> {
                target.setData(
                        com.jayptucker.heroesevolved.data.ModDataAttachments
                                .PLAYER_PROGRESSION.get(),
                        PlayerProgressionData.empty()
                );
                refill(target);
                yield "Reset " + name + " to Level 1.";
            }
            case REFILL_ENERGY -> {
                refill(target);
                yield "Refilled " + name + "'s energy.";
            }
            case TOGGLE_UNLIMITED_ENERGY -> {
                boolean enabled = request.value() == 0 ? !PlayerEnergyService.hasUnlimitedEnergy(target) : request.value() == 1;
                PlayerEnergyService.setUnlimitedEnergy(target, enabled);
                yield "Unlimited energy " + (enabled ? "enabled" : "disabled")
                        + " for " + name + ".";
            }
            case RESET_COOLDOWNS -> {
                CooldownService.clearAll(target);
                com.jayptucker.heroesevolved.relic.RelicMoves.rested(target);
                PlayerPowerSyncService.sync(target);
                yield "Reset all of " + name + "'s cooldowns.";
            }
            case FULL_HEAL -> {
                target.setHealth(target.getMaxHealth());
                target.getFoodData().setFoodLevel(20);
                target.getFoodData().setSaturation(20.0F);
                target.removeAllEffects();
                target.clearFire();
                yield "Fully healed " + name + ".";
            }
            case START_ECLIPSE -> EclipseService.start(server)
                    ? "Started an Eclipse."
                    : "An Eclipse is already active.";
            case STOP_ECLIPSE -> EclipseService.end(server)
                    ? "Stopped the Eclipse."
                    : "No Eclipse is active.";
            case ECLIPSE_TOTALITY -> EclipseService.beginTotality(server)
                    ? "Totality: every power falls silent."
                    : "It is already totality.";
            case SYLAR_TICKET -> {
                com.jayptucker.heroesevolved.story.sylar.RepairTicketItem.give(target);
                yield "A Repair Ticket is in " + name + "'s pocket.";
            }
            case SYLAR_NEXT -> com.jayptucker.heroesevolved.story.sylar.SylarStory.next(target);
            case SYLAR_FIGHT -> {
                var refused = CollectionArena.operatorRefusal(target);
                if (refused != null) yield refused.getString();
                yield CollectionArena.open(target, true) != null ? name + " is in the Collection. Gray & Sons is open." : "The Collection couldn't be opened.";
            }
            case SYLAR_DISMISS -> {
                boolean was = CollectionArena.open();
                CollectionArena.end(server, CollectionArena.Outcome.ABANDONED);
                yield was ? "Gray & Sons is closed; everyone is going home." : "No fight is on.";
            }
            case MELTDOWN_START -> {
                int seconds = Math.clamp(request.value(), MELTDOWN_MIN, MELTDOWN_MAX);
                yield VillagerMeltdown.startNear(target.serverLevel(), target.position(), seconds * 20) != null
                        ? "A villager near " + name + " has started to glow: " + seconds + " seconds."
                        : "No grown villager within " + VillagerMeltdown.NEAR + " blocks of " + name + ".";
            }
            case MELTDOWN_CANCEL -> AdminEvents.cancel(server, target, "meltdown");
            case RAID_START -> AdminEvents.start(server, target, "raid", 0);
            case GIVE_RADIO -> {
                var radio = EmergencyBand.radio();
                if (radio.isEmpty()) yield "The radio mod couldn't make a radio.";
                yield target.getInventory().add(radio)
                        ? "Gave " + name + " a walkie-talkie tuned to " + EmergencyBand.FREQUENCY + " FM."
                        : name + "'s inventory is full.";
            }
            case TELEPORT_TO -> {
                if (admin == null) yield "That needs an operator in the world.";
                if (target == admin) yield "That's you.";
                admin.teleportTo(target.serverLevel(), target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
                yield "Teleported to " + name + ".";
            }
            case OPEN_INVENTORY -> admin == null ? "That needs an operator in the world." : PlayerItemsMenu.open(admin, target);
            case SKIP_TO_POD -> switch (com.jayptucker.heroesevolved.story.prologue.PrologueService.toPods(server)) {
                case JUMPED -> "The Last Day skips ahead: everyone is sealed in their cryopods.";
                case QUEUED -> "The city is still being built: the Last Day will start at the cryopods.";
                case ALREADY -> "Everyone is already in their cryopods.";
                case NONE -> "No Last Day is playing. It starts when a new player joins.";
            };
            case SET_CLASS -> setClass(target, request.argument());
            // The old Respec button (and its waiting edits) is a reset of the power they hold that keeps the class.
            case RESPEC_SKILLS -> resetTree(target, "", false);
            case RESET_SKILL_TREE -> resetTree(target, request.argument(), request.value() == 1);
            case RESET_LOADOUT -> {
                boolean done = true;
                for (int key = 1; key <= com.jayptucker.heroesevolved.skills.Loadout.KEYS; key++)
                    done &= com.jayptucker.heroesevolved.skills.SkillTreeService.bind(target, key, null);
                com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
                yield done ? "Put " + name + "'s keys 1 to " + com.jayptucker.heroesevolved.skills.Loadout.KEYS + " back to their defaults." : name + " has no awake power to lay out.";
            }
            case ADD_TRAINING -> {
                if (PlayerAbilityService.getData(target).assignedPower().isEmpty()) yield name + " has no power to train.";
                com.jayptucker.heroesevolved.skills.SkillTreeService.awardTraining(target);
                yield "Gave " + name + " 2 training points (at most " + com.jayptucker.heroesevolved.skills.SkillTreeData.Build.MAX_TRAINING + " count).";
            }
            case RESET_RANKS -> {
                var power = PlayerAbilityService.getData(target).assignedPower().map(Map.Entry::getKey).orElse(null);
                if (power == null) yield name + " has no power to rank.";
                var journey = com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY;
                target.setData(journey, target.getData(journey).withoutUses(power.getPath()));
                com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
                yield "Every " + powerName(power.toString()) + " move of " + name + "'s is back to Rank I.";
            }
            case TAKE_SKILL_POINTS -> {
                var journey = com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY;
                int before = target.getData(journey).taken();
                target.setData(journey, target.getData(journey).take(request.value()));
                int now = target.getData(journey).taken();
                com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
                if (now == before) yield request.value() < 0 ? "No points were taken from " + name + "." : name + " already has the most points taken.";
                yield (now > before ? "Took " + (now - before) + " skill point" + (now - before == 1 ? "" : "s") + " from " + name
                        : "Gave " + name + " back " + (before - now) + " skill point" + (before - now == 1 ? "" : "s"))
                        + " (" + now + " taken in all). Learned skills stay; Respec refunds against the new total.";
            }
            case MIMIC_SET_LEVEL, MIMIC_SET_RESET, MIMIC_SET_RESET_TREE -> mimicSet(target, request.action(), request.argument(), request.value());
            case RESET_FORMULA -> {
                target.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.FORMULA_HISTORY,
                        com.jayptucker.heroesevolved.formula.FormulaHistory.NONE);
                yield "Cleared " + name + "'s Formula history: no tolerance, no wait, and their blood order starts again.";
            }
            case SHANTI_INFECT -> com.jayptucker.heroesevolved.formula.ShantiService.infect(target, null)
                    ? name + " caught the Shanti strain. " + com.jayptucker.heroesevolved.formula.ShantiService.describe(target)
                    : com.jayptucker.heroesevolved.formula.ShantiService.infected(target) ? name + " already carries the Shanti strain."
                    : name + " can't catch it now (creative, spectating, protected by a cure, or the strain is switched off).";
            case SHANTI_CURE -> com.jayptucker.heroesevolved.formula.ShantiService.cure(target)
                    ? "Cured " + name + " of the Shanti strain; everything they had answers again."
                    : name + " wasn't infected; the cure's protection was given anyway.";
            case SHANTI_WORSEN -> {
                if (!com.jayptucker.heroesevolved.formula.ShantiService.infected(target)) yield name + " doesn't carry the Shanti strain.";
                var stage = com.jayptucker.heroesevolved.formula.ShantiService.worsen(target);
                yield stage == com.jayptucker.heroesevolved.formula.ShantiService.Stage.NONE
                        ? "The strain ran its course in " + name + (PlayerAbilityService.getData(target).assignedPower().isEmpty() ? ": no power left in them." : ".")
                        : name + "'s strain is now at " + stage.name().toLowerCase(java.util.Locale.ROOT) + ".";
            }
            case ABSORPTION_RETURN -> {
                var hold = com.jayptucker.heroesevolved.absorption.AbsorptionService.hold(target);
                if (hold != null) {
                    com.jayptucker.heroesevolved.absorption.AbsorptionService.letGo(target, "let_go");
                    yield name + " let go of " + hold.power().getPath() + (hold.person() ? "; it went back to " + hold.name() + "." : "; a creature's gift has nowhere to go.");
                }
                yield com.jayptucker.heroesevolved.absorption.AbsorptionService.returnTo(target)
                        ? name + "'s power came back to them." : name + " holds nothing, and nobody holds theirs.";
            }
            case RESET_RELICS -> {
                boolean sword = com.jayptucker.heroesevolved.item.Relics.reset(server, com.jayptucker.heroesevolved.item.Relics.Relic.HIRO_SWORD);
                boolean necklace = com.jayptucker.heroesevolved.item.Relics.reset(server, com.jayptucker.heroesevolved.item.Relics.Relic.HAITIAN_NECKLACE);
                boolean compass = com.jayptucker.heroesevolved.item.Relics.reset(server, com.jayptucker.heroesevolved.item.Relics.Relic.SHIPS_COMPASS);
                boolean lens = com.jayptucker.heroesevolved.item.Relics.reset(server, com.jayptucker.heroesevolved.item.Relics.Relic.LIGHTHOUSE_LENS);
                boolean lamp = com.jayptucker.heroesevolved.item.Relics.reset(server, com.jayptucker.heroesevolved.item.Relics.Relic.RED_SIGNAL_LAMP);
                yield sword || necklace || compass || lens || lamp ? "Hiro's sword, the Haitian's necklace, the Ship's Compass, the Lighthouse Lens and the Red Signal Lamp can be found again (any already out are still out there)."
                        : "No relic had come out yet.";
            }
            case OPEN, REFRESH, CANCEL_PENDING -> "";
        };
    }

    /**
     * The console's controls for an empath's copied set ({@code mimicry/MimicSets}): put it at a Set Level, take it back
     * to 1, or refund its tree and class. Works on any power they have a set of, carried or not.
     */
    private static String mimicSet(ServerPlayer target, AdminActionPayload.Action action, String argument, int value) {
        String name = target.getName().getString();
        ResourceLocation power = ResourceLocation.tryParse(argument);
        if (power == null || !AbilityRegistry.ABILITIES.containsKey(power)) return "Unknown power: " + argument;
        boolean has = com.jayptucker.heroesevolved.mimicry.MimicSets.data(target).find(power).isPresent();
        String set = name + "'s copied " + powerName(power.toString());
        return switch (action) {
            case MIMIC_SET_LEVEL -> {
                int level = Math.clamp(value, 1, PowerLevels.maxLevel(power.getPath()));
                com.jayptucker.heroesevolved.mimicry.MimicSets.setLevel(target, power, level);
                int shown = com.jayptucker.heroesevolved.mimicry.MimicSets.level(target, power);
                yield set + " is at Set Level " + level + (shown < level ? " (it shows " + shown + " until their own Power Level reaches it)." : ".");
            }
            case MIMIC_SET_RESET -> has && com.jayptucker.heroesevolved.mimicry.MimicSets.reset(target, power)
                    ? set + " is back to Set Level 1: tree and class cleared." : name + " has no copied " + powerName(power.toString()) + ".";
            default -> has && com.jayptucker.heroesevolved.mimicry.MimicSets.resetTree(target, power)
                    ? set + "'s tree and class are refunded; its Set Level stays." : name + " has no copied " + powerName(power.toString()) + ".";
        };
    }

    /** An empath's copied sets for the console, carried ones first. Read only. */
    public static List<AdminStatePayload.MimicSet> mimicSets(ServerPlayer player) {
        var data = com.jayptucker.heroesevolved.mimicry.MimicSets.data(player);
        var carried = player.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.MIMIC_MEMORY).powers();
        int own = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(player);
        List<AdminStatePayload.MimicSet> out = new java.util.ArrayList<>();
        List<ResourceLocation> powers = new java.util.ArrayList<>(com.jayptucker.heroesevolved.mimicry.MimicSets.known(player));
        powers.sort(java.util.Comparator.comparing((ResourceLocation p) -> !carried.contains(p)).thenComparing(ResourceLocation::toString));
        for (ResourceLocation power : powers) {
            var entry = data.entry(power);
            int level = com.jayptucker.heroesevolved.mimicry.MimicSets.levelFor(entry.mastery(), own);
            var build = entry.build();
            String role = com.jayptucker.heroesevolved.skills.SkillCatalog.chosenStyle(power.getPath(), build)
                    .map(node -> node.role().substring(0, 1).toUpperCase(java.util.Locale.ROOT) + node.role().substring(1)).orElse("");
            out.add(new AdminStatePayload.MimicSet(power.toString(), carried.contains(power), level, entry.mastery(),
                    level >= PowerLevels.MAX ? 0 : com.jayptucker.heroesevolved.mimicry.MimicSets.threshold(level + 1),
                    com.jayptucker.heroesevolved.skills.SkillCatalog.spent(power.getPath(), build),
                    com.jayptucker.heroesevolved.mimicry.MimicSets.points(level), role));
        }
        return out;
    }

    private static String givePower(ServerPlayer target, String powerName, boolean awake, boolean both) {
        ResourceLocation powerId = ResourceLocation.tryParse(powerName);
        if (powerId == null || !AbilityRegistry.ABILITIES.containsKey(powerId)) {
            return "Unknown power: " + powerName;
        }
        return PowerMove.give(target, powerId, awake, both);
    }

    /** Who has each power, here or not, for the menu. */
    private static List<AdminStatePayload.Holder> holders(MinecraftServer server) {
        List<AdminStatePayload.Holder> out = new java.util.ArrayList<>();
        for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet()) for (UUID id : PowerMove.holders(server, power))
            if (out.size() < 1024) out.add(new AdminStatePayload.Holder(power.toString(), id, PowerMove.name(server, id), com.jayptucker.heroesevolved.worldwalking.Bearer.online(server, id) != null));
        return out;
    }

    /**
     * "all", "" (the power they hold) or a known power's id ("pyrokinesis" gets our namespace); null if unknown. One
     * question for the menu, the command and a queued edit.
     */
    public static String treeScope(String argument) {
        String text = argument == null ? "" : argument.trim().toLowerCase(java.util.Locale.ROOT);
        if (text.isEmpty() || text.equals("all")) return text;
        ResourceLocation id = ResourceLocation.tryParse(text.contains(":") ? text : HeroesEvolved.MOD_ID + ":" + text);
        return id != null && AbilityRegistry.ABILITIES.containsKey(id) ? id.toString() : null;
    }

    /**
     * The console's skill tree reset: {@link com.jayptucker.heroesevolved.skills.SkillTreeService#reset} on one tree
     * or every one, with no combat wait (an operator decides). Earned points stay; the keys go back to their defaults.
     */
    private static String resetTree(ServerPlayer target, String scope, boolean clearClass) {
        String name = target.getName().getString();
        String which = treeScope(scope);
        if (which == null) return "Unknown power: " + scope + ". Name a power, or \"all\".";
        com.jayptucker.heroesevolved.skills.SkillTreeService.Reset done;
        String what;
        if (which.equals("all")) {
            done = com.jayptucker.heroesevolved.skills.SkillTreeService.resetAll(target, !clearClass);
            what = "skill trees, all of them";
        } else {
            ResourceLocation power = which.isEmpty()
                    ? PlayerAbilityService.getData(target).assignedPower().map(Map.Entry::getKey).orElse(null)
                    : ResourceLocation.parse(which);
            if (power == null) return name + " has no power, so no skill tree to reset.";
            done = com.jayptucker.heroesevolved.skills.SkillTreeService.reset(target, power, !clearClass);
            what = powerName(power.toString()) + " skill tree";
        }
        com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
        if (done.nodes() == 0) return "Nothing to reset in " + name + "'s " + what + ": no skills learned" + (clearClass ? " and no class." : ".");
        return "Reset " + name + "'s " + what + ": " + done.nodes() + " node" + (done.nodes() == 1 ? "" : "s") + " unlearned, "
                + done.points() + " point" + (done.points() == 1 ? "" : "s") + " back to spend; keys back to defaults; class "
                + (clearClass ? "cleared." : "kept.");
    }

    /** Chooses the class whose Super has this role, as the Build page's CHOOSE does (free; out of combat to switch). */
    private static String setClass(ServerPlayer target, String role) {
        String name = target.getName().getString();
        var power = PlayerAbilityService.getData(target).assignedPower().filter(e -> e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
        if (power == null) return name + " has no awake power, so no class.";
        var node = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power.getPath()).stream().filter(n -> n.role().equals(role)).findFirst().orElse(null);
        if (node == null) return powerName(power.toString()) + " has no " + role + " class.";
        var build = com.jayptucker.heroesevolved.skills.SkillTreeService.build(target, power);
        if (build.learned().contains(node.id())) return name + " is already " + role + ".";
        boolean done = com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(target, node.id());
        com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
        return done ? name + "'s class is now " + role + " (" + node.name() + ")."
                : name + " can't take that class yet: Level " + node.opensAt() + " and ten seconds out of combat are needed.";
    }

    private static String awaken(ServerPlayer target) {
        Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment =
                PlayerAbilityService.getData(target).assignedPower();
        String name = target.getName().getString();
        if (assignment.isEmpty()) {
            return name + " has no power to awaken.";
        }
        if (!PlayerAbilityService.unlockAbility(target, assignment.get().getKey())) {
            return name + "'s power is already awake.";
        }

        // Play the power's dramatic first-awakening reaction too.
        Ability ability = AbilityRegistry.ABILITIES.get(assignment.get().getKey());
        if (ability != null) {
            ability.onAwaken(new AbilityUseContext(
                    target,
                    assignment.get().getKey(),
                    PlayerProgressionService.getLevel(target),
                    false
            ));
        }
        return "Awakened " + name + "'s power.";
    }

    private static String setLevel(ServerPlayer target, int requestedLevel) {
        int level = Math.clamp(requestedLevel, 1, PlayerProgressionService.maxLevel(target));
        int before = PlayerProgressionService.getPowerLevel(target);
        PlayerProgressionService.setPowerLevel(target, level);
        if (level > before) {
            MasteryService.celebrateLevelUp(target, before, level);
        } else {
            refill(target);
        }
        com.jayptucker.heroesevolved.skills.SkillTreeService.sync(target);
        PlayerPowerSyncService.sync(target);
        return "Set " + target.getName().getString() + " to Level " + level + ".";
    }

    static void refill(ServerPlayer target) {
        PlayerEnergyService.restore(
                target, PlayerEnergyService.getMaximumEnergy(target)
        );
        PlayerPowerSyncService.sync(target);
    }

    private static void sendState(ServerPlayer admin, boolean openScreen, UUID selected, String feedback) {
        if (!isAdmin(admin)) return;
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return;
        }
        PacketDistributor.sendToPlayer(admin, state(admin, openScreen, selected, feedback));
    }

    /** Everything the menu shows; public for tests, which read it without a client. */
    public static AdminStatePayload state(ServerPlayer admin, boolean openScreen, UUID selected, String feedback) {
        return state(admin, openScreen, selected, feedback, AdminStatePayload.Ask.NONE);
    }

    private static AdminStatePayload state(ServerPlayer admin, boolean openScreen, UUID selected, String feedback, AdminStatePayload.Ask ask) {
        MinecraftServer server = admin.getServer();
        ServerPlayer target = selected == null ? null : server.getPlayerList().getPlayer(selected);
        int maximumLevel = target == null ? PowerLevels.maxLevel() : PlayerProgressionService.maxLevel(target);
        List<String> powers = AbilityRegistry.ABILITIES.keySet().stream()
                .map(ResourceLocation::toString)
                .sorted()
                .toList();
        List<AdminStatePayload.PlayerEntry> players = new java.util.ArrayList<>(server.getPlayerList()
                .getPlayers().stream()
                // The admin is listed first: managing yourself is most common.
                .sorted(Comparator.comparing((ServerPlayer player) ->
                                !player.getUUID().equals(admin.getUUID()))
                        .thenComparing(player -> player.getName().getString()))
                .map(player -> describe(player, maximumLevel, true).with(Choices.view(server, player.getUUID())))
                .toList());
        // Then players who are offline: read in full only when selected (their saved file), named otherwise.
        String filter = FILTERS.getOrDefault(admin.getUUID(), "");
        var offline = new java.util.ArrayList<>(OfflinePlayers.list(server, filter));
        if (selected != null && target == null && !offline.contains(selected) && OfflinePlayers.known(server, selected)) offline.addFirst(selected);
        for (UUID id : offline) players.add(offline(server, id, id.equals(selected), maximumLevel).with(Choices.view(server, id)));

        return new AdminStatePayload(
                openScreen,
                EclipseService.isActive(server),
                maximumLevel,
                powers,
                players,
                world(server),
                AdminEvents.describe(server, target),
                AdminEvents.diagnostics(server, target),
                feedback,
                AdminCommands.describe(admin),
                AdminStory.describe(server, selected == null ? admin.getUUID() : selected, target, ask),
                holders(server)
        );
    }

    /** An offline player's entry: their saved state through the same {@link #describe}, plus what is waiting. */
    private static AdminStatePayload.PlayerEntry offline(MinecraftServer server, UUID id, boolean read, int maximumLevel) {
        var pending = OfflineEdits.get(server).pending(id).stream().map(edit -> edit.label() + "  (" + edit.by() + ")").toList();
        String seen = OfflinePlayers.lastSeen(server, id);
        var body = read ? OfflinePlayers.read(server, id) : Optional.<ServerPlayer>empty();
        if (body.isPresent()) {
            var saved = describe(body.get(), maximumLevel, false);
            return saved.offline(OfflinePlayers.name(server, id), seen + "  |  last at " + body.get().getBlockX() + ", "
                    + body.get().getBlockY() + ", " + body.get().getBlockZ(), pending);
        }
        return new AdminStatePayload.PlayerEntry(id, OfflinePlayers.name(server, id), "", false, 0, 0, 0, 0, 0,
                false, false, seen, "", "", false, read ? "No saved data: edits apply at their first login." : "", pending, List.of(), List.of());
    }

    /** One line on each event, for the menu. */
    private static AdminStatePayload.World world(MinecraftServer server) {
        int flags = 0;
        if (EclipseService.isActive(server)) flags |= AdminStatePayload.World.ECLIPSE;
        if (EclipseService.isTotality(server)) flags |= AdminStatePayload.World.TOTALITY;

        if (CollectionArena.sylar() != null) flags |= AdminStatePayload.World.SYLAR;
        String sylar = SylarCommands.status(server);

        if (!VillagerMeltdown.all().isEmpty()) flags |= AdminStatePayload.World.MELTDOWN;
        if (com.jayptucker.heroesevolved.story.prologue.PrologueService.podsAhead()) flags |= AdminStatePayload.World.LAST_DAY;
        String village = VillagerMeltdown.describe() + " Queued incidents: " + com.jayptucker.heroesevolved.village.VillageIncidents.pending() + ".";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            var raid = p.serverLevel().getRaidAt(p.blockPosition());
            if (raid != null && raid.isActive()) {
                flags |= AdminStatePayload.World.RAID;
                village += " Raid on " + p.getName().getString() + "'s village (wave " + raid.getGroupsSpawned() + ").";
                break;
            }
        }

        String radio;
        if (EmergencyBand.onAir()) {
            flags |= AdminStatePayload.World.ON_AIR;
            int calls = EmergencyBand.calls();
            radio = EmergencyBand.FREQUENCY + " FM on air: " + (calls == 0 ? "quiet." : calls + (calls == 1 ? " call." : " calls."));
        } else radio = "Radio mod not answering: calls go out as subtitles only.";

        return new AdminStatePayload.World(EclipseService.describe(server).getString(), sylar, village, radio, flags);
    }

    private static AdminStatePayload.PlayerEntry describe(
            ServerPlayer player,
            int maximumLevel,
            boolean online
    ) {
        Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment =
                PlayerAbilityService.getData(player).assignedPower();
        int level = PlayerProgressionService.getPowerLevel(player);
        long mastery = PlayerProgressionService.getData(player).mastery();
        long next = level >= PlayerProgressionService.maxLevel(player)
                ? mastery
                : PowerLevels.masteryFor(level + 1);

        return new AdminStatePayload.PlayerEntry(
                player.getUUID(),
                player.getName().getString(),
                assignment.map(entry -> entry.getKey().toString()).orElse(""),
                assignment.map(entry -> entry.getValue().isUnlocked()).orElse(false),
                level,
                mastery,
                next,
                PlayerEnergyService.getEnergy(player),
                PlayerEnergyService.getMaximumEnergy(player),
                PlayerEnergyService.hasUnlimitedEnergy(player),
                GodModeService.enabled(player),
                player.level().dimension().location().getPath().replace('_', ' ') + "  "
                        + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ()
                        // Away from the keys: no story or world event starts for them (events/Afk, Trello #237).
                        + (com.jayptucker.heroesevolved.events.Afk.away(player) ? "  (away: no events start for them)" : ""),
                story(player),
                team(player),
                online,
                build(player, assignment),
                List.of(),
                online ? OfflineEdits.applied(player.getUUID()) : List.of(),
                trees(player, assignment),
                mimicSets(player),
                MasteryService.todayStatus(player),
                com.jayptucker.heroesevolved.journal.Objectives.ALL.stream().map(com.jayptucker.heroesevolved.journal.Objectives.Objective::id)
                        .filter(com.jayptucker.heroesevolved.journal.Objectives.progress(player).done()::contains).toList()
        );
    }

    /**
     * Each skill tree they have: the power they hold first (awake or not), then any other power's saved tree with
     * something learned. Read without rewriting another power's save, so describing never changes a build.
     */
    public static List<AdminStatePayload.Tree> trees(ServerPlayer player, Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment) {
        var saved = player.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.SKILL_TREES);
        var journey = player.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY);
        List<AdminStatePayload.Tree> trees = new java.util.ArrayList<>();
        ResourceLocation held = assignment.map(Map.Entry::getKey).orElse(null);
        java.util.Set<String> powers = new java.util.LinkedHashSet<>();
        if (held != null) powers.add(held.toString());
        saved.powers().entrySet().stream().filter(e -> !e.getValue().learned().isEmpty()).map(Map.Entry::getKey).sorted().forEach(powers::add);
        for (String id : powers) {
            ResourceLocation power = ResourceLocation.tryParse(id);
            if (power == null) continue;
            boolean holds = power.equals(held);
            var build = holds && assignment.get().getValue().isUnlocked()
                    ? com.jayptucker.heroesevolved.skills.SkillTreeService.build(player, power) : saved.build(id);
            String path = power.getPath();
            String role = com.jayptucker.heroesevolved.skills.SkillCatalog.chosenStyle(path, build)
                    .map(node -> node.role().substring(0, 1).toUpperCase(java.util.Locale.ROOT) + node.role().substring(1)).orElse("");
            List<String> learned = build.learned().stream().sorted()
                    .map(node -> com.jayptucker.heroesevolved.skills.SkillCatalog.find(path, node).orElse(null))
                    .filter(node -> node != null && !node.style() && !node.innate()).map(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::name)
                    .limit(64).toList();
            int levels = PowerLevels.points(build.highestLevel());
            int training = Math.min(build.training(), com.jayptucker.heroesevolved.skills.SkillTreeData.Build.MAX_TRAINING);
            int spent = com.jayptucker.heroesevolved.skills.SkillCatalog.spent(path, build);
            int free = com.jayptucker.heroesevolved.skills.SkillCatalog.available(path, build,
                    com.jayptucker.heroesevolved.skills.SkillTreeService.storyPoints(player));
            trees.add(new AdminStatePayload.Tree(id, holds, role, levels, training, journey.storyPoints(), journey.bossPoints(), journey.taken(),
                    spent, free, learned));
        }
        return trees;
    }

    /** Their class, skills and points, one line for the player panel. */
    private static String build(ServerPlayer player, Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment) {
        if (assignment.isEmpty()) return "";
        var power = assignment.get().getKey();
        if (!assignment.get().getValue().isUnlocked()) return "No class until the power wakes.";
        var build = com.jayptucker.heroesevolved.skills.SkillTreeService.build(player, power);
        String role = com.jayptucker.heroesevolved.skills.SkillCatalog.chosenStyle(power.getPath(), build)
                .map(node -> node.role().substring(0, 1).toUpperCase(java.util.Locale.ROOT) + node.role().substring(1) + " (" + node.name() + ")")
                .orElse("none");
        int skills = (int) build.learned().stream().filter(id -> com.jayptucker.heroesevolved.skills.SkillCatalog.find(power.getPath(), id)
                .map(node -> !node.style()).orElse(false)).count();
        int free = com.jayptucker.heroesevolved.skills.SkillCatalog.available(power.getPath(), build,
                com.jayptucker.heroesevolved.skills.SkillTreeService.storyPoints(player));
        int taken = player.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY).taken();
        return "Class " + role + "  |  " + skills + " skill" + (skills == 1 ? "" : "s") + ", " + free + " point" + (free == 1 ? "" : "s") + " free"
                + (taken > 0 ? ", " + taken + " taken" : "");
    }

    /** Their hero team, short enough for the player panel. */
    private static String team(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return "";
        var team = com.jayptucker.heroesevolved.team.HeroTeams.teamOf(server, player.getUUID());
        if (team == null) return "";
        String name = team.name().length() > 40 ? team.name().substring(0, 40) : team.name();
        return name + " (" + team.members().size() + (team.friendlyFire() ? ", PvP on" : "") + ")";
    }

    /** Where Sylar's story stands with them. */
    private static String story(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return "";
        SylarData data = SylarData.get(server);
        int wins = data.wins(player.getUUID());
        String[] stages = {"asleep", "awake in Level 5", "out of his cell", "beaten"};
        SylarData.Stalk s = data.stalkOrNull(player.getUUID());
        return "Sylar: " + stages[Math.clamp(data.stage(), 0, 3)] + (data.listed().containsKey(player.getUUID()) ? ", on his list" : "")
                + (s == null ? "" : ", seen " + s.sightings + "x (spotted " + s.spotted + ")" + (s.duelWon ? ", duel won" : s.losses > 0 ? ", duel lost " + s.losses + "x" : ""))
                + (wins > 0 ? ", Collection won " + wins + "x" : "") + formula(player) + shanti(player) + absorption(player);
    }

    /** "; Absorption: holds pyrokinesis (from Alex)." or whose hand theirs is in, or nothing. */
    static String absorption(ServerPlayer player) {
        String line = com.jayptucker.heroesevolved.absorption.AbsorptionService.describe(player);
        return line.endsWith("nothing held.") ? "" : "; " + line;
    }

    /** "; Shanti strain: fever, 2.0 min in (...)", or nothing for a body it has never touched. */
    static String shanti(ServerPlayer player) {
        var state = com.jayptucker.heroesevolved.formula.ShantiService.state(player);
        if (!state.infected() && !com.jayptucker.heroesevolved.formula.ShantiService.immune(player)) return "";
        return "; " + com.jayptucker.heroesevolved.formula.ShantiService.describe(player);
    }

    /** "; Formula: 1 awakening, shared, next dose in 6 h", or nothing for a body the Formula never touched. */
    static String formula(ServerPlayer player) {
        var history = com.jayptucker.heroesevolved.formula.FormulaService.history(player);
        if (history.lastDose() < 0 && history.awakenings() == 0) return "";
        long wait = com.jayptucker.heroesevolved.formula.FormulaService.waitLeft(player);
        boolean shared = PlayerAbilityService.getData(player).assignedPower()
                .map(entry -> com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(player.getServer()).shares(entry.getKey(), player.getUUID()))
                .orElse(false);
        return "; Formula: " + history.awakenings() + " awakening" + (history.awakenings() == 1 ? "" : "s")
                + (shared ? ", shared power" : "") + (wait > 0 ? ", next dose in " + (wait + 999) / 1000 + " h" : "");
    }
}
