package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Where the ice gets in between: a blow before it lands, a shot before it hits, a still's own ticks. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class StillEvents {
    private record Last(java.util.UUID foe, float blow) {}
    private static final java.util.Map<java.util.UUID, Last> LAST = new java.util.HashMap<>();
    private StillEvents() {}
    /** The last blow {@code foe} threw at {@code p}, or nothing if somebody else has since (Glacier Fall). */
    static float lastBlow(ServerPlayer p, LivingEntity foe) { Last l = LAST.get(p.getUUID()); return l != null && l.foe.equals(foe.getUUID()) ? l.blow : 0; }
    static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); }
    static void clear() { LAST.clear(); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ticking(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide && Stills.paused(event.getEntity())) event.setCanceled(true);
    }

    /** Before anything else has a say: a breath that is waiting, dead calm, a plate; and a caster's own blow on somebody in the ice. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity hit = event.getEntity();
        if (hit instanceof ServerPlayer q && event.getSource().getEntity() instanceof LivingEntity foe && CryoMoves.mine(q)) LAST.put(q.getUUID(), new Last(foe.getUUID(), event.getAmount()));
        if (hit instanceof ServerPlayer p && event.getSource().getEntity() instanceof LivingEntity from && from != p && CryoMoves.mine(p)) {
            Snows.struckAt(p, from);
            boolean melee = event.getSource().getDirectEntity() == from && !event.getSource().is(DamageTypeTags.IS_EXPLOSION);
            Catches.Breath breath = melee ? Casts.running(p, Catches.Breath.class) : null;
            if (breath != null && breath.takes(from, event.getAmount()) || melee && Bands.BANDS.surging(p) && Stills.blow(p, p, from, event.getAmount()) != null
                    || CryoNodes.plate(p, event.getAmount())) { event.setCanceled(true); return; }
        }
        Still in = Stills.holding(hit);
        if (in != null && in.kind == Still.Kind.FOE && event.getSource().getEntity() == in.owner && in.cracks < 0 && !CryoService.isApplyingColdDamage()) Stills.crack(in, 1);
    }

    @SubscribeEvent public static void impact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof BlockHitResult block && Sculpts.hit(event.getProjectile(), block.getBlockPos())) event.setCanceled(true);
    }
    @SubscribeEvent public static void shoved(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && CryoNodes.stores(p, event.getStrength(), new net.minecraft.world.phys.Vec3(-event.getRatioX(), 0, -event.getRatioZ()))) event.setCanceled(true);
    }
    @SubscribeEvent public static void landed(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && CryoHidden.landed(p, event.getDistance())) event.setCanceled(true);
    }
    /** A swing caught in the ice: they can walk, but that arm isn't going anywhere until it's shaken off. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void swings(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Stills.numbed(p)) { Stills.tug(p); event.setCanceled(true); }
    }
    @SubscribeEvent public static void jumps(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Stills.numbed(p)) Stills.tug(p);
    }
}
