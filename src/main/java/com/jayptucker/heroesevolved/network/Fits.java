package com.jayptucker.heroesevolved.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * What a packet can carry of something that has no size of its own: a status line with names in it, a list that grows. One character or one
 * entry too many fails to encode, and that doesn't lose the packet: it drops the player from the server, every time it is sent. So text and lists
 * nobody can put a limit to are cut on the way out. Not for ids: half an id is worse than none.
 */
public final class Fits {
    private Fits() {}

    /** {@code text}, ending in an ellipsis if it is longer than {@code most} characters. */
    public static String text(String text, int most) { return text.length() <= most ? text : text.substring(0, most - 1) + "…"; }

    /** The first {@code most} of {@code list}. */
    public static <T> List<T> list(List<T> list, int most) { return list.size() <= most ? list : list.subList(0, most); }

    /** Writes {@code text} for a {@code readUtf(most)}. */
    public static void write(FriendlyByteBuf buffer, String text, int most) { buffer.writeUtf(text(text, most), most); }

    /** A list of at most {@code most} of what {@code each} carries. */
    public static <B extends ByteBuf, T> StreamCodec<B, List<T>> list(StreamCodec<? super B, T> each, int most) {
        StreamCodec<B, List<T>> whole = each.<B>cast().apply(ByteBufCodecs.list(most));
        return StreamCodec.of((buffer, list) -> whole.encode(buffer, list(list, most)), whole::decode);
    }

    /** At most {@code most} lines of {@code length} characters each. */
    public static <B extends ByteBuf> StreamCodec<B, List<String>> lines(int length, int most) {
        StreamCodec<ByteBuf, String> line = ByteBufCodecs.stringUtf8(length);
        return list(StreamCodec.of((buffer, text) -> line.encode(buffer, text(text, length)), line::decode), most);
    }
}
