package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.combo.TrueBlueGeometry;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Power combos' admin controls (the Commands tab finds them under {@code /heroesevolved}, and the console's events page
 * has a "Power combos" row that calls the same methods):
 * <ul>
 *     <li>{@code combo list}: every combo playing and every window open, and each online player's cooldown.</li>
 *     <li>{@code combo start <player> [partner] [combo]}: plays a combo at once on the foe the player is looking at (or the
 *     nearest foe in reach), with the nearest player who fits, or the one named; no stamina, no window, no cooldown check.
 *     A named combo plays even if the two don't wield its powers, to see it. {@code true_blue} (Aurora and Sunborn,
 *     {@code combo/TrueBlue}) needs no foe: the two take hands where they stand and it goes where the Aurora looks.</li>
 *     <li>{@code combo stop [player]}: breaks the player's combo (or every combo and window); a held foe is let go.</li>
 *     <li>{@code combo reset [player]}: forgets the player's combo cooldown.</li>
 *     <li>{@code combo toggle [player]}: switches the player's combos off or on, as Shift + the Combo key does.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ComboCommands {
    private ComboCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("combo")
                        .then(Commands.literal("list").executes(c -> reply(c.getSource(), status(c.getSource().getServer(), null), true)))
                        .then(Commands.literal("start")
                                .executes(c -> reply(c.getSource(), start(c.getSource().getPlayerOrException(), null, null), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), start(EntityArgument.getPlayer(c, "target"), null, null), false))
                                        .then(Commands.argument("partner", EntityArgument.player())
                                                .executes(c -> reply(c.getSource(), start(EntityArgument.getPlayer(c, "target"),
                                                        EntityArgument.getPlayer(c, "partner"), null), false))
                                                .then(Commands.argument("combo", StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ids(), b))
                                                        .executes(c -> reply(c.getSource(), start(EntityArgument.getPlayer(c, "target"),
                                                                EntityArgument.getPlayer(c, "partner"), StringArgumentType.getString(c, "combo")), false))))))
                        .then(Commands.literal("stop")
                                .executes(c -> reply(c.getSource(), stopAll(), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), stop(EntityArgument.getPlayer(c, "target")), false))))
                        .then(Commands.literal("reset")
                                .executes(c -> reply(c.getSource(), reset(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), reset(EntityArgument.getPlayer(c, "target")), false))))
                        .then(Commands.literal("toggle")
                                .executes(c -> reply(c.getSource(), toggle(c.getSource().getPlayerOrException()), false))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> reply(c.getSource(), toggle(EntityArgument.getPlayer(c, "target")), false))))));
    }

    private static int reply(CommandSourceStack source, String text, boolean quiet) {
        source.sendSuccess(() -> Component.literal(text), !quiet);
        return 1;
    }

    /** Every combo's id, True Blue's last. */
    private static Stream<String> ids() { return Stream.concat(PowerCombos.all().stream().map(PowerCombos.Combo::id), Stream.of(TrueBlue.ID)); }

    private static String name(ServerPlayer p) { return p.getGameProfile().getName(); }

    private static String combo(PowerCombos.Combo c) { return Component.translatable("combo.heroesevolved." + c.id()).getString(); }

    /** One line for the console: what is playing and waiting (everyone), and one player's own state. */
    public static String status(MinecraftServer server, ServerPlayer target) {
        var live = PowerCombos.live();
        var blue = TrueBlue.live();
        String playing = live.isEmpty() && blue.isEmpty() ? "No combo playing." : Stream.concat(live.stream()
                .map(r -> name(r.first) + " + " + name(r.second) + ": " + combo(r.combo) + " " + r.age() + "/" + r.combo.ticks()
                        + " on " + r.target.getName().getString()), blue.stream()
                .map(r -> name(r.aurora) + " + " + name(r.sunborn) + ": " + trueBlue() + " " + r.age() + "/" + (TrueBlueGeometry.SPENT + TrueBlueGeometry.PARTS)
                        + (r.fires() ? ", firing " + (int) r.reach() + " blocks" : "")))
                .collect(Collectors.joining("; ", "Playing: ", "."));
        String waiting = server.getPlayerList().getPlayers().stream().filter(p -> PowerCombos.waitingOn(p) != null || TrueBlue.offering(p))
                .map(p -> name(p) + (TrueBlue.offering(p) ? " with a hand out" : " on " + PowerCombos.waitingOn(p).getName().getString()))
                .collect(Collectors.joining(", "));
        String out = playing + (waiting.isEmpty() ? "" : " Waiting for a partner: " + waiting + ".");
        if (target == null) return out;
        long left = PowerCombos.readyAt(target) - target.serverLevel().getGameTime();
        String pairs = PowerCombos.all().stream()
                .filter(c -> PowerCombos.wields(target, c.first()) || PowerCombos.wields(target, c.second()))
                .map(ComboCommands::combo).collect(Collectors.joining(", "));
        if (PowerCombos.wields(target, NewPowers.AURORA) || PowerCombos.wields(target, NewPowers.SUNBORN)) pairs += (pairs.isEmpty() ? "" : ", ") + trueBlue()
                + " (from Power Level " + TrueBlue.LEVEL + ")";
        return out + " " + name(target) + ": combos " + (PowerCombos.enabled(target) ? "on" : "off")
                + (left > 0 ? ", cooldown " + (left + 19) / 20 + " s" : ", ready")
                + (pairs.isEmpty() ? ", no combo for their power (or below Power Level " + PowerCombos.UNLOCK_LEVEL + ")." : ", can play " + pairs + ".");
    }

    private static String trueBlue() { return Component.translatable("combo.heroesevolved." + TrueBlue.ID).getString(); }

    /** Plays a combo for {@code p} now (see the class comment). */
    public static String start(ServerPlayer p, ServerPlayer partner, String comboId) {
        PowerCombos.Combo named = comboId == null ? null : PowerCombos.byId(comboId);
        boolean blue = TrueBlue.ID.equals(comboId);
        if (comboId != null && named == null && !blue) return comboId + " is not a combo: " + ids().collect(Collectors.joining(", ")) + ".";
        if (partner == null) partner = p.serverLevel().players().stream()
                .filter(o -> o != p && o.distanceToSqr(p) <= PowerCombos.PARTNER_RANGE * PowerCombos.PARTNER_RANGE
                        && (!blue && PowerCombos.match(p, o) != null || (blue || comboId == null) && TrueBlue.match(p, o) != null))
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(p))).orElse(null);
        if (partner == null) return "No partner near " + name(p) + " whose power fits theirs; name one.";
        if (partner == p) return "A combo needs two players.";
        if (blue || comboId == null && PowerCombos.match(p, partner) == null && TrueBlue.match(p, partner) != null) return startTrueBlue(p, partner);
        PowerCombos.Match m = named != null ? new PowerCombos.Match(named, p, partner) : PowerCombos.match(p, partner);
        if (m == null) return name(p) + " and " + name(partner) + " have no combo together; name one to play it anyway.";
        LivingEntity foe = foe(p);
        if (foe == null) return "No foe within " + (int) PowerCombos.RANGE + " blocks of " + name(p) + " to play it on.";
        PowerCombos.start(m, foe);
        return "Playing " + combo(m.combo()) + " for " + name(m.first()) + " and " + name(m.second()) + " on " + foe.getName().getString() + ".";
    }

    /** Whoever is the Aurora of the two aims it; with neither, the first named. */
    private static String startTrueBlue(ServerPlayer p, ServerPlayer partner) {
        if (p.serverLevel() != partner.serverLevel() || p.distanceTo(partner) > TrueBlueGeometry.NEAR * 2)
            return trueBlue() + " needs the two within " + (int) (TrueBlueGeometry.NEAR * 2) + " blocks of each other.";
        boolean turned = PowerCombos.wields(p, NewPowers.SUNBORN) || PowerCombos.wields(partner, NewPowers.AURORA);
        TrueBlue.Run run = TrueBlue.start(turned ? new TrueBlue.Pair(partner, p) : new TrueBlue.Pair(p, partner));
        return "Playing " + trueBlue() + " for " + name(run.aurora) + " and " + name(run.sunborn) + "; it goes where " + name(run.aurora) + " looks.";
    }

    /** The foe {@code p} is looking at within reach, or else the nearest one in reach. */
    private static LivingEntity foe(ServerPlayer p) {
        double r = PowerCombos.RANGE + PowerCombos.SLACK;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var near = p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(r),
                e -> e != p && PowerCombos.comboable(p, e) && PowerCombos.near(p, e, PowerCombos.SLACK));
        LivingEntity aimed = near.stream().filter(e -> {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            return to.normalize().dot(look) > .96;
        }).min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        return aimed != null ? aimed : near.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    public static String stop(ServerPlayer p) {
        PowerCombos.Run run = PowerCombos.run(p);
        if (TrueBlue.stop(p)) return "Broke " + trueBlue() + " for " + name(p) + ".";
        if (run == null) return name(p) + " has no combo playing.";
        PowerCombos.end(run, true);
        return "Broke " + combo(run.combo) + " for " + name(run.first) + " and " + name(run.second) + "; the foe was let go.";
    }

    /** Breaks every combo playing and closes every open window. */
    public static String stopAll() {
        int runs = 0;
        for (PowerCombos.Run run : PowerCombos.live()) { PowerCombos.end(run, true); runs++; }
        for (TrueBlue.Run run : TrueBlue.live()) if (TrueBlue.stop(run.aurora)) runs++;
        int windows = PowerCombos.closeAll() + TrueBlue.withdrawAll();
        return "Broke " + runs + " combo(s) and closed " + windows + " open window(s); held foes were let go.";
    }

    public static String reset(ServerPlayer p) {
        PowerCombos.resetCooldown(p);
        return name(p) + "'s combo cooldown is cleared.";
    }

    public static String toggle(ServerPlayer p) {
        PowerCombos.toggle(p);
        return name(p) + "'s combos are " + (PowerCombos.enabled(p) ? "on." : "off.");
    }
}
