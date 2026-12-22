package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.guidance.EvolutionBookItem;
import com.jayptucker.heroesevolved.network.TimeIntroPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import com.jayptucker.heroesevolved.story.bunker.ClaireJournals;
import com.jayptucker.heroesevolved.story.claire.ClaireEchoes;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sylar's theft of Claire (time/wayback/WayBackTheft, the user's December 19, 2026 story change): after his escape he
 * folds in at the breach, crosses to the hall, lays a hand on her and folds away with her; the timeline changes
 * (ClaireStory.stolen); Peter's scene waits for it and he notices she is gone; a world where he already took her skips
 * it; her books fade and crumble (ClaireEchoes); and the Last Day's film in a stolen world shows it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WayBackTheftGameTests {
    private static void check(GameTestHelper h, boolean ok, String message) {
        if (!ok) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("WayBackTheftGameTests: " + message);
        h.assertTrue(ok, message);
    }

    /** The console's switches for the two films of Odessa: off, what they tell has happened, and Peter's scene is next. */
    @GameTest(template = "rewind_empty", batch = "wayback.films_off", timeoutTicks = 3000)
    public static void withBothFilmsOffPetersSceneComesStraightAfterTheFight(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        var films = List.of(com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.BUTTERFLY),
                com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.THEFT));
        FrozenCityGameTests.toTheStab(h, owner, friend, "wo", 3000)
                .thenExecute(() -> {
                    ClaireStory.reset(server);
                    films.forEach(f -> f.set(false));
                    check(h, FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                })
                .thenWaitUntil(() -> {
                    if (WayBackButterfly.running() || WayBackTheft.running()) films.forEach(f -> f.set(true));
                    check(h, films.getFirst().get() || WayBackPeter.running(), "Waiting for Peter's scene");
                })
                .thenExecute(() -> {
                    boolean off = !films.getFirst().get();
                    films.forEach(f -> f.set(true));
                    var way = WayBackData.get(server);
                    boolean taught = way.read() && owner[0].getUUID().equals(way.readFrom()), taken = ClaireStory.stolen(server);
                    WayBack.cancel(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                    check(h, off, "Neither film played");
                    check(h, taught, "He learned to travel all the same");
                    check(h, taken, "And took Claire");
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.theft", timeoutTicks = 3000)
    public static void sylarTakesClaireFromTheHallAndPeterNoticesSheIsGone(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        StoryActorEntity[] seen = new StoryActorEntity[1];
        FrozenCityGameTests.toTheStab(h, owner, friend, "wt", 3000)
                .thenExecute(() -> {
                    ClaireStory.reset(server);
                    check(h, !ClaireStory.stolen(server), "Nobody has taken her yet");
                    check(h, FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                })
                .thenWaitUntil(() -> check(h, WayBackButterfly.running() && WayBackButterfly.sylar() != null, "Waiting for the butterfly effect"))
                .thenExecute(() -> {
                    check(h, !WayBackTheft.running() && !WayBackPeter.running(), "Nothing else plays over it");
                    StoryActorEntity s = WayBackButterfly.sylar();
                    check(h, s.position().distanceTo(ButterflyGeometry.sylar()) < 1.5, "He kneels in front of Primatech Paper: " + s.position());
                    check(h, ButterflyGeometry.presence(WayBackButterfly.ticks()) == 0, "Nobody shows yet");
                    check(h, owner[0].position().distanceTo(ButterflyGeometry.strikes()) < 1.5, "The Space-Time user stands over him: " + owner[0].position());
                    check(h, friend[0].position().distanceTo(s.position()) > 5, "and their friend further off: " + friend[0].position());
                    check(h, !WayBackHold.kneeling(), "The holder is on their feet for it");
                    var city = (net.minecraft.server.level.ServerLevel) s.level();
                    for (int shot = 0; shot < ButterflyGeometry.SHOTS.length; shot++) {
                        float from = ButterflyGeometry.SHOTS[shot], to = shot + 1 < ButterflyGeometry.SHOTS.length ? ButterflyGeometry.SHOTS[shot + 1] : ButterflyGeometry.END;
                        for (float t : new float[] {from, (from + to) / 2, to - 1}) {
                            Vec3[] cam = ButterflyGeometry.camera(t);
                            var at = net.minecraft.core.BlockPos.containing(cam[0]);
                            check(h, city.getBlockState(at).getShape(city, at).isEmpty(), "Shot " + shot + " stands in the open at " + t + ": " + cam[0]);
                            check(h, clear(city, cam[0], cam[1]), "Shot " + shot + " sees what it looks at, at " + t);
                        }
                    }
                })
                .thenWaitUntil(() -> check(h, WayBackButterfly.ticks() >= ButterflyGeometry.APPEAR + 3, "Waiting for the later self"))
                .thenExecute(() -> {
                    StoryActorEntity v = WayBackButterfly.visitor();
                    check(h, ButterflyGeometry.presence(WayBackButterfly.ticks()) > 0.9F, "They are here");
                    Vec3 him = WayBackButterfly.sylar().position(), me = owner[0].position();
                    check(h, v.position().distanceTo(him) < me.distanceTo(him) && v.position().distanceTo(me) < me.distanceTo(him), "Between him and the player: " + v.position());
                    check(h, v.getLookAngle().multiply(1, 0, 1).normalize().dot(me.subtract(v.position()).multiply(1, 0, 1).normalize()) > 0.95, "facing the player, not him");
                    var blow = com.jayptucker.heroesevolved.network.ArmPosePayload.gesture(owner[0]);
                    check(h, blow != null && blow.pose() == com.jayptucker.heroesevolved.ability.ArmPose.TIME_EXECUTE
                            && blow.age() >= com.jayptucker.heroesevolved.time.TimeMotion.BLOW_FALLS, "whose last blow was already falling: " + blow);
                })
                .thenWaitUntil(() -> check(h, WayBackTheft.running(), "Waiting for him to fold away"))
                .thenExecute(() -> {
                    check(h, !WayBackPeter.running(), "Peter's scene waits for the theft");
                    check(h, !FrozenCityFight.running() && FrozenCityFight.sylar() == null, "The fight is over");
                    check(h, !WayBackButterfly.running() && WayBackButterfly.sylar() == null && WayBackButterfly.visitor() == null, "And nobody of the scene is left");
                    check(h, WayBack.status(server).contains("taking Claire"), "The console says so: " + WayBack.status(server));
                })
                .thenWaitUntil(() -> check(h, WayBackTheft.sylar() != null, "Waiting for him to fold in at the breach"))
                .thenExecute(() -> {
                    StoryActorEntity s = WayBackTheft.sylar();
                    check(h, s.role() == StoryActorEntity.Role.SYLAR && s.getTags().contains(WayBackPast.TAG), "Sylar, one of the moment's people");
                    check(h, s.position().distanceTo(TheftGeometry.streetFrom()) < 1.5, "At the street's mouth: " + s.position());
                })
                .thenExecute(() -> {
                    // Every shot stands in the open and sees what it looks at, and him while he is there: a street shot
                    // once stood in a birch's leaves.
                    var city = (net.minecraft.server.level.ServerLevel) WayBackTheft.sylar().level();
                    for (int shot = 0; shot < TheftGeometry.SHOTS.length; shot++) {
                        float from = TheftGeometry.SHOTS[shot], to = shot + 1 < TheftGeometry.SHOTS.length ? TheftGeometry.SHOTS[shot + 1] : TheftGeometry.END;
                        for (float t : new float[] {from, (from + to) / 2, to - 1}) {
                            Vec3[] cam = TheftGeometry.camera(t);
                            var at = net.minecraft.core.BlockPos.containing(cam[0]);
                            check(h, city.getBlockState(at).getShape(city, at).isEmpty(), "Shot " + shot + " stands in the open at " + t + ": " + cam[0]);
                            check(h, clear(city, cam[0], cam[1]), "Shot " + shot + " sees what it looks at, at " + t);
                            Vec3 him = TheftGeometry.sylar(t);
                            if (him != null && TheftGeometry.onStreet(t) == (shot == 0))
                                check(h, clear(city, cam[0], him.add(0, 1.5, 0)), "Shot " + shot + " sees him at " + t);
                        }
                    }
                })
                .thenWaitUntil(() -> check(h, WayBackTheft.sylar() != null && WayBackTheft.sylar().pose() == StoryActorEntity.Pose.HAND_ON_GLASS,
                        "Waiting for his hand on her"))
                .thenExecute(() -> {
                    StoryActorEntity s = WayBackTheft.sylar();
                    seen[0] = s;
                    check(h, WayBackPast.inHall(s.position()), "He crossed to the hall: " + s.position());
                    double near = s.position().distanceTo(TheftGeometry.claire());
                    check(h, near > 0.9 && near < 1.4, "At her shoulder, an arm from her: " + near);
                    check(h, !ClaireStory.stolen(server), "Not taken until they fold away");
                })
                .thenWaitUntil(() -> check(h, ClaireStory.stolen(server), "Waiting for the take"))
                .thenExecute(() -> {
                    check(h, WayBackTheft.sylar() == null && seen[0].isRemoved(), "Both folded away");
                    check(h, WayBackTheft.running() && !WayBackPeter.running(), "The lurch still to come");
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.running(), "Waiting for Peter's scene"))
                .thenExecute(() -> {
                    check(h, !WayBackTheft.running(), "The theft is over");
                    StoryActorEntity peter = WayBackPeter.peter();
                    owner[0].moveTo(peter.getX() + 1, peter.getY(), peter.getZ());
                    NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(owner[0], InteractionHand.MAIN_HAND, peter));
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null, "The holder's touch starts his talk");
                    List<String> lines = new ArrayList<>();
                    for (int i = 0; i < 4 && talk != null; i++) {
                        lines.add(talk.line());
                        Dialogue.advance(owner[0]);
                    }
                    check(h, lines.contains("Claire.") && lines.stream().anyMatch(l -> l.startsWith("She was right there")),
                            "He notices first that she's gone: " + lines);
                    WayBack.cancel(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                    check(h, !ClaireStory.stolen(server), "The clean-up puts her back");
                })
                .thenSucceed();
    }

    /** Whether nothing a block's outline fills stands between {@code from} and {@code to}. */
    private static boolean clear(net.minecraft.server.level.ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    @GameTest(template = "rewind_empty", batch = "wayback.theft.again", timeoutTicks = 2600)
    public static void aWorldWhereHeTookHerGoesStraightToPeter(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        FrozenCityGameTests.toTheStab(h, owner, friend, "wta", 2600)
                .thenExecute(() -> {
                    ClaireStory.reset(server);
                    check(h, ClaireStory.stealNow(server).startsWith("Sylar has taken"), "The console changes the timeline");
                    check(h, ClaireStory.stolen(server), "Taken");
                    TimeIntroPayload cue = WayBack.heldCue(true, true);
                    check(h, cue.players().size() > 9 && cue.players().get(9) == 1, "A later trip's held moment starts with her gone");
                    check(h, FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.running(), "Waiting for him to fold away"))
                .thenExecute(() -> {
                    check(h, !WayBackTheft.running() && WayBackTheft.sylar() == null, "He doesn't take her twice");
                    WayBack.cancel(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "claire.echoes")
    public static void herBooksFadeAndCrumbleOnceSheIsTaken(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        try {
            ClaireStory.reset(server);
            check(h, !ClaireStory.stolen(server), "Before the theft");
            check(h, ClaireStory.bookNow(new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "keeper"))).contains("it stays"),
                    "Her book stays before the theft");
            ClaireStory.stealNow(server);
            check(h, ClaireStory.stolen(server), "After the theft");

            FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "reader"));
            var inv = p.getInventory();
            ItemStack day = ClaireJournals.book(ClaireJournals.DAYS.getFirst());
            String before = day.get(DataComponents.WRITTEN_BOOK_CONTENT).pages().getFirst().raw().getString();
            inv.setItem(0, day);
            inv.setItem(1, BunkerLogs.book("Field Notes", "Noah", "Not hers. Nothing of this should fade."));
            inv.setItem(2, EvolutionBookItem.claires());
            inv.setItem(3, BunkerLogs.claireNote());
            check(h, ClaireEchoes.hers(inv.getItem(0)) && ClaireEchoes.hers(inv.getItem(2)) && ClaireEchoes.hers(inv.getItem(3))
                    && !ClaireEchoes.hers(inv.getItem(1)), "Hers: her day, her guide, her note; not Noah's");

            long now = h.getLevel().getGameTime();
            check(h, ClaireEchoes.look(p, now) == 0, "Nothing crumbles at first sight");
            ItemStack fading = inv.getItem(0);
            check(h, fading.has(DataComponents.CUSTOM_NAME) && fading.has(DataComponents.LORE), "Grayed, and its lore says the ink is lifting");
            check(h, !inv.getItem(1).has(DataComponents.CUSTOM_DATA), "Noah's book is untouched");

            ClaireEchoes.look(p, now + ClaireEchoes.FADE * 3L / ClaireEchoes.STAGES + 1);
            String during = inv.getItem(0).get(DataComponents.WRITTEN_BOOK_CONTENT).pages().getFirst().raw().getString();
            check(h, during.length() == before.length() && !during.equals(before)
                    && during.chars().filter(c -> c != ' ').count() < before.chars().filter(c -> c != ' ').count(),
                    "Words have gone, each keeping its width: " + during);

            check(h, ClaireEchoes.look(p, now + ClaireEchoes.FADE) == 2, "Her day and her note crumble");
            check(h, !inv.getItem(0).is(Items.WRITTEN_BOOK) && !inv.getItem(3).is(Items.WRITTEN_BOOK), "Gone from the inventory");
            check(h, inv.getItem(1).is(Items.WRITTEN_BOOK), "Noah's book stays");
            check(h, !inv.getItem(2).isEmpty() && !EvolutionBookItem.claires(inv.getItem(2)), "The guide stays, without her lines");
        } finally {
            ClaireStory.reset(server);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "claire.echoes")
    public static void erasingIsSteadyAndTheFilmRemembersTheTheft(GameTestHelper h) {
        String text = "I was writing the day's number on my wall when the light came through the window again.";
        String last = text;
        for (int stage = 0; stage < ClaireEchoes.STAGES; stage++) {
            String now = ClaireEchoes.erase(text, 0, stage);
            check(h, now.length() == text.length(), "Every word keeps its width");
            if (stage == 0) check(h, now.equals(text), "Nothing goes at the start");
            for (int i = 0; i < text.length(); i++)
                check(h, last.charAt(i) != ' ' || now.charAt(i) == ' ', "A word once gone stays gone (stage " + stage + ")");
            last = now;
        }
        check(h, last.chars().filter(c -> c != ' ').count() < text.chars().filter(c -> c != ' ').count() / 2, "Most of it is gone by the end: " + last);

        LastDayFinale.Finale vision = VisionGeometry.finale();
        LastDayFinale.Finale f = new LastDayFinale.Finale(5, vision.entry(), vision.exit(), List.of(), true);
        List<Integer> cue = new ArrayList<>(f.encode());
        cue.addAll(f.encodeTakers());
        LastDayFinale.Finale back = LastDayFinale.Finale.decodeTaken(cue, 0);
        check(h, back.stolen() && !back.taken(), "The film's cue carries the theft");
        check(h, !LastDayFinale.Finale.decodeTaken(new ArrayList<>(vision.encode()), 0).stolen(), "An old cue without it reads as not stolen");
        check(h, f.claireShown(LastDayFinale.Finale.TAKEN) && !f.claireShown(LastDayFinale.Finale.GONE), "She is gone at GONE");
        check(h, !f.thiefShown(LastDayFinale.Finale.TAKEN - 1) && f.thiefShown(LastDayFinale.Finale.TAKEN) && !f.thiefShown(LastDayFinale.Finale.GONE),
                "His hand on her from TAKEN to GONE");
        check(h, vision.claireShown(LastDayFinale.Finale.GONE + 50) && !vision.thiefShown(LastDayFinale.Finale.TAKEN), "Unchanged in a world he never touched");
        Vec3 her = f.claire(LastDayFinale.Finale.TAKEN), ahead = f.exit().subtract(her).multiply(1, 0, 1).normalize();
        Vec3 off = f.thief().subtract(her), left = new Vec3(ahead.z, 0, -ahead.x);
        check(h, off.dot(left) > 0.9 && off.dot(left) < 1.3 && Math.abs(off.dot(ahead)) < 0.5,
                "He stands at her left shoulder, side-on, clear of her arms reaching ahead: " + off);
        Vec3 look = f.thiefLook().subtract(f.thief()).multiply(1, 0, 1).normalize();
        check(h, look.dot(left) < -0.99, "He faces straight across her: " + look);

        for (float t = 0; t < TheftGeometry.END; t += 1) check(h, TheftGeometry.camera(t) != null, "A shot at every tick: " + t);
        check(h, TheftGeometry.camera(TheftGeometry.END) == null, "None after it");
        check(h, TheftGeometry.sylar(TheftGeometry.ARRIVE - 1) == null && TheftGeometry.sylar(TheftGeometry.ARRIVE) != null
                && TheftGeometry.sylar((TheftGeometry.IN + TheftGeometry.EMERGE) / 2F) == null && TheftGeometry.sylar(TheftGeometry.TAKE) == null,
                "He is seen only between his folds");
        Vec3 at = TheftGeometry.sylar(TheftGeometry.HAND);
        check(h, at != null && at.distanceTo(TheftGeometry.byClaire()) < 1e-3, "At his place by her when his hand goes out");
        h.succeed();
    }
}
