package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a hydrokinetic's water is and what it is doing there ({@code hydro/Waters}), for everyone who can see them. It is no
 * entity: this is sent once each time that changes, and the client draws it every frame from this alone, on the same clock the
 * server moves it by. {@code which} is 0, or 1 for a second one; {@code guest} whoever it is wrapped round, or -1; {@code road}
 * the ground it runs along; {@code life} how long it does it for.
 */
public record WaterPayload(int owner, int which, int shape, Vec3 at, Vec3 to, int life, int size, int guest, List<Vec3> road) implements CustomPacketPayload {
    public static final Type<WaterPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "water"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WaterPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.owner); b.writeByte(p.which); b.writeByte(p.shape); b.writeVec3(p.at); b.writeVec3(p.to);
                b.writeVarInt(p.life); b.writeByte(p.size); b.writeInt(p.guest); b.writeByte(Math.min(200, p.road.size()));
                for (int i = 0; i < Math.min(200, p.road.size()); i++) b.writeVector3f(p.road.get(i).subtract(p.at).toVector3f());
            },
            b -> {
                int owner = b.readVarInt(), which = b.readByte(), shape = b.readByte();
                Vec3 at = b.readVec3(), to = b.readVec3();
                int life = b.readVarInt(), size = b.readByte(), guest = b.readInt(), n = b.readUnsignedByte();
                List<Vec3> road = new ArrayList<>(Math.min(n, 200));
                for (int i = 0; i < n; i++) road.add(at.add(new Vec3(b.readVector3f())));
                return new WaterPayload(owner, which, shape, at, to, life, size, guest, road);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(WaterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWaters.receive(payload));
    }
}
