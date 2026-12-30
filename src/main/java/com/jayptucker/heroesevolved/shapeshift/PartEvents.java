package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** What somebody's parts do for them when no key's pressed: their fists, their skin, their feet, and who takes them for a cousin. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PartEvents {
    private static final Map<UUID, Long> PRICKED = new HashMap<>();
    private PartEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post e) { Followers.tick(); if (e.getServer().getTickCount() % 100 == 0) PRICKED.clear(); }

    // ---- Being hit
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCanceled()) return;
        DamageSource s = e.getSource();
        if (ShapeshiftService.eggshell(p)) { if (!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true); return; }
        if (HideMoves.bounces(p, s)) { e.setCanceled(true); return; }
        Parts.Worn hide = Parts.PARTS.worn(p, Slot.HIDE);
        if (s.is(DamageTypeTags.IS_FALL) && (Casts.running(p, LegMoves.Leap.class) != null || Casts.running(p, LegMoves.Cat.class) != null || Casts.running(p, HideMoves.Bounce.class) != null || Casts.running(p, HeadMoves.Dive.class) != null
                || Parts.PARTS.keeps(p, PartKind.SPRINGS) || Parts.PARTS.keeps(p, PartKind.JELLY) || ShapeHidden.lands(p))) { e.setCanceled(true); return; }
        if (hide == null || !Parts.PARTS.kept(p, Slot.HIDE) || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || s.is(DamageTypes.STARVE) || s.is(DamageTypes.DROWN)) return;
        e.setAmount(e.getAmount() * PartGeometry.KEPT_HIDE);
        // Jelly: an arrow goes in, thinks about it, and comes out again.
        if (hide.kind == PartKind.JELLY && s.getDirectEntity() instanceof Projectile shot && !shot.isRemoved() && p.getRandom().nextBoolean()) {
            Shots.turn(shot, shot.getDeltaMovement().scale(-1).normalize(), p);
            ShapeMoves.sound(p, p.position(), SoundEvents.SLIME_BLOCK_HIT, 1, .7F);
            e.setCanceled(true);
        }
    }
    /** Spines: whoever hit them wishes they hadn't. */
    @SubscribeEvent public static void pricks(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof LivingEntity foe) || e.getSource().getDirectEntity() != foe || foe == p || !Parts.PARTS.keeps(p, PartKind.SPINES)) return;
        long now = Reserve.now(p);
        if (now - PRICKED.getOrDefault(foe.getUUID(), -1000L) < PartGeometry.SPINES_AGAIN || !StyleHits.hostile(p, foe)) return;
        PRICKED.put(foe.getUUID(), now);
        StyleHits.hurt(foe, p.damageSources().thorns(p), 2 + .4F * ShapeMoves.tier(p));
        ShapeMoves.sound(p, foe.position(), SoundEvents.PUFFER_FISH_STING, 1, 1);
    }

    /** Eight of Them: nothing knocks anybody off legs like those. */
    @SubscribeEvent public static void shoved(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Parts.PARTS.worn(p, Slot.LEGS) != null && ShapeshiftSkills.has(p, ShapeshiftSkills.EIGHT)) e.setCanceled(true);
    }

    // ---- Hitting
    /** Every punch is its punch: an arm they're keeping (or were lent), and horns if they're running. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void punch(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.isCanceled() || StyleHits.dealing()) return;
        LivingEntity t = e.getEntity();
        if (t != p) Followers.all(p, t);
        if (e.getSource().getDirectEntity() != p || !e.getSource().is(DamageTypes.PLAYER_ATTACK) || !ShapeMoves.foe(p, t) || t == p) return;
        Parts.Worn arm = Parts.PARTS.worn(p, Slot.ARM);
        var way = ShapeMoves.away(p.position(), t.position(), ShapeMoves.forward(p));
        float full = p.getAttackStrengthScale(.5F);
        if (arm != null && Parts.PARTS.kept(p, Slot.ARM)) {
            boolean fresh = Parts.PARTS.fresh(p, arm, t);
            float own = 3 + .8F * ShapeMoves.tier(p);
            e.setAmount(Math.max(e.getAmount(), own * full) * (fresh ? (float) PartGeometry.FRESH_HITS : 1));
            if (full > .8F) { arm.used = true; ShapeMoves.after(p, 0, () -> { if (t.isAlive()) ShapeMoves.trick(p, t, arm.kind, .5, way); }); ShapeMoves.herd(p, t); }
        }
        if (Parts.PARTS.keeps(p, PartKind.HORNS) && p.isSprinting() && full > .8F) ShapeMoves.after(p, 0, () -> { if (t.isAlive()) ShapeMoves.trick(p, t, PartKind.HORNS, .5, way); });
    }

    // ---- Digging
    /** A claw's for dirt and a club's for stone. Better than a hand, and never better than the right tool. */
    private static float digs(Parts.Worn arm, BlockState s) {
        if (arm.kind == PartKind.CLUB) return s.is(BlockTags.MINEABLE_WITH_PICKAXE) ? 6 : s.is(BlockTags.MINEABLE_WITH_AXE) ? 4 : 1;
        if (arm.kind == PartKind.CLAW) return s.is(BlockTags.MINEABLE_WITH_SHOVEL) ? 7 : s.is(BlockTags.MINEABLE_WITH_AXE) || s.is(BlockTags.MINEABLE_WITH_HOE) ? 5 : 1;
        return 1;
    }
    @SubscribeEvent public static void dig(PlayerEvent.BreakSpeed e) {
        SeenParts.Seen seen = e.getEntity().level().isClientSide ? SeenParts.of(e.getEntity().getId()) : null;
        float digs = 1;
        if (e.getEntity() instanceof ServerPlayer p) { Parts.Worn arm = Parts.PARTS.kept(p, Slot.ARM) ? Parts.PARTS.worn(p, Slot.ARM) : null; if (arm != null) digs = digs(arm, e.getState()); }
        else if (seen != null) { var arm = seen.part(Slot.ARM, e.getEntity().level().getGameTime()); if (arm != null && arm.kept()) digs = digs(new Parts.Worn(Slot.ARM, arm.form(), arm.kind(), 0, 0), e.getState()); }
        if (digs > 1 && e.getEntity().getMainHandItem().getDestroySpeed(e.getState()) <= 1) e.setNewSpeed(e.getNewSpeed() * digs);
    }
    @SubscribeEvent public static void harvest(PlayerEvent.HarvestCheck e) {
        BlockState s = e.getTargetBlock();
        if (!e.canHarvest() && e.getEntity() instanceof ServerPlayer p && Parts.PARTS.kept(p, Slot.ARM) && Parts.PARTS.has(p, PartKind.CLUB) && s.is(BlockTags.MINEABLE_WITH_PICKAXE) && !s.is(BlockTags.NEEDS_DIAMOND_TOOL) && !s.is(BlockTags.NEEDS_IRON_TOOL)) e.setCanHarvest(true);
    }

    // ---- Who takes them for whom
    @SubscribeEvent public static void target(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob mob)) return;
        if (Followers.with(p, mob) || Parts.PARTS.cousin(p, mob) && mob.getLastHurtByMob() != p && !Casts.boss(mob)) { e.setNewAboutToBeSetTarget(null); return; }
        if (Parts.PARTS.blended(p) && mob.distanceToSqr(p) > PartGeometry.BLEND_SEEN * PartGeometry.BLEND_SEEN) e.setNewAboutToBeSetTarget(null);
    }
    @SubscribeEvent public static void seen(LivingEvent.LivingVisibilityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Parts.PARTS.blended(p)) e.modifyVisibility(.25);
    }

    // ---- Paws
    /** Nothing hears them: a sculk sensor least of all. */
    @SubscribeEvent public static void heard(VanillaGameEvent e) { if (e.getCause() instanceof ServerPlayer p && Parts.PARTS.quiet(p)) e.setCanceled(true); }
    @SubscribeEvent public static void steps(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity e) {
        if (e.getEntity() instanceof ServerPlayer p && Parts.PARTS.quiet(p) && e.getSound() != null && e.getSound().value().getLocation().getPath().contains("step")) e.setCanceled(true);
    }
    /** Asked by {@code mixin/PawsMixin} on both sides: plates and tripwires don't feel them. */
    public static boolean weightless(net.minecraft.world.entity.Entity e) { return e instanceof ServerPlayer p && p.getServer() != null && Parts.PARTS.quiet(p); }

    // ---- Coming and going
    @SubscribeEvent public static void sees(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer p) {
            var v = Parts.PARTS.payload(p);
            if (v.flags() != 0 || !v.parts().isEmpty()) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer, v);
        }
    }
    /** A boss they've beaten is a trophy; and a thing beaten with its own attack is a lesson. */
    @SubscribeEvent public static void died(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && p != e.getEntity() && Parts.owns(p)) ShapeHidden.killed(p, e.getEntity());
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) Bestiary.forget(p); }
}
