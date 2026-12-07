package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

/**
 * Sonic Resonance's admin controls (the Commands tab finds them under {@code /heroesevolved}): the ringing ears and
 * dazed sight a sonic's voice leaves ({@link SonicDaze}). {@code sonic daze status [targets]} reports each body's level
 * and how long it has left; {@code sonic daze set <level> [targets]} sets it outright (creative players too, so you can
 * see and hear it); {@code sonic daze clear [targets]} stops the ringing at once.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SonicCommands {
    private SonicCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("sonic").then(Commands.literal("daze")
                        .then(Commands.literal("status")
                                .executes(c -> status(c.getSource(), List.of(c.getSource().getEntityOrException())))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(c -> status(c.getSource(), EntityArgument.getEntities(c, "targets")))))
                        .then(Commands.literal("set").then(Commands.argument("level", FloatArgumentType.floatArg(0, 1))
                                .executes(c -> set(c.getSource(), List.of(c.getSource().getEntityOrException()), FloatArgumentType.getFloat(c, "level")))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(c -> set(c.getSource(), EntityArgument.getEntities(c, "targets"), FloatArgumentType.getFloat(c, "level"))))))
                        .then(Commands.literal("clear")
                                .executes(c -> set(c.getSource(), List.of(c.getSource().getEntityOrException()), 0))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(c -> set(c.getSource(), EntityArgument.getEntities(c, "targets"), 0)))))));
    }

    private static int status(CommandSourceStack source, Collection<? extends Entity> targets) {
        int shown = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof LivingEntity body)) continue;
            float level = SonicDaze.level(body);
            String name = body.getDisplayName().getString();
            source.sendSuccess(() -> Component.literal(level <= 0 ? name + ": ears clear."
                    : String.format(java.util.Locale.ROOT, "%s: dazed %.0f%%, clears in %.1f s.", name, level * 100,
                    (level / SonicDaze.DRAIN) / 20F)), false);
            shown++;
        }
        if (shown == 0) source.sendFailure(Component.literal("No living targets."));
        return shown;
    }

    private static int set(CommandSourceStack source, Collection<? extends Entity> targets, float level) {
        int changed = 0;
        for (Entity entity : targets) if (entity instanceof LivingEntity body && SonicDaze.set(body, level)) changed++;
        int done = changed;
        source.sendSuccess(() -> Component.literal((level <= 0 ? "Cleared the ringing of " : "Dazed ") + done
                + (done == 1 ? " body." : " bodies.")), true);
        return changed;
    }
}
