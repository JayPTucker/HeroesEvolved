package com.jayptucker.heroesevolved.radio;

import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.regex.Pattern;

/** The new world's radio says nothing of the flare until the readings are found, and then its towns do. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlareRadioGameTests {
    private FlareRadioGameTests() {}

    private static final Pattern NEWS = Pattern.compile("about the sun|They knew|dig a cellar|reading the sky|hiss at noon");

    @GameTest(template = "rewind_empty", batch = "flare.radio", timeoutTicks = 1200)
    public static void theRadioTalksOfTheFlareOnlyOnceItIsOut(GameTestHelper h) {
        ServerLevel there = NewWorld.world(h.getLevel().getServer());
        ChunkPos c = new ChunkPos(1200, 1200);
        there.getChunkSource().addRegionTicket(TicketType.FORCED, c, 3, c);
        // Made here and now: test ticks run faster than land is made beside them.
        ChunkPos.rangeClosed(c, 3).forEach(at -> there.getChunk(at.x, at.z));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(there.isPositionEntityTicking(c.getMiddleBlockPosition(64)), "Loading")).thenExecute(() -> {
            BlockPos bell = there.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, c.getMiddleBlockPosition(64));
            Villager home = EntityType.VILLAGER.create(there);
            home.moveTo(Vec3.atBottomCenterOf(bell));
            home.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
            there.addFreshEntity(home);
            try {
                FlareWatch.clear(there.getServer());
                h.assertTrue(news(there, bell) == 0, "Nobody has heard of it");
                FlareWatch.hitsIn(there.getServer(), FlareWatch.LENGTH);
                h.assertTrue(news(there, bell) == 30, "It is always among what a town may say: " + news(there, bell) + " of 30");
            } finally {
                FlareWatch.clear(there.getServer());
                home.discard();
                VillageMemory.forget(there, bell);
                there.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 3, c);
            }
        }).thenSucceed();
    }

    private static int news(ServerLevel level, BlockPos bell) {
        int n = 0;
        for (int i = 0; i < 30; i++) {
            List<BandChatter.Option> all = BandChatter.options(level, List.of(bell));
            if (all.stream().anyMatch(o -> NEWS.matcher(o.line()).find())) n++;
        }
        return n;
    }
}
