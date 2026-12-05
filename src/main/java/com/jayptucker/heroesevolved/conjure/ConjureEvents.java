package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Where coats and conjured armour meet the game: the tick, blows, digging, watchers and logging out. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ConjureEvents {
    private ConjureEvents() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Imbue.tick(event.getServer());
        ConjuredArmor.tick(event.getServer());
    }

    /** A melee swing of a coated tool: its element and bonus, before armour. Power moves and sweeps by other means don't count. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void blow(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getEntity() instanceof ServerPlayer attacker)
                || source.getDirectEntity() != attacker || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || com.jayptucker.heroesevolved.electro.ElectroService.isDealingPowerDamage()) return;
        LivingEntity target = event.getEntity();
        if (target == attacker) return;
        event.setAmount(Imbue.blow(attacker, target, event.getAmount()));
    }

    /** A blow that reached a body in conjured armour wears the piece it struck. */
    @SubscribeEvent
    public static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && ConjuredArmor.wearing(player))
            ConjuredArmor.struck(player, event.getSource(), event.getOriginalDamage());
    }

    @SubscribeEvent
    public static void dig(PlayerEvent.BreakSpeed event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            float k = Imbue.digSpeed(player, event.getState());
            if (k != 1) event.setNewSpeed(event.getNewSpeed() * k);
        }
    }

    @SubscribeEvent
    public static void drops(BlockDropsEvent event) {
        if (!event.isCanceled() && event.getBreaker() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level)
            Imbue.dug(player, level, event.getState(), event.getDrops());
    }

    @SubscribeEvent
    public static void watched(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer player)
            ConjureSync.tracked(viewer, player);
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Imbue.forget(player);
            ConjuredArmor.forget(player);
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        Imbue.clear();
        ConjuredArmor.clear();
    }
}
