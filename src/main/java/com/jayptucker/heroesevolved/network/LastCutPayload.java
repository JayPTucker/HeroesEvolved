package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sylar's death as a film for this client (endgame/LastCut; the beats are endgame/LastCutGeometry's): his last hit
 * landed at level tick {@code start}; {@code stabber} (-1 for nobody) runs him through, blinking in if {@code blink},
 * with {@code blade}, from {@code left} to before him at {@code ground}, facing him along {@code facing} reversed, and
 * the burst throws them {@code thrown} blocks back. {@code company} is Peter and Claire, if they came. Sent again as they
 * blink, and when the console moves the clock.
 */
public record LastCutPayload(long start, int sylar, int stabber, boolean blink, ItemStack blade, Vec3 ground, Vec3 facing,
                             double thrown, Vec3 left, Company company) implements CustomPacketPayload {
    /**
     * Which of Peter and Claire came (endgame/Reckoning) and their stand-ins' ids (-1 for none), the side of him they stand
     * on, and where the hole catches them.
     */
    public record Company(Cast cast, int peter, int claire, Vec3 to, Vec3 hold) {
        public static final Company NOBODY = new Company(Cast.NONE, -1, -1, Vec3.ZERO, Vec3.ZERO);
    }

    /** In place of a film: whatever of one plays ends now (the console stopped showing it). */
    public static LastCutPayload stop() { return new LastCutPayload(-1, -1, -1, false, ItemStack.EMPTY, Vec3.ZERO, Vec3.ZERO, 0, Vec3.ZERO, Company.NOBODY); }

    // The film's beats, on its clock (ticks since his last hit): longer with Peter or Claire there.

    /** How long the two of them face him. */
    public int talk() { return ReckoningGeometry.talk(company.cast); }
    /** How long the hole deals with them before it turns on the players. */
    public int pair() { return ReckoningGeometry.pair(company.cast); }
    /** His last words begin. */
    public int words() { return LastCutGeometry.CUT_TICKS + talk(); }
    /** He gets up. */
    public int after() { return words() + EndGeometry.WORDS_TICKS; }
    /** The hole opens; it takes him; it turns on everyone else, Peter and Claire first; it turns on the players. */
    public int open() { return after() + EndGeometry.HOLE_OPEN; }
    public int taken() { return after() + EndGeometry.SWALLOWED; }
    public int inrush() { return open() + HoleGeometry.INRUSH_FROM; }
    public int players() { return inrush() + pair(); }

    public static final Type<LastCutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_cut"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LastCutPayload> STREAM_CODEC = StreamCodec.of(LastCutPayload::write, LastCutPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, LastCutPayload p) {
        buf.writeLong(p.start);
        buf.writeVarInt(p.sylar);
        buf.writeVarInt(p.stabber + 1);
        buf.writeBoolean(p.blink);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.blade);
        vec(buf, p.ground);
        vec(buf, p.facing);
        buf.writeDouble(p.thrown);
        vec(buf, p.left);
        buf.writeVarInt(p.company.cast.ordinal());
        if (p.company.cast == Cast.NONE) return;
        buf.writeVarInt(p.company.peter + 1);
        buf.writeVarInt(p.company.claire + 1);
        vec(buf, p.company.to);
        vec(buf, p.company.hold);
    }

    private static LastCutPayload read(RegistryFriendlyByteBuf buf) {
        return new LastCutPayload(buf.readLong(), buf.readVarInt(), buf.readVarInt() - 1, buf.readBoolean(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), vec(buf), vec(buf), buf.readDouble(), vec(buf), company(buf));
    }

    private static Company company(RegistryFriendlyByteBuf buf) {
        Cast cast = Cast.of(buf.readVarInt());
        return cast == Cast.NONE ? Company.NOBODY : new Company(cast, buf.readVarInt() - 1, buf.readVarInt() - 1, vec(buf), vec(buf));
    }

    private static void vec(RegistryFriendlyByteBuf buf, Vec3 v) { buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z); }

    private static Vec3 vec(RegistryFriendlyByteBuf buf) { return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LastCutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.LastCutClient.accept(payload));
    }
}
