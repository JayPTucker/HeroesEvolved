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
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The rungs as a modifier for every other ability (Trello #282, when they were a Charge of 0 to 100). With half of them or
 * more at home, the next ability that is not one of Electrokinesis's own (another power, an Echo, a skill or class move)
 * drinks them all and lands harder: +25% for half, rising to +50% for every one, on its damage for {@link #WINDOW} ticks and
 * on the reach of anything that asks {@code Amplification.reach}. Electrokinesis's own moves lay them on the line instead.
 * <p>
 * {@code AbilityUseService} {@link #arm arms} the boost before the press is priced and cast, so the reach it pays for,
 * the reach it travels and the hits it lands while casting all count; it {@link #spend spends} the Charge only once the
 * cast has gone off, and {@link #disarm disarms} it if the press is refused. The boost is that cast's alone: the next
 * ability press, fighting-style strike or dodge, or plain swing ends it ({@link #end}), so nothing after the cast rides
 * on a Charge it already drank.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ChargeBoost {
    /** How long the boosted cast's hits count as boosted: long enough for a thrown or delayed hit to land. */
    public static final int WINDOW = 40;
    /** A boost: armed for a press still being cast, or {@code spent} once that cast went off and drank the Charge. */
    private record Boost(Entity owner, float multiplier, long until, boolean spent) {}
    private static final Map<UUID, Boost> BOOSTS = new HashMap<>();

    private ChargeBoost() {}

    /** +25% with half the rungs home, up to +50% with all of them. */
    public static float multiplier(int charge) {
        return charge < ElectroService.CHARGED ? 1 : 1 + charge / (float) (ElectroService.MAX_CHARGE * 2);
    }

    /**
     * A press is about to be priced and cast. The last cast's boost ends here, whatever this one is. If this one is not
     * Electrokinesis's own and the user has half their rungs home or more, it is boosted from now on (nothing is spent yet). Returns
     * the multiplier it carries (1 when none).
     */
    public static float arm(ServerPlayer player, ResourceLocation power) {
        BOOSTS.remove(player.getUUID());
        int charge = ElectroService.charge(player);
        if (ModAbilities.ELECTROKINESIS_ID.equals(power) || charge < ElectroService.CHARGED) return 1;
        float multiplier = multiplier(charge);
        BOOSTS.put(player.getUUID(), new Boost(player, multiplier, player.serverLevel().getGameTime() + WINDOW, false));
        return multiplier;
    }

    /** The armed press was refused (stamina, a misfire, the action itself): nothing is spent and nothing stays boosted. */
    public static void disarm(ServerPlayer player) {
        Boost b = BOOSTS.get(player.getUUID());
        if (b != null && !b.spent) BOOSTS.remove(player.getUUID());
    }

    /**
     * The armed press went off: it drinks the Charge, and its delayed hits keep the boost for {@link #WINDOW} ticks.
     * Returns the multiplier it got (1 when nothing was armed).
     */
    public static float spend(ServerPlayer player) {
        Boost b = BOOSTS.get(player.getUUID());
        if (b == null || b.spent || b.owner != player) return 1;
        ElectroService.drainCharge(player);
        float multiplier = b.multiplier;
        BOOSTS.put(player.getUUID(), new Boost(player, multiplier, player.serverLevel().getGameTime() + WINDOW, true));
        // The crackle: current runs from the hand that cast, with a snap the caster and everyone near hear.
        Vec3 chest = player.position().add(0, player.getBbHeight() * .6, 0);
        ElectroGeometry.show(player.serverLevel(), Piece.ELECTRO_DRAW, chest, chest, .8 + (multiplier - 1.25) * 2, player);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(),
                SoundSource.PLAYERS, .25F, 1.8F);
        player.displayClientMessage(Component.translatable("electro.heroesevolved.charge_boost",
                Math.round((multiplier - 1) * 100)).withStyle(ChatFormatting.YELLOW), true);
        return multiplier;
    }

    /** Arms and spends at once, for a cast that has already gone off. Returns the multiplier it got (1 when none). */
    public static float cast(ServerPlayer player, ResourceLocation power) {
        arm(player, power);
        return spend(player);
    }

    /** The user struck, dodged or swung on their own: the boost belonged to the cast, so it ends. */
    public static void end(Entity entity) {
        if (entity != null) BOOSTS.remove(entity.getUUID());
    }

    /** The boost the entity's cast carries right now (1 when none). */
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

    /** A plain swing (a sword, a fist) is the user's own blow, not the cast's. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void swing(AttackEntityEvent event) {
        if (!event.isCanceled() && !event.getEntity().level().isClientSide()) end(event.getEntity());
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { BOOSTS.clear(); }

    public static void forget(ServerPlayer player) { BOOSTS.remove(player.getUUID()); }
}
