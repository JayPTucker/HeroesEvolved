package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Way Back: from Power Level {@link #LEVEL}, Breach's wheel holds one more destination, where the viber last died
 * (vanilla's own {@code LastDeathLocation}, so a grave mod's grave or corpse is there to be reached; nothing here
 * touches it). Picking it and holding Breach opens a breach there like any frequency, in any world a breach can reach
 * and without World Frequency, and it stays open {@link #LIFETIME} ticks so there is time to get back through.
 *
 * <p>The spot itself is often why the viber died: lava, the void, a cave-in. The exit opens at the nearest place a body
 * can stand within {@link BreachGround#NEAR} blocks across and {@link BreachGround#VERTICAL} up or down, else on the
 * surface within {@link BreachGround#FAR} (not under a ceiling like the Nether's), else nowhere. A world border and ground the viber may not build on refuse it
 * (probed with {@link WorldMutationPolicy#mayAffect}, which posts no event), and the mod's own story and boss worlds are
 * sealed to it as they are to every breach.</p>
 */
public final class WayBack {
    /** The Power Level that adds Where You Fell to the wheel. Below it the wheel doesn't show it at all. */
    public static final int LEVEL = 10;
    /** Ticks the way back stays open once it has: twice an ordinary frequency's, time to reach a grave and return. */
    public static final int LIFETIME = 600;

    private WayBack() {}

    /** A native viber at Power Level {@link #LEVEL} or more. */
    public static boolean unlocked(ServerPlayer player) {
        return VibeService.nativePower(player) && PlayerProgressionService.getPowerLevel(player) >= LEVEL;
    }

    /** Where the player last died, as a destination (its feet the middle of the block they died in), or null. */
    public static @Nullable VibeFrequencies.Frequency frequency(ServerPlayer player) {
        GlobalPos death = player.getLastDeathLocation().orElse(null);
        if (death == null) return null;
        return new VibeFrequencies.Frequency("", "", death.dimension().location(), Vec3.atBottomCenterOf(death.pos()), 0);
    }

    /** The world the player died in, if it still exists (sealed or not). */
    static @Nullable ServerLevel world(ServerPlayer player, VibeFrequencies.Frequency death) {
        return player.server.getLevel(ResourceKey.create(Registries.DIMENSION, death.dimension()));
    }

    /**
     * Why the way back can't open from here, as a {@code vibe.heroesevolved.*} key, or null if it can try. The ground
     * itself (and whether it is protected) is only known once the place has loaded: {@link #exit} and
     * {@link #protectedAt} answer that.
     */
    public static @Nullable String refusal(ServerPlayer player) {
        if (!VibeService.nativePower(player)) return "no_frequency";
        if (PlayerProgressionService.getPowerLevel(player) < LEVEL) return "slot_locked";
        VibeFrequencies.Frequency death = frequency(player);
        if (death == null) return "way_back.none";
        ServerLevel world = world(player, death);
        if (world == null) return "way_back.lost";
        if (!VibeBreaches.travelWorld(world)) return "way_back.sealed";
        if (!world.getWorldBorder().isWithinBounds(death.feet().x, death.feet().z)) return "way_back.border";
        if (world == player.serverLevel() && death.feet().distanceToSqr(player.position()) < 25) return "way_back.here";
        return null;
    }

    /**
     * The exit nearest the death spot: an upright mouth on ground a body can stand on, with room round it and a safe
     * landing beyond it (the same test every breach exit passes), facing the way the viber faces. Null if nothing within
     * reach will hold one. The search is the one every far mouth near a place uses ({@link BreachGround#nearest}).
     */
    static @Nullable VibeBreaches.Mouth exit(ServerPlayer player, ServerLevel level, VibeFrequencies.Frequency death) {
        return BreachGround.nearest(player, level, death.feet(), spot -> player.getYRot(), null);
    }

    /** Whether the ground at this exit is the kind the viber may not change (a protected area, adventure play, the border). */
    static boolean protectedAt(ServerPlayer player, VibeBreaches.Mouth exit) {
        Vec3 arrival = exit.arrival(player, 1);
        return !WorldMutationPolicy.mayAffect(player, exit.level(), BlockPos.containing(exit.feet()))
                || !WorldMutationPolicy.mayAffect(player, exit.level(), BlockPos.containing(arrival));
    }
}
