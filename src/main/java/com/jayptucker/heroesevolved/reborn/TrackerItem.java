package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Lily's tracker (docs/volume-two-chapter-one.md, "The tracker"): the other half of the thing her father sewed into the lining of
 * her bag. A brass case like a compass, whose needle finds the bag and not north; in the hand it beeps, quicker the nearer
 * it is. Where it points is kept on the stack as a compass keeps its lodestone, and set again while somebody carries it.
 */
public final class TrackerItem extends Item {
    /** How often it beeps right on top of the bag, and as far off as it hears it, in ticks; and how far that is, in blocks. */
    static final int QUICK = 7, SLOW = 70;
    static final double NEAR = 24, FAR = 900;

    public TrackerItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)); }

    /** One of them, pointing where the bag is now. */
    static ItemStack one(MinecraftServer server) {
        ItemStack stack = new ItemStack(ModItems.LILYS_TRACKER.get());
        aim(stack, bag(server));
        return stack;
    }
    public static void give(ServerPlayer p) {
        ItemStack stack = one(p.server);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    /** Whether {@code p} is one of those looking for her, and nobody has the thing to look with on them: he gives out another ({@code turning/Neighbour}). */
    public static boolean lost(ServerPlayer p) {
        MinecraftServer server = p.server;
        return Reborn.running(server) && Reborn.from(server, Beat.TRACKER) && Reborn.beat(server).before(Beat.AFTER) && Reborn.waitsFor(server, p.getUUID())
                && !has(p) && server.getPlayerList().getPlayers().stream().noneMatch(TrackerItem::has);
    }
    static boolean has(ServerPlayer p) { return p.getInventory().contains(s -> s.getItem() instanceof TrackerItem); }

    /**
     * Where her bag is: aboard the freighter from the night she goes, nowhere it can hear while she is being folded from one place
     * to another, and then at Noonday. Null while that isn't known (no freighter has been found room for yet).
     */
    static @Nullable GlobalPos bag(MinecraftServer server) {
        if (!Reborn.on(server)) return Dungeons.freighter(server);
        if (Reborn.from(server, Beat.FAR)) return Reborn.from(server, Beat.AFTER) ? null : Noonday.tower(server);
        return ColdRoom.taken(server) ? null : Dungeons.freighter(server);
    }

    private static void aim(ItemStack stack, @Nullable GlobalPos at) {
        LodestoneTracker to = new LodestoneTracker(Optional.ofNullable(at), false);
        if (!to.equals(stack.get(DataComponents.LODESTONE_TRACKER))) stack.set(DataComponents.LODESTONE_TRACKER, to);
    }

    /** Ticks from one beep to the next, {@code far} blocks off. */
    static int every(double far) { return Mth.floor(Mth.lerp(Math.sqrt(Mth.clamp((far - NEAR) / (FAR - NEAR), 0, 1)), QUICK, SLOW)); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer p)) return;
        if (p.tickCount % 40 == 0) aim(stack, bag(p.server));
        if (!selected && p.getOffhandItem() != stack) return;
        LodestoneTracker to = stack.get(DataComponents.LODESTONE_TRACKER);
        if (to == null || to.target().isEmpty() || to.target().get().dimension() != level.dimension()) return;
        double far = Math.sqrt(p.distanceToSqr(to.target().get().pos().getCenter().multiply(1, 0, 1).add(0, p.getY(), 0)));
        if (p.tickCount % every(far) == 0) level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), ModSounds.REBORN_BEEP.get(), SoundSource.PLAYERS, .4F, far < NEAR ? 1.12F : 1);
    }

    /** Aiming it again is no reason to swing it up from below. */
    @Override public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean moved) { return moved || !old.is(now.getItem()); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.lilys_tracker.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.lilys_tracker.how").withStyle(ChatFormatting.GRAY));
    }
}
