package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.RetiredPowers;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Every power a mimic has ever learned from somebody, for I Remember You, and the day they last did. Saved where each copy's own Set Level
 * and tree once were ({@code mimic_sets}): an old save's sets are read as people met, and nothing else of them is kept.
 */
public record Met(List<ResourceLocation> powers, long recalled) {
    public static final Codec<Met> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("met", List.of()).forGetter(m -> m.powers.stream().map(ResourceLocation::toString).toList()),
            Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH).optionalFieldOf("sets", Map.of()).forGetter(m -> Map.of()),
            Codec.LONG.optionalFieldOf("recalled", -1000L).forGetter(Met::recalled)).apply(i, (met, sets, recalled) -> {
                var all = new LinkedHashSet<>(met);
                all.addAll(sets.keySet());
                return new Met(known(all), recalled);
            }));

    public Met { powers = List.copyOf(powers); }
    public static Met nobody() { return new Met(List.of(), -1000); }

    /** Only powers there still are; one that's gone is whichever took it over. */
    private static List<ResourceLocation> known(Collection<String> ids) {
        var out = new LinkedHashSet<ResourceLocation>();
        for (String id : ids) {
            ResourceLocation power = ResourceLocation.tryParse(id);
            if (power != null) out.add(RetiredPowers.current(power));
        }
        out.removeIf(p -> p == null || p.getPath().equals("empathic_mimicry"));
        return List.copyOf(out);
    }

    public static Met of(ServerPlayer p) { return p.getData(ModDataAttachments.MIMIC_SETS); }

    /** Everybody they could be again. */
    public static List<ResourceLocation> everybody(ServerPlayer p) {
        return of(p).powers.stream().filter(AbilityRegistry.ABILITIES::containsKey).toList();
    }

    static void add(ServerPlayer p, Collection<ResourceLocation> powers) {
        Met met = of(p);
        if (met.powers.containsAll(powers)) return;
        var all = new ArrayList<>(met.powers);
        for (ResourceLocation power : powers) if (!all.contains(power)) all.add(power);
        p.setData(ModDataAttachments.MIMIC_SETS, new Met(all, met.recalled));
    }

    private static long today(ServerPlayer p) { return p.getServer().overworld().getDayTime() / 24000; }
    /** Once a day, by the sun. */
    public static boolean ready(ServerPlayer p) { return of(p).recalled != today(p); }
    static void recalledToday(ServerPlayer p) { p.setData(ModDataAttachments.MIMIC_SETS, new Met(of(p).powers, today(p))); }
    /** As if they hadn't yet today (the console). */
    public static void again(ServerPlayer p) { p.setData(ModDataAttachments.MIMIC_SETS, new Met(of(p).powers, -1000)); }
    /** Never met them (the console). */
    static void forget(ServerPlayer p, ResourceLocation power) {
        Met met = of(p);
        p.setData(ModDataAttachments.MIMIC_SETS, new Met(met.powers.stream().filter(x -> !x.equals(power)).toList(), met.recalled));
    }
    /** Nobody at all (the console). */
    public static void forgetEverybody(ServerPlayer p) { p.setData(ModDataAttachments.MIMIC_SETS, nobody()); }
}
