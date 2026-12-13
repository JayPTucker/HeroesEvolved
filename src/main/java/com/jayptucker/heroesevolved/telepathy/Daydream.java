package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telepathy.TelepathyGeometry.*;

/**
 * Daydream (Dreamweaver, December 2026): a dream breathed into the enemy you aim at, up to
 * {@link TelepathyGeometry#DREAM_RANGE} blocks away. For {@link TelepathyGeometry#DREAM_TICKS} it stands lost in it: no
 * target, no blow lands, held where it stood. An enemy that comes within {@link TelepathyGeometry#DREAM_SPREAD} blocks of
 * a dreamer drifts into the same dream (at most {@link TelepathyGeometry#DREAM_MINDS} minds), until the dream ends. Any
 * hurt wakes a dreamer, and a blow that wakes one lands {@link TelepathyGeometry#WAKE_DAMAGE} harder.
 *
 * <p>A player dreams for {@link TelepathyGeometry#DREAM_PLAYER}: slowed almost to a stop, their sight clouded and their
 * hands not their own (no attacks, no items), never anchored. A boss dreams for {@link TelepathyGeometry#DREAM_BOSS}:
 * never slowed, anchored or moved, and its dream doesn't spread. Mobs are re-anchored across the ground every tick (as a
 * held creature is) under a slowness that leaves them no speed, and still fall. Dreams keep their {@code ServerPlayer}
 * and tick on the server tick; the walk over them copies the map and skips what a wake already took.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Daydream {
    /** Slowness a dreaming mob is held under (VII: no speed at all) and a dreaming player (V: a quarter of their pace). */
    private static final int MOB_SLOW = 6, PLAYER_SLOW = 4;

    private static final class Dreamer {
        final LivingEntity body; final Vec3 anchor; final long since, until; final boolean boss;
        Dreamer(LivingEntity body, long since, long until, boolean boss) {
            this.body = body; this.anchor = body.position(); this.since = since; this.until = until; this.boss = boss;
        }
    }
    private static final class Dream {
        final ServerPlayer owner; final ServerLevel level; final long until;
        final Map<UUID, Dreamer> minds = new LinkedHashMap<>();
        Dream(ServerPlayer owner, long until) { this.owner = owner; this.level = owner.serverLevel(); this.until = until; }
    }
    /** Each telepath's dream (a new one replaces the last), and the dream each dreaming body is in. */
    private static final Map<UUID, Dream> DREAMS = new HashMap<>(), DREAMING = new HashMap<>();

    private Daydream() {}

    /** The enemy a dream would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, DREAM_RANGE, t -> TelepathySkills.foe(p, t) && !dreaming(t));
    }

    /** Whether this body is lost in a Daydream now. */
    public static boolean dreaming(LivingEntity t) { return !DREAMING.isEmpty() && DREAMING.containsKey(t.getUUID()); }

    /** Aimed at no enemy mind, the press says so and costs nothing. */
    static boolean cast(ServerPlayer p) {
        LivingEntity t = aim(p);
        if (t == null) {
            p.displayClientMessage(Component.translatable("technique.heroesevolved.daydream.none"), true);
            return false;
        }
        end(p);
        Dream dream = new Dream(p, now(p) + DREAM_TICKS);
        DREAMS.put(p.getUUID(), dream);
        dream(dream, t, hand(p, 1, .5), 1);
        TelepathyFocus.strain(p, 6);
        // The hands weave (Dream Double's own weave), and the dream leaves them.
        ArmPosePayload.show(p, ArmPose.TELE_WEAVE, 20);
        dream.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .6F, .5F);
        return true;
    }

    /** {@code t} drifts into {@code dream}, from {@code from}: {@code how} 1 from the telepath's hand, 2 from a dreamer. */
    private static void dream(Dream dream, LivingEntity t, Vec3 from, int how) {
        long now = now(dream.owner);
        boolean boss = TelepathySkills.boss(t);
        long until = Math.min(dream.until, now + (boss ? DREAM_BOSS : t instanceof ServerPlayer ? DREAM_PLAYER : DREAM_TICKS));
        dream.minds.put(t.getUUID(), new Dreamer(t, now, until, boss));
        DREAMING.put(t.getUUID(), dream);
        int ticks = (int) (until - now);
        if (t instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
        }
        if (!boss) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks + 2,
                t instanceof ServerPlayer ? PLAYER_SLOW : MOB_SLOW, false, false), dream.owner);
        if (t instanceof ServerPlayer other) {
            other.stopUsingItem();
            ScreenTintPayload.send(other, 0x58B08CFF, ticks, ScreenTintPayload.Style.VIGNETTE);
            other.displayClientMessage(Component.translatable("technique.heroesevolved.daydream.player").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        // The dream drifts in; the dreamer's own piece takes over as it arrives.
        show(dream.level, Piece.TELE_DREAM, from, t.getEyePosition(), how, t, dream.owner);
        SetPiecePayload.send(dream.level, Piece.TELE_DREAMING, t.position(), t.position(), dreamingScale(t, boss), t, DREAM_ARRIVE);
        dream.level.playSound(null, t.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7F, .6F);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (DREAMS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (var entry : List.copyOf(DREAMS.entrySet())) {
            Dream dream = entry.getValue();
            if (DREAMS.get(entry.getKey()) != dream) continue;
            boolean gone = dream.owner.isRemoved() || !dream.owner.isAlive();
            for (Dreamer d : List.copyOf(dream.minds.values())) {
                if (dream.minds.get(d.body.getUUID()) != d) continue;
                LivingEntity body = d.body;
                if (gone || now >= d.until || !body.isAlive() || body.isRemoved() || body.level() != dream.level) { wake(dream, d, false); continue; }
                hold(d);
                // Re-sent each second, for anyone who walks into sight of it.
                if (now > d.since && (now - d.since) % 20 == DREAM_ARRIVE)
                    show(dream.level, Piece.TELE_DREAMING, body.position(), body.position(), dreamingScale(body, d.boss), body);
            }
            if (!gone && now % 5 == 0) spread(dream);
            if (dream.minds.isEmpty()) DREAMS.remove(entry.getKey(), dream);
        }
    }

    /** A dreamer's piece's scale: its height, and {@link TelepathyGeometry#DREAM_ALONE} more when its dream can't spread. */
    private static float dreamingScale(LivingEntity body, boolean boss) {
        return Math.min(body.getBbHeight(), 20) + (boss ? DREAM_ALONE : 0);
    }

    /** No target, no swell, and (a mob that isn't a boss) held where the dream found it: across the ground; it still falls. */
    private static void hold(Dreamer d) {
        LivingEntity body = d.body;
        if (body instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
        }
        if (d.boss || body instanceof ServerPlayer) return;
        Vec3 at = body.position();
        if (Math.abs(at.x - d.anchor.x) > .05 || Math.abs(at.z - d.anchor.z) > .05) body.teleportTo(d.anchor.x, at.y, d.anchor.z);
        Vec3 v = body.getDeltaMovement();
        body.setDeltaMovement(0, body.isNoGravity() ? 0 : Math.min(v.y, 0), 0);
    }

    /** An enemy that comes within reach of a dreamer (not a boss's) drifts into the same dream. */
    private static void spread(Dream dream) {
        for (Dreamer d : List.copyOf(dream.minds.values())) {
            if (dream.minds.size() >= DREAM_MINDS) return;
            if (d.boss || dream.minds.get(d.body.getUUID()) != d) continue;
            LivingEntity body = d.body;
            for (LivingEntity t : dream.level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(DREAM_SPREAD),
                    o -> o != body && !dreaming(o) && !TelepathySkills.boss(o) && enemy(o) && TelepathySkills.foe(dream.owner, o)
                            && o.distanceTo(body) <= DREAM_SPREAD)) {
                if (dream.minds.size() >= DREAM_MINDS) return;
                dream(dream, t, body.getEyePosition(), 2);
            }
        }
    }

    /**
     * What a dream spreads to: a monster, a player, or a mob hunting someone. A cow or a villager that wanders by stays
     * awake (aiming the dream at one is the telepath's own choice).
     */
    private static boolean enemy(LivingEntity o) {
        return o instanceof net.minecraft.world.entity.monster.Enemy || o instanceof ServerPlayer
                || o instanceof Mob mob && mob.getTarget() != null;
    }

    /** A dreamer wakes: the hold comes off it, and the dream round its head bursts ({@code struck}: a blow woke it). */
    private static void wake(Dream dream, Dreamer d, boolean struck) {
        LivingEntity body = d.body;
        dream.minds.remove(body.getUUID(), d);
        DREAMING.remove(body.getUUID(), dream);
        MobEffectInstance slow = body.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (!d.boss && slow != null && slow.getAmplifier() == (body instanceof ServerPlayer ? PLAYER_SLOW : MOB_SLOW))
            body.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (body.isRemoved() || !body.isAlive()) return;
        show(dream.level, Piece.TELE_WAKE, body.getEyePosition(), body.getEyePosition(), struck ? 2 : 1, body);
        if (body instanceof ServerPlayer other)
            other.displayClientMessage(Component.translatable("technique.heroesevolved.daydream.woke"), true);
    }

    /** A dreamer can't take a target. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void target(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && dreaming(event.getEntity())) event.setCanceled(true);
    }

    /** A dreamer's blows (and shots it loosed) don't land. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blows(LivingIncomingDamageEvent event) {
        if (!DREAMING.isEmpty() && event.getSource().getEntity() instanceof LivingEntity attacker && dreaming(attacker)) event.setCanceled(true);
    }

    /**
     * Any hurt wakes a dreamer, and a blow that does lands harder. Late (LOW), after what multiplies a blow and after
     * anything that cancels one: a blow that never lands wakes nobody.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (DREAMING.isEmpty() || event.getAmount() <= 0) return;
        LivingEntity victim = event.getEntity();
        Dream dream = DREAMING.get(victim.getUUID());
        if (dream == null) return;
        Dreamer d = dream.minds.get(victim.getUUID());
        if (d == null) { DREAMING.remove(victim.getUUID(), dream); return; }
        boolean blow = event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim;
        if (blow) event.setAmount(event.getAmount() + WAKE_DAMAGE);
        wake(dream, d, blow);
    }

    /** A dreaming player's hands aren't their own. */
    @SubscribeEvent
    public static void attack(AttackEntityEvent event) { if (dreaming(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickItem event) { if (dreaming(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent
    public static void using(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer p && dreaming(p)) event.setCanceled(true);
    }

    /** The telepath's dream ends with them (death, logout, the power taken): every dreamer wakes. */
    public static void forget(ServerPlayer p) { end(p); }

    private static void end(ServerPlayer p) {
        Dream dream = DREAMS.remove(p.getUUID());
        if (dream != null) for (Dreamer d : List.copyOf(dream.minds.values())) wake(dream, d, false);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { DREAMS.clear(); DREAMING.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
