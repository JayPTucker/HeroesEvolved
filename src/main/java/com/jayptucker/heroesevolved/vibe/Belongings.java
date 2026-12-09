package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Things that remember their first owner: the first player to craft, smelt, pick up or carry an unstackable item (a tool,
 * a weapon, armour, a gun) is written on it, and stays on it when it changes hands, so a stolen sword still leads back
 * to whoever it was made for. A Vibe user holding one and pressing Shift + Read the Vibe gets a vision of that player.
 * <p>
 * Only unstackable items: a name on a stack of planks would stop it stacking with anyone else's. Stamping is a few bytes
 * written once per item, at events that already happen; nothing ticks.
 */
public final class Belongings {
    /** Whose it was first: their id and the name they had then (said when they can't be seen). */
    public record Owner(UUID id, String name) {
        public static final Codec<Owner> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Owner::id),
                Codec.STRING.fieldOf("name").forGetter(Owner::name)).apply(i, Owner::new));
        public static final StreamCodec<ByteBuf, Owner> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Owner::id, ByteBufCodecs.STRING_UTF8, Owner::name, Owner::new);
    }

    private Belongings() {}

    /** Whether {@code stack} is the kind of thing that keeps an owner. */
    public static boolean personal(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxStackSize() == 1;
    }

    /**
     * A person, not another mod's machine: a real player, or a fake one standing in the level as a player (game tests'
     * players). A quarry's or deployer's fake player is never added to the level.
     */
    public static boolean person(@Nullable Player player) {
        return player instanceof ServerPlayer server && !server.isSpectator()
                && (!(player instanceof FakePlayer) || server.serverLevel().getPlayerByUUID(player.getUUID()) == player);
    }

    /** Writes {@code player} on {@code stack} if it is personal and nobody is written on it yet. */
    public static void claim(ItemStack stack, @Nullable Player player) {
        if (!person(player) || !personal(stack)
                || stack.has(ModItems.FIRST_OWNER.get())) return;
        stack.set(ModItems.FIRST_OWNER.get(), new Owner(player.getUUID(), player.getGameProfile().getName()));
    }

    /** Every unclaimed personal thing {@code player} carries becomes theirs (after a chest closes, on joining). */
    public static void claimAll(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) claim(inventory.getItem(i), player);
    }

    public static @Nullable Owner owner(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(ModItems.FIRST_OWNER.get());
    }

    /** What {@code player} holds that belongs to someone else (the main hand first), or null. */
    static @Nullable ItemStack heldOfAnother(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            Owner owner = owner(stack);
            if (owner != null && !owner.id().equals(player.getUUID())) return stack;
        }
        return null;
    }
}
