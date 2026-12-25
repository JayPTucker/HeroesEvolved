package com.jayptucker.heroesevolved.commands;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HeroesEvolvedCommands {
    private HeroesEvolvedCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal(HeroesEvolved.MOD_ID)
                        .requires(source -> source.hasPermission(2))
                        .then(com.jayptucker.heroesevolved.story.sylar.SylarCommands.branch())
                        .then(com.jayptucker.heroesevolved.structure.BlueprintCommands.branch())
                        .then(com.jayptucker.heroesevolved.gifted.GiftedCommands.gifted())
                        .then(com.jayptucker.heroesevolved.gifted.GiftedCommands.village())
                        .then(com.jayptucker.heroesevolved.meteor.MeteorCommands.meteor())
                        .then(com.jayptucker.heroesevolved.sky.CloudHoleCommands.clouds())
                        .then(com.jayptucker.heroesevolved.company.CompanyCommands.company())
                        .then(com.jayptucker.heroesevolved.foretold.ForetoldCommands.foretell())
                        .then(net.minecraft.commands.Commands.literal("travel")
                                .then(travel("pedlar", com.jayptucker.heroesevolved.travel.Party.Kind.PEDLAR))
                                .then(travel("healer", com.jayptucker.heroesevolved.travel.Party.Kind.HEALER))
                                .then(travel("caravan", com.jayptucker.heroesevolved.travel.Party.Kind.CARAVAN))
                                .then(travel("refugees", com.jayptucker.heroesevolved.travel.Party.Kind.REFUGEES))
                                .then(travel("fugitive", com.jayptucker.heroesevolved.travel.Party.Kind.FUGITIVE))
                                .then(travel("wanderer", com.jayptucker.heroesevolved.travel.Party.Kind.WANDERER))
                                .then(net.minecraft.commands.Commands.literal("clear").executes(c -> {
                                    int n = com.jayptucker.heroesevolved.travel.Travellers.clearAll();
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(n + " party(ies) sent on their way."), true);
                                    return n;
                                })))
                        .then(net.minecraft.commands.Commands.literal("trace")
                                .then(net.minecraft.commands.Commands.literal("list").executes(c -> {
                                    var level = c.getSource().getLevel();
                                    var at = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
                                    long now = com.jayptucker.heroesevolved.village.Days.clock(level);
                                    int n = 0;
                                    for (var t : com.jayptucker.heroesevolved.trace.Traces.all(level)) {
                                        if (t.at().distSqr(at) > 64 * 64) continue;
                                        n++;
                                        String line = t.kind().name().toLowerCase() + " at " + t.at().toShortString() + ", " + t.name()
                                                + ", " + Math.round(t.strength(now) * 100) + "%" + (t.seen() ? ", seen" : "") + (t.trail() ? ", trail" : "");
                                        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
                                    }
                                    int found = n;
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(found + " trace(s) within 64 blocks."), false);
                                    return n;
                                }))
                                .then(net.minecraft.commands.Commands.literal("clear").executes(c -> {
                                    int n = com.jayptucker.heroesevolved.trace.Traces.clear(c.getSource().getLevel(),
                                            net.minecraft.core.BlockPos.containing(c.getSource().getPosition()), 64);
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Cleared " + n + " trace(s)."), true);
                                    return n;
                                })))
                        .then(com.jayptucker.heroesevolved.admin.OfflineCommands.player())
                        .then(com.jayptucker.heroesevolved.admin.OfflineCommands.offline())
                        .then(Commands.literal("admin")
                                .executes(context -> {
                                    com.jayptucker.heroesevolved.admin.AdminService
                                            .open(context.getSource()
                                                    .getPlayerOrException());
                                    return 1;
                                })
                        )
                        .then(Commands.literal("power")
                                .then(Commands.literal("give")
                                        .then(Commands.argument(
                                                        "targets",
                                                        EntityArgument.players()
                                                )
                                                .then(Commands.argument(
                                                                "ability",
                                                                StringArgumentType.word()
                                                        )
                                                        .suggests((context, builder) ->
                                                                SharedSuggestionProvider.suggest(
                                                                        AbilityRegistry.ABILITIES
                                                                                .keySet()
                                                                                .stream()
                                                                                .map(ResourceLocation::toString),
                                                                        builder
                                                                )
                                                        )
                                                        .executes(context -> giveAbility(
                                                                context.getSource(),
                                                                EntityArgument.getPlayers(
                                                                        context,
                                                                        "targets"
                                                                ),
                                                                StringArgumentType.getString(
                                                                        context,
                                                                        "ability"
                                                                )
                                                        ))
                                                )
                                        )
                                )
                                .then(Commands.literal("replace")
                                        .then(Commands.argument(
                                                        "targets",
                                                        EntityArgument.players()
                                                )
                                                .then(Commands.argument(
                                                                "ability",
                                                                StringArgumentType.word()
                                                        )
                                                        .suggests((context, builder) ->
                                                                SharedSuggestionProvider.suggest(
                                                                        AbilityRegistry.ABILITIES
                                                                                .keySet()
                                                                                .stream()
                                                                                .map(ResourceLocation::toString),
                                                                        builder
                                                                )
                                                        )
                                                        .executes(context -> replaceAbility(
                                                                context.getSource(),
                                                                EntityArgument.getPlayers(
                                                                        context,
                                                                        "targets"
                                                                ),
                                                                StringArgumentType.getString(
                                                                        context,
                                                                        "ability"
                                                                )
                                                        ))
                                                )
                                        )
                                )
                                // Beside whoever has it already: more than one player with the same power.
                                .then(Commands.literal("share")
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .then(Commands.argument("ability", StringArgumentType.word())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                                AbilityRegistry.ABILITIES.keySet().stream().map(ResourceLocation::getPath), builder))
                                                        .executes(context -> shareAbility(context.getSource(), EntityArgument.getPlayers(context, "targets"),
                                                                StringArgumentType.getString(context, "ability"), true))
                                                        .then(Commands.literal("dormant")
                                                                .executes(context -> shareAbility(context.getSource(), EntityArgument.getPlayers(context, "targets"),
                                                                        StringArgumentType.getString(context, "ability"), false))))))
                                // Out of a player who is here or not, into one who is.
                                .then(Commands.literal("move")
                                        .then(Commands.argument("from", StringArgumentType.word())
                                                .suggests(com.jayptucker.heroesevolved.admin.OfflineCommands.PLAYERS)
                                                .then(Commands.argument("to", StringArgumentType.word())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                                context.getSource().getServer().getPlayerList().getPlayerNamesArray(), builder))
                                                        .executes(context -> moveAbility(context.getSource(), StringArgumentType.getString(context, "from"),
                                                                StringArgumentType.getString(context, "to"))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument(
                                                        "targets",
                                                        EntityArgument.players()
                                                )
                                                .executes(context -> removeAbility(
                                                        context.getSource(),
                                                        EntityArgument.getPlayers(
                                                                context,
                                                                "targets"
                                                        )
                                                ))
                                        )
                                )
                                .then(Commands.literal("level")
                                        .then(Commands.argument(
                                                        "targets",
                                                        EntityArgument.players()
                                                )
                                                .then(Commands.argument(
                                                                "level",
                                                                IntegerArgumentType.integer(1, com.jayptucker.heroesevolved.progression.PowerLevels.NEW_MAX)
                                                        )
                                                        .executes(context -> setPowerLevel(
                                                                context.getSource(),
                                                                EntityArgument.getPlayers(
                                                                        context,
                                                                        "targets"
                                                                ),
                                                                IntegerArgumentType.getInteger(
                                                                        context,
                                                                        "level"
                                                                )
                                                        ))
                                                )
                                        )
                                )
                        )
                        .then(Commands.literal("stamina")
                                .then(Commands.literal("unlimited")
                                        .then(Commands.argument(
                                                        "targets",
                                                        EntityArgument.players()
                                                )
                                                .executes(context -> setUnlimitedStamina(
                                                        context.getSource(),
                                                        EntityArgument.getPlayers(
                                                                context,
                                                                "targets"
                                                        ),
                                                        true
                                                ))
                                                .then(Commands.argument(
                                                                "enabled",
                                                                BoolArgumentType.bool()
                                                        )
                                                        .executes(context -> setUnlimitedStamina(
                                                                context.getSource(),
                                                                EntityArgument.getPlayers(
                                                                        context,
                                                                        "targets"
                                                                ),
                                                                BoolArgumentType.getBool(
                                                                        context,
                                                                        "enabled"
                                                                )
                                                        ))
                                                )
                                        )
                                )
                                // Over-exertion: knock someone out as a held power past empty would, or bring them round.
                                .then(Commands.literal("collapse")
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(context -> overexertion(context.getSource(),
                                                        EntityArgument.getPlayers(context, "targets"), true))))
                                .then(Commands.literal("wake")
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(context -> overexertion(context.getSource(),
                                                        EntityArgument.getPlayers(context, "targets"), false))))
                        )
                        .then(Commands.literal("eclipse")
                                .then(com.jayptucker.heroesevolved.helix.EclipseArmourCommands.armour())
                                .then(Commands.literal("start")
                                        .executes(context -> startEclipse(
                                                context.getSource()
                                        ))
                                )
                                .then(Commands.literal("totality")
                                        .executes(context -> eclipseTotality(
                                                context.getSource()
                                        ))
                                )
                                .then(Commands.literal("ring")
                                        .executes(context -> eclipseRing(
                                                context.getSource()
                                        ))
                                        .then(Commands.literal("next")
                                                .executes(context -> nextRing(context.getSource(), true)))
                                        .then(Commands.literal("notnext")
                                                .executes(context -> nextRing(context.getSource(), false)))
                                )
                                .then(Commands.literal("stop")
                                        .executes(context -> stopEclipse(
                                                context.getSource()
                                        ))
                                )
                                .then(Commands.literal("status")
                                        .executes(context -> eclipseStatus(
                                                context.getSource()
                                        ))
                                )
                                .then(Commands.literal("blackout")
                                        .executes(context -> blackoutWave(context.getSource()))
                                        .then(Commands.literal("stop")
                                                .executes(context -> {
                                                    int n = com.jayptucker.heroesevolved.events.Blackout.callOff(context.getSource().getServer());
                                                    context.getSource().sendSuccess(() -> Component.literal(
                                                            "Called off the blackout; " + n + " of the dark's things unmade."), true);
                                                    return n;
                                                }))
                                )
                                .then(Commands.literal("meltdown")
                                        .executes(context -> meltdown(context.getSource(),
                                                com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.villagerMeltdownFuseTicks.get()))
                                        .then(Commands.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(5, 600))
                                                .executes(context -> meltdown(context.getSource(),
                                                        20 * com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "seconds"))))
                                )
                        )
        );
    }

    /** A blackout wave comes for the player running it now: the ground cracks open near them, totality or not. */
    private static int blackoutWave(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int n = com.jayptucker.heroesevolved.events.Blackout.send(player.serverLevel(), player,
                Math.max(2, com.jayptucker.heroesevolved.events.Blackout.perWave(player.serverLevel().getDifficulty(), 0)));
        source.sendSuccess(() -> Component.literal(n > 0 ? "The ground is cracking open in " + n + " place(s)."
                : "No open ground 14 to 24 blocks away, or too many of the dark's things near already."), true);
        return n;
    }

    /** Wakes the Eclipse's power in the nearest grown villager (within 64 blocks): his village has {@code fuse} ticks. */
    private static int meltdown(CommandSourceStack source, int fuse) {
        if (com.jayptucker.heroesevolved.village.VillagerMeltdown.startNear(source.getLevel(), source.getPosition(), fuse) == null) {
            source.sendFailure(Component.literal("No grown villager within 64 blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Meltdown started: " + fuse / 20 + " seconds."), true);
        return 1;
    }

    private static int startEclipse(CommandSourceStack source) {
        if (!EclipseService.start(source.getServer())) {
            source.sendFailure(Component.literal("An Eclipse is already active."));
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("Started the Eclipse."),
                true
        );
        return 1;
    }

    private static int stopEclipse(CommandSourceStack source) {
        if (!EclipseService.end(source.getServer())) {
            source.sendFailure(Component.literal("No Eclipse is currently active."));
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("Stopped the Eclipse."),
                true
        );
        return 1;
    }

    private static int eclipseTotality(CommandSourceStack source) {
        if (!EclipseService.beginTotality(source.getServer())) {
            source.sendFailure(Component.literal("The Eclipse is already at totality."));
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("Skipped the Eclipse to totality."),
                true
        );
        return 1;
    }

    /** Straight to a ring of fire, as {@link #eclipseTotality} goes to totality. */
    private static int eclipseRing(CommandSourceStack source) {
        if (!EclipseService.beginRing(source.getServer(), com.jayptucker.heroesevolved.data.EclipseSky.OLD)) {
            source.sendFailure(Component.literal("The ring of fire is already up."));
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("Skipped the Eclipse to a ring of fire."),
                true
        );
        return 1;
    }

    /** Whether the calendar's next Eclipse is a ring of fire. */
    private static int nextRing(CommandSourceStack source, boolean ring) {
        String said = EclipseService.setNextRing(source.getServer(), com.jayptucker.heroesevolved.data.EclipseSky.OLD, ring);
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    private static int eclipseStatus(CommandSourceStack source) {
        source.sendSuccess(
                () -> EclipseService.describe(source.getServer()),
                false
        );
        return 1;
    }

    /** Knocks each target out as over-exertion does ({@code collapse}), or brings them round at once. */
    private static int overexertion(CommandSourceStack source, java.util.Collection<ServerPlayer> targets, boolean collapse) {
        int n = 0;
        for (ServerPlayer player : targets) {
            if (collapse == com.jayptucker.heroesevolved.energy.OverexertionService.collapsed(player)) continue;
            if (collapse) com.jayptucker.heroesevolved.energy.OverexertionService.collapse(player);
            else com.jayptucker.heroesevolved.energy.OverexertionService.wake(player);
            n++;
        }
        int count = n;
        if (count == 0) source.sendFailure(Component.literal(collapse ? "Already collapsed." : "Nobody there has collapsed."));
        else source.sendSuccess(() -> Component.literal((collapse ? "Collapsed " : "Woke ") + count + " player(s)."), true);
        return count;
    }

    private static int setUnlimitedStamina(
            CommandSourceStack source,
            java.util.Collection<ServerPlayer> players,
            boolean enabled
    ) {
        for (ServerPlayer player : players) {
            PlayerEnergyService.setUnlimitedEnergy(player, enabled);
        }

        source.sendSuccess(
                () -> Component.literal(
                        "Unlimited stamina " + (enabled ? "enabled" : "disabled")
                                + " for " + players.size() + " player(s)."
                ),
                true
        );

        return players.size();
    }

    private static int giveAbility(
            CommandSourceStack source,
            java.util.Collection<ServerPlayer> players,
            String abilityName
    ) {
        ResourceLocation abilityId = toAbilityId(abilityName);

        if (!AbilityRegistry.ABILITIES.containsKey(abilityId)) {
            source.sendFailure(Component.literal(
                    "Unknown Heroes Evolved ability: " + abilityName
            ));
            return 0;
        }

        int grantedCount = 0;

        String holder = null;
        for (ServerPlayer player : players) {
            String held = PlayerAbilityService.adminFree(player, abilityId);
            if (held != null) { holder = held; continue; }
            if (PlayerAbilityService.grantAbility(player, abilityId)) {
                grantedCount++;
            }
        }

        if (grantedCount == 0) {
            source.sendFailure(Component.literal(holder != null
                    ? held(abilityId, holder)
                    : "Selected players already have powers."
            ));
            return 0;
        }

        int finalGrantedCount = grantedCount;

        source.sendSuccess(
                () -> Component.literal(
                        "Granted " + abilityId.getPath()
                                + " to " + finalGrantedCount + " player(s)."
                ),
                true
        );

        return grantedCount;
    }

    private static String held(ResourceLocation ability, String holder) {
        return "One player has " + ability.getPath() + " at a time, and " + holder + " has it. /heroesevolved power share lets more than one have it, power move takes it from "
                + holder + ", or remove it from them first.";
    }

    /** Each of them has it, in place of what they had, whoever else does. */
    private static int shareAbility(CommandSourceStack source, java.util.Collection<ServerPlayer> players, String abilityName, boolean awake) {
        ResourceLocation ability = toAbilityId(abilityName);
        if (!AbilityRegistry.ABILITIES.containsKey(ability)) {
            source.sendFailure(Component.literal("Unknown Heroes Evolved power: " + abilityName));
            return 0;
        }
        int given = 0;
        for (ServerPlayer player : players) {
            String said = com.jayptucker.heroesevolved.admin.PowerMove.give(player, ability, awake, true);
            if (said.startsWith("Gave ")) { given++; source.sendSuccess(() -> Component.literal(said), true); }
            else source.sendFailure(Component.literal(said));
        }
        return given;
    }

    private static int moveAbility(CommandSourceStack source, String from, String to) {
        var server = source.getServer();
        java.util.UUID donor = com.jayptucker.heroesevolved.admin.OfflineCommands.resolve(server, from), heir = com.jayptucker.heroesevolved.admin.OfflineCommands.resolve(server, to);
        if (donor == null || heir == null) {
            source.sendFailure(Component.literal("No player called " + (donor == null ? from : to) + " is online or saved on this server."));
            return 0;
        }
        String no = com.jayptucker.heroesevolved.admin.PowerMove.refusal(server, donor, heir);
        if (no != null) { source.sendFailure(Component.literal(no)); return 0; }
        String said = com.jayptucker.heroesevolved.admin.PowerMove.move(server, donor, heir);
        com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("[Admin] {} -> power move: {}", source.getTextName(), said);
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    private static int replaceAbility(
            CommandSourceStack source,
            java.util.Collection<ServerPlayer> players,
            String abilityName
    ) {
        ResourceLocation abilityId = toAbilityId(abilityName);

        if (!AbilityRegistry.ABILITIES.containsKey(abilityId)) {
            source.sendFailure(Component.literal(
                    "Unknown Heroes Evolved power: " + abilityName
            ));
            return 0;
        }

        int replacedCount = 0;

        String holder = null;
        for (ServerPlayer player : players) {
            String held = PlayerAbilityService.adminFree(player, abilityId);
            if (held != null) { holder = held; continue; }
            if (PlayerAbilityService.replaceWithAbility(player, abilityId)) {
                replacedCount++;
            }
        }

        if (replacedCount == 0) {
            source.sendFailure(Component.literal(
                    holder != null
                            ? held(abilityId, holder)
                            : "Selected players already have this power unlocked."
            ));
            return 0;
        }

        int finalReplacedCount = replacedCount;

        source.sendSuccess(
                () -> Component.literal(
                        "Replaced the power of " + finalReplacedCount
                                + " player(s) with " + abilityId.getPath() + "."
                ),
                true
        );

        return replacedCount;
    }

    private static int removeAbility(
            CommandSourceStack source,
            java.util.Collection<ServerPlayer> players
    ) {
        int removedCount = 0;

        for (ServerPlayer player : players) {
            if (PlayerAbilityService.removeAssignedAbility(player)) {
                removedCount++;
            }
        }

        if (removedCount == 0) {
            source.sendFailure(Component.literal(
                    "None of the selected players have a power to remove."
            ));
            return 0;
        }

        int finalRemovedCount = removedCount;

        source.sendSuccess(
                () -> Component.literal(
                        "Removed the power of "
                                + finalRemovedCount
                                + " player(s)."
                ),
                true
        );

        return removedCount;
    }

    private static int setPowerLevel(
            CommandSourceStack source,
            java.util.Collection<ServerPlayer> players,
            int level
    ) {
        for (ServerPlayer player : players) {
            int before = PlayerProgressionService.getPowerLevel(player), top = Math.min(level, PlayerProgressionService.maxLevel(player));
            PlayerProgressionService.setPowerLevel(player, top);
            if (top > before) {
                com.jayptucker.heroesevolved.progression.MasteryService.celebrateLevelUp(player, before, top);
            }
            com.jayptucker.heroesevolved.skills.SkillTreeService.sync(player);

            // Level changes affect maximum stamina, so refill to the new cap
            // and immediately update the player's client-side HUD and menu.
            PlayerEnergyService.restore(
                    player,
                    PlayerEnergyService.getMaximumEnergy(player)
            );
            PlayerPowerSyncService.sync(player);
        }

        source.sendSuccess(
                () -> Component.literal(
                        "Set " + players.size() + " player(s) to power level "
                                + level + "."
                ),
                true
        );

        return players.size();
    }

    private static ResourceLocation toAbilityId(String abilityName) {
        if (abilityName.contains(":")) {
            return ResourceLocation.parse(abilityName);
        }

        return ResourceLocation.fromNamespaceAndPath(
                HeroesEvolved.MOD_ID,
                abilityName
        );
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> travel(String name,
            com.jayptucker.heroesevolved.travel.Party.Kind kind) {
        return net.minecraft.commands.Commands.literal(name).executes(c -> {
            var party = com.jayptucker.heroesevolved.travel.Travellers.start(c.getSource().getPlayerOrException(), kind);
            if (party == null) {
                c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("No village within 256 blocks for them to head for, or no open road near you."));
                return 0;
            }
            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("A " + name + " party is on the road to the village at "
                    + party.bell().toShortString() + "."), true);
            return 1;
        });
    }
}
