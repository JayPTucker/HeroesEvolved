package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldTestHelp;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.companion.PeterTestSupport;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Growth;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/** Guynorman's kitchen table, Lily's tour and old Peter's shop: what they say, what they give, what is remembered of it, and who isn't told what. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RebornSceneGameTests {
    /** What nobody in the first town may say yet. */
    private static final List<String> NOT_YET = List.of("flare", "endborn", "suresh", "relay log", "noonday");
    /** The longest line the box holds at the smallest size it is drawn, with its three rows of typing. */
    private static final int LONGEST = 330;

    private static StoryActorEntity actor(GameTestHelper h, Role role, int x) {
        StoryActorEntity a = StoryActorEntity.spawn(h.getLevel(), role, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, 2))), 0, "reborn_test");
        h.assertTrue(a != null, role + " stands there");
        return a;
    }
    private static ServerPlayer hero(GameTestHelper h) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
        return p;
    }

    /** Every line fits the box and is written (no bare keys), and nobody says more than they know; nor is a power spoken of in front of Lily or her father. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.words", timeoutTicks = 60)
    public static void nobodyInTheFirstTownSaysMoreThanTheyKnow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = hero(h);
        StoryActorEntity guy = actor(h, Role.GUYNORMAN, 1), lily = actor(h, Role.LILY, 3), peter = actor(h, Role.PETER_OLD, 5);
        try {
            Map<String, List<String>> all = new HashMap<>();
            Vec3 at = guy.position();
            all.put("table", DialogueTestSupport.lines(KitchenTable.script(level, at, guy, lily, p, p)));
            all.put("table, nobody hurt", DialogueTestSupport.lines(KitchenTable.script(level, at, guy, null, null, p)));
            List<String> tour = new ArrayList<>();
            for (Tour.Stop s : Tour.Stop.values()) tour.addAll(DialogueTestSupport.lines(Tour.script(s, lily, List.of(p))));
            for (Tour.Question q : Tour.Question.values()) {
                h.assertTrue(q.says.length == 3 && q.then.length == 3 && Set.of(q.says).size() == 3, q + " has three answers");
                tour.add(q.asks); tour.addAll(List.of(q.says)); tour.addAll(List.of(q.then));
            }
            all.put("tour", tour);
            BlockPos here = h.absolutePos(new BlockPos(5, 2, 2));
            OldPeter.Shop shop = new OldPeter.Shop(null, here, here, here, here, here, here, List.of(here), List.of(here), List.of(here), net.minecraft.core.Direction.NORTH);
            all.put("peter", DialogueTestSupport.lines(PeterScene.script(level, shop, peter, lily, p, false)));
            List<String> some = DialogueTestSupport.lines(PeterScene.script(level, shop, peter, lily, p, true));
            h.assertTrue(some.contains("Some of us. It isn't what we had.") && some.stream().noneMatch(l -> l.contains("none of you")), "Whoever has something already says so: " + some);
            all.put("peter, told some have", some);
            all.forEach((who, lines) -> {
                h.assertTrue(lines.size() >= 8, who + " says something: " + lines.size());
                for (String l : lines) {
                    String low = l.toLowerCase(java.util.Locale.ROOT);
                    h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= LONGEST, who + " (" + l.length() + "): " + l);
                    for (String no : NOT_YET) h.assertTrue(!low.contains(no), who + " can't know of " + no + ": " + l);
                    if (!who.startsWith("peter")) h.assertTrue(!low.contains("power") && !low.contains("abilit"), who + ": no power is spoken of here: " + l);
                }
            });
            // He is lied to: the name is only ever thought, never said (it is narration, a line of the lang file's).
            h.assertTrue(all.get("table").stream().filter(l -> l.contains("Sylar")).count() == 1 && all.get("table").contains("A sword fight. Between friends."), "The lie, and why");
            // Peter speaks of powers only while Lily is in the back.
            List<String> said = all.get("peter");
            int away = said.stream().filter(l -> l.startsWith("Lily, love")).mapToInt(said::indexOf).findFirst().orElseThrow(), back = said.indexOf("There aren't any blue candles, Pete.");
            for (int i = 0; i < said.size(); i++) if (said.get(i).contains("power") || said.get(i).contains("Forty-one years ago") || said.get(i).contains("Claire"))
                h.assertTrue(i > away && i < back, "Not in front of Lily: " + said.get(i));
            h.assertTrue(guy.voice() != lily.voice() && lily.voice() != peter.voice(), "Three voices");
        } finally {
            for (StoryActorEntity a : List.of(guy, lily, peter)) a.discard();
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /** From the table to the picture house: a radio each, the blade's pieces out of sight, who is waited for settled, each stop once, and what they told her. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.story", timeoutTicks = 1200)
    public static void fromHisTableToTheEndOfHerTour(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = hero(h), friend = hero(h);
        TurningData turning = TurningData.get(server);
        RebornData data = RebornData.get(server);
        NewWorldData fell = NewWorldData.get(server);
        CompoundTag before = data.save(new CompoundTag(), server.registryAccess());
        UUID bore = fell.bearer();
        String boreName = fell.bearerName();
        try (FirstTownTestSupport town = new FirstTownTestSupport(h); PeterTestSupport peter = new PeterTestSupport(server, false)) {
            data.restart();
            for (ServerPlayer who : List.of(p, friend)) { NewWorldTestHelp.land(who, town.plan.bell().offset(who == p ? 600 : -600, 0, 0)); Objectives.reset(who); town.arrive(who.getUUID()); }
            p.getInventory().clearContent();
            friend.getInventory().clearContent();

            // On their feet: what the blade left in them stays until he has seen to it.
            fell.wounded(p.getUUID(), 0);
            BladeWounds.up(p);
            h.assertTrue(BladeWounds.on(p), "They come to his table with the pieces in them");

            KitchenTable.done(server, List.of(p, friend));
            h.assertTrue(!BladeWounds.on(p) && fell.wounded() == null, "and leave it without");
            h.assertTrue(Reborn.at(server, Beat.PATCHED) && data.closed && data.cast.size() == 2, "Who fell is settled: " + data.cast);
            h.assertTrue(data.did(Deed.TABLE, p.getUUID()) && data.did(Deed.TOGETHER, friend.getUUID()), "and they are thanked for it");
            h.assertTrue(turning.met.contains(p.getUUID()) && turning.met.contains(friend.getUUID()), "He knows them now");
            if (!Radios.one().isEmpty()) {
                h.assertTrue(Radios.has(p) && Radios.has(friend) && p.getInventory().countItem(Radios.one().getItem()) == 1, "A radio each, on his channel");
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) p.getInventory().getItem(i).inventoryTick(h.getLevel(), p, i, i == 0);
                h.assertTrue(Radios.has(p) && !Radios.give(p), "It keeps his channel once it is carried, and one is enough");
            }
            fell.wounded(p.getUUID(), 0);
            BladeWounds.up(p);
            h.assertTrue(!BladeWounds.on(p), "Past his table nothing stays in anybody who gets up");

            h.assertTrue(Reborn.go(server, Beat.TOUR) && Tour.next(server) == Tour.Stop.GROCER && !Tour.going(), "The tour begins at the grocer's");
            Tour.done(server, Tour.Stop.GROCER);
            Tour.done(server, Tour.Stop.POST);
            Tour.done(server, Tour.Stop.GROCER);
            h.assertTrue(Tour.next(server) == Tour.Stop.HALL && Tour.past(server, Tour.Stop.POST) && !Tour.past(server, Tour.Stop.HALL), "A stop is behind them once, whatever is told again");
            Tour.rest(server);
            h.assertTrue(Reborn.lead(p).contains("the town hall is next") && Reborn.track(p).line().equals("Ask Lily for the rest of the tour"), "Broken off, it is waiting where it stopped: " + Reborn.lead(p));

            CompoundTag told = new CompoundTag();
            told.putString("question", Tour.Question.MISS.name());
            told.putString("answer", "Somebody.");
            data.answers.put(p.getUUID(), told);
            data.flag("shelf:" + p.getUUID(), true);
            RebornData again = RebornData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(again.stop == 2 && again.answers.equals(data.answers) && again.flag("shelf:" + p.getUUID()), "All of it is saved");
            h.assertTrue(Tour.answer(server, p.getUUID()).equals("Somebody.") && Tour.answer(server, friend.getUUID()).isEmpty(), "She remembers what she was told");

            h.assertTrue(!OldPeter.here(server) && !OldPeter.keeps(server), "Where Peter never fell, the shop is a shop");
            try (PeterTestSupport old = new PeterTestSupport(server, true)) {
                h.assertTrue(OldPeter.here(server) && !OldPeter.keeps(server), "Where he did it is his, and shut until they meet him");
                Tour.done(server, Tour.Stop.HALL);
                Tour.done(server, Tour.Stop.DINER);
                Tour.rest(server);
                h.assertTrue(Tour.lead(server).contains("one more shop"), "One more shop: " + Tour.lead(server));
                Tour.done(server, Tour.Stop.SHOP);
                h.assertTrue(OldPeter.keeps(server), "Met, he keeps it");
            }
            Tour.done(server, Tour.Stop.SITE);
            Objectives.check(p);   // (as when somebody who was away comes back: a test's players are on no list)
            h.assertTrue(Tour.next(server) == null && data.did(Deed.TOUR, p.getUUID()) && Objectives.progress(p).done().contains("reborn_tour"), "The whole town, and it counts");
            h.assertTrue(!Tour.going(), "and nobody is walking any more");
        } finally {
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            fell.wounded(null, -1);
            fell.bearer(bore, boreName);
            for (ServerPlayer who : List.of(p, friend)) { NewWorldTestSupport.forget(server, who.getUUID()); turning.met.remove(who.getUUID()); who.getInventory().clearContent(); }
            EndBattleGameTests.clean(h);
        }
        h.succeed();
    }

    /**
     * Lily doesn't set off without the one the girders at the end of it take, nor go on without them: she says somebody is missing, stops when
     * they go, calls whoever is behind for as long as it takes, and in the end goes home until they are back.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.tourteam", timeoutTicks = 6000)
    public static void lilyShowsNobodyRoundWithoutThoseItTakes(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.right_ = NewPowers.REDSHIFT;
        s.after = () -> { s.data.flag(Team.ANYONE, false); Tour.rest(s.server); Lily.lend((StoryActorEntity) null); Lily.lend(false); };
        BlockPos post = FirstTown.marked(s.world, "lily_waits").getFirst(), near = post.offset(2, 0, 0), far = post.offset(0, 0, (int) Tour.WITH + 20), behind = post.offset(0, 0, (int) Tour.NEAR + 10);
        Vec3[] stood = {Vec3.ZERO};
        try {
            s.data.flag(Team.ANYONE, false);
            s.hold(post, 7);
            s.server.overworld().setDayTime(30 * Days.DAY + 2_000);
            s.into(s.left, near);
            s.into(s.right, far);
            s.data.beat = Beat.PATCHED;
            Lily.lend(StoryActorEntity.spawn(s.world, Role.LILY, Vec3.atBottomCenterOf(post), 0, Lily.TAG));
            Lily.lend(false);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        s.play(h, List.of(
                () -> {
                    StoryActorEntity her = Lily.actor();
                    h.assertTrue(Team.missing(s.server).isEmpty(), "Redshift sleeps in somebody on the server");
                    Lily.talk(s.left, her);
                    Dialogue.Talk talk = Dialogue.of(s.left);
                    h.assertTrue(talk != null && !talk.asking() && talk.line().contains("Where's Right?"), "But they are elsewhere, and she asks after them: " + (talk == null ? null : talk.line()));
                    h.assertTrue(EndBattleGameTests.heard(s.left, "team of Evolved people") == 0, "The chat is hidden behind her box");
                    Dialogue.quit(s.left);
                    return true;
                },
                () -> EndBattleGameTests.heard(s.left, "team of Evolved people") > 0,   // (it says why as the box shuts)
                () -> {
                    StoryActorEntity her = Lily.actor();
                    Tour.call(s.left);
                    h.assertTrue(Reborn.at(s.server, Beat.PATCHED) && !Tour.going(), "Nobody sets off");
                    // Everybody is there, and it sleeps in none of them.
                    s.into(s.right, near);
                    s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
                    h.assertTrue(Tour.waits(s.world, her) instanceof String why && !why.contains("Right") && !why.contains("power"), "Still not, and she can't say who: " + Tour.waits(s.world, her));
                    h.assertTrue(Team.missing(s.server).equals(List.of(NewPowers.REDSHIFT)) && Reborn.lead(s.left).contains("team of Evolved people") && RebornAdmin.status(s.server).contains("HELD UP: nobody here has Redshift"),
                            "The Journal and the console say so before she has begun: " + RebornAdmin.status(s.server));
                    s.data.flag(Team.ANYONE, true);
                    h.assertTrue(Tour.waits(s.world, her) == null, "Unless an admin lets them past");
                    s.data.flag(Team.ANYONE, false);
                    // One of a team is enough, whoever else is away.
                    s.into(s.right, near);
                    s.left.moveTo(far.getX(), far.getY(), far.getZ());
                    h.assertTrue(Tour.waits(s.world, her) == null, "The one it takes is enough");
                    s.left.moveTo(near.getX(), near.getY(), near.getZ());
                    Tour.call(s.left);
                    h.assertTrue(Reborn.at(s.server, Beat.TOUR) && Tour.going(), "Off they go");
                    // Behind, but coming: she calls them for as long as it takes.
                    s.right.moveTo(behind.getX(), behind.getY(), behind.getZ());
                    stood[0] = her.position();
                    return true;
                },
                s.wait(20),
                () -> { h.assertTrue(Tour.waited > 0, "She waits for them"); Tour.waited = Tour.PATIENCE - 10; return true; },
                s.wait(40),
                () -> {
                    h.assertTrue(Tour.going() && Lily.actor().position().distanceTo(stood[0]) < 3, "She doesn't give up on them: " + Tour.going() + ", " + Lily.actor().position() + " from " + stood[0]);
                    // Gone, and back before she has had enough of waiting.
                    s.right.moveTo(far.getX(), far.getY(), far.getZ());
                    return true;
                },
                s.wait(120),
                () -> {
                    h.assertTrue(Tour.going() && Lily.actor().position().distanceTo(stood[0]) < 3, "She waits where she is");
                    for (ServerPlayer p : s.both()) p.moveTo(near.getX(), near.getY(), near.getZ());
                    return true;
                },
                () -> Lily.actor().position().distanceTo(stood[0]) > 5,
                () -> { s.right.moveTo(far.getX(), far.getY(), far.getZ() + 40); s.left.moveTo(Lily.actor().position()); return true; },
                () -> { if (Tour.lacking < 10) return false; Tour.lacking = Tour.PATIENCE - 10; return true; },
                () -> !Tour.going(),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.TOUR) && Tour.next(s.server) == Tour.Stop.GROCER, "It is broken off where it was");
                    Tour.talk(s.left, Lily.actor());
                    h.assertTrue(Dialogue.of(s.left) != null && !Dialogue.of(s.left).asking() && Dialogue.of(s.left).line().contains("Where's Right?"), "and doesn't go on without them either");
                    return true;
                }));
    }

    /**
     * A world where the tour was already over when nobody had what the girders take: she calls nobody to them, over the radio or otherwise. She
     * says there is one more thing, and that somebody is missing for it; and once they are in the world she calls them.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.tourover", timeoutTicks = 2000)
    public static void lilyCallsNobodyBackForWhatCantHappen(GameTestHelper h) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.right_ = NewPowers.REDSHIFT;
        s.after = () -> { s.data.flag(Team.ANYONE, false); Girders.over(); Tour.rest(s.server); Lily.lend((StoryActorEntity) null); Lily.lend(false); };
        BlockPos post = FirstTown.marked(s.world, "lily_waits").getFirst();
        try {
            s.data.flag(Team.ANYONE, false);
            s.hold(post, 4);
            s.hold(PictureHouse.spot(s.world).cell(8, 0, 8), 3);
            s.server.overworld().setDayTime(30 * Days.DAY + 2_000);
            for (ServerPlayer p : s.both()) s.into(p, post.offset(p == s.left ? 2 : -2, 0, 0));
            s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            s.data.beat = Beat.TOUR;
            s.data.stop = Tour.Stop.values().length;
            Lily.lend(StoryActorEntity.spawn(s.world, Role.LILY, Vec3.atBottomCenterOf(post), 0, Lily.TAG));
            Lily.lend(false);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        BooleanSupplier quiet = s.wait(80);
        s.play(h, List.of(
                () -> { h.assertTrue(!Girders.playing() && Dialogue.of(s.left) == null && Dialogue.of(s.right) == null, "She asks nobody over"); return quiet.getAsBoolean(); },
                () -> {
                    h.assertTrue(Reborn.lead(s.left).contains("team of Evolved people"), "The Journal says what it waits for: " + Reborn.lead(s.left));
                    Tour.talk(s.left, Lily.actor());
                    Dialogue.Talk talk = Dialogue.of(s.left);
                    h.assertTrue(talk != null && talk.line().contains("There is one more thing"), "It isn't over: " + (talk == null ? null : talk.line()));
                    Dialogue.advance(s.left);
                    h.assertTrue(talk.line().contains("somebody missing"), "and that somebody is missing: " + talk.line());
                    Dialogue.quit(s.left);
                    return true;
                },
                () -> EndBattleGameTests.heard(s.left, "team of Evolved people") > 0,
                () -> {
                    h.assertTrue(PlayerAbilityService.assignShared(s.right, NewPowers.REDSHIFT), "Now it sleeps in one of them");
                    return true;
                },
                Girders::playing,
                () -> {
                    // Gone again before it has begun: nobody is left standing under it, and nobody is called.
                    s.right.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
                    return !Girders.playing();
                },
                s.wait(40),
                () -> { h.assertTrue(!Girders.playing() && Dialogue.of(s.left) == null && Dialogue.of(s.right) == null, "nor asked again"); return true; }));
    }

    /**
     * With people at her heels Lily walks up to a door and talks: she never stands about first, and is never put anywhere. (She stopped a step
     * short of every door for twelve seconds, and was then put in front of it.)
     */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.leg", timeoutTicks = 9000)
    public static void lilyWalksUpToADoorAndTalks(GameTestHelper h) { leg(h, Tour.Stop.GROCER, w -> FirstTown.marked(w, "lily_waits").getFirst()); }

    /** Out of the back of Peter's shop she goes by its door. (On a corner the nearest street is behind it: she walked into the wall, and was put on the far side of it.) */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.shopleg", timeoutTicks = 9000)
    public static void lilyLeavesPetersShopByItsDoor(GameTestHelper h) { leg(h, Tour.Stop.SITE, w -> OldPeter.shop(w).back()); }

    /** She walks from {@code start} to {@code next} with two people behind her. */
    private static void leg(GameTestHelper h, Tour.Stop next, Function<ServerLevel, BlockPos> start) {
        BeamGameTests.Told s = new BeamGameTests.Told(h, true);
        s.right_ = NewPowers.REDSHIFT;
        s.after = () -> { Tour.rest(s.server); Girders.over(); Lily.lend((StoryActorEntity) null); Lily.lend(false); };
        BlockPos from = start.apply(s.world);
        Vec3[] was = {null};
        int[] still = {0};
        try {
            s.hold(from, 5);
            s.server.overworld().setDayTime(30 * Days.DAY + 1_000);
            for (ServerPlayer p : s.both()) s.into(p, from.offset(p == s.left ? 2 : -2, 0, 0));
            s.data.beat = Beat.TOUR;
            s.data.stop = next.ordinal();
            Lily.lend(StoryActorEntity.spawn(s.world, Role.LILY, Vec3.atBottomCenterOf(from), 0, Lily.TAG));
            Tour.call(s.left);
        } catch (RuntimeException | Error broken) { s.close(); EndBattleGameTests.clean(h); throw broken; }
        s.play(h, List.of(() -> {
            if (Tour.next(s.server) != next) return true;   // (a stop with a line or two is over before it is looked at)
            StoryActorEntity her = Lily.actor();
            if (h.getTick() % 20 == 0) s.hold(her.blockPosition(), 3);
            for (ServerPlayer p : s.both()) if (p.position().distanceTo(her.position()) > 4) p.moveTo(her.getX() + (p == s.left ? 1.5 : -1.5), her.getY(), her.getZ() + 1);
            if (Dialogue.of(s.left) != null || Dialogue.of(s.right) != null) {
                h.assertTrue(still[0] < 10, "She stood at the door for " + still[0] + " ticks before she said a word");
                return true;
            }
            double went = was[0] == null ? .1 : her.position().subtract(was[0]).horizontalDistance();
            still[0] = went < .01 ? still[0] + 1 : 0;
            h.assertTrue(went < 1 && still[0] < 40, "On the way to " + next + " she went " + went + " in a tick, and has stood for " + still[0] + ", at " + her.position());
            was[0] = her.position();
            return false;
        }));
    }

    /** Whatever Peter has out, nothing of his can be sold to another shop for more than two thirds of what he asks: a friend's price. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.prices", timeoutTicks = 60)
    public static void nobodyGetsRichOutOfPeter(GameTestHelper h) {
        Map<Item, Double> costs = new HashMap<>();
        for (int seed = 0; seed < 60; seed++) {
            var goods = PeterShop.goods(RandomSource.create(seed));
            h.assertTrue(goods.size() == PeterShop.SELLS && goods.stream().map(o -> o.getResult().getItem()).distinct().count() == PeterShop.SELLS, "Eight different things: " + goods.size());
            for (MerchantOffer o : goods) {
                int asks = o.getBaseCostA().getCount();
                h.assertTrue(o.getBaseCostA().is(Items.EMERALD) && !o.getResult().is(Items.EMERALD) && PeterShop.off(asks) < asks, "He only sells: " + o.getResult());
                costs.merge(o.getResult().getItem(), (asks - PeterShop.off(asks)) / (double) o.getResult().getCount(), Math::min);
            }
        }
        h.assertTrue(PeterShop.off(1) == 0 && PeterShop.off(3) == 1 && PeterShop.off(6) == 2 && PeterShop.off(20) == 7, "A third off, and never for nothing");
        com.jayptucker.heroesevolved.town.ShopsTestSupport.pays(h.getLevel(), Growth.Mood.values()).forEach((item, pay) ->
                h.assertTrue(!costs.containsKey(item) || costs.get(item) >= pay, item + " costs a friend " + costs.get(item) + " and sells for " + pay));
        // What fell: a few things at a time, the same for everyone, each with its label written.
        List<ItemStack> shelf = PeterShop.shelf(h.getLevel()), twice = PeterShop.shelf(h.getLevel());
        h.assertTrue(shelf.size() == PeterShop.SHELF && ItemStack.listMatches(shelf, twice), "Three things on the shelf, for everybody");
        for (ItemStack s : shelf) {
            var lore = s.get(net.minecraft.core.component.DataComponents.LORE);
            h.assertTrue(lore != null && !lore.lines().getFirst().getString().contains("heroesevolved."), "Its label: " + s);
        }
        h.succeed();
    }

    /** She shows them round at a stroll: well under a player's walk (4.3 blocks a second), and not a crawl. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.pace", timeoutTicks = 200)
    public static void lilyStrollsWhenSheShowsThemRound(GameTestHelper h) {
        for (int x = 0; x <= 14; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        StoryActorEntity lily = actor(h, Role.LILY, 1);
        Vec3 to = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 2, 2)));
        Vec3[] from = new Vec3[1];
        h.startSequence().thenExecuteAfter(10, () -> lily.walkTo(to, Tour.PACE)).thenExecuteAfter(20, () -> from[0] = lily.position()).thenExecuteAfter(60, () -> {
            double pace = lily.position().subtract(from[0]).horizontalDistance() / 3;
            h.assertTrue(pace > 1.6 && pace < 2.6, "Blocks a second at a stroll: " + pace);
            lily.discard();
        }).thenSucceed();
    }

    /** Whoever is sent somewhere gets all the way there, from wherever they come: nobody stops a step short and is put in place long after. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.arrive", timeoutTicks = 300)
    public static void whoeverIsSentSomewhereGetsThere(GameTestHelper h) {
        for (int x = 0; x <= 14; x++) for (int z = 0; z <= 14; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        LoadedGround.hold(h, h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(14, 2, 0)), h.absolutePos(new BlockPos(0, 2, 14)), h.absolutePos(new BlockPos(14, 2, 14)));
        Vec3 to = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 2, 7)));
        double[][] from = {{-5, 0}, {5, 0}, {0, -5}, {0, 5}, {-2, 0}, {1.4, 0}, {-5, -3}, {4, 5}, {-1.45, .3}, {.9, 1.2}};
        List<StoryActorEntity> all = new ArrayList<>();
        int[] took = new int[from.length];
        for (double[] d : from) all.add(StoryActorEntity.spawn(h.getLevel(), Role.LILY, to.add(d[0], 0, d[1]), 0, "reborn_test"));
        h.runAfterDelay(10, () -> all.forEach(a -> a.walkTo(to, Tour.PACE)));
        h.onEachTick(() -> { for (int i = 0; i < took.length; i++) if (h.getTick() > 11 && took[i] == 0 && all.get(i).position().distanceToSqr(to) < .5) took[i] = (int) h.getTick() - 10; });
        h.runAfterDelay(150, () -> {
            StringBuilder said = new StringBuilder();
            for (int i = 0; i < took.length; i++) said.append(String.format(java.util.Locale.ROOT, "%n%.1f, %.1f: %s, %.2f off", from[i][0], from[i][1], took[i] == 0 ? "never" : took[i] + " ticks", all.get(i).position().distanceTo(to)));
            all.forEach(StoryActorEntity::discard);
            for (int i = 0; i < took.length; i++) h.assertTrue(took[i] > 0 && took[i] < 20 + Math.hypot(from[i][0], from[i][1]) * 12, "They get there without a stop:" + said);
            h.succeed();
        });
    }

    /** Somebody sitting on the bench can be talked to: they have sat down, nobody has carried them off. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.bench", timeoutTicks = 100)
    public static void aBenchIsNoWayOutOfAConversation(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(at, Blocks.SPRUCE_STAIRS.defaultBlockState());
        StoryActorEntity peter = actor(h, Role.PETER_OLD, 5);
        // (A real one: a FakePlayer refuses to ride anything.)
        ServerPlayer p = com.jayptucker.heroesevolved.entity.EntityCarryGameTests.player(h, Vec3.atBottomCenterOf(at.above()));
        h.assertTrue(Prop.sit(h.getLevel(), p, at, 0) && p.getVehicle() instanceof Prop.Seat, "They sit down");
        com.jayptucker.heroesevolved.story.dialogue.Dialogue.Talk talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.start(p, peter, peter.speakerName(), peter.voice(),
                new com.jayptucker.heroesevolved.story.dialogue.Dialogue.Script().say("One.").say("Two."), null);
        h.runAfterDelay(6, () -> {
            boolean over = talk.over();
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p);
            p.stopRiding();
            p.discard();
            peter.discard();
            EndBattleGameTests.clean(h);
            h.assertTrue(!over, "and he goes on talking to them");
            h.succeed();
        });
    }

    /** One to a step of the bench, no one twice, and nothing left behind by whoever gets up. */
    @GameTest(template = "rewind_empty", batch = "reborn.scenes.bench", timeoutTicks = 100)
    public static void theBenchSeatsOneToAStep(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(at, Blocks.SPRUCE_STAIRS.defaultBlockState());
        StoryActorEntity peter = actor(h, Role.PETER_OLD, 5), other = actor(h, Role.LILY, 1);
        h.assertTrue(Prop.sit(h.getLevel(), peter, at, 0) && peter.getVehicle() instanceof Prop.Seat && Prop.taken(h.getLevel(), at), "He sits down");
        h.assertTrue(!Prop.sit(h.getLevel(), other, at, 0) && other.getVehicle() == null, "and nobody sits on him");
        h.assertTrue(!peter.getVehicle().shouldBeSaved(), "What he sits on is never saved");
        h.startSequence().thenExecuteAfter(10, () -> {
            h.assertTrue(peter.getVehicle() != null, "He stays there");
            peter.stopRiding();
        }).thenExecuteAfter(5, () -> {
            h.assertTrue(!Prop.taken(h.getLevel(), at) && h.getLevel().getEntitiesOfClass(Prop.Seat.class, new net.minecraft.world.phys.AABB(at).inflate(1)).isEmpty(), "Up again, and nothing is left there");
            h.assertTrue(Prop.sit(h.getLevel(), other, at, 0), "The place is free");
            peter.discard();
            other.discard();
        }).thenSucceed();
    }
}
