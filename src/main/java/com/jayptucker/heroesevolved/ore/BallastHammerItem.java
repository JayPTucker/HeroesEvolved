package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.SimpleTier;

import java.util.List;

/**
 * The Ballast Hammer: a pick so heavy that the wall round what it hits comes away too, three blocks by three ({@link #mineBlock};
 * hold Sneak for just the one), and a weapon that hits the ground instead: use it standing, and everything round you is hurt and
 * thrown ({@link Weight#slam}).
 */
public final class BallastHammerItem extends PickaxeItem {
    public static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2800, 6.5F, 4, 14, () -> Ingredient.of(OreItems.BALLAST_INGOT.get()));
    /** Ticks between two slams, the fall one is worth, and what it wears off the hammer. */
    public static final int RESTS = 60, WEARS = 3;
    public static final float FALL = 9;
    /** Nothing this many times harder than the block that was hit comes away with it. */
    private static final float HARDER = 2.5F;
    /** Whose hammer is taking the blocks round one now: those are not hit in their turn. */
    private static final ThreadLocal<Boolean> AT_IT = ThreadLocal.withInitial(() -> false);

    public BallastHammerItem(Tier tier, Properties properties) { super(tier, properties); }

    @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        boolean did = super.mineBlock(stack, level, state, pos, miner);
        if (AT_IT.get() || !(miner instanceof ServerPlayer p) || p.isShiftKeyDown() || !stack.isCorrectToolForDrops(state) || state.getDestroySpeed(level, pos) <= 0) return did;
        AT_IT.set(true);
        try {
            float hard = Math.max(.5F, state.getDestroySpeed(level, pos)) * HARDER;
            for (BlockPos at : round(pos, Direction.getNearest(p.getLookAngle()))) {
                BlockState beside = level.getBlockState(at);
                if (stack.isEmpty() || beside.isAir() || beside.hasBlockEntity() || !stack.isCorrectToolForDrops(beside) || beside.getDestroySpeed(level, at) < 0 || beside.getDestroySpeed(level, at) > hard) continue;
                // As if each were mined by hand, so claims, drops and enchantments all have their say.
                p.gameMode.destroyBlock(at);
            }
        } finally {
            AT_IT.set(false);
        }
        return did;
    }

    /** The eight blocks round {@code pos}, in the face that somebody looking {@code way} sees. */
    static List<BlockPos> round(BlockPos pos, Direction way) {
        Direction.Axis a = way.getAxis();
        return BlockPos.betweenClosedStream(pos.offset(a == Direction.Axis.X ? 0 : -1, a == Direction.Axis.Y ? 0 : -1, a == Direction.Axis.Z ? 0 : -1),
                pos.offset(a == Direction.Axis.X ? 0 : 1, a == Direction.Axis.Y ? 0 : 1, a == Direction.Axis.Z ? 0 : 1)).map(BlockPos::immutable).filter(b -> !b.equals(pos)).toList();
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.onGround()) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, RESTS);
        if (player instanceof ServerPlayer p) {
            Weight.slam(p, FALL);
            stack.hurtAndBreak(WEARS, p, LivingEntity.getSlotForHand(hand));
        }
        player.swing(hand, true);
        return InteractionResultHolder.consume(stack);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.ballast_hammer.does").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.ballast_hammer.slam").withStyle(ChatFormatting.GRAY));
    }
}
