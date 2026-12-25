package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.telepathy.PossessionService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A new-world flyer's keys ({@code newpower/Soaring}): what they want, never where they are. */
public record SoarPayload(int kind, float forward, float strafe, boolean rise, boolean descend) implements CustomPacketPayload {
    public static final int INPUT = 0, TOGGLE = 1, FASTER = 2, SLOWER = 3,
            /** Jump held as they fall ({@code overgrowth/Runner}: Dandelion), or let go. */
            DRIFT = 4,
            /** Against a wall and pushing up it ({@code duplication/GettingAround}: a ladder of themselves), or off it. */
            CLIMB = 5;
    public static final Type<SoarPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "soar"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoarPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeByte(p.kind); b.writeFloat(p.forward); b.writeFloat(p.strafe); b.writeBoolean(p.rise); b.writeBoolean(p.descend); },
            b -> new SoarPayload(b.readByte(), b.readFloat(), b.readFloat(), b.readBoolean(), b.readBoolean()));

    public static SoarPayload of(int kind) { return new SoarPayload(kind, 0, 0, false, false); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SoarPayload p, IPayloadContext c) {
        c.enqueueWork(() -> {
            if (!(c.player() instanceof ServerPlayer sender)) return;
            ServerPlayer actor = PossessionService.actionActor(sender);
            if (actor == null) return;
            switch (p.kind) {
                case INPUT -> Soaring.input(actor, p.forward, p.strafe, p.rise, p.descend);
                case TOGGLE -> Soaring.toggle(actor);
                case FASTER -> Soaring.changeSpeed(actor, 1);
                case SLOWER -> Soaring.changeSpeed(actor, -1);
                case DRIFT -> com.jayptucker.heroesevolved.overgrowth.Runner.drift(actor, p.rise);
                case CLIMB -> com.jayptucker.heroesevolved.duplication.GettingAround.climb(actor, p.rise);
                default -> {}
            }
        });
    }
}
