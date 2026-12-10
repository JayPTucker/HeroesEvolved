package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.Elements;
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
    public enum Dodge { LEFT, RIGHT, BACK }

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
            com.jayptucker.heroesevolved.speed.SpeedStyle.STYLE,
            com.jayptucker.heroesevolved.quake.QuakeStyle.STYLE,
            com.jayptucker.heroesevolved.cryo.CryoStyle.STYLE,
            com.jayptucker.heroesevolved.phasing.EarthStyle.STYLE,
            com.jayptucker.heroesevolved.regeneration.RegenStyle.STYLE,
            com.jayptucker.heroesevolved.invisibility.ForceStyle.STYLE,
            com.jayptucker.heroesevolved.telekinesis.KineticStyle.STYLE,
            com.jayptucker.heroesevolved.vibe.VibeStyle.STYLE);

    private FightingStyles() {}

    /** An awakened power of the player's own, not switched off by the Eclipse. */
    public static boolean hasPower(ServerPlayer player, ResourceLocation power) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(power) && entry.getValue().isUnlocked())
                .isPresent() && !EclipseService.arePowersSuppressed(player);
    }

    /**
     * {@link #hasPower}, or the power an empath is channeling (or an absorber holds) right now: for answers that belong
     * to a power whoever wields it (Telekinesis gripping a meteor, Trello #251).
     */
    public static boolean wields(ServerPlayer player, ResourceLocation power) {
        return hasPower(player, power) || power.equals(borrowed(player));
    }

    /** The power an empath is channeling (or an absorber holds) right now, if they may use it. */
    private static ResourceLocation borrowed(ServerPlayer player) {
        if (!PowerRules.canAct(player)) return null;
        return MimicryService.channel(player);
    }

    /**
     * The style this player fights with: their own power's, or, for an empath, the style of the power they are
     * channeling (an Echo of firebending fights like a firebender).
     */
    public static Style of(ServerPlayer player) {
        for (Style style : STYLES) if (style.owns(player)) return style;
        ResourceLocation channel = borrowed(player);
        if (channel != null) for (Style style : STYLES) if (style.power().equals(channel)) return style;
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
        // Held still (stopped time, ice): no strike and no fallback punch either (Trello #292).
        if (Fists.blocksStrikes(player.getMainHandItem()) || PowerRules.immobilized(player)) return;
        Style style = of(player);
        Entity target = targetId < 0 ? null : player.level().getEntity(targetId);
        // Styles filter their area hits to spare villagers, allies and pets. That must not swallow a deliberate
        // vanilla attack on one of them, or on a boat/item frame. The fallback below still checks ordinary reach.
        boolean punch = target != null && (target instanceof ArmorStand || !(target instanceof LivingEntity living)
                || style != null && !style.canStrike(player, living));
        // A rained-out firebender or a waterbender in the Nether only fizzles, then throws a plain punch.
        boolean snuffed = style != null && Elements.snuffed(player, style.power());
        if (snuffed) Elements.fizzle(player, style.power(), false);
        int thrown = style == null || snuffed || punch ? -1 : style.strike(player);
        if (thrown == 1) com.jayptucker.heroesevolved.sounds.PowerSounds.strike(player, style.power());
        if (thrown == 1) Fists.raise(player);
        if (thrown >= 0) return;
        if (target != null && target != player && target.isAlive() && target.isAttackable()
                && player.canInteractWithEntity(target, 1)) {
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    public static boolean dodge(ServerPlayer player, Dodge dodge) {
        Style style = of(player);
        if (style != null && Elements.snuffed(player, style.power())) {
            Elements.fizzle(player, style.power(), false);
            return false;
        }
        if (style == null || !style.dodge(player, dodge)) return false;
        com.jayptucker.heroesevolved.sounds.PowerSounds.dodge(player, style.power());
        Fists.raise(player);
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        StyleMotion.tick(event.getServer());
        for (Style style : STYLES) style.tick(event.getServer());
    }

    /** A blow that lands in a dodge's first ticks misses, and the first one is the style's counter. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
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
        for (Style style : STYLES) style.clear();
    }
}
