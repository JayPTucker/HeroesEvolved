package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import com.jayptucker.heroesevolved.vibe.VibeVisions;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.harness.OnFailure;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.intro.TimeIntroVisit;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.players.PlayerList;
import net.minecraft.network.Connection;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.lang.reflect.Field;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WayBackGameTests {
    private static FakePlayer player(GameTestHelper h, String name, BlockPos at, boolean spaceTime) {
        return player(h, name, at, spaceTime, false);
    }

    /** {@code hurts}: a test player that damage reaches (a plain one is invulnerable). */
    private static FakePlayer player(GameTestHelper h, String name, BlockPos at, boolean spaceTime, boolean hurts) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var p = hurts ? new FakePlayer(h.getLevel(), profile) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
        } : new FakePlayer(h.getLevel(), profile);
        p.moveTo(h.absolutePos(at).getBottomCenter(), 180, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        if (spaceTime) {
            var time = ModAbilities.TIME_MANIPULATION_ID;
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(time).unlock(time));
        }
        // (The chapter's title as they land has its own tests: ChapterThreeGameTests.)
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p, com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.THREE);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /**
     * A test player that can cross into Odessa's city: changing worlds sends real packets, so it needs a channel, and it
     * is listed so the vision can find it by id.
     */
    private static FakePlayer crosser(GameTestHelper h, String name, BlockPos at) { return crosser(h, name, at, false); }

    private static FakePlayer crosser(GameTestHelper h, String name, BlockPos at, boolean spaceTime) {
        return crosser(h, name, at, spaceTime, false);
    }

    private static FakePlayer crosser(GameTestHelper h, String name, BlockPos at, boolean spaceTime, boolean hurts) {
        FakePlayer p = player(h, name, at, spaceTime, hurts);
        try {
            Connection connection = p.connection.getConnection();
            if (connection.channel() == null) {
                Field channel = Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                channel.set(connection, new EmbeddedChannel());
            }
            listed(p, true);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        MinecraftServer server = h.getLevel().getServer();
        OnFailure.run(h, () -> {
            WayBackVision.cancel(server);
            FrozenCityGameTests.cleanUp(server, p);
        });
        return p;
    }

    @SuppressWarnings("unchecked")
    private static void listed(ServerPlayer p, boolean on) throws ReflectiveOperationException {
        PlayerList list = p.getServer().getPlayerList();
        Field players = PlayerList.class.getDeclaredField("players"), byId = PlayerList.class.getDeclaredField("playersByUUID");
        players.setAccessible(true);
        byId.setAccessible(true);
        if (on) {
            ((List<ServerPlayer>) players.get(list)).add(p);
            ((Map<UUID, ServerPlayer>) byId.get(list)).put(p.getUUID(), p);
        } else {
            ((List<ServerPlayer>) players.get(list)).remove(p);
            ((Map<UUID, ServerPlayer>) byId.get(list)).remove(p.getUUID());
        }
    }

    private static void unlist(ServerPlayer p) {
        try {
            listed(p, false);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Out of the world and off the server's list: one left listed is "somebody online" for every test after it. */
    private static void remove(FakePlayer... players) {
        for (FakePlayer p : players) {
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            unlist(p);
        }
    }

    private static void guarded(Runnable work, FakePlayer... players) {
        try { work.run(); } catch (RuntimeException | AssertionError error) { remove(players); throw error; }
        remove(players);
    }

    @GameTest(template = "rewind_empty", batch = "wayback.party", timeoutTicks = 40)
    public static void withNoTeamTwoOthersComeAtRandomAndOnATeamOnlyAllies(GameTestHelper h) {
        FakePlayer owner = player(h, "wb-owner", new BlockPos(2, 2, 2), true);
        FakePlayer a = player(h, "wb-a", new BlockPos(4, 2, 2), false);
        FakePlayer b = player(h, "wb-b", new BlockPos(6, 2, 2), false);
        FakePlayer c = player(h, "wb-c", new BlockPos(8, 2, 2), false);
        guarded(() -> {
            List<ServerPlayer> everyone = List.of(owner, a, b, c);
            List<ServerPlayer> random = WayBack.party(owner, everyone, RandomSource.create(7));
            h.assertTrue(random.size() == WayBack.RANDOM_COMPANIONS && !random.contains(owner),
                    "With no team, two others are taken at random, never the owner twice: " + random.size());
            h.assertTrue(WayBack.party(owner, List.of(owner), RandomSource.create(7)).isEmpty(),
                    "Nobody else online: the owner goes alone (there is no minimum)");
            h.assertTrue(WayBack.party(owner, List.of(owner, a), RandomSource.create(7)).equals(List.of(a)),
                    "With one other online, just that one");
            var scoreboard = h.getLevel().getScoreboard();
            var team = scoreboard.addPlayerTeam("wayback_test");
            try {
                scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
                scoreboard.addPlayerToTeam(b.getScoreboardName(), team);
                List<ServerPlayer> allies = WayBack.party(owner, everyone, RandomSource.create(7));
                h.assertTrue(allies.equals(List.of(b)), "On a team, only allies come: " + allies.size());
            } finally {
                scoreboard.removePlayerTeam(team);
            }
        }, owner, a, b, c);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.sword", timeoutTicks = 40)
    public static void onlyTheOwnerOfSpaceTimeWithTheSwordIsTakenFromFreeze(GameTestHelper h) {
        FakePlayer owner = player(h, "wb-sword-owner", new BlockPos(2, 2, 2), true);
        FakePlayer other = player(h, "wb-sword-other", new BlockPos(5, 2, 2), false);
        guarded(() -> {
            h.assertFalse(WayBack.holdsSword(owner), "Nobody starts with the sword");
            h.assertFalse(WayBack.freeze(owner), "Without the sword, Freeze is only Freeze");
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
            h.assertTrue(WayBack.holdsSword(other), "The sword in hand counts");
            h.assertFalse(WayBack.freeze(other), "The sword does nothing for someone without Space-Time");
            owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
            h.assertTrue(WayBack.holdsSword(owner), "In the off hand counts too");
            WayBack.release(owner);
        }, owner, other);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.refused", timeoutTicks = 40)
    public static void aPullThatCantHappenLeavesFreezeAsFreeze(GameTestHelper h) {
        FakePlayer owner = player(h, "wb-refused", new BlockPos(2, 2, 2), true);
        guarded(() -> {
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
            WayBackData.get(h.getLevel().getServer()).reset();
            // In mid-air the pull is refused (QuietMoment.now). Not "the city isn't built": in a full run other
            // tests build it first, and a pull that really began took every test's players along.
            owner.setOnGround(false);
            h.assertFalse(WayBack.freeze(owner), "A pull that can't happen never takes the press");
            h.assertFalse(WayBack.running(), "And nothing was started");
            WayBack.release(owner);
        }, owner);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.data", timeoutTicks = 40)
    public static void theWorldRemembersGoingBackAndWhoOwnsSpaceTime(GameTestHelper h) {
        var data = new WayBackData();
        UUID owner = UUID.randomUUID();
        data.owner(owner, "Hiro");
        data.went();
        data.went();
        data.win();
        var copy = WayBackData.load(data.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(copy.travelled() && copy.trips() == 2, "Trips survive saving");
        h.assertTrue(copy.won(), "So does Sylar being beaten there");
        h.assertTrue(owner.equals(copy.owner()) && "Hiro".equals(copy.ownerName()), "The Space-Time owner survives saving");
        copy.reset();
        h.assertTrue(!copy.travelled() && !copy.won() && copy.trips() == 0 && owner.equals(copy.owner()),
                "A reset forgets the trips, not who owns Space-Time");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.ticket", timeoutTicks = 40)
    public static void aSavedTicketOutsideThePastIsClearedSoNobodyIsStranded(GameTestHelper h) {
        FakePlayer traveller = player(h, "wb-ticket", new BlockPos(3, 2, 3), false);
        guarded(() -> {
            traveller.setData(ModDataAttachments.WAY_BACK_VISIT, TimeIntroVisit.capture(traveller));
            h.assertTrue(WayBack.travelling(traveller), "A saved ticket marks a traveller");
            WayBack.recover(traveller);
            h.assertFalse(traveller.getData(ModDataAttachments.WAY_BACK_VISIT).pending(), "Recovery spends the ticket");
            h.assertFalse(WayBack.travelling(traveller), "And they are home");
            h.assertFalse(WayBack.spare(traveller), "Outside the past, nothing spares them from dying");
        }, traveller);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.admin", timeoutTicks = 40)
    public static void theConsoleCanStartTheTripShowTheVisionAndReset(GameTestHelper h) {
        FakePlayer target = player(h, "wb-admin", new BlockPos(3, 2, 3), true);
        guarded(() -> {
            var entry = AdminEvents.describe(h.getLevel().getServer(), target).stream()
                    .filter(e -> e.id().equals("wayback")).findFirst().orElse(null);
            h.assertTrue(entry != null && entry.story() && entry.starts().equals(List.of("Start trip", "Vibe vision", "Reset", "Next beat",
                            "Slip the grip", "Lose the hold", "Sylar: next phase", "Sylar: stagger", "Sylar: one hit left",
                            "Knock fighters down", "Lift everyone", "Touch Peter", "Sylar: break his guard")), "The way back has its own row with its starts, Sylar's second fight's and Peter's too");
            for (int variant : new int[] {6, 7, 8, 9, 10, 12})
                h.assertTrue(AdminEvents.start(h.getLevel().getServer(), target, "wayback", variant).startsWith("Sylar's second fight isn't running"),
                        "With no fight, the fight's buttons say so (" + variant + ")");
            h.assertTrue(AdminEvents.start(h.getLevel().getServer(), target, "wayback", 4).startsWith("Nobody is holding")
                            && AdminEvents.start(h.getLevel().getServer(), target, "wayback", 5).startsWith("Nobody is holding"),
                    "Slip and lose with nobody holding the moment say so");
            h.assertTrue(AdminEvents.start(h.getLevel().getServer(), target, "wayback", 3).startsWith("Nobody is in the past"),
                    "Next beat with nobody in the past says so");
            String reset = AdminEvents.start(h.getLevel().getServer(), target, "wayback", 2);
            h.assertTrue(reset.startsWith("Reset the way back") && !WayBackData.get(h.getLevel().getServer()).travelled(),
                    "Reset lets the world go back as if for the first time: " + reset);
            h.assertTrue(AdminEvents.cancel(h.getLevel().getServer(), null, "wayback").startsWith("No trip"),
                    "Cancelling with nothing running says so");
            h.assertTrue(WayBack.status(h.getLevel().getServer()).startsWith("No trip"), "Status reads plainly");
        }, target);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.vision", timeoutTicks = 1600)
    public static void theVisionStandsThePartyBeforeSylarAndTheViberWatchesThem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        h.assertTrue(city != null, "The city must load from the datapack");
        FakePlayer[] viber = new FakePlayer[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBackVision.staging(), "Waiting for the city"))
                .thenExecute(() -> {
                    viber[0] = crosser(h, "wb-viber", new BlockPos(3, 2, 3));
                    String refused = WayBackVision.show(viber[0], true);
                    h.assertTrue(refused == null, "The console shows the vision: " + refused);
                    // The city turns away every creature that isn't in a scene; it once turned these away too.
                    List<StoryActorEntity> figures = new ArrayList<>();
                    for (Entity entity : city.getAllEntities())
                        if (entity instanceof StoryActorEntity actor && WayBackVision.isFigure(actor)) figures.add(actor);
                    h.assertTrue(figures.size() == 1, "The viber's own double stands in the city (" + figures.size() + " figures)");
                    double off = figures.getFirst().position().distanceTo(VisionGeometry.sylar());
                    h.assertTrue(off > 2.5 && off < 5, "It stands a few steps in front of Sylar (" + String.format("%.1f", off) + " blocks)");
                })
                .thenIdle(VibeVisions.FLICKER + 3)
                .thenExecute(() -> {
                    h.assertTrue(VibeVisions.watching(viber[0]) && TimeIntroService.isCity(viber[0].level()),
                            "After the flicker the viber watches from inside the city (" + viber[0].level().dimension().location() + ")");
                    WayBackVision.cancel(server);
                    h.assertTrue(!WayBackVision.staging() && city.getEntitiesOfClass(StoryActorEntity.class,
                                    new AABB(VisionGeometry.sylar(), VisionGeometry.sylar()).inflate(8), WayBackVision::isFigure).isEmpty(),
                            "Cancelled, the figures are gone");
                    h.assertTrue(!TimeIntroService.isCity(viber[0].level()) && WayBackVision.seen(viber[0]),
                            "The viber is back in their body and the vision counts as seen");
                    WayBackVision.forget(viber[0]);
                    unlist(viber[0]);
                    remove(viber[0]);
                })
                .thenSucceed();
    }

    /**
     * The frozen moment, beat by beat: the party lands beside the breach, each traveller's past self stands in the hall,
     * the earlier visit walks up to Sylar and reaches for the sword, the touch throws it back, the stab runs and holds;
     * the breach leads into the hall, and a hand on your own past self is answered. Everything is gone once home.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.moment", timeoutTicks = 1200)
    public static void theMomentPlaysTheEarlierVisitAndTheStabAndTheHallHoldsYourPastSelf(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel city = server.getLevel(TimeIntroService.DIMENSION);
        h.assertTrue(city != null, "The city must load from the datapack");
        FakePlayer[] owner = new FakePlayer[1];
        StoryActorEntity[] self = new StoryActorEntity[1];
        net.minecraft.world.phys.Vec3 entry = VisionGeometry.finale().entry();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "wb-moment", new BlockPos(3, 2, 3), true);
                    String refused = WayBack.begin(owner[0], true);
                    h.assertTrue(refused == null, "The console starts the trip: " + refused);
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(TimeIntroService.isCity(p.level()), "The owner is in the past");
                    net.minecraft.world.phys.Vec3 land = WayBackMoment.LANDING;
                    h.assertTrue(WayBackMoment.landing(0).equals(land) && Math.hypot(p.getX() - land.x, p.getZ() - land.z) < 0.5,
                            "Lands at the corner east of the avenue, off the road the earlier visit walks (" + p.position() + ")");
                    h.assertTrue(WayBackDust.depth(p.position()) < -10, "Well clear of the held blast's dust: " + WayBackDust.depth(p.position()));
                    self[0] = WayBackPast.pastSelf(p.getUUID());
                    h.assertTrue(self[0] != null && self[0].isAlive() && WayBackPast.inHall(self[0].position())
                                    && self[0].doubleOf().filter(p.getUUID()::equals).isPresent(),
                            "Their past self stands in the stasis hall, wearing their face");
                    h.assertTrue(WayBackPast.walkers().isEmpty(), "Nobody walks up yet: the party looks round first");
                    // On to the earlier visit: alone on no team, the owner's own earlier self.
                    WayBack.next(server);
                    h.assertTrue(WayBackPast.walkers().size() == 1, "The earlier visit appears: " + WayBackPast.walkers().size());
                    StoryActorEntity walker = WayBackPast.walkers().getFirst();
                    h.assertTrue(walker.position().distanceTo(WayBackMoment.visitFrom(0, 1)) < 1.5,
                            "Up the avenue where the awakening arrived (" + walker.position() + ")");
                    WayBack.next(server);
                    h.assertTrue(walker.position().distanceTo(WayBackMoment.ring(0)) < 0.3 && walker.pose() == StoryActorEntity.Pose.REACH,
                            "At his elbow, reaching for the sword hand (" + walker.position() + ", " + walker.pose() + ")");
                    WayBack.next(server);
                    h.assertTrue(WayBackPast.walkers().isEmpty() && walker.isRemoved(), "At the touch the earlier visit is gone");
                    WayBack.next(server);
                    h.assertTrue(WayBackPast.ticks() > WayBackMoment.LURCH, "The frame lurches: the stab runs");
                    WayBack.next(server);
                    h.assertTrue(WayBackPast.ticks() > WayBackMoment.STABBED && WayBackWake.running(), "Then it holds, past the last beat, and Sylar is waking in it");
                    h.assertTrue(WayBack.next(server).startsWith("Skipped to: Sylar's fight") && WayBack.next(server).startsWith("The moment is already"),
                            "The console skips his film, and there is nothing after it to skip to");
                    h.assertTrue(WayBackMoment.filmTick(WayBackPast.ticks()) == WayBackMoment.STAB_HELD, "The film holds after the thrust");
                    // The breach: a step across the street's mouth is turned back.
                    p.moveTo(entry.x, CityGrid.STREET_Y, entry.z + 0.6, 180, 0);
                })
                .thenIdle(1)
                .thenExecute(() -> owner[0].moveTo(entry.x, CityGrid.STREET_Y, entry.z - 0.6, 180, 0))
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(!WayBackPast.inHall(p.position()) && p.getZ() > entry.z,
                            "The breach shows the hall but turns them back onto the street (" + p.position() + ")");
                    h.assertTrue(WayBackPast.touched(p, self[0]), "A hand on your own past self shakes the frozen city");
                    WayBack.cancel(server);
                    h.assertTrue(!WayBackPast.running() && self[0].isRemoved(), "Home, the moment's people are gone");
                    h.assertTrue(city.getEntitiesOfClass(StoryActorEntity.class, new AABB(VisionGeometry.sylar(), VisionGeometry.sylar()).inflate(40),
                            WayBackPast::isFigure).isEmpty(), "And none is left in the city");
                    h.assertTrue(!TimeIntroService.isCity(p.level()), "The owner is home");
                    unlist(p);
                    remove(p);
                })
                .thenSucceed();
    }

    /** Puts {@code p} beside the breach, on the street's side, near enough to kneel and out of the dust. */
    public static void toTheBreach(ServerPlayer p) {
        net.minecraft.world.phys.Vec3 entry = VisionGeometry.finale().entry();
        double x = entry.x + 2.5, z = entry.z + 3;
        p.moveTo(x, WayBackPast.stand((ServerLevel) p.level(), new net.minecraft.world.phys.Vec3(x, CityGrid.STREET_Y, z)), z, 180, 0);
        p.setOnGround(true);
    }

    /** Skips the moment on past the stab with the console's Next beat, so the owner holds it. */
    private static void toTheHold(MinecraftServer server) {
        while (!WayBack.next(server).startsWith("The moment is already")) { }
        // Sylar picks his moves at random, and his Throw takes a kneeling holder off the ground: these tests are about the hold.
        FrozenCityGameTests.quiet();
    }

    /**
     * After a trip, the owner can go back and try again: told how on coming home, and holding Freeze two seconds with the
     * sword pulls again. A hold that can't pull says why (December 2026: it used to do nothing, silently).
     */
    @GameTest(template = "rewind_empty", batch = "wayback.again", timeoutTicks = 1200)
    public static void afterATripHoldingFreezeWithTheSwordGoesBackAgain(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    // A win outlasts the test that made it (Peter's tests win), and would refuse the sword: start fresh.
                    WayBackData.get(server).reset();
                    owner[0] = crosser(h, "wb-again", new BlockPos(3, 2, 3), true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the first trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    h.assertTrue(WayBackData.get(server).travelled(), "Once gone, the world remembers");
                    WayBack.home(server, WayBack.Ending.LOST);
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running() && WayBack.cityFree(server), "Waiting to be home and the city free"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
                    // Off their feet the hold says why, and nothing starts.
                    p.setOnGround(false);
                    h.assertTrue(WayBack.pullRefused(server, p).equals("wayback.heroesevolved.not_now"), "Off their feet, not now");
                    p.setOnGround(true);
                    h.assertTrue(WayBack.pullRefused(server, p) == null, "On the ground, home, it can pull: " + WayBack.pullRefused(server, p));
                    // Cracked time (Sylar's dying strike, 2.0 part one): closed for good, before anything else is asked.
                    com.jayptucker.heroesevolved.time.TimeCrack.crack(server, java.util.List.of());
                    h.assertTrue("wayback.heroesevolved.cracked".equals(WayBack.pullRefused(server, p)), "Cracked time: the way back is closed");
                    com.jayptucker.heroesevolved.time.TimeCrack.mend(server);
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
                    // The real press, as the keys send it (December 2026: the hold never pulled in play): Shift + the
                    // Freeze key, at a level with Freeze open, through AbilityUseService.
                    com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p, 15);
                    int key = freezeKey(p);
                    h.assertTrue(key > 0, "Freeze is on a key");
                    var result = com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateKey(p, key, true);
                    com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("[wb-again] press on key {}: {}", key, result);
                })
                .thenIdle(WayBack.HOLD_TICKS + 5)
                .thenExecute(() -> {
                    h.assertTrue(WayBack.running(), "Held two seconds, the sword takes them back again");
                    WayBack.cancel(server);
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running(), "Waiting for the trip to end"))
                .thenExecute(() -> {
                    unlist(owner[0]);
                    remove(owner[0]);
                })
                .thenSucceed();
    }

    /** The key Freeze is pressed on: the slow key (Freeze with Shift) or Still World's own, as the loadout has them. */
    static int freezeKey(ServerPlayer p) {
        for (int key = 1; key <= 8; key++) {
            var action = com.jayptucker.heroesevolved.skills.Loadout.onKey(p, ModAbilities.TIME_MANIPULATION_ID, key);
            String path = action == null ? "" : action.definition().id().getPath();
            if (path.equals("time_slow") || path.equals("time_stop")) return key;
        }
        return -1;
    }

    /**
     * Sylar is beaten once a world (December 2026, the user: "once the fight is done and mission is complete, it cannot be
     * done again"): coming home with him beaten is remembered, and a hold of Freeze with the sword then says the moment is
     * finished instead of pulling. The console's reset opens it again.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.won", timeoutTicks = 1200)
    public static void onceSylarIsBeatenTheSwordNeverPullsAgain(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        h.runAtTickTime(1198, () -> { WayBack.cancel(server); WayBackData.get(server).reset(); com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server); });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    // A win outlasts the test that made it (Peter's tests win): start from a world that hasn't.
                    WayBackData.get(server).reset();
                    owner[0] = crosser(h, "wb-won", new BlockPos(3, 2, 3), true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts a trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    h.assertTrue(!WayBackData.get(server).won(), "Not won yet");
                    com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
                    WayBack.home(server, WayBack.Ending.PETER_TAKEN);
                    h.assertTrue(WayBackData.get(server).won(), "Home with Sylar beaten: the world remembers it");
                    var claire = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
                    h.assertTrue(claire.stage() == com.jayptucker.heroesevolved.story.claire.ClaireData.Stage.CALLING
                            && owner[0].getUUID().equals(claire.anchor()), "And Claire's call is on its way, to come beside the owner");
                    h.assertTrue(com.jayptucker.heroesevolved.journal.Objectives.progress(owner[0]).done().contains(com.jayptucker.heroesevolved.journal.Objectives.WAY_BACK),
                            "The Journal marks the way back");
                    com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
                    com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
                    h.assertTrue(WayBack.status(server).contains("Sylar beaten"), "and the console says so: " + WayBack.status(server));
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running() && WayBack.cityFree(server), "Waiting to be home and the city free"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
                    p.setOnGround(true);
                    h.assertTrue("wayback.heroesevolved.done".equals(WayBack.pullRefused(server, p)),
                            "The sword won't pull: " + WayBack.pullRefused(server, p));
                    com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p, 15);
                    com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateKey(p, freezeKey(p), true);
                })
                .thenIdle(WayBack.HOLD_TICKS + 5)
                .thenExecute(() -> {
                    h.assertTrue(!WayBack.running(), "Held two seconds, nothing starts");
                    com.jayptucker.heroesevolved.time.TimeStopService.stop(owner[0]);
                    h.assertTrue(WayBack.reset(server, owner[0]).startsWith("Reset the way back") && !WayBackData.get(server).won(),
                            "The console's reset opens the moment again");
                    unlist(owner[0]);
                    remove(owner[0]);
                })
                .thenSucceed();
    }

    /** A power key pressed in the past, as {@code AbilityUseService} asks: true taken, false refused, null goes on. */
    private static Boolean press(ServerPlayer p, String action) {
        return WayBack.pressInPast(p, power -> {
            var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(power);
            return ability == null ? null : ability.actions().values().stream()
                    .filter(a -> a.definition().id().getPath().equals(action)).findFirst().orElse(null);
        }, false);
    }

    /**
     * A team of three or more goes back three strong or not at all (December 2026, the user): with only the owner of
     * the three online, the sword's pull is refused; a team of two needs only the owner.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.team", timeoutTicks = 400)
    public static void aTeamOfThreeGoesBackThreeStrongOrNotAtAll(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var scoreboard = server.getScoreboard();
        String name = "wb_team_" + h.getLevel().random.nextInt(100000);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    FakePlayer owner = crosser(h, "wb-team", new BlockPos(3, 2, 3), true);
                    var team = scoreboard.addPlayerTeam(name);
                    guarded(() -> {
                        scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
                        scoreboard.addPlayerToTeam("wb-away-1", team);
                        h.assertTrue(WayBack.needed(owner) == 1, "A team of two needs only the owner");
                        scoreboard.addPlayerToTeam("wb-away-2", team);
                        h.assertTrue(WayBack.needed(owner) == WayBack.TEAM_NEEDED, "A team of three needs three");
                        String refused = WayBack.begin(owner, false);
                        h.assertTrue(refused != null && refused.startsWith("A team of 3") && !WayBack.running(),
                                "With only the owner online the pull is refused: " + refused);
                    }, owner);
                    scoreboard.removePlayerTeam(team);
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running(), "Waiting for the trip to end"))
                .thenSucceed();
    }

    private static double bar(ServerPlayer p) { return com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(p); }
    private static double full(ServerPlayer p) { return com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(p); }

    @GameTest(template = "rewind_empty", batch = "wayback.hold", timeoutTicks = 1200)
    public static void atTheStabTheOwnerKneelsAndHoldsAndEveryShareOfTheBarSlipsTheGrip(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        StoryActorEntity[] self = new StoryActorEntity[1];
        double[] mark = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "wb-hold", new BlockPos(3, 2, 3), true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    p.setOnGround(true);
                    self[0] = WayBackPast.pastSelf(p.getUUID());
                    h.assertTrue(!WayBackHold.nearBreach(WayBackMoment.landing(0)) && !WayBackHold.nearBreach(WayBackMoment.landing(4)),
                            "Everyone lands at the corner, a walk from the breach");
                    // They walk up beside where Peter kneels before the stab.
                    toTheBreach(p);
                    h.assertTrue(WayBack.slip(server).startsWith("Nobody"), "Before the stab nobody holds the moment, and the console says so");
                    h.assertTrue(Boolean.FALSE.equals(press(p, "time_blink")), "Before the stab, while the moment only plays, powers rest");
                    h.assertTrue(TimeIntroService.blocksPowers(p) && !WayBack.fighting(p), "and the city's rule rests them too");
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, full(p));
                    toTheHold(server);
                    // Sylar's fight is on: powers work (null: the press goes on as anywhere), but time can't be slowed or stopped.
                    h.assertTrue(com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.running(), "At the stab Sylar's fight begins");
                    h.assertTrue(press(p, "time_blink") == null, "In the fight, powers work");
                    h.assertTrue(!TimeIntroService.blocksPowers(p) && com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p),
                            "and nothing after the press refuses them (December 2026: the city's rule still did)");
                    h.assertTrue(Boolean.FALSE.equals(press(p, "time_slow")), "but time, held already, can't be slowed");
                    h.assertTrue(WayBackHold.running() && WayBackHold.holding(p), "At the stab the Space-Time owner holds the moment");
                    h.assertTrue(WayBackHold.kneeling(), "Down on one knee where they stood, by the breach");
                    h.assertTrue(com.jayptucker.heroesevolved.energy.StaminaDrain.holdsRecovery(p), "Time is held, and so is ordinary recovery");
                    // A tenth of the bar spent (fighting, say; within the first fifth, so the grip holds): kneeling gives
                    // it back at the hold's own pace.
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.spend(p, full(p) / 10);
                    mark[0] = bar(p);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    double gained = bar(p) - mark[0], want = 2 * full(p) / WayBackHold.RECOVER_SECONDS;
                    h.assertTrue(Math.abs(gained - want) < want * 0.15, "Kneeling, the bar refills at the tuned pace (gained "
                            + String.format("%.2f", gained) + " in two seconds, want " + String.format("%.2f", want) + ")");
                    // Up on their feet: a step away, and it drains faster.
                    p.moveTo(p.getX() - 1, p.getY(), p.getZ(), p.getYRot(), 0);
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertTrue(!WayBackHold.kneeling(), "A step stands them up");
                    mark[0] = bar(owner[0]);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    double spent = mark[0] - bar(p), want = 0.5 * full(p) / WayBackHold.STANDING_SECONDS;
                    h.assertTrue(Math.abs(spent - want) < want * 0.25, "Standing drains (spent " + String.format("%.2f", spent)
                            + " in half a second, want " + String.format("%.2f", want) + ")");
                })
                .thenIdle(WayBackHold.KNEEL_AFTER + 2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(WayBackHold.kneeling(), "Still for a moment, they kneel again (on the ground " + p.onGround() + ", swinging " + p.swinging + ", hurt by "
                            + (p.getLastDamageSource() == null ? "nothing" : p.getLastDamageSource().getMsgId()) + ", moving " + p.getDeltaMovement() + ", " + WayBackHold.status() + ")");
                    h.assertTrue(WayBackHold.slips() == 0, "No slip yet");
                    // Hiro's sword makes the bar longer in hand: put away with the bar full, then drawn again, the same
                    // stamina is a smaller share of a longer bar, and nothing was spent.
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, full(p));
                })
                .thenIdle(2)
                .thenExecute(() -> owner[0].setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get())))
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(WayBackHold.slips() == 0, "Drawing the sword is no slip: " + WayBackHold.slips());
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, full(p));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    // The bar falls past its first share: the grip slips.
                    double down = bar(p) - full(p) * (1 - WayBackHold.SLIP_EVERY) + 0.5;
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.spend(p, down);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(WayBackHold.slips() == 1, "Falling past a share of the bar slips the grip: " + WayBackHold.slips());
                    h.assertTrue(WayBackHold.creep(1) == WayBackHold.CREEP_PER_SLIP && WayBackHold.creep(1000) == WayBackHold.CREEP_MAX,
                            "Each slip brings the dust nearer, up to its limit");
                    // A hand on your own past self: a large piece of the grip, at once.
                    mark[0] = bar(p);
                    h.assertTrue(WayBackPast.touched(p, self[0]), "Their own past self");
                    double taken = mark[0] - bar(p), want = WayBackHold.TOUCH_SHARE * full(p);
                    h.assertTrue(Math.abs(taken - want) < 0.5, "A touch takes its share of the bar (" + String.format("%.2f", taken) + ")");
                    h.assertTrue(WayBackHold.slips() == 2, "And the grip slips: " + WayBackHold.slips());
                    h.assertTrue(WayBack.slip(server).startsWith("The grip slipped") && WayBackHold.slips() == 3, "The console slips it too");
                    h.assertTrue(WayBack.status(server).contains("3 slips"), "The status says so: " + WayBack.status(server));
                })
                .thenIdle(3)
                .thenExecute(() -> h.assertTrue(WayBackHold.slips() == 3, "A touch and the console's slip don't count twice: " + WayBackHold.slips()))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    WayBack.cancel(server);
                    h.assertTrue(!WayBackHold.running() && !com.jayptucker.heroesevolved.energy.StaminaDrain.active(p, WayBackHold.DRAIN),
                            "Home, the hold and its drain are over");
                    unlist(p);
                    remove(p);
                })
                .thenSucceed();
    }

    /** The x on the cross street at z 35.5 (west of the avenue) that is {@code depth} blocks into the dust. */
    private static double westInDust(double depth) {
        double r = WayBackDust.edge() - depth, dz = 35.5 - IntroBlast.CENTER.z;
        return IntroBlast.CENTER.x - Math.sqrt(r * r - dz * dz);
    }

    @GameTest(template = "rewind_empty", batch = "wayback.dust", timeoutTicks = 1200)
    public static void theCityIsOpenButTheHeldBlastsDustBurnsAndShovesBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        float[] health = new float[1];
        double[] edge = new double[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "wb-dust", new BlockPos(3, 2, 3), true, true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    try {
                        var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                        grace.setAccessible(true);
                        grace.setInt(p, 0);
                    } catch (ReflectiveOperationException e) {
                        throw new AssertionError(e);
                    }
                    // Anywhere in the city: by the Odessa Arms, far from the breach.
                    p.moveTo(-60.5, CityGrid.STREET_Y, 100.5, 0, 0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(Math.abs(p.getX() + 60.5) < 0.01 && Math.abs(p.getZ() - 100.5) < 0.01, "The city is open: " + p.position());
                    // Past the outskirts, though, they are kept in.
                    p.moveTo(CityGrid.OUTER_MAX + 30.5, CityGrid.STREET_Y, 100.5, 0, 0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(p.getX() <= CityGrid.OUTER_MAX && p.getX() > CityGrid.OUTER_MAX - 2, "Kept to the drawn city: " + p.position());
                    // Up the cross street west of the avenue, a few blocks short of the dust: nothing.
                    double x = westInDust(-3);
                    p.moveTo(x, WayBackPast.stand((ServerLevel) p.level(), new net.minecraft.world.phys.Vec3(x, CityGrid.STREET_Y, 35.5)), 35.5, 0, 0);
                    health[0] = p.getHealth();
                })
                .thenIdle(WayBackDust.EVERY + 2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(WayBackDust.depth(p.position()) < 0 && p.getHealth() == health[0] && !p.isOnFire(),
                            "Short of the dust nothing burns (depth " + String.format("%.2f", WayBackDust.depth(p.position())) + ")");
                    // A block into it.
                    p.moveTo(westInDust(1), p.getY(), 35.5, 0, 0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(p.isOnFire() && p.getHealth() < health[0], "In the dust they catch fire and are seared ("
                            + health[0] + " to " + p.getHealth() + ")");
                    h.assertTrue(p.getDeltaMovement().x < 0, "And the heat shoves them back out, away from ground zero: " + p.getDeltaMovement());
                    // Further in, and they are set back.
                    p.moveTo(westInDust(8), p.getY(), 35.5, 0, 0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    double depth = WayBackDust.depth(p.position());
                    h.assertTrue(depth > 0 && depth <= WayBackDust.DEEPEST + 0.05, "Nobody gets deeper than " + WayBackDust.DEEPEST + " blocks: " + depth);
                    p.clearFire();
                    p.moveTo(westInDust(-3), p.getY(), 35.5, 0, 0);
                    // After the stab, every slip of the grip brings the dust a little nearer, and its burn with it.
                    toTheHold(server);
                    edge[0] = WayBackDust.edge();
                    h.assertTrue(WayBack.slip(server).startsWith("The grip slipped"), "The console slips the grip");
                    h.assertTrue(Math.abs(WayBackDust.edge() - edge[0] - WayBackHold.CREEP_PER_SLIP) < 1e-6,
                            "A slip brings the dust " + WayBackHold.CREEP_PER_SLIP + " nearer: " + (WayBackDust.edge() - edge[0]));
                    // In Sylar's fight the city is as open, and the dust burns as it did.
                    h.assertTrue(com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.running(), "Sylar's fight is on");
                    p.moveTo(westInDust(1), p.getY(), 35.5, 0, 0);
                    health[0] = p.getHealth();
                    p.invulnerableTime = 0; // past the moment of grace after the last sear
                })
                .thenIdle(WayBackDust.EVERY + 2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(p.isOnFire() && p.getHealth() < health[0], "Mid-fight the dust still burns (fire " + p.isOnFire() + ", " + health[0] + " to " + p.getHealth() + ", depth " + WayBackDust.depth(p.position()) + ", at " + p.position() + ")");
                    p.clearFire();
                    p.moveTo(-60.5, CityGrid.STREET_Y, 100.5, 0, 0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(Math.abs(p.getX() + 60.5) < 0.01 && Math.abs(p.getZ() - 100.5) < 0.01,
                            "Mid-fight they can run anywhere in the city: " + p.position());
                    WayBack.cancel(server);
                    h.assertTrue(!TimeIntroService.isCity(p.level()), "Home");
                    unlist(p);
                    remove(p);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.lost", timeoutTicks = 1400)
    public static void whenTheHoldersBodyGivesOutTimeRunsAndEveryoneGoesHome(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "wb-lost", new BlockPos(3, 2, 3), true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    p.setOnGround(true);
                    toTheHold(server);
                    h.assertTrue(WayBackHold.holding(p), "The owner holds the moment");
                    // An empty bar and little left in the body: standing, the hold over-exerts it until it gives out.
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.spend(p, bar(p));
                    p.setHealth(com.jayptucker.heroesevolved.energy.OverexertionService.FLOOR + 1);
                })
                // On their feet, fighting (kneeling refills the bar instead, so only a holder who never stops gives out).
                .thenWaitUntil(() -> {
                    if (!WayBackHold.lost()) owner[0].swinging = true;
                    h.assertTrue(WayBackHold.lost(), "Waiting for the body to give out");
                })
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(com.jayptucker.heroesevolved.energy.OverexertionService.collapsed(p), "The body gave out");
                    h.assertTrue(!WayBackHold.holding(p) && WayBack.running(), "Time runs: the hold is gone, and the dust is still coming");
                    h.assertTrue(WayBack.lose(server).startsWith("Nobody"), "It can't be lost twice");
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running(), "Waiting for everyone to go home"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(!TimeIntroService.isCity(p.level()) && !WayBackHold.running(), "The dust took them home");
                    unlist(p);
                    remove(p);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.killed", timeoutTicks = 1200)
    public static void aKillingBlowOnTheHolderLosesTheHoldButNobodyDies(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "wb-killed", new BlockPos(3, 2, 3), true);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    toTheHold(server);
                    // What the death event asks (a test player can't be hurt): nobody dies in the past.
                    p.setHealth(1);
                    h.assertTrue(WayBack.spare(p) && p.getHealth() >= p.getMaxHealth() / 2, "Nobody dies in the past");
                    h.assertTrue(WayBackHold.lost(), "But a killing blow on the holder loses the hold");
                })
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running(), "Waiting for everyone to go home"))
                .thenExecute(() -> {
                    FakePlayer p = owner[0];
                    h.assertTrue(!TimeIntroService.isCity(p.level()), "Home");
                    unlist(p);
                    remove(p);
                })
                .thenSucceed();
    }
}
