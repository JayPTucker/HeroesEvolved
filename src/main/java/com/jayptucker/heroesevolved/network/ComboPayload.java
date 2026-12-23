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
 * The Combo key, intent only: {@code PRESS} on the foe with this entity id (-1 for none: it can still join a partner's
 * open window), {@code TOGGLE} combos on or off (Shift + the key), or {@code HANDS} with no foe in it: hold out a hand, take
 * the one held out, or let go ({@code combo/TrueBlue}). The server checks everything again.
 */
public record ComboPayload(int kind, int target) implements CustomPacketPayload {
    public static final int PRESS = 0, TOGGLE = 1, HANDS = 2;
    public static final Type<ComboPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.kind); b.writeVarInt(p.target + 1); },
            b -> new ComboPayload(b.readVarInt(), b.readVarInt() - 1));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            ServerPlayer actor = PossessionService.actionActor(sender);
            if (actor == null) return;
            if (payload.kind == TOGGLE) PowerCombos.toggle(actor);
            else if (payload.kind == PRESS) PowerCombos.press(actor, payload.target);
            else if (payload.kind == HANDS) com.jayptucker.heroesevolved.combo.TrueBlue.press(actor);
        });
    }
}
