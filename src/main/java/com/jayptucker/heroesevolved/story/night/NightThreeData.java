package com.jayptucker.heroesevolved.story.night;

import com.jayptucker.heroesevolved.expansion.FacilityData.ReturnPoint;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the retired Night Three left in the save: each player's record of it, the way home of anyone still inside
 * (spent by {@link com.jayptucker.heroesevolved.story.RetiredEpisodes}), and the one change that reaches the whole world:
 * Pod 14 stayed shut, so Sylar never took Claire's regeneration ({@code SylarData}).
 */
public final class NightThreeData extends SavedData {
    public static final String NAME = "heroesevolved_night_three";
    /** One player's record of the third night. */
    public record Best(boolean kept, int runs) {
        static final Best NONE = new Best(false, 0);
    }

    public final Map<UUID, ReturnPoint> tickets = new HashMap<>();
    private final Map<UUID, Best> best = new HashMap<>();
    private boolean podKept;

    public static NightThreeData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(NightThreeData::new, NightThreeData::load), NAME);
    }

    public Best best(UUID player) { return best.getOrDefault(player, Best.NONE); }
    /** Someone kept Gray from Pod 14: he never took Claire's regeneration, in this world. */
    public boolean podKept() { return podKept; }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        tickets.forEach((id, p) -> {
            CompoundTag t = new CompoundTag(); t.putUUID("player", id); t.putString("dimension", p.dimension().toString());
            t.putDouble("x", p.x()); t.putDouble("y", p.y()); t.putDouble("z", p.z());
            t.putFloat("yaw", p.yaw()); t.putFloat("pitch", p.pitch());
            list.add(t);
        });
        tag.put("tickets", list);
        ListTag bests = new ListTag();
        best.forEach((id, b) -> {
            CompoundTag t = new CompoundTag(); t.putUUID("player", id);
            t.putBoolean("kept", b.kept()); t.putInt("runs", b.runs());
            bests.add(t);
        });
        tag.put("best", bests);
        tag.putBoolean("pod_kept", podKept);
        return tag;
    }

    public static NightThreeData load(CompoundTag tag, HolderLookup.Provider registries) {
        NightThreeData data = new NightThreeData();
        for (Tag value : tag.getList("tickets", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) value;
            ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
            if (dimension != null && t.hasUUID("player") && Double.isFinite(t.getDouble("x"))
                    && Double.isFinite(t.getDouble("y")) && Double.isFinite(t.getDouble("z")))
                data.tickets.put(t.getUUID("player"), new ReturnPoint(dimension, t.getDouble("x"), t.getDouble("y"),
                        t.getDouble("z"), t.getFloat("yaw"), t.getFloat("pitch")));
        }
        for (Tag value : tag.getList("best", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) value;
            if (t.hasUUID("player")) data.best.put(t.getUUID("player"), new Best(t.getBoolean("kept"), Math.max(0, t.getInt("runs"))));
        }
        data.podKept = tag.getBoolean("pod_kept");
        return data;
    }
}
