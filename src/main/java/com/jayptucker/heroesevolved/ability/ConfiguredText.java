package com.jayptucker.heroesevolved.ability;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.network.ConfiguredTextPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numbers a server can change, in the text players read. A description that names a configured number (Between
 * Seconds' 128 blocks, an Eclipse every ten days) takes it as a translation argument instead of typing it out, so a
 * server that sets {@code time.fieldRadius} to 32 shows 32 on the card.
 *
 * <p>Each {@link Value} is worked out on the server, from its config and the balance table exactly as the game uses
 * them, and sent to every player as text ({@link ConfiguredTextPayload}) when they join and whenever the config
 * changes. {@code HeroesEvolvedConfig} is COMMON and is not synced, so a remote client never reads these numbers from
 * its own config file; until the server's arrive (and in single player) the local config gives the same answer.</p>
 *
 * <p>{@link #ARGS} says which values each translation key (or skill node, whose text is in {@code skill_trees.json})
 * takes, in order, as {@code %s}. A Guide entry already takes the 14 key names as {@code %1$s..%14$s}, so its
 * configured values start at {@code %15$s}. {@code tools/configured-text.py --check} fails on any text that types out
 * a configured number, and reads the {@code value("config key", ...)} and {@code fill(...)} lines below to know which
 * texts are filled from which option.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ConfiguredText {
    /** One number (or phrase) the server works out; {@code name} is the config key it reflects. */
    public record Value(String name, Supplier<String> compute) {}

    private static final Map<String, Value> VALUES = new LinkedHashMap<>();
    private static final Map<String, List<Value>> ARGS = new LinkedHashMap<>();
    private static volatile Map<String, String> received = Map.of();

    private static Value value(String name, Supplier<String> compute) {
        Value v = new Value(name, compute);
        if (VALUES.put(name, v) != null) throw new IllegalStateException("Two configured text values named " + name);
        return v;
    }

    private static void fill(String key, Value... values) {
        if (ARGS.put(key, List.of(values)) != null) throw new IllegalStateException("Filled twice: " + key);
    }

    private static HeroesEvolvedConfig.Common config() { return HeroesEvolvedConfig.COMMON; }

    // Space-Time's fields and a speedster's Perception: how far they reach (time.fieldReach, fieldRadius, perceptionRadius).
    public static final Value FIELD_REACH = value("time.fieldRadius", () -> com.jayptucker.heroesevolved.time.TimeFlow.serverWide()
            ? "across the whole server" : "within " + blocks(com.jayptucker.heroesevolved.time.TimeFlow.radius()) + " of the spot where you cast it");
    public static final Value FIELD_EXTENT = value("time.fieldRadius.extent", () -> com.jayptucker.heroesevolved.time.TimeFlow.serverWide()
            ? "on this server it reaches everywhere" : blocks(com.jayptucker.heroesevolved.time.TimeFlow.radius()) + " in every direction, top to bottom");
    public static final Value PERCEPTION_REACH = value("time.perceptionRadius", () -> com.jayptucker.heroesevolved.time.TimeFlow.serverWide()
            ? "across the whole server" : "within " + blocks(com.jayptucker.heroesevolved.time.TimeFlow.perceptionRadius()) + " of where you started it");
    public static final Value SECOND_SELF_TIME = value("time.secondSelfSeconds", () -> duration(config().timeSecondSelfSeconds.get()));

    // The world.
    public static final Value SYLAR_NOTICE = value("sylar.noticePowerLevel", () -> String.valueOf(config().sylarNoticePowerLevel.get()));
    public static final Value ECLIPSE_EVERY = value("eclipse.intervalDays", () -> {
        int days = config().eclipseIntervalDays.get();
        return days == 1 ? "every day" : "every " + days + " days";
    });
    public static final Value GREAT_METEOR_TIME = value("meteors.greatTicks", () -> duration(Math.round(config().meteorGreatTicks.get() / 20D)));
    public static final Value DOSE_WAIT = value("formula.doseWaitDays", () -> days(config().formulaDoseWaitDays.get()));
    public static final Value SHANTI_IMMUNITY = value("shanti.immunityDays", () -> days(config().shantiImmunityDays.get()));

    // Monsters keeping pace with Power Levels (mobs.levelScaling, levelScalingStrength): what they gain at 10 and 20.
    public static final Value MOB_HEALTH_10 = value("mobs.levelScalingStrength.health10", () -> mobGain(10, true));
    public static final Value MOB_DAMAGE_10 = value("mobs.levelScalingStrength.damage10", () -> mobGain(10, false));
    public static final Value MOB_HEALTH_20 = value("mobs.levelScalingStrength.health20", () -> mobGain(20, true));
    public static final Value MOB_DAMAGE_20 = value("mobs.levelScalingStrength.damage20", () -> mobGain(20, false));

    // Held drains from the balance table, times the server's staminaCostScale (as StaminaDrain charges them).
    // Between Seconds' three speeds (Trello #271), and Freeze's tiers (3, 4, 5: Levels 6, 10 and 15).
    public static final Value TIME_SLOW_DRAIN = value("balance.time_slow.drain",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeSlowService.drainPerSecond(0)));
    public static final Value TIME_SLOWER_DRAIN = value("balance.time_slow.drain.slower",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeSlowService.drainPerSecond(1)));
    public static final Value TIME_SLOWEST_DRAIN = value("balance.time_slow.drain.slowest",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeSlowService.drainPerSecond(2)));
    public static final Value TIME_STOP_DRAIN_6 = value("balance.time_stop.drain6",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeStopService.drainPerSecond(3)));
    public static final Value TIME_STOP_DRAIN_10 = value("balance.time_stop.drain10",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeStopService.drainPerSecond(4)));
    public static final Value TIME_STOP_DRAIN_15 = value("balance.time_stop.drain15",
            () -> stamina(com.jayptucker.heroesevolved.time.TimeStopService.drainPerSecond(5)));
    public static final Value BLINK_PER_BLOCK = value("balance.time_blink.per_block",
            () -> stamina(PowerBalance.perBlock("time_blink", 0.3)));
    public static final Value PERCEPTION_DRAIN = value("balance.superspeed_perception.drain", () -> stamina(PowerBalance.drain(
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.PERCEPTION_ID, com.jayptucker.heroesevolved.expansion.AdvancedTechniques.PERCEPTION_DRAIN)));
    public static final Value LONG_PERCEPTION_DRAIN = value("balance.superspeed_perception.long_drain", () -> stamina(PowerBalance.drain(
            com.jayptucker.heroesevolved.expansion.AdvancedTechniques.PERCEPTION_ID, com.jayptucker.heroesevolved.expansion.AdvancedTechniques.LONG_PERCEPTION_DRAIN)));
    public static final Value TEMPEST_DRAIN = value("balance.flight_cyclone.drain", () -> stamina(PowerBalance.drain("flight_cyclone", 12)));
    public static final Value MAELSTROM_DRAIN = value("balance.hydro_maelstrom.drain", () -> stamina(PowerBalance.drain("hydro_maelstrom", 12)));
    public static final Value SPEED_CYCLONE_DRAIN = value("balance.speed_cyclone.drain", () -> stamina(PowerBalance.drain("speed_cyclone",
            com.jayptucker.heroesevolved.speed.SpeedKit.TORNADO_ENERGY)));
    public static final Value ABSORB_DRAIN = value("balance.power_absorption_absorb.drain", () -> stamina(PowerBalance.drain("power_absorption_absorb",
            com.jayptucker.heroesevolved.absorption.AbsorptionService.DRAW_DRAIN)));
    /** The card header's own scale: PowerBalance.describe reads it so a remote client shows the server's drains. */
    public static final Value COST_SCALE = value("energy.staminaCostScale", () -> plain(config().staminaCostScale.get()));
    public static final Value STRAIN_WEAKNESS = value("overexertion.weaknessIISeconds", () -> duration(config().overexertionWeaknessDurationSeconds.get()));
    public static final Value AWAY_AFTER = value("events.afkMinutes", () -> duration(config().afkMinutes.get() * 60L));
    public static final Value DAILY_FULL = value("progression.fullMasteryEachDay",
            () -> String.format(java.util.Locale.ROOT, "%,d", config().fullMasteryEachDay.get()));
    public static final Value FLARE_DAYS = value("flare.countdownDays", () -> {
        int n = config().flareCountdownDays.get();
        return n + " Minecraft day" + (n == 1 ? "" : "s");
    });
    public static final Value DAILY_PAST = value("progression.percentPastDailyMastery",
            com.jayptucker.heroesevolved.progression.MasteryService::pastDaily);

    static {
        fill("action.heroesevolved.time_slow.desc", FIELD_REACH, TIME_SLOW_DRAIN, TIME_SLOWER_DRAIN, TIME_SLOWEST_DRAIN,
                FIELD_REACH, TIME_STOP_DRAIN_6, TIME_STOP_DRAIN_10, TIME_STOP_DRAIN_15);
        fill("action.heroesevolved.time_stop.desc", FIELD_REACH, TIME_STOP_DRAIN_6, TIME_STOP_DRAIN_10, TIME_STOP_DRAIN_15);
        fill("action.heroesevolved.time_blink.desc", BLINK_PER_BLOCK);
        fill("action.heroesevolved.time_second_self.desc", SECOND_SELF_TIME);
        fill("action.heroesevolved.superspeed_perception.desc", PERCEPTION_DRAIN, PERCEPTION_REACH);
        fill("superspeed_perception", PERCEPTION_DRAIN, PERCEPTION_REACH);
        fill("action.heroesevolved.flight_cyclone.desc", TEMPEST_DRAIN);
        fill("action.heroesevolved.hydro_maelstrom.desc", MAELSTROM_DRAIN);
        fill("action.heroesevolved.speed_cyclone.desc", SPEED_CYCLONE_DRAIN);
        fill("action.heroesevolved.power_absorption_absorb.desc", ABSORB_DRAIN);
        fill("guide.heroesevolved.trouble.5", FIELD_EXTENT);
        fill("guide.heroesevolved.controls.5", SECOND_SELF_TIME);
        fill("guide.heroesevolved.watched.1", SYLAR_NOTICE);
        fill("guide.heroesevolved.world.8", ECLIPSE_EVERY);
        fill("guide.heroesevolved.world.5", GREAT_METEOR_TIME);
        fill("guide.heroesevolved.gear.9", DOSE_WAIT);
        fill("guide.heroesevolved.gear.11", SHANTI_IMMUNITY);
        fill("item.heroesevolved.shanti_cure.tooltip", SHANTI_IMMUNITY);
        fill("guide.heroesevolved.growth.9", MOB_HEALTH_10, MOB_DAMAGE_10, MOB_HEALTH_20, MOB_DAMAGE_20);
        fill("guide.heroesevolved.growth.10", STRAIN_WEAKNESS);
        fill("guide.heroesevolved.world.2", AWAY_AFTER);
        fill("guide.heroesevolved.growth.11", DAILY_FULL, DAILY_PAST);
        fill("guide.heroesevolved.world.21", FLARE_DAYS);
    }

    private ConfiguredText() {}

    /** The keys (and skill node ids) that take configured values, with them in order. */
    public static Map<String, List<Value>> args() { return ARGS; }

    /** Every value as this side works it out from its own config: the server's answer. */
    public static Map<String, String> compute() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Value v : VALUES.values()) out.put(v.name(), safe(v));
        return out;
    }

    private static String safe(Value v) {
        try { return v.compute().get(); }
        catch (RuntimeException notLoaded) { return "?"; }
    }

    /** What the server sent; replaces anything from an earlier server. */
    public static void receive(Map<String, String> values) { received = Map.copyOf(values); }

    /** The value players should read: the server's, or this side's own until it arrives (single player is both). */
    public static String get(Value v) {
        String sent = received.get(v.name());
        return sent != null ? sent : safe(v);
    }

    /** A number the server sent, for client code that shows it (the card header's cost scale). */
    public static double number(Value v, double fallback) {
        try { return Double.parseDouble(get(v)); }
        catch (NumberFormatException unknown) { return fallback; }
    }

    /** The configured values {@code key} takes, after {@code leading} (a Guide entry's key names). */
    public static Object[] args(String key, Object... leading) {
        List<Value> values = ARGS.get(key);
        if (values == null || values.isEmpty()) return leading;
        Object[] out = new Object[leading.length + values.size()];
        System.arraycopy(leading, 0, out, 0, leading.length);
        for (int i = 0; i < values.size(); i++) out[leading.length + i] = get(values.get(i));
        return out;
    }

    /** {@code Component.translatable(key, leading...)} with the key's configured values after them. */
    public static MutableComponent translatable(String key, Object... leading) {
        return Component.translatable(key, args(key, leading));
    }

    private static final Pattern ARG = Pattern.compile("%(?:(\\d+)\\$)?s|%%");

    /** A skill node's description (literal text from skill_trees.json) with its configured values put in. */
    public static String node(String id, String description) {
        List<Value> values = ARGS.get(id);
        if (values == null || description == null) return description;
        Matcher m = ARG.matcher(description);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (m.find()) {
            String with;
            if (m.group().equals("%%")) with = "%";
            else {
                int index = m.group(1) != null ? Integer.parseInt(m.group(1)) - 1 : next++;
                with = index >= 0 && index < values.size() ? get(values.get(index)) : m.group();
            }
            m.appendReplacement(out, Matcher.quoteReplacement(with));
        }
        m.appendTail(out);
        return out.toString();
    }

    // Sending.

    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ConfiguredTextPayload(compute()));
    }

    /** After a setting changes in game (the admin console, a command) or the config file is reloaded. */
    public static void sendAll() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ConfiguredTextPayload payload = new ConfiguredTextPayload(compute());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(player, payload);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }

    /** The config file changed on disk (NeoForge reloads it): everyone's text follows. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reloads {
        private Reloads() {}

        @SubscribeEvent
        public static void reloaded(ModConfigEvent.Reloading event) {
            if (event.getConfig().getSpec() != HeroesEvolvedConfig.COMMON_SPEC) return;
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) server.execute(ConfiguredText::sendAll);
        }
    }

    // Formatting.

    static String blocks(double blocks) { return plain(Math.round(blocks)) + (Math.round(blocks) == 1 ? " block" : " blocks"); }

    /** 60 is "a minute", 120 "2 minutes", 80 "80 seconds", 1 "a second". */
    static String duration(long seconds) {
        if (seconds == 1) return "a second";
        if (seconds == 60) return "a minute";
        if (seconds > 60 && seconds % 60 == 0) return seconds / 60 + " minutes";
        return seconds + " seconds";
    }

    /** About how long, in Minecraft days: "about a day", "about half a day", "about 2 days". */
    static String days(double days) {
        if (days <= 0) return "no time at all";
        if (Math.abs(days - 1) < 1e-6) return "about a day";
        if (Math.abs(days - .5) < 1e-6) return "about half a day";
        return "about " + plain(days) + " days";
    }

    /** Stamina as the HUD shows it: the table's number times the server's cost scale. */
    static String stamina(double perSecond) { return plain(perSecond * PowerBalance.costScale()); }

    static String plain(double value) {
        double r = Math.round(value * 10) / 10D;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.format(Locale.ROOT, "%.1f", r);
    }

    private static String mobGain(int level, boolean health) {
        if (!com.jayptucker.heroesevolved.combat.MobScaling.enabled()) return "no";
        double strength = com.jayptucker.heroesevolved.combat.MobScaling.strength();
        float scale = health ? com.jayptucker.heroesevolved.combat.MobScaling.healthScale(level, strength)
                : com.jayptucker.heroesevolved.combat.MobScaling.damageScale(level, strength);
        return plain((scale - 1) * 100) + "%";
    }

    /** Every value name, for the tests. */
    public static List<String> names() { return new ArrayList<>(VALUES.keySet()); }
}
