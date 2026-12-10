package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Charge as a modifier for every other ability (Trello #282). Past halfway, the next ability that is not one of
 * Electrokinesis's own (another power, an Echo, a skill or class move) drinks all the Charge and lands harder: +25% at
 * 50, rising to +50% at 100, on its damage for {@link #WINDOW} ticks and on the reach of anything that asks
 * {@code Amplification.reach}. Electrokinesis's own moves keep their Charged and Overcharged uses instead.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ChargeBoost {
    /** How long the boosted cast's hits count as boosted: long enough for a thrown or delayed hit to land. */
    public static final int WINDOW = 40;
    private record Boost(Entity owner, float multiplier, long until) {}
    private static final Map<UUID, Boost> BOOSTS = new HashMap<>();

    private ChargeBoost() {}

    /** +25% at 50 Charge up to +50% at 100. */
    public static float multiplier(int charge) {
        return charge < ElectroService.CHARGED ? 1 : 1 + charge / (float) (ElectroService.MAX_CHARGE * 2);
    }

    /**
     * An ability was just used. If it is not Electrokinesis's own and the user holds Charged or more, the Charge is
     * spent on it. Returns the multiplier it got (1 when nothing was spent).
     */
    public static float cast(ServerPlayer player, ResourceLocation power) {
        if (ModAbilities.ELECTROKINESIS_ID.equals(power) || ElectroService.charge(player) < ElectroService.CHARGED) return 1;
        float multiplier = multiplier(ElectroService.drainCharge(player));
        BOOSTS.put(player.getUUID(), new Boost(player, multiplier, player.serverLevel().getGameTime() + WINDOW));
        // The crackle: current runs from the hand that cast, with a snap the caster and everyone near hear.
        Vec3 chest = player.position().add(0, player.getBbHeight() * .6, 0);
        ElectroGeometry.show(player.serverLevel(), Piece.ELECTRO_DRAW, chest, chest, .8 + (multiplier - 1.25) * 2, player);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(),
                SoundSource.PLAYERS, .25F, 1.8F);
        player.displayClientMessage(Component.translatable("electro.heroesevolved.charge_boost",
                Math.round((multiplier - 1) * 100)).withStyle(ChatFormatting.YELLOW), true);
        return multiplier;
    }

    /** The boost the entity's last cast carries right now (1 when none). */
    public static float boost(Entity entity) {
        if (entity == null) return 1;
        Boost b = BOOSTS.get(entity.getUUID());
        return b == null || b.owner != entity || entity.level().getGameTime() >= b.until ? 1 : b.multiplier;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof LivingEntity && attacker != event.getEntity()) {
            float boost = boost(attacker);
            if (boost > 1) event.setAmount(event.getAmount() * boost);
        }
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { BOOSTS.clear(); }

    public static void forget(ServerPlayer player) { BOOSTS.remove(player.getUUID()); }
}
