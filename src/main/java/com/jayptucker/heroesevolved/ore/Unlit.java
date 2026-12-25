package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.expansion.Signatures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Nightglass's one rule: it is only there in the dark. The ore can be seen only where no light falls on it, and in the
 * dark whoever has its gift can't be seen at all ({@link #hidden}): monsters look past them, the Endborn don't come for
 * them ({@code nights/Nights.fair}), and they see by it themselves. Light gives them away, and so does striking somebody.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Unlit {
    /** The brightest it may be round someone for the dark to hide them, and for the ore to show. */
    public static final int DARK = 4;
    /** How near a monster has to be to find them all the same, and how long a blow gives them away. */
    public static final double FELT = 2;
    public static final int SEEN = 100;
    /** Night vision fades in its last ten seconds, so it is given again before that. */
    private static final int SIGHT = 320, AGAIN = 230;

    private Unlit() {}

    /** How bright it is at {@code pos}, 0 to 15: lamps, and as much of the sky as there is at this hour. */
    public static int light(Level level, BlockPos pos) { return level.getMaxLocalRawBrightness(pos); }

    /** Whether the dark hides {@code body} now: the dark there is, or the dark out of a friend's flask. */
    public static boolean hidden(LivingEntity body) {
        return (Gifts.has(body, Gift.NIGHT) && light(body.level(), BlockPos.containing(body.getEyePosition())) <= DARK || Flasks.dark(body))
                && !body.isOnFire() && !body.hasGlowingTag() && (body.getLastHurtMob() == null || body.tickCount - body.getLastHurtMobTimestamp() > SEEN);
    }

    /** Whether {@code body} is hidden from {@code by}: not from what it can touch, nor from a boss. */
    static boolean from(LivingEntity body, LivingEntity by) { return hidden(body) && by.distanceToSqr(body) > FELT * FELT && !Signatures.boss(by); }

    @SubscribeEvent
    public static void targeted(LivingChangeTargetEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getNewAboutToBeSetTarget() instanceof Player p) || event.getEntity().getLastHurtByMob() == p) return;
        if (from(p, event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void looked(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player p && hidden(p)) event.modifyVisibility(.05);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % 10 != 0 || !p.isAlive() || p.isSpectator() || !Gifts.has(p, Gift.NIGHT)) return;
        if (light(p.level(), BlockPos.containing(p.getEyePosition())) <= DARK) {
            MobEffectInstance sight = p.getEffect(MobEffects.NIGHT_VISION);
            if (sight == null || sight.getDuration() < AGAIN && !sight.isInfiniteDuration()) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT, 0, true, false, false));
        }
        // What was already after them loses them.
        if (!hidden(p)) return;
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p && m.getLastHurtByMob() != p))
            if (from(p, mob)) { mob.setTarget(null); mob.getNavigation().stop(); }
    }
}
