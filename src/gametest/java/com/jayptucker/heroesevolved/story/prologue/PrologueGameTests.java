package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.bunker.BunkerBuilder;
import com.jayptucker.heroesevolved.story.bunker.BunkerLayout;
import com.jayptucker.heroesevolved.story.bunker.BunkerData;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.bunker.PastBunker;
import com.jayptucker.heroesevolved.story.bunker.PodSleepers;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.city.Apartments;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The Last Day: apartments, the evening, the light, the safe house, Noah's scene, the pods and the hand-off. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PrologueGameTests {
    private PrologueGameTests() {}

    private static ServerPlayer player(GameTestHelper helper, Vec3 pos, String name) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(level, x, y, z, yaw, pitch);
                absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) {
                super.teleportTo(x, y, z);
                absMoveTo(x, y, z, getYRot(), getXRot());
            }
        };
        try {
            Connection connection = player.connection.getConnection();
            if (connection.channel() == null) {
                Field channel = Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                channel.set(connection, new EmbeddedChannel());
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        player.setPos(pos);
        helper.getLevel().addNewPlayer(player);
        PlayerList list = helper.getLevel().getServer().getPlayerList();
        PrologueGameTests.<List<ServerPlayer>>field(list, "players").add(player);
        PrologueGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(player.getUUID(), player);
        return player;
    }

    private static void remove(ServerPlayer player) {
        com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(player);
        PrologueService.logout(player);
        if (CryoChamberService.isInside(player)) CryoChamberService.release(player);
        TimeIntroService.logout(player);
        PlayerList list = player.getServer().getPlayerList();
        PrologueGameTests.<List<ServerPlayer>>field(list, "players").remove(player);
        PrologueGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(player.getUUID());
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object owner, String name) {
        try {
            Field f = PlayerList.class.getDeclaredField(name);
            f.setAccessible(true);
            return (T) f.get(owner);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /**
     * Three new players live the whole day: Guynorman says hello at the market and one of them answers; the light comes
     * while they're inside and the wave as one steps out; the market's front comes down on him and he sends them for
     * Theresa, who is dead up the avenue; Sylar takes one of them on the way back and Peter takes him off them; one digs out
     * the stranger the rubble caught; Peter lifts the stone off Guynorman and opens a breach into the stasis hall, and two
     * carry the stranger and Guynorman through it while the third is pulled through at the last; the cinematic plays and
     * throws them into the walls; the pods.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.wholeDay", timeoutTicks = 4200)
    public static void theLastDayRunsFromApartmentToPod(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        helper.assertTrue(city != null, "The city dimension loads");
        ServerPlayer[] players = new ServerPlayer[3];
        int[] pods = {-1, -1, -1};
        int[] heldAt = {-1};
        // The stranger carried through (the pods take them off the rescue's list).
        com.jayptucker.heroesevolved.story.actor.CivilianEntity[] stranger = {null};
        BlockPos[] window = new BlockPos[1], crumbled = new BlockPos[1], marketDoor = new BlockPos[1];
        boolean[] marketOpen = new boolean[1];
        Runnable cleanup = () -> { for (ServerPlayer p : players) if (p != null) remove(p); };
        Vec3 checkout = com.jayptucker.heroesevolved.time.intro.city.Market.checkout();
        Vec3 beacon = com.jayptucker.heroesevolved.time.intro.city.Market.beacon();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready() && !TimeIntroService.sceneRunning()
                        && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    // Pods claimed by test players long gone are free again, so some are left for Odessa's people.
                    BunkerData.get(server).pods.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
                    Vec3 origin = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
                    players[0] = player(helper, origin, "lastday-runner");
                    players[1] = player(helper, origin.add(2, 0, 0), "lastday-carrier");
                    players[2] = player(helper, origin.add(4, 0, 0), "lastday-straggler");
                    for (ServerPlayer p : players) PrologueService.join(p);
                })
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "The day begins in the apartments: " + PrologueService.phase());
                    Set<Integer> units = new HashSet<>();
                    for (ServerPlayer p : players) {
                        helper.assertTrue(TimeIntroService.isCity(p.level()), "Everyone wakes in Odessa");
                        int unit = -1;
                        for (int i = 0; i < Apartments.UNITS; i++) if (Apartments.inside(i, p.position())) unit = i;
                        helper.assertTrue(unit >= 0, "Everyone wakes in an apartment: " + p.position());
                        units.add(unit);
                        BlockPos door = Apartments.door(unit);
                        helper.assertTrue(city.getBlockState(door).getBlock() instanceof DoorBlock && city.getBlockState(door).getValue(DoorBlock.OPEN),
                                "Apartment doors stand open: everyone comes down to the lobby");
                    }
                    helper.assertTrue(units.size() == 3, "Each player has their own apartment");
                    for (BlockPos front : Apartments.frontDoors())
                        helper.assertTrue(!city.getBlockState(front).getValue(DoorBlock.OPEN), "The street doors stay shut until everyone has met");
                    helper.assertTrue(PrologueService.useBlock(players[0], Apartments.frontDoors().get(0)), "Trying the street door says who we wait for");
                    // One comes down to the lobby; the day waits for the others.
                    Vec3 lobby = Apartments.lobby();
                    players[0].teleportTo(city, lobby.x, lobby.y, lobby.z, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "Coming down isn't saying you're ready");
                    PrologueService.ready(players[0]);
                    PrologueService.ready(players[1]);
                    helper.assertTrue(!PrologueService.chat(players[1], "ready"), "Saying it upstairs doesn't count: everyone meets in the lobby");
                    Vec3 lobby = Apartments.lobby().add(1, 0, 0);
                    players[1].teleportTo(city, lobby.x, lobby.y, lobby.z, 0, 0);
                    players[2].teleportTo(city, lobby.x + 1, lobby.y, lobby.z, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "All in the lobby, one ready: the doors wait for the others");
                    PrologueService.goWithout(players[0]);
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "Nobody may go on without a friend before they've waited for them");
                    helper.assertTrue(PrologueService.chat(players[1], "I'm ready!"), "Typing ready in the lobby counts");
                    PrologueService.ready(players[2]);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("evening"), "Everyone ready in the lobby: the evening begins");
                    for (BlockPos door : Apartments.frontDoors())
                        helper.assertTrue(city.getBlockState(door).getValue(DoorBlock.OPEN), "The street doors open");
                    helper.assertTrue(PrologueService.lightIn() < 0, "Nobody has been to the market yet");
                    helper.assertTrue(PrologueService.family() != null && PrologueService.family().guy != null
                                    && com.jayptucker.heroesevolved.time.intro.city.Market.inside(PrologueService.family().guy.position()),
                            "Guynorman is inside the market, at the end of an aisle: " + PrologueService.family().guy.position());
                    // The market's doors open and shut by hand, logged so the day puts them back.
                    List<BlockPos> doors = com.jayptucker.heroesevolved.time.intro.city.Market.doors(city);
                    helper.assertTrue(!doors.isEmpty(), "The City Market has doors on the street");
                    marketDoor[0] = doors.get(0);
                    marketOpen[0] = city.getBlockState(marketDoor[0]).getValue(DoorBlock.OPEN);
                    helper.assertTrue(PrologueService.useDoor(players[0], marketDoor[0].above()), "A player can work the market's door");
                    helper.assertTrue(city.getBlockState(marketDoor[0]).getValue(DoorBlock.OPEN) != marketOpen[0]
                            && city.getBlockState(marketDoor[0].above()).getValue(DoorBlock.OPEN) != marketOpen[0], "...both halves of it");
                    helper.assertTrue(PrologueService.changedToday(marketDoor[0]), "...and the day remembers how it was");
                    // Everyone steps up to the checkout counter inside, past Guynorman.
                    for (int k = 0; k < players.length; k++) players[k].teleportTo(city, checkout.x + k * 0.7, checkout.y, checkout.z, 0, 0);
                    helper.assertTrue(com.jayptucker.heroesevolved.time.intro.city.Market.arrived(players[0].position()), "The checkout is on the shop floor");
                }))
                .thenIdle(12)
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.greetedAt >= 0, "Guynorman talks with whoever comes up to him");
                    Dialogue.Talk first = Dialogue.with(family.guy);
                    helper.assertTrue(first != null && first.viewers.size() == players.length, "...face to face, everyone in one box");
                    // Together, one of them leads it; if they walk out, it's over for everyone, to be had again.
                    ServerPlayer follower = first.viewers.get(1);
                    helper.assertTrue(!Dialogue.advance(follower), "Only the leader goes on");
                    ServerPlayer leader = first.player;
                    Dialogue.quit(leader);
                    helper.assertTrue(first.over() && first.abandoned() && Dialogue.with(family.guy) == null, "The leader walks out: it's over");
                    for (ServerPlayer p : players) helper.assertTrue(Dialogue.of(p) == null, "...for everyone");
                    helper.assertTrue(!family.talked && !family.asked && family.greetedAt < 0 && family.clickToTalk,
                            "...as if it never began, until someone right-clicks him");
                    helper.assertTrue(PrologueService.talk(follower, family.guy), "A right-click on him starts it over");
                    Dialogue.Talk talk = Dialogue.with(family.guy);
                    helper.assertTrue(talk != null && talk != first && talk.player == follower && !family.clickToTalk
                            && talk.viewers.size() == players.length, "...for all of them, led by whoever clicked");
                    helper.assertTrue(PrologueService.lightIn() < 0, "The light waits for his story");
                    // Clicked through to his question.
                    for (int i = 0; i < 4 && !family.asked; i++) Dialogue.advance(talk.player);
                    helper.assertTrue(family.asked && talk.asking(), "He asks how we are, with replies to pick: " + talk.line());
                    ServerPlayer other = talk.player == players[0] ? players[1] : players[0];
                    PrologueService.reply(other, 3);
                    helper.assertTrue(family.choice < 0, "Only the one he's talking to can answer");
                    PrologueService.reply(talk.player, 2);
                    helper.assertTrue(family.choice == 1 && talk.player.getGameProfile().getName().equals(family.chooser),
                            "...and he answers their reply: " + family.choice);
                    Dialogue.finish(talk.player);
                    helper.assertTrue(family.talked && Dialogue.of(talk.player) == null, "Clicked to the end, the box shuts");
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.family() != null && Dialogue.with(PrologueService.family().guy) != null,
                        "Waiting for him to come over once everyone has their groceries"))
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    Dialogue.Talk talk = Dialogue.with(family.guy);
                    for (int i = 0; i < 4 && family.firesAt < 0; i++) Dialogue.advance(talk.player);
                    helper.assertTrue(family.firesAt >= 0 && talk.line().equals(LastDayFamily.FIREWORKS),
                            "He tells them about the fireworks: " + talk.line());
                    helper.assertTrue(!Dialogue.advance(talk.player), "...and that line can't be clicked past");
                    helper.assertTrue(family.cutOff == com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(LastDayFamily.FIREWORKS)
                                    - LastDayFamily.FLINCH, "The floor shakes as the line's dash is typed: " + family.cutOff);
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.family() != null && PrologueService.family().flinched,
                        "Waiting for the light to cut him off"))
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(PrologueService.phase().equals("light"), "The light: " + PrologueService.phase());
                    Dialogue.Talk talk = Dialogue.with(family.guy);
                    helper.assertTrue(talk != null && talk.line().contains("What was that??"),
                            "The rumble cuts into his story: " + (talk == null ? "no conversation" : talk.line()));
                    helper.assertTrue(!family.outThere(), "He waits to be heard out");
                    Dialogue.finish(talk.player);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> helper.assertTrue(PrologueService.family().outThere(),
                        "Heard out, he makes for the door")))
                // Freshly forced chunks expose their entities at different times: wait for the two entrance guards,
                // seven stair/hall guards, the Bennets, Guynorman and Theresa and the crowd before checking the whole cast.
                .thenWaitUntil(() -> {
                    int actors = city.getEntities(ModEntities.STORY_ACTOR.get(), PrologueService::isScene).size();
                    int crowd = city.getEntities(ModEntities.CIVILIAN.get(), PrologueService::isScene).size();
                    int guards = cast(city).size();
                    String who = city.getEntities(ModEntities.STORY_ACTOR.get(), PrologueService::isScene).stream()
                            .map(e -> ((com.jayptucker.heroesevolved.story.actor.StoryActorEntity) e).role().name())
                            .collect(java.util.stream.Collectors.joining(","));
                    String agents = PrologueService.agents().size() + " spawned, removed: " + PrologueService.agents().stream()
                            .filter(Entity::isRemoved).map(a -> String.valueOf(a.getRemovalReason())).collect(java.util.stream.Collectors.joining(","));
                    helper.assertTrue(actors == 4 && crowd >= TimeIntroService.CROWD_SIZE + PrologueService.EXTRA_CROWD - 4
                                    && guards >= CAST,
                            "Noah, Claire, Guynorman and Theresa are placed (" + actors + " of 4: " + who + "), the guards are at their posts ("
                                    + guards + " of " + CAST + "; " + agents + "), and Odessa's people are on every street (" + crowd + " of "
                                    + (TimeIntroService.CROWD_SIZE + PrologueService.EXTRA_CROWD - 4) + ")");
                })
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("light"), "The light: " + PrologueService.phase());
                    helper.assertTrue(!PrologueService.vaultOpen(city), "The vault stays shut through the wave");
                    helper.assertTrue(PrologueService.victims().size() == 1, "Three players: one person on the sidewalk the rubble will catch");
                    helper.assertTrue(PrologueService.agents().stream().allMatch(a -> !a.holstered().isEmpty() && a.getMainHandItem().isEmpty()),
                            "Until the fight starts, every agent's gun is in its holster");
                    standing(helper, city);
                    PrologueService.skipTo(server, "light", PrologueTimeline.OUT_FROM + 1);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.age() < PrologueTimeline.lookedAt(), "Nobody has stepped out: the day doesn't jump");
                    // One of them steps out of the market to look.
                    Vec3 front = com.jayptucker.heroesevolved.time.intro.city.Market.front();
                    players[0].teleportTo(city, front.x - 2, front.y, front.z, 180, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.age() >= PrologueTimeline.lookedAt(),
                            "Stepping out brings the wave: " + PrologueService.age() + " of " + PrologueTimeline.lookedAt());
                    for (int k = 0; k < players.length; k++) players[k].teleportTo(city, beacon.x + k * 2, beacon.y + 1, beacon.z, 0, 0);
                    helper.assertTrue(glassNear(city, BlockPos.containing(beacon), 30) != null, "There are windows on the market's street");
                    // Past where the wave reaches the players, Guynorman and Theresa, whichever is latest.
                    LastDayFamily family = PrologueService.family();
                    Vec3 pinned = family.pinned, mother = family.mother;
                    PrologueService.skipTo(server, "light", Math.max(PrologueTimeline.hits(beacon.x, beacon.z),
                            Math.max(PrologueTimeline.hits(pinned.x, pinned.z), PrologueTimeline.hits(mother.x, mother.z) + 20)) + 2);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    for (ServerPlayer p : players) {
                        helper.assertTrue(PrologueService.dazed(p) && p.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING,
                                "The wave throws " + p.getGameProfile().getName() + " flat on their back");
                    }
                    helper.assertTrue(PrologueService.windowsBroken() > 0, "The windows it passes burst: " + PrologueService.windowsBroken());
                    window[0] = PrologueService.firstWindow();
                    helper.assertTrue(window[0] != null && city.getBlockState(window[0]).isAir(), "...gone from its frame: " + window[0]);
                    helper.assertTrue(glassNear(city, BlockPos.containing(beacon), 30) != null,
                            "...but only about half of them: glass still stands in the frames round the market");
                    helper.assertTrue(PrologueService.shards() > 0, "Shards of it lie on the ground: " + PrologueService.shards());
                    helper.assertTrue(PrologueService.crumbled() > 0, "Roof edges and facades come loose round them: " + PrologueService.crumbled());
                    crumbled[0] = PrologueService.firstCrumbled();
                    helper.assertTrue(crumbled[0] != null && city.getBlockState(crumbled[0]).isAir(), "...and are gone from the building: " + crumbled[0]);
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.buried && !family.slab.isEmpty(), "The market's front comes down on Guynorman by the door");
                    for (BlockPos stone : family.slabs())
                        helper.assertTrue(!players[1].gameMode.destroyBlock(stone), "Nobody moves the stone on him by hand: " + stone.toShortString());
                    helper.assertTrue(family.theresaDown && family.theresa != null
                                    && family.theresa.pose() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose.DEAD,
                            "Up the avenue, Theresa lies dead under the stone");
                    PrologueService.skipTo(server, "light", PrologueTimeline.hits(beacon.x, beacon.z) + PrologueTimeline.DAZE + 6);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    for (ServerPlayer p : players)
                        helper.assertTrue(!PrologueService.dazed(p) && p.getForcedPose() == null, "They come to and get up: " + p.getGameProfile().getName());
                    helper.assertTrue(PrologueService.strewn() > 0, "What came loose lies in the street: " + PrologueService.strewn());
                    helper.assertTrue(PrologueService.vaultOpen(city), "The sirens: the Company opens the vault at the foot of the stair");
                    helper.assertTrue(PrologueService.family().calling(), "Guynorman calls out from under the slab");
                    PrologueService.skipTo(server, "light", LastDayFight.ACTION + 1);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.agents().stream().allMatch(a -> a.holstered().isEmpty() && !a.getMainHandItem().isEmpty()),
                            "The fight starts: they draw");
                    // The carrier goes to him under the slab.
                    Vec3 by = PrologueService.family().pleaStage();
                    players[1].teleportTo(city, by.x, by.y, by.z, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    Dialogue.Talk talk = Dialogue.with(family.guy);
                    helper.assertTrue(family.pleaded && talk != null, "Face to face under the slab, he talks to them");
                    for (ServerPlayer p : players)
                        helper.assertTrue(Dialogue.of(p) == talk && p.position().distanceTo(family.pleaStage()) < 1.5,
                                "Everyone is brought before him for it, whoever lagged: " + p.getGameProfile().getName() + " " + p.position());
                    for (int i = 0; i < 6 && !talk.asking(); i++) Dialogue.advance(talk.player);
                    helper.assertTrue(talk.asking() && talk.line().contains("Find my wife"), "He begs them to find her: " + talk.line());
                    Dialogue.choose(talk.player, 0);
                    Dialogue.finish(talk.player);
                    helper.assertTrue(family.begged && family.seeking() && Dialogue.of(players[0]) == null, "Sent to find Theresa, the box shuts for all");
                    // The carrier goes up the avenue to her; the others wait by the market.
                    players[1].teleportTo(city, family.mother.x - 1.5, CityGrid.STREET_Y + 1, family.mother.z, -90, 30);
                    players[0].teleportTo(city, beacon.x, beacon.y + 1, beacon.z, 0, 0);
                    players[2].teleportTo(city, beacon.x + 2, beacon.y + 1, beacon.z, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.theresaSeen && Dialogue.of(players[1]) != null, "Whoever comes to Theresa finds her, told in the box");
                    Dialogue.finish(players[1]);
                    helper.assertTrue(family.returning(), "...and it's back to Guynorman, still under the stone");
                    // On the way back, Sylar breaks off the fight for the straggler.
                    PrologueService.skipTo(server, "light", PrologueService.atFight(LastDayFight.ACTION + 40));
                    players[2].teleportTo(city, 4.5, CityGrid.STREET_Y + 1, (family.mother.z + family.pinned.z) / 2, 180, 0);
                    helper.assertTrue(PrologueService.snatch(players[2]), "Sylar can break off mid-fight to take someone");
                    heldAt[0] = PrologueService.fightTime();
                }))
                .thenIdle(LastDayFight.Snatch.YOU + 4)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.snatchState().equals("held"), "He has them: " + PrologueService.snatchState());
                    helper.assertTrue(players[2].getY() > CityGrid.STREET_Y + 2.5, "...lifted off their feet by the throat: " + players[2].getY());
                    helper.assertTrue(PrologueService.fightTime() == heldAt[0], "The fight holds while he has them: "
                            + PrologueService.fightTime() + " of " + heldAt[0]);
                    Dialogue.Talk talk = Dialogue.of(players[2]);
                    helper.assertTrue(talk != null && talk.line().equals("You...") && talk.asking(), "\"You...\", with answers to give");
                    Dialogue.choose(players[2], 0);
                    helper.assertTrue(PrologueService.snatchReply() == 0 && Dialogue.of(players[2]) != null
                            && Dialogue.of(players[2]).line().startsWith("You don't remember me"), "He begins to answer");
                    helper.assertTrue(!Dialogue.advance(players[2]), "...and nobody gets to the end of it");
                }))
                .thenWaitUntil(() -> helper.assertTrue(!PrologueService.snatchState().equals("held"), "Waiting for Peter"))
                .thenExecute(() -> guard(cleanup, () ->
                        helper.assertTrue(Dialogue.of(players[2]) == null, "Peter hits him before he can finish: the box shuts")))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.snatchState().equals("done"), "Waiting for Peter to carry him back"))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.fightTime() > heldAt[0], "...and the fight goes on where it stopped");
                    helper.assertTrue(!PrologueService.snatch(players[1]), "Once a day");
                    PrologueService.skipTo(server, "light", PrologueService.atFight(LastDayFight.pinnedAt(0) + 1));
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.victimStates().equals(List.of("pinned")), "The stone comes down on them: " + PrologueService.victimStates());
                    List<BlockPos> pins = PrologueService.pins(0);
                    helper.assertTrue(!pins.isEmpty(), "...and holds them down");
                    helper.assertTrue(!players[2].gameMode.destroyBlock(new BlockPos(4, CityGrid.STREET_Y, 70)), "Nothing else in the city breaks");
                    for (BlockPos pin : pins) helper.assertTrue(city.getBlockState(pin).is(Blocks.GRAVEL), "Gravel holds them down: " + pin + " " + city.getBlockState(pin));
                    // Too soon to lift them: they're told to dig first, and stay where they are.
                    players[0].setShiftKeyDown(true);
                    var buried = PrologueService.victims().get(0);
                    helper.assertTrue(PrologueService.lift(players[0], buried.position())
                            && !com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(players[0]), "Nobody lifts someone still buried");
                    players[0].setShiftKeyDown(false);
                    dig(helper, city, players[0]);
                }))
                // Gravel heaped above slides down into the hole as it's dug: dig again until it's all off them.
                .thenIdle(10)
                .thenExecute(() -> guard(cleanup, () -> dig(helper, city, players[0])))
                .thenIdle(10)
                .thenExecute(() -> guard(cleanup, () -> dig(helper, city, players[0])))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.victimStates().equals(List.of("free")), "Dug out: free, but they can't stand: " + PrologueService.victimStates());
                    // The runner sneaks and right-clicks the ground beside whoever was under the rubble, from the road side.
                    var victim = PrologueService.victims().get(0);
                    Vec3 from = new Vec3(victim.getX() > 4 ? victim.getX() - 2 : victim.getX() + 2, CityGrid.STREET_Y + 1, victim.getZ());
                    players[0].teleportTo(city, from.x, from.y, from.z, victim.getX() > 4 ? -90 : 90, 40);
                    players[0].setShiftKeyDown(true);
                    helper.assertTrue(PrologueService.lift(players[0], victim.position().add(victim.getX() > 4 ? -1 : 1, 0, 0))
                            && com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(players[0]), "Sneak and right-click beside them: lifted");
                    helper.assertTrue(victim.getPose() == net.minecraft.world.entity.Pose.STANDING
                                    && com.jayptucker.heroesevolved.entity.CarryGeometry.hold(victim) == com.jayptucker.heroesevolved.entity.CarryGeometry.Hold.ARMS,
                            "...in the two-arm carry, as a person is held: " + com.jayptucker.heroesevolved.entity.CarryGeometry.hold(victim));
                    players[0].setShiftKeyDown(false);
                    // The one who found Theresa goes back to Guynorman; the straggler is busy down a side street.
                    Vec3 by = PrologueService.family().pleaStage();
                    players[1].teleportTo(city, by.x, by.y, by.z, 0, 0);
                    players[2].teleportTo(city, -28.5, CityGrid.STREET_Y, 56.5, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(Dialogue.of(players[2]) == null && players[2].position().distanceTo(new Vec3(-28.5, CityGrid.STREET_Y, 56.5)) < 1,
                            "Asking after Theresa doesn't pull in a friend busy elsewhere: " + players[2].position());
                    helper.assertTrue(PrologueService.victimStates().equals(List.of("carried")), "Carried: " + PrologueService.victimStates());
                    walkable(helper, city);
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.told && Dialogue.with(family.guy) != null, "Back at the slab, he asks if they found her");
                    Dialogue.finish(Dialogue.with(family.guy).player);
                    helper.assertTrue(!family.freed && !PrologueService.rescueNow().on(), "Nobody can free him, and Peter is still fighting");
                    // The fight ends; Peter comes for him.
                    PrologueService.skipTo(server, "light", PrologueService.atFight(LastDayFight.LAND + 21));
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFinale.Rescue r = PrologueService.rescueNow();
                    helper.assertTrue(r.on(), "Once the fight is over and someone is with Guynorman, Peter comes");
                    helper.assertTrue(r.entry().distanceTo(PrologueService.family().pinned) < 6, "...and the breach will open by the slab: " + r.entry());
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.sinceLight() - PrologueService.rescueNow().start() >= LastDayFinale.Rescue.TALK + 2,
                        "Waiting for Peter to settle over the stone and talk"))
                .thenExecute(() -> guard(cleanup, () -> {
                    // Settled over the stone, he talks to whoever is with Guynorman; the stone is still on him.
                    Dialogue.Talk talk = Dialogue.of(players[1]);
                    helper.assertTrue(talk != null && talk.line().equals(LastDayFinale.Rescue.LINES[0]),
                            "Peter tells them he's getting the stone off him: " + (talk == null ? null : talk.line()));
                    helper.assertTrue(!PrologueService.family().freed, "...and only does it once he's done talking");
                    // They read on: the box shuts, and he goes straight on to the stone.
                    for (ServerPlayer p : players) if (Dialogue.of(p) != null) Dialogue.finish(p);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> {
                    int u = PrologueService.sinceLight() - PrologueService.rescueNow().start();
                    helper.assertTrue(u >= LastDayFinale.Rescue.TALKED && u < LastDayFinale.Rescue.LIFT,
                            "Everyone read on, so he doesn't hang there in silence: " + u);
                    helper.assertTrue(!PrologueService.family().freed, "...the stone still on Guynorman until his grip takes it");
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.sinceLight() - PrologueService.rescueNow().start() >= LastDayFinale.Rescue.LIFT + 2,
                        "Waiting for Peter's grip on the stone"))
                .thenExecute(() -> guard(cleanup, () -> {
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.freed && family.slabs().isEmpty(), "Peter's power takes the stone off him");
                    for (BlockPos cell : family.slab) helper.assertTrue(city.getBlockState(cell).isAir(), "...every piece of it: " + cell);
                    // He can't walk: lifted.
                    players[1].setShiftKeyDown(true);
                    helper.assertTrue(PrologueService.lift(players[1], family.guy.position()) && family.carrying(players[1]),
                            "Sneak and right-click Guynorman: lifted");
                    players[1].setShiftKeyDown(false);
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.rescueNow().crossable(PrologueService.sinceLight()), "Waiting for the breach to open"))
                .thenExecute(() -> guard(cleanup, () -> {
                    Vec3 e = PrologueService.rescueNow().entry();
                    for (int k = 0; k < 2; k++) players[k].teleportTo(city, e.x + (k - 0.5) * 0.8, e.y, e.z - 1.2, 0, 0);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> {
                    Vec3 e = PrologueService.rescueNow().entry();
                    // Walked through it, each with someone in their arms.
                    for (int k = 0; k < 2; k++) players[k].teleportTo(city, e.x + (k - 0.5) * 0.8, e.y, e.z + 1.2, 0, 0);
                    // The straggler hangs back far down the street.
                    players[2].teleportTo(city, -28.5, CityGrid.STREET_Y, 68.5, 0, 0);
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    BlockPos so = PrologueService.LastDayData.origin();
                    for (int k = 0; k < 2; k++)
                        helper.assertTrue(PrologueService.sheltered(players[k]) && BunkerLayout.Scene.HALL.isInside(players[k].blockPosition().subtract(so)),
                                "Through the breach is the stasis hall: " + players[k].getGameProfile().getName() + " " + players[k].blockPosition().toShortString());
                    LastDayFamily family = PrologueService.family();
                    helper.assertTrue(family.saved && !family.guy.isPassenger() && BunkerLayout.Scene.HALL.isInside(family.guy.blockPosition().subtract(so)),
                            "Guynorman, carried through, is laid in the hall: " + family.guy.blockPosition().toShortString());
                    helper.assertTrue(PrologueService.victimStates().equals(List.of("saved")), "...and so is the stranger: " + PrologueService.victimStates());
                    stranger[0] = PrologueService.victims().get(0);
                    helper.assertTrue(!PrologueService.sheltered(players[2]) && PrologueService.phase().equals("light"),
                            "The straggler is still out there, so the breach stays open");
                    helper.assertTrue(PrologueService.breachViewers() == 3,
                            "Everyone can see through the breach, both ways: " + PrologueService.breachViewers());
                }))
                // The hall's chunks were forced when the day began, but under a full suite's load they can still be waking
                // up here, and rubble dropped into a chunk that isn't entity-ticking hangs where nobody can see it.
                .thenWaitUntil(() -> helper.assertTrue(hallTicking(city), "Waiting for the stasis hall's chunks to tick"))
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(!PrologueService.silenced(players[0].getUUID()), "Before the film they can still talk");
                    PrologueService.skipTo(server, "light", PrologueService.runTicks());
                }))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.sheltered(players[2]), "Time's up: the breach pulls the straggler through");
                    helper.assertTrue(PrologueService.phase().equals("cinematic") && PrologueService.finaleNow().on(),
                            "Everyone through: the cinematic: " + PrologueService.phase());
                    // Nobody talks over it: voice is cut (MindVoice asks silenced), and what they type goes nowhere.
                    for (int k = 0; k < 3; k++)
                        helper.assertTrue(PrologueService.silenced(players[k].getUUID()), "Nobody can talk during the cutscene");
                    var said = new net.neoforged.neoforge.event.ServerChatEvent(players[0], "hello?", net.minecraft.network.chat.Component.literal("hello?"));
                    helper.assertTrue(net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(said).isCanceled(), "Chat is dropped during the cutscene");
                    // Held where they stand: they're watching.
                    Vec3 at = players[0].position();
                    players[0].teleportTo(city, at.x + 3, at.y, at.z, 0, 0);
                    heldAt[0] = (int) Math.round(at.x * 100);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () ->
                        helper.assertTrue(Math.abs(players[0].getX() * 100 - heldAt[0]) < 30, "Nobody walks off during it: " + players[0].getX())))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.sinceLight() - PrologueService.finaleNow().start()
                        >= LastDayFinale.Finale.SHOCK + 45, "Waiting for the shockwave through the breach"))
                .thenExecute(() -> guard(cleanup, () -> {
                    // The blast has come through into the hall: stone down the aisle, and lights out.
                    BlockPos o = PrologueService.LastDayData.origin();
                    int rubble = 0, dark = 0, lit = 0;
                    var hall = BunkerLayout.Scene.HALL;
                    for (BlockPos pos : BlockPos.betweenClosed(o.offset(hall.minX(), hall.minY(), hall.minZ()), o.offset(hall.maxX(), hall.maxY(), hall.maxZ()))) {
                        var state = city.getBlockState(pos);
                        if (state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.GRAVEL) || state.is(Blocks.DEEPSLATE_TILES)) rubble++;
                        // A light the blast put out stands as the bunker's power-out state does (BunkerPower.off).
                        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                                && !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) || state.is(Blocks.SMOOTH_QUARTZ)) dark++;
                        else if (com.jayptucker.heroesevolved.story.bunker.BunkerPower.off(state) != null) lit++;
                    }
                    rubble += city.getEntities(EntityType.FALLING_BLOCK, PrologueService::isScene).size();
                    helper.assertTrue(rubble >= 3, "Rubble comes down from the ceiling when the blast comes through: " + rubble);
                    helper.assertTrue(PrologueService.breachViewers() == 0, "Shut, the breach shows nothing through it any more");
                    helper.assertTrue(dark >= 1, "Some of the hall's lights are out: " + dark + " dark, " + lit + " lit");
                }))
                .thenWaitUntil(() -> helper.assertTrue(PrologueService.phase().equals("pods"), "Waiting for the cinematic to end"))
                .thenIdle(3)
                .thenExecute(() -> guard(cleanup, () -> {
                    int length = PrologueService.sinceLight() - PrologueService.finaleNow().start();
                    helper.assertTrue(length >= LastDayFinale.Finale.LENGTH && length < LastDayFinale.Finale.LENGTH + 10,
                            "The cinematic runs its minute: " + length);
                    BlockPos claire = PrologueService.LastDayData.origin().offset(BunkerLayout.STASIS.podOffset(PrologueService.CLAIRE));
                    helper.assertTrue(city.getBlockState(claire).is(ModBlocks.CRYOCHAMBER.get())
                            && !city.getBlockState(claire).getValue(com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.OPEN),
                            "Claire is in Pod 14 (nobody saw it)");
                    for (int k = 0; k < 3; k++) {
                        helper.assertTrue(!CryoChamberService.isInside(players[k])
                                && players[k].getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING,
                                "Everyone lies out cold where they fell (the pod comes only on waking)");
                        pods[k] = PrologueService.pod(players[k]);
                    }
                    helper.assertTrue(pods[0] >= 0 && pods[1] >= 0 && pods[2] >= 0 && pods[0] != pods[1] && pods[0] != pods[2] && pods[1] != pods[2]
                            && pods[0] != PrologueService.CLAIRE && pods[1] != PrologueService.CLAIRE && pods[2] != PrologueService.CLAIRE, "Each has their own pod");
                    // Guynorman has a pod of his own, shut, with his name on it, kept for the present day.
                    LastDayFamily family = PrologueService.family();
                    int guyPod = family.guyPod;
                    BlockPos po = PrologueService.LastDayData.origin();
                    helper.assertTrue(guyPod >= 0 && guyPod != pods[0] && guyPod != pods[1] && guyPod != pods[2]
                                    && !city.getBlockState(po.offset(BunkerLayout.STASIS.podOffset(guyPod)))
                                    .getValue(com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.OPEN),
                            "Guynorman is sealed in a pod of his own: " + guyPod);
                    helper.assertTrue(family.guy != null && family.guy.pose() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose.SEALED,
                            "...standing in it");
                    helper.assertTrue(BunkerData.get(server).guynorman == guyPod, "...and his pod is kept for the present day: " + BunkerData.get(server).guynorman);
                    helper.assertTrue(players[1].getUUID().equals(family.broughtBy), "...beside whoever carried him in, who is remembered: " + family.broughtBy);
                    // Every other hall pod nobody has a claim on holds one of Odessa's people, sealed; the stranger is one of them.
                    BunkerData claims = BunkerData.get(server);
                    int free = 0;
                    for (int i = 0; i < BunkerLayout.HALL_PODS; i++) {
                        if (!PodSleepers.hallPod(i) || claims.pods.containsValue(i) || i == guyPod) continue;
                        free++;
                        BlockPos base = po.offset(BunkerLayout.STASIS.podOffset(i));
                        helper.assertTrue(PodSleepers.occupied(city, base)
                                        && !city.getBlockState(base).getValue(com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.OPEN),
                                "Pod " + (i + 1) + ", nobody else's, holds one of Odessa's people, sealed in");
                    }
                    helper.assertTrue(free > 0, "Some hall pods were nobody's");
                    helper.assertTrue(stranger[0] != null && stranger[0].isAlive() && stranger[0].getTags().contains(PodSleepers.TAG),
                            "The stranger they carried through is sealed in a pod too");
                    // Three lived the day together: if the Helix Ward was still waiting, one of them was drawn for it, sealed in
                    // its private pod and dosed with a dormant power; the others are in the hall.
                    java.util.UUID ward = PrologueService.ward();
                    if (ward != null) {
                        int sealed = 0;
                        for (int i = 0; i < 3; i++) {
                            boolean drawn = players[i].getUUID().equals(ward);
                            helper.assertTrue((pods[i] == BunkerLayout.LAB_POD) == drawn, "Only the one drawn sleeps in the ward: " + pods[i]);
                            if (drawn) {
                                sealed++;
                                var power = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(players[i]).assignedPower();
                                helper.assertTrue(power.isPresent() && !power.get().getValue().isUnlocked(), "The ward's sleeper carries a dormant power: " + power);
                                helper.assertTrue(BunkerData.get(server).lab.equals(ward) && !BunkerData.get(server).labOpen(), "The ward is theirs for good");
                            }
                        }
                        helper.assertTrue(sealed == 1, "Exactly one of the three is in the ward");
                    }
                    PrologueService.skipTo(server, "pods", PrologueService.PODS_WAKE - 10);
                }))
                .thenIdle(20)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(!PrologueService.running(), "The day is over");
                    for (int i = 0; i < 3; i++)
                        helper.assertTrue(!PrologueService.silenced(players[i].getUUID()), "Awake in the bunker, they can talk again");
                    BunkerData data = BunkerData.get(server);
                    for (int i = 0; i < 3; i++) {
                        helper.assertTrue(players[i].level() == server.overworld(), "103 years later: the bunker under spawn");
                        helper.assertTrue(BunkerService.isAwakening(players[i]), "The usual waking begins");
                        helper.assertTrue(data.pods.get(players[i].getUUID()) == pods[i], "Woken in the pod with the same number");
                        helper.assertTrue(com.jayptucker.heroesevolved.data.LifelongFlags.has(players[i], PrologueService.SLEPT), "Never lives the day twice");
                    }
                    helper.assertTrue(city.getEntities(ModEntities.STORY_ACTOR.get(), e -> true).isEmpty()
                            && city.getEntities(ModEntities.CIVILIAN.get(), PrologueService::isScene).isEmpty(), "The city is cleared for the next");
                    helper.assertTrue(!city.getBlockState(window[0]).isAir(), "Every burst window is put back: " + window[0].toShortString());
                    helper.assertTrue(!city.getBlockState(crumbled[0]).isAir(), "Every piece of the buildings is put back: " + crumbled[0].toShortString());
                    helper.assertTrue(city.getBlockState(marketDoor[0]).getValue(DoorBlock.OPEN) == marketOpen[0],
                            "The market's door is as the city had it: " + marketDoor[0].toShortString());
                    helper.assertTrue(city.getForcedChunks().isEmpty(), "The city's chunks are let go");
                }))
                .thenExecute(cleanup)
                .thenSucceed();
    }

    /** The console's switch for its ending: off, the breach shuts behind the last one through and the pods come next. */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.filmOff", timeoutTicks = 2400)
    public static void withItsCutsceneOffTheDayGoesStraightToThePods(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        helper.assertTrue(city != null, "The city dimension loads");
        var on = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.cutscenes.get(com.jayptucker.heroesevolved.cutscene.Cutscene.LAST_DAY);
        ServerPlayer[] players = new ServerPlayer[1];
        Runnable cleanup = () -> { on.set(true); for (ServerPlayer p : players) if (p != null) remove(p); };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready() && !TimeIntroService.sceneRunning()
                        && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    players[0] = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), "lastday-nofilm");
                    PrologueService.join(players[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    on.set(false);
                    helper.assertTrue(PrologueService.skipTo(server, "finale", 0), "To the end of the day");
                    helper.assertTrue(PrologueService.phase().equals("pods") && !PrologueService.finaleNow().on(), "No film: straight to the pods: " + PrologueService.phase());
                }))
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.pod(players[0]) >= 0 && PrologueService.breachViewers() == 0, "In their own pod, the breach shut");
                    helper.assertTrue(players[0].getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "Out cold, as the film leaves them");
                }))
                .thenExecute(cleanup)
                .thenSucceed();
    }

    /**
     * The admin menu's "To cryopod": pressed in the apartments, the day jumps to the pods (the vault shut, Claire
     * sealed in Pod 14, the player in their own pod), then plays on to the waking in the bunker.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.skipToPod", timeoutTicks = 2400)
    public static void skipToCryopodSealsEveryoneAndPlaysOn(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        helper.assertTrue(city != null, "The city dimension loads");
        ServerPlayer[] players = new ServerPlayer[1];
        Runnable cleanup = () -> { for (ServerPlayer p : players) if (p != null) remove(p); };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready() && !TimeIntroService.sceneRunning()
                        && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    helper.assertTrue(PrologueService.toPods(server) == PrologueService.PodJump.NONE, "Nothing to skip with no day playing");
                    players[0] = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), "lastday-skipper");
                    PrologueService.join(players[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "The day begins in the apartments");
                    helper.assertTrue(PrologueService.podsAhead(), "The menu offers the skip");
                    helper.assertTrue(PrologueService.toPods(server) == PrologueService.PodJump.JUMPED, "The skip jumps the day");
                }))
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("pods"), "Straight to the pods: " + PrologueService.phase());
                    helper.assertTrue(!PrologueService.podsAhead(), "Nothing left to skip");
                    helper.assertTrue(!CryoChamberService.isInside(players[0])
                            && players[0].getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "Out cold, not yet in a pod");
                    helper.assertTrue(PrologueService.pod(players[0]) >= 0 && PrologueService.pod(players[0]) != PrologueService.CLAIRE,
                            "In their own pod: " + PrologueService.pod(players[0]));
                    helper.assertTrue(!PrologueService.vaultOpen(city), "The vault is shut behind them");
                    BlockPos claire = PrologueService.LastDayData.origin().offset(BunkerLayout.STASIS.podOffset(PrologueService.CLAIRE));
                    helper.assertTrue(city.getBlockState(claire).is(ModBlocks.CRYOCHAMBER.get())
                            && !city.getBlockState(claire).getValue(com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.OPEN),
                            "Claire is sealed in Pod 14 too");
                    helper.assertTrue(PrologueService.toPods(server) == PrologueService.PodJump.ALREADY, "A second press does nothing");
                    PrologueService.skipTo(server, "pods", PrologueService.PODS_WAKE - 10);
                }))
                .thenIdle(20)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(!PrologueService.running(), "The day is over");
                    helper.assertTrue(players[0].level() == server.overworld() && BunkerService.isAwakening(players[0]),
                            "103 years later, the usual waking in the bunker");
                    helper.assertTrue(players[0].getForcedPose() == null, "Standing in the pod, not lying where the blast left them");
                    // A knockout's pose left over from the day (Discord, December 2026: a player lay on the bunker floor
                    // after leaving the pod until they logged back in).
                    players[0].setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
                }))
                .thenIdle(110)
                .thenExecute(() -> guard(cleanup, () -> helper.assertTrue(players[0].getForcedPose() == null,
                        "The pod opens and they are on their feet: " + players[0].getForcedPose())))
                .thenExecute(cleanup)
                .thenSucceed();
    }

    /**
     * The way down, step by step: the lobby, the top flight east, the turn, the lower flight west, the landing, through
     * the open vault and into Records. Every place a foot lands is solid underfoot with two blocks of air above.
     */
    private static void walkable(GameTestHelper helper, ServerLevel city) {
        BlockPos o = PrologueService.LastDayData.origin();
        java.util.List<int[]> route = new java.util.ArrayList<>();
        route.add(new int[] {CityGrid.STAIR_X0 - 1, CityGrid.STREET_Y + 1, 110});
        for (int x = CityGrid.STAIR_X0; x <= CityGrid.STAIR_X1; x++) route.add(new int[] {x, CityGrid.STREET_Y - (x - CityGrid.STAIR_X0), 110});
        route.add(new int[] {17, 56, 110});
        route.add(new int[] {17, 56, 106});
        for (int x = 15; x >= 8; x--) route.add(new int[] {x, 48 + (x - 8), 106});
        for (int z = 106; z <= 114; z++) route.add(new int[] {o.getX(), o.getY() + 1, z});
        for (int[] r : route) {
            BlockPos feet = new BlockPos(r[0], r[1], r[2]);
            helper.assertTrue(city.getBlockState(feet).getCollisionShape(city, feet).isEmpty()
                            && city.getBlockState(feet.above()).getCollisionShape(city, feet.above()).isEmpty(),
                    "Room to walk at " + feet.toShortString() + ": " + city.getBlockState(feet) + " / " + city.getBlockState(feet.above()));
            BlockPos under = feet.below();
            helper.assertTrue(!city.getBlockState(under).getCollisionShape(city, under).isEmpty()
                            || !city.getBlockState(feet).getCollisionShape(city, feet).isEmpty(),
                    "Something to stand on at " + under.toShortString() + ": " + city.getBlockState(under));
        }
    }

    /**
     * Fourteen new players at once: twelve apartments, so two are shared, each sharer waking on their own spot with both
     * names on the door. A fifteenth who joins once the doors are open still gets the evening; a sixteenth who joins once
     * the light is up waits for the next day.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.crowd", timeoutTicks = 1200)
    public static void aCrowdSharesApartmentsAndLateComersStillGetTheEvening(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        List<ServerPlayer> players = new java.util.ArrayList<>();
        Runnable cleanup = () -> { players.forEach(PrologueGameTests::remove); players.clear(); };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready() && !TimeIntroService.sceneRunning()
                        && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    Vec3 origin = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
                    for (int i = 0; i < 14; i++) players.add(player(helper, origin, "lastday-crowd-" + i));
                    players.forEach(PrologueService::join);
                })
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("apartment"), "Fourteen wake together: " + PrologueService.phase());
                    Map<Integer, List<ServerPlayer>> homes = new java.util.HashMap<>();
                    Set<BlockPos> spots = new HashSet<>();
                    for (ServerPlayer p : players) {
                        int unit = -1;
                        for (int i = 0; i < Apartments.UNITS; i++) if (Apartments.inside(i, p.position())) unit = i;
                        helper.assertTrue(unit >= 0, p.getGameProfile().getName() + " wakes in an apartment: " + p.position());
                        homes.computeIfAbsent(unit, k -> new java.util.ArrayList<>()).add(p);
                        helper.assertTrue(spots.add(p.blockPosition()), "Nobody wakes on top of anyone else: " + p.blockPosition());
                    }
                    helper.assertTrue(homes.size() == Apartments.UNITS, "Every apartment is lived in: " + homes.size());
                    long shared = homes.values().stream().filter(l -> l.size() == 2).count();
                    helper.assertTrue(shared == 2 && homes.values().stream().allMatch(l -> l.size() <= 2), "Two apartments are shared, none by three");
                    homes.forEach((unit, living) -> {
                        if (living.size() < 2) return;
                        var sign = (net.minecraft.world.level.block.entity.SignBlockEntity) city.getBlockEntity(Apartments.plate(unit));
                        String second = sign.getFrontText().getMessage(2, false).getString(), third = sign.getFrontText().getMessage(3, false).getString();
                        helper.assertTrue(second.equals(living.get(0).getGameProfile().getName()) && third.equals(living.get(1).getGameProfile().getName()),
                                "Both names on the door of " + Apartments.number(unit) + ": " + second + " / " + third);
                    });
                    for (int i = 0; i < players.size(); i++)
                        players.get(i).teleportTo(city, Apartments.X0 + 8.5 + (i % 5) * 1.5, Apartments.Y + 1, Apartments.Z0 + 2.5 + (i / 5) * 2, 0, 0);
                    players.forEach(PrologueService::ready);
                }))
                .thenIdle(2)
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.phase().equals("evening"), "Everyone ready: out into the evening");
                    ServerPlayer late = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5))), "lastday-late");
                    players.add(late);
                    PrologueService.join(late);
                    helper.assertTrue(PrologueService.isMember(late) && TimeIntroService.isCity(late.level()), "A late arrival still gets the evening");
                    int unit = -1;
                    for (int i = 0; i < Apartments.UNITS; i++) if (Apartments.inside(i, late.position())) unit = i;
                    helper.assertTrue(unit >= 0 && city.getBlockState(Apartments.door(unit)).getValue(DoorBlock.OPEN),
                            "...waking in an apartment whose door is already open");
                    PrologueService.skipTo(server, "light", 0);
                    ServerPlayer later = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 2, 7))), "lastday-later");
                    players.add(later);
                    PrologueService.join(later);
                    helper.assertTrue(!PrologueService.isMember(later) && PrologueService.isWaiting(later),
                            "Once the light is up, a newcomer waits for the next Last Day");
                }))
                .thenExecute(cleanup)
                .thenWaitUntil(() -> helper.assertTrue(!PrologueService.running(), "With everyone gone, the day ends"))
                .thenSucceed();
    }

    /**
     * Odessa's people take shelter below: someone handed over at the head of Primatech's stair goes on down it, through
     * the open vault and the corridor, into the stasis hall, and waits there; they never vanish from the street.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.shelter", timeoutTicks = 2000)
    public static void odessasPeopleWalkDownIntoTheHall(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        ServerPlayer[] player = new ServerPlayer[1];
        com.jayptucker.heroesevolved.story.actor.CivilianEntity[] runner = new com.jayptucker.heroesevolved.story.actor.CivilianEntity[1];
        Runnable cleanup = () -> { if (player[0] != null) remove(player[0]); };
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(FractureCity.get(city).ready() && !TimeIntroService.sceneRunning()
                        && !PrologueService.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    player[0] = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), "lastday-watcher");
                    PrologueService.join(player[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> guard(cleanup, () -> {
                    PrologueService.skipTo(server, "light", PrologueTimeline.SHELTER + 1);
                    // Out front of Primatech, out of everyone's way, watching the door.
                    player[0].teleportTo(city, PrologueService.ENTRANCE.x + 6, CityGrid.STREET_Y + 1, PrologueService.ENTRANCE.z - 4, 0, 0);
                }))
                .thenIdle(3)
                .thenWaitUntil(() -> helper.assertTrue(hallTicking(city), "Waiting for the stasis hall's chunks to tick"))
                .thenExecute(() -> guard(cleanup, () -> {
                    helper.assertTrue(PrologueService.vaultOpen(city), "The vault is open");
                    runner[0] = PrologueService.shelterSomeone(city, new Vec3(CityGrid.STAIR_X0 + .5, CityGrid.STREET_Y, CityGrid.STAIR_Z0 + 1.5));
                    helper.assertTrue(runner[0] != null, "Someone reaches the head of the stair");
                }))
                .thenWaitUntil(() -> {
                    helper.assertTrue(runner[0].isAlive(), "They never vanish");
                    helper.assertTrue(PrologueService.gathered() >= 1, "Waiting for them to reach the hall: at " + runner[0].blockPosition().toShortString());
                })
                .thenExecute(() -> guard(cleanup, () -> {
                    BlockPos o = PrologueService.LastDayData.origin();
                    helper.assertTrue(PastBunker.bounds(o).isInside(runner[0].blockPosition()) && runner[0].getZ() > o.getZ() + 20,
                            "Down in the safe house, past the commons: " + runner[0].blockPosition().toShortString());
                }))
                .thenExecute(cleanup)
                .thenWaitUntil(() -> helper.assertTrue(!PrologueService.running(), "With everyone gone, the day ends"))
                .thenExecute(() -> helper.assertTrue(!runner[0].isAlive(), "...and its people go with it"))
                .thenSucceed();
    }

    /** The nine guards, Noah, Claire, Guynorman and Theresa. */
    private static final int CAST = 13;

    private static List<net.minecraft.world.entity.Entity> cast(ServerLevel city) {
        List<net.minecraft.world.entity.Entity> cast = new java.util.ArrayList<>();
        cast.addAll(city.getEntities(ModEntities.COMPANY_AGENT.get(), PrologueService::isScene));
        cast.addAll(city.getEntities(ModEntities.STORY_ACTOR.get(), PrologueService::isScene));
        return cast;
    }

    /** Every chunk of the stasis hall (where the blast's rubble falls) is entity-ticking. */
    private static boolean hallTicking(ServerLevel city) {
        BlockPos o = PrologueService.LastDayData.origin();
        var hall = BunkerLayout.Scene.HALL;
        for (int x = (o.getX() + hall.minX()) >> 4; x <= (o.getX() + hall.maxX()) >> 4; x++)
            for (int z = (o.getZ() + hall.minZ()) >> 4; z <= (o.getZ() + hall.maxZ()) >> 4; z++)
                if (!city.isPositionEntityTicking(new BlockPos(x << 4, o.getY(), z << 4))) return false;
        return true;
    }

    /** Every guard and every Bennet stands on a floor in open air: none in a wall, a desk, a pod or the vault's swing. */
    private static void standing(GameTestHelper helper, ServerLevel city) {
        List<net.minecraft.world.entity.Entity> cast = cast(city);
        helper.assertTrue(cast.size() >= CAST, "The guards, Noah and Claire are all placed: " + cast.size());
        for (var who : cast) {
            String name = who.getName().getString() + " at " + who.blockPosition().toShortString();
            helper.assertTrue(city.noCollision(who, who.getBoundingBox().deflate(1e-3)), name + " stands clear of every block");
            helper.assertTrue(!city.noCollision(who, who.getBoundingBox().move(0, -0.2, 0).deflate(1e-3, 0, 1e-3)), name + " stands on something");
        }
    }

    private static void guard(Runnable cleanup, Runnable step) {
        try { step.run(); } catch (RuntimeException | AssertionError e) { cleanup.run(); throw e; }
    }

    /**
     * Peter and Sylar's fights: the vision's over Kirby Plaza (time/intro/SkyFight) and the Last Day's down the avenue
     * (LastDayFight), every tick in open air and nobody jumping; the vision's throw finding the west tower's face where the
     * script draws it; and the Last Day's four facades real walls, with room on the sidewalks under them for the people
     * the rubble catches.
     */
    /**
     * The film's far shots have a city to show: a watcher in the stasis hall is sent chunks centred far enough toward
     * ground zero that Ted's street is inside their view distance, never so far that the hall round them drops out.
     * And its beats run in order: Ted's cuts inside his shot, each under a surge of white; the hall's slowed shot before
     * Peter rises.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.geometry")
    public static void theFilmSeesTedAndKeepsItsBeats(GameTestHelper helper) {
        net.minecraft.world.level.ChunkPos ted = new net.minecraft.world.level.ChunkPos(BlockPos.containing(com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER));
        BlockPos hall = PrologueService.LastDayData.origin().offset(0, 0, 40);
        net.minecraft.world.level.ChunkPos own = new net.minecraft.world.level.ChunkPos(hall);
        for (int view : new int[] {8, 10, 12, 16, 32}) {
            var center = FilmChunks.toward(own, ted, view);
            double toTed = Math.hypot(center.x - ted.x, center.z - ted.z), toOwn = Math.hypot(center.x - own.x, center.z - own.z);
            int keep = view - FilmChunks.MARGIN;
            helper.assertTrue(toOwn <= keep + 0.75, "At view " + view + " the hall stays in what's sent: " + toOwn);
            if (Math.hypot(own.x - ted.x, own.z - ted.z) <= 2 * keep)
                helper.assertTrue(toTed <= keep + 0.75, "At view " + view + " Ted's street is sent: " + toTed);
            if (Math.hypot(own.x - ted.x, own.z - ted.z) <= keep)
                helper.assertTrue(center.equals(own), "Near enough already, nothing moves");
        }
        helper.assertTrue(Math.hypot(own.x - ted.x, own.z - ted.z) > 10, "The hall really is far from ground zero");
        helper.assertTrue(LastDayFinale.Finale.TED < LastDayFinale.Finale.TED_CLOSE && LastDayFinale.Finale.TED_CLOSE < LastDayFinale.Finale.TED_LOW
                && LastDayFinale.Finale.TED_LOW < LastDayFinale.Finale.DETONATE, "Ted's cuts fall inside his shot");
        helper.assertTrue(LastDayFinale.Finale.DETONATE - LastDayFinale.Finale.TED >= 110, "Ted's shot is about six seconds");
        helper.assertTrue(LastDayFinale.Finale.surge(LastDayFinale.Finale.TED_CLOSE) > 0.99F && LastDayFinale.Finale.surge(LastDayFinale.Finale.TED_LOW) > 0.99F
                && LastDayFinale.Finale.surge(LastDayFinale.Finale.TED + 10) == 0, "Each cut inside it hides under a white surge");
        helper.assertTrue(LastDayFinale.Finale.TED + LastDayFinale.Finale.TED_TALL < LastDayFinale.Finale.TED_CLOSE,
                "He's up on his feet before the close shot of his head");
        helper.assertTrue(LastDayFinale.Finale.TED_OPEN + LastDayFinale.Finale.TED == LastDayFinale.Finale.DETONATE - 4, "Thrown open as he goes");
        helper.assertTrue(LastDayFinale.Finale.PAIR < LastDayFinale.Finale.HALL && LastDayFinale.Finale.HALL < LastDayFinale.Finale.HALL_END
                && LastDayFinale.Finale.HALL_END < LastDayFinale.Finale.RISES && LastDayFinale.Finale.RISES == 700,
                "The hall's shot comes before Peter rises, and he rises where the song has him");
        LastDayFinale.Finale f = new LastDayFinale.Finale(0, new Vec3(4.5, CityGrid.STREET_Y + 1, 60), new Vec3(4.5, 40, 140));
        float mid = (LastDayFinale.Finale.HALL + LastDayFinale.Finale.HALL_END) / 2F;
        helper.assertTrue(f.slowed(mid) > 0.99F, "Time is slowed through the hall's shot");
        Vec3[] cam = f.camera(mid);
        helper.assertTrue(cam != null && cam[0].distanceTo(f.hallSlowCenter()) < LastDayFinale.Finale.HALL_SLOW_REACH,
                "...and its camera stands in the hall's slowed time: " + (cam == null ? null : cam[0]));
        helper.assertTrue(cam[0].z > f.exit().z + 9.5, "...behind every row of watchers");
        helper.succeed();
    }

    /**
     * Who joins a day already under way: anyone while it waits in the apartments; in the evening only with time to live it,
     * counted to the light, which usually comes when Guynorman's story is cut off rather than when the evening's timer
     * runs out; nobody once he has begun that story, or after the light.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.geometry")
    public static void lateJoinersGetAnEvening(GameTestHelper helper) {
        PrologueService.Run run = new PrologueService.Run();
        helper.assertTrue(PrologueService.open(run), "Anyone may join while the day waits in the apartments");
        run.phase = PrologueService.Phase.EVENING;
        run.clock = 0;
        helper.assertTrue(PrologueService.open(run), "Early in the evening, with all of it left, a newcomer joins");
        run.lightAt = PrologueService.LATE_JOIN_TICKS - 20;
        helper.assertTrue(!PrologueService.open(run), "With the light under forty seconds off, they wait for the next day, whatever the timer says");
        run.lightAt = PrologueService.LATE_JOIN_TICKS + 200;
        helper.assertTrue(PrologueService.open(run), "...but with the light well off, they still join");
        run.clock = run.evening - PrologueService.LATE_JOIN_TICKS + 20;
        run.lightAt = -1;
        helper.assertTrue(!PrologueService.open(run), "Late in the evening's own timer, they wait");
        run.phase = PrologueService.Phase.LIGHT;
        run.clock = 0;
        helper.assertTrue(!PrologueService.open(run), "Nobody joins once the light is up");
        helper.succeed();
    }

    /**
     * Peter's rescue gives each thing its own time (the user: it was "too fast paced" and "felt broken"): he comes in over
     * seconds, not a blink; he has arrived before the box opens; each line stays up past its typing long enough to read;
     * the stone comes off only after the box has shut, and comes up slowly; and the breach is open in time.
     */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.geometry")
    public static void peterTakesHisTime(GameTestHelper helper) {
        int typed0 = com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(LastDayFinale.Rescue.LINES[0]);
        int typed1 = com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(LastDayFinale.Rescue.LINES[1]);
        helper.assertTrue(LastDayFinale.Rescue.FLY >= 60, "He takes at least three seconds to come in: " + LastDayFinale.Rescue.FLY);
        helper.assertTrue(LastDayFinale.Rescue.TALK >= LastDayFinale.Rescue.FLY + 8, "He has arrived and settled before the box opens");
        helper.assertTrue(LastDayFinale.Rescue.FIRST >= typed0 + 25 && LastDayFinale.Rescue.SECOND >= typed1 + 40,
                "Each line stays up long enough to read once it's typed: " + LastDayFinale.Rescue.FIRST + "/" + typed0 + ", "
                        + LastDayFinale.Rescue.SECOND + "/" + typed1);
        helper.assertTrue(LastDayFinale.Rescue.LIFT - LastDayFinale.Rescue.WIND > LastDayFinale.Rescue.TALKED,
                "He turns to the stone only once the box has shut");
        helper.assertTrue(LastDayFinale.Rescue.RISEN - LastDayFinale.Rescue.LIFT >= 30, "The stone strains and comes up slowly (it was up in ten ticks)");
        helper.assertTrue(LastDayFinale.Rescue.LIFT < LastDayFinale.Rescue.RISEN && LastDayFinale.Rescue.RISEN < LastDayFinale.Rescue.THROW
                && LastDayFinale.Rescue.THROW < LastDayFinale.Rescue.LAND && LastDayFinale.Rescue.LAND < LastDayFinale.Rescue.OPEN_FROM
                && LastDayFinale.Rescue.OPEN_FROM < LastDayFinale.Rescue.OPEN, "Grip, lift, throw, land, open: in that order");
        helper.assertTrue(PrologueService.RESCUE_LEAD - LastDayFinale.Rescue.OPEN >= 200, "Sent for in time, the breach is open well before time's up");
        // His flight from Ted to the stone: fast, but every step of it can be followed (and swept).
        Vec3 slab = new Vec3(9.5, CityGrid.STREET_Y + 1.5, 51.5);
        LastDayFinale.Rescue r = new LastDayFinale.Rescue(0, LastDayFinale.peterAfterFight(), slab, new Vec3(4.5, CityGrid.STREET_Y + 1, 53.5), Vec3.ZERO);
        double fastest = 0;
        for (int t = 0; t < LastDayFinale.Rescue.FLY + 10; t++) fastest = Math.max(fastest, r.peter(t + 1).distanceTo(r.peter(t)));
        helper.assertTrue(fastest < 3.0, "He never covers more than three blocks a tick: " + fastest);
        helper.assertTrue(r.peter(LastDayFinale.Rescue.FLY).distanceTo(r.peter(LastDayFinale.Rescue.TALK)) < 0.25, "...and is still over the stone when he talks");
        // Moving his clock on when everyone has read on early can't be seen: he's hanging still over the stone.
        helper.assertTrue(r.peter(LastDayFinale.Rescue.TALK + 30).distanceTo(r.peter(LastDayFinale.Rescue.TALKED)) < 0.25
                        && r.peterPose(LastDayFinale.Rescue.TALK + 30) == r.peterPose(LastDayFinale.Rescue.TALKED),
                "Skipping to the box's end doesn't move him");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.geometry")
    public static void theSkyFightHasRoomAndAWallToHit(GameTestHelper helper) {
        ServerLevel city = helper.getLevel().getServer().getLevel(TimeIntroService.DIMENSION);
        FractureCity.rebuild(city, -24, -104, 24, -36);
        var vision = com.jayptucker.heroesevolved.time.intro.SkyFight.VISION;
        Vec3 impact = com.jayptucker.heroesevolved.time.intro.VisionFightAccess.impact(city);
        helper.assertTrue(impact.distanceTo(vision.impactGuess()) < 6,
                "Sylar hits the west tower where the far view draws it: " + impact);
        helper.assertTrue(!city.getBlockState(BlockPos.containing(impact.add(
                vision.centre().subtract(impact).scale(-1).normalize().scale(1.0)))).isAir(),
                "...a real wall just past the impact point");
        Vec3[] last = null;
        for (int t = 0; t <= vision.landAt(); t++) {
            Vec3[] at = com.jayptucker.heroesevolved.time.intro.SkyFight.at(vision, t, impact);
            for (int who = 0; who < 2; who++) {
                if (at[who] == null) continue;
                boolean flinging = who == 1 && t > vision.impactAt() - 4;
                boolean landing = who == 0 && t >= vision.landAt() - 1;
                if (!flinging && !landing) openAir(helper, city, at[who], (who == 0 ? "Peter" : "Sylar") + " (vision), tick " + t);
                if (last != null && last[who] != null)
                    helper.assertTrue(at[who].distanceTo(last[who]) < 4.5, (who == 0 ? "Peter" : "Sylar") + " never jumps, tick " + t);
            }
            last = at;
        }
        // The Last Day's fight comes down the avenue to the market: the city round it must be the one it was drawn for.
        FractureCity.rebuild(city, -24, 0, 24, 70);
        LastDayFight.Facades found = LastDayFight.find(city);
        for (int i = 0; i < 5; i++) {
            Vec3 face = found.get(i);
            double dx = i == 0 || i == 3 ? -0.6 : 0.6;
            helper.assertTrue(!city.getBlockState(BlockPos.containing(face.x + dx, face.y, face.z)).isAir(),
                    "Facade " + i + " is a real wall: " + face);
        }
        Vec3 lastPeter = null, lastSylar = null;
        for (int t = 0; t <= LastDayFight.LAND; t++) {
            Vec3 p = LastDayFight.peter(t, found), s = LastDayFight.sylar(t, found);
            // Peter is smashed into a wall and Sylar into the road: there they are meant to be in what they hit.
            boolean walled = t > LastDayFight.HURLED - 4 && t < LastDayFight.FREED + 6;
            boolean grounded = t > LastDayFight.SMASH + 8 && t < LastDayFight.RISE + 8;
            if (p != null && t < LastDayFight.LAND - 1 && !walled) openAir(helper, city, p, "Peter (Last Day), tick " + t);
            if (s != null && t < LastDayFight.TOWER - 4 && !grounded) openAir(helper, city, s, "Sylar (Last Day), tick " + t);
            if (p != null && lastPeter != null) helper.assertTrue(p.distanceTo(lastPeter) < 8, "Peter never jumps, tick " + t);
            if (s != null && lastSylar != null) helper.assertTrue(s.distanceTo(lastSylar) < 8, "Sylar never jumps, tick " + t);
            lastPeter = p;
            lastSylar = s;
            for (int which = 0; which < 2; which++) {
                Vec3 c = LastDayFight.chunk(which, t, found);
                int hit = which == 0 ? LastDayFight.RUBBLE_EAST : LastDayFight.RUBBLE_WEST;
                if (c != null && t > (which == 0 ? LastDayFight.FLING_1 : LastDayFight.FLING_2) + 1 && t < hit - 1)
                    openAir(helper, city, c, "Chunk " + which + " flies in open air, tick " + t);
            }
        }
        // Sylar's snatch, from each point the fight can be held, for someone anywhere up the avenue: open air all the way.
        for (int start : new int[] {LastDayFight.ACTION + 40, LastDayFight.GRIP - 20, LastDayFight.FREED + 10, LastDayFight.LAND + 30})
            for (double z : new double[] {20.5, 32.5, 44.5}) {
                Vec3 stood = new Vec3(4.5, CityGrid.STREET_Y + 1, z);
                Vec3 hold = LastDayFight.Snatch.findHold(city, stood, LastDayFight.Snatch.sylarAt(start, found));
                LastDayFight.Snatch sn = new LastDayFight.Snatch(start, 0, stood, hold, start + LastDayFight.Snatch.YOU + 40);
                helper.assertTrue(LastDayFight.holdable(start), "The fight can be held at " + start);
                Vec3 lp = null, ls = null;
                for (int t = start; sn.playing(t); t++) {
                    Vec3 p = sn.peter(t, found), s = sn.sylar(t, found);
                    // Once the fight is over he waits on his feet by Ted.
                    if (p != null && p.distanceTo(com.jayptucker.heroesevolved.time.intro.SkyFight.LANDING) > 1.5)
                        openAir(helper, city, p, "Peter (snatch from " + start + ", z " + z + "), tick " + t);
                    if (s != null) openAir(helper, city, s, "Sylar (snatch from " + start + ", z " + z + "), tick " + t);
                    if (p != null && lp != null) helper.assertTrue(p.distanceTo(lp) < 16, "Peter's streak in never jumps, tick " + t);
                    if (s != null && ls != null) helper.assertTrue(s.distanceTo(ls) < 10, "Sylar never jumps, tick " + t);
                    lp = p;
                    ls = s;
                }
            }
        // The crater stays in the road: clear of both sidewalks and of where Theresa lies.
        int mz = LastDayFamily.motherRow(city, 13);
        helper.assertTrue(Math.abs(LastDayFight.CRATER_AT.x - 4) + LastDayFight.CRATER_RADIUS < 4.5
                        && Math.abs(LastDayFight.CRATER_AT.z - mz) > LastDayFight.CRATER_RADIUS + 4,
                "The crater keeps to the road, away from Theresa (row " + mz + ")");
        for (BlockPos cell : List.of(new BlockPos(-2, CityGrid.STREET_Y + 1, mz), new BlockPos(-2, CityGrid.STREET_Y + 1, mz + 1),
                new BlockPos(-1, CityGrid.STREET_Y + 1, mz)))
            helper.assertTrue(city.getBlockState(cell).getCollisionShape(city, cell).isEmpty(), "Room for Theresa at " + cell.toShortString());
        // Room on the sidewalks for everyone the rubble can catch (six, for a group of twelve).
        for (Vec3 spot : LastDayFight.victims(found, 6)) {
            Vec3 at = LastDayRescue.standable(city, spot);
            BlockPos feet = BlockPos.containing(at);
            helper.assertTrue(city.getBlockState(feet).getCollisionShape(city, feet).isEmpty()
                    && !city.getBlockState(feet.below()).getCollisionShape(city, feet.below()).isEmpty(), "Someone can stand at " + at);
        }
        helper.succeed();
    }

    /** Digs whatever gravel is still on the first victim, by hand. */
    private static void dig(GameTestHelper helper, ServerLevel city, ServerPlayer digger) {
        for (BlockPos pin : PrologueService.pins(0))
            if (!city.getBlockState(pin).isAir()) helper.assertTrue(digger.gameMode.destroyBlock(pin), "The gravel on them breaks: " + pin);
    }

    private static void openAir(GameTestHelper helper, ServerLevel city, Vec3 at, String what) {
        BlockPos feet = BlockPos.containing(at), head = feet.above();
        helper.assertTrue(city.getBlockState(feet).getCollisionShape(city, feet).isEmpty()
                && city.getBlockState(head).getCollisionShape(city, head).isEmpty(), what + " in open air: " + feet.toShortString());
    }

    /** A pane of glass within {@code r} blocks of {@code at} at street level, in a building's face. */
    private static BlockPos glassNear(ServerLevel city, BlockPos at, int r) {
        for (int d = 2; d <= r; d++)
            for (int dx = -d; dx <= d; dx++)
                for (int dz = -d; dz <= d; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
                    for (int y = CityGrid.STREET_Y + 1; y <= CityGrid.STREET_Y + 10; y++) {
                        BlockPos pos = new BlockPos(at.getX() + dx, y, at.getZ() + dz);
                        var state = city.getBlockState(pos);
                        if (state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS) || state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)) return pos;
                    }
                }
        return null;
    }

    /** The buildings and rules the day depends on. */
    @GameTest(template = "rewind_empty", batch = "PrologueGameTests.geometry")
    public static void apartmentsShaftAndPodsFit(GameTestHelper helper) {
        ServerLevel city = helper.getLevel().getServer().getLevel(TimeIntroService.DIMENSION);
        Set<BlockPos> doors = new HashSet<>(Apartments.doors());
        helper.assertTrue(doors.size() == Apartments.UNITS, "Twelve apartments, twelve doors");
        for (int i = 0; i < Apartments.UNITS; i++)
            helper.assertTrue(Apartments.inside(i, Apartments.wake(i)), "Apartment " + Apartments.number(i) + " wakes its resident inside it");
        FractureCity.rebuild(city, Apartments.X0 - 2, Apartments.Z0 - 2, Apartments.X0 + Apartments.SIZE + 1, Apartments.Z0 + Apartments.SIZE + 1);
        for (int i = 0; i < Apartments.UNITS; i++) {
            helper.assertTrue(city.getBlockState(Apartments.door(i)).getBlock() instanceof DoorBlock, "Apartment " + i + " has a door");
            for (int seat = 0; seat < 3; seat++) {
                BlockPos wake = BlockPos.containing(Apartments.wake(i, seat));
                helper.assertTrue(Apartments.inside(i, Apartments.wake(i, seat)), "Sharer " + seat + " of " + i + " wakes inside it");
                helper.assertTrue(city.getBlockState(wake).getCollisionShape(city, wake).isEmpty()
                                && city.getBlockState(wake.above()).getCollisionShape(city, wake.above()).isEmpty(),
                        "Room to stand on waking in " + i + " (seat " + seat + "): " + city.getBlockState(wake));
            }
        }
        FractureCity.rebuild(city, CityGrid.STAIR_X0 - 2, CityGrid.STAIR_Z0 - 1, CityGrid.STAIR_X1 + 2, CityGrid.STAIR_Z1 + 2);
        helper.assertTrue(city.getBlockState(new BlockPos(CityGrid.STAIR_X0, CityGrid.STREET_Y - 1, CityGrid.STAIR_Z0)).is(Blocks.POLISHED_DEEPSLATE_STAIRS),
                "Primatech's lobby has the top of the stair");
        helper.assertTrue(city.getBlockState(new BlockPos(CityGrid.STAIR_X1, CityGrid.STREET_Y, CityGrid.STAIR_Z1)).isAir()
                && city.getBlockState(new BlockPos(CityGrid.STAIR_X1, CityGrid.STREET_Y + 1, CityGrid.STAIR_Z1 + 1)).is(Blocks.IRON_BARS),
                "...open to the lobby through a railed slot");
        var stair = com.jayptucker.heroesevolved.structure.Blueprint.load("lastday_stairwell");
        helper.assertTrue(stair.width() == 20 && stair.depth() == 9, "The stairwell blueprint loads");
        BlockPos origin = PrologueService.LastDayData.origin();
        helper.assertTrue(PastBunker.bounds(origin).maxY() < CityGrid.STREET_Y - 1, "The safe house sits below anything the city rebuilds");
        // Pod 14 is Claire's: nobody new is ever assigned to it.
        BunkerData scratch = new BunkerData();
        for (int i = 0; i < 40; i++)
            helper.assertTrue(scratch.pod(UUID.randomUUID(), BunkerBuilder.PODS, PrologueService.CLAIRE) != PrologueService.CLAIRE,
                    "Pod 14 stays Claire's");
        // And Guynorman's, once a Last Day has given him one: nobody new is ever woken in it.
        BunkerData withGuy = new BunkerData();
        withGuy.guynorman(5);
        for (int i = 0; i < 40; i++)
            helper.assertTrue(withGuy.pod(UUID.randomUUID(), BunkerBuilder.PODS, PrologueService.CLAIRE) != 5, "Guynorman's pod stays his");
        helper.succeed();
    }
}
