package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** The map of the first town that Lily's tour pays (journal/Objectives): the town in its middle, two blocks to the dot, a mark on the lab. */
public final class TownMap {
    private static final byte SCALE = 1;

    private TownMap() {}

    /** It before it is drawn, for what a reward is called: a map, with its name. */
    public static ItemStack blank() {
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("reborn.heroesevolved.town_map").withStyle(s -> s.withItalic(false)));
        return stack;
    }

    /** A real one for {@code p}, with as much drawn on it as they can see from where they stand; the rest fills in as they walk it. */
    public static ItemStack of(ServerPlayer p) {
        ServerLevel world = NewWorld.world(p.server);
        BlockPos bell = world == null ? null : FirstTown.bell(world), lab = world == null ? null : Reborn.place(world, Beat.Spot.LAB);
        if (bell == null) return blank();
        // (Minecraft lines its own maps up on a grid, which could cut the town in two: this one is centred on the bell.)
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", world.dimension().location().toString());
        tag.putInt("xCenter", bell.getX());
        tag.putInt("zCenter", bell.getZ());
        tag.putByte("scale", SCALE);
        tag.putBoolean("trackingPosition", true);
        tag.putByteArray("colors", new byte[128 * 128]);
        MapItemSavedData map = MapItemSavedData.load(tag, world.registryAccess());
        ItemStack stack = blank();
        var id = world.getFreeMapId();
        world.setMapData(id, map);
        stack.set(DataComponents.MAP_ID, id);
        if (lab != null) MapItemSavedData.addTargetDecoration(stack, lab, "lab", MapDecorationTypes.TARGET_POINT);
        // Vanilla draws a sixteenth of it each time it is asked.
        if (p.level() == world) for (int i = 0; i < 16; i++) ((MapItem) Items.FILLED_MAP).update(world, p, map);
        return stack;
    }
}
