package com.jayptucker.heroesevolved.ability;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * One question: <b>can this player use a power's own resource</b> (Electrokinesis's rungs, Pyrokinesis's Heat and the
 * rest)? The server asks it to keep a resource alive (its decay, its sync, its upkeep) and the HUD asks it, through
 * {@code ClientPowerState.holds}, to show the resource's ring, so the two never disagree.
 * <p>
 * A resource is usable by the power's owner, and by an empath carrying a set of that power (near or kept, {@link MimicryService.Memory#powers}): its Echoes
 * build and spend the same per-player store an owner's moves do, and switching sets keeps it. A power granted by an
 * admin, an item or a ritual is an owned power like any other; {@code RetiredPowers} migrates an old id in both the
 * assigned power and an empath's kept sets, so a retired power's resource follows its successor.
 * <p>
 * Shapeshift forms give no other power, so they hold no other resource.
 */
public final class PowerResources {
    /** Every per-power resource with a ring at the top left. */
    public enum Resource {
        /** Electrokinesis: the rungs up its back ({@code electro/Rungs}, alive while a borrowed session lasts). */
        CHARGE(ModAbilities.ELECTROKINESIS_ID),
        /** Pyrokinesis: breaths held, a bar in the ribs for every fire put out ({@code pyro/Breaths}, alive while a borrowed session lasts). */
        HEAT(ModAbilities.PYROKINESIS_ID),
        /** Induced Radioactivity: Critical Mass, the Core ({@code RadiationService}, a data attachment). */
        CORE(ModAbilities.RADIATION_ID),
        /** Sonic Resonance: the notes they've left hanging ({@code sonic/Notes}, alive while a borrowed session lasts). */
        NOTES(ModAbilities.SONIC_RESONANCE_ID),
        /** Geokinesis: Root and, underground, Breath ({@code DensityService}, alive while a borrowed session lasts). */
        ROOT(ModAbilities.PHASING_ID),
        /** Hydrokinesis: carried Water ({@code HydroService}). */
        WATER(ModAbilities.HYDROKINESIS_ID),
        /** Matter Assembly: Matter ({@code Matter}, a pool alive while a borrowed session lasts). */
        MATTER(ModAbilities.MATTER_ASSEMBLY_ID),
        /** Flight: Momentum and the speed setting ({@code FlightService}, which a borrowed flight runs). */
        FLIGHT(ModAbilities.FLIGHT_ID),
        /** Superspeed: Momentum and the run speed ({@code SpeedService.runs}: an Echo of Accelerate runs, December 2026). */
        MOMENTUM(ModAbilities.SUPERSPEED_ID),
        /** Aurora: Lodes, the iron round the body ({@code aurora/Lodes}, alive while a borrowed session lasts). */
        LODES(ModAbilities.AURORA_ID),
        /** Sunborn: Daylight, the light in the veins ({@code sunborn/Daylight}, the same). */
        DAYLIGHT(ModAbilities.SUNBORN_ID),
        /** Worldwalking: the shards of Hiro's blade ({@code worldwalking/Shards}, the same). */
        SHARDS(ModAbilities.WORLDWALKING_ID),
        /** Redshift: late images, the light still on its way down their road ({@code redshift/LateImages}, the same). */
        IMAGES(ModAbilities.REDSHIFT_ID),
        /** Heavyweight: what is on their back ({@code heavyweight/Weights}, the same). */
        WEIGHTS(ModAbilities.HEAVYWEIGHT_ID),
        /** Shade: the shadows it casts ({@code shade/Umbra}, the same). */
        UMBRA(ModAbilities.SHADE_ID),
        /** Overgrowth: rings of bark up the arms ({@code overgrowth/Bark}, the same). */
        BARK(ModAbilities.OVERGROWTH_ID),
        /** Entropy: the Grey, streaks of age on the arms ({@code entropy/Grey}, the same). */
        GREY(ModAbilities.ENTROPY_ID),
        /** Duplication: the others, how many of them could still step out ({@code duplication/FullHouse}, the same). */
        OTHERS(ModAbilities.DUPLICATION_ID),
        /** Mirage: the shimmers it has left to tell lies with ({@code mirage/Shimmers}, the same). */
        SHIMMERS(ModAbilities.MIRAGE_ID),
        /** Vibe: the bands of humming light round the forearms, one for every blow in time ({@code vibe/Bands}, the same). */
        BANDS(ModAbilities.VIBE_ID),
        /** Space-Time: seconds, the marks lit on its dial ({@code time/Dial}, the same). */
        SECONDS(ModAbilities.TIME_MANIPULATION_ID),
        /** Regeneration: what's grown on them, part by part ({@code regeneration/Growths}), and how long they'd be down for. */
        GROWTHS(ModAbilities.REGENERATION_ID),
        /** Shapeshifting: whose arm, legs, hide and head they've got on ({@code shapeshift/Parts}, alive while a borrowed session lasts). */
        PARTS(ModAbilities.SHAPESHIFTING_ID);

        public final ResourceLocation power;

        Resource(ResourceLocation power) { this.power = power; }
    }

    private PowerResources() {}

    /**
     * The rule itself, for both sides: {@code owned} are the player's own unlocked powers, {@code carried} the powers
     * an empath holds sets of (ignored unless {@code owned} has Empathic Mimicry).
     */
    public static boolean usable(Resource resource, Collection<ResourceLocation> owned, Collection<ResourceLocation> carried) {
        if (owned.contains(resource.power)) return true;
        return owned.contains(ModAbilities.MIMICRY_ID)
                && carried.contains(resource.power);
    }

    /** Whether {@code player} can use {@code resource} now: their own power, or a set they carry as an empath. */
    public static boolean holds(ServerPlayer player, Resource resource) {
        Set<ResourceLocation> owned = owned(player);
        if (owned.contains(resource.power)) return true;
        return MimicryService.carries(player, resource.power);
    }

    /** Whether {@code player} holds {@code resource} only through a borrowed copy (an owner's upkeep runs elsewhere). */
    public static boolean borrowed(ServerPlayer player, Resource resource) {
        return !owned(player).contains(resource.power) && holds(player, resource);
    }

    private static Set<ResourceLocation> owned(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked())
                .map(Map.Entry::getKey).map(Set::of).orElse(Set.of());
    }
}
