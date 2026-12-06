package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.AbilityEffectRenderer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** One description per effect; the client builds the geometry locally. */
public record AbilityEffectPayload(Kind kind, Vec3 origin, Vec3 target, float scale, int actor)
        implements CustomPacketPayload {
    public AbilityEffectPayload(Kind kind, Vec3 origin, Vec3 target, float scale) {
        this(kind, origin, target, scale, com.jayptucker.heroesevolved.time.TemporalMobTime.actor());
    }
    public enum Kind {
        QUAKE_BEAM, QUAKE_IMPACT, QUAKE_PULSE, TREMOR_SCAN, QUAKE_PLUNGE,
        ELECTRIC_ARC, ELECTRIC_NOVA, PSYCHIC_PUSH, PSYCHIC_BIND, PSYCHIC_FIELD,
        TEMPORAL_BURST, TEMPORAL_FIELD, REGENERATION, BLOOD_THREAD,
        FLIGHT_BURST, FLIGHT_CYCLONE,
        QUAKE_CHANNEL, QUAKE_CONTACT, ELECTRIC_ORB, ELECTRIC_IMPACT,
        PSYCHIC_TETHER, PSYCHIC_IMPACT, HEALING_AURA, TEMPORAL_REWIND,
        DIVE_TRAIL, DIVE_IMPACT,
        QUAKE_AWAKEN_CHARGE, QUAKE_AWAKEN_RELEASE,
        FLIGHT_AWAKEN_CHARGE, FLIGHT_AWAKEN_RELEASE,
        ELECTRIC_AWAKEN_CHARGE, ELECTRIC_AWAKEN_RELEASE,
        PSYCHIC_AWAKEN_CHARGE, PSYCHIC_AWAKEN_RELEASE,
        REGEN_AWAKEN_CHARGE, REGEN_AWAKEN_RELEASE,
        CRYO_BOLT, CRYO_CHILL, CRYO_FREEZE, CRYO_SHATTER, CRYO_ICE_GROWTH,
        CRYO_BLIZZARD, CRYO_AWAKEN_CHARGE, CRYO_AWAKEN_RELEASE,
        NUCLEAR_CHARGE, NUCLEAR_SHOCKWAVE, NUCLEAR_FALLOUT, NUCLEAR_EMP,
        NUCLEAR_RAY, MIND_LINK, MIND_PULSE, SONIC_WAVE, SONIC_BURST, SONIC_SENSE,
        SPEED_TRAIL, SPEED_BURST, SPEED_IMPACT, SPEED_VORTEX, PROPHECY_THREAD,
        // Appended: the codec sends ordinals, so new kinds always go at the end.
        FIRE_BOLT, FIRE_STREAM, FIRE_RING, FIRE_NOVA, BLUE_FLAME, STEAM, PYRO_AWAKEN_CHARGE, PYRO_AWAKEN_RELEASE,
        ELECTRIC_STREAM, ELECTRIC_SKY_BOLT, ELECTRIC_TELEGRAPH, ELECTRIC_DASH, ELECTRIC_SCAR, ELECTRIC_AURA, ELECTRIC_SURGE_CHARGE,
        FLIGHT_CHARGE, FLIGHT_SKYBURST, FLIGHT_TEMPEST_CHARGE, FLIGHT_MOMENTUM, FLIGHT_DIVE_CHARGE,
        FLIGHT_RESCUE, FLIGHT_SANCTUARY, FLIGHT_ROLL, FLIGHT_JETSTREAM,
        FLIGHT_THERMAL_MARK, FLIGHT_THERMAL, FLIGHT_VACUUM, FLIGHT_PRESSURE_WAVE,
        RADIATION_CONE, RADIATION_PULSE, RADIATION_FIELD, RADIATION_BEAM, RADIATION_DOSE, RADIATION_CHAIN,
        REGEN_MEND, REGEN_BOND, REGEN_EJECT, REGEN_RECKLESS, REGEN_SECOND_LIFE, REGEN_REVIVE, REGEN_SEVER,
        TIME_FOLD, TIME_SLOW_PULSE, TIME_STOP_PULSE, TIME_REWIND_ARRIVE, TIME_SNAPSHOT,
        TK_GATHER, TK_ORBIT, TK_LAUNCH, TK_IMPACT, TK_GRIP, TK_WAVE, TK_BARRIER, TK_WELL, TK_STEP,
        SONIC_NOTE, SONIC_NOTE_BURST, SONIC_WALL, SONIC_CRESCENDO_CHARGE, SONIC_CRESCENDO, SONIC_LANDING,
        SPEED_AURA, SPEED_BOOM, SPEED_ZIP, SPEED_CYCLONE, SPEED_STREAK, SPEED_BOLT, SPEED_PERCEPTION,
        SPEED_VIBRATE, DENSITY_RIPPLE, DENSITY_SHIFT, DENSITY_GHOST, DENSITY_DENSE, DENSITY_REACH, DENSITY_EMBED,
        DENSITY_SURFACE, DENSITY_HOLLOW, DENSITY_SLAM, DENSITY_FOOTSTEP,
        QUAKE_RINGS, QUAKE_RESONATE, QUAKE_FISSURE, QUAKE_ERUPT, QUAKE_STRAIN, QUAKE_HEARTBEAT, QUAKE_FRACTURE,
        PYRO_FLIGHT, PYRO_METEOR, PYRO_SPEAR_CHARGE, PYRO_SUN, PYRO_HAND_JET,
        PYRO_LASH, PYRO_MANTLE, PYRO_CAUTERIZE, PYRO_MINE_ARM, PYRO_MINE_ERUPT,
        PYRO_LANCE, PYRO_SHEPHERD, PYRO_FIRESTORM, PYRO_COLLAPSE,
        OPTIC_FADE, OPTIC_REFORM, OPTIC_RIPPLE, OPTIC_STEP, OPTIC_VEIL, OPTIC_BURST, OPTIC_THREAD, OPTIC_FOOTSTEP, OPTIC_DECOY_SHATTER,
        CRYO_RIME_STREAM, CRYO_SCULPT, CRYO_RIDE, CRYO_RIBBON, CRYO_PRISON,
        CRYO_FRACTURE, CRYO_WHITEOUT, CRYO_BRANCH,
        CRYO_LANCE_FORGE, CRYO_LANCE_FLIGHT, CRYO_ARMOR, CRYO_SNAP, CRYO_REBOUND,
        CRYO_LOOM, CRYO_COCOON, CRYO_CONSTELLATION,
        MATTER_WEAVE, MATTER_SHARD, MATTER_COLLAPSE, MATTER_SHIELD,
        GRID_SHORT, GRID_CHARGE, GRID_SIPHON, ELECTRIC_BLACKOUT,
        TIME_SINGULARITY, TIME_SINGULARITY_COLLAPSE, PYRO_PHOENIX, PYRO_PHOENIX_STRIKE,
        // Superspeed's skills: Reflex Focus settling in, a dodge, the Mirage's crowd of afterimages (re-sent while it
        // lasts), Momentum Strike, Slipstream Rescue (scale 10+ for the passenger) and Lightning Throw (10+ for a hop)
        SPEED_FOCUS, SPEED_DODGE, SPEED_MIRAGE, SPEED_STRIKE, SPEED_SLIPSTREAM, SPEED_THROW,
        // Perception (and Flash Time) starting: a pulse of lightning off the runner's body (scale the field's radius)
        SPEED_PULSE,
        // Glacier Ride: a double-tapped leap (origin the take-off, target the landing, scale the arc's height), a landing
        // or kick-off (scale 1 + momentum), the launch on letting go at speed (scale the speed) and a ram (scale damage)
        CRYO_RIDE_LEAP, CRYO_RIDE_LAND, CRYO_RIDE_LAUNCH, CRYO_RIDE_RAM,
        // A blast in bent time (TimeBlasts): origin its heart, scale its reach, and the target's height over the heart
        // what it is doing (below: gone off; under 1: held in stopped time; else 1 + its spreading front)
        TIME_BLAST
    }

    public static final Type<AbilityEffectPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ability_effect"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AbilityEffectPayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeEnum(payload.kind);
                buffer.writeVec3(payload.origin);
                buffer.writeVec3(payload.target);
                buffer.writeFloat(payload.scale);
                buffer.writeVarInt(payload.actor);
            }, buffer -> new AbilityEffectPayload(buffer.readEnum(Kind.class),
                    buffer.readVec3(), buffer.readVec3(), buffer.readFloat(), buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AbilityEffectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientMobTime.effect(payload.actor(), () -> AbilityEffectRenderer.play(payload)));
    }
}
