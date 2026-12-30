package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The clock everything a mimic does as themselves runs on, and what happens to them: a blow that's on its way in, or has got there.
 * ({@link MimicryService} has the older half: who they've learned from, and being them.)
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MimicEvents {
    private MimicEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        Glimpses.tick(now);
        InStep.tick(now);
        Threads.tick(now);
        MetEveryone.MET.tick(server);
        MimicTravel.tick(server);
        MimicHidden.tick(server);
        MimicPartners.tick(server);
        if (now % 10 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (MimicryService.isMimic(p) && !p.isSpectator()) { Seen.look(p); SameAsYou.rest(p); }
    }

    // ---- A blow on its way
    @SubscribeEvent(priority = EventPriority.HIGH) public static void defense(LivingIncomingDamageEvent event) {
        LivingEntity who = event.getEntity();
        DamageSource source = event.getSource();
        if (who.level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // Whoever's busy copying somebody isn't hitting anybody.
        if (source.isDirect() && source.getEntity() instanceof LivingEntity by && by != who && MimicSkills.copying(by)) { event.setCanceled(true); return; }
        if (MimicPartners.guessedWrong(who, source)) { event.setCanceled(true); return; }
        if (who instanceof ServerPlayer p) {
            if (Feels.knew(p, source)) { event.setCanceled(true); return; }
            if (source.getEntity() instanceof LivingEntity by && by != p && Feels.felt(p, by)) event.setAmount(event.getAmount() * Feels.BRACED);
            if (MimicryService.isMimic(p)) event.setAmount(MimicSkills.fooled(p, source, event.getAmount()));
        }
        float left = Likewise.stops(who, source, event.getAmount());
        if (left <= 0 && event.getAmount() > 0) { event.setCanceled(true); return; }
        event.setAmount(left);
    }
    /** Theirs, and in step: it's that much harder. Last, so that it's the blow as it is. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void offense(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && p != event.getEntity() && !p.level().isClientSide) {
            float more = InStep.extra(p, event.getEntity(), event.getAmount());
            if (more > 0) event.setAmount(event.getAmount() + more);
        }
    }
    @SubscribeEvent public static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;
        Likewise.struck(event.getEntity(), event.getSource(), event.getNewDamage());
        if (event.getSource().getEntity() instanceof ServerPlayer p) MimicUltimates.hit(p, event.getEntity(), event.getNewDamage());
    }
    /** A shield's a guard anybody can see. */
    @SubscribeEvent public static void shield(LivingShieldBlockEvent event) { if (event.getBlocked()) Likewise.guarded(event.getEntity(), null); }
    /** Something with a mimic just behind it can't work out where they've gone. */
    @SubscribeEvent public static void hunts(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && Alongside.behind(p, mob)) event.setCanceled(true);
    }

    // ---- What they leave behind
    /** Everything they had going as themselves is over. */
    public static void stopAll(ServerPlayer p) {
        Casts.forget(p, ModAbilities.MIMICRY_ID);
        MetEveryone.MET.forget(p);
        Glimpses.forget(p); Copies.forget(p); InStep.forget(p); Threads.forget(p); Feels.forget(p); Likewise.forget(p);
        MimicTravel.forget(p); MimicHidden.forget(p); MimicPartners.forget(p); MimicSkills.forget(p); SameAsYou.STYLE.forget(p);
        ArmPosePayload.clear(p);
    }
    private static void gone(Player who) { if (who instanceof ServerPlayer p && MimicryService.isMimic(p)) stopAll(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { gone(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { gone(event.getEntity()); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) gone(p); }
    public static void clear() {
        MetEveryone.MET.clear();
        Glimpses.clear(); Copies.clear(); InStep.clear(); Threads.clear(); Feels.clear(); Likewise.clear();
        MimicTravel.clear(); MimicHidden.clear(); MimicPartners.clear(); MimicSkills.clear(); SameAsYou.STYLE.clear();
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { clear(); }
}
