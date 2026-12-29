package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Somebody's far hands ({@code telekinesis/FarHands}): what each of them has in it and what it's doing. Sent when that changes, and every
 * couple of seconds for whoever has just come into view. No hands at all means they haven't got any more.
 *
 * @param level how much of the hands there is to see; {@code spent} is when none of them will come
 */
public record FarHandsPayload(int owner, int level, boolean spent, List<Hand> hands) implements CustomPacketPayload {
    /** The other one of a pair on something big; that there is one; that it's been left where {@code to} says. */
    public static final int SECOND = 1, BOTH = 2, LEFT = 4;
    /**
     * @param doing what it's doing, by its number in {@code FarHand.Doing}, and for how many ticks it has
     * @param to where that is; {@code on} is who it's at, {@code body} who's in it, and {@code lent} whose it is for now (-1 for nobody)
     */
    public record Hand(int slot, int doing, int age, int flags, Vec3 to, int on, int body, int lent, ItemStack stack) {}
    private static final int MOST = 16;
    public static final Type<FarHandsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "far_hands"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FarHandsPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.owner); b.writeVarInt(p.level); b.writeBoolean(p.spent); b.writeVarInt(p.hands.size());
        for (Hand h : p.hands) {
            b.writeByte(h.slot); b.writeByte(h.doing); b.writeVarInt(h.age); b.writeByte(h.flags); b.writeVec3(h.to);
            b.writeInt(h.on); b.writeInt(h.body); b.writeInt(h.lent);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b, h.stack);
        }
    }, b -> {
        int owner = b.readVarInt(), level = b.readVarInt();
        boolean spent = b.readBoolean();
        int n = Math.min(MOST, b.readVarInt());
        List<Hand> hands = new ArrayList<>(n);
        for (int i = 0; i < n; i++) hands.add(new Hand(b.readByte(), b.readByte(), b.readVarInt(), b.readByte(), b.readVec3(), b.readInt(), b.readInt(), b.readInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(b)));
        return new FarHandsPayload(owner, level, spent, hands);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(FarHandsPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientFarHands.accept(payload)); }
}
