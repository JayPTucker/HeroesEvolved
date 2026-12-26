package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.FlareWatchPayload;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.team.HeroTeams;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The new world's flare: nobody hears of it until a player finds the readings; then two and a half real weeks, for them and their team (docs/meridian.md). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlareWatchGameTests {
    private FlareWatchGameTests() {}

    private static final class Finder extends FakePlayer {
        final List<String> told = new ArrayList<>();
        Finder(GameTestHelper h, int x, String name) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
            BlockPos at = h.absolutePos(new BlockPos(x, 2, 2));
            setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
            setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            h.getLevel().addNewPlayer(this);
        }
        @Override public void sendSystemMessage(Component c) { told.add(c.getString()); }
    }

    private static ItemStack book(String title, String author) {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 3, List.of(Filterable.passThrough(Component.literal("..."))), true));
        return s;
    }

    /** The new sun is a whole one until Lily's tour, and no Eclipse before it says otherwise. */
    @GameTest(template = "rewind_empty", batch = "flare.sun_whole")
    public static void anEclipseCallsTheSunWoundedOnlyOnceItIs(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            FlareWatch.clear(server);
            FlareWatch.whole(server);
            h.assertTrue(!FlareWatch.struck(server) && EclipseService.bite(server, EclipseSky.NEW, false).equals("The moon takes its first bite out of the sun..."),
                    "A whole sun is only the sun: " + EclipseService.bite(server, EclipseSky.NEW, false));
            FlareWatch.strike(server);
            h.assertTrue(EclipseService.bite(server, EclipseSky.NEW, true).startsWith("The moon takes its first bite out of the wounded sun. It looks small"), "Once it is struck they see that it is");
            h.assertTrue(!EclipseService.bite(server, EclipseSky.OLD, false).contains("wounded"), "The old world's never was");
        } finally { FlareWatch.whole(server); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "flare.watch", timeoutTicks = 100)
    public static void onlyFindingTheReadingsStartsTheTwoWeeks(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Finder a = new Finder(h, 1, "fw-finder"), b = new Finder(h, 3, "fw-mate"), c = new Finder(h, 5, "fw-stranger");
        long[] now = {1_000_000_000_000L};
        FlareWatch.clock = () -> now[0];
        try {
            FlareWatch.clear(server);
            h.assertTrue(!FlareWatch.revealed(server) && FlareWatch.remaining(server) == -1 && !FlareWatch.knows(server, a.getUUID()), "To begin with nobody knows, and nothing counts");
            HeroTeams.invite(a, b);
            HeroTeams.accept(b, a.getUUID());

            StoryDiscoveries.found(a, book("Relay Log: The Noon Trace", "Operator 14"));
            StoryDiscoveries.found(a, book(FlareWatch.READINGS, "fw-finder"));
            h.assertTrue(!FlareWatch.revealed(server), "A relay station's papers don't start it, nor a book somebody wrote and gave that name");

            StoryDiscoveries.found(a, book(FlareWatch.READINGS, "Bureau of Meridian Survey"));
            h.assertTrue(FlareWatch.revealed(server) && FlareWatch.remaining(server) == Duration.ofHours(17 * 24 + 12).toMillis(), "The readings do: two and a half weeks from now");
            h.assertTrue(FlareWatch.knows(server, a.getUUID()) && FlareWatch.knows(server, b.getUUID()) && !FlareWatch.knows(server, c.getUUID()), "The finder and their team see it; a stranger doesn't");
            h.assertTrue(b.told.stream().anyMatch(s -> s.contains("fw-finder")) && c.told.isEmpty(), "Their teammate is told who found it: " + b.told + c.told);
            h.assertTrue(StoryLead.next(b).contains("Noonday Readings") && !StoryLead.next(c).contains("Noonday Readings"), "The Journal has it too: " + StoryLead.next(b));

            // Real time, not the world's: thirteen days and a half on, whatever the server did meanwhile.
            now[0] += Duration.ofHours(13 * 24 + 12).toMillis();
            StoryDiscoveries.found(c, book(FlareWatch.READINGS, "Bureau of Meridian Survey"));
            h.assertTrue(FlareWatch.knows(server, c.getUUID()) && FlareWatch.remaining(server) == Duration.ofDays(4).toMillis(), "Whoever finds them next sees the same clock, not a new one");
            int said = a.told.size();
            StoryDiscoveries.found(a, book(FlareWatch.READINGS, "Bureau of Meridian Survey"));
            h.assertTrue(a.told.size() == said, "Carrying the book about says nothing more");

            CompoundTag saved = FlareWatch.get(server).save(new CompoundTag(), server.registryAccess());
            h.assertTrue(saved.equals(FlareWatch.load(saved, server.registryAccess()).save(new CompoundTag(), server.registryAccess())) && saved.getList("knows", 11).size() == 3, "It is saved: " + saved);

            // A teammate who joins later sees it for as long as someone on the team knows.
            Finder d = new Finder(h, 7, "fw-late");
            h.assertTrue(!FlareWatch.knows(server, d.getUUID()), "Not yet");
            HeroTeams.invite(a, d);
            HeroTeams.accept(d, a.getUUID());
            h.assertTrue(FlareWatch.knows(server, d.getUUID()), "On the team, they do");
            leave(d);

            // Read late, they say what is left of it.
            for (long left : new long[]{FlareWatch.LENGTH, Duration.ofDays(3).toMillis(), Duration.ofHours(5).toMillis()}) {
                String words = FlareWatch.when(left).getString();
                h.assertTrue(words.equals(left == FlareWatch.LENGTH ? "two and a half weeks" : left > FlareGeometry.LAST_DAY ? "3 days" : "5 hours"), "As a person says it: " + words);
            }

            now[0] += Duration.ofDays(5).toMillis();
            h.assertTrue(FlareWatch.remaining(server) == 0 && FlareWatch.revealed(server) && FlareWatch.lead(a).contains("has hit"), "And then the day has come");
            h.assertTrue(FlareWatch.words(Duration.ofDays(13).plusHours(23).plusMinutes(5).toMillis()).equals("13d 23h 05m") && FlareWatch.words(Duration.ofHours(2).toMillis()).equals("2h 00m")
                    && FlareWatch.words(61_000).equals("1m 01s"), "Said in days, then hours, then seconds");
            h.succeed();
        } finally {
            FlareWatch.clock = System::currentTimeMillis;
            FlareWatch.clear(server);
            leave(a); leave(b); leave(c);
        }
    }

    /** In the story it goes no further than a day before the end, and from there only when the story does; with no story to hold it, it runs on from there, however long the world was shut; and the console can always let it. */
    @GameTest(template = "rewind_empty", batch = "flare.hold", timeoutTicks = 200)
    public static void itStandsStillUntilTheStoryMoves(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        long[] now = {1_000_000_000_000L};
        long day = FlareGeometry.LAST_DAY;
        Finder a = new Finder(h, 1, "fw-hold");
        Beat was = Reborn.beat(server);
        com.jayptucker.heroesevolved.town.FirstTownTestSupport town = new com.jayptucker.heroesevolved.town.FirstTownTestSupport(h);
        FlareWatch.clock = () -> now[0];
        try {
            FlareWatch.clear(server);
            FlareWatch watch = FlareWatch.get(server);
            FlareWatch.hitsIn(server, FlareWatch.LENGTH);
            h.assertTrue(FlareWatch.holds(server) && !FlareWatch.stands(server) && FlareWatch.status(server).contains("will stop"), "The story is on: " + FlareWatch.status(server));
            now[0] += Duration.ofDays(10).toMillis();
            watch.step(server);
            h.assertTrue(FlareWatch.remaining(server) == FlareWatch.LENGTH - Duration.ofDays(10).toMillis(), "It runs as it always did");
            // The server is off for a month, and nobody has looked at it since.
            now[0] += Duration.ofDays(30).toMillis();
            h.assertTrue(FlareWatch.stands(server) && FlareWatch.remaining(server) > day && FlareWatch.words(FlareWatch.remaining(server)).equals("1d 00h 00m"), "It stands with a day left: " + FlareWatch.words(FlareWatch.remaining(server)));
            h.assertTrue(FlareNews.stage(server) == FlareNews.Stage.DAYS && FlareGeometry.heat(FlareWatch.sky(server).progress()) == 0, "and none of that day's heat has come");
            FlareWatch.found(a);
            h.assertTrue(FlareWatch.lead(a).contains("has stopped") && FlareWatch.status(server).contains("stands still"), "and it says so: " + FlareWatch.lead(a));
            for (int i = 0; i < 3; i++) { watch.step(server); now[0] += 1000; }
            h.assertTrue(FlareWatch.stands(server), "Looked at, it still does");

            // It is nearer with each thing they come through, and stands there again.
            long hour = Duration.ofHours(1).toMillis();
            float before = FlareGeometry.CLOSE;
            for (var step : List.of(Map.entry(Beat.TAKEN, 18), Map.entry(Beat.COUNTED, 12), Map.entry(Beat.FOLLOWS, 6))) {
                RebornTestSupport.beat(server, step.getKey());
                watch.step(server);
                h.assertTrue(FlareWatch.stands(server) && FlareWatch.remaining(server) == step.getValue() * hour, step.getKey() + ": " + FlareWatch.words(FlareWatch.remaining(server)));
                float progress = FlareWatch.sky(server).progress();
                h.assertTrue(progress > before && FlareGeometry.heat(progress) > FlareGeometry.heat(before) && FlareGeometry.front(progress) > FlareGeometry.front(before), "It fills more of the sky, and is hotter: " + progress);
                h.assertTrue(FlareNews.stage(server) == FlareNews.Stage.LAST_DAY && !FlareNews.street(server)[0].contains("today"), "Nobody says it is today while it hangs there");
                before = progress;
                now[0] += Duration.ofDays(9).toMillis();
                h.assertTrue(FlareWatch.remaining(server) == step.getValue() * hour, "A week away costs nobody anything");
            }

            // Put back and on again by the console, it hangs where the story has it.
            for (var put : List.of(Map.entry(Beat.PLAN, 24), Map.entry(Beat.NIGHT, 24), Map.entry(Beat.KITE, 12), Map.entry(Beat.FOLLOWS, 6))) {
                RebornTestSupport.beat(server, put.getKey());
                FlareWatch.follow(server);
                h.assertTrue(FlareWatch.stands(server) && FlareWatch.remaining(server) / hour == put.getValue(), put + ": " + FlareWatch.words(FlareWatch.remaining(server)));
            }

            // Saved while it stood, and opened again after a month.
            CompoundTag saved = watch.save(new CompoundTag(), server.registryAccess());
            h.assertTrue(saved.getBoolean("held") && saved.getLong("at") == 6 * hour && FlareWatch.load(saved, server.registryAccess()).save(new CompoundTag(), server.registryAccess()).equals(saved), "It is remembered: " + saved);
            now[0] += Duration.ofDays(30).toMillis();
            RebornTestSupport.off(server, true);
            h.assertTrue(!FlareWatch.stands(server) && FlareWatch.remaining(server) == 6 * hour, "With no story to hold it, it still has that: " + FlareWatch.words(FlareWatch.remaining(server)));
            watch.step(server);
            now[0] += hour;
            watch.step(server);
            h.assertTrue(FlareWatch.remaining(server) == 5 * hour, "and runs on from there: " + FlareWatch.words(FlareWatch.remaining(server)));
            now[0] += day;
            h.assertTrue(FlareWatch.hit(server), "to the end");

            RebornTestSupport.off(server, false);
            FlareWatch.hitsIn(server, day);
            now[0] += day / 2;
            watch.step(server);
            h.assertTrue(!FlareWatch.holds(server) && FlareWatch.remaining(server) == day / 2, "What the console sets inside its last day, nothing holds");
            town.close();
            FlareWatch.hitsIn(server, FlareWatch.LENGTH);
            now[0] += Duration.ofDays(20).toMillis();
            h.assertTrue(!FlareWatch.holds(server) && FlareWatch.hit(server), "Nor is it held in a world with no story");
            h.succeed();
        } finally {
            RebornTestSupport.off(server, false);
            RebornTestSupport.beat(server, was);
            FlareWatch.clock = System::currentTimeMillis;
            FlareWatch.clear(server);
            town.close();
            leave(a);
        }
    }

    /** Turned aside, the readings are old papers: whoever picks them up afterwards isn't told a flare is coming. */
    @GameTest(template = "rewind_empty", batch = "flare.watch", timeoutTicks = 100)
    public static void onceItIsTurnedTheReadingsAnnounceNothing(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Finder a = new Finder(h, 1, "fw-first"), late = new Finder(h, 5, "fw-after");
        try {
            FlareWatch.clear(server);
            StoryDiscoveries.found(a, book(FlareWatch.READINGS, "Bureau of Meridian Survey"));
            h.assertTrue(FlareWatch.knows(server, a.getUUID()), "Found while it is coming");
            FlareWatch.turn(server);
            String said = "The Bureau has known since the day the sun was struck";
            h.assertTrue(a.told.stream().anyMatch(s -> s.contains(said)), "Told as they found it: " + a.told);
            StoryDiscoveries.found(late, book(FlareWatch.READINGS, "Bureau of Meridian Survey"));
            h.assertTrue(late.told.stream().noneMatch(s -> s.contains(said)) && !FlareWatch.knows(server, late.getUUID()), "Found after it: no title, no countdown: " + late.told);
            h.succeed();
        } finally {
            FlareWatch.clear(server);
            leave(a); leave(late);
        }
    }

    /** The sun is whole until it is struck, and then has its signs and no countdown; the readings can't be about a whole one. And what is drawn of the blow never jumps. */
    @GameTest(template = "rewind_empty", batch = "flare.struck", timeoutTicks = 60)
    public static void theSunIsWholeUntilItIsStruck(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            FlareWatch.clear(server);
            SunStrike.undo(server);
            h.assertTrue(!FlareWatch.struck(server) && FlareWatch.sky(server).equals(FlareSky.NONE) && FlareNews.stage(server) == FlareNews.Stage.QUIET && FlareWatch.status(server).startsWith("The sun is whole"), "Whole: " + FlareWatch.status(server));
            h.assertTrue(!SunStruck.INSTANCE.test(loot(h)), "nor does any chest know of it");
            FlareWatch.strike(server);
            h.assertTrue(FlareWatch.struck(server) && !FlareWatch.revealed(server) && FlareWatch.remaining(server) == -1 && FlareWatch.sky(server).kind() == FlareSky.Kind.SIGNS && FlareWatch.sky(server).heat() == 0 && FlareNews.stage(server) == FlareNews.Stage.SIGNS, "Struck, and nobody knows what that means yet: " + FlareWatch.status(server));
            h.assertTrue(SunStruck.INSTANCE.test(loot(h)) && FlareWatch.load(FlareWatch.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess()).save(new CompoundTag(), server.registryAccess()).getBoolean("struck"), "and it is kept with the world");
            FlareWatch.turn(server);
            h.assertTrue(SunStrike.now(server).length() > 10 && FlareWatch.sky(server).equals(FlareSky.NONE), "Turned, it is a quiet sun again");
            FlareWatch.clear(server);
            h.assertTrue(SunStrike.undo(server).startsWith("The sun is whole") && !FlareWatch.struck(server), "The console makes it whole");
            float front = StrikeGeometry.front(0), day = StrikeGeometry.day(0), turned = 0;
            for (float t = 0; t <= StrikeGeometry.LENGTH + 40; t += .5F) {
                h.assertTrue(StrikeGeometry.front(t) >= front && StrikeGeometry.tail(t) <= StrikeGeometry.front(t) + 1e-4, "It only goes on, and its end after its front: " + t);
                h.assertTrue(Math.abs(StrikeGeometry.day(t) - day) < .05 && StrikeGeometry.turned(t) >= turned && StrikeGeometry.turned(t) - turned < .05, "The light goes, and comes back, and the sun turns: no jump at " + t);
                h.assertTrue(t >= StrikeGeometry.HIT || StrikeGeometry.open(t) == 0 && StrikeGeometry.wave(t) == 0 && StrikeGeometry.flash(t) == 0, "Nothing is the matter with it before the blow: " + t);
                front = StrikeGeometry.front(t); day = StrikeGeometry.day(t); turned = StrikeGeometry.turned(t);
            }
            h.assertTrue(StrikeGeometry.front(StrikeGeometry.HIT) >= StrikeGeometry.FAR - .01 && StrikeGeometry.open(StrikeGeometry.LENGTH) == 1 && StrikeGeometry.turned(StrikeGeometry.LENGTH) == 1 && StrikeGeometry.day(StrikeGeometry.LENGTH + 40) > .99, "It goes into the sun, and leaves it as it is from then on");
            h.succeed();
        } finally { FlareWatch.clear(server); SunStrike.undo(server); }
    }
    private static net.minecraft.world.level.storage.loot.LootContext loot(GameTestHelper h) {
        return new net.minecraft.world.level.storage.loot.LootContext.Builder(new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel()).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY)).create(java.util.Optional.empty());
    }

    /** A single-player game hands the packet over as it is; across a network it is written and read. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20)
    public static void theCountdownCrossesTheNetwork(GameTestHelper h) {
        for (FlareWatchPayload sent : List.of(FlareWatchPayload.NONE, new FlareWatchPayload(FlareWatch.LENGTH, FlareWatch.LENGTH, true, false), new FlareWatchPayload(0, FlareWatch.LENGTH, false, false), new FlareWatchPayload(FlareWatch.HOLD, FlareWatch.LENGTH, false, true))) {
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            FlareWatchPayload.STREAM_CODEC.encode(wire, sent);
            h.assertTrue(FlareWatchPayload.STREAM_CODEC.decode(wire).equals(sent) && wire.readableBytes() == 0, "Read as it was written: " + sent);
        }
        h.succeed();
    }

    private static void leave(ServerPlayer p) {
        if (HeroTeams.teamOf(p.getServer(), p.getUUID()) != null) HeroTeams.kick(p.getServer(), p.getUUID());
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }
}
