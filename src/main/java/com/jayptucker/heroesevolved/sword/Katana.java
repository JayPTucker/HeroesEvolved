package com.jayptucker.heroesevolved.sword;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SwordWornPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Hiro's sword as it is carried and swung: which cut follows which, who has it on their back, and telling everyone else.
 * Only the look and the sound: the blow, its reach, its recovery and its enchantments are vanilla's ({@code Player.attack}).
 *
 * <p>The player swinging sees their cut on the click ({@code client/KatanaClient}) and says which it was
 * ({@code network/SwordMovePayload}); the server passes it to everyone watching ({@link #show}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Katana {
    /** Ticks after a cut in which the next one follows on from it, and the fewest between two: a quicker click still hits
     *  as vanilla has it, but the cut being made is finished first. */
    public static final int FOLLOWS = 20, SOONEST = 6;
    /** How often the server looks who is carrying it. */
    private static final int LOOK = 4;

    private static final Map<ServerPlayer, Boolean> WORN = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> SHOWN = new WeakHashMap<>();

    private Katana() {}

    public static boolean is(ItemStack stack) { return stack.is(ModItems.HIRO_SWORD.get()); }

    /** Whether it is in their main hand, the hand that swings. */
    public static boolean ready(LivingEntity body) { return is(body.getMainHandItem()); }

    /** Whether it is in either hand, and so out of its sheath. */
    public static boolean drawn(LivingEntity body) { return is(body.getMainHandItem()) || is(body.getOffhandItem()); }

    /** Whether they have it at all, on their back or in hand: anywhere in their inventory, or on the cursor in a menu. */
    public static boolean carries(Player player) {
        if (drawn(player) || is(player.containerMenu.getCarried())) return true;
        for (ItemStack stack : player.getInventory().items) if (is(stack)) return true;
        return false;
    }

    /**
     * The cut after {@code last} (null for none), {@code since} ticks ago. Down from the shoulder, back up the same line,
     * flat across, then both hands straight down, and round again: each starts where the one before ends. On the run it is a
     * thrust, and coming down out of a jump the two-handed one.
     */
    public static ArmPose next(ArmPose last, int since, boolean running, boolean falling) {
        if (falling) return ArmPose.KATANA_KARATAKE;
        if (running) return ArmPose.KATANA_TSUKI;
        if (last == null || since > FOLLOWS) return ArmPose.KATANA_KESA;
        return switch (last) {
            case KATANA_KESA -> ArmPose.KATANA_KIRIAGE;
            case KATANA_KIRIAGE -> ArmPose.KATANA_YOKO;
            case KATANA_YOKO -> ArmPose.KATANA_KARATAKE;
            default -> ArmPose.KATANA_KESA;
        };
    }

    /** How long a gesture plays, in ticks. */
    public static int length(ArmPose pose) {
        return pose == ArmPose.KATANA_DRAW ? KatanaMotion.DRAW : pose == ArmPose.KATANA_SHEATHE ? KatanaMotion.SHEATHE : KatanaMotion.CUT;
    }

    /** What a gesture sounds like as it starts. */
    public static SoundEvent sound(ArmPose pose) {
        return switch (pose) {
            case KATANA_DRAW -> ModSounds.KATANA_DRAW.get();
            case KATANA_SHEATHE -> ModSounds.KATANA_SHEATHE.get();
            case KATANA_KARATAKE -> ModSounds.KATANA_HEAVY.get();
            default -> ModSounds.KATANA_CUT.get();
        };
    }

    /** One of the cuts' own pitch, so a chain isn't one sound four times. */
    public static float pitch(ArmPose pose) {
        return switch (pose) {
            case KATANA_KIRIAGE -> 1.08F;
            case KATANA_YOKO -> .94F;
            case KATANA_TSUKI -> 1.16F;
            default -> 1;
        };
    }

    /** {@code player} made this move on their own screen: shows it to everyone watching them. */
    public static void show(ServerPlayer player, ArmPose pose) {
        if (!KatanaMotion.owns(pose) || !player.isAlive() || player.isSpectator() || !carries(player)) return;
        Integer last = SHOWN.get(player);
        int gap = KatanaMotion.cut(pose) ? SOONEST - 2 : 1;       // two ticks' grace: packets bunch up on the way
        if (last != null && player.tickCount - last < gap && player.tickCount >= last) return;
        SHOWN.put(player, player.tickCount);
        ArmPosePayload.showOthers(player, pose, length(pose));
        player.level().playSound(player, player.getX(), player.getY() + 1, player.getZ(), sound(pose), SoundSource.PLAYERS, .8F, pitch(pose));
        com.jayptucker.heroesevolved.time.HangingCuts.swung(player, pose);
    }

    /** Whether everyone has been told {@code player} has the sword. */
    public static boolean worn(ServerPlayer player) { return WORN.getOrDefault(player, false); }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % LOOK != 0) return;
        look(player);
    }

    /** Tells everyone if {@code player} has picked the sword up or let it go since they were last told. */
    public static void look(ServerPlayer player) {
        boolean worn = !player.isSpectator() && carries(player);
        if (worn == worn(player)) return;
        WORN.put(player, worn);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SwordWornPayload(player.getId(), worn));
    }

    @SubscribeEvent
    public static void watched(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer worn && event.getEntity() instanceof ServerPlayer watcher)
            PacketDistributor.sendToPlayer(watcher, new SwordWornPayload(worn.getId(), worn(worn)));
    }
}
