package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * One page of a face-to-face conversation for the dialogue box (story/dialogue/Dialogue): who is speaking (an entity id
 * for the portrait, -1 for narration), their name, the line, and the replies to pick from (none: click to go on).
 * {@code voice} is the pitch of the typing blips in hundredths (0 for none). {@link #CLOSE} in {@code flags} shuts the
 * box.
 */
public record DialoguePayload(int talk, int page, int speaker, Component name, Component text, List<Component> options,
                              int flags, int voice) implements CustomPacketPayload {
    /** The line is shouted (bold, red); the box shakes as it opens; narration (no portrait); the box shuts. */
    public static final int SHOUT = 1, SHAKE = 2, NARRATION = 4, CLOSE = 8;
    /** The page can't be clicked past: the story moves it on by itself. */
    public static final int HELD = 16;
    /** A vote: everyone in the conversation picks a reply, not only its leader (with a {@link DialogueVotePayload} tally). */
    public static final int VOTE = 32;
    /** A line said in passing (story/dialogue/Speech): the server moves it on; the box shows it as any other. */
    public static final int PASSING = 64;
    /**
     * The most replies one page can carry, on the network and in the box (story/dialogue/Dialogue pages a longer menu).
     * Encoding a page with more threw and dropped the connection: Claire's nine at home (December 20, 2026).
     */
    public static final int MAX_REPLIES = 8;

    /** Never more than {@link #MAX_REPLIES} replies, so encoding can't fail (Dialogue pages longer menus before this). */
    public DialoguePayload {
        if (options.size() > MAX_REPLIES) options = List.copyOf(options.subList(0, MAX_REPLIES));
    }

    public static final Type<DialoguePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "dialogue"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialoguePayload> STREAM_CODEC = StreamCodec.ofMember(DialoguePayload::write, DialoguePayload::read);

    /** Shuts conversation {@code talk}'s box. */
    public static DialoguePayload close(int talk) { return new DialoguePayload(talk, 0, -1, Component.empty(), Component.empty(), List.of(), CLOSE, 0); }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(talk);
        buf.writeVarInt(page);
        buf.writeVarInt(speaker);
        ComponentSerialization.STREAM_CODEC.encode(buf, name);
        ComponentSerialization.STREAM_CODEC.encode(buf, text);
        ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_REPLIES)).encode(buf, options);
        buf.writeVarInt(flags);
        buf.writeVarInt(voice);
    }

    private static DialoguePayload read(RegistryFriendlyByteBuf buf) {
        return new DialoguePayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(buf),
                ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_REPLIES)).decode(buf),
                buf.readVarInt(), buf.readVarInt());
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DialoguePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.gui.screen.DialogueScreen.receive(payload));
    }
}
