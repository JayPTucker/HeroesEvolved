package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * An Inheritance Core in a charged Eclipse Chestplate: one blow that would have killed its wearer doesn't. It takes all the
 * armour's Corona, and it rests for {@link #RESTS} before it can again.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Inheritance {
    /** Ten minutes. */
    public static final int RESTS = 12_000;
    /** How much of their health they are left with. */
    public static final float LEFT = .35F;

    /** Whose core was awake as the last blow fell on them, and the tick it did: the armour soaks a blow with all it has, so by the end of one that kills it is empty. */
    private static final Map<ServerPlayer, Integer> AWAKE = new WeakHashMap<>();

    private Inheritance() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void struck(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Gifts.core(p) == Gift.INHERITANCE) AWAKE.put(p, p.server.getTickCount());
    }

    private static boolean awake(ServerPlayer p) {
        Integer at = AWAKE.remove(p);
        return Gifts.core(p) == Gift.INHERITANCE || at != null && at == p.server.getTickCount() && p.getItemBySlot(EquipmentSlot.CHEST).get(OreItems.CORE.get()) == Gift.INHERITANCE;
    }

    /** Before anything counts the death (a fight's lives, a mission, keeping an inventory): there isn't one. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !awake(p)) return;
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        long now = p.server.overworld().getGameTime();
        if (now < chest.getOrDefault(OreItems.CORE_RESTS.get(), 0L)) return;
        chest.set(OreItems.CORE_RESTS.get(), now + RESTS);
        event.setCanceled(true);
        EclipseArmour.drain(p, EclipseArmour.SET);
        p.setHealth(Math.max(2, p.getMaxHealth() * LEFT));
        p.clearFire();
        p.invulnerableTime = 40;
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 2));
        p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 90, .3, .6, .3, .35);
        p.serverLevel().sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.1, p.getZ(), 1, 0, 0, 0, 0);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, .8F, .7F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1, 1.4F);
        p.displayClientMessage(Component.translatable("ore.heroesevolved.inheritance.saved").withStyle(s -> s.withColor(Gift.INHERITANCE.color)), true);
        BossLocks.lift(p);
    }
}
