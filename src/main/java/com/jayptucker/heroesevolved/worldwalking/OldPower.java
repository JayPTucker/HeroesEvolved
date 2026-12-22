package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * The power a Worldwalker had before the crossing took it: which it was, and the shape its strikes have in the hands of the
 * self who never crossed ({@link OldSelf}, and its art). An index is {@link MimicColors}'; below 0, they never had one, and
 * the old self strikes with their hands' own edge.
 */
public enum OldPower {
    /** A stream from the palm: fire, water, light. */
    JET,
    /** Points thrown one after another: ice, stone, steel. */
    LANCES,
    /** One white line there and back. */
    BOLT,
    /** Fronts of force going out. */
    RINGS,
    /** Something closing on them from every side. */
    GRIP,
    /** Too quick to count. */
    SLASHES;

    private static final List<String> NEW = List.of("aurora", "sunborn", "worldwalking",
            "heavyweight");

    public static OldPower of(int index) {
        if (index < 0) return SLASHES;
        return switch (MimicColors.power(index)) {
            case "pyrokinesis", "hydrokinesis", "radiation", "regeneration", "empathic_mimicry", "aurora", "sunborn" -> JET;
            case "cryokinesis", "matter_assembly", "phasing" -> LANCES;
            case "electrokinesis", "power_amplification" -> BOLT;
            case "heavyweight" -> LANCES;
            case "quake", "sonic_resonance", "vibe", "flight", "invisibility" -> RINGS;
            case "telekinesis", "telepathy", "time_manipulation", "power_absorption" -> GRIP;
            default -> SLASHES;
        };
    }

    /** Which one {@code p} lost: what the crossing took, else the last old power they ever woke with; -1 if none. */
    public static int lost(ServerPlayer p) {
        NewWorldData.Crossed crossed = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        if (crossed != null && crossed.power() != null && old(crossed.power())) return MimicColors.index(crossed.power().getPath());
        PowerIntroHistory history = p.getData(ModDataAttachments.POWER_INTRO_HISTORY);
        return history.seen().stream().filter(OldPower::old).map(ResourceLocation::getPath).sorted().findFirst().map(MimicColors::index).orElse(-1);
    }
    private static boolean old(ResourceLocation id) { return !NEW.contains(id.getPath()) && !id.equals(NewPowers.WORLDWALKING) && id.getPath().equals(MimicColors.power(MimicColors.index(id.getPath()))); }
}
