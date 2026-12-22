package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.weapons.Jamming;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** What an old thing no longer does, asked wherever the game would use it; and honeycomb, which is the answer to all of it. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EntropyEvents {
    /** A blow this heavy breaks an old place by itself, for half the hurt: anybody's. */
    private static final float HARD = 3;

    private EntropyEvents() {}

    /** Before the Supers' and other powers' answers (LOW and NORMAL), after what refuses a blow outright (HIGHEST). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0) return;
        DamageSource harm = event.getSource();
        if (harm.is(Places.GAVE_WAY)) return;
        Entity by = harm.getEntity();
        if (by instanceof LivingEntity striker && striker != victim) {
            // Whatever it tries is the thing that goes.
            if (TakenApart.struck(striker)) { event.setCanceled(true); return; }
            Places.Body b = Places.of(striker);
            if (b != null && by == harm.getDirectEntity()) {
                if (EntropyNodes.isBrittle(striker) && b.owner != null) { EntropyNodes.snapped(striker); Places.ripen(b.owner, striker, Place.HOLDS); later(b.owner, striker, 1); event.setAmount(event.getAmount() * .5F); }
                else if (b.state[Place.HOLDS.ordinal()] >= Places.OLD) {
                    event.setAmount(event.getAmount() * .5F);
                    // Blunt: it breaks on the next thing it hits, whatever that is.
                    if (b.state[Place.HOLDS.ordinal()] == Places.OLD && b.owner != null && EntropyService.has(b.owner, "blunt")) later(b.owner, striker, .7);
                }
            }
        }
        BareHand.blow(event, victim);
        if (event.isCanceled()) return;
        if (victim instanceof ServerPlayer p && Dust.statue(p)) Dust.stir(p);
        Places.Body b = Places.of(victim);
        if (b == null) return;
        if (b.state[Place.CHEST.ordinal()] >= Places.OLD) event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, armour) -> 0F);
        // Any hard blow breaks one old place, whoever's it is.
        if (event.getAmount() >= HARD && harm.getDirectEntity() != null && b.count(Places.OLD) > 0 && (b.owner != null || b.worn())) {
            LivingEntity striker = by instanceof LivingEntity one ? one : null;
            Place at = where(b, harm);
            ServerPlayer on = b.owner != null ? b.owner : victim instanceof ServerPlayer self ? self : null;
            if (at != null && on != null && b.brokeAt != victim.level().getGameTime()) { b.brokeAt = victim.level().getGameTime(); EntropyService.after(on, 1, () -> Places.breaks(striker, victim, at.bit(), .5)); }
        }
    }
    private static void later(ServerPlayer p, LivingEntity t, double k) { EntropyService.after(p, 1, () -> Places.breaks(p, t, Place.HOLDS.bit(), k)); }
    /** The old place the blow came in at, or else any. */
    private static Place where(Places.Body b, DamageSource harm) {
        Vec3 from = harm.getSourcePosition();
        if (from != null) {
            double up = Math.clamp((harm.getDirectEntity().getEyeY() - b.body.getY()) / b.body.getBbHeight() - .15, 0, 1);
            Place at = Place.at(up, 0);
            if (b.state[at.ordinal()] == Places.OLD) return at;
        }
        for (Place at : new Place[]{Place.CHEST, Place.HOLDS, Place.HEAD, Place.LEGS}) if (b.state[at.ordinal()] == Places.OLD) return at;
        return null;
    }

    /** A bow that won't draw, a shield that won't lift, a bottle that slips out of stiff fingers. */
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || !Places.old(t, Place.HOLDS)) return;
        event.setCanceled(true);
        drops(t);
    }
    /** Losing Its Grip: it drops the next thing it tries to use, and that is the end of what it was holding. */
    private static boolean drops(LivingEntity t) {
        Places.Body b = Places.of(t);
        if (b == null || b.owner == null || b.state[Place.HOLDS.ordinal()] != Places.OLD || !EntropyService.has(b.owner, "losing_its_grip")) return false;
        t.level().playSound(null, t.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.PLAYERS, 1, .6F);
        later(b.owner, t, .7);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void joins(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot)) return;
        if (shot.getOwner() instanceof LivingEntity by) {
            if (TakenApart.struck(by)) { event.setCanceled(true); return; }
            Places.Body b = Places.of(by);
            // A shot or a spell out of an old hand falls at its feet.
            if (b != null && b.state[Place.HOLDS.ordinal()] == Places.OLD && drops(by)) {
                EntropyService.show(b.owner, Piece.ENT_POWDER, shot.position(), shot.position().add(0, -1, 0), .5, null);
                event.setCanceled(true);
                return;
            }
        }
        EntropyNodes.through(shot);
    }

    /** An old head can't see past six blocks; and nobody looks twice at a statue. */
    @SubscribeEvent public static void looks(LivingChangeTargetEvent event) {
        LivingEntity at = event.getNewAboutToBeSetTarget(), by = event.getEntity();
        if (at == null || by.level().isClientSide) return;
        if (Places.old(by, Place.HEAD) && !Casts.boss(by) && at.distanceToSqr(by) > 36) event.setCanceled(true);
        else if (Dust.statue(at)) event.setCanceled(true);
    }

    /** It has been in there for years: it coughs. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void blast(ExplosionEvent.Start event) {
        Entity bomb = event.getExplosion().getDirectSourceEntity();
        if (!HiddenHands.isDud(bomb) || !(event.getLevel() instanceof ServerLevel level)) return;
        event.setCanceled(true);
        Vec3 at = bomb.getBoundingBox().getCenter();
        com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(level, Piece.ENT_DUD, at, at.add(0, 1, 0), 3, null, 0, 2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.4F, .6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, .7F, .6F);
    }

    /** Rusted solid as it is; and a print left on a door, a lever or a step for whoever touches it next. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void clicks(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = event.getPos();
        if (HiddenHands.seized(p.serverLevel(), pos)) {
            event.setCanceled(true);
            p.serverLevel().playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1, .6F);
            p.displayClientMessage(Component.translatable("entropy.heroesevolved.rusted_solid"), true);
            return;
        }
        EntropyNodes.touched(p, pos);
        if (event.getItemStack().isEmpty()) Dust.stir(p);
    }

    // ---- Being seen, and leaving

    @SubscribeEvent public static void seen(PlayerEvent.StartTracking event) { if (event.getEntity() instanceof ServerPlayer viewer && viewer.connection != null) Places.tell(viewer, event.getTarget()); }
    @SubscribeEvent public static void leaves(EntityLeaveLevelEvent event) { if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity t) Places.left(t); }

    // ---- Honeycomb

    /** Rubbed on in the inventory, the way a bundle is filled: honeycomb on the cursor, right click on the thing. */
    @SubscribeEvent public static void rubs(ItemStackedOnOtherEvent event) {
        ItemStack comb = event.getCarriedItem(), on = event.getStackedOnItem();
        if (event.getClickAction() != net.minecraft.world.inventory.ClickAction.SECONDARY || !(comb.getItem() instanceof HoneycombItem) || on.isEmpty() || !on.isDamageableItem() || Wax.on(on) >= Wax.TOUCHES || !event.getSlot().allowModification(event.getPlayer())) return;
        Wax.rub(on);
        comb.shrink(1);
        event.getPlayer().playSound(SoundEvents.HONEYCOMB_WAX_ON, .8F, 1);
        event.setCanceled(true);
    }
    @SubscribeEvent public static void reads(ItemTooltipEvent event) {
        int left = Wax.on(event.getItemStack());
        if (left > 0) event.getToolTip().add(1, Component.translatable("entropy.heroesevolved.waxed_item", left).withStyle(ChatFormatting.GOLD));
    }

    /** The gun of anyone whose hand has rusted: their own client is told by the effect, since it is what stops the trigger. */
    static void jams(LivingEntity t) { if (t.level().getGameTime() % 10 == 0 && Places.old(t, Place.HOLDS)) Jamming.jam(t, 24, null); }
}
