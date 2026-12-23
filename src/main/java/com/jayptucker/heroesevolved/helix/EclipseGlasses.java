package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.events.EclipseService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Eclipse Glasses (December 2026): card frames with black solar film, worn on the head like Bennet's glasses. While the
 * Moon is still crossing the Sun (the Eclipse's partial phases, before and after totality), staring at the Sun from under
 * open sky for more than {@link #STARE_TICKS} burns a spot in your eyes: blinded a few seconds and reeling. With the
 * glasses on, you can watch the whole thing. Totality itself is safe to look at, as it is in life.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EclipseGlasses extends Item implements Equipable {
    /** How close to the Sun the look must be (cosine of 14 degrees). */
    static final double SUN_CONE = Math.cos(Math.toRadians(14));
    /** Ticks of staring before the glare: a glance is fine. */
    public static final int STARE_TICKS = 30;
    private static final int CHECK = 5;

    private static final Map<UUID, Integer> STARING = new HashMap<>();
    private static final Set<UUID> WARNED = new HashSet<>();

    public EclipseGlasses(Properties properties) { super(properties); }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }

    @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_GENERIC; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.eclipse_glasses.desc").withStyle(ChatFormatting.GRAY));
    }

    /** Whether {@code player} wears a pair. */
    public static boolean worn(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(HelixItems.ECLIPSE_GLASSES.get());
    }

    /** Whether {@code look} points at the Sun in {@code level} (within the cone). */
    public static boolean atSun(ServerLevel level, Vec3 look) {
        float angle = level.getSunAngle(1F);
        Vec3 sun = new Vec3(-Math.sin(angle), Math.cos(angle), 0);
        return sun.y > 0 && look.normalize().dot(sun) >= SUN_CONE;
    }

    /** Whether staring now would hurt: a partial phase of the sun overhead, under open sky, bare-eyed. */
    public static boolean exposed(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        EclipseTimeline.Phase phase = EclipseService.phaseOver(level);
        if (phase != EclipseTimeline.Phase.APPROACH && phase != EclipseTimeline.Phase.DEPARTURE) return false;
        if (worn(player) || player.isSpectator() || player.hasEffect(MobEffects.BLINDNESS)) return false;
        return level.canSeeSky(BlockPos.containing(player.getEyePosition())) && atSun(level, player.getLookAngle());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % CHECK != 0) return;
        if (!EclipseService.isActive(server) && !EclipseService.isActive(server, EclipseSky.NEW)) {
            STARING.clear();
            WARNED.clear();
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!exposed(player)) { STARING.remove(player.getUUID()); continue; }
            int stared = STARING.merge(player.getUUID(), CHECK, Integer::sum);
            if (stared < STARE_TICKS) continue;
            STARING.remove(player.getUUID());
            glare(player);
        }
    }

    /** The burn: blinded and reeling, a hiss, and (once an Eclipse) the hint. */
    public static void glare(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false, true));
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, player.getSoundSource(), 0.5F, 1.6F);
        if (WARNED.add(player.getUUID()))
            player.sendSystemMessage(Component.translatable("eclipse.heroesevolved.glare").withStyle(ChatFormatting.GOLD));
    }
}
