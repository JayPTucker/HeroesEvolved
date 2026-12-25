package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Where the world meets a Mirage: blows that find nobody there, blows on somebody off balance, falls, and the hands of someone who is Only Light. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MirageEvents {
    private MirageEvents() {}

    private static boolean light(Player p) { return p instanceof ServerPlayer sp && Shimmers.SHIMMERS.spent(sp) && MirageService.wields(sp); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getAmount() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity by = event.getSource().getEntity() instanceof LivingEntity e && e != t ? e : null;
        if (by == null) return;
        boolean melee = event.getSource().getDirectEntity() == by;
        // A snake round the arm that would have thrown it.
        if (melee && Balance.armless(by)) { missed(event, by); return; }
        if (MirageNodes.losesBlow(by)) { missed(event, by); return; }
        if (t instanceof ServerPlayer p && MirageService.wields(p)) {
            if (melee && MirageNodes.doubts(by, p)) { missed(event, by); return; }
            if (MirageNodes.passes(p, by, melee)) { event.setCanceled(true); return; }
            // Only Light: a foe's fist brings them back too, and that blow counts double.
            if (Shimmers.SHIMMERS.spent(p) && Casts.foe(p, by)) { Heatstroke.touched(p, by); event.setAmount(event.getAmount() * 2); }
        }
        // Off balance: the next blow from whoever fooled them, or a friend of theirs, is a critical one.
        ServerPlayer fooler = Balance.by(t);
        if (fooler != null && by instanceof ServerPlayer striker && Lies.friend(fooler, striker)) {
            Balance.steady(t);
            event.setAmount(event.getAmount() * 1.5F);
            critical(fooler, t);
            MirageNodes.redHanded(fooler, t);
        } else if (by instanceof ServerPlayer striker && MirageService.wields(striker) && MirageNodes.fromNowhere(striker, t)) {
            event.setAmount(event.getAmount() * 1.5F);
            critical(striker, t);
        }
    }
    private static void missed(LivingIncomingDamageEvent event, LivingEntity by) {
        event.setCanceled(true);
        by.level().playSound(null, by.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, by.getSoundSource(), 1, .7F);
    }
    private static void critical(ServerPlayer p, LivingEntity t) {
        MirageService.show(p, Piece.MIR_CRIT, Casts.centre(t), Casts.centre(t).add(t.position().subtract(p.position()).multiply(1, 0, 1)), 1, t);
        MirageService.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .8F);
    }

    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getNewDamage() <= 0) return;
        LivingEntity by = event.getSource().getEntity() instanceof LivingEntity e && e != t ? e : null;
        if (by == null) return;
        if (by instanceof ServerPlayer p && MirageService.wields(p)) MirageNodes.struckBy(p, t, event.getNewDamage());
        Quarrel.struck(by, t);
        if (event.getSource().getDirectEntity() instanceof Projectile shot) MirageNodes.hitBy(shot, t);
    }

    /** A heap of hay that wasn't there, or a fall they never believed in. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void falls(LivingFallEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getDistance() < 4 || event.isCanceled()) return;
        if (t instanceof ServerPlayer p && MirageFinds.eyesUp(p)) { event.setCanceled(true); return; }
        float damage = (float) Math.ceil((event.getDistance() - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SAFE_FALL_DISTANCE)) * event.getDamageMultiplier() * t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER));
        if (MirageNodes.haystack(t, damage)) event.setCanceled(true);
    }

    /** What nobody can find: whoever is in the painting, or inside a building that isn't there; and a night creature that thinks it's morning. */
    @SubscribeEvent public static void hunt(LivingChangeTargetEvent event) {
        LivingEntity to = event.getNewAboutToBeSetTarget(), t = event.getEntity();
        if (to == null || t.level().isClientSide || Casts.boss(t)) return;
        if (to instanceof ServerPlayer p && MirageService.flagged(p, MirageService.PAINTED) || Buildings.any() && Buildings.vacant(to, t) || MirageFinds.dawned(t.level(), t)) event.setCanceled(true);
    }

    // ---- Only Light: hands that go through everything

    @SubscribeEvent public static void attack(AttackEntityEvent event) { if (light(event.getEntity())) through(event.getEntity(), () -> event.setCanceled(true)); }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock event) { if (light(event.getEntity())) through(event.getEntity(), () -> event.setCanceled(true)); }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickItem event) { if (light(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void use(PlayerInteractEvent.EntityInteract event) { if (light(event.getEntity())) through(event.getEntity(), () -> event.setCanceled(true)); }
    @SubscribeEvent public static void dig(PlayerInteractEvent.LeftClickBlock event) { if (light(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void broke(BlockEvent.BreakEvent event) { if (light(event.getPlayer())) event.setCanceled(true); }
    @SubscribeEvent public static void picksUp(ItemEntityPickupEvent.Pre event) { if (light(event.getPlayer())) event.setCanPickup(TriState.FALSE); }
    private static void through(Player p, Runnable then) {
        then.run();
        if (p instanceof ServerPlayer sp) MirageService.say(sp, "mirage.heroesevolved.goes_through");
    }
}
