package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Noon Glass, the Director's (docs/the-director.md): by day, use it on ground under open sky and noon comes down there,
 * a moment after its ring closes. It is no power: it costs no stamina, works for anyone and in a dampener's field, and
 * has to cool. It needs the sun, so not at night, in rain, or under a roof. Crouching with it in the ring at Noonday once
 * the flare is turned brings its owner's old fight back ({@link Turning}).
 */
public final class NoonGlassItem extends Item {
    static final double RANGE = 24, RADIUS = 2.5;
    static final int WARN = 14, COOLDOWN = 240;
    static final float HURT = 10;
    private record Falling(ServerPlayer by, ServerLevel level, Vec3 at, int lands) {}
    private static final List<Falling> FALLING = new ArrayList<>();

    public NoonGlassItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.pass(stack);
        if (NoonFight.now() != null && NoonFight.now().fighters().contains(p)) return refuse(p, stack, "busy");
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return refuse(p, stack, "far");
        Vec3 at = hit.getLocation();
        if (!lit(p.serverLevel(), at)) return refuse(p, stack, "dark");
        cast(p, at);
        p.getCooldowns().addCooldown(this, COOLDOWN);
        p.swing(hand, true);
        return InteractionResultHolder.consume(stack);
    }

    private static InteractionResultHolder<ItemStack> refuse(ServerPlayer p, ItemStack stack, String why) {
        p.displayClientMessage(Component.translatable("item.heroesevolved.noon_glass." + why).withStyle(ChatFormatting.GRAY), true);
        return InteractionResultHolder.fail(stack);
    }

    /** Whether the sun reaches {@code at}: by day, no rain, nothing over it. */
    static boolean lit(ServerLevel level, Vec3 at) {
        BlockPos over = BlockPos.containing(at.x, at.y + 1, at.z);
        return level.dimensionType().hasSkyLight() && level.isDay() && !level.isRainingAt(over) && level.canSeeSky(over);
    }

    static void cast(ServerPlayer p, Vec3 at) {
        ServerLevel level = p.serverLevel();
        SetPiecePayload.sendSeeded(level, Piece.NOON_RING_MARK, at, at, (float) RADIUS, null, 0, WARN);
        Telegraphs.circle(level, at, RADIUS, WARN);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, .7F);
        FALLING.add(new Falling(p, level, at, level.getServer().getTickCount() + WARN));
    }

    static void tick(int now) {
        for (Falling f : List.copyOf(FALLING)) if (now >= f.lands) { FALLING.remove(f); land(f); }
    }
    static void stop() { FALLING.clear(); }

    private static void land(Falling f) {
        if (f.by.isRemoved()) return;
        SetPiecePayload.send(f.level, Piece.NOON_RING, f.at, f.at.add(0, 24, 0), (float) RADIUS, null);
        f.level.playSound(null, f.at.x, f.at.y, f.at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, .8F);
        for (LivingEntity e : f.level.getEntitiesOfClass(LivingEntity.class, new AABB(f.at, f.at).inflate(RADIUS + 1, 4, RADIUS + 1), e -> e != f.by && Allies.foe(f.by, e)
                && NoonGeometry.flat(e.position(), f.at) <= RADIUS + e.getBbWidth() / 2)) {
            e.hurt(f.level.damageSources().indirectMagic(f.by, f.by), HURT);
            e.igniteForSeconds(4);
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.noon_glass.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.noon_glass.use").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("item.heroesevolved.noon_glass.again").withStyle(ChatFormatting.DARK_GRAY));
    }
}
