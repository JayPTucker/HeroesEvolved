package com.jayptucker.heroesevolved.skills;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Move Ranks and their rewards, for admins (the Commands tab finds them under {@code /heroesevolved}):
 * <ul>
 *     <li>{@code rank list [player]}: each move of the player's power with its Rank and uses, and every rank reward,
 *     earned or not.</li>
 *     <li>{@code rank set <move> <1-3> [player]}: puts a move at the start of that Rank (0, 25 or 75 uses), so its
 *     reward can be tried without casting it 75 times; 1 takes it back to none.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RankCommands {
    private RankCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("rank")
                        .then(Commands.literal("list")
                                .executes(c -> reply(c.getSource(), list(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), list(EntityArgument.getPlayer(c, "target"))))))
                        .then(Commands.literal("set").then(Commands.argument("move", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(moves(c.getSource().getPlayer()), b))
                                .then(Commands.argument("rank", IntegerArgumentType.integer(1, 3))
                                        .executes(c -> reply(c.getSource(), set(c.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(c, "move"), IntegerArgumentType.getInteger(c, "rank"))))
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(c -> reply(c.getSource(), set(EntityArgument.getPlayer(c, "target"),
                                                        StringArgumentType.getString(c, "move"), IntegerArgumentType.getInteger(c, "rank"))))))))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static String power(ServerPlayer p) {
        return p == null ? "" : PlayerAbilityService.getData(p).assignedPower().map(e -> e.getKey().getPath()).orElse("");
    }

    /** The player's power's moves: its key abilities, then its tree's actives (Supers left out: they have Super Levels). */
    public static List<String> moves(ServerPlayer p) {
        String power = power(p);
        List<String> out = new ArrayList<>();
        if (power.isEmpty()) return out;
        var ability = AbilityRegistry.ABILITIES.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, power));
        if (ability != null) for (AbilityAction action : ability.actions().values()) {
            String id = action.definition().id().getPath();
            if (!out.contains(id)) out.add(id);
        }
        for (SkillCatalog.Node node : SkillCatalog.nodes(power)) if (node.active() && !out.contains(node.id())) out.add(node.id());
        return out;
    }

    public static String list(ServerPlayer p) {
        String power = power(p), name = p.getGameProfile().getName();
        if (power.isEmpty()) return name + " has no power.";
        var journey = p.getData(ModDataAttachments.POWER_JOURNEY);
        StringBuilder out = new StringBuilder(name + "'s " + power + " moves:");
        for (String move : moves(p)) {
            int uses = journey.uses(power, move);
            out.append("\n  ").append(move).append(": Rank ").append(AbilityRanks.rank(uses)).append(" (").append(uses).append(" uses)");
        }
        List<SkillCatalog.Perk> perks = SkillCatalog.perks(power);
        if (!perks.isEmpty()) out.append("\nRank rewards:");
        for (SkillCatalog.Perk perk : perks)
            out.append("\n  ").append(perk.name()).append(" (").append(perk.move()).append(", Rank ").append(perk.rank()).append("): ")
                    .append(RankPerks.earned(p, perk) ? "earned" : "not yet");
        return out.toString();
    }

    public static String set(ServerPlayer p, String move, int rank) {
        String power = power(p), name = p.getGameProfile().getName();
        if (power.isEmpty()) return name + " has no power.";
        if (!moves(p).contains(move)) return move + " is not a move of " + name + "'s " + power + ".";
        int uses = rank >= 3 ? AbilityRanks.RANK_THREE : rank == 2 ? AbilityRanks.RANK_TWO : 0;
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).withUses(power, move, uses));
        PlayerPowerSyncService.sync(p);
        StringBuilder out = new StringBuilder(move + " is at Rank " + rank + " (" + uses + " uses) for " + name + ".");
        for (SkillCatalog.Perk perk : SkillCatalog.perksOf(power, move))
            out.append(" ").append(perk.name()).append(RankPerks.earned(p, perk) ? " is earned." : perk.rank() <= rank
                    ? " needs the move learned first." : " waits for Rank " + perk.rank() + ".");
        return out.toString();
    }
}
