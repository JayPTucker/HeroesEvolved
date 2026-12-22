package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gui.TimeIntroCaption;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Shared captions. Phase 0 charge, 1 release, 2 ally rescue, 3 radioactive blackout/recovery, 4 Worldwalking's seam shutting on them, -1 cleanup. */
public record PowerIntroPayload(ResourceLocation power, int phase) implements CustomPacketPayload {
    public static final int SHUT = 4;
    public static final Type<PowerIntroPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            HeroesEvolved.MOD_ID, "power_intro"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PowerIntroPayload> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> { buf.writeResourceLocation(value.power); buf.writeVarInt(value.phase); },
            buf -> new PowerIntroPayload(buf.readResourceLocation(), buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(PowerIntroPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.power.getPath().equals("radiation")) {
                if (payload.phase == 3) {
                    TimeIntroCaption.clear();
                    com.jayptucker.heroesevolved.client.RadiationIntroClient.begin();
                    return;
                }
                if (payload.phase < 0) com.jayptucker.heroesevolved.client.RadiationIntroClient.clear();
            }
            if (payload.phase < 0) TimeIntroCaption.clear();
            else TimeIntroCaption.showKey("intro.heroesevolved." + payload.power.getPath()
                    + (payload.phase == 0 ? ".charge" : payload.phase == 2 ? ".rescue" : payload.phase == SHUT ? ".shut" : ".release"));
            // Out of the pod: say what to do first, and where the Journal is.
            if (payload.power.getPath().equals("bunker_3"))
                TimeIntroCaption.hint(net.minecraft.network.chat.Component.translatable("hint.heroesevolved.bunker",
                        net.minecraft.network.chat.Component.keybind("key.heroesevolved.open_journal")), 20 * 40);
        });
    }
}
