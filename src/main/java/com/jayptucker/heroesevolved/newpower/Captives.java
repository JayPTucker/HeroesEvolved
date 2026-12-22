package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Bodies held by a new-world power: tied, hung or dazzled. Nothing about them is switched off for good (no
 * {@code setNoAi}, which a crash would leave on a mob for ever): each tick they are told to stay, and a blow they try to
 * land while held is refused. A boss is never held; it is only slowed.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Captives {
    /** ROOTED: the legs only, they can still strike what is in reach. HELD: helpless. HUNG: helpless, kept at a point. BLIND: can't find anyone. */
    public enum How { ROOTED, HELD, HUNG, BLIND }

    public static final class Captive {
        public final LivingEntity body;
        public final ServerPlayer owner;
        public How how;
        public long until;
        public Vec3 at;
        /** Who a blinded creature turns on instead (Sunblind), or null. */
        public LivingEntity turnedOn;
        Captive(LivingEntity body, ServerPlayer owner, How how, long until) { this.body = body; this.owner = owner; this.how = how; this.until = until; }
    }

    private static final Map<UUID, Captive> ALL = new HashMap<>();

    private Captives() {}

    private static long now(LivingEntity t) { return t.level().getGameTime(); }

    public static Captive of(LivingEntity t) {
        Captive c = ALL.get(t.getUUID());
        return c != null && c.body == t && now(t) < c.until ? c : null;
    }

    public static boolean is(LivingEntity t, How how) { Captive c = of(t); return c != null && c.how == how; }

    /** Tied in any way (not merely blinded). */
    public static boolean bound(LivingEntity t) { Captive c = of(t); return c != null && c.how != How.BLIND; }

    /** Holds {@code t} for {@code ticks}, or longer if it was already held longer the same way. Null for one that can't be held. */
    public static Captive hold(ServerPlayer owner, LivingEntity t, How how, int ticks) {
        if (!t.isAlive() || t == owner) return null;
        if (Casts.boss(t)) {
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.min(40, ticks), 1, false, false, true), owner);
            return null;
        }
        // A player is held for less, as every stun in the mod does.
        if (t instanceof ServerPlayer) ticks = how == How.ROOTED ? ticks * 2 / 3 : ticks / 2;
        Captive old = of(t);
        Captive c = old != null && old.how.ordinal() >= how.ordinal() && old.how != How.BLIND ? old : new Captive(t, owner, how, 0);
        c.how = how == How.BLIND && c != old ? How.BLIND : c.how.ordinal() < how.ordinal() ? how : c.how;
        c.until = Math.max(c.until, now(t) + ticks);
        ALL.put(t.getUUID(), c);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(1, ticks), how == How.BLIND ? 1 : 6, false, false, true), owner);
        if (how == How.BLIND && t instanceof ServerPlayer) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, true), owner);
        return c;
    }

    public static void free(LivingEntity t) {
        if (ALL.remove(t.getUUID()) != null) t.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Iterator<Captive> it = ALL.values().iterator(); it.hasNext(); ) {
            Captive c = it.next();
            LivingEntity t = c.body;
            if (!t.isAlive() || t.isRemoved() || now(t) >= c.until) { it.remove(); continue; }
            if (t instanceof Mob mob) {
                if (c.how != How.ROOTED) mob.setTarget(c.how == How.BLIND && c.turnedOn != null && c.turnedOn.isAlive() ? c.turnedOn : null);
                if (c.how != How.BLIND) mob.getNavigation().stop();
            }
            Vec3 v = t.getDeltaMovement();
            switch (c.how) {
                case ROOTED, HELD -> { if (t.onGround() && v.horizontalDistanceSqr() > .0025) StyleMotion.push(t, new Vec3(v.x * .2, Math.min(v.y, 0), v.z * .2)); }
                case HUNG -> {
                    t.resetFallDistance();
                    if (c.at != null) StyleMotion.push(t, c.at.subtract(t.position()).scale(.28));
                }
                default -> {}
            }
        }
    }

    /** What is held or blinded can't find anyone new to hunt, however hard they hit it (a Sunblind one finds whoever it was turned on). */
    @SubscribeEvent
    public static void hunt(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (ALL.isEmpty() || event.getNewAboutToBeSetTarget() == null || event.getEntity().level().isClientSide) return;
        Captive c = of(event.getEntity());
        if (c != null && c.how != How.ROOTED && event.getNewAboutToBeSetTarget() != c.turnedOn) event.setCanceled(true);
    }

    /** What is held can't land a blow with its hands; shots already in the air still land. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity attacker) || ALL.isEmpty()) return;
        Captive c = of(attacker);
        if (c != null && (c.how == How.HELD || c.how == How.HUNG)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { ALL.clear(); }
}
