package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the old End's two rewards do in every other world. An Anchor of Return in the hand takes back whoever falls out of the world to
 * the last ground they stood on (in the old End, to the refuge: {@link EndEvents#anchor}); a Worldline Sigil takes its
 * holder, once, to where they last died ({@link #back}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WayBack {
    /** How far round the place they died somewhere to stand is looked for. */
    private static final int NEAR = 6;
    /** The last ground each player stood on. */
    private static final Map<UUID, GlobalPos> GROUND = new HashMap<>();

    private WayBack() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % 10 != 0 || !p.onGround() || p.isPassenger() || !p.isAlive()) return;
        BlockPos on = p.blockPosition();
        if (stands(p.serverLevel(), on)) GROUND.put(p.getUUID(), GlobalPos.of(p.level().dimension(), on));
    }

    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) { GROUND.remove(event.getEntity().getUUID()); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void fell(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension().equals(Level.END) || !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) return;
        GlobalPos ground = GROUND.get(p.getUUID());
        if (ground == null || !ground.dimension().equals(p.level().dimension())) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack anchor = p.getItemInHand(hand);
            if (!anchor.is(ModItems.ANCHOR_OF_RETURN.get())) continue;
            anchor.shrink(1);
            event.setCanceled(true);
            p.setHealth(Math.max(2, p.getMaxHealth() * .35F));
            arrive(p, p.serverLevel(), ground.pos());
            p.displayClientMessage(Component.translatable("item.heroesevolved.anchor_of_return.saved").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            BossLocks.lift(p);
            return;
        }
    }

    /** A Worldline Sigil, anywhere in the new world: back to where {@code p} last died. A lang key's last part if it can't, or null. */
    static @Nullable String back(ServerPlayer p) {
        GlobalPos died = p.getLastDeathLocation().orElse(null);
        if (died == null || !NewWorld.is(died.dimension())) return "nowhere";
        ServerLevel level = p.server.getLevel(died.dimension());
        if (level == null || CutsceneGuard.watching(p)) return "nowhere";
        if (Dungeons.in(p) || !Dungeons.mayReach(level, p.level() == level ? p.position() : Vec3.ZERO, Vec3.atBottomCenterOf(died.pos()))) return "sealed";
        BlockPos stand = near(level, died.pos());
        if (stand == null) return "no_ground";
        arrive(p, level, stand);
        return null;
    }

    private static void arrive(ServerPlayer p, ServerLevel level, BlockPos at) {
        flash(p);
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(level, at.getX() + .5, at.getY(), at.getZ() + .5, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        p.clearFire();
        // Whatever ended them there may still be there.
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, false, true));
        flash(p);
    }

    private static void flash(ServerPlayer p) {
        p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, .3, .6, .3, .2);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1, 1.4F);
    }

    /** Somewhere to stand near {@code pos}, nearest first, or null. */
    private static @Nullable BlockPos near(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.withinManhattan(pos, NEAR, NEAR, NEAR)) if (stands(level, at)) return at.immutable();
        // Out of the bottom of the world, or up in the air: on top of whatever is there.
        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        return top.getY() > level.getMinBuildHeight() && stands(level, top) ? top : null;
    }

    private static boolean stands(ServerLevel level, BlockPos at) {
        return level.getWorldBorder().isWithinBounds(at) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)
                && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                && level.getFluidState(at).isEmpty() && level.getFluidState(at.above()).isEmpty();
    }
}
