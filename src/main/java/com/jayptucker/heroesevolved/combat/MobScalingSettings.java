package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Locale;

/**
 * {@link MobScaling}'s server settings changed in game: the admin console's "Mob scaling" row
 * ({@code AdminEvents.MOB_SCALING}) and {@code /heroesevolved mobscaling}. Each change is written to the common config
 * file at once, so it outlasts a restart, and reaches mobs that appear afterwards; mobs already out keep what they were
 * given.
 * <ul>
 *     <li>{@code mobscaling}: the settings, and what a mob near you would get now.</li>
 *     <li>{@code mobscaling on|off|strength <0-2>|defaults}: change them.</li>
 *     <li>{@code mobscaling near <player>}: what a mob appearing near that player would get now.</li>
 *     <li>{@code mobscaling look}: what the mob you are looking at was given.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobScalingSettings {
    /** The strengths the console steps through. */
    public static final double[] STRENGTHS = {0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0};

    /** Whether a change is written to the config file. Off only in a game test (see TimeFieldSettings.writes). */
    static boolean writes = true;

    private MobScalingSettings() {}

    private static ModConfigSpec.BooleanValue onValue() { return HeroesEvolvedConfig.COMMON.mobLevelScaling; }
    private static ModConfigSpec.DoubleValue strengthValue() { return HeroesEvolvedConfig.COMMON.mobLevelScalingStrength; }

    public static boolean changed() {
        return onValue().get() != (boolean) onValue().getDefault() || strengthValue().get() != (double) strengthValue().getDefault();
    }

    /** The settings in a line, for the console's status and the commands. */
    public static String describe() {
        double s = MobScaling.strength();
        return "Mob scaling: " + (MobScaling.enabled() ? "on" : "off") + ", strength " + number(s) + ". At Level 10: "
                + MobScaling.times(MobScaling.healthScale(10, s)) + " health, " + MobScaling.times(MobScaling.damageScale(10, s))
                + " damage; at Level 20: " + MobScaling.times(MobScaling.healthScale(20, s)) + " health, "
                + MobScaling.times(MobScaling.damageScale(20, s)) + " damage.";
    }

    /** The console's status: the settings, then what a mob near the selected player would get. */
    public static String status(ServerPlayer target) {
        return describe() + " " + (target != null ? MobScaling.near(target) : "Select a player to see what a monster near them would get.")
                + " Hostile mobs only, fixed when they appear, by the average Power Level of players within 128 blocks"
                + " (no power counts 0). Bosses, summons and the mod's own creatures never scale. Reset puts back on, strength 1.";
    }

    public static List<String> buttons() {
        double s = MobScaling.strength();
        return List.of(MobScaling.enabled() ? "Scaling: on > off" : "Scaling: off > on", step(s, -1), step(s, 1));
    }

    private static String step(double now, int direction) {
        double to = stepped(now, direction);
        return to == now ? "Strength: " + number(now) + " (" + (direction < 0 ? "lowest" : "highest") + ")"
                : "Strength: " + number(now) + " > " + number(to);
    }

    public static String press(int button) {
        return switch (button) {
            case 0 -> enable(!MobScaling.enabled());
            case 1, 2 -> strength(stepped(MobScaling.strength(), button == 1 ? -1 : 1));
            default -> "Unknown setting.";
        };
    }

    static double stepped(double now, int direction) {
        if (direction < 0) {
            for (int i = STRENGTHS.length - 1; i >= 0; i--) if (STRENGTHS[i] < now - 1e-6) return STRENGTHS[i];
        } else {
            for (double s : STRENGTHS) if (s > now + 1e-6) return s;
        }
        return now;
    }

    public static String enable(boolean on) {
        if (MobScaling.enabled() == on) return "Mob scaling is already " + (on ? "on." : "off.");
        save(onValue(), on);
        return on ? "Mob scaling is on: monsters that appear from now keep pace with the players near them."
                : "Mob scaling is off: monsters that appear from now have their kind's own health and damage. Those already out keep theirs.";
    }

    public static String strength(double strength) {
        double s = Math.clamp(strength, 0, MobScaling.MAX_STRENGTH);
        if (Math.abs(s - MobScaling.strength()) < 1e-6) return "Mob scaling strength is already " + number(s) + ".";
        save(strengthValue(), s);
        return "Mob scaling strength is now " + number(s) + " for monsters that appear from now. " + describe();
    }

    public static String defaults() {
        if (!changed()) return "Mob scaling is already at the defaults.";
        save(onValue(), onValue().getDefault());
        save(strengthValue(), strengthValue().getDefault());
        return "Mob scaling is back to the defaults. " + describe();
    }

    /** What a mob was given, for {@code mobscaling look}. */
    public static String inspect(Mob mob) {
        MobScaling.Scale s = MobScaling.of(mob);
        String name = mob.getName().getString();
        if (!MobScaling.decided(mob)) return name + " was never scaled (" + (MobScaling.eligible(mob) ? "it appeared before scaling looked at it"
                : "it isn't a kind or a way of appearing that scales") + ").";
        return name + " appeared for an average Power Level of " + String.format(Locale.ROOT, "%.1f", s.level()) + ": "
                + MobScaling.times(s.health()) + " health (" + Math.round(mob.getMaxHealth()) + " of " + Math.round(MobScaling.unscaledMaxHealth(mob))
                + "), " + MobScaling.times(s.damage()) + " damage.";
    }

    private static String number(double value) { return String.format(Locale.ROOT, "%.2f", value); }

    private static <T> void save(ModConfigSpec.ConfigValue<T> value, T to) {
        value.set(to);
        if (writes) try {
            value.save();
        } catch (RuntimeException error) {
            HeroesEvolved.LOGGER.warn("Couldn't write the mob scaling setting to the config file: {}", error.toString());
        }
        com.jayptucker.heroesevolved.ability.ConfiguredText.sendAll();
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("mobscaling")
                        .executes(c -> reply(c.getSource(), c.getSource().getPlayer() != null
                                ? describe() + " " + MobScaling.near(c.getSource().getPlayer()) : describe()))
                        .then(Commands.literal("on").executes(c -> reply(c.getSource(), enable(true))))
                        .then(Commands.literal("off").executes(c -> reply(c.getSource(), enable(false))))
                        .then(Commands.literal("strength").then(Commands.argument("strength", DoubleArgumentType.doubleArg(0, MobScaling.MAX_STRENGTH))
                                .executes(c -> reply(c.getSource(), strength(DoubleArgumentType.getDouble(c, "strength"))))))
                        .then(Commands.literal("defaults").executes(c -> reply(c.getSource(), defaults())))
                        .then(Commands.literal("near").then(Commands.argument("target", EntityArgument.player())
                                .executes(c -> reply(c.getSource(), MobScaling.near(EntityArgument.getPlayer(c, "target"))))))
                        .then(Commands.literal("look").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, p.getEyePosition(),
                                    p.getEyePosition().add(p.getLookAngle().scale(48)), p.getBoundingBox().expandTowards(p.getLookAngle().scale(48)).inflate(1),
                                    e -> e instanceof Mob, 48 * 48);
                            return reply(c.getSource(), hit != null && hit.getEntity() instanceof Mob mob ? inspect(mob) : "Look at a mob within 48 blocks.");
                        }))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), true);
        return 1;
    }
}
