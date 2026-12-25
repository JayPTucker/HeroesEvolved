package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.combat.Ultimates.Ultimate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which Ultimate each class mechanic in {@code skill_trees.json} plays. The mechanics keep the ids of the class
 * abilities they replaced, so loadouts, keys and saved classes still match.
 */
final class UltimateTable {
    private UltimateTable() {}

    static Map<String, Ultimate> build() {
        Map<String, Ultimate> m = new LinkedHashMap<>();
        // Superspeed
        m.put("lightning_flurry", com.jayptucker.heroesevolved.speed.SpeedUltimates.OFFENSE);
        m.put("phase_blur", com.jayptucker.heroesevolved.speed.SpeedUltimates.DEFENSE);
        m.put("relay_run", com.jayptucker.heroesevolved.speed.SpeedUltimates.SUPPORT);
        // Pyrokinesis
        m.put("sunfall", com.jayptucker.heroesevolved.pyro.PyroUltimates.OFFENSE);
        m.put("ember_shroud", com.jayptucker.heroesevolved.pyro.PyroUltimates.DEFENSE);
        m.put("hearthfire", com.jayptucker.heroesevolved.pyro.PyroUltimates.SUPPORT);
        // Electrokinesis
        m.put("tesla_spire", com.jayptucker.heroesevolved.electro.ElectroUltimates.OFFENSE);
        m.put("faraday_cage", com.jayptucker.heroesevolved.electro.ElectroUltimates.DEFENSE);
        m.put("jumpstart", com.jayptucker.heroesevolved.electro.ElectroUltimates.SUPPORT);
        // Hydrokinesis
        m.put("hydro_tsunami", com.jayptucker.heroesevolved.hydro.HydroUltimates.OFFENSE);
        m.put("hydro_tidal_dome", com.jayptucker.heroesevolved.hydro.HydroUltimates.DEFENSE);
        m.put("hydro_healing_spring", com.jayptucker.heroesevolved.hydro.HydroUltimates.SUPPORT);
        // Cryokinesis
        m.put("hailstorm", com.jayptucker.heroesevolved.cryo.CryoUltimates.OFFENSE);
        m.put("crystal_bastion", com.jayptucker.heroesevolved.cryo.CryoUltimates.DEFENSE);
        m.put("aurora_veil", com.jayptucker.heroesevolved.cryo.CryoUltimates.SUPPORT);
        // Flight
        m.put("tempest_drill", com.jayptucker.heroesevolved.flight.FlightUltimates.OFFENSE);
        m.put("gale_wall", com.jayptucker.heroesevolved.flight.FlightUltimates.DEFENSE);
        m.put("formation_flight", com.jayptucker.heroesevolved.flight.FlightUltimates.SUPPORT);
        // Quake
        m.put("fissure_maw", com.jayptucker.heroesevolved.quake.QuakeUltimates.OFFENSE);
        m.put("stone_rampart", com.jayptucker.heroesevolved.quake.QuakeUltimates.DEFENSE);
        m.put("bedrock_stance", com.jayptucker.heroesevolved.quake.QuakeUltimates.SUPPORT);
        // Sonic Resonance
        m.put("resonance_cascade", com.jayptucker.heroesevolved.sonic.SonicUltimates.OFFENSE);
        m.put("silence_dome", com.jayptucker.heroesevolved.sonic.SonicUltimates.DEFENSE);
        m.put("battle_hymn", com.jayptucker.heroesevolved.sonic.SonicUltimates.SUPPORT);
        // Telepathy
        m.put("psychic_storm", com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.OFFENSE);
        m.put("blind_spot", com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.DEFENSE);
        m.put("hive_mind", com.jayptucker.heroesevolved.telepathy.TelepathyUltimates.SUPPORT);
        // Telekinesis
        m.put("implosion", com.jayptucker.heroesevolved.telekinesis.KineticUltimates.OFFENSE);
        m.put("debris_halo", com.jayptucker.heroesevolved.telekinesis.KineticUltimates.DEFENSE);
        m.put("gathering_hand", com.jayptucker.heroesevolved.telekinesis.KineticUltimates.SUPPORT);
        // Space-Time Manipulation
        m.put("hour_hand", com.jayptucker.heroesevolved.time.TimeUltimates.OFFENSE);
        m.put("time_loop", com.jayptucker.heroesevolved.time.TimeUltimates.DEFENSE);
        m.put("borrowed_time", com.jayptucker.heroesevolved.time.TimeUltimates.SUPPORT);
        // Regeneration
        m.put("vital_burst", com.jayptucker.heroesevolved.regeneration.RegenUltimates.OFFENSE);
        m.put("undying", com.jayptucker.heroesevolved.regeneration.RegenUltimates.DEFENSE);
        m.put("lifebloom", com.jayptucker.heroesevolved.regeneration.RegenUltimates.SUPPORT);
        // Invisibility
        m.put("shadow_strike", com.jayptucker.heroesevolved.invisibility.ForceUltimates.OFFENSE);
        m.put("refraction_cloak", com.jayptucker.heroesevolved.invisibility.ForceUltimates.DEFENSE);
        m.put("prism_haze", com.jayptucker.heroesevolved.invisibility.ForceUltimates.SUPPORT);
        // Empathic Mimicry
        m.put("prismatic_overflow", com.jayptucker.heroesevolved.mimicry.MimicUltimates.OFFENSE);
        m.put("empathic_ward", com.jayptucker.heroesevolved.mimicry.MimicUltimates.DEFENSE);
        m.put("kindred_light", com.jayptucker.heroesevolved.mimicry.MimicUltimates.SUPPORT);
        // Matter Assembly
        m.put("forge_cannon", com.jayptucker.heroesevolved.assembly.AssemblyUltimates.OFFENSE);
        m.put("bulwark_lattice", com.jayptucker.heroesevolved.assembly.AssemblyUltimates.DEFENSE);
        m.put("mending_lattice", com.jayptucker.heroesevolved.assembly.AssemblyUltimates.SUPPORT);
        // Vibe
        m.put("vibe_crosswave", com.jayptucker.heroesevolved.vibe.VibeUltimates.OFFENSE);
        m.put("vibe_mirror", com.jayptucker.heroesevolved.vibe.VibeUltimates.DEFENSE);
        m.put("vibe_sanctuary", com.jayptucker.heroesevolved.vibe.VibeUltimates.SUPPORT);
        // Power Amplification
        m.put("amp_lightning_cannon", com.jayptucker.heroesevolved.amplify.AmpUltimates.OFFENSE);
        m.put("amp_lights_back_on", com.jayptucker.heroesevolved.amplify.AmpUltimates.DEFENSE);
        m.put("amp_got_your_back", com.jayptucker.heroesevolved.amplify.AmpUltimates.SUPPORT);
        // Shapeshifting
        m.put("shapeshifting_many_hands", com.jayptucker.heroesevolved.shapeshift.ShapeUltimates.OFFENSE);
        m.put("shapeshifting_plate_mail", com.jayptucker.heroesevolved.shapeshift.ShapeUltimates.DEFENSE);
        m.put("shapeshifting_masquerade", com.jayptucker.heroesevolved.shapeshift.ShapeUltimates.SUPPORT);
        // Geokinesis
        m.put("phase_eruption", com.jayptucker.heroesevolved.phasing.DensityUltimates.OFFENSE);
        m.put("dense_bulwark", com.jayptucker.heroesevolved.phasing.DensityUltimates.DEFENSE);
        m.put("phase_field", com.jayptucker.heroesevolved.phasing.DensityUltimates.SUPPORT);
        // Power Absorption
        m.put("absorb_hollow", com.jayptucker.heroesevolved.absorption.AbsorptionUltimates.OFFENSE);
        m.put("absorb_drink", com.jayptucker.heroesevolved.absorption.AbsorptionUltimates.DEFENSE);
        m.put("absorb_transfusion", com.jayptucker.heroesevolved.absorption.AbsorptionUltimates.SUPPORT);
        // Induced Radioactivity
        m.put("ground_zero", com.jayptucker.heroesevolved.radiation.RadiationUltimates.OFFENSE);
        m.put("containment_dome", com.jayptucker.heroesevolved.radiation.RadiationUltimates.DEFENSE);
        m.put("reactor_hearth", com.jayptucker.heroesevolved.radiation.RadiationUltimates.SUPPORT);
        // Aurora
        m.put("aurora_iron_tide", com.jayptucker.heroesevolved.aurora.AuroraUltimates.OFFENSE);
        m.put("aurora_magnetosphere", com.jayptucker.heroesevolved.aurora.AuroraUltimates.DEFENSE);
        m.put("aurora_northern_lights", com.jayptucker.heroesevolved.aurora.AuroraUltimates.SUPPORT);
        // Sunborn
        m.put("sunborn_sunspear", com.jayptucker.heroesevolved.sunborn.SunbornUltimates.OFFENSE);
        m.put("sunborn_aureole", com.jayptucker.heroesevolved.sunborn.SunbornUltimates.DEFENSE);
        m.put("sunborn_long_day", com.jayptucker.heroesevolved.sunborn.SunbornUltimates.SUPPORT);
        // Worldwalking
        m.put("worldwalking_thousand_doors", com.jayptucker.heroesevolved.worldwalking.WorldwalkingUltimates.OFFENSE);
        m.put("worldwalking_other_side", com.jayptucker.heroesevolved.worldwalking.WorldwalkingUltimates.DEFENSE);
        m.put("worldwalking_crossroads", com.jayptucker.heroesevolved.worldwalking.WorldwalkingUltimates.SUPPORT);
        // Redshift
        m.put("redshift_dark_star", com.jayptucker.heroesevolved.redshift.RedshiftUltimates.OFFENSE);
        m.put("redshift_too_late", com.jayptucker.heroesevolved.redshift.RedshiftUltimates.DEFENSE);
        m.put("redshift_everybody_run", com.jayptucker.heroesevolved.redshift.RedshiftUltimates.SUPPORT);
        // Heavyweight
        m.put("heavyweight_big_swing", com.jayptucker.heroesevolved.heavyweight.HeavyweightUltimates.OFFENSE);
        m.put("heavyweight_hold_up_the_sky", com.jayptucker.heroesevolved.heavyweight.HeavyweightUltimates.DEFENSE);
        m.put("heavyweight_many_hands", com.jayptucker.heroesevolved.heavyweight.HeavyweightUltimates.SUPPORT);
        // Shade
        m.put("shade_falls_first", com.jayptucker.heroesevolved.shade.ShadeUltimates.OFFENSE);
        m.put("shade_cupped_hands", com.jayptucker.heroesevolved.shade.ShadeUltimates.DEFENSE);
        m.put("shade_good_night", com.jayptucker.heroesevolved.shade.ShadeUltimates.SUPPORT);
        // Overgrowth
        m.put("overgrowth_flytrap", com.jayptucker.heroesevolved.overgrowth.OvergrowthUltimates.OFFENSE);
        m.put("overgrowth_old_oak", com.jayptucker.heroesevolved.overgrowth.OvergrowthUltimates.DEFENSE);
        m.put("overgrowth_harvest_home", com.jayptucker.heroesevolved.overgrowth.OvergrowthUltimates.SUPPORT);
        // Entropy
        m.put("entropy_everything_goes", com.jayptucker.heroesevolved.entropy.EntropyUltimates.OFFENSE);
        m.put("entropy_nothing_lands", com.jayptucker.heroesevolved.entropy.EntropyUltimates.DEFENSE);
        m.put("entropy_good_as_new", com.jayptucker.heroesevolved.entropy.EntropyUltimates.SUPPORT);
        // Duplication
        m.put("duplication_pile_on", com.jayptucker.heroesevolved.duplication.DuplicationUltimates.OFFENSE);
        m.put("duplication_arm_in_arm", com.jayptucker.heroesevolved.duplication.DuplicationUltimates.DEFENSE);
        m.put("duplication_plus_one", com.jayptucker.heroesevolved.duplication.DuplicationUltimates.SUPPORT);
        // Mirage
        m.put("mirage_nothing_under_them", com.jayptucker.heroesevolved.mirage.MirageUltimates.OFFENSE);
        m.put("mirage_safe_as_houses", com.jayptucker.heroesevolved.mirage.MirageUltimates.DEFENSE);
        m.put("mirage_youre_fine", com.jayptucker.heroesevolved.mirage.MirageUltimates.SUPPORT);
        return Map.copyOf(m);
    }
}
