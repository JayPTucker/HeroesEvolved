package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * What a player's client needs for combos: whether they can combo at all yet ({@code able}: Power Level 3), whether
 * combos are switched on, whether PvP is allowed (so players can glow), the cooldown left and its full length (ticks),
 * and the players near them they could combo with ({@code partners}, entity ids) with the combo each would make
 * ({@code combos}, ids, in the same order). Sent at login and whenever it changes (checked every half second).
 */
public record ComboStatePayload(boolean able, boolean enabled, boolean pvp, int cooldown, int cooldownTotal,
                                List<Integer> partners, List<String> combos) implements CustomPacketPayload {
    public static final Type<ComboStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboStatePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBoolean(p.able);
                b.writeBoolean(p.enabled);
                b.writeBoolean(p.pvp);
                b.writeVarInt(p.cooldown);
                b.writeVarInt(p.cooldownTotal);
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)).encode(b, p.partners);
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(64)).encode(b, p.combos);
            },
            b -> new ComboStatePayload(b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt(),
                    ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)).decode(b),
                    ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(64)).decode(b)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientCombo.set(payload));
    }
}
