package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.HaltGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.PartingGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Sylar's death as a film for this client (endgame/LastCut; the beats are endgame/LastCutGeometry's): his last hit
 * landed at level tick {@code start}; {@code stabber} (-1 for nobody) runs him through, blinking in if {@code blink},
 * with {@code blade}, from {@code left} to before him at {@code ground}, facing him along {@code facing} reversed, and
 * the burst throws them back to {@code down}, where they hit the ground, and sliding from there to {@code land}.
 * {@code holder} (-1 for nobody) is who tries to stop time in the hole's pull (endgame/HaltGeometry).
 * {@code company} is Peter and Claire, if they came; {@code runs} is everyone else here, running to the one it threw.
 * {@code undone} is everyone in how it would have ended, which is seen first (endgame/UndoneGeometry; empty without it):
 * the film then begins {@link #lead} ticks before {@code start}.
 * Sent again as they blink, and when the console moves the clock.
 */
public record LastCutPayload(long start, int sylar, int stabber, int holder, boolean blink, ItemStack blade, Vec3 ground, Vec3 facing,
                             Vec3 down, Vec3 land, Vec3 left, Company company, List<LastCutGeometry.Run> runs,
                             UndoneGeometry.Scene undone) implements CustomPacketPayload {
    /**
     * Which of Peter and Claire came (endgame/Reckoning) and their stand-ins' ids (-1 for none), the side of him they stand
     * on, where the hole catches them, and where his wave throws each of them down (GripGeometry).
     */
    public record Company(Cast cast, int peter, int claire, Vec3 to, Vec3 hold, Vec3 peterLands, Vec3 claireLands) {
        public static final Company NOBODY = new Company(Cast.NONE, -1, -1, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO);

        public Vec3 lands(ReckoningGeometry.Who who) { return who == ReckoningGeometry.Who.PETER ? peterLands : claireLands; }
    }

    /** In place of a film: whatever of one plays ends now (the console stopped showing it). */
    public static LastCutPayload stop() { return new LastCutPayload(-1, -1, -1, -1, false, ItemStack.EMPTY, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Company.NOBODY, List.of(), UndoneGeometry.Scene.NONE); }

    // The film's beats, on its clock (ticks since his last hit): longer with Peter or Claire there, and with anyone else.

    /** How long the others see to the one the burst threw (0 with nobody else here): the cut's own clock stands still meanwhile. */
    public int tend() { return runs.isEmpty() ? 0 : LastCutGeometry.TEND; }
    /** How long before the clock's 0 the film begins: how it would have ended is seen first (0 without it). */
    public int lead() { return undone.plays() ? UndoneGeometry.LEAD : 0; }
    /** How long whoever came back is still here for, after that (PartingGeometry; 0 with nobody who did); and when it begins. */
    public int parting() { return undone.plays() ? PartingGeometry.TICKS : 0; }
    public int parts() { return LastCutGeometry.TEND_AT + tend(); }
    /** How long the cut's own clock stands still for the two of them. */
    public int held() { return tend() + parting(); }
    /** The cut's own clock (LastCutGeometry.cut) at {@code t} on the film's. */
    public float cut(float t) { return LastCutGeometry.cut(t, held()); }
    /** The cut is over: Peter and Claire speak, or he does. */
    public int over() { return LastCutGeometry.CUT_TICKS + held(); }

    /** How long the two of them face him. */
    public int talk() { return ReckoningGeometry.talk(company.cast); }
    /** How long the hole deals with them before it turns on the players. */
    public int pair() { return ReckoningGeometry.pair(company.cast); }
    /** His last words begin. */
    public int words() { return over() + talk(); }
    /** He has said them: the victory's clock (EndGeometry) begins. */
    public int after() { return words() + EndGeometry.WORDS_TICKS; }
    /** His wave goes (GripGeometry has what comes of it). */
    public int wave() { return after() + EndGeometry.WAVE; }
    /** The hole opens; it takes him; it turns on everyone else, Peter and Claire first; it turns on the players. */
    public int open() { return after() + EndGeometry.HOLE_OPEN; }
    public int taken() { return after() + EndGeometry.SWALLOWED; }
    public int inrush() { return open() + HoleGeometry.INRUSH_FROM; }
    public int players() { return inrush() + pair(); }
    /** Whoever can stop time tries to, if anyone here can. */
    public int halt() { return inrush() + HaltGeometry.at(company.cast); }

    public static final Type<LastCutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_cut"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LastCutPayload> STREAM_CODEC = StreamCodec.of(LastCutPayload::write, LastCutPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, LastCutPayload p) {
        buf.writeLong(p.start);
        buf.writeVarInt(p.sylar);
        buf.writeVarInt(p.stabber + 1);
        buf.writeVarInt(p.holder + 1);
        buf.writeBoolean(p.blink);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.blade);
        vec(buf, p.ground);
        vec(buf, p.facing);
        vec(buf, p.down);
        vec(buf, p.land);
        vec(buf, p.left);
        buf.writeVarInt(p.runs.size());
        for (LastCutGeometry.Run run : p.runs) {
            buf.writeVarInt(run.who());
            buf.writeVarInt(run.slot());
            vec(buf, run.from());
            vec(buf, run.to());
            buf.writeVarInt(run.arrive());
        }
        buf.writeBoolean(p.undone.down());
        buf.writeVarInt(p.undone.parts().size());
        for (UndoneGeometry.Part part : p.undone.parts()) {
            buf.writeVarInt(part.who());
            vec(buf, part.spot());
            vec(buf, part.mark());
            vec(buf, part.land());
            vec(buf, part.rest());
        }
        buf.writeVarInt(p.company.cast.ordinal());
        if (p.company.cast == Cast.NONE) return;
        buf.writeVarInt(p.company.peter + 1);
        buf.writeVarInt(p.company.claire + 1);
        vec(buf, p.company.to);
        vec(buf, p.company.hold);
        vec(buf, p.company.peterLands);
        vec(buf, p.company.claireLands);
    }

    private static LastCutPayload read(RegistryFriendlyByteBuf buf) {
        long start = buf.readLong();
        int sylar = buf.readVarInt(), stabber = buf.readVarInt() - 1, holder = buf.readVarInt() - 1;
        boolean blink = buf.readBoolean();
        ItemStack blade = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
        Vec3 ground = vec(buf), facing = vec(buf), down = vec(buf), land = vec(buf), left = vec(buf);
        List<LastCutGeometry.Run> runs = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--)
            runs.add(new LastCutGeometry.Run(buf.readVarInt(), buf.readVarInt(), vec(buf), vec(buf), buf.readVarInt()));
        boolean spent = buf.readBoolean();
        List<UndoneGeometry.Part> parts = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--) parts.add(new UndoneGeometry.Part(buf.readVarInt(), vec(buf), vec(buf), vec(buf), vec(buf)));
        return new LastCutPayload(start, sylar, stabber, holder, blink, blade, ground, facing, down, land, left, company(buf), List.copyOf(runs),
                new UndoneGeometry.Scene(List.copyOf(parts), spent));
    }

    private static Company company(RegistryFriendlyByteBuf buf) {
        Cast cast = Cast.of(buf.readVarInt());
        return cast == Cast.NONE ? Company.NOBODY : new Company(cast, buf.readVarInt() - 1, buf.readVarInt() - 1, vec(buf), vec(buf), vec(buf), vec(buf));
    }

    private static void vec(RegistryFriendlyByteBuf buf, Vec3 v) { buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z); }

    private static Vec3 vec(RegistryFriendlyByteBuf buf) { return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LastCutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.LastCutClient.accept(payload));
    }
}
