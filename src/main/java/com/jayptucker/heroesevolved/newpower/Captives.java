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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Bodies held by a new-world power: tied, hung or dazzled. Nothing about them is switched off for good (no
 * {@code setNoAi}, which a crash would leave on a mob for ever): each tick they are told to stay, and a blow they try to
 * land while held is refused. A boss is never held; it is only slowed.
 *
 * <p>Several players may hold one body at once, so every hold is its holder's own: it lasts as long as they made it,
 * whatever anyone else does, and the firmest there is counts. Being dazzled is no hold and never loosens one.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Captives {
    /** ROOTED: the legs only, they can still strike what is in reach. HELD: helpless. HUNG: helpless, kept at a point. BLIND: can't find anyone. */
    public enum How { ROOTED, HELD, HUNG, BLIND }

    /** One player's hold of one kind on one body. */
    public static final class Captive {
        public final LivingEntity body;
        public final ServerPlayer owner;
        public final How how;
        public long until;
        public Vec3 at;
        /** Who a blinded creature turns on instead (Sunblind), or null. */
        public LivingEntity turnedOn;
        Captive(LivingEntity body, ServerPlayer owner, How how) { this.body = body; this.owner = owner; this.how = how; }
        private boolean live(LivingEntity t) { return body == t && now(t) < until; }
    }

    /** By body, in the order the holds began. */
    private static final Map<UUID, List<Captive>> ALL = new HashMap<>();

    private Captives() {}

    private static long now(LivingEntity t) { return t.level().getGameTime(); }

    /** The hold that counts: the firmest there is, and of two alike the one that began last. A dazzled one only if nothing ties it. */
    public static Captive of(LivingEntity t) {
        for (How how : new How[]{How.HUNG, How.HELD, How.ROOTED, How.BLIND}) { Captive c = of(t, how); if (c != null) return c; }
        return null;
    }
    private static Captive of(LivingEntity t, How how) {
        Captive last = null;
        for (Captive c : ALL.getOrDefault(t.getUUID(), List.of())) if (c.how == how && c.live(t)) last = c;
        return last;
    }

    /** Whether anyone holds it like this, whatever else has it. */
    public static boolean is(LivingEntity t, How how) { return of(t, how) != null; }

    /** Tied in any way (not merely blinded). */
    public static boolean bound(LivingEntity t) { Captive c = of(t); return c != null && c.how != How.BLIND; }

    /** Holds {@code t} for {@code ticks}, or longer if {@code owner} already had it longer the same way. Null for one that can't be held. */
    public static Captive hold(ServerPlayer owner, LivingEntity t, How how, int ticks) {
        if (!t.isAlive() || t == owner) return null;
        if (Casts.boss(t)) {
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.min(40, ticks), 1, false, false, true), owner);
            return null;
        }
        // A player is held for less, as every stun in the mod does.
        if (t instanceof ServerPlayer) ticks = how == How.ROOTED ? ticks * 2 / 3 : ticks / 2;
        List<Captive> holds = ALL.computeIfAbsent(t.getUUID(), id -> new ArrayList<>());
        holds.removeIf(c -> !c.live(t));
        Captive mine = null;
        for (Captive c : holds) if (c.owner == owner && c.how == how) mine = c;
        if (mine == null) holds.add(mine = new Captive(t, owner, how));
        mine.until = Math.max(mine.until, now(t) + ticks);
        slow(mine, ticks);
        if (how == How.BLIND && t instanceof ServerPlayer) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, true), owner);
        return mine;
    }
    private static void slow(Captive c, int ticks) {
        c.body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(1, ticks), c.how == How.BLIND ? 1 : 6, false, false, true), c.owner);
    }

    /** Out of everyone's hands: thrown, carried off, rescued or slipped free. A move that only ends lets go of its own ({@link #free(LivingEntity, ServerPlayer)}). */
    public static void free(LivingEntity t) { loosen(t, c -> true); }

    /** {@code owner} lets go of it; whoever else holds it still does. */
    public static void free(LivingEntity t, ServerPlayer owner) { loosen(t, c -> c.owner == owner); }

    /** Nobody is given their eyes back by being let go of: what dazzles them wears off by itself. */
    private static void loosen(LivingEntity t, Predicate<Captive> whose) {
        List<Captive> holds = ALL.get(t.getUUID());
        if (holds == null || !holds.removeIf(c -> c.how != How.BLIND && whose.test(c))) return;
        t.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        for (Captive c : holds) if (c.live(t)) slow(c, (int) (c.until - now(t)));
        if (holds.isEmpty()) ALL.remove(t.getUUID());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (ALL.isEmpty()) return;
        // Copies: a creature told to forget its target can set off anything, another hold included.
        for (UUID id : List.copyOf(ALL.keySet())) {
            List<Captive> holds = ALL.get(id);
            if (holds == null) continue;
            holds.removeIf(c -> !c.body.isAlive() || c.body.isRemoved() || !c.live(c.body));
            if (holds.isEmpty()) { ALL.remove(id); continue; }
            LivingEntity t = holds.getLast().body;
            Captive c = of(t);
            if (c == null) continue;
            if (t instanceof Mob mob) {
                if (c.how == How.HELD || c.how == How.HUNG) mob.setTarget(null);
                else if (is(t, How.BLIND)) mob.setTarget(turnedOn(t));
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
    /** Who a dazzled creature takes for its enemy (Sunblind), or null. */
    private static LivingEntity turnedOn(LivingEntity t) {
        Captive blind = of(t, How.BLIND);
        return blind != null && blind.turnedOn != null && blind.turnedOn.isAlive() ? blind.turnedOn : null;
    }

    /** What is held or blinded can't find anyone new to hunt, however hard they hit it (a Sunblind one finds whoever it was turned on). */
    @SubscribeEvent
    public static void hunt(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        LivingEntity t = event.getEntity(), prey = event.getNewAboutToBeSetTarget();
        if (ALL.isEmpty() || prey == null || t.level().isClientSide) return;
        if (is(t, How.HELD) || is(t, How.HUNG) || is(t, How.BLIND) && prey != turnedOn(t)) event.setCanceled(true);
    }

    /** What is held can't land a blow with its hands; shots already in the air still land. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity attacker) || ALL.isEmpty()) return;
        if (is(attacker, How.HELD) || is(attacker, How.HUNG)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { ALL.clear(); }
}
