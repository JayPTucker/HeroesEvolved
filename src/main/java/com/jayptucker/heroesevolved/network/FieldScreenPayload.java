package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A Force Field Generator as it stands, for its page: opens it, or brings an open one up to date.
 *
 * @param mine    whether this player may change anything
 * @param doing   {@code ForceFieldGeneratorBlockEntity.Doing}
 * @param down    seconds until it can stand again after it was broken
 * @param refused why it may not stand here, or ""
 * @param said    how the last press went, or "" ({@code FieldActions.said}); {@link #OPENS} when somebody has just used it, the only one that opens a page
 */
public record FieldScreenPayload(BlockPos at, int level, int reach, int stored, boolean on, boolean anyone, boolean mine, int doing, int down, String refused, String owner, String said) implements CustomPacketPayload {
    public static final String OPENS = "opens";
    public static final Type<FieldScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "force_field_screen"));
    public static final StreamCodec<FriendlyByteBuf, FieldScreenPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.at);
        buf.writeByte(p.level);
        buf.writeByte(p.reach);
        buf.writeVarInt(p.stored);
        buf.writeBoolean(p.on);
        buf.writeBoolean(p.anyone);
        buf.writeBoolean(p.mine);
        buf.writeByte(p.doing);
        buf.writeVarInt(p.down);
        buf.writeUtf(p.refused, 32);
        buf.writeUtf(p.owner, 32);
        buf.writeUtf(p.said, 32);
    }, buf -> new FieldScreenPayload(buf.readBlockPos(), buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readByte(), buf.readVarInt(),
            buf.readUtf(32), buf.readUtf(32), buf.readUtf(32)));

    public FieldScreenPayload saying(String now) { return new FieldScreenPayload(at, level, reach, stored, on, anyone, mine, doing, down, refused, owner, now); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FieldScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.gui.screen.ForceFieldScreen.told(payload));
    }
}
