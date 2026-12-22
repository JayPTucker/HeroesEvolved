package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FlightVisualStatePayload(
        int entityId,
        boolean flightActive,
        boolean cycloneActive,
        boolean flightEnabled,
        int speedStep,
        int telemetry
) implements CustomPacketPayload {
    /**
     * Sunborn's Sunflight (newpower/Soaring): it flies like Flight and is drawn by its own glow and beam. It is flame
     * flight's blue bit without its own (32768), and flame flight's boost bit is its Sun Walk: every bit was taken.
     */
    public static final int SUNFLIGHT = 1 << 16;
    public static final int TAKEOFF = 1 << 18;
    public static final int BURST = 1 << 19;
    public static final int DIVE_RELEASED = 1 << 20;
    public static final int VACUUM = 1 << 21;
    public static final int WIDE_VACUUM = 1 << 22;
    /** Skyhook's spin before the throw; the throw's direction index rides in the six bits above it. */
    public static final int SKYHOOK_SPIN = 1 << 23;
    public static final int SKYHOOK_DIRECTION_SHIFT = 24;
    /** The roll under way is a backflip. */
    public static final int FLIP = 1 << 30;
    /** The sound barrier would break if the flyer crossed it now: the art draws the collar of the boom to come. */
    public static final int BARRIER_READY = 1 << 31;

    public static final Type<FlightVisualStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "flight_visual_state"
            ));

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            FlightVisualStatePayload
    > STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            FlightVisualStatePayload::entityId,
            ByteBufCodecs.BOOL,
            FlightVisualStatePayload::flightActive,
            ByteBufCodecs.BOOL,
            FlightVisualStatePayload::cycloneActive,
            ByteBufCodecs.BOOL,
            FlightVisualStatePayload::flightEnabled,
            ByteBufCodecs.VAR_INT,
            FlightVisualStatePayload::speedStep,
            ByteBufCodecs.VAR_INT,
            FlightVisualStatePayload::telemetry,
            FlightVisualStatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            FlightVisualStatePayload payload,
            IPayloadContext context
    ) {
        // This data only controls client rendering. Flight mechanics remain
        // fully server-authoritative in FlightService.
        ClientFlightVisualState.update(
                payload.entityId(),
                payload.flightActive(),
                payload.cycloneActive(),
                payload.flightEnabled(),
                payload.speedStep(),
                payload.telemetry()
        );
    }
}
