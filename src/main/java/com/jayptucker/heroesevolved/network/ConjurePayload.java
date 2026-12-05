package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A body's coat and conjured armour ({@code conjure/Imbue}, {@code conjure/ConjuredArmor}), for everyone watching it:
 * the coat's element (-1 none) and when it was laid; the armour's element (-1 none), the game time each piece lands
 * (feet, legs, chest, head; -1 where none), how much of each is left (0 to 1) and when Mountain Armor roused it (-1 not).
 * Sent on every change and when someone starts watching.
 */
public record ConjurePayload(int entity, int coat, long coatSince, int armor, long[] formed, float[] left, long roused) implements CustomPacketPayload {
    public static final Type<ConjurePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "conjure"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConjurePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entity); b.writeVarInt(p.coat + 1); b.writeVarLong(Math.max(0, p.coatSince)); b.writeVarInt(p.armor + 1);
                for (int i = 0; i < 4; i++) { b.writeVarLong(p.formed[i] + 1); b.writeFloat(p.left[i]); }
                b.writeVarLong(p.roused + 1);
            },
            b -> {
                int entity = b.readVarInt(), coat = b.readVarInt() - 1;
                long since = b.readVarLong();
                int armor = b.readVarInt() - 1;
                long[] formed = new long[4];
                float[] left = new float[4];
                for (int i = 0; i < 4; i++) { formed[i] = b.readVarLong() - 1; left[i] = b.readFloat(); }
                return new ConjurePayload(entity, coat, since, armor, formed, left, b.readVarLong() - 1);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ConjurePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.conjure.ClientConjure.update(payload));
    }
}
