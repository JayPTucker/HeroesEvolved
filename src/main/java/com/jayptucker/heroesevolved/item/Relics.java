package com.jayptucker.heroesevolved.item;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The world's one-of-a-kind things (December 2026): there is only ever one of each, and it is found, not made. The
 * world remembers once one has come out ({@link #mint}), and never makes another. Out in the world it can't be lost:
 * nothing burns, blows up or cuts it as a dropped item, it never despawns, and one that falls out of the world comes
 * back up to the surface ({@link #keep}). Only an admin's reset ({@link #reset}) lets one be found again, for a world
 * whose relic was deleted by a command.
 *
 * <ul>
 *     <li>{@link Relic#HAITIAN_NECKLACE}: the first man in the gray suit (a present-day Company Suppressor) killed in
 *     the world drops it: his quiet was the necklace's.</li>
 *     <li>{@link Relic#SHIPS_COMPASS}: held by the Navigator, the freighter's keeper (dungeon/Freighter).</li>
 *     <li>{@link Relic#LIGHTHOUSE_LENS}: held by the keeper of the lighthouse with no sea (dungeon/Lighthouse).</li>
 *     <li>{@link Relic#HIRO_SWORD}: the first duel against Sylar won in the world; he leaves it in the ground.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Relics extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_relics";

    public enum Relic {
        HIRO_SWORD("hiro_sword", ModItems.HIRO_SWORD::get),
        HAITIAN_NECKLACE("haitian_necklace", ModItems.HAITIAN_NECKLACE::get),
        SHIPS_COMPASS("ships_compass", ModItems.SHIPS_COMPASS::get),
        LIGHTHOUSE_LENS("lighthouse_lens", ModItems.LIGHTHOUSE_LENS::get);

        public final String id;
        private final Supplier<? extends Item> item;
        Relic(String id, Supplier<? extends Item> item) { this.id = id; this.item = item; }
        public Item item() { return item.get(); }
    }

    /** How each relic that is out came out, and on which day (Minecraft days since the world began). */
    private record Out(String how, long day) {}
    private final Map<Relic, Out> out = new EnumMap<>(Relic.class);

    public static Relics get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Relics::new, Relics::load), NAME);
    }

    /** Whether {@code relic} is still to be found: none has come out in this world yet. */
    public static boolean available(MinecraftServer server, Relic relic) { return !get(server).out.containsKey(relic); }

    /**
     * The one {@code relic}, made now and recorded as out ({@code how} for the admin console), or null if one already
     * came out in this world.
     */
    public static @Nullable ItemStack mint(MinecraftServer server, Relic relic, String how) {
        Relics data = get(server);
        if (data.out.containsKey(relic)) return null;
        data.out.put(relic, new Out(how, server.overworld().getDayTime() / 24000L));
        data.setDirty();
        return new ItemStack(relic.item());
    }

    /** An admin's reset: {@code relic} can be found again (the one out, if any, is still out there). */
    public static boolean reset(MinecraftServer server, Relic relic) {
        Relics data = get(server);
        boolean was = data.out.remove(relic) != null;
        if (was) data.setDirty();
        return was;
    }

    /** A line for the admin console: where each relic stands. */
    public static String describe(MinecraftServer server) {
        StringBuilder line = new StringBuilder("Relics:");
        Relics data = get(server);
        for (Relic relic : Relic.values()) {
            Out o = data.out.get(relic);
            line.append(' ').append(relic.id).append(o == null ? " still to be found" : " out (" + o.how + ", day " + o.day + ")")
                    .append(relic.ordinal() < Relic.values().length - 1 ? ";" : "");
        }
        return line.toString();
    }

    /** What a relic in {@code player}'s hands adds to their longest stamina, if it is their power's own (each lends the same). */
    public static int stamina(ServerPlayer player) { return Math.max(HiroSwordItem.stamina(player), Math.max(ShipsCompassItem.stamina(player), LighthouseLensItem.stamina(player))); }

    /** Whether {@code stack} is one of a kind: nothing takes it out of a pack by chance. */
    public static boolean is(ItemStack stack) {
        for (Relic relic : Relic.values()) if (stack.is(relic.item())) return true;
        return false;
    }

    // ------------------------------------------------------------------
    // Out in the world, it can't be lost
    // ------------------------------------------------------------------

    /** Dropped, a relic stays: called every tick from its item ({@code onEntityItemUpdate}). Fallen out of the world, it comes back up. */
    public static void keep(ItemEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity.getY() < level.getMinBuildHeight() - 16) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, entity.blockPosition());
            BlockPos at = top.getY() <= level.getMinBuildHeight() ? level.getSharedSpawnPos() : top;
            entity.teleportTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
            entity.setDeltaMovement(0, 0, 0);
        }
    }

    // ------------------------------------------------------------------
    // Where they are found
    // ------------------------------------------------------------------

    /** The first man in the gray suit killed in the world (not one only knocked down, as in the past) drops the necklace. */
    @SubscribeEvent public static void drops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof CompanyAgentEntity agent) || agent.role() != CompanyAgentEntity.Role.SUPPRESSOR
                || agent.nonLethal() || !(agent.level() instanceof ServerLevel level)) return;
        ItemStack necklace = mint(level.getServer(), Relic.HAITIAN_NECKLACE, "a Suppressor's drop");
        if (necklace == null) return;
        ItemEntity dropped = new ItemEntity(level, agent.getX(), agent.getY() + .5, agent.getZ(), necklace);
        dropped.setDefaultPickUpDelay();
        event.getDrops().add(dropped);
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(agent) <= 32 * 32)
                player.sendSystemMessage(Component.translatable("relic.heroesevolved.necklace_dropped").withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------

    private static Relics load(CompoundTag tag, HolderLookup.Provider registries) {
        Relics data = new Relics();
        CompoundTag out = tag.getCompound("out");
        for (Relic relic : Relic.values()) {
            if (!out.contains(relic.id)) continue;
            CompoundTag o = out.getCompound(relic.id);
            data.out.put(relic, new Out(o.getString("how"), o.getLong("day")));
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag out = new CompoundTag();
        this.out.forEach((relic, o) -> {
            CompoundTag c = new CompoundTag();
            c.putString("how", o.how);
            c.putLong("day", o.day);
            out.put(relic.id, c);
        });
        tag.put("out", out);
        return tag;
    }
}
