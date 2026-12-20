package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.claire.ClaireTalks;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.companion.PeterTalks;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherData;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * No talk can send more replies than the network carries ({@link DialoguePayload#MAX_REPLIES}). Talking to Claire at
 * home dropped the connection (December 20, 2026): her menu had nine replies, the codec's list holds eight, and only a
 * real server encodes a packet, so no test saw it. Here a long menu is paged (each page within the cap, every reply
 * reachable, back to the first), and every menu of Claire's and Peter's talks at home goes through the real codec.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DialogueCapGameTests {
    private static FakePlayer player(GameTestHelper h, String name) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.moveTo(h.absolutePos(new BlockPos(2, 2, 2)).getBottomCenter(), 0, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void leave(ServerPlayer p) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk != null) Dialogue.end(talk);
        if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    /** The page {@code talk} is showing, within the cap and through the real codec and back. */
    private static void check(GameTestHelper h, Dialogue.Talk talk, String who) {
        DialoguePayload payload = Dialogue.showing(talk);
        if (payload == null) return;
        int replies = Dialogue.replies(talk).size();
        h.assertTrue(replies <= DialoguePayload.MAX_REPLIES, who + ": \"" + talk.line() + "\" offers " + replies + " replies, past the "
                + DialoguePayload.MAX_REPLIES + " a page carries: " + Dialogue.replies(talk));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            DialoguePayload.STREAM_CODEC.encode(buf, payload);
            DialoguePayload back = DialoguePayload.STREAM_CODEC.decode(buf);
            h.assertTrue(back.options().size() == replies && back.text().getString().equals(talk.line()),
                    who + ": \"" + talk.line() + "\" came back from the codec changed");
        } catch (RuntimeException e) {
            throw new AssertionError(who + ": \"" + talk.line() + "\" can't cross the network: " + e.getMessage(), e);
        } finally {
            buf.release();
        }
    }

    /** Every menu {@code open} leads to, each page checked; every question asked and reply offered. */
    private static Set<String> walk(GameTestHelper h, ServerPlayer p, Runnable open, String who) {
        Set<String> said = Dialogue.explore(p, open, talk -> check(h, talk, who));
        h.assertTrue(!said.isEmpty(), who + " asked nothing");
        return said;
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.cap")
    public static void aLongMenuIsPagedAndEveryPageCrossesTheNetwork(GameTestHelper h) {
        FakePlayer p = player(h, "cap-ana");
        try {
            ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 3));
            int[] chose = {-1};
            Dialogue.Option[] options = new Dialogue.Option[20];
            for (int i = 0; i < options.length; i++) {
                int k = i;
                options[i] = Dialogue.option("Reply " + (i + 1), s -> s.say("Heard reply " + (k + 1) + ".").then(() -> chose[0] = k));
            }
            Dialogue.Talk talk = Dialogue.start(p, stand, Component.literal("Cap"), 100, new Dialogue.Script().ask("Pick one.", null, options), null);
            check(h, talk, "a long menu");
            List<String> first = Dialogue.replies(talk);
            h.assertTrue(first.size() == DialoguePayload.MAX_REPLIES && first.getLast().equals(Dialogue.MORE),
                    "The first page is full and ends with More: " + first);
            // Through every page, collecting each reply once.
            Set<String> seen = new LinkedHashSet<>();
            for (int pageNo = 0; pageNo < 10; pageNo++) {
                List<String> replies = Dialogue.replies(talk);
                for (String r : replies) if (!r.equals(Dialogue.MORE) && !r.equals(Dialogue.BACK)) h.assertTrue(seen.add(r), "Offered twice: " + r);
                if (pageNo > 0) h.assertTrue(replies.getLast().equals(Dialogue.BACK), "A later page ends with Back: " + replies);
                int more = replies.indexOf(Dialogue.MORE);
                if (more < 0) break;
                h.assertTrue(Dialogue.choose(p, more), "More can be picked");
                check(h, talk, "a long menu");
                h.assertTrue(talk.line().equals("Pick one."), "More asks the same question: " + talk.line());
            }
            h.assertTrue(seen.size() == options.length, "Every reply is on some page: " + seen);
            // Back to the first page, then on to the fifteenth reply, and it runs as a reply would.
            h.assertTrue(Dialogue.choose(p, Dialogue.replies(talk).indexOf(Dialogue.BACK)), "Back can be picked");
            h.assertTrue(Dialogue.replies(talk).equals(first), "Back leads to the first page");
            while (!Dialogue.replies(talk).contains("Reply 15")) h.assertTrue(Dialogue.choose(p, Dialogue.replies(talk).indexOf(Dialogue.MORE)), "On to 15");
            h.assertTrue(Dialogue.choose(p, Dialogue.replies(talk).indexOf("Reply 15")), "Reply 15 can be picked");
            check(h, talk, "a long menu");
            h.assertTrue(talk.line().equals("Heard reply 15."), "Its answer follows: " + talk.line());
            Dialogue.advance(p);
            h.assertTrue(chose[0] == 14 && talk.over(), "It ran, and the talk is over");
            // A vote can't be paged: past the cap it keeps the first, rather than failing on the network.
            Dialogue.Talk vote = Dialogue.start(p, stand, Component.literal("Cap"), 100,
                    new Dialogue.Script().vote("All of you.", null, 200, options), null);
            check(h, vote, "a long vote");
            h.assertTrue(Dialogue.replies(vote).size() == DialoguePayload.MAX_REPLIES, "A long vote keeps the first it can carry");
            Dialogue.end(vote);
            // And a payload made by hand past the cap is cut to it, so it still encodes.
            List<Component> nine = new ArrayList<>();
            for (int i = 0; i < 9; i++) nine.add(Component.literal("x" + i));
            h.assertTrue(new DialoguePayload(1, 1, -1, Component.empty(), Component.literal("x"), nine, 0, 0).options().size() == DialoguePayload.MAX_REPLIES,
                    "A payload never holds more than the cap");
        } finally {
            leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.cap.claire", timeoutTicks = 200)
    public static void everyMenuOfClairesTalkAtHomeCrossesTheNetwork(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        FakePlayer a = player(h, "cap-cl");
        try {
            ClaireStory.reset(server);
            WayBackData.get(server).win();
            h.assertTrue(ClaireStory.cageNow(server).startsWith("Claire is caged"), "The console cages her");
            h.assertTrue(AdminEvents.start(server, a, "claire", 2).startsWith("Claire is free"), "The console frees her beside us");
            CompanionEntity claire = ClaireHome.find(server);
            h.assertTrue(claire != null && claire.answers(a), "Freed beside her saver, who gets the full talk");
            claire.land(0, false);
            ClaireTalks.open(a, claire);
            Dialogue.Talk talk = Dialogue.of(a);
            h.assertTrue(talk != null && talk.asking(), "She asks what we want");
            h.assertTrue(Dialogue.replies(talk).size() <= DialoguePayload.MAX_REPLIES && !Dialogue.replies(talk).contains(Dialogue.MORE),
                    "Her menu fits on one page: " + Dialogue.replies(talk));
            Set<String> said = walk(h, a, () -> ClaireTalks.open(a, claire), "Claire");
            for (String must : List.of("Where do we go from here?", "Can we go back again?", "How do we get to the End?", "Peter...",
                    "What did Sylar tell you?", "I need you to do something.", "Follow me.", "Goodbye."))
                h.assertTrue(said.contains(must), "Her talk still reaches \"" + must + "\": " + said);
        } finally {
            leave(a);
            ClaireStory.reset(server);
            WitherArena.reset(server, false);
            server.overworld().getDataStorage().set("heroesevolved_wither", new WitherData());
            if (!wasWon) WayBackData.get(server).reset();
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.cap.peter", timeoutTicks = 200)
    public static void everyMenuOfPetersTalkAtHomeCrossesTheNetwork(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer a = player(h, "cap-pe");
        try {
            PeterHome.reset(server);
            // Claire untouched, so his Claire talk asks its own questions (freed or caged, he only tells).
            ClaireStory.reset(server);
            h.assertTrue(PeterHome.summon(a).startsWith("Peter is here"), "The console brings him");
            CompanionEntity peter = PeterHome.find(server);
            h.assertTrue(peter != null && peter.answers(a), "He answers the one he came with");
            peter.land(0, false);
            Set<String> said = walk(h, a, () -> PeterTalks.open(a, peter), "Peter");
            for (String must : List.of("Tell me about Claire.", "How do we get there?", "I need you to do something.", "Wait here.", "Goodbye."))
                h.assertTrue(said.contains(must), "His talk still reaches \"" + must + "\": " + said);
        } finally {
            leave(a);
            PeterHome.reset(server);
        }
        h.succeed();
    }
}
