package com.jayptucker.heroesevolved.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * What is left of Hiro's sword once Sylar's dying strike shatters it (time/TimeCrack; docs/2.0-plan.md, "Hiro's
 * sword"): the hilt and the broken blade, in the holder's hands or wherever the sword lay. Kept like a relic (nothing
 * destroys it, it never despawns, the void gives it back), and the way back is closed. It is at the back of the belt of a Worldwalker
 * who carries it, or of anybody else who has put it on ({@link RelicsWorn}). Drawn from the
 * sword's own parts (tools/generate-hiro-sword.py).
 */
public final class HiroSwordShardsItem extends Item {
    private static final int HOLDS = 72000;

    public HiroSwordShardsItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override public boolean canBeHurtBy(ItemStack stack, net.minecraft.world.damagesource.DamageSource source) { return false; }
    @Override public int getEntityLifespan(ItemStack stack, net.minecraft.world.level.Level level) { return Integer.MAX_VALUE; }
    @Override public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        if (com.jayptucker.heroesevolved.worldwalking.Hilt.lies(entity)) return true;
        RelicsWorn.fell(stack);
        Relics.keep(entity);
        return false;
    }
    @Override public boolean isFoil(ItemStack stack) { return RelicsWorn.put(stack); }

    @Override public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity holder, int slot, boolean held) {
        if (holder instanceof net.minecraft.server.level.ServerPlayer p) com.jayptucker.heroesevolved.worldwalking.Hilt.carried(stack, p);
    }

    /**
     * For a Worldwalker the hilt is two things. Held out, it is turned like a door handle, and the door of Peter's shop opens in front of
     * them ({@code worldwalking/ShopDoor}). A short use of it draws the pieces out of their own body, and puts them back; it never makes
     * them a sword again ({@code worldwalking/BrokenBlade}). Anybody else only wears it.
     */
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResultHolder.pass(stack);
        // The server alone knows who wields what; the client's hand waits on it, so the off hand's item isn't used as well.
        if (player instanceof net.minecraft.server.level.ServerPlayer p) {
            if (!com.jayptucker.heroesevolved.newpower.NewPowers.wields(p, com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING)) {
                RelicsWorn.toggle(p, stack);
                return net.minecraft.world.InteractionResultHolder.success(stack);
            }
        } else if (!com.jayptucker.heroesevolved.network.ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.SHARDS)) return net.minecraft.world.InteractionResultHolder.success(stack);
        player.startUsingItem(hand);
        return net.minecraft.world.InteractionResultHolder.consume(stack);
    }
    @Override public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity who) { return HOLDS; }
    @Override public void onUseTick(net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity who, ItemStack stack, int left) {
        if (who instanceof net.minecraft.server.level.ServerPlayer p) com.jayptucker.heroesevolved.worldwalking.ShopDoor.held(p, HOLDS - left);
    }
    @Override public void releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity who, int left) {
        if (who instanceof net.minecraft.server.level.ServerPlayer p && HOLDS - left < com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.KEY_HOLD) com.jayptucker.heroesevolved.worldwalking.BrokenBlade.use(p);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.closed").withStyle(ChatFormatting.DARK_PURPLE));
        if (com.jayptucker.heroesevolved.network.ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.SHARDS)) {
            lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.draw", com.jayptucker.heroesevolved.worldwalking.BrokenBlade.LEVEL).withStyle(ChatFormatting.BLUE));
            lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards." + (com.jayptucker.heroesevolved.worldwalking.Hilt.opens(stack) ? "door" : "stirs")).withStyle(ChatFormatting.BLUE));
            lines.add(Component.translatable("item.heroesevolved.hiro_sword_shards.mends").withStyle(ChatFormatting.BLUE));
        } else {
            lines.add(com.jayptucker.heroesevolved.relic.RelicMoves.Move.HILT.help().copy().withStyle(ChatFormatting.GREEN));
            lines.add(RelicsWorn.how(stack));
        }
    }
}
