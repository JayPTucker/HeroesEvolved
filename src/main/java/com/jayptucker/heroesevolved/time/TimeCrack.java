package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Time, cracked by Sylar's dying strike (docs/2.0-plan.md, "Hiro's sword"; endgame/EndBattle): one flag for the whole
 * world, and nothing mends it but an admin.
 * <ul>
 *     <li>Hiro's sword shatters wherever it is ({@link #crack}): in the hands or packs of everyone online, in their ender
 *     chests, on the ground and in item frames at once; anywhere else the first time it is found (an offline owner as
 *     they log in, a chest when it is opened, a dropped sword when its chunk loads). The shards are left where the sword
 *     was ({@code HiroSwordShardsItem}).</li>
 *     <li>The way back is closed for good (time/wayback/WayBack).</li>
 *     <li>Freeze stutters and gives out early, and slowed time costs more ({@link TimeGeometry}'s {@code CRACKED_*}:
 *     TimeStopService, TimeSlowService).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeCrack extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_time_crack";

    private boolean cracked;
    private long day;
    /** Space-Time owners already told what the crack does to their power. */
    private final Set<UUID> told = new HashSet<>();

    public static TimeCrack get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(TimeCrack::new, TimeCrack::load), NAME);
    }

    /** Whether time is cracked in this world. */
    public static boolean cracked(MinecraftServer server) { return server != null && get(server).cracked; }

    /** What slowed time's drain is multiplied by now (TimeSlowService). */
    public static double slowCost(MinecraftServer server) { return cracked(server) ? TimeGeometry.CRACKED_SLOW_COST : 1; }

    /**
     * Sylar's dying strike lands: time cracks, and every sword that can be reached now shatters where it is. Returns the
     * players online whose sword it was (the strike's drawing reaches for them). Once a world; false the second time.
     */
    public static List<ServerPlayer> crack(MinecraftServer server) { return crack(server, List.of()); }

    /**
     * As {@link #crack(MinecraftServer)}, with {@code there} (the fighters the strike reached for, kept as the players they
     * are: game-test and other mods' fake players are not in the player list) shattered too.
     */
    public static List<ServerPlayer> crack(MinecraftServer server, java.util.Collection<ServerPlayer> there) {
        return crack(server, there, null);
    }

    /**
     * As {@link #crack(MinecraftServer, java.util.Collection)}, with {@code quiet} (if any) not shown the sword bursting
     * in their hands: its pieces are drawn going into them instead (Sylar's last cut, endgame/LastCut).
     */
    public static List<ServerPlayer> crack(MinecraftServer server, java.util.Collection<ServerPlayer> there, @org.jetbrains.annotations.Nullable ServerPlayer quiet) {
        TimeCrack data = get(server);
        List<ServerPlayer> holders = new ArrayList<>();
        if (data.cracked) return holders;
        data.cracked = true;
        com.jayptucker.heroesevolved.worldwalking.Hilt.broke(server);
        data.day = server.overworld().getDayTime() / 24000L;
        data.setDirty();
        java.util.Set<ServerPlayer> everyone = new java.util.LinkedHashSet<>(server.getPlayerList().getPlayers());
        everyone.addAll(there);
        for (ServerPlayer p : everyone) if (shatter(p, p != quiet)) holders.add(p);
        for (ServerLevel level : server.getAllLevels())
            for (Entity e : level.getAllEntities()) {
                if (e instanceof ItemEntity item) shatter(item);
                else if (e instanceof ItemFrame frame && frame.getItem().is(ModItems.HIRO_SWORD.get())) frame.setItem(shards(), false);
            }
        TimeStopService.crack(server);
        for (ServerPlayer p : everyone) {
            if (!holders.contains(p) && !p.level().dimension().equals(Level.END))
                p.sendSystemMessage(Component.translatable("time.heroesevolved.crack.felt").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            tell(p);
        }
        return holders;
    }

    /** The admin's mend: time runs whole again (the shards stay shards; a fresh sword needs the relic reset too). */
    public static boolean mend(MinecraftServer server) {
        TimeCrack data = get(server);
        boolean was = data.cracked;
        data.cracked = false;
        data.told.clear();
        data.setDirty();
        return was;
    }

    /** A line for the admin console. */
    public static String status(MinecraftServer server) {
        TimeCrack data = get(server);
        return data.cracked ? "Time is cracked (since day " + data.day + "): the way back is closed, Freeze stutters, slowed time costs "
                + TimeGeometry.CRACKED_SLOW_COST + "x." : "Time is whole.";
    }

    // ------------------------------------------------------------------
    // The sword, wherever it is
    // ------------------------------------------------------------------

    public static ItemStack shards() { return new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()); }

    /** {@code stack} as the crack leaves it: the sword as its shards, a container item or a bundle with the sword in it (however deep) re-filled. */
    static ItemStack cracked(ItemStack stack) {
        if (stack.is(ModItems.HIRO_SWORD.get())) return shards();
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && bundle.itemCopyStream().anyMatch(s -> cracked(s) != s)) {
            ItemStack copy = stack.copy();
            copy.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(bundle.itemCopyStream().map(TimeCrack::cracked).toList()));
            return copy;
        }
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        if (contents == null || contents.stream().noneMatch(s -> cracked(s) != s)) return stack;
        // Slot for slot, as many as a container component can hold (256), so nothing moves.
        NonNullList<ItemStack> items = NonNullList.withSize(256, ItemStack.EMPTY);
        contents.copyInto(items);
        items.replaceAll(TimeCrack::cracked);
        ItemStack copy = stack.copy();
        copy.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        return copy;
    }

    /** Whether {@code p} carries Hiro's sword whole (in their pack, a bag in it, or on the cursor): whom the strike reaches for. */
    public static boolean carries(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (cracked(p.getInventory().getItem(i)) != p.getInventory().getItem(i)) return true;
        return cracked(p.containerMenu.getCarried()) != p.containerMenu.getCarried();
    }

    /** Shatters the sword in everything {@code p} carries (and their ender chest). True if there was one. */
    public static boolean shatter(ServerPlayer p) { return shatter(p, true); }

    /** As {@link #shatter(ServerPlayer)}, with the sword's bursting heard and drawn only if {@code shown}. */
    public static boolean shatter(ServerPlayer p, boolean shown) {
        boolean found = shatter(p.getInventory()) | shatter(p.getEnderChestInventory());
        ItemStack carried = p.containerMenu.getCarried(), now = cracked(carried);
        if (now != carried) { p.containerMenu.setCarried(now); found = true; }
        if (found && shown) {
            p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.4F, .55F);
            p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
            com.jayptucker.heroesevolved.network.SetPiecePayload.send(p.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.END_SWORD_SHATTER,
                    p.getEyePosition().add(0, -.6, 0), p.getEyePosition(), 1, p);
        }
        return found;
    }

    private static boolean shatter(Container container) {
        boolean found = false;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i), now = cracked(stack);
            if (now != stack) { container.setItem(i, now); found = true; }
        }
        return found;
    }

    /**
     * The console has gone back to before it broke: the shards {@code p} has (pack, ender chest, cursor; not in a bag) are
     * Hiro's sword again. True if they had any.
     */
    public static boolean whole(ServerPlayer p) {
        boolean found = false;
        for (Container container : List.of(p.getInventory(), p.getEnderChestInventory()))
            for (int i = 0; i < container.getContainerSize(); i++)
                if (container.getItem(i).is(ModItems.HIRO_SWORD_SHARDS.get())) { container.setItem(i, new ItemStack(ModItems.HIRO_SWORD.get())); found = true; }
        if (p.containerMenu.getCarried().is(ModItems.HIRO_SWORD_SHARDS.get())) { p.containerMenu.setCarried(new ItemStack(ModItems.HIRO_SWORD.get())); found = true; }
        return found;
    }

    /** A sword lying on the ground becomes its shards where it lies. */
    public static void shatter(ItemEntity item) {
        ItemStack stack = item.getItem(), now = cracked(stack);
        if (now != stack) item.setItem(now);
    }

    /** What the crack does to a Space-Time owner's power, said once to each. */
    private static void tell(ServerPlayer p) {
        TimeCrack data = get(p.getServer());
        if (!data.cracked || !SpaceTimeService.awakened(p) || !data.told.add(p.getUUID())) return;
        data.setDirty();
        p.sendSystemMessage(Component.translatable("time.heroesevolved.crack.power").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    // ------------------------------------------------------------------
    // Found later
    // ------------------------------------------------------------------

    /** An owner who was away when it happened finds their sword in pieces as they come back. */
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !cracked(p.getServer())) return;
        if (shatter(p)) p.sendSystemMessage(Component.translatable("time.heroesevolved.crack.away").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tell(p);
    }

    /** A chest (or any container) with the sword in it, opened for the first time since. */
    @SubscribeEvent public static void opened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !cracked(p.getServer())) return;
        for (Slot slot : event.getContainer().slots) {
            ItemStack stack = slot.getItem(), now = cracked(stack);
            if (now != stack) slot.set(now);
        }
    }

    // ------------------------------------------------------------------

    private static TimeCrack load(CompoundTag tag, HolderLookup.Provider registries) {
        TimeCrack data = new TimeCrack();
        data.cracked = tag.getBoolean("cracked");
        data.day = tag.getLong("day");
        for (Tag raw : tag.getList("told", Tag.TAG_COMPOUND)) if (((CompoundTag) raw).hasUUID("id")) data.told.add(((CompoundTag) raw).getUUID("id"));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("cracked", cracked);
        tag.putLong("day", day);
        ListTag list = new ListTag();
        for (UUID id : told) { CompoundTag c = new CompoundTag(); c.putUUID("id", id); list.add(c); }
        tag.put("told", list);
        return tag;
    }
}
