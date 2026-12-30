package com.jayptucker.heroesevolved.newpower;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a test's hero is sent, put through the network as it would be on a real server: single-player and game tests hand packets over as they are,
 * so one that can't be written (or reads back as something else) isn't noticed until somebody is thrown off a server.
 */
final class Wire {
    /** Each kind of packet that didn't come through, once, and why. */
    private static final Map<String, String> BROKEN = new ConcurrentHashMap<>();
    private Wire() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void over(ServerPlayer to, Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) { bundle.subPackets().forEach(p -> over(to, p)); return; }
        RegistryAccess registries = to.server.registryAccess();
        StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec = GameProtocols.CLIENTBOUND_TEMPLATE
                .bind(RegistryFriendlyByteBuf.decorator(registries, ConnectionType.NEOFORGE)).codec();
        String what = packet instanceof ClientboundCustomPayloadPacket(var payload) ? payload.type().id().toString() : packet.type().id().toString();
        ByteBuf first = Unpooled.buffer(), again = Unpooled.buffer();
        try {
            codec.encode(first, (Packet) packet);
            int size = first.readableBytes();
            Packet<?> there = codec.decode(first);
            if (first.isReadable()) { BROKEN.putIfAbsent(what, first.readableBytes() + " of " + size + " bytes weren't read"); return; }
            codec.encode(again, (Packet) there);
            if (again.readableBytes() != size) BROKEN.putIfAbsent(what, "it reads back as something else (" + size + " bytes, then " + again.readableBytes() + ")");
        } catch (RuntimeException e) { BROKEN.putIfAbsent(what, String.valueOf(e)); }
        finally { first.release(); again.release(); }
    }

    static Map<String, String> broken() { return BROKEN; }
}
