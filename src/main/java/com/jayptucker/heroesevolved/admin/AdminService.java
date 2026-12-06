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

    public static void open(ServerPlayer admin) {
        sendState(admin, true, admin, "");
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
            sendState(admin, action == AdminActionPayload.Action.OPEN,
                    server.getPlayerList().getPlayer(request.target()), "");
            return;
        }

        ServerPlayer target = server.getPlayerList().getPlayer(request.target());
        String result = target == null && needsTarget(action)
                ? "That player is no longer online."
                : perform(admin, target, request);

        HeroesEvolved.LOGGER.info("[Admin] {} -> {} on {}: {}",
                admin.getName().getString(), action,
                target == null ? "-" : target.getName().getString(), result);
        sendState(admin, false, target, result);
    }

    private static boolean needsTarget(AdminActionPayload.Action action) {
        return switch (action) {
            case START_ECLIPSE, STOP_ECLIPSE, ECLIPSE_TOTALITY, SYLAR_DISMISS, MELTDOWN_CANCEL, SKIP_TO_POD,
                    EVENT_START, EVENT_CANCEL, CANCEL_ALL_EVENTS -> false;
            default -> true;
        };
    }

    /** The longest and shortest meltdown the menu starts, in seconds. */
    private static final int MELTDOWN_MIN = 5, MELTDOWN_MAX = 600;

    private static String perform(
            ServerPlayer admin,
            ServerPlayer target,
            AdminActionPayload request
    ) {
        String name = target == null ? "" : target.getName().getString();
        return switch (request.action()) {
            case EVENT_START -> AdminEvents.start(admin.getServer(), target, request.argument(), request.value());
            case EVENT_CANCEL -> AdminEvents.cancel(admin.getServer(), target, request.argument());
            case CANCEL_ALL_EVENTS -> {
                for (var event : AdminEvents.describe(admin.getServer(), target))
                    if (!event.id().equals("prologue") && !event.id().equals("raid") && !AdminEvents.setting(event.id()))
                        AdminEvents.cancel(admin.getServer(), target, event.id());
                for (var player : List.copyOf(admin.getServer().getPlayerList().getPlayers())) {
                    com.jayptucker.heroesevolved.expansion.FacilityService.leave(player);
                    com.jayptucker.heroesevolved.intro.PowerIntroService.forget(player);
                    AdminEvents.cancel(admin.getServer(), player, "prologue");
                }
                AdminEvents.cancelAllRaids(admin.getServer());
                com.jayptucker.heroesevolved.story.future.FutureWarning.cancelAll(admin.getServer());
                com.jayptucker.heroesevolved.time.intro.TimeIntroService.shutdown(admin.getServer());
                yield "Cancelled world events, queued incidents and active stories. Surviving mobs and existing world damage remain.";
            }
            case SET_ATTENTION -> {
                com.jayptucker.heroesevolved.company.CompanyAttention.set(target, Math.clamp(request.value(), 0, 100));
                yield "Set " + name + "'s Company attention to " + Math.clamp(request.value(), 0, 100) + ".";
            }
            case CANCEL_INTRO -> {
                com.jayptucker.heroesevolved.intro.PowerIntroService.forget(target);
                yield "Cancelled " + name + "'s awakening. Time visions have their own Story controls.";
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
            case GIVE_POWER -> givePower(target, request.argument(), false);
            case GIVE_DORMANT_POWER -> givePower(target, request.argument(), true);
            case TOGGLE_GOD_MODE -> {
                boolean enabled = !GodModeService.enabled(target);
                GodModeService.set(target, enabled);
                yield "God mode " + (enabled ? "enabled" : "disabled") + " for " + name + ".";
            }
            case BRING_HERE -> {
                if (target == admin) yield "That's you.";
                target.teleportTo(admin.serverLevel(), admin.getX(), admin.getY(), admin.getZ(), admin.getYRot(), admin.getXRot());
                yield "Brought " + name + " here.";
            }
            case INCIDENT_AWAKENING -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.AWAKENING);
            case INCIDENT_RENEGADE -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.RENEGADE);
            case INCIDENT_GUARDIAN -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.GUARDIAN);
            case INCIDENT_MELTDOWN -> AdminEvents.incident(target, com.jayptucker.heroesevolved.village.VillageIncidents.Kind.MELTDOWN);
            case RAID_STOP -> AdminEvents.cancel(admin.getServer(), target, "raid");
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
                boolean enabled = !PlayerEnergyService.hasUnlimitedEnergy(target);
                PlayerEnergyService.setUnlimitedEnergy(target, enabled);
                yield "Unlimited energy " + (enabled ? "enabled" : "disabled")
                        + " for " + name + ".";
            }
            case RESET_COOLDOWNS -> {
                CooldownService.clearAll(target);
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
            case START_ECLIPSE -> EclipseService.start(admin.getServer())
                    ? "Started an Eclipse."
                    : "An Eclipse is already active.";
            case STOP_ECLIPSE -> EclipseService.end(admin.getServer())
                    ? "Stopped the Eclipse."
                    : "No Eclipse is active.";
            case ECLIPSE_TOTALITY -> EclipseService.beginTotality(admin.getServer())
                    ? "Totality: every power falls silent."
                    : "It is already totality.";
            case SYLAR_TICKET -> {
                com.jayptucker.heroesevolved.story.sylar.RepairTicketItem.give(target);
                yield "A Repair Ticket is in " + name + "'s pocket.";
            }
            case SYLAR_NEXT -> com.jayptucker.heroesevolved.story.sylar.SylarStory.next(target);
            case SYLAR_FIGHT -> {
                var refused = CollectionArena.refusal(target);
                if (refused != null) yield refused.getString();
                yield CollectionArena.open(target) != null ? name + " is in the Collection. Gray & Sons is open." : "The Collection couldn't be opened.";
            }
            case SYLAR_DISMISS -> {
                boolean was = CollectionArena.open();
                CollectionArena.end(admin.getServer(), CollectionArena.Outcome.ABANDONED);
                yield was ? "Gray & Sons is closed; everyone is going home." : "No fight is on.";
            }
            case MELTDOWN_START -> {
                int seconds = Math.clamp(request.value(), MELTDOWN_MIN, MELTDOWN_MAX);
                yield VillagerMeltdown.startNear(target.serverLevel(), target.position(), seconds * 20) != null
                        ? "A villager near " + name + " has started to glow: " + seconds + " seconds."
                        : "No grown villager within " + VillagerMeltdown.NEAR + " blocks of " + name + ".";
            }
            case MELTDOWN_CANCEL -> AdminEvents.cancel(admin.getServer(), target, "meltdown");
            case RAID_START -> AdminEvents.start(admin.getServer(), target, "raid", 0);
            case GIVE_RADIO -> {
                var radio = EmergencyBand.radio();
                if (radio.isEmpty()) yield "The radio mod couldn't make a radio.";
                yield target.getInventory().add(radio)
                        ? "Gave " + name + " a walkie-talkie tuned to " + EmergencyBand.FREQUENCY + " FM."
                        : name + "'s inventory is full.";
            }
            case TELEPORT_TO -> {
                if (target == admin) yield "That's you.";
                admin.teleportTo(target.serverLevel(), target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
                yield "Teleported to " + name + ".";
            }
            case SKIP_TO_POD -> switch (com.jayptucker.heroesevolved.story.prologue.PrologueService.toPods(admin.getServer())) {
                case JUMPED -> "The Last Day skips ahead: everyone is sealed in their cryopods.";
                case QUEUED -> "The city is still being built: the Last Day will start at the cryopods.";
                case ALREADY -> "Everyone is already in their cryopods.";
                case NONE -> "No Last Day is playing. It starts when a new player joins.";
            };
            case OPEN, REFRESH -> "";
        };
    }

    private static String givePower(ServerPlayer target, String powerName, boolean dormant) {
        ResourceLocation powerId = ResourceLocation.tryParse(powerName);
        if (powerId == null || !AbilityRegistry.ABILITIES.containsKey(powerId)) {
            return "Unknown power: " + powerName;
        }

        String name = target.getName().getString();
        String holder = PlayerAbilityService.adminFree(target, powerId);
        if (holder != null) return "Only one player can have " + powerId.getPath() + ", and " + holder + " still has it. Remove it from them first.";
        boolean changed = dormant ? PlayerAbilityService.replaceWithDormantAbility(target, powerId)
                : PlayerAbilityService.replaceWithAbility(target, powerId);
        String state = dormant ? "dormant" : "awakened";
        return changed ? "Gave " + name + " " + powerId.getPath() + " (" + state + ")."
                : name + " already has that power " + state + ".";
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
        int level = Math.clamp(requestedLevel, 1, PowerLevels.maxLevel());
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

    private static void refill(ServerPlayer target) {
        PlayerEnergyService.restore(
                target, PlayerEnergyService.getMaximumEnergy(target)
        );
        PlayerPowerSyncService.sync(target);
    }

    private static void sendState(ServerPlayer admin, boolean openScreen, ServerPlayer target, String feedback) {
        if (!isAdmin(admin)) return;
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return;
        }

        int maximumLevel = PowerLevels.maxLevel();
        List<String> powers = AbilityRegistry.ABILITIES.keySet().stream()
                .map(ResourceLocation::toString)
                .sorted()
                .toList();
        List<AdminStatePayload.PlayerEntry> players = server.getPlayerList()
                .getPlayers().stream()
                // The admin is listed first: managing yourself is most common.
                .sorted(Comparator.comparing((ServerPlayer player) ->
                                !player.getUUID().equals(admin.getUUID()))
                        .thenComparing(player -> player.getName().getString()))
                .map(player -> describe(player, maximumLevel))
                .toList();

        PacketDistributor.sendToPlayer(admin, new AdminStatePayload(
                openScreen,
                EclipseService.isActive(server),
                maximumLevel,
                powers,
                players,
                world(server),
                AdminEvents.describe(server, target),
                AdminEvents.diagnostics(server, target),
                feedback,
                AdminCommands.describe(admin)
        ));
    }

    /** One line on each event, for the events tab. */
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
            int maximumLevel
    ) {
        Optional<Map.Entry<ResourceLocation, AbilityProgress>> assignment =
                PlayerAbilityService.getData(player).assignedPower();
        int level = PlayerProgressionService.getPowerLevel(player);
        long mastery = PlayerProgressionService.getData(player).mastery();
        long next = level >= maximumLevel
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
                        + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ(),
                story(player),
                team(player)
        );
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
        return "Sylar: " + stages[Math.clamp(data.stage(), 0, 3)] + (data.listed().containsKey(player.getUUID()) ? ", on his list" : "")
                + (wins > 0 ? ", beaten " + wins + "x" : "");
    }
}
