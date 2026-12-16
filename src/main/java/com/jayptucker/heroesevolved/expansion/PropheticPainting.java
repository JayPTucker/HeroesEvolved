package com.jayptucker.heroesevolved.expansion;

import com.jayptucker.heroesevolved.story.LastSignalService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.maps.*;

/** The Last Signal canvas: a real, locked map to hold, share, or put in a vanilla item frame. */
public final class PropheticPainting {
    private PropheticPainting() {}
    /** The canvas uses its own locked map; archived Unfinished Hour canvases keep theirs, as last drawn. */
    public static void giveSignal(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        var level = server.overworld();
        var data = FacilityData.get(server);
        MapId id = data.signalMapId < 0 ? null : new MapId(data.signalMapId);
        if (id == null || level.getMapData(id) == null) {
            id = MapItem.create(level, 0, 0, (byte) 0, false, false).get(DataComponents.MAP_ID);
            level.setMapData(id, level.getMapData(id).locked());
            data.signalMapId = id.id();
            data.setDirty();
        }
        refreshSignal(server);
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, id);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("The Last Signal"));
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    public static void refreshSignal(MinecraftServer server) {
        int id = FacilityData.get(server).signalMapId;
        if (id < 0) return;
        var map = server.overworld().getMapData(new MapId(id));
        if (map != null) applyImage(map, LastSignalService.completed(server) ? REVISED : FORETOLD);
    }

    /** The canvas's picture before the sleepers are safe, or after. */
    public static byte[] image(boolean revised) { return (revised ? REVISED : FORETOLD).clone(); }

    private static void applyImage(MapItemSavedData map, byte[] image) {
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) if (map.colors[x + y * 128] != image[x + y * 128]) map.setColor(x, y, image[x + y * 128]);
    }
    private static final byte[] FORETOLD = load("foretold"), REVISED = load("revised");
    private static byte[] load(String name) {
        try (var stream = PropheticPainting.class.getResourceAsStream("/assets/heroesevolved/paintings/" + name + ".map")) {
            if (stream == null) throw new IllegalStateException("Missing prophetic artwork " + name);
            byte[] bytes = stream.readAllBytes();
            if (bytes.length != 16384) throw new IllegalStateException("Invalid prophetic artwork size");
            return bytes;
        } catch (java.io.IOException e) { throw new ExceptionInInitializerError(e); }
    }
}
