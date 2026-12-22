package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * A piece of the old land behind a Worldwalker's seams ({@code worldwalking/OldLand}): the ground round {@code centre}, a
 * place in this world, taken {@code offset} away in the other one. Every seam of theirs shows the pieces of one land at
 * one offset. {@code land} is the bearer's entity id, {@code piece} which of their pieces this replaces; no snapshot ends
 * them all.
 */
public record OldLandPayload(int land, int piece, BlockPos centre, BlockPos offset, @Nullable BreachSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<OldLandPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "old_land"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OldLandPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.land); b.writeBoolean(p.snapshot != null);
        if (p.snapshot == null) return;
        b.writeVarInt(p.piece); b.writeBlockPos(p.centre);
        b.writeInt(p.offset.getX()); b.writeInt(p.offset.getY()); b.writeInt(p.offset.getZ());
        p.snapshot.write(b);
    }, b -> {
        int land = b.readVarInt();
        if (!b.readBoolean()) return ended(land);
        return new OldLandPayload(land, b.readVarInt(), b.readBlockPos(), new BlockPos(b.readInt(), b.readInt(), b.readInt()), BreachSnapshot.read(b));
    });

    public static OldLandPayload ended(int land) { return new OldLandPayload(land, 0, BlockPos.ZERO, BlockPos.ZERO, null); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OldLandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.accept(payload));
    }
}
