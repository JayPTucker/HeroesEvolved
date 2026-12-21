package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sylar's death as a film for this client (endgame/LastCut; the beats are endgame/LastCutGeometry's): his last hit
 * landed at level tick {@code start}; {@code stabber} (-1 for nobody) runs him through, blinking in if {@code blink},
 * with {@code blade}, from {@code left} to before him at {@code ground}, facing him along {@code facing} reversed, and
 * the burst throws them {@code thrown} blocks back. Sent again as they blink, and when the console moves the clock.
 */
public record LastCutPayload(long start, int sylar, int stabber, boolean blink, ItemStack blade, Vec3 ground, Vec3 facing,
                             double thrown, Vec3 left) implements CustomPacketPayload {
    public static final Type<LastCutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_cut"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LastCutPayload> STREAM_CODEC = StreamCodec.of(LastCutPayload::write, LastCutPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, LastCutPayload p) {
        buf.writeLong(p.start);
        buf.writeVarInt(p.sylar);
        buf.writeVarInt(p.stabber + 1);
        buf.writeBoolean(p.blink);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.blade);
        vec(buf, p.ground);
        vec(buf, p.facing);
        buf.writeDouble(p.thrown);
        vec(buf, p.left);
    }

    private static LastCutPayload read(RegistryFriendlyByteBuf buf) {
        return new LastCutPayload(buf.readLong(), buf.readVarInt(), buf.readVarInt() - 1, buf.readBoolean(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), vec(buf), vec(buf), buf.readDouble(), vec(buf));
    }

    private static void vec(RegistryFriendlyByteBuf buf, Vec3 v) { buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z); }

    private static Vec3 vec(RegistryFriendlyByteBuf buf) { return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LastCutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.LastCutClient.accept(payload));
    }
}
