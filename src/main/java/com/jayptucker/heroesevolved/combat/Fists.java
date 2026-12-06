package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.FistsPayload;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What a fighting style may strike through, and the moment its fists are up.
 *
 * <p>A style strikes with whatever the hand holds unless it is a weapon or a tool: a sword, axe, pickaxe, trident, mace,
 * bow or TaCZ gun has a left click of its own, so it keeps it. A block, food, a torch or Guynorman's photo does nothing
 * on a click at air, so the power uses the click instead. Client and server ask {@link #blocksStrikes} and nothing else,
 * so the rule lives in one place; data packs add items to {@link #BLOCKS} for anything modded the rule misses.</p>
 *
 * <p>The poses are drawn for bare hands, so while the fists are up ({@link #raise}, for {@link #HOLD} ticks after each
 * strike or dodge) whatever the hands hold is not drawn ({@code client/ClientFists}). It is still in the slot.</p>
 */
public final class Fists {
    /** Items that keep their own left click, beyond the weapons and tools the rule already knows. */
    public static final TagKey<Item> BLOCKS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "blocks_style_strikes"));
    /** How long the hands stay empty after a strike or dodge: past the combo's own window, so a combo never flickers. */
    public static final int HOLD = ComboStyle.COMBO_WINDOW + 12;
    /** Resent only once this little of the hold is left, so a fast combo sends a packet every few blows, not every one. */
    private static final int RESEND_BELOW = 10;
    private static final Map<ServerPlayer, Long> UNTIL = new WeakHashMap<>();

    private Fists() {}

    /** Does holding {@code stack} keep the click for itself (a weapon or tool)? Empty hands never do. */
    public static boolean blocksStrikes(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof TieredItem || item instanceof TridentItem || item instanceof MaceItem
                || item instanceof ProjectileWeaponItem) return true;
        if (stack.is(BLOCKS) || stack.is(Tags.Items.MELEE_WEAPON_TOOLS) || stack.is(Tags.Items.RANGED_WEAPON_TOOLS)
                || stack.is(Tags.Items.MINING_TOOL_TOOLS)) return true;
        // Anything modded that hits harder than a fist is a weapon, whatever it is called.
        var attack = Attributes.ATTACK_DAMAGE.value();
        for (ItemAttributeModifiers.Entry entry : stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers())
            if (entry.attribute().value() == attack) return true;
        return PowerWeapons.gunId(stack) != null;
    }

    /** Is this held item put away while the fists are up? Weapons stay (they block strikes anyway), and so does a shield. */
    public static boolean stowed(ItemStack stack) {
        return !stack.isEmpty() && !blocksStrikes(stack) && !(stack.getItem() instanceof ShieldItem);
    }

    /** A strike or dodge was thrown: the hands stay empty on every screen for {@link #HOLD} ticks. */
    public static void raise(ServerPlayer player) {
        if (!stowed(player.getMainHandItem()) && !stowed(player.getOffhandItem())) return;
        long now = player.level().getGameTime();
        Long until = UNTIL.get(player);
        if (until != null && until - now > RESEND_BELOW) return;
        UNTIL.put(player, now + HOLD);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new FistsPayload(player.getId(), HOLD));
    }

    /** Are this player's fists up on the server (for tests and the admin view)? */
    public static boolean up(ServerPlayer player) {
        Long until = UNTIL.get(player);
        return until != null && until > player.level().getGameTime();
    }

    public static void forget(ServerPlayer player) { UNTIL.remove(player); }
}
