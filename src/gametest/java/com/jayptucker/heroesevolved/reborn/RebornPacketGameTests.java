package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.network.NoonLightPayload;
import com.jayptucker.heroesevolved.network.ShipDarkPayload;
import com.jayptucker.heroesevolved.network.StoryJournalPayload;
import com.jayptucker.heroesevolved.network.SunStrikePayload;
import com.jayptucker.heroesevolved.story.LastSignalService;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Chapter One's packets written and read back. Single-player and the other game tests hand packets over as they are, so one that
 * can't be written only shows on a server, where it drops the player.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RebornPacketGameTests {
    private RebornPacketGameTests() {}

    @GameTest(template = "rewind_empty", batch = "reborn.packets", timeoutTicks = 40)
    public static void everyPacketComesOutAsItWentIn(GameTestHelper h) {
        BlockPos at = new BlockPos(-29_999_000, -60, 14_200_858);
        List<Integer> two = List.of(7, -1 & 0x7FFFFFFF);
        there(h, GirdersPayload.STREAM_CODEC.cast(), GirdersPayload.STOP);
        there(h, SunStrikePayload.STREAM_CODEC.cast(), SunStrikePayload.OFF);
        there(h, SunStrikePayload.STREAM_CODEC.cast(), new SunStrikePayload(true, Long.MAX_VALUE));
        for (int film = GirdersPayload.GIRDERS; film <= GirdersPayload.SUPPER; film++) {
            there(h, GirdersPayload.STREAM_CODEC.cast(), new GirdersPayload(film, Long.MAX_VALUE, at, 3, -1, 40, two, true, false, List.of(at, at.above(), at.below())));
            there(h, GirdersPayload.STREAM_CODEC.cast(), new GirdersPayload(film, 5, at, 0, 12, -1, List.of(), false, true, List.of()));
        }
        // More of them than one holds: the first of them.
        List<Integer> crowd = IntStream.range(0, 200).boxed().toList();
        GirdersPayload many = there(h, GirdersPayload.STREAM_CODEC.cast(), new GirdersPayload(GirdersPayload.LEAVING, 5, at, 0, 1, 2, crowd, false, true, List.of(at)));
        h.assertTrue(many.people().equals(crowd.subList(0, GirdersPayload.MOST)), "The first of a crowd: " + many.people().size());
        there(h, ShipDarkPayload.STREAM_CODEC.cast(), ShipDarkPayload.NONE);
        for (long parted : new long[] {ShipDarkPayload.SHUT, ShipDarkPayload.OPEN, 1_234_567_890_123L}) there(h, ShipDarkPayload.STREAM_CODEC.cast(), new ShipDarkPayload(true, at, parted));
        there(h, NoonLightPayload.STREAM_CODEC.cast(), NoonLightPayload.NONE);
        for (byte stage = NoonLightPayload.SHINES; stage <= NoonLightPayload.COOLS; stage++) there(h, NoonLightPayload.STREAM_CODEC.cast(), new NoonLightPayload(stage, at, (byte) 3));
        for (boolean open : new boolean[] {true, false}) there(h, com.jayptucker.heroesevolved.network.TurningPayload.STREAM_CODEC, new com.jayptucker.heroesevolved.network.TurningPayload(List.of(at, at.above()), open ? BlockPos.ZERO : at.east(900), 3, at, 3, 40_000, .25F, 1, open));
        there(h, com.jayptucker.heroesevolved.network.KitePayload.STREAM_CODEC, com.jayptucker.heroesevolved.network.KitePayload.STOP);
        for (int film = com.jayptucker.heroesevolved.network.KitePayload.COMES; film <= com.jayptucker.heroesevolved.network.KitePayload.GOES; film++)
            there(h, com.jayptucker.heroesevolved.network.KitePayload.STREAM_CODEC, new com.jayptucker.heroesevolved.network.KitePayload(film, Long.MAX_VALUE, at, 2, at.south(1_200), two));
        there(h, RebornLeadPayload.STREAM_CODEC, RebornLeadPayload.NOTHING);
        for (Beat beat : Beat.values()) there(h, RebornLeadPayload.STREAM_CODEC, new RebornLeadPayload(beat.track, Optional.of(at), beat.chapter()));
        there(h, StoryJournalPayload.STREAM_CODEC, journal("Go on.", "", List.of("+Mia", "-Tom")));
        StoryJournalPayload full = there(h, StoryJournalPayload.STREAM_CODEC, journal("é".repeat(900), "—".repeat(3_000), IntStream.range(0, 100).mapToObj(i -> "+Player" + i).toList()));
        h.assertTrue(full.lead().length() == StoryJournalPayload.LEAD && full.sofar().length() == StoryJournalPayload.SOFAR && full.roll().size() == StoryJournalPayload.ROLL, "Too much is cut, never refused");
        h.succeed();
    }

    /** What to do next, and what holds it up, both fit on the Journal's page at every beat. */
    @GameTest(template = "rewind_empty", batch = "reborn.packets", timeoutTicks = 40)
    public static void whatComesNextFitsItsPage(GameTestHelper h) {
        for (Beat beat : Beat.values()) {
            int whole = beat.lead.length() + Reborn.HELD_UP.length();
            h.assertTrue(whole <= StoryJournalPayload.LEAD, beat + "'s lead takes " + whole);
            h.assertTrue(beat.track.length() <= 120, beat + "'s tracker line takes " + beat.track.length());
        }
        h.succeed();
    }

    private static StoryJournalPayload journal(String lead, String sofar, List<String> roll) {
        return new StoryJournalPayload(lead, List.of("one"), 42, List.of(), 16, true, 3, 4, 1, List.of("a"), List.of(), LastSignalService.Phase.values()[0], new BlockPos(1, 2, 3), 2, true, sofar, roll);
    }
    private static <T> T there(GameTestHelper h, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, T packet) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            codec.encode(buf, packet);
            T out = codec.decode(buf);
            h.assertTrue(out.equals(packet), "Went in as " + packet + " and came out as " + out);
            h.assertTrue(buf.readableBytes() == 0, "All of it is read: " + buf.readableBytes() + " left of " + packet);
            return out;
        } finally { buf.release(); }
    }
}
