package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The class Supers' admin controls (the Commands tab finds them under {@code /heroesevolved}, and the console's
 * events page has a "Class Supers" row that calls the same methods):
 * <ul>
 *     <li>{@code ultimate list}: every Super playing now, whose, and how far through.</li>
 *     <li>{@code ultimate cast [player] [mechanic]}: casts one for a player, as if they pressed the Super key but without
 *     spending their meter; the player's own class if no mechanic is named, else any of their power's three. Offense
 *     still needs a foe in front of them.</li>
 *     <li>{@code ultimate stop [player]}: ends a player's Super now, without its payoff (a held foe is let go).</li>
 *     <li>{@code ultimate reset [player]}: fills their Super meter.</li>
 *     <li>{@code super fill|empty [player]} and {@code super set <percent> [player]}: sets their Super meter.</li>
 *     <li>{@code super casts <count> [player]}: sets how often their class's Super has been cast, which with their Power
 *     Level decides its Super Level (I to V).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class UltimateCommands {
    private UltimateCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("ultimate")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), status(c.getSource().getServer(), null), true)))
                        .then(Commands.literal("cast")
                                .executes(c -> reply(c.getSource(), cast(c.getSource().getPlayerOrException(), null), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), cast(EntityArgument.getPlayer(c, "target"), null), false))
                                        .then(Commands.argument("mechanic", StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Ultimates.mechanics(), b))
                                                .executes(c -> reply(c.getSource(), cast(EntityArgument.getPlayer(c, "target"),
                                                        StringArgumentType.getString(c, "mechanic")), false)))))
                        .then(Commands.literal("stop")
                                .executes(c -> reply(c.getSource(), stop(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), stop(EntityArgument.getPlayer(c, "target")), false))))
                        .then(Commands.literal("reset")
                                .executes(c -> reply(c.getSource(), reset(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), reset(EntityArgument.getPlayer(c, "target")), false)))))
                .then(Commands.literal("super")
                        .then(Commands.literal("fill")
                                .executes(c -> reply(c.getSource(), meter(c.getSource().getPlayerOrException(), SuperMeter.FULL), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), meter(EntityArgument.getPlayer(c, "target"), SuperMeter.FULL), false))))
                        .then(Commands.literal("empty")
                                .executes(c -> reply(c.getSource(), meter(c.getSource().getPlayerOrException(), 0), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), meter(EntityArgument.getPlayer(c, "target"), 0), false))))
                        .then(Commands.literal("set").then(Commands.argument("percent", FloatArgumentType.floatArg(0, SuperMeter.FULL))
                                .executes(c -> reply(c.getSource(), meter(c.getSource().getPlayerOrException(),
                                        FloatArgumentType.getFloat(c, "percent")), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), meter(EntityArgument.getPlayer(c, "target"),
                                                FloatArgumentType.getFloat(c, "percent")), false)))))
                        .then(Commands.literal("casts").then(Commands.argument("count", IntegerArgumentType.integer(0, 1000))
                                .executes(c -> reply(c.getSource(), casts(c.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(c, "count")), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), casts(EntityArgument.getPlayer(c, "target"),
                                                IntegerArgumentType.getInteger(c, "count")), false)))))));
    }

    private static int reply(CommandSourceStack source, String text, boolean quiet) {
        source.sendSuccess(() -> Component.literal(text), !quiet);
        return 1;
    }

    /** The player's power and the class node they have chosen for it, if any. */
    private static Optional<SkillCatalog.Node> chosen(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked())
                .flatMap(e -> SkillCatalog.chosenStyle(e.getKey().getPath(), SkillTreeService.build(p, e.getKey())));
    }

    private static Optional<ResourceLocation> power(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked()).map(java.util.Map.Entry::getKey);
    }

    /** One line for the console: what is playing (everyone, or one player), and that player's class. */
    public static String status(MinecraftServer server, ServerPlayer target) {
        var live = Ultimates.live().stream().filter(r -> target == null || r.player == target).toList();
        String playing = live.isEmpty() ? "No Super playing" + (target == null ? "." : " for " + target.getGameProfile().getName() + ".")
                : live.stream().map(r -> r.player.getGameProfile().getName() + ": " + r.mechanic + " " + r.age + "/" + r.ticks()
                + (r.foe != null ? " on " + r.foe.getName().getString() : ""))
                .collect(Collectors.joining("; ", "Playing: ", "."));
        if (target == null) return playing;
        String mine = chosen(target).map(n -> " Class: " + n.role() + " (" + n.mechanic() + ")"
                + waitText(target, n)).orElse(" No class chosen.");
        return playing + mine;
    }

    private static String waitText(ServerPlayer p, SkillCatalog.Node node) {
        int rank = SuperMeter.rank(p);
        if (rank == 0) return ", Super opens at Power Level " + SuperMeter.UNLOCK + ".";
        String next = SuperMeter.next(rank, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p), SuperMeter.casts(p));
        return (SuperMeter.full(p) ? ", meter full" : ", meter " + (int) SuperMeter.charge(p) + "%")
                + ", Super Level " + SuperMeter.roman(rank) + " (" + SuperMeter.casts(p) + " casts)"
                + (next.isEmpty() ? ", the top." : "; next " + next + ".");
    }

    /** Casts a Super for {@code p} (their class's if {@code mechanic} is null) without spending their meter. */
    public static String cast(ServerPlayer p, String mechanic) {
        var power = power(p);
        if (power.isEmpty()) return p.getGameProfile().getName() + " has no awakened power.";
        String name = p.getGameProfile().getName();
        SkillCatalog.Node node = mechanic == null ? chosen(p).orElse(null)
                : SkillCatalog.styles(power.get().getPath()).stream().filter(n -> n.mechanic().equals(mechanic)).findFirst().orElse(null);
        if (node == null) return mechanic == null ? name + " has no class: name a mechanic ("
                + SkillCatalog.styles(power.get().getPath()).stream().map(SkillCatalog.Node::mechanic).collect(Collectors.joining(", ")) + ")."
                : mechanic + " is not one of " + name + "'s power's Ultimates.";
        if (Ultimates.running(p)) return name + " already has " + Ultimates.run(p).mechanic + " playing; stop it first.";
        AbilityUseContext c = new AbilityUseContext(p, power.get(), PlayerProgressionService.getLevel(p), false);
        if (!Ultimates.canUse(c, node.mechanic()))
            return node.mechanic() + " can't start: " + (Ultimates.of(node.mechanic()).kind() == Ultimates.Kind.OFFENSE
                    ? "no foe in front of " + name + " in sight, or they can't act now." : name + " can't act now.");
        return Ultimates.cast(c, node.mechanic()) ? "Cast " + node.mechanic() + " for " + name + "." : node.mechanic() + " refused to start.";
    }

    public static String stop(ServerPlayer p) {
        if (!Ultimates.running(p)) return p.getGameProfile().getName() + " has no Super playing.";
        String mechanic = Ultimates.run(p).mechanic;
        Ultimates.stop(p);
        return "Stopped " + mechanic + " for " + p.getGameProfile().getName() + "; a held foe was let go.";
    }

    /** Ends every Super playing on the server. Returns how many. */
    public static int stopAll() {
        int n = 0;
        for (Ultimates.Run run : Ultimates.live()) { Ultimates.stop(run.player); n++; }
        return n;
    }

    /** Fills the player's Super meter, so their class's Super is ready. */
    public static String reset(ServerPlayer p) {
        var node = chosen(p);
        if (node.isEmpty()) return p.getGameProfile().getName() + " has no class.";
        SuperMeter.set(p, SuperMeter.FULL);
        return node.get().mechanic() + " is ready for " + p.getGameProfile().getName() + ": their Super meter is full.";
    }

    /** Sets how many times the player's class's Super has been cast; with their Power Level that decides its Super Level. */
    public static String casts(ServerPlayer p, int count) {
        var power = power(p);
        var node = chosen(p);
        String name = p.getGameProfile().getName();
        if (power.isEmpty() || node.isEmpty()) return name + " has no class, so no Super to count.";
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY,
                p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_JOURNEY).withUses(power.get().getPath(), node.get().id(), count));
        SuperMeter.sync(p, true);
        int rank = SuperMeter.rank(p);
        return node.get().name() + " has been cast " + count + " times by " + name + ": "
                + (rank == 0 ? "the Super opens at Power Level " + SuperMeter.UNLOCK + "." : "Super Level " + SuperMeter.roman(rank) + ".");
    }

    /** Sets the player's Super meter to {@code percent} (0 to 100). It fills only with a class chosen. */
    public static String meter(ServerPlayer p, float percent) {
        SuperMeter.set(p, percent);
        String name = p.getGameProfile().getName();
        return name + "'s Super meter is " + (int) SuperMeter.charge(p) + "%" + (chosen(p).isEmpty() ? " (they have no class yet)." : ".");
    }
}
