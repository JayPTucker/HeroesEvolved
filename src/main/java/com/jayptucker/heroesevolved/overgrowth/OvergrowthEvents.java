package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

/** Where the world touches a garden: blows that a plant takes, answers or feels, bone meal, and crops nobody tramples. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OvergrowthEvents {
    private OvergrowthEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity by = event.getSource().getEntity() instanceof LivingEntity e && e != t ? e : null;
        // Leaves, webs and thorns that grow wild do their planter no harm.
        if (t instanceof ServerPlayer p && NewPowers.wields(p, NewPowers.OVERGROWTH) && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)) { event.setCanceled(true); return; }
        if (t instanceof ServerPlayer p && Wild.wooden(p)) event.setAmount(event.getAmount() * .5F);
        if (!Garden.any()) { asleep(event, t); return; }
        if (by != null && event.getSource().getDirectEntity() == by && Tendril.wide(by)) {
            // The vine round its arm pulls the blow wide.
            event.setCanceled(true);
            by.level().playSound(null, by.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, by.getSoundSource(), 1, .7F);
            return;
        }
        if (Tree.inside(t)) {
            event.setCanceled(true);
            if (by != null) t.level().playSound(null, t.blockPosition(), SoundEvents.WOOD_HIT, t.getSoundSource(), 1, .8F);
            return;
        }
        if (by != null && t instanceof ServerPlayer p && Hedge.parried(p, by)) { event.setCanceled(true); return; }
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && shaded(t)) { event.setCanceled(true); t.clearFire(); return; }
        asleep(event, t);
    }
    private static void asleep(LivingIncomingDamageEvent event, LivingEntity t) {
        if (event.getAmount() > 0 && OvergrowthNodes.wakes(t)) event.setAmount(event.getAmount() * 2);
    }

    /** Cool Shade: beside a friend's hedge or under their tree nobody burns, and the flare's heat can't reach them. */
    public static boolean shaded(LivingEntity t) {
        if (!Garden.any()) return false;
        for (Plant g : Garden.near(t.level(), t.position(), 14)) {
            if (g.kind != GrowthGeometry.Kind.HEDGE && g.kind != GrowthGeometry.Kind.TREE || !Garden.friend(g.p, t) || !OvergrowthService.has(g.p, "cool_shade")) continue;
            if (g.kind == GrowthGeometry.Kind.HEDGE ? g.distance(t.position()) < 2.2 : GrowthGeometry.flat(g.root, t.position()) < Math.max(1.5, GrowthGeometry.crown(g.growth, g.size))) return true;
        }
        return false;
    }

    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getNewDamage() <= 0) return;
        OvergrowthNodes.hurt(t);
        LivingEntity by = event.getSource().getEntity() instanceof LivingEntity e && e != t ? e : null;
        if (by == null || !Garden.any()) return;
        for (Burr b : Burr.worn(t)) {
            if (b.is(GrowthGeometry.ASLEEP)) { if (Garden.foe(b.p, by)) b.leap(by); }
            // In flower on a foe: every friend who strikes them mends a little.
            else if (b.blossoming() && Garden.friend(b.p, by) && by.getHealth() < by.getMaxHealth() && t.level().getGameTime() - by.getPersistentData().getLong("heroesevolved_burr_mended") >= 10) {
                by.getPersistentData().putLong("heroesevolved_burr_mended", t.level().getGameTime());
                Garden.mended(b.p, by, 1, b.heart());
            }
        }
        if (event.getSource().getDirectEntity() == by) Hedge.behind(t, by);
    }

    @SubscribeEvent public static void trample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && NewPowers.wields(p, NewPowers.OVERGROWTH)) event.setCanceled(true);
    }

    /** Shut in the wood, nobody strikes. */
    @SubscribeEvent public static void attack(AttackEntityEvent event) { if (event.getEntity() instanceof ServerPlayer p && Wild.wooden(p)) event.setCanceled(true); }

    @SubscribeEvent public static void blink(EntityTeleportEvent event) {
        if (Garden.any() && event.getEntity() instanceof LivingEntity t && !(t instanceof Player) && !t.level().isClientSide && !(event instanceof EntityTeleportEvent.TeleportCommand) && OvergrowthNodes.pinned(t)) event.setCanceled(true);
    }

    @SubscribeEvent public static void note(NoteBlockEvent.Play event) {
        if (Garden.any() && event.getLevel() instanceof ServerLevel level) Finds.tend(level, Vec3.atCenterOf(event.getPos()), 9, null, 40);
    }

    // ---- Bone meal: anyone may bring a plant on

    @SubscribeEvent public static void meal(PlayerInteractEvent.RightClickItem event) { if (fed(event)) { event.setCancellationResult(InteractionResult.SUCCESS); event.setCanceled(true); } }
    @SubscribeEvent public static void meal(PlayerInteractEvent.RightClickBlock event) { if (fed(event)) { event.setCancellationResult(InteractionResult.SUCCESS); event.setCanceled(true); } }
    private static boolean fed(PlayerInteractEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer who) || !event.getItemStack().is(Items.BONE_MEAL) || !Garden.any()) return false;
        Vec3 eye = who.getEyePosition(), end = eye.add(who.getLookAngle().scale(who.blockInteractionRange()));
        Plant best = null;
        double least = 1e9;
        for (Plant g : Garden.near(who.level(), who.position(), 8)) for (AABB box : g.body()) {
            var at = box.inflate(.15).clip(eye, end);
            if (at.isPresent() && at.get().distanceToSqr(eye) < least) { least = at.get().distanceToSqr(eye); best = g; }
        }
        if (best == null || !best.feed()) return false;
        if (!who.getAbilities().instabuild) event.getItemStack().shrink(1);
        OvergrowthService.show(best.p, Piece.OG_GREEN, best.root, best.root.add(0, 1, 0), 1.4, null);
        OvergrowthService.sound(best.p, best.root, SoundEvents.BONE_MEAL_USE, 1, 1);
        who.swing(event.getHand(), true);
        return true;
    }
}
