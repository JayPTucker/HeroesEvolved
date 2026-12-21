package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/**
 * Who is in a group conversation in the dialogue box (story/dialogue/Dialogue) and who leads it: sent as it starts,
 * when the lead changes hands and when someone leaves. Only {@code leader} can go on or pick a reply; the box shows the
 * others that. {@code ids} and {@code names} are everyone in it, in the same order; {@code notice} (empty for none) is
 * what just happened, shown over the box for a few seconds, since chat is hidden while it is up. A conversation with one
 * player never sends it.
 */
public record DialogueGroupPayload(int talk, UUID leader, List<UUID> ids, List<String> names, Component notice)
        implements CustomPacketPayload {
    /** No more than this many in one conversation's list. */
    private static final int MAX = 32;

    /** A crowd past {@link #MAX} is cut to it, so encoding can't fail and drop everyone in it. */
    public DialogueGroupPayload {
        if (ids.size() > MAX) ids = List.copyOf(ids.subList(0, MAX));
        if (names.size() > MAX) names = List.copyOf(names.subList(0, MAX));
    }

    public static final Type<DialogueGroupPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dialogue_group"));
    public static final net.minecraft.network.codec.StreamCodec<RegistryFriendlyByteBuf, DialogueGroupPayload> STREAM_CODEC =
            net.minecraft.network.codec.StreamCodec.ofMember(DialogueGroupPayload::write, DialogueGroupPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(talk);
        UUIDUtil.STREAM_CODEC.encode(buf, leader);
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)).encode(buf, ids);
        ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(MAX)).encode(buf, names);
        ComponentSerialization.STREAM_CODEC.encode(buf, notice);
    }

    private static DialogueGroupPayload read(RegistryFriendlyByteBuf buf) {
        return new DialogueGroupPayload(buf.readVarInt(), UUIDUtil.STREAM_CODEC.decode(buf),
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)).decode(buf),
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(MAX)).decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf));
    }

    /** The name of whoever leads, or "". */
    public String leaderName() {
        int k = ids.indexOf(leader);
        return k < 0 || k >= names.size() ? "" : names.get(k);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DialogueGroupPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.gui.screen.DialogueScreen.group(payload));
    }
}
