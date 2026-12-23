package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashSet;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** Where the game asks a Heavyweight something: a blow on its way, a fall, a shove, a jump, a breath, somebody getting off. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HeavyweightEvents {
    /** A blow this hard on whoever holds a player makes them let go. */
    private static final float LETS_GO = 6;
    /** What a load does for whoever carries it on that side, and how far down a real fall begins. */
    private static final double SIDE = .35, DEEP = 4;
    private HeavyweightEvents() {}

    private static boolean wields(ServerPlayer p) { return NewPowers.wields(p, NewPowers.HEAVYWEIGHT); }

    /** Whoever was away while the home they sleep in was moved. */
    @SubscribeEvent public static void joined(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) WholeHouse.joined(p); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (victim instanceof ServerPlayer p && wields(p)) {
            if (GotIt.catches(p, source)) { event.setCanceled(true); return; }
            if (IsThatAll.buried(p)) { event.setAmount(event.getAmount() * .2F); return; }
        }
        Vec3 from = source.getSourcePosition();
        if (from == null) return;
        for (GotIt.Hold hold : Casts.all(GotIt.Hold.class)) {
            if (hold.level != victim.level() || victim != hold.p && !Allies.allied(hold.p, victim) || source.getEntity() == hold.p) continue;
            if (!hold.covers(victim, from, source.is(DamageTypeTags.IS_PROJECTILE))) continue;
            hold.took(from, event.getAmount());
            event.setCanceled(true);
            return;
        }
        if (victim instanceof ServerPlayer p && wields(p) && source.is(DamageTypeTags.IS_PROJECTILE) && cover(p, from, event.getAmount())) event.setCanceled(true);
    }
    /** Good Cover: a shot from the side they are loaded on hits what they are carrying. */
    private static boolean cover(ServerPlayer p, Vec3 from, float amount) {
        if (!has(p, "good_cover")) return false;
        Vec3 dir = com.jayptucker.heroesevolved.combat.StyleHits.level(p), right = com.jayptucker.heroesevolved.combat.StyleHits.right(dir), to = from.subtract(p.getEyePosition()).normalize();
        boolean rightHanded = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        for (Load.Held h : Load.of(p)) {
            if (h.kind == Load.Kind.FRIEND) continue;
            int seat = h.heft.seat();
            boolean covers = switch (seat) {
                case HeavyweightGeometry.MAIN -> to.dot(right) * (rightHanded ? 1 : -1) > SIDE;
                case HeavyweightGeometry.OFF -> to.dot(right) * (rightHanded ? -1 : 1) > SIDE;
                case HeavyweightGeometry.OVER -> to.y > SIDE;
                default -> false;
            };
            if (!covers) continue;
            if (h.living() != null) Casts.hurt(p, h.living(), amount * .8);
            show(p, com.jayptucker.heroesevolved.styles.Piece.HEAVY_KNOCK, h.middle(), from, .8, null, 1);
            sound(p, h.middle(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, .7F, .7F);
            return true;
        }
        return false;
    }

    /** A hard enough blow loosens the hands that hold a player. */
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        WaitForIt.struck(p, event.getSource().getSourcePosition());
        com.jayptucker.heroesevolved.entropy.TreadLightly.struck(p);
        if (event.getNewDamage() < LETS_GO) return;
        for (Load.Held h : Load.of(p)) if (h.kind == Load.Kind.FOE && h.body instanceof ServerPlayer) { Load.drop(h); say(p, "heavyweight.heroesevolved.loosened"); }
    }

    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (event.getEntity().level().isClientSide) return;
        // What is on somebody's shoulder falls with them, and they are what lands.
        if (Load.heldBy(event.getEntity()) != null) { event.setCanceled(true); return; }
        if (!(event.getEntity() instanceof ServerPlayer p) || !wields(p) || event.getDistance() < DEEP || !has(p, "good_landing")) return;
        float far = event.getDistance();
        event.setCanceled(true);
        if (Casts.running(p, ComeDown.Leap.class) != null || Casts.running(p, ComeDown.Drop.class) != null || Casts.running(p, GotIt.Hold.class) != null) return;
        pose(p, com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_LAND, 16);
        ComeDown.land(p, p.position(), far, 2.5 + Math.min(7, far * .2), 2.2 + Math.min(2.5, far * .06), new HashSet<>());
    }

    @SubscribeEvent public static void knocked(LivingKnockBackEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (event.getEntity() instanceof ServerPlayer p && Load.light(p)) event.setStrength(event.getStrength() * 1.8F);
        else if (HeavyweightNodes.borne(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void jump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && wields(p)) HeavyweightNodes.jumped(p);
    }

    /** Sea Floor: one breath lasts three times as long. */
    @SubscribeEvent public static void breathe(LivingBreatheEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !event.canBreathe() && wields(p) && Load.weight(p) >= 2 && p.tickCount % 3 != 0) event.setConsumeAirAmount(0);
    }

    /** A foe on a shoulder doesn't step off by sneaking; they kick free ({@link Load}). */
    @SubscribeEvent public static void off(EntityMountEvent event) {
        if (event.getLevel().isClientSide || !event.isDismounting() || !(event.getEntityBeingMounted() instanceof HeftEntity heft) || heft.isRemoved()) return;
        Load.Held h = Load.heldBy(event.getEntityMounting());
        if (h != null && h.heft == heft && h.kind == Load.Kind.FOE && h.body.isAlive() && !h.body.isRemoved() && h.owner.isAlive() && !h.owner.isRemoved() && h.owner.level() == h.body.level()) event.setCanceled(true);
    }

    /** Many Hands: a friend's empty hand picks things up. */
    @SubscribeEvent public static void touch(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !HeavyweightUltimates.ManyHands.touch(p, event.getTarget(), null)) return;
        event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
    }
    @SubscribeEvent public static void touch(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !HeavyweightUltimates.ManyHands.touch(p, null, event.getPos())) return;
        event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
