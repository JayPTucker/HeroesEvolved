package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.dungeon.CoilEntity;
import com.jayptucker.heroesevolved.dungeon.Dungeon;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGameTests;
import com.jayptucker.heroesevolved.dungeon.NavigatorEntity;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTestSupport;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import static com.jayptucker.heroesevolved.reborn.ShipGeometry.*;


/**
 * The Halcyon Drift in the story (docs/volume-two-chapter-one.md, "The ship"): nobody comes near her without Aurora and
 * Sunborn, she is shut until Tomas has his name, Lily is taken in front of them, True Blue in her last hold, three men out of
 * the glass, and the way on to Noonday. She stands in the test's flat Overworld ({@code dungeon/FreighterGameTests}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShipGameTests {
    private ShipGameTests() {}

    /**
     * Her wall stands till the two of them tear it with True Blue, whoever is there and whatever their Level; from then on it opens
     * for them by itself and shuts again when one of them goes, whoever is inside stays and may leave; and past the ship anybody may.
     */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.team", timeoutTicks = 3000)
    public static void nobodyComesNearHerWithoutTheirTeam(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.TRACKER);
        QuestWalls.SHIP.torn(s.server, false);
        // (Strangers to each other on a server with PvP on: no team, and nothing says they need one.)
        boolean pvp = s.server.isPvpAllowed();
        s.after = () -> s.server.setPvpAllowed(pvp);
        s.server.setPvpAllowed(true);
        for (ServerPlayer p : s.both()) PlayerProgressionService.setPowerLevel(p, 2);
        Vec3 near = s.run.world(-10, 3, 11.5), away = s.run.world(-30.5, 3, 140.5);
        s.play(h, List.of(
                s.wait(4),
                () -> { s.sunborn.setPos(away); s.aurora.setPos(near); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(s.off() > Ship.KEEP - .1, "One of the two is put back outside the wall: " + s.off());
                    s.sunborn.setPos(s.run.world(-30.5, 3, 12.4));
                    s.aurora.setPos(near);
                    return true;
                },
                s.wait(3),
                // (Seen, and whole: Peter can be asked about it.)
                () -> QuestWalls.puzzling(s.server),
                () -> {
                    h.assertTrue(s.off() > Ship.KEEP - .1, "Untorn, both of them are too: " + s.off());
                    h.assertTrue(TrueBlue.match(s.aurora, s.sunborn) != null, "but at a wall like this they can, at any Level");
                    s.aurora.setPos(s.run.world(-30.5, 3, 10.6));
                    for (ServerPlayer p : s.both()) { p.setYRot(-90); p.setYHeadRot(-90); p.setXRot(0); p.setOnGround(true); }
                    h.assertTrue(!PowerCombos.partners(s.aurora, s.sunborn), "Fixture: they are on no team, and may hurt each other");
                    for (ServerPlayer p : s.both()) PlayerEnergyService.restore(p, 1_000);
                    h.assertTrue(TrueBlue.press(s.aurora) && TrueBlue.press(s.sunborn) && TrueBlue.running(s.aurora), "The key does it for any two of them: " + TrueBlue.offering(s.aurora));
                    return true;
                },
                () -> QuestWalls.SHIP.torn(s.server),
                s.wait(20),
                () -> { h.assertTrue(!QuestWalls.puzzling(s.server), "Torn, there is nothing to ask Peter about it"); return true; },
                () -> { h.assertTrue(TrueBlue.match(s.aurora, s.sunborn) == null, "Torn, there is nothing to teach them it"); TrueBlue.stop(s.aurora); s.aurora.setPos(near); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(s.off() < 11, "It is down, and in they go: " + s.aurora.position());
                    h.assertTrue("ship".equals(Missions.at(s.aurora)) && Missions.at(s.sunborn) == null, "There they are in the middle of a mission, and further off they aren't: " + Missions.at(s.aurora) + ", " + Missions.at(s.sunborn));
                    s.sunborn.setPos(away);
                    return true;
                },
                s.wait(60),
                () -> {
                    h.assertTrue(QuestWalls.SHIP.describe(s.server).endsWith("shut now"), "With one of them gone it shuts: " + QuestWalls.SHIP.describe(s.server));
                    h.assertTrue(s.off() < 11, "Whoever is inside is never thrown out for being left alone");
                    s.aurora.setPos(s.run.world(-30.5, 3, 11.5));
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(s.off() > Ship.KEEP, "and may leave"); s.aurora.setPos(near); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.off() > Ship.KEEP - .1, "but not come back alone"); s.sunborn.setPos(s.run.world(-30.5, 3, 14.5)); return true; },
                s.wait(3),
                () -> { s.aurora.setPos(near); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(s.off() < 11, "Both of them there again, it opens by itself: nobody burns their way in twice");
                    s.sunborn.setPos(away);
                    s.aurora.setPos(s.run.world(-30.5, 3, 11.5));
                    return true;
                },
                s.wait(60),
                () -> { s.data.beat = Beat.FAR; return true; },
                s.wait(3),
                () -> { s.aurora.setPos(near); return true; },
                s.wait(3),
                () -> { h.assertTrue(s.off() < 11, "Past the ship she is the dungeon she was, for anybody"); return true; },
                () -> {
                    h.assertTrue(Missions.at(s.aurora) == null, "Round her there is no mission any more: " + Missions.at(s.aurora));
                    s.to(s.aurora, s.run.world(15.5, 3, 11.5));
                    h.assertTrue("dungeon".equals(Missions.at(s.aurora)), "but inside her there always is: " + Missions.at(s.aurora));
                    return true;
                }));
    }

    /** Somebody who quits holds nobody up: with an Aurora gone for good, an admin's switch opens it to whoever is there; and only then. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.switch", timeoutTicks = 2000)
    public static void anAdminLetsThemPastItWithoutTheTeam(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.TRACKER);
        QuestWalls.SHIP.torn(s.server, false);
        boolean was = Team.anyone(s.server);
        s.after = () -> s.data.flag(Team.ANYONE, was);
        Vec3 near = s.run.world(-10, 3, 11.5);
        s.play(h, List.of(
                () -> { com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(s.aurora); s.aurora.discard(); s.data.flag(Team.ANYONE, false); return true; },
                s.wait(4),
                () -> { s.sunborn.setPos(near); return true; },
                s.wait(3),
                () -> { h.assertTrue(Ship.off(s.run, s.sunborn.position()) > Ship.KEEP - .1, "The switch is off till somebody turns it on"); s.data.flag(Team.ANYONE, true); return true; },
                s.wait(3),
                () -> { s.sunborn.setPos(near); return true; },
                s.wait(3),
                () -> { h.assertTrue(Ship.off(s.run, s.sunborn.position()) < 11, "Then the wall is open to whoever is there: " + QuestWalls.SHIP.describe(s.server)); return true; }));
    }

    /** Shut, the dark turns people and things round; Tomas gets his name back and draws it aside; and then it is only a way in. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.tomas", timeoutTicks = 12000)
    public static void theDarkTurnsThemRoundUntilTomasHoldsItAside(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.TRACKER);
        List<BlockPos> floor = new ArrayList<>();
        for (int x = -12; x <= 8; x++) for (int z = 0; z <= 22; z++) {
            BlockPos at = s.run.world(x, 2, z);
            if (s.run.level.getBlockState(at).isAir() && Sealed.at(s.run.level, at) == null) { s.run.level.setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS); floor.add(at); }
        }
        // (Somebody who came along: the story isn't theirs, however near him they stand.)
        ServerPlayer visitor = s.one(NewPowers.SUNBORN, 16);
        s.after = () -> { visitor.discard(); floor.forEach(at -> s.run.level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)); };
        Vec3 in = s.run.world(11, 3, 11.5);
        ItemEntity[] thrown = {null};
        EndbornEntity[] he = {null};
        s.play(h, List.of(
                s.wait(4),
                () -> { for (ServerPlayer p : s.both()) p.setPos(s.run.world(-9.0, 3.0, p == s.aurora ? 10.0 : 13.0)); return true; },
                s.wait(3),
                () -> {
                    h.assertTrue(Ship.shut(s.server), "The dark hangs");
                    s.sunborn.setPos(in);
                    thrown[0] = new ItemEntity(s.run.level, s.run.world(9.0, 5.0, 11.5).x, s.run.world(9.0, 5.0, 11.5).y, s.run.world(9.0, 5.0, 11.5).z, new ItemStack(Items.STICK));
                    s.run.level.addFreshEntity(thrown[0]);
                    return true;
                },
                s.wait(3),
                () -> {
                    h.assertTrue(s.run.room(s.sunborn.position()) != FreighterGeometry.FOREPEAK || s.sunborn.getX() < s.run.corner.getX() + DARK_X, "In at the dark and out of it again: " + s.sunborn.position());
                    h.assertTrue(thrown[0].getX() < s.run.corner.getX() + DARK_X, "and so is what is thrown at it: " + thrown[0].position());
                    thrown[0].discard();
                    return true;
                },
                () -> Ship.tomas() != null,
                () -> {
                    he[0] = Ship.tomas();
                    h.assertTrue(he[0].act() == EndbornEntity.Act.SIT && Reborn.at(s.server, Beat.TRACKER) || Reborn.at(s.server, Beat.SHIP), "He sits by it");
                    var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(s.run.level);
                    golem.setPos(he[0].position().add(2, 0, 0));
                    golem.setTarget(he[0]);
                    he[0].hurt(s.run.level.damageSources().mobAttack(golem), 9);
                    h.assertTrue(golem.getTarget() == null && !he[0].leaving(), "No golem, guard or policeman goes for him, and a stray blow doesn't move him");
                    visitor.setPos(he[0].position().add(-1, 0, 0));
                    for (ServerPlayer p : s.both()) p.setPos(he[0].position().add(-2, 0, p == s.aurora ? .8 : -.8));
                    return true;
                },
                () -> Dialogue.of(s.aurora) != null,
                () -> { h.assertTrue(Reborn.at(s.server, Beat.SHIP) && Dialogue.of(s.aurora) == Dialogue.of(s.sunborn), "He speaks first, to both of them"); return true; },
                () -> { s.answer("It says Tomas", "[Turn his collar", "Will you open it", "Who are you?"); return Ship.named(s.server); },
                () -> { s.answer("Will you open it"); return Dialogue.of(s.aurora) == null; },
                () -> !Ship.shut(s.server),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.ABOARD) && s.both().stream().allMatch(p -> s.data.did(Deed.NAME, p.getUUID())), "Open, and his name counts for them both");
                    s.sunborn.setPos(in);
                    return true;
                },
                s.wait(3),
                () -> { h.assertTrue(s.run.room(s.sunborn.position()) == FreighterGeometry.FOREPEAK && s.sunborn.position().distanceTo(in) < .5, "It is only a way in now: " + s.sunborn.position()); return true; },
                () -> Ship.tomas() != null && Ship.tomas().act() == EndbornEntity.Act.SIT,
                () -> { h.assertTrue(Ship.tomas() == he[0], "and he goes back and sits down"); return true; }));
    }

    /** Her last hold: the film first, then the fight with what the two of them can do in it, then three men out of the glass, and Noonday. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.hold", timeoutTicks = 12000)
    public static void lilyIsTakenAndThreeMenComeOut(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.ABOARD);
        Run run = s.run;
        FreighterGameTests.skipTo(run, FreighterGeometry.AFTER);
        for (ServerPlayer p : s.both()) { PlayerProgressionService.setPowerLevel(p, 1); s.to(p, run.world(60.5, 3, p == s.aurora ? 11 : 12.5)); }
        NavigatorEntity[] her = {null};
        Vec3[] stood = new Vec3[2];
        s.play(h, List.of(
                s.wait(4),
                () -> { h.assertTrue(TrueBlue.match(s.aurora, s.sunborn) == null, "Nobody has shown them that yet"); for (ServerPlayer p : s.both()) s.to(p, mark(run, p == s.aurora ? 0 : 1)); return true; },
                () -> ColdRoom.playing(),
                () -> {
                    her[0] = FreighterGameTests.keeper(run);
                    h.assertTrue(her[0] != null && her[0].waiting(), "The Navigator is at her wheel, and waits");
                    h.assertTrue(pods(run) == PODS, "Twelve of them along the walls: " + pods(run));
                    h.assertTrue(lily(run) == 1 && ColdRoom.watching(s.aurora) && ColdRoom.watching(s.sunborn), "Lily is behind one of them, and they both see it");
                    float was = her[0].getHealth();
                    her[0].hurt(her[0].damageSources().playerAttack(s.aurora), 40);
                    h.assertTrue(her[0].getHealth() == was, "Nothing touches her till then");
                    return true;
                },
                // The film draws her lamp rolling all the way to where it stops: with the real one there already, there were two.
                () -> { h.assertTrue(!ColdRoom.playing() || lamps(run) == 0, "Her real lamp doesn't lie there before the film's has got there: " + ColdRoom.describe()); return !ColdRoom.playing(); },
                () -> {
                    h.assertTrue(lamps(run) == 1, "and then it does, once: " + lamps(run));
                    h.assertTrue(ColdRoom.taken(s.server) && lily(run) == 0 && !her[0].waiting(), "Lily is gone, and the Navigator is on them");
                    h.assertTrue(run.level.getBlockState(pod(run, HERS)).getValue(CryoChamberBlock.OPEN), "Her glass is open, with nobody behind it");
                    h.assertTrue(TrackerItem.bag(s.server) == null, "Folded away, she can't be heard");
                    // What she is afraid of: every coil at once, and a long reel, and never her end.
                    h.assertTrue(TrueBlue.match(s.aurora, s.sunborn) != null, "In here the two of them can, at any level");
                    for (CoilEntity c : her[0].coils()) h.assertTrue(c.lit(), "Four coils");
                    her[0].trueBlue(s.aurora, s.sunborn);
                    h.assertTrue(her[0].coilsLit() == 0 && her[0].reeling(), "True Blue bursts them all");
                    her[0].setHealth(3);
                    her[0].hurt(her[0].damageSources().playerAttack(s.aurora), 60);
                    h.assertTrue(her[0].getHealth() >= 1 && her[0].act() != EndbornEntity.Act.DYING, "but it isn't what ends her");
                    return true;
                },
                s.wait(12),
                () -> { her[0].hurt(run.level.damageSources().genericKill(), 1); return true; },
                () -> Reborn.at(s.server, Beat.GLASS),
                () -> {
                    h.assertTrue(TrueBlue.match(s.aurora, s.sunborn) != null || !Reborn.did(s.aurora, Deed.NAVIGATOR), "and it is theirs to keep");
                    s.at(s.aurora, 0);
                    s.at(s.sunborn, 1);
                    touch(s.aurora, pod(run, 0));
                    return true;
                },
                s.wait(HANDS_ON / 2),
                () -> { h.assertTrue(ColdRoom.freed(s.data) == 0, "Not at once"); return true; },
                () -> ColdRoom.freed(s.data) == 1,
                () -> {
                    h.assertTrue(run.level.getBlockState(pod(run, 0)).getValue(CryoChamberBlock.OPEN) && men(run) == 1, "Hands on the glass, and a man falls out of it");
                    ColdRoom.power(s.sunborn);
                    ColdRoom.power(s.sunborn);
                    h.assertTrue(ColdRoom.freed(s.data) == 2 && men(run) == 2, "A power does it sooner: " + ColdRoom.freed(s.data));
                    return true;
                },
                // However long they take, there is one left for the last of the three.
                s.wait(GOES_FIRST + GOES_EVERY * 11),
                () -> {
                    List<Integer> left = ColdRoom.left(s.data);
                    h.assertTrue(left.size() == 1 && pods(run) == 4, "The rest have folded away, and the last waits for them: " + left + ", " + pods(run));
                    s.at(s.sunborn, left.getFirst());
                    ColdRoom.power(s.sunborn);
                    ColdRoom.power(s.sunborn);
                    h.assertTrue(ColdRoom.freed(s.data) == FREED, "Three");
                    return true;
                },
                () -> Dialogue.of(s.aurora) != null || Dialogue.of(s.sunborn) != null,
                // Both of them gone while the men are talking: nobody has been told anything, and they say it again.
                () -> { for (int i = 0; i < 2; i++) { stood[i] = s.both().get(i).position(); s.to(s.both().get(i), run.world(-30.5, 3, 11.5 + i)); } return true; },
                s.wait(6),
                () -> {
                    h.assertTrue(Reborn.at(s.server, Beat.GLASS) && Dialogue.of(s.aurora) == null && Dialogue.of(s.sunborn) == null, "Nobody heard it: " + Reborn.beat(s.server));
                    for (int i = 0; i < 2; i++) s.to(s.both().get(i), stood[i]);
                    return true;
                },
                () -> Dialogue.of(s.aurora) != null || Dialogue.of(s.sunborn) != null,
                () -> { s.answer(); return Reborn.at(s.server, Beat.FAR); },
                () -> {
                    h.assertTrue(s.both().stream().mapToInt(p -> p.getInventory().countItem(ModItems.SURVEY_PASS.get())).sum() == 1, "One of them has the pass");
                    h.assertTrue(s.both().stream().allMatch(p -> s.data.did(Deed.GLASS, p.getUUID())), "It counts for them both");
                    var bag = TrackerItem.bag(s.server);
                    h.assertTrue(bag == null || !bag.equals(Dungeons.freighter(s.server)), "The tracker no longer points in here");
                    for (ServerPlayer p : s.both()) p.setPos(run.world(-30.5, 3, 11.5));
                    return true;
                },
                () -> men(run) == 0));
    }

    /** Skipped by everybody, it is off all their screens (which would have gone on to draw her lamp rolling), and the real one lies there. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.skipped", timeoutTicks = 3000)
    public static void skippedByEverybodyItIsOffTheirScreens(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.ABOARD);
        Run run = s.run;
        FreighterGameTests.skipTo(run, FreighterGeometry.AFTER);
        List<GirdersPayload> one = films(s.aurora), other = films(s.sunborn);
        s.play(h, List.of(
                s.wait(4),
                () -> { for (ServerPlayer p : s.both()) s.to(p, mark(run, p == s.aurora ? 0 : 1)); return true; },
                ColdRoom::playing,
                () -> { h.assertTrue(last(one) == GirdersPayload.GLASS && last(other) == GirdersPayload.GLASS, "Both of them see it"); ColdRoom.skipped(s.sunborn); return true; },
                s.wait(20),
                () -> { h.assertTrue(ColdRoom.playing() && last(other) == GirdersPayload.GLASS, "One of them still watches"); ColdRoom.skipped(s.aurora); return true; },
                () -> !ColdRoom.playing(),
                () -> {
                    h.assertTrue(last(one) == GirdersPayload.NONE && last(other) == GirdersPayload.NONE, "Off both their screens: " + last(one) + ", " + last(other));
                    h.assertTrue(ColdRoom.taken(s.server) && lamps(run) == 1, "and her lamp lies there: " + lamps(run));
                    return true;
                }));
    }

    /** Shown again by the console where her lamp still lies, the film has only its own, and the real one is back after it; and the story can be moved in the middle of one. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.shown", timeoutTicks = 3000)
    public static void aShowingHasOneLamp(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.GLASS);
        Run run = s.run;
        FreighterGameTests.skipTo(run, FreighterGeometry.AFTER + 1);
        s.data.flag("ship:taken", true);
        ColdRoom.Showing[] shown = {null};
        int[] t = {0};
        s.play(h, List.of(
                () -> lamps(run) == 1,
                () -> {
                    s.data.beat = Beat.FAR;
                    shown[0] = new ColdRoom.Showing();
                    h.assertTrue(shown[0].refuses(s.aurora) == null, "It can be shown: " + shown[0].refuses(s.aurora));
                    shown[0].begin(s.aurora);
                    h.assertTrue(ColdRoom.playing(), "and it is");
                    return true;
                },
                () -> { h.assertTrue(lamps(run) == 0, "Only the film's own: " + t[0]); return shown[0].tick(s.aurora, t[0]++); },
                () -> { shown[0].end(s.aurora); h.assertTrue(!ColdRoom.playing() && lamps(run) == 1, "and the real one is back: " + lamps(run)); return true; },
                () -> {
                    shown[0] = new ColdRoom.Showing();
                    shown[0].begin(s.aurora);
                    ColdRoom.to(s.server, Beat.TRACKER);
                    shown[0].end(s.aurora);
                    h.assertTrue(!ColdRoom.playing() && lamps(run) == 0, "Put back to before it, there is none: " + lamps(run));
                    return true;
                }));
    }

    /** One of the men saved with the ship is never read back: the story has him sitting there again if it still needs him. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.stray", timeoutTicks = 40)
    public static void noSurveyManIsLeftStandingInTheShip(GameTestHelper h) {
        for (boolean man : new boolean[] {true, false}) for (boolean disk : new boolean[] {true, false}) {
            CivilianEntity who = CivilianEntity.create(h.getLevel(), CivilianEntity.SURVEY);
            if (man) who.addTag(ColdRoom.MAN);
            var event = new net.neoforged.neoforge.event.entity.EntityJoinLevelEvent(who, h.getLevel(), disk);
            ColdRoom.stray(event);
            h.assertTrue(event.isCanceled() == (man && disk), (man ? "A survey man" : "Anybody else") + (disk ? " from a save" : " let out now") + ": " + event.isCanceled());
        }
        h.succeed();
    }

    /** The console's buttons take her from shut to Noonday, and back to shut with nothing left standing. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.console", timeoutTicks = 2000)
    public static void theConsoleTakesHerThroughAndBack(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.TRACKER);
        FreighterGameTests.skipTo(s.run, FreighterGeometry.AFTER);
        s.play(h, List.of(
                s.wait(4),
                () -> {
                    // (Where he is sitting outside already, the first press has him get up and do it.)
                    String said = RebornAdmin.start(s.server, null, 17);
                    if (!Reborn.at(s.server, Beat.ABOARD)) said = RebornAdmin.start(s.server, null, 17);
                    h.assertTrue(said.contains("open") && Reborn.at(s.server, Beat.ABOARD) && !Ship.shut(s.server), "Open at once: " + said);
                    h.assertTrue(RebornAdmin.start(s.server, null, 18).contains("beaten") && Reborn.at(s.server, Beat.GLASS) && pods(s.run) == PODS, "Beaten, for the story: " + pods(s.run));
                    h.assertTrue(RebornAdmin.start(s.server, null, 18).contains("three survey men") && Reborn.at(s.server, Beat.FAR), "and the men have said it");
                    h.assertTrue(RebornAdmin.start(s.server, s.aurora, 19).contains("pass") && s.aurora.getInventory().countItem(ModItems.SURVEY_PASS.get()) == 1, "Another pass");
                    RebornAdmin.to(s.server, Beat.TRACKER);
                    h.assertTrue(Ship.shut(s.server) && pods(s.run) == 0 && ColdRoom.freed(s.data) == 0 && !ColdRoom.taken(s.server) && men(s.run) == 0, "Back again, nothing of it has happened");
                    return true;
                }));
    }

    /** Told where she is, Guynorman sends them on. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.told", timeoutTicks = 2000)
    public static void guynormanIsToldWhereSheIs(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.FAR);
        StoryActorEntity him = StoryActorEntity.spawn(s.run.level, Role.GUYNORMAN, s.run.world(-30.5, 3, 13.5), 0, "reborn_test");
        TurningData.get(s.server).met.add(s.aurora.getUUID());
        s.after = him::discard;
        s.play(h, List.of(
                s.wait(2),
                () -> { Neighbour.talk(s.aurora, him); h.assertTrue(Dialogue.of(s.aurora) != null, "He is in"); return true; },
                () -> { s.answer("They've taken her to Noonday."); return Reborn.at(s.server, Beat.NOONDAY); },
                () -> { s.answer(); return Dialogue.of(s.aurora) == null; }));
    }

    /** Out of the ship without her, his radio calls the first of them who can answer, once; whoever tells him that way still gets the place marked, and nobody hears about gulls. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.radio", timeoutTicks = 2000)
    public static void heCallsWhenTheyComeOutWithoutHer(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.FAR);
        StoryActorEntity him = StoryActorEntity.spawn(s.run.level, Role.GUYNORMAN, s.run.world(-30.5, 3, 13.5), 0, "reborn_test");
        TurningData.get(s.server).met.add(s.aurora.getUUID());
        s.after = him::discard;
        List<String> said = new ArrayList<>();
        s.play(h, List.of(
                s.wait(2),
                () -> {
                    Vec3 out = s.aurora.position();
                    Vec3 in = ShipGeometry.before(0, 1.3);
                    for (ServerPlayer p : s.both()) s.to(p, s.run.world(in.x, in.y, in.z));
                    RadioCalls.moved(s.server, s.both());
                    h.assertTrue(Dialogue.of(s.aurora) == null && !s.data.flag(RadioCalls.MOVED), "Not while they are still aboard");
                    for (ServerPlayer p : s.both()) s.to(p, out);
                    RadioCalls.moved(s.server, s.both());
                    h.assertTrue(Dialogue.of(s.aurora) != null && Dialogue.of(s.aurora) == Dialogue.of(s.sunborn) && DialogueTestSupport.speaking(Dialogue.of(s.aurora)).contains("/" + com.jayptucker.heroesevolved.story.dialogue.Speech.NO_FACE + "/"), "A voice, to both of them");
                    return true;
                },
                () -> { s.answer("They've moved her."); return Reborn.at(s.server, Beat.NOONDAY); },
                () -> { s.answer(); return Dialogue.of(s.aurora) == null; },
                () -> { RadioCalls.moved(s.server, s.both()); h.assertTrue(Dialogue.of(s.aurora) == null, "He asks once"); Neighbour.talk(s.aurora, him); return Dialogue.of(s.aurora) != null; },
                () -> {
                    said.add(Dialogue.of(s.aurora).line());
                    if (Dialogue.of(s.aurora).asking()) said.addAll(Dialogue.replies(Dialogue.of(s.aurora)));
                    s.answer("Where is Noonday?");
                    return Dialogue.of(s.aurora) == null;
                },
                () -> {
                    h.assertTrue(said.contains("Where is Noonday?") && said.stream().anyMatch(l -> l.startsWith("I ought to come.")), "He marks it for them all the same: " + said);
                    h.assertTrue(said.stream().noneMatch(l -> l.contains("gull") || l.contains("neighbor")), "and has nothing else on his mind: " + said);
                    h.assertTrue(Reborn.at(s.server, Beat.NOONDAY), "The story is where it was: " + Reborn.beat(s.server));
                    // (To somebody who fell as he did, and whom he knows.)
                    NewWorldTestSupport.crossed(s.server, s.aurora.getUUID(), "crossed", NewPowers.AURORA);
                    s.data.flag("peter:met:" + s.aurora.getUUID(), true);
                    String peter = DialogueTestSupport.first(OldPeter.script(s.aurora, him));
                    h.assertTrue(peter.startsWith("Have you found her?"), "Nor has Peter: " + peter);
                    return true;
                }));
    }

    /** Everything Tomas and the three men say fits the box; nobody names what they can't know; and only the men know of Noonday. */
    @GameTest(template = "rewind_empty", batch = "reborn.ship.words", timeoutTicks = 400)
    public static void whatIsSaidAtTheShip(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.SHIP);
        try {
            List<List<String>> all = new ArrayList<>();
            for (Beat beat : new Beat[] {Beat.SHIP, Beat.ABOARD, Beat.GLASS}) for (boolean named : new boolean[] {false, true}) for (boolean spoken : new boolean[] {false, true}) {
                s.data.beat = beat;
                s.data.flag("tomas:named", named);
                s.data.flag(Ship.SPOKEN, spoken);
                all.add(DialogueTestSupport.lines(new Ship.Words(s.server, s.aurora, List.of(s.aurora)).script()));
            }
            List<String> men = DialogueTestSupport.lines(ColdRoom.noonday(s.server, s.aurora));
            all.add(men);
            for (List<String> said : all) for (String l : said) {
                String low = l.toLowerCase(Locale.ROOT);
                h.assertTrue(!l.isBlank() && !l.contains("heroesevolved.") && l.length() <= 330, "(" + l.length() + ") " + l);
                for (String no : List.of("flare", "endborn", "sylar", "sunborn", "aurora", "humanity")) h.assertTrue(!low.contains(no), "Nobody here says " + no + ": " + l);
                h.assertTrue(said == men || !low.contains("noonday"), "Only the men know where that is: " + l);
            }
            h.assertTrue(men.stream().anyMatch(l -> l.contains("Noonday")) && men.stream().filter(l -> l.contains("pass")).count() >= 2, "They say where, and hand over the pass whichever is asked: " + men);
            String half = ColdRoom.half("Jo");
            h.assertTrue(half.startsWith("J") && half.length() == 2 && ColdRoom.half("Dev").startsWith("De"), "As much of a name as she gets out: " + half);
        } finally { s.close(); }
        h.succeed();
    }

    // ------------------------------------------------------------------ helpers

    private static BlockPos pod(Run run, int i) { BlockPos c = podCell(i); return run.world(c.getX(), c.getY(), c.getZ()); }
    private static Vec3 mark(Run run, int i) { Vec3 at = ShipGeometry.mark(i); return run.world(at.x, at.y, at.z); }
    private static int pods(Run run) { int n = 0; for (int i = 0; i < PODS; i++) if (run.level.getBlockState(pod(run, i)).getBlock() instanceof CryoChamberBlock) n++; return n; }
    /** Whether every chunk with a pod in it has read who was in it: until then {@link ColdRoom#keep} leaves that pod for the next second. */
    private static boolean awake(Run run) { for (int i = 0; i < PODS; i++) if (!run.level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pod(run, i)))) return false; return true; }
    private static AABB hold(Run run) { return run.box(FreighterGeometry.AFTER).inflate(2); }
    private static int lily(Run run) { return run.level.getEntitiesOfClass(StoryActorEntity.class, hold(run), a -> a.role() == Role.LILY).size(); }
    private static int men(Run run) { return run.level.getEntitiesOfClass(CivilianEntity.class, hold(run).inflate(60, 4, 4), c -> !c.isNoAi() && c.isAlive()).size(); }
    /** How many lanterns lie about in there. */
    private static int lamps(Run run) { return run.level.getEntitiesOfClass(Prop.Lying.class, hold(run)).size(); }
    /** Every word of a film {@code p} is told from here on. */
    private static List<GirdersPayload> films(ServerPlayer p) {
        List<GirdersPayload> told = new ArrayList<>();
        p.connection = new ServerGamePacketListenerImpl(p.server, p.connection.getConnection(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) { if (packet instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof GirdersPayload film) told.add(film); }
        };
        return told;
    }
    private static int last(List<GirdersPayload> films) { return films.isEmpty() ? -1 : films.getLast().film(); }
    private static void touch(ServerPlayer p, BlockPos pod) {
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pod, new BlockHitResult(Vec3.atCenterOf(pod), Direction.SOUTH, pod, false)));
    }

    /** Whoever has Sunborn drops out of the game while they are in the lighthouse: nobody goes on into it without them, but a floor that has begun goes on. */
    @GameTest(template = "rewind_empty", batch = "reborn.lighthouse.without", timeoutTicks = 600)
    public static void aFloorOfTheLighthouseGoesOnWithoutTheirSunborn(GameTestHelper h) {
        Aboard s = new Aboard(h, Beat.TAKEN);
        s.after = () -> LighthouseGameTests.clean(h);
        Run[] tower = new Run[1];
        ServerPlayer[] here = new ServerPlayer[2];
        Dungeon.Fight[] first = new Dungeon.Fight[1];
        s.play(h, List.of(
                () -> {
                    tower[0] = LighthouseGameTests.stand(h);
                    // (Only the two in the tower are anywhere in the game.)
                    s.both().forEach(ServerPlayer::discard);
                    s.data.flag(Undercroft.UP, true);
                    Vec3 in = Lighthouse.inside(tower[0]).add(2, 0, 0);
                    here[0] = FreighterGameTests.player(tower[0].level, in, NewPowers.AURORA);
                    here[1] = FreighterGameTests.player(tower[0].level, in, NewPowers.SUNBORN);
                    return true;
                },
                () -> tower[0].fight() != null,
                () -> { first[0] = tower[0].fight(); here[1].discard(); return true; },
                s.wait(12),
                () -> {
                    h.assertTrue(tower[0].fight() == first[0] && in(tower[0], here[0]) > 31, "The floor goes on, with them on it: " + in(tower[0], here[0]));
                    Dungeons.stopping(new net.neoforged.neoforge.event.server.ServerStoppingEvent(s.server));
                    return true;
                },
                s.wait(4),
                () -> { h.assertTrue(in(tower[0], here[0]) < 31 && tower[0].fight() == null, "Nothing begun, they wait at the door for them: " + in(tower[0], here[0])); return true; }));
    }

    /** How far into the lighthouse they are: its hall begins at 31, beyond the porch. */
    private static double in(Run tower, ServerPlayer p) { return p.getX() - tower.corner.getX(); }

    /** The two of them by the ship, in a world with the town, at a beat of the story. */
    private static final class Aboard implements AutoCloseable {
        private final GameTestHelper h;
        final MinecraftServer server;
        final RebornData data;
        final CompoundTag before;
        final long clock;
        final FirstTownTestSupport town;
        final Run run;
        final ServerPlayer aurora, sunborn;
        Runnable after = () -> {};
        private boolean closed;

        Aboard(GameTestHelper h, Beat beat) {
            this.h = h;
            server = h.getLevel().getServer();
            data = RebornData.get(server);
            before = data.save(new CompoundTag(), server.registryAccess());
            clock = server.overworld().getDayTime();
            town = new FirstTownTestSupport(h);
            run = FreighterGameTests.stand(h);
            aurora = one(NewPowers.AURORA, 10);
            sunborn = one(NewPowers.SUNBORN, 13);
            data.restart();
            data.closed = true;
            data.cast.put(aurora.getUUID(), "Aurora");
            data.cast.put(sunborn.getUUID(), "Sunborn");
            // (Her wall has been torn already, but where that is what is tested.)
            QuestWalls.SHIP.torn(server, true);
            server.overworld().setDayTime(40 * Days.DAY + 3_000);
            data.beat = beat;
        }
        /** How far from her the Aurora is. */
        double off() { return Ship.off(run, aurora.position()); }
        private ServerPlayer one(ResourceLocation power, double z) {
            ServerPlayer p = FreighterGameTests.player(run.level, run.world(-30.5, 3, z), power);
            // (Not somebody who has only just logged in there.)
            p.tickCount = 100;
            return p;
        }
        List<ServerPlayer> both() { return List.of(aurora, sunborn); }
        /** Somewhere aboard they would have had to fight their way to. */
        void to(ServerPlayer p, Vec3 at) { p.setPos(at); Dungeons.rightly(p, at); }
        /** {@code p} in front of pod {@code i}, looking at the glass. */
        void at(ServerPlayer p, int i) {
            Vec3 at = ShipGeometry.before(i, 1.3);
            p.setPos(run.world(at.x, at.y, at.z));
            p.setYRot(podYaw(i) + 180);
            p.setYHeadRot(podYaw(i) + 180);
            p.setXRot(12);
        }
        /** Says or picks the next thing: the first of {@code wants} that is offered, or whatever comes first. */
        void answer(String... wants) {
            for (ServerPlayer p : both()) {
                Dialogue.Talk talk = Dialogue.of(p);
                if (talk == null || talk.player != p) continue;
                if (!talk.asking()) { Dialogue.advance(p); return; }
                List<String> replies = Dialogue.replies(talk);
                for (String want : wants) for (int i = 0; i < replies.size(); i++) if (replies.get(i).startsWith(want)) { Dialogue.choose(p, i); return; }
                Dialogue.choose(p, 0);
                return;
            }
        }
        BooleanSupplier wait(int ticks) { int[] left = {ticks}; return () -> left[0]-- <= 0; }

        void play(GameTestHelper h, List<BooleanSupplier> steps) {
            int[] at = {0, 0};
            h.onEachTick(() -> {
                if (closed) return;
                try {
                    if (++at[1] > 3_000) throw new net.minecraft.gametest.framework.GameTestAssertException("Step " + at[0] + " never came: " + Reborn.beat(server) + ", " + ColdRoom.describe() + ", " + ColdRoom.glass(run) + ", Tomas " + Ship.tomas() + ", "
                            + aurora.position().subtract(Vec3.atLowerCornerOf(run.corner)) + ", " + sunborn.position().subtract(Vec3.atLowerCornerOf(run.corner)) + ", " + (Dialogue.of(aurora) == null ? "silence" : Dialogue.of(aurora).line()));
                    // (Nobody is put behind the glass in a chunk whose own people haven't been read yet, and a busy machine takes its time over that.)
                    if (at[0] == 0 && !awake(run)) return;
                    if (steps.get(at[0]).getAsBoolean()) { at[0]++; at[1] = 0; }
                    if (at[0] == steps.size()) { close(); h.succeed(); }
                } catch (RuntimeException | Error broken) { close(); throw broken; }
            });
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            after.run();
            Ship.to(server, Beat.TOWN);
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            server.overworld().setDayTime(clock);
            for (ServerPlayer p : both()) { Dialogue.quit(p); TrueBlue.stop(p); TurningData.get(server).met.remove(p.getUUID()); NewWorldTestSupport.forget(server, p.getUUID()); }
            if (Dungeons.run(Freighter.NAME) != null) FreighterGameTests.clean(h);
            town.close();
        }
    }
}
