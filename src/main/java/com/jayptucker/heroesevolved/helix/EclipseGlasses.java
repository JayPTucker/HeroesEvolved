package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.events.EclipseService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Eclipse Glasses (December 2026): card frames with black solar film, worn on the head like Bennet's glasses. While any of
 * the Sun shows round the Moon (the partial phases, before and after totality, and a ring Eclipse from end to end), staring
 * at it for more than {@link #STARE_TICKS} burns a spot in your eyes: blinded a few seconds and reeling. With the
 * glasses on, you can watch the whole thing. Totality itself is safe to look at, as it is in life.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EclipseGlasses extends Item implements Equipable {
    /** How close to the Sun the look must be (cosine of 14 degrees). */
    static final double SUN_CONE = Math.cos(Math.toRadians(14));
    /** Ticks of staring before the glare: a glance is fine. */
    public static final int STARE_TICKS = 30;
    private static final int CHECK = 5;
    /** How far off a hill or a roof can still be in the way (blocks). */
    private static final int SIGHT = 128;

    private static final Map<UUID, Integer> STARING = new HashMap<>();
    private static final Set<UUID> WARNED = new HashSet<>();
    /** How far each player's own Sun leans off the game's path (degrees), for those whose shader pack leans it. */
    private static final Map<UUID, Float> LEANS = new HashMap<>();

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

    /**
     * The way to the Sun, on a path leaning {@code lean} degrees: 0 is the game's own, straight overhead at noon. A shader pack
     * can lean its (Complementary Unbound by 40), and draws its Sun that far from where the game has it: until December
     * 2026 whoever looked right at that one near noon was looking at nothing, and went unhurt.
     */
    public static Vec3 sun(Level level, float lean) {
        double angle = level.getSunAngle(1F), over = Math.toRadians(lean);
        return new Vec3(-Math.sin(angle), Math.cos(angle) * Math.cos(over), -Math.cos(angle) * Math.sin(over));
    }

    /** Whether {@code look} points at the game's own Sun in {@code level} (within the cone). */
    public static boolean atSun(ServerLevel level, Vec3 look) { return at(sun(level, 0), look); }

    private static boolean at(Vec3 sun, Vec3 look) { return sun.y > 0 && look.normalize().dot(sun) >= SUN_CONE; }

    /** {@code player}'s own sky has its Sun on a path that leans this far ({@code network/SunLeanPayload}). */
    public static void leans(ServerPlayer player, float degrees) {
        if (degrees == 0 || !Float.isFinite(degrees)) LEANS.remove(player.getUUID());
        else LEANS.put(player.getUUID(), Mth.clamp(degrees, -80, 80));
    }

    /**
     * Whether staring now would hurt: bare eyes on what is left of the Sun as this player's own screen shows it, with nothing
     * they can't see through in between. (Open sky straight overhead isn't asked for: the Sun shines in under a tree or a porch.)
     */
    public static boolean exposed(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !EclipseService.phaseOver(level).burns()) return false;
        if (worn(player) || player.isSpectator() || player.hasEffect(MobEffects.BLINDNESS) || level.getRainLevel(1) > .5F) return false;
        Vec3 sun = sun(level, LEANS.getOrDefault(player.getUUID(), 0F));
        return at(sun, player.getLookAngle()) && shinesOn(level, player, sun);
    }

    /** Whether nothing stands between {@code player}'s eyes and the Sun, as far as {@link #SIGHT} blocks or the land is loaded. */
    private static boolean shinesOn(ServerLevel level, ServerPlayer player, Vec3 sun) {
        Vec3 from = player.getEyePosition();
        for (int step = 16; step <= SIGHT && from.y < level.getMaxBuildHeight(); step += 16) {
            Vec3 to = player.getEyePosition().add(sun.scale(step));
            if (!level.hasChunkAt(BlockPos.containing(to))) return true;
            if (level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) return false;
            from = to;
        }
        return true;
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        LEANS.remove(event.getEntity().getUUID());
        STARING.remove(event.getEntity().getUUID());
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
            // A blink, or a leaf going by, only takes back as long as it lasted.
            if (!exposed(player)) { STARING.computeIfPresent(player.getUUID(), (id, stared) -> stared > CHECK ? stared - CHECK : null); continue; }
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
