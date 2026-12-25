package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Circuit Breaker (Groundkeeper, December 2026): you close a breaker round yourself for
 * {@link ElectroGeometry#BREAKER_TICKS} ticks. The first blow or shot from an enemy that would land on you, or on a friend
 * within {@link ElectroGeometry#BREAKER_REACH} blocks of you, trips it: the blow is grounded (it does nothing, and a shot
 * that carried it falls dead), its force comes back as rungs, and the current runs back into whoever dealt it, if they are
 * within {@link ElectroGeometry#BREAKER_RETURN} blocks and in sight: {@link ElectroGeometry#breakerDamage}, Weakness II for
 * four seconds, and a mob loses its target. One blow trips it; then it is open.
 *
 * <p>Damage that bypasses invulnerability (the void, /kill) is never grounded. A breaker keeps its {@code ServerPlayer}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CircuitBreaker {
    public static final String NODE = "electrokinesis_circuit_breaker";

    private record Breaker(ServerPlayer owner, ServerLevel level, int tier, long until) {}

    private static final Map<UUID, Breaker> CLOSED = new HashMap<>();

    private CircuitBreaker() {}

    public static boolean canUse(ServerPlayer p) { return ElectroService.canStartCast(p) && !closed(p); }

    /** The press: the breaker closes round you. */
    public static boolean close(ServerPlayer p, int tier) {
        if (closed(p)) return false;
        CLOSED.put(p.getUUID(), new Breaker(p, p.serverLevel(), tier, now(p) + ElectroGeometry.BREAKER_TICKS));
        // Fists clenched at the sides as the current closes round the body (Overcharge's brace).
        ArmPosePayload.show(p, ArmPose.ELECTRO_OVERCHARGE, 18);
        ElectroGeometry.show(p.serverLevel(), Piece.ELECTRO_BREAKER, p.position(), p.position(), ElectroGeometry.BREAKER_REACH, p);
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.ELECTRO_POWER_UP.get(), SoundSource.PLAYERS, .7F, 1.1F);
        return true;
    }

    /** Whether {@code p}'s breaker is closed now. */
    public static boolean closed(ServerPlayer p) {
        Breaker b = CLOSED.get(p.getUUID());
        return b != null && now(p) <= b.until;
    }

    /** A blow on someone a closed breaker covers is grounded before it lands. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (CLOSED.isEmpty()) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity attacker)) return;
        LivingEntity victim = event.getEntity();
        for (Breaker b : List.copyOf(CLOSED.values())) {
            ServerPlayer owner = b.owner;
            if (owner.level() != victim.level() || now(owner) > b.until || !PowerRules.canAct(owner)) continue;
            if (victim != owner && (!Allies.allied(owner, victim)
                    || victim.distanceToSqr(owner) > ElectroGeometry.BREAKER_REACH * ElectroGeometry.BREAKER_REACH)) continue;
            if (attacker == owner || attacker == victim || !ElectroService.hostile(owner, attacker)) continue;
            event.setCanceled(true);
            trip(b, victim, attacker, source.getDirectEntity(), event.getAmount());
            return;
        }
    }

    /** The breaker trips: the blow goes to ground, its force into rungs, and the current back up the attacker's arm. */
    private static void trip(Breaker b, LivingEntity victim, LivingEntity attacker, Entity direct, float amount) {
        CLOSED.remove(b.owner.getUUID(), b);
        ServerPlayer owner = b.owner;
        ServerLevel level = b.level;
        Vec3 struck = victim.getBoundingBox().getCenter(), back = attacker.getBoundingBox().getCenter();
        // A shot that carried the blow falls dead.
        if (direct instanceof Projectile shot && direct != attacker) shot.discard();
        Rungs.RUNGS.give(owner, Math.clamp(amount / 4, 1, ElectroGeometry.BREAKER_MOST_RUNGS), false);
        boolean reaches = attacker.isAlive() && attacker.level() == level
                && struck.distanceToSqr(back) <= ElectroGeometry.BREAKER_RETURN * ElectroGeometry.BREAKER_RETURN
                && ElectroService.visible(owner, struck, back);
        // Bound to you, so the breaker round you gives way to it at once.
        ElectroGeometry.seeded(level, Piece.ELECTRO_TRIP, struck, reaches ? back : struck.add(0, .01, 0), victim.getBbWidth(), owner,
                reaches ? 1 : 0);
        ArmPosePayload.show(owner, ArmPose.ELECTRO_RELEASE, 10);
        level.playSound(null, victim.blockPosition(), ModSounds.ELECTRO_FRY.get(), SoundSource.PLAYERS, .9F, 1);
        if (!reaches) return;
        ElectroService.shock(owner, attacker, ElectroGeometry.breakerDamage(b.tier));
        Circuit.link(owner, attacker, 1, true);
        attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1));
        if (attacker instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        level.playSound(null, attacker.blockPosition(), ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, 1, .95F);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (CLOSED.isEmpty()) return;
        long now = server.overworld().getGameTime();
        CLOSED.values().removeIf(b -> now > b.until || b.owner.isRemoved() || b.owner.level() != b.level || !PowerRules.canAct(b.owner));
    }

    public static void forget(ServerPlayer p) { CLOSED.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { CLOSED.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
