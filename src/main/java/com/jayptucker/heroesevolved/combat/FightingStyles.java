package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Fighting with a power instead of a fist. A power with a style answers a left click made without a weapon or tool in hand with the next
 * strike of its combo and Movement (Left Alt) with a direction with a dodge; {@link StyleMotion} moves the body and keeps the
 * evasion window, and the first blow a dodge evades is the style's counter.
 *
 * <p>Pyrokinesis's firebending set the pattern (see {@code docs/pyrokinesis.md}); Electrokinesis and Hydrokinesis
 * follow it. To give another power a style, implement {@link Style} and add it to {@link #STYLES}: the input, the
 * payload, the client settings, evasion and fall cushions come for free.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class FightingStyles {
    /** Movement (Left Alt) with Strafe Left, Strafe Right, Back or Forward. Forward is the lunge (Trello #252). */
    public enum Dodge { LEFT, RIGHT, BACK, FORWARD }

    /**
     * The lunge's cooldown at Power Level 1, in ticks (balance table {@code style_<power>_lunge}), and how it shortens:
     * a twentieth of it per level after the first, down to {@link #LUNGE_FLOOR} of it from Level 15. A gap-closer is
     * strong, so a new fighter waits five seconds between lunges and a veteran a second and a half.
     */
    public static final int LUNGE_COOLDOWN = 100;
    public static final double LUNGE_FLOOR = .3;
    private static final java.util.Map<java.util.UUID, Long> LUNGE_READY = new java.util.HashMap<>();

    /** The lunge's cooldown for {@code player}'s style and Power Level, before slowed time stretches it. */
    public static int lungeCooldown(ServerPlayer player, ResourceLocation power) {
        int base = com.jayptucker.heroesevolved.ability.PowerBalance.styleCooldown(power.getPath(), "lunge", LUNGE_COOLDOWN);
        // Power Level (1 to 20), not the tier getLevel gives.
        int level = Math.max(1, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(player));
        return (int) Math.round(base * Math.max(LUNGE_FLOOR, 1 - (level - 1) * .05));
    }

    /** Ticks until {@code player} may lunge again (0: ready). */
    public static long lungeWait(ServerPlayer player) {
        Long ready = LUNGE_READY.get(player.getUUID());
        return ready == null ? 0 : Math.max(0, ready - player.getServer().overworld().getGameTime());
    }

    /** One power's way of fighting. */
    public interface Style {
        /** The power this style belongs to (an empath channeling it borrows the style). */
        ResourceLocation power();
        /** Does this player fight this way with their own, awakened power? Use {@link #fights} to include borrowers. */
        default boolean owns(ServerPlayer player) { return hasPower(player, power()); }
        /** Whether a direct click on this body can use the combo; other targets receive a vanilla punch. */
        default boolean canStrike(ServerPlayer player, LivingEntity target) { return StyleHits.hostile(player, target); }
        /** Throws the next strike: 1 thrown, 0 too soon, -1 nothing could be thrown at all (the click punches). */
        int strike(ServerPlayer player);
        boolean dodge(ServerPlayer player, Dodge dodge);
        /** The first blow a dodge evaded, and where it came from. */
        void counter(ServerPlayer player, DamageSource source);
        /** A blow taken while {@link StyleMotion#brace bracing}: what is left of it. */
        default float braced(ServerPlayer player, DamageSource source, float amount) { return amount; }
        default void tick(MinecraftServer server) {}
        void forget(ServerPlayer player);
        void clear();
    }

    private static final List<Style> STYLES = List.of(
            com.jayptucker.heroesevolved.pyro.PyroCombat.STYLE,
            com.jayptucker.heroesevolved.electro.ElectroCombat.STYLE,
            com.jayptucker.heroesevolved.hydro.HydroCombat.STYLE,
            com.jayptucker.heroesevolved.speed.SpeedStyle.STYLE, com.jayptucker.heroesevolved.telepathy.TelepathyStyle.STYLE, com.jayptucker.heroesevolved.assembly.ToolboxStyle.STYLE,
            com.jayptucker.heroesevolved.cryo.CryoStyle.STYLE,
            com.jayptucker.heroesevolved.phasing.EarthStyle.STYLE,
            com.jayptucker.heroesevolved.regeneration.RegenStyle.STYLE,
            com.jayptucker.heroesevolved.shapeshift.ChangelingStyle.STYLE,
            com.jayptucker.heroesevolved.invisibility.ForceStyle.STYLE,
            com.jayptucker.heroesevolved.flight.TalonStyle.STYLE,
            com.jayptucker.heroesevolved.radiation.HotHandsStyle.STYLE,
            com.jayptucker.heroesevolved.telekinesis.PocketStyle.STYLE,
            com.jayptucker.heroesevolved.mimicry.SameAsYou.STYLE,
            com.jayptucker.heroesevolved.vibe.VibeStyle.STYLE,
            com.jayptucker.heroesevolved.time.TimeCombat.STYLE,
            com.jayptucker.heroesevolved.aurora.LodestoneStyle.STYLE,
            com.jayptucker.heroesevolved.sunborn.SunshotStyle.STYLE,
            com.jayptucker.heroesevolved.worldwalking.ShardStyle.STYLE,
            com.jayptucker.heroesevolved.redshift.PassingStyle.STYLE,
            com.jayptucker.heroesevolved.heavyweight.GrapplerStyle.STYLE,
            com.jayptucker.heroesevolved.shade.ShadowboxingStyle.STYLE,
            com.jayptucker.heroesevolved.sonic.SonicStyle.STYLE,
            com.jayptucker.heroesevolved.overgrowth.WillowStyle.STYLE,
            com.jayptucker.heroesevolved.entropy.OpenHandStyle.STYLE,
            com.jayptucker.heroesevolved.duplication.TagStyle.STYLE,
            com.jayptucker.heroesevolved.mirage.MisdirectionStyle.STYLE);

    private FightingStyles() {}

    /** An awakened power of the player's own, not switched off by the Eclipse. */
    public static boolean hasPower(ServerPlayer player, ResourceLocation power) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(power) && entry.getValue().isUnlocked())
                .isPresent() && !EclipseService.arePowersSuppressed(player);
    }

    /**
     * {@link #hasPower}, or the power an empath is channeling right now: for answers that belong
     * to a power whoever wields it (Telekinesis gripping a meteor, Trello #251).
     */
    public static boolean wields(ServerPlayer player, ResourceLocation power) {
        return hasPower(player, power) || power.equals(borrowed(player)) || MimicryService.loan(player, power) != null && PowerRules.canAct(player);
    }

    /** The power an empath is channeling right now, if they may use it. */
    private static ResourceLocation borrowed(ServerPlayer player) {
        if (!PowerRules.canAct(player)) return null;
        return MimicryService.channel(player);
    }

    /**
     * The style this player fights with: their own power's, or, for an empath, the style of the power they are
     * channeling (an Echo of firebending fights like a firebender).
     */
    public static Style of(ServerPlayer player) {
        // Whoever they're being comes first: a mimic has a style of their own as well, for when they're themselves.
        ResourceLocation channel = borrowed(player);
        if (channel != null) for (Style style : STYLES) if (style.power().equals(channel)) return style;
        for (Style style : STYLES) if (style.owns(player)) return style;
        return null;
    }

    /**
     * Whether a style may strike for this player: unless they hold a weapon or tool ({@link Fists#blocksStrikes}), or
     * whatever they hold while the power fights through them on its own (an awakening's surge). A new player wakes holding
     * Guynorman's photo, and the surge once threw nothing at all for every fighting power woken with it in hand; a style
     * once refused every click made with a block or a torch in hand too.
     */
    public static boolean handsFree(ServerPlayer player) {
        return !Fists.blocksStrikes(player.getMainHandItem()) || com.jayptucker.heroesevolved.intro.Surge.active(player);
    }

    /** Does this player fight with {@code style} (their own power, or borrowed)? Each style's own checks use this. */
    public static boolean fights(ServerPlayer player, Style style) { return of(player) == style; }

    /**
     * A click with no weapon or tool in hand. If the power can't strike at all (no stamina, the power switched off), the click is still
     * a plain punch at whatever the crosshair was on, so a tired or dampened fighter isn't left swinging at air.
     * Targets the combo excludes or cannot hurt also receive that punch, within ordinary melee reach.
     */
    public static void strikeInput(ServerPlayer player, int targetId) {
        // Held still (stopped time, ice): no strike and no fallback punch either (Trello #292). Nor out of the body in a
        // vision, where PowerRules refuses the style and the punch would only be cancelled (VibeEvents.ghostAttack).
        if (Fists.blocksStrikes(player.getMainHandItem()) || PowerRules.immobilized(player)
                || com.jayptucker.heroesevolved.vibe.VibeVisions.ghost(player)) return;
        // A strike is the fighter's own blow: a cast's Charge boost (electro/ChargeBoost) ends here, not rides on it.
        com.jayptucker.heroesevolved.electro.ChargeBoost.end(player);
        Style style = of(player);
        Entity target = targetId < 0 ? null : player.level().getEntity(targetId);
        // Styles filter their area hits to spare villagers, allies and pets. That must not swallow a deliberate
        // vanilla attack on one of them, or on a boat/item frame. The fallback below still checks ordinary reach.
        boolean punch = target != null && (target instanceof ArmorStand || !(target instanceof LivingEntity living)
                || style != null && !style.canStrike(player, living));
        int thrown = style == null || punch ? -1 : style.strike(player);
        if (thrown == 1) com.jayptucker.heroesevolved.sounds.PowerSounds.strike(player, style.power());
        if (thrown == 1) { Fists.raise(player); com.jayptucker.heroesevolved.mimicry.SameAsYou.threw(player); }
        if (thrown >= 0) return;
        if (target != null && target != player && target.isAlive() && target.isAttackable()
                && player.canInteractWithEntity(target, 1)) {
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    public static boolean dodge(ServerPlayer player, Dodge dodge) {
        // A dodge (and the counter it may earn) is the fighter's own too: a cast's Charge boost ends with it.
        com.jayptucker.heroesevolved.electro.ChargeBoost.end(player);
        Style style = of(player);
        if (style == null) return false;
        boolean lunge = dodge == Dodge.FORWARD;
        if (lunge && lungeWait(player) > 0) return false;
        if (!style.dodge(player, dodge)) return false;
        if (lunge) LUNGE_READY.put(player.getUUID(), player.getServer().overworld().getGameTime()
                + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, lungeCooldown(player, style.power())));
        com.jayptucker.heroesevolved.sounds.PowerSounds.dodge(player, style.power());
        Fists.raise(player);
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        StyleMotion.tick(event.getServer());
        for (Style style : STYLES) style.tick(event.getServer());
    }

    /**
     * A dodge, and only then the shells and panes: one that is still up must not take the blow that was dodged, or there is no
     * counter. (One calls the other, for the reason in {@link Ultimates#incoming}.)
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        dodged(event);
        if (!event.isCanceled()) com.jayptucker.heroesevolved.invisibility.ForceFieldService.damage(event);
    }

    /** A blow that lands in a dodge's first ticks misses, and the first one is the style's counter. */
    private static void dodged(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (StyleMotion.bracing(victim) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Style style = of(victim);
            if (style != null) event.setAmount(style.braced(victim, event.getSource(), event.getAmount()));
            return;
        }
        StyleMotion.Evasion evasion = StyleMotion.evade(victim, event.getSource());
        if (evasion == StyleMotion.Evasion.NONE) return;
        event.setCanceled(true);
        Style style = of(victim);
        if (evasion == StyleMotion.Evasion.COUNTER && style != null) style.counter(victim, event.getSource());
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && StyleMotion.cushioned(player)) event.setDamageMultiplier(0);
    }

    public static void forget(ServerPlayer player) {
        StyleMotion.forget(player);
        Fists.forget(player);
        LUNGE_READY.remove(player.getUUID());
        for (Style style : STYLES) style.forget(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        StyleMotion.clear();
        LUNGE_READY.clear();
        for (Style style : STYLES) style.clear();
    }
}
