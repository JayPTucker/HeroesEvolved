package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGameTests;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.Greeting;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * What the open portal does to whoever is there (Plunge), what the Dragon says to them (Greeting), and the portals that
 * were open before this version (OldPortals). Their ticks are run here by hand: a voyage of a minute takes a moment.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PlungeGameTests {
    /** A room with a portal in it, and the End as it was before anyone came. */
    private static final class Room implements AutoCloseable {
        final GameTestHelper h;
        final MinecraftServer server;
        final BlockPos center;
        final Vec3 heart;
        final List<FakePlayer> people = new ArrayList<>();

        Room(GameTestHelper h) {
            this.h = h;
            server = h.getLevel().getServer();
            center = h.absolutePos(new BlockPos(5, 2, 5));
            heart = PortalGeometry.surface(center);
            CutsceneGameTests.writes(false);
            EndBattleGameTests.clean(h);
            ClaireStory.storyDone(server);
        }
        FakePlayer player(String name, double out, int level) {
            FakePlayer p = FrozenCityGameTests.crosser(h, name, new BlockPos(5, 3, 5), false);
            // (The first of them can bend time: the Dragon has nothing to say to a party without, endgame/TimeNeeded.)
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(people.isEmpty() ? ModAbilities.TIME_MANIPULATION_ID : ModAbilities.PYROKINESIS_ID));
            PlayerProgressionService.setPowerLevel(p, level);
            double a = people.size() * 2.1;
            p.setPos(heart.add(Math.cos(a) * out, .3, Math.sin(a) * out));
            people.add(p);
            return p;
        }
        void bends(FakePlayer p, boolean time) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(time ? ModAbilities.TIME_MANIPULATION_ID : ModAbilities.PYROKINESIS_ID));
        }
        void frames() {
            for (BlockPos at : PortalGeometry.frames(center)) h.getLevel().setBlock(at, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.HAS_EYE, true)
                    .setValue(EndPortalFrameBlock.FACING, PortalGeometry.facing(at.subtract(center))), 3);
        }
        void portal(boolean on) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                h.getLevel().setBlock(center.offset(x, 0, z), (on ? Blocks.END_PORTAL : Blocks.AIR).defaultBlockState(), 2);
        }
        ServerLevel end() { return server.getLevel(Level.END); }
        /** Runs it on until {@code done}, {@code most} ticks at the most; how many it took. */
        int until(int most, java.util.function.BooleanSupplier done, String what) {
            int t = 0;
            while (!done.getAsBoolean()) {
                h.assertTrue(t++ < most, what + " within " + most + " ticks: " + Plunge.status() + "; " + EndBattle.status(h.getLevel().getServer()));
                Plunge.tick(server);
                EndBattleGameTests.tick();
            }
            return t;
        }
        @Override public void close() {
            Plunge.clear();
            CutsceneSettings.defaults();
            CutsceneGameTests.writes(true);
            EndBattleGameTests.clean(h);
            WayBackData.get(server).reset();
            ClaireStory.reset(server);
            FrozenCityGameTests.cleanUp(server, people.toArray(FakePlayer[]::new));
            OldPortals.get(server).old(false);
            OldPortals.get(server).forget(center);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) h.getLevel().setBlock(center.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** From the portal's opening to the fight's: who it takes, where they are at every step, and what they are told. */
    @GameTest(template = "rewind_empty", batch = "plunge_whole", timeoutTicks = 200)
    public static void everyoneInTheRoomIsDraggedInAndTheDragonSpeaksBeforeItFights(GameTestHelper h) {
        try (var r = new Room(h)) {
            EnderDragon dragon = EndBattleGameTests.nativeDragon(h);
            var a = r.player("near", 4, 16);
            var b = r.player("wall", 11, 20);
            var c = r.player("corner", PlungeGeometry.REACH - .5, 16);
            var far = r.player("far", PlungeGeometry.REACH + 2, 16);
            var weak = r.player("weak", 5, LEVEL - 1);
            List<Vec3> stood = r.people.stream().map(p -> p.position()).toList();
            Plunge.open(h.getLevel(), r.center);
            h.assertTrue(Plunge.crossing(a) && Plunge.crossing(b) && Plunge.crossing(c), "It has the three in reach");
            h.assertTrue(!Plunge.crossing(far), "Not the one out of reach");
            h.assertTrue(!Plunge.crossing(weak), "Nor the one the End would refuse");
            h.assertTrue(CutsceneGuard.watching(a) && !CutsceneGuard.watching(far), "No mob may touch them meanwhile");
            for (int i = 0; i < PlungeGeometry.taken(0, 3) - 1; i++) Plunge.tick(r.server);
            h.assertTrue(a.level() == h.getLevel() && a.position().distanceTo(r.heart) < 1.6, "The nearest is hauled to the portal first: " + a.position());
            r.until(PlungeGeometry.pull(3) + 5, () -> a.level() == r.end() && b.level() == r.end() && c.level() == r.end(), "They are all through");
            h.assertTrue(far.level() == h.getLevel() && weak.level() == h.getLevel(), "Nobody else is");
            for (int i = 0; i < 3; i++) {
                FakePlayer p = r.people.get(i);
                Vec3 land = Plunge.landing(p);
                h.assertTrue(land != null && p.position().distanceTo(land) < 1, "Held where they will land: " + p.position() + " for " + land);
                h.assertTrue(!r.end().getBlockState(BlockPos.containing(land.x, land.y - .5, land.z)).isAir(), "On ground: " + land);
                for (int j = 0; j < i; j++) h.assertTrue(Plunge.landing(r.people.get(j)).distanceTo(land) > 1.2, "Each on their own");
                var home = EndData.get(r.server).home(p.getUUID());
                h.assertTrue(home != null && home.at().distanceTo(stood.get(i)) < 1.5, "Their way home is to where they stood: " + home + " for " + stood.get(i));
                h.assertTrue(!p.hurt(p.damageSources().generic(), 5), "Nothing hurts them");
            }
            r.until(PlungeGeometry.LENGTH + 40, () -> Plunge.status().contains("spat"), "The breach opens");
            var e = EndBattle.current();
            h.assertTrue(e != null && e.stage == EndBattle.GREETING && e.party.size() == 3, "The fight waits on what the Dragon has to say: " + EndBattle.status(h.getLevel().getServer()));
            h.assertTrue(!EndBattleGameTests.bar(), "No bar yet");
            h.assertTrue(!dragon.hurt(dragon.damageSources().playerAttack(a), 40) && dragon.getHealth() == dragon.getMaxHealth(), "And it cannot be struck");
            Vec3 land = Plunge.landing(a);
            r.until(PlungeGeometry.out(0, 3) + 12, () -> a.getY() > land.y + 6, "The first of them is out in the air");
            r.until(PlungeGeometry.arrive(3) + 5, () -> Plunge.status().contains("listening"), "They are down, and it comes");
            for (int i = 0; i < 3; i++) h.assertTrue(r.people.get(i).position().distanceTo(Plunge.landing(r.people.get(i))) < 1, "Each came down where they should: " + r.people.get(i).position());
            r.until(PlungeGeometry.SPEAKS + 2, () -> e.stageAge >= PlungeGeometry.SPEAKS, "It speaks");
            h.assertTrue(dragon.getY() < land.y + 6 && dragon.position().multiply(1, 0, 1).distanceTo(land.multiply(1, 0, 1)) < 26, "Standing before them: " + dragon.position() + " for " + land);
            h.assertTrue(e.stage == EndBattle.GREETING && Plunge.watching(a), "And they are still safe");
            int spoke = r.until(1600, () -> e.stage == EndBattle.DRAGON, "Then the fight is on");
            h.assertTrue(spoke > 300, "Not before it has said it all: " + spoke);
            Plunge.tick(r.server);
            h.assertTrue(!Plunge.running() && !Plunge.watching(a) && e.party.size() == 3, "It has let go of them");
            h.assertTrue(EndBattleGameTests.bar() && dragon.getY() > land.y + 12, "It is up in the air, with its bar: " + dragon.position());
            h.assertTrue(dragon.isAlive() && EndBattle.current() == e, "The same Dragon, the same fight");
        }
        h.succeed();
    }
    private static final int LEVEL = com.jayptucker.heroesevolved.endgame.EndGeometry.MIN_LEVEL;

    /** Everyone has had enough of the fall, then of the Dragon: it stops talking and goes up. One alone cannot end it for the rest. */
    @GameTest(template = "rewind_empty", batch = "plunge_skip", timeoutTicks = 200)
    public static void theyMaySkipItOnceAllOfThemWantTo(GameTestHelper h) {
        try (var r = new Room(h)) {
            EndBattleGameTests.nativeDragon(h);
            var a = r.player("a", 4, 16);
            var b = r.player("b", 6, 16);
            Plunge.open(h.getLevel(), r.center);
            Plunge.seen(a);
            r.until(PlungeGeometry.pull(2) + 5, () -> a.level() == r.end() && b.level() == r.end(), "Through");
            for (int i = 0; i < 12; i++) Plunge.tick(r.server);
            Plunge.seen(a);
            Plunge.tick(r.server);
            h.assertTrue(Plunge.status().contains("falling"), "It waits for the other");
            Plunge.seen(b);
            Plunge.tick(r.server);
            h.assertTrue(Plunge.status().contains("spat"), "Both have seen enough: " + Plunge.status());
            r.until(PlungeGeometry.arrive(2) + 12, () -> Plunge.status().contains("listening"), "Down");
            var e = EndBattle.current();
            r.until(PlungeGeometry.SPEAKS + 40, () -> e.stageAge >= PlungeGeometry.SPEAKS + 30, "It is speaking");
            Plunge.seen(a);
            for (int i = 0; i < 5; i++) Plunge.tick(r.server);
            h.assertTrue(Plunge.running(), "One of them wants it over");
            Plunge.seen(b);
            Plunge.tick(r.server);
            h.assertTrue(!Plunge.running() && e.stage == EndBattle.GREETING, "Both do: they are on their own feet as it goes up");
            h.assertTrue(CutsceneGuard.watching(a), "And safe until it has");
            r.until(PlungeGeometry.FIGHTS + 2, () -> e.stage == EndBattle.DRAGON, "Then it fights");
        }
        h.succeed();
    }

    /** Leaving the server at any point of it leaves them where they can stand. */
    @GameTest(template = "rewind_empty", batch = "plunge_leave", timeoutTicks = 200)
    public static void whoeverLeavesInTheMiddleOfItIsSomewhereSafe(GameTestHelper h) {
        try (var r = new Room(h)) {
            EndBattleGameTests.nativeDragon(h);
            var a = r.player("a", 4, 16);
            var b = r.player("b", 6, 16);
            var c = r.player("c", 8, 16);
            r.bends(a, false);
            r.bends(c, true);
            Vec3 stood = a.position();
            Plunge.open(h.getLevel(), r.center);
            for (int i = 0; i < PlungeGeometry.swept(0, 3) + 12; i++) Plunge.tick(r.server);
            h.assertTrue(a.position().distanceTo(stood) > 1.5, "Off their feet and on their way in");
            Plunge.logout(new PlayerEvent.PlayerLoggedOutEvent(a));
            h.assertTrue(a.position().distanceTo(stood) < 1 && !Plunge.crossing(a), "Saved where they stood: " + a.position());
            r.until(PlungeGeometry.pull(3) + 5, () -> b.level() == r.end() && c.level() == r.end(), "The others go on");
            Vec3 land = Plunge.landing(b);
            r.until(PlungeGeometry.LENGTH + PlungeGeometry.arrive(3) + 60, () -> b.getY() > land.y + 5, "Thrown out of the breach");
            Plunge.logout(new PlayerEvent.PlayerLoggedOutEvent(b));
            h.assertTrue(b.position().distanceTo(land) < 1, "Saved where they would have landed: " + b.position() + " for " + land);
            r.until(PlungeGeometry.arrive(3) + 12, () -> Plunge.status().contains("listening"), "The last of them goes on alone");
            r.until(1600, () -> EndBattle.current().stage == EndBattle.DRAGON, "And fights it");
            Plunge.tick(r.server);
            h.assertTrue(!Plunge.running(), "Nothing is left of it");
        }
        h.succeed();
    }

    /** With nobody among them who can bend time they still go through, and it has nothing to say to them: the fight waits for somebody who can. */
    @GameTest(template = "rewind_empty", batch = "plunge_without_time", timeoutTicks = 200)
    public static void withNobodyToBendTimeTheyLandAndItWaits(GameTestHelper h) {
        try (var r = new Room(h)) {
            EnderDragon dragon = EndBattleGameTests.nativeDragon(h);
            var a = r.player("a", 4, 16);
            var b = r.player("b", 6, 16);
            r.bends(a, false);
            Plunge.open(h.getLevel(), r.center);
            r.until(1600, () -> !Plunge.running(), "They are down");
            h.assertTrue(a.level() == r.end() && b.level() == r.end() && EndBattle.current() == null && EndBattle.waits(dragon), "On the island, and nothing begins: " + EndBattle.status(r.server));
            h.assertTrue(!CutsceneGuard.watching(a) && !Plunge.crossing(a), "They are free to go about");
        }
        h.succeed();
    }

    /** An admin's button does it with no portal there, and "cancel" ends it wherever they are in it. */
    @GameTest(template = "rewind_empty", batch = "plunge_console", timeoutTicks = 200)
    public static void anAdminMayStartItAnywhereAndCallItOff(GameTestHelper h) {
        try (var r = new Room(h)) {
            EndBattleGameTests.nativeDragon(h);
            var a = r.player("a", 3, 16);
            var b = r.player("b", 5, 16);
            for (int x = -1; x <= 11; x++) for (int z = -1; z <= 11; z++) h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 2);
            for (boolean landed : new boolean[]{false, true}) {
                Vec3 stood = a.position();
                String said = AdminEvents.start(r.server, a, "dragon", AdminEvents.END_PLUNGE);
                h.assertTrue(Plunge.crossing(a) && Plunge.crossing(b) && said.startsWith("Dragged"), "Both go: " + said);
                h.assertTrue(AdminEvents.start(r.server, a, "dragon", AdminEvents.END_PLUNGE).contains("already") || AdminEvents.start(r.server, a, "dragon", AdminEvents.END_PLUNGE).contains("cannot"), "Once at a time");
                if (landed) r.until(1200, () -> Plunge.status().contains("listening"), "On to the Dragon");
                else for (int i = 0; i < PlungeGeometry.swept(0, 2) + 10; i++) Plunge.tick(r.server);
                Vec3 land = Plunge.landing(a);
                AdminEvents.cancel(r.server, a, "dragon");
                h.assertTrue(!Plunge.running() && EndBattle.current() == null, "Called off: " + Plunge.status());
                h.assertTrue(a.position().distanceTo(landed ? land : stood) < 1.6, "Left standing: " + a.position() + " for " + (landed ? land : stood));
            }
        }
        h.succeed();
    }

    /** The two switches, and the places where nothing is there to drag anyone. */
    @GameTest(template = "rewind_empty", batch = "plunge_off", timeoutTicks = 200)
    public static void switchedOffThePortalOnlyOpens(GameTestHelper h) {
        try (var r = new Room(h)) {
            EndBattleGameTests.nativeDragon(h);
            var a = r.player("a", 4, 16);
            AdminEvents.start(r.server, null, AdminEvents.CUTSCENES, Cutscene.PLUNGE.ordinal());
            Plunge.open(h.getLevel(), r.center);
            h.assertTrue(!Plunge.running(), "Off: the portal opens, and that is all");
            CutsceneSettings.defaults();
            h.assertTrue(!Plunge.take(r.end(), BlockPos.ZERO, List.of(a)), "Never out of the End itself");
            if (r.server.getLevel(NewWorld.WORLD) != null) h.assertTrue(!Plunge.take(r.server.getLevel(NewWorld.WORLD), BlockPos.ZERO, List.of(a)), "Nor in the new world");
            AdminEvents.start(r.server, null, AdminEvents.CUTSCENES, Cutscene.GREETING.ordinal());
            Plunge.open(h.getLevel(), r.center);
            h.assertTrue(Plunge.crossing(a), "Only the Dragon's words off: it still takes them");
            r.until(PlungeGeometry.pull(1) + PlungeGeometry.LENGTH + PlungeGeometry.arrive(1) + 40, () -> !Plunge.running(), "And lets go of them on the island");
            h.assertTrue(a.level() == r.end() && !EndBattle.greeting(), "With nothing said");
        }
        h.succeed();
    }

    /** A portal that was open before this version is shut, once; opened again with powers, it stays open. */
    @GameTest(template = "rewind_empty", batch = "plunge_old", timeoutTicks = 60)
    public static void anOldPortalIsShutOnceAndAskedForAgain(GameTestHelper h) {
        try (var r = new Room(h)) {
            OldPortals old = OldPortals.get(r.server);
            r.frames();
            r.portal(true);
            old.old(false);
            h.assertTrue(!old.shut(h.getLevel(), r.center) && PortalGeometry.open(h.getLevel(), r.center), "In a world made on this version, nothing is shut");
            old.old(true);
            h.assertTrue(old.shut(h.getLevel(), r.center) && !PortalGeometry.open(h.getLevel(), r.center), "In an old one, it is");
            h.assertTrue(PortalGeometry.complete(h.getLevel(), r.center), "Its eyes are still in the frame");
            r.portal(true);
            h.assertTrue(!old.shut(h.getLevel(), r.center) && PortalGeometry.open(h.getLevel(), r.center), "Once only");
            old.forget(r.center);
            OldPortals.opened(h.getLevel(), r.center);
            h.assertTrue(!old.shut(h.getLevel(), r.center) && PortalGeometry.open(h.getLevel(), r.center), "And never one that was opened with powers");
        }
        h.succeed();
    }

    /** Ticks that both lines on the ground are in the picture, top to bottom, inside the letterbox (11% top and bottom), and lit: {@code cutscene/TitleReads} for this one's path. */
    private static int lettering() {
        double high = com.jayptucker.heroesevolved.newworld.VolumeGeometry.HEIGHT * .3, half = Math.tan(Math.toRadians(ChapterGeometry.LENS / 2)) * .78;
        int ticks = 0;
        for (int t = 0; t <= ChapterGeometry.CUT; t++) {
            Vec3 look = Vec3.directionFromRotation(ChapterGeometry.pitch(t), 0), top = Vec3.directionFromRotation(ChapterGeometry.pitch(t) - 90, 0);
            Vec3 eye = new Vec3(0, net.minecraft.util.Mth.lerp(ChapterGeometry.down(t), ChapterGeometry.HIGH, ChapterGeometry.LOW), ChapterGeometry.along(t));
            boolean in = ChapterGeometry.black(t) < .3F;
            for (int side = -1; side <= 1 && in; side += 2) {
                Vec3 to = new Vec3(0, 0, ChapterGeometry.LETTERS + side * high).subtract(eye);
                in = to.dot(look) > 0 && Math.abs(to.dot(top)) < to.dot(look) * half;
            }
            if (in) ticks++;
        }
        return ticks;
    }

    /** The titles' one move: never back, never quick, past everyone and through nobody, with the Dragon and its words waiting for it. */
    @GameTest(template = "rewind_empty", batch = "plunge_titles", timeoutTicks = 40)
    public static void theTitlesGoByInOneSlowMoveBeforeItSpeaks(GameTestHelper h) {
        Vec3 at = new Vec3(20, 64, 20), in = new Vec3(-.6, 0, -.8);
        for (float t = 1; t <= ChapterGeometry.CUT; t++) {
            double on = ChapterGeometry.along(t) - ChapterGeometry.along(t - 1);
            h.assertTrue(on >= 0 && on < .11, "Slowly on, never back: " + on + " at " + t);
            h.assertTrue(ChapterGeometry.pitch(t) <= ChapterGeometry.pitch(t - 1) + 1.0E-4 && ChapterGeometry.pitch(t - 1) - ChapterGeometry.pitch(t) < 1.5F, "It looks up as gently at " + t);
        }
        float over = 0;
        while (ChapterGeometry.along(over) < ChapterGeometry.LETTERS) over++;
        h.assertTrue(ChapterGeometry.pitch(over) > 80 && ChapterGeometry.down(over) < .05F && ChapterGeometry.black(over) == 0, "Over the lettering it still looks down on it: " + ChapterGeometry.pitch(over));
        int read = lettering();
        h.assertTrue(read >= 60, "VOLUME ONE and its name can be read for three seconds: " + read + " ticks");
        h.assertTrue(ChapterGeometry.black(0) == 1 && ChapterGeometry.black(-ChapterGeometry.CLOSE) == 0 && ChapterGeometry.CLOSE < PlungeGeometry.KNELT, "Out of black, which the landing goes to");
        h.assertTrue(ChapterGeometry.along(PlungeGeometry.LANDS) < -1.5 && ChapterGeometry.up(PlungeGeometry.LANDS) == 1, "It lands before them while they are still in the picture");
        h.assertTrue(ChapterGeometry.shown(ChapterGeometry.TITLE) == 0 && ChapterGeometry.shown(ChapterGeometry.SHOWN) == 1 && ChapterGeometry.TITLE >= PlungeGeometry.LANDS, "Its title comes once it has landed");
        h.assertTrue(ChapterGeometry.GOES - ChapterGeometry.SHOWN >= 60 && ChapterGeometry.shown(ChapterGeometry.CUT) == 0 && ChapterGeometry.CUT < PlungeGeometry.SPEAKS, "Three seconds to read it, and nothing is said over it");
        for (int count = 1; count <= 24; count++) for (float t = ChapterGeometry.LOOK; t <= ChapterGeometry.CUT; t++) {
            float down = ChapterGeometry.down(t);
            Vec3 eye = ChapterGeometry.place(at, in, ChapterGeometry.along(t), ChapterGeometry.lane(count) * down, net.minecraft.util.Mth.lerp(down, ChapterGeometry.HIGH, ChapterGeometry.low(count)));
            for (int i = 0; i < count; i++) {
                Vec3 head = PlungeGeometry.lands(at, in, i, count).add(0, 1.6, 0);
                h.assertTrue(eye.distanceTo(head) > .8, "Through nobody's head: " + i + " of " + count + " at " + t + ", " + eye.distanceTo(head));
            }
        }
        h.succeed();
    }

    /** What it says: every line is there, and none of them says who it is. */
    @GameTest(template = "rewind_empty", batch = "plunge_words", timeoutTicks = 40)
    public static void nothingTheDragonSaysGivesItAway(GameTestHelper h) {
        for (int i = 0; i < Greeting.LINES; i++) {
            String line = net.minecraft.locale.Language.getInstance().getOrDefault("endgame.heroesevolved.greeting." + i, "");
            h.assertTrue(!line.isBlank(), "Line " + i + " is written");
            for (String word : new String[]{"Sylar", "Gabriel", "watch", "tick", "broken", "special", "Peter", "Claire", "Odessa", "Hiro", "Ted"})
                h.assertTrue(!java.util.regex.Pattern.compile("\\b" + word, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(line).find(), "Line " + i + " doesn't say \"" + word + "\": " + line);
        }
        h.succeed();
    }
}
