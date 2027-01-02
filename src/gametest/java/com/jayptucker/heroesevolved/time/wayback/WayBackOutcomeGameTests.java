package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * What the world remembers of the way back (its outcomes): an advancement for bringing Peter home; a world that
 * took him remembers the Last Day so (its film's strangers and Sylar gone at the held moment, sent only on the prologue's
 * own cues), Claire's note and her log say so, and Sylar speaks of it at the End; the console sets it without a trip.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WayBackOutcomeGameTests {
    private static void check(GameTestHelper h, boolean ok, String why) { if (!ok) h.fail(why); }

    private static String text(ItemStack book) {
        var content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        StringBuilder out = new StringBuilder();
        if (content != null) content.pages().forEach(page -> out.append(page.raw().getString()).append('\n'));
        return out.toString();
    }

    /** A real player (a FakePlayer's advancements award nothing). */
    private static ServerPlayer real(GameTestHelper h, String name) {
        return new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
    }

    @GameTest(template = "rewind_empty", batch = "wayback.outcome.advance")
    public static void bringingPeterHomeHasItsHiddenAdvancement(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer took = real(h, "Taker"), other = real(h, "Other");
        var taken = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, WayBackPeter.TAKEN));
        check(h, taken != null, "No advancement " + WayBackPeter.TAKEN);
        check(h, taken.value().display().orElseThrow().isHidden(), "It is hidden until it is earned: it would spoil the scene");
        WayBackPeter.award(List.of(took));
        check(h, took.getAdvancements().getOrStartProgress(taken).isDone() && !other.getAdvancements().getOrStartProgress(taken).isDone(),
                "Bringing him home earns Don't Let Go, for who was there");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.outcome.taken")
    public static void aWorldThatTookPeterRemembersTheLastDaySo(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer saver = real(h, "Saver");
        try {
            PeterHome.reset(server);
            check(h, !PeterData.taken(server), "Nobody took him yet");
            check(h, EndBattle.Encounter.peterLine(server) == null, "Sylar says nothing of Peter before the way back");

            // The console's Remember taken (as the way back's taking would): the world remembers who took him.
            String said = AdminEvents.start(server, saver, "peter", 2);
            check(h, said.startsWith("The world remembers Peter taken home") && PeterData.taken(server), "The console remembers it: " + said);
            check(h, PeterHome.find(server) == null && PeterHome.status(server).contains("no Peter placed"),
                    "Nobody is placed, and the console says so: " + PeterHome.status(server));
            check(h, "endgame.heroesevolved.inheritance.peter_taken".equals(EndBattle.Encounter.peterLine(server)), "Sylar knows he lives");
            h.succeed();
        } finally {
            PeterHome.reset(server);
        }
    }

    /** The console's Finish: the way back is over without a trip, so Peter and Claire's call come as after a real one. */
    @GameTest(template = "rewind_empty", batch = "wayback.outcome.finish")
    public static void finishingFromTheConsoleBringsPeterAndClairesCall(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            PeterHome.reset(server);
            ClaireStory.reset(server);
            WayBackData.get(server).reset();
            WayBack.finish(server);
            check(h, WayBackData.get(server).won(), "The way back is won");
            check(h, PeterData.taken(server) && PeterHome.status(server).startsWith("Taken home: lands beside"),
                    "Peter is owed, and lands beside someone: " + PeterHome.status(server));
            check(h, ClaireData.get(server).stage() == ClaireData.Stage.CALLING, "Claire's call is on its way");
            h.succeed();
        } finally {
            PeterHome.reset(server);
            ClaireStory.reset(server);
            WayBackData.get(server).reset();
        }
    }
}
