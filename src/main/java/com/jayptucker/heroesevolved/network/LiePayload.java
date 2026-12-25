package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Something to draw that isn't there ({@code mirage/Lie}). {@code wire} is about this viewer or this message: only its
 * teller's own side is ever sent {@link #OURS}, whose it is and how far it is believed. Everybody else gets a wolf, a wall
 * or a giant and nothing to say it's a lie. {@link #moved} is the small message while it walks or is believed a little more,
 * {@link #gone} says how it went.
 */
public record LiePayload(int id, int wire, int owner, int shape, int seed, Vec3 at, float yaw, int age, float belief, int trueFor, int state, int on, int to, Vec3 way, Blocks blocks)
        implements CustomPacketPayload {
    /** This viewer's side told it; this viewer did; its shadow is down; it is over; found out; it had its blow; it was never touched; taken back unseen; only out of sight; it only moved. */
    public static final int OURS = 1, MINE = 2, TRUE = 4, GONE = 8, FOUND = 16, SPENT = 32, FADED = 64, TAKEN = 128, QUIET = 256, MOVED = 512;
    public static final Type<LiePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "lie"));
    private static final int MOST = 4096;

    /** A picture made of blocks: which, and where from its corner. */
    public record Blocks(BlockPos corner, List<BlockPos> places, List<BlockState> states) {}
    public static final Blocks NOTHING = new Blocks(BlockPos.ZERO, List.of(), List.of());

    public static final StreamCodec<RegistryFriendlyByteBuf, LiePayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.id); b.writeVarInt(p.wire);
        if ((p.wire & GONE) != 0) return;
        b.writeVec3(p.at); b.writeFloat(p.yaw); b.writeFloat(p.belief);
        if ((p.wire & MOVED) != 0) return;
        b.writeVarInt(p.owner + 1); b.writeByte(p.shape); b.writeVarInt(p.seed); b.writeVarInt(p.age); b.writeVarInt(p.trueFor + 1); b.writeVarInt(p.state); b.writeVarInt(p.on + 1); b.writeVarInt(p.to + 1);
        b.writeFloat((float) p.way.x); b.writeFloat((float) p.way.y); b.writeFloat((float) p.way.z);
        int n = Math.min(MOST, p.blocks.places.size());
        b.writeVarInt(n);
        if (n == 0) return;
        b.writeBlockPos(p.blocks.corner);
        for (int i = 0; i < n; i++) {
            BlockPos at = p.blocks.places.get(i);
            b.writeByte(at.getX()); b.writeByte(at.getY()); b.writeByte(at.getZ()); b.writeVarInt(Block.getId(p.blocks.states.get(i)));
        }
    }, b -> {
        int id = b.readVarInt(), wire = b.readVarInt();
        if ((wire & GONE) != 0) return gone(id, wire);
        Vec3 at = b.readVec3();
        float yaw = b.readFloat(), belief = b.readFloat();
        if ((wire & MOVED) != 0) return moved(id, at, yaw, belief);
        int owner = b.readVarInt() - 1, shape = b.readUnsignedByte(), seed = b.readVarInt(), age = b.readVarInt(), trueFor = b.readVarInt() - 1, state = b.readVarInt(), on = b.readVarInt() - 1, to = b.readVarInt() - 1;
        Vec3 way = new Vec3(b.readFloat(), b.readFloat(), b.readFloat());
        int n = Math.min(MOST, b.readVarInt());
        Blocks blocks = NOTHING;
        if (n > 0) {
            BlockPos corner = b.readBlockPos();
            List<BlockPos> places = new ArrayList<>(n);
            List<BlockState> states = new ArrayList<>(n);
            for (int i = 0; i < n; i++) { places.add(new BlockPos(b.readByte(), b.readByte(), b.readByte())); states.add(Block.stateById(b.readVarInt())); }
            blocks = new Blocks(corner, places, states);
        }
        return new LiePayload(id, wire, owner, shape, seed, at, yaw, age, belief, trueFor, state, on, to, way, blocks);
    });

    public static LiePayload gone(int id, int how) { return new LiePayload(id, GONE | how, -1, 0, 0, Vec3.ZERO, 0, 0, -1, -1, 0, -1, -1, Vec3.ZERO, NOTHING); }
    public static LiePayload moved(int id, Vec3 at, float yaw, float belief) { return new LiePayload(id, MOVED, -1, 0, 0, at, yaw, 0, belief, -1, 0, -1, -1, Vec3.ZERO, NOTHING); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LiePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientLies.accept(payload));
    }
}
