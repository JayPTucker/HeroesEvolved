package com.jayptucker.heroesevolved.helix;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.function.Function;

/**
 * {@code /heroesevolved eclipse armour status|fill|half|drain|totality [player]}: the Eclipse armour's Corona by hand
 * (testing a charged set without waiting for an Eclipse), and its Totality on or off. Shared with the operator menu ({@code AdminEvents}).
 */
public final class EclipseArmourCommands {
    private EclipseArmourCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> armour() {
        return Commands.literal("armour")
                .then(verb("status", EclipseArmourCommands::status))
                .then(verb("fill", EclipseArmourCommands::fill))
                .then(verb("half", EclipseArmourCommands::half))
                .then(verb("drain", EclipseArmourCommands::drain))
                .then(verb("totality", EclipseArmourCommands::totality));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> verb(String name, Function<ServerPlayer, String> action) {
        return Commands.literal(name).requires(source -> source.hasPermission(2))
                .executes(context -> run(context, context.getSource().getPlayerOrException(), action))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> run(context, EntityArgument.getPlayer(context, "player"), action)));
    }

    private static int run(CommandContext<CommandSourceStack> context, ServerPlayer player, Function<ServerPlayer, String> action) {
        String said = action.apply(player);
        context.getSource().sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    private static String name(ServerPlayer p) { return p.getName().getString(); }

    /** What each worn piece holds. */
    public static String status(ServerPlayer p) {
        if (!EclipseArmour.wearing(p)) return name(p) + " wears no Eclipse armour.";
        StringBuilder out = new StringBuilder(name(p)).append("'s Eclipse armour: ")
                .append(EclipseArmour.charge(p)).append("/").append(EclipseArmour.capacity(p)).append(" Corona (");
        boolean first = true;
        for (EquipmentSlot slot : EclipseArmour.ORDER) {
            var stack = p.getItemBySlot(slot);
            if (!EclipseArmour.is(stack)) continue;
            if (!first) out.append(", ");
            out.append(slot.getName()).append(" ").append(EclipseArmour.charge(stack)).append("/").append(EclipseArmour.capacity(stack));
            first = false;
        }
        out.append("). Totality: ").append(!Totality.on(p) ? "off" : Totality.ring(p) ? "on, a ring of fire, strengthening the wearer and " + Totality.holding(p) + (Totality.holding(p) == 1 ? " friend" : " friends") : "on, holding " + Totality.holding(p) + (Totality.holding(p) == 1 ? " power" : " powers"));
        float share = EclipseArmour.share(p);
        out.append(". Gifts: ");
        if (share <= 0) return out.append("none (the cuirass is not charged).").toString();
        return out.append(String.format(java.util.Locale.ROOT, "stamina x%.2f (max %d), power hits x%.2f.",
                EclipseArmour.stamina(p), com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(p), EclipseArmour.power(p))).toString();
    }

    public static String fill(ServerPlayer p) { return set(p, 1); }

    public static String half(ServerPlayer p) { return set(p, 0.5F); }

    public static String drain(ServerPlayer p) { return set(p, 0); }

    /** The same as the player's own key, and why not if it won't come on. */
    public static String totality(ServerPlayer p) {
        boolean was = Totality.on(p);
        Totality.toggle(p);
        return !was && !Totality.on(p) ? "Totality needs the whole set worn and Corona in the chestplate. " + status(p) : status(p);
    }

    private static String set(ServerPlayer p, float share) {
        if (!EclipseArmour.wearing(p)) return name(p) + " wears no Eclipse armour.";
        for (EquipmentSlot slot : EclipseArmour.ORDER) {
            var stack = p.getItemBySlot(slot);
            EclipseArmour.set(stack, Math.round(EclipseArmour.capacity(stack) * share));
        }
        return status(p);
    }
}
