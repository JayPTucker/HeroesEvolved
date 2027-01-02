package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.telepathy.PossessionService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The Combo key, intent only: {@code HANDS} to hold out a hand, take the one held out, or let go ({@code combo/TrueBlue}), or {@code TOGGLE}
 * moves for two on or off (Shift + the key). The server checks everything again.
 */
public record ComboPayload(int kind) implements CustomPacketPayload {
    public static final int HANDS = 0, TOGGLE = 1;
    public static final Type<ComboPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> b.writeVarInt(p.kind), b -> new ComboPayload(b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            ServerPlayer actor = PossessionService.actionActor(sender);
            if (actor == null) return;
            if (payload.kind == TOGGLE) PowerCombos.toggle(actor);
            else if (payload.kind == HANDS) com.jayptucker.heroesevolved.combo.TrueBlue.press(actor);
        });
    }
}
