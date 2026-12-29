package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.electro.ChargeBoost;
import com.jayptucker.heroesevolved.events.Ringlight;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SuperchargedPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Being <b>supercharged</b>: red lightning crawling over a body, and for as long as it lasts everything they hit hits 25%
 * harder, their powers cost 25% less stamina and come back 25% sooner, and what they hold drains half as fast. A fallen
 * fighter's last light gives it ({@code combat/BossLives}); anything else that ever should calls {@link #surge} too.
 *
 * <p>This is the one place that answers what a supercharge does, so no power keeps a copy of the numbers. The
 * {@link Effect} on the body shows the icon, and {@link SuperchargedPayload} tells everyone watching, so the lightning is
 * drawn on any body ({@code client/effects/setpiece/SuperchargeArt}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Supercharge {
    public static final float DAMAGE = 1.25F, COST = .75F, COOLDOWN = .75F, DRAIN = .5F;

    /** The icon a supercharged body wears. Milk doesn't wash red lightning out. */
    public static final class Effect extends MobEffect {
        public Effect() { super(MobEffectCategory.BENEFICIAL, 0xE0263A); }

        @Override public void fillEffectCures(java.util.Set<net.neoforged.neoforge.common.EffectCure> cures, MobEffectInstance instance) {}
    }

    private static final class Boost {
        final LivingEntity target;
        long until;

        Boost(LivingEntity target) { this.target = target; }
    }

    private static final Map<UUID, Boost> BOOSTS = new HashMap<>();

    private Supercharge() {}

    // ------------------------------------------------------------------ the questions powers ask

    public static boolean surged(Entity entity) { return of(entity) != null; }

    private static Boost of(Entity entity) {
        Boost b = entity == null ? null : BOOSTS.get(entity.getUUID());
        return b != null && b.target == entity ? b : null;
    }

    /** How much farther their power reaches: twice while supercharged, and more for a cast that spent its rungs on the way ({@link ChargeBoost}). */
    public static double reach(Entity entity) { return (surged(entity) ? 2 : 1) * ChargeBoost.boost(entity); }

    /** The share of a move's stamina they pay. Whoever stands in a ring of fire's light pays less too ({@link Ringlight}), here and in the two below. */
    public static double cost(ServerPlayer player) { return surged(player) ? COST : Ringlight.lit(player) ? Ringlight.COST : 1; }

    /** How long their cooldowns run. */
    public static double cooldown(ServerPlayer player) { return surged(player) ? COOLDOWN : Ringlight.lit(player) ? Ringlight.COOLDOWN : 1; }

    /** How fast what they hold drains. */
    public static double drain(ServerPlayer player) { return surged(player) ? DRAIN : Ringlight.lit(player) ? Ringlight.DRAIN : 1; }

    // ------------------------------------------------------------------ starting and ending

    /** Supercharges {@code target} for {@code ticks}, or keeps one already running going for at least that long. */
    public static void surge(LivingEntity target, int ticks) {
        long now = target.level().getGameTime();
        Boost b = of(target);
        if (b == null) BOOSTS.put(target.getUUID(), b = new Boost(target));
        b.until = Math.max(b.until, now + ticks);
        if (target.level() instanceof ServerLevel level)
            SetPiecePayload.send(level, Piece.SUPERCHARGE, target.position(), target.position().add(0, target.getBbHeight(), 0),
                    Math.max(.6F, target.getBbHeight()), target);
        refresh(b);
        if (target instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("supercharge.heroesevolved.started").withStyle(ChatFormatting.RED), true);
            PlayerPowerSyncService.sync(p);
        }
    }

    /** Ends it now (death, logout, another world). */
    static void end(LivingEntity target) {
        Boost b = BOOSTS.remove(target.getUUID());
        if (b == null) return;
        target.removeEffect(ModItems.SUPERCHARGED);
        send(target, 0);
        if (target instanceof ServerPlayer p) PlayerPowerSyncService.sync(p);
    }

    /** Puts the icon on the body and tells everyone watching how long it has left. */
    private static void refresh(Boost b) {
        int left = (int) Math.max(1, b.until - b.target.level().getGameTime());
        b.target.addEffect(new MobEffectInstance(ModItems.SUPERCHARGED, left, 0, false, false, true));
        send(b.target, left);
    }

    private static void send(LivingEntity target, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, new SuperchargedPayload(target.getId(), ticks));
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (BOOSTS.isEmpty()) return;
        for (Boost b : List.copyOf(BOOSTS.values())) {
            long now = b.target.level().getGameTime();
            if (b.target.isRemoved() || !b.target.isAlive() || now >= b.until) end(b.target);
            else if (now % 40 == 0) refresh(b);
        }
    }

    /** Everything a supercharged body hits, hits harder. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != event.getEntity() && surged(attacker)) event.setAmount(event.getAmount() * DAMAGE);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        Boost b = of(event.getTarget());
        if (b != null && event.getEntity() instanceof ServerPlayer viewer)
            PacketDistributor.sendToPlayer(viewer, new SuperchargedPayload(b.target.getId(),
                    (int) Math.max(1, b.until - b.target.level().getGameTime())));
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) { end(event.getEntity()); }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { end(event.getEntity()); }

    /** The new world's client knows nothing of it yet. */
    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { end(event.getEntity()); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { reset(); }

    /** Forgets every supercharge without ending it (tests, and a server going down). */
    public static void reset() { BOOSTS.clear(); }
}
