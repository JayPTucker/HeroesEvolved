package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.harness.OnFailure;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackHold;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sylar's second fight, in the frozen city after the stab (docs/time-travel-plan.md, step 5): it begins with the hold, his
 * caps hold, the phases move it up the city, a friend who would die kneels and is lifted, every opening refunds the holder,
 * and the locks (the shell, the line, the wreckage) break him.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FrozenCityGameTests {
    /** Tag: this test player can be hurt. */
    private static final String MORTAL = "heroesevolved_test_mortal";

    /** A test player that can cross into the city (a channel for its packets) and is listed so the trip can find it. */
    public static FakePlayer crosser(GameTestHelper h, String name, BlockPos at, boolean spaceTime) {
        // A fake player shrugs off every hurt and never ticks its spawn protection away; one tagged MORTAL is hurt like anyone.
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return !getTags().contains(MORTAL); }
        };
        p.moveTo(h.absolutePos(at).getBottomCenter(), 180, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        if (spaceTime) {
            var time = ModAbilities.TIME_MANIPULATION_ID;
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(time).unlock(time));
        }
        // (The chapter's title as they land has its own tests: cutscene/ChapterTitles, ChapterThreeGameTests.)
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p, com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.THREE);
        h.getLevel().addNewPlayer(p);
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
        OnFailure.run(h, () -> cleanUp(server, p));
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

    /** Home, unlisted and gone, whatever happened. */
    public static void cleanUp(MinecraftServer server, FakePlayer... players) {
        WayBack.cancel(server);
        // A trip cut off with Sylar beaten is won all the same: Peter comes home, and Claire's call (story/claire) is on its
        // way. Neither may last into a later test, nor may the win, which would refuse the sword.
        com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
        com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
        com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server).reset();
        for (FakePlayer p : players) {
            if (p == null) continue;
            try { listed(p, false); } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    /** Skips the moment on past the stab with the console's Next beat: the owner holds it, and the fight is on. */
    private static void toTheFight(MinecraftServer server) {
        while (!WayBack.next(server).startsWith("The moment is already")) { }
    }

    /** Keeps him from choosing moves of his own, so a test decides what he does. */
    public static void quiet() {
        FrozenCityFight.Fight f = FrozenCityFight.state();
        if (f != null) f.rest = 100_000;
    }

    private static double bar(ServerPlayer p) { return PlayerEnergyService.getStamina(p); }
    private static double full(ServerPlayer p) { return PlayerEnergyService.getMaximumEnergy(p); }

    private static final BossLocks.Key STRONG_SHIELD = new BossLocks.Key(BossLocks.Lock.SHIELD, BossLocks.Role.BREAK,
            BossLocks.Strength.STRONG, BossLocks.Channel.AIMED);

    /** Begins a trip for a Space-Time owner and one friend, and runs it to the fight. */
    public static net.minecraft.gametest.framework.GameTestSequence toTheStab(GameTestHelper h, FakePlayer[] owner, FakePlayer[] friend,
                                                                             String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        // A wait is retried until the timeout: clean up just before it. (A step that fails ends the test: crosser's OnFailure.)
        h.runAtTickTime(timeout - 2, () -> cleanUp(server, owner[0], friend[0]));
        return h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, name + "-owner", new BlockPos(3, 2, 3), true);
                    friend[0] = crosser(h, name + "-friend", new BlockPos(5, 2, 3), false);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    // The holder walks up to the breach before the stab, to kneel there.
                    com.jayptucker.heroesevolved.time.wayback.WayBackGameTests.toTheBreach(owner[0]);
                    PlayerEnergyService.restore(owner[0], full(owner[0]));
                    h.assertTrue(WayBack.travellers(server).contains(friend[0]), "The friend came along");
                    h.assertTrue(!FrozenCityFight.running(), "Before the stab there is no fight");
                    toTheFight(server);
                    quiet();
                });
    }

    @GameTest(template = "rewind_empty", batch = "frozencity.begin", timeoutTicks = 1400)
    public static void atTheStabSylarTurnsOnTheTravellersAndHisCapsHold(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        float[] mark = new float[1];
        toTheStab(h, owner, friend, "fc-begin", 1400)
                    .thenExecute(() -> {
                        SylarEntity s = FrozenCityFight.sylar();
                        h.assertTrue(FrozenCityFight.running() && s != null && s.frozenCity() && FrozenCityFight.phase() == 1,
                                "At the stab the real Sylar turns, in his frozen-city mode, in phase one");
                        h.assertTrue(WayBackHold.holding(owner[0]), "And the owner holds the moment as before");
                        FrozenCityFight.Fight f = FrozenCityFight.state();
                        h.assertTrue(f.bar.getPlayers().contains(owner[0]) && f.bar.getPlayers().contains(friend[0]), "Both see his bar");
                        h.assertTrue(s.getMaxHealth() >= FrozenCityGeometry.BASE_HEALTH * 0.7 - 0.01, "His health is sized for the party: " + s.getMaxHealth());
                        h.assertTrue(!f.wrecks.isEmpty(), "Wreckage hangs over the first ground");
                        h.assertTrue(FrozenCityFight.status().startsWith("Sylar: phase 1"), "The console reads it: " + FrozenCityFight.status());
                        h.assertTrue(WayBack.status(server).contains("Sylar: phase 1"), "And the trip's status carries it");
                        // One plain blow from beside him: plain weapons do less, and no blow takes more than the per-hit cap.
                        friend[0].moveTo(s.getX() + 2, s.getY(), s.getZ());
                        float before = s.getHealth(), cap = Math.max(SylarEntity.HIT_FLOOR, s.getMaxHealth() * SylarEntity.HIT_CAP);
                        h.assertTrue(s.hurt(s.damageSources().playerAttack(friend[0]), 1000), "A blow lands");
                        float first = before - s.getHealth();
                        h.assertTrue(first > 0 && first <= cap + 0.01F, "One blow is capped at " + cap + ": " + first);
                        s.hurt(s.damageSources().playerAttack(friend[0]), 1000);
                        h.assertTrue(before - s.getHealth() <= Math.max(cap, s.getMaxHealth() * SylarEntity.SECOND_CAP) + 0.01F,
                                "A second blow in the same second is held to the per-second cap: " + (before - s.getHealth()));
                        h.assertTrue(!s.hurt(s.damageSources().fall(), 50), "Falls don't hurt him");
                        mark[0] = s.getHealth();
                    })
                    .thenIdle(22)
                    .thenExecute(() -> {
                        SylarEntity s = FrozenCityFight.sylar();
                        s.hurt(s.damageSources().generic(), 50);
                        h.assertTrue(mark[0] - s.getHealth() <= SylarEntity.NON_PLAYER_CAP + 0.01F,
                                "Anything but a player chips at most " + SylarEntity.NON_PLAYER_CAP + ": " + (mark[0] - s.getHealth()));
                        h.assertTrue(FrozenCityFight.knockDown(friend[0]) && FrozenCityFight.kneeling(friend[0]), "The friend drops to one knee");
                        float was = s.getHealth();
                        h.assertTrue(!s.hurt(s.damageSources().playerAttack(friend[0]), 10) && s.getHealth() == was,
                                "Someone on one knee can't fight");
                        h.assertTrue(FrozenCityFight.mindLine().length() > 0, "A telepath reads something in him");
                        WayBack.cancel(server);
                        h.assertTrue(!FrozenCityFight.running() && s.isRemoved(), "Home: the fight and he are gone");
                        h.assertTrue(!FrozenCityFight.kneeling(friend[0]) && !Downed.downed(friend[0]), "And nobody is left kneeling");
                        cleanUp(server, owner[0], friend[0]);
                    })
                    .thenSucceed();
    }

    /**
     * In the fight the city's "nothing is touched here" rules step aside (December 2026, the user: on main nobody could
     * use a power, hit him or break a block): powers answer, blows are not cancelled, blocks from the street up break and
     * build, the road under it doesn't, and everything changed is put back when the fight ends. These go through the
     * real gates (PowerRules, the attack and block events), not around them as calling his hurt does.
     */
    @GameTest(template = "rewind_empty", batch = "frozencity.open", timeoutTicks = 1400)
    public static void inTheFightPowersBlowsAndBlocksWorkAndTheCityIsPutBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        BlockPos[] spots = new BlockPos[3];
        net.minecraft.world.level.block.state.BlockState[] was = new net.minecraft.world.level.block.state.BlockState[1];
        toTheStab(h, owner, friend, "fc-open", 1400)
                .thenExecute(() -> {
                    FakePlayer p = friend[0];
                    var city = p.serverLevel();
                    h.assertTrue(WayBack.fighting(p) && WayBack.fighting(owner[0]), "Both are in the fight");
                    h.assertTrue(!TimeIntroService.blocksPowers(p) && com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p),
                            "The friend's powers answer");
                    h.assertTrue(!TimeIntroService.blocksPowers(owner[0]), "And the holder's");
                    SylarEntity s = FrozenCityFight.sylar();
                    h.assertTrue(!net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                            new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(p, s)).isCanceled(), "A blow at him isn't cancelled");
                    // A block from the street up beside the friend, and the road under them.
                    int street = com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y;
                    BlockPos feet = p.blockPosition();
                    for (int r = 1; r <= 24 && (spots[0] == null || spots[2] == null); r++)
                        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
                            for (int y = street; y <= street + 8; y++) {
                                BlockPos at = new BlockPos(feet.getX() + dx, y, feet.getZ() + dz);
                                var state = city.getBlockState(at);
                                if (spots[0] == null && !state.isAir() && state.getDestroySpeed(city, at) >= 0
                                        && !state.hasBlockEntity()) spots[0] = at;
                                if (spots[2] == null && y == street + 2 && state.isAir() && city.getBlockState(at.below()).isAir()
                                        && city.getBlockState(at.below(2)).isAir() && !at.equals(spots[0])) spots[2] = at;
                            }
                    h.assertTrue(spots[0] != null && spots[2] != null, "Found a block and an open spot near " + feet);
                    spots[1] = new BlockPos(feet.getX(), street - 1, feet.getZ());
                    was[0] = city.getBlockState(spots[0]);
                    h.assertTrue(p.gameMode.destroyBlock(spots[0]) && city.getBlockState(spots[0]).isAir(),
                            "The friend breaks " + was[0] + " at " + spots[0]);
                    var road = city.getBlockState(spots[1]);
                    h.assertTrue(road.isAir() || !p.gameMode.destroyBlock(spots[1]) && city.getBlockState(spots[1]) == road,
                            "but not the road under the street");
                    h.assertTrue(com.jayptucker.heroesevolved.effects.WorldMutationPolicy.place(p, city, spots[2],
                            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()), "A power may build in the city");
                    h.assertTrue(city.getBlockState(spots[2]).is(net.minecraft.world.level.block.Blocks.STONE), "and it stands");
                    // Home: the fight ends and the city is put back.
                    WayBack.cancel(server);
                    h.assertTrue(!FrozenCityFight.running(), "The fight is over");
                    h.assertTrue(city.getBlockState(spots[0]).is(was[0].getBlock()), "What was broken is put back: " + city.getBlockState(spots[0]));
                    h.assertTrue(city.getBlockState(spots[2]).isAir(), "What was built is gone: " + city.getBlockState(spots[2]));
                    h.assertTrue(!WayBack.fighting(p), "Out of the fight, the city's rules hold again");
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /**
     * The whole trip, not only Sylar's fight, lets a traveller break and build from the street up by hand (December 2026,
     * the user: "Blocks should be able to be broken"; before the stab nothing broke, with no word why). The road holds,
     * and when everyone goes home the city is put back. Through the real gates: the dig, the right-click, the place event.
     */
    @GameTest(template = "rewind_empty", batch = "frozencity.dig", timeoutTicks = 1400)
    public static void beforeTheStabATravellerBreaksAndBuildsAndItIsPutBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        h.runAtTickTime(1398, () -> cleanUp(server, owner[0], friend[0]));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    owner[0] = crosser(h, "fc-dig-owner", new BlockPos(3, 2, 3), true);
                    friend[0] = crosser(h, "fc-dig-friend", new BlockPos(5, 2, 3), false);
                    h.assertTrue(WayBack.begin(owner[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"))
                .thenExecute(() -> {
                    FakePlayer p = friend[0];
                    var city = p.serverLevel();
                    h.assertTrue(TimeIntroService.isCity(city) && !FrozenCityFight.running(), "In the past, before the stab");
                    h.assertTrue(WayBack.changing(p) && !WayBack.fighting(p), "A traveller may change the city, with no fight on");
                    int street = com.jayptucker.heroesevolved.time.intro.city.CityGrid.STREET_Y;
                    BlockPos feet = p.blockPosition(), broken = null, base = null;
                    for (int r = 1; r <= 24 && (broken == null || base == null); r++)
                        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
                            for (int y = street; y <= street + 8; y++) {
                                BlockPos at = new BlockPos(feet.getX() + dx, y, feet.getZ() + dz);
                                var state = city.getBlockState(at);
                                if (state.isAir() || state.getDestroySpeed(city, at) < 0 || state.hasBlockEntity()) continue;
                                if (broken == null) { broken = at; continue; }
                                if (base == null && Math.abs(at.getX() - broken.getX()) + Math.abs(at.getZ() - broken.getZ()) > 2
                                        && city.getBlockState(at.above()).isAir() && city.getBlockState(at.above(2)).isAir()
                                        && state.isFaceSturdy(city, at, net.minecraft.core.Direction.UP)) base = at;
                            }
                    h.assertTrue(broken != null && base != null, "Found a block to break and one to build on near " + feet);
                    var was = city.getBlockState(broken);
                    h.assertTrue(p.gameMode.destroyBlock(broken) && city.getBlockState(broken).isAir(),
                            "The traveller breaks " + was + " at " + broken + " before the stab");
                    BlockPos road = new BlockPos(feet.getX(), street - 1, feet.getZ());
                    var roadWas = city.getBlockState(road);
                    h.assertTrue(roadWas.isAir() || !p.gameMode.destroyBlock(road) && city.getBlockState(road) == roadWas,
                            "but not the road under the street");
                    // A block in hand, right-clicked onto the top of another: the click goes through, and the stone stands.
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 4));
                    BlockPos built = base.above();
                    var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(base).add(0, .5, 0), net.minecraft.core.Direction.UP, base, false);
                    p.gameMode.useItemOn(p, city, p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                    h.assertTrue(city.getBlockState(built).is(net.minecraft.world.level.block.Blocks.STONE),
                            "A traveller builds by hand before the stab: " + city.getBlockState(built) + " at " + built);
                    // Home: everything changed is put back as the frozen moment had it.
                    WayBack.cancel(server);
                    h.assertTrue(city.getBlockState(broken).is(was.getBlock()), "What was broken is put back: " + city.getBlockState(broken));
                    h.assertTrue(city.getBlockState(built).isAir(), "What was built is gone: " + city.getBlockState(built));
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "frozencity.phases", timeoutTicks = 2600)
    public static void thePhasesTakeTheFightUpTheCityAndOneHitLeftPutsHimOnAKnee(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toTheStab(h, owner, friend, "fc-phases", 2600)
                .thenExecute(() -> {
                    h.assertTrue(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 2"), "The console moves him on");
                    SylarEntity s = FrozenCityFight.sylar();
                    float was = s.getHealth();
                    h.assertTrue(!s.hurt(s.damageSources().playerAttack(friend[0]), 10) && s.getHealth() == was,
                            "Nothing hurts him while the phase changes");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.phase() == 2, "Waiting for the avenue"))
                .thenExecute(() -> {
                    quiet();
                    SylarEntity s = FrozenCityFight.sylar();
                    h.assertTrue(FrozenCityGeometry.within(2, s.position(), FrozenCityGeometry.LEASH + 1), "He took the fight down the avenue");
                    h.assertTrue(FrozenCityGeometry.within(2, friend[0].position(), FrozenCityGeometry.LEASH + 4),
                            "And the friend came through the smoke with him: " + friend[0].position());
                    h.assertTrue(WayBackHold.holding(owner[0]), "The holder stays at the breach, holding");
                    // Where he presses toward the holder (the avenue's north end), he can see them: the Reach can find them.
                    Vec3 holder = owner[0].position();
                    Vec3 edge = FrozenCityGeometry.edgeToward(2, holder);
                    Vec3 end = new Vec3(edge.x, FrozenCityGeometry.stand(s.level(), edge.x, holder.y + 3, edge.z), edge.z);
                    h.assertTrue(!com.jayptucker.heroesevolved.time.wayback.WayBackDust.inside(end, 2), "The avenue's end is clear of the dust");
                    h.assertTrue(end.distanceTo(holder) <= FrozenCityGeometry.LINE_REACH, "The avenue's end is within the Reach of the breach: " + end.distanceTo(holder));
                    h.assertTrue(FrozenCityFight.seen(FrozenCityFight.state().level, end.add(0, s.getEyeHeight(), 0), owner[0].getEyePosition(), s),
                            "From the avenue's end he can see the holder at " + holder + " (from " + end + ")");
                    // On the avenue, near the holder, he presses the hold: it drains faster.
                    s.teleportTo(holder.x + 3, holder.y, holder.z);
                    h.assertTrue(FrozenCityFight.pressure(owner[0]) == WayBackHold.PRESSED, "Near the holder the hold drains faster");
                    s.teleportTo(holder.x + WayBackHold.PRESSED_REACH + 6, holder.y, holder.z);
                    h.assertTrue(FrozenCityFight.pressure(owner[0]) == 1, "Far off it doesn't");
                    h.assertTrue(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 3"), "The console moves him on again");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.phase() == 3, "Waiting for Primatech"))
                .thenExecute(() -> {
                    quiet();
                    SylarEntity s = FrozenCityFight.sylar();
                    h.assertTrue(FrozenCityGeometry.within(3, s.position(), FrozenCityGeometry.LEASH + 1), "He took it to Primatech's forecourt");
                    h.assertTrue(FrozenCityFight.pressure(owner[0]) == 1, "Off the avenue he no longer presses the hold");
                    h.assertTrue(FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                    h.assertTrue(Math.abs(s.getHealth() - s.getMaxHealth() * FrozenCityGeometry.PIN) < 1, "One hit left: " + s.getHealth());
                    float was = s.getHealth();
                    h.assertTrue(!s.hurt(s.damageSources().playerAttack(friend[0]), 30) && s.getHealth() == was,
                            "His health stops falling there");
                    h.assertTrue(FrozenCityFight.status().contains("beaten"), "The console says so: " + FrozenCityFight.status());
                })
                .thenWaitUntil(() -> h.assertTrue(com.jayptucker.heroesevolved.time.wayback.WayBackButterfly.running(), "Waiting for the butterfly effect"))
                .thenExecute(() -> {
                    h.assertTrue(!FrozenCityFight.running() && FrozenCityFight.sylar() == null, "The fight is over before the scene begins");
                    h.assertTrue(!com.jayptucker.heroesevolved.time.wayback.WayBackPeter.running(), "Peter's scene waits for it");
                    h.assertTrue(WayBackHold.calmed(), "The hold stops draining while everyone watches");
                })
                .thenWaitUntil(() -> h.assertTrue(com.jayptucker.heroesevolved.time.wayback.WayBackPeter.running(), "Waiting for him to fold away"))
                .thenExecute(() -> {
                    var way = com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server);
                    h.assertTrue(way.read() && owner[0].getUUID().equals(way.readFrom()) && way.readName().equals(owner[0].getGameProfile().getName()),
                            "The world remembers whose later self he watched travel");
                    h.assertTrue(WayBack.running() && TimeIntroService.isCity(owner[0].level()), "Nobody goes home yet: Peter is next");
                    WayBack.cancel(server);
                    h.assertTrue(!TimeIntroService.isCity(owner[0].level()) && !TimeIntroService.isCity(friend[0].level()), "Cancelled, everyone is home");
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "frozencity.kneel", timeoutTicks = 1800)
    public static void aFriendWhoWouldDieKneelsAndIsLiftedByAHeldHandOrTradePlaces(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toTheStab(h, owner, friend, "fc-kneel", 1800)
                .thenExecute(() -> {
                    Vec3 at = owner[0].position();
                    friend[0].moveTo(at.x + 1.5, at.y, at.z);
                    friend[0].setHealth(1);
                    h.assertTrue(WayBack.spare(friend[0]), "Nobody dies in the past");
                    h.assertTrue(FrozenCityFight.kneeling(friend[0]) && Downed.downed(friend[0]),
                            "A friend who would die drops to one knee, and counts as downed (no hands, no power)");
                    h.assertTrue(!FrozenCityFight.knockDown(owner[0]) && !FrozenCityFight.kneeling(owner[0]),
                            "The holder never kneels this way (a killing blow on them loses the hold)");
                    h.assertTrue(WayBack.running(), "Down isn't gone: there is time for the holder to come and lift them");
                })
                // The holder holds use on them: each repeat of the held key is one call.
                .thenExecuteFor(30, () -> FrozenCityFight.help(friend[0], owner[0]))
                .thenExecute(() -> h.assertTrue(FrozenCityFight.kneeling(friend[0]), "Half the lift isn't enough"))
                .thenIdle(FrozenCityGeometry.LIFT_GAP + 4)
                .thenExecute(() -> {
                    FrozenCityFight.Kneel k = FrozenCityFight.state().kneeling.get(friend[0].getUUID());
                    h.assertTrue(k != null && k.lifted == 0 && k.lifter == null, "Letting go starts it over");
                })
                .thenExecuteFor(FrozenCityGeometry.LIFT_TICKS + 6, () -> FrozenCityFight.help(friend[0], owner[0]))
                .thenExecute(() -> {
                    h.assertTrue(!FrozenCityFight.kneeling(friend[0]) && !Downed.downed(friend[0]), "Three seconds held lifts them");
                    h.assertTrue(friend[0].getHealth() >= friend[0].getMaxHealth() * FrozenCityGeometry.LIFTED - 0.01F,
                            "On their feet with a quarter of their health: " + friend[0].getHealth());
                    // Down again: the holder's Trade Places pulls them clear at once.
                    h.assertTrue(FrozenCityFight.knockDown(friend[0]), "Down again");
                    FrozenCityFight.tradedPlaces(owner[0], friend[0]);
                    h.assertTrue(!FrozenCityFight.kneeling(friend[0]), "Trade Places lifts them at once");
                    h.assertTrue(FrozenCityFight.knockDownAll().startsWith("1 fighter"), "The console knocks the friend down");
                    h.assertTrue(FrozenCityFight.liftAll().startsWith("1 lifted"), "And lifts them");
                    owner[0].setOnGround(true);
                })
                .thenIdle(WayBackHold.KNEEL_AFTER + 2)
                .thenExecute(() -> {
                    h.assertTrue(WayBackHold.kneeling(), "The holder kneels at the breach");
                    // Everyone who fights down, with the holder kneeling: the moment lets everyone go.
                    h.assertTrue(FrozenCityFight.knockDown(friend[0]), "The friend goes down");
                })
                .thenIdle(FrozenCityGeometry.ALL_DOWN_TICKS / 2)
                .thenExecute(() -> h.assertTrue(WayBack.running(), "Everyone down takes a moment to send everyone home"))
                .thenWaitUntil(() -> h.assertTrue(!WayBack.running(), "Waiting for everyone down to send everyone home"))
                .thenExecute(() -> {
                    h.assertTrue(!FrozenCityFight.running() && !FrozenCityFight.kneeling(friend[0]), "Home, nobody kneels");
                    h.assertTrue(!TimeIntroService.isCity(friend[0].level()), "Everyone is home");
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /** A spot on the road a few blocks from the holder where he can see them (the breach's frame hides some). */
    private static Vec3 inSight(FrozenCityFight.Fight f, ServerPlayer holder) {
        Vec3 eye = holder.getEyePosition();
        for (int r = 3; r <= 9; r += 2)
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                double x = holder.getX() + Math.cos(a) * r, z = holder.getZ() + Math.sin(a) * r;
                double y = FrozenCityGeometry.stand(f.level, x, holder.getY() + 3, z);
                Vec3 at = new Vec3(x, y, z);
                if (Math.abs(y - holder.getY()) < 2 && FrozenCityFight.seen(f.level, at.add(0, f.sylar.getEyeHeight(), 0), eye, f.sylar)) return at;
            }
        return holder.position().add(0, 0, -3);
    }

    private static final BossLocks.Key STRONG_REACH = new BossLocks.Key(BossLocks.Lock.ROOM_WEAPON, BossLocks.Role.REACH,
            BossLocks.Strength.STRONG, BossLocks.Channel.AIMED);

    @GameTest(template = "rewind_empty", batch = "frozencity.windows", timeoutTicks = 2400)
    public static void everyOpeningRefundsTheHolderAndTheWreckageTheShellAndTheLineBreakHim(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        double[] mark = new double[1];
        int[] slips = new int[1];
        float[] health = new float[1];
        Vec3[] reach = new Vec3[1];
        toTheStab(h, owner, friend, "fc-windows", 2400)
                .thenExecute(() -> {
                    ServerPlayer o = owner[0];
                    PlayerEnergyService.spend(o, bar(o) - full(o) * 0.5);
                    mark[0] = bar(o);
                    h.assertTrue(FrozenCityFight.staggerNow().startsWith("Sylar staggers"), "The console staggers him");
                    double back = bar(o) - mark[0], want = WayBackHold.STAGGER_REFUND * full(o);
                    h.assertTrue(Math.abs(back - want) < 0.5, "A stagger gives the holder a share of the bar back ("
                            + String.format("%.2f", back) + ", want " + String.format("%.2f", want) + ")");
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.stagger > 0, "He reels");
                    // The hanging wreckage over the first ground: brought down on him by a power that can reach it.
                    FrozenCityFight.Wreck w = f.wrecks.getFirst();
                    h.assertTrue(FrozenCityFight.lockables(f.level, new AABB(w.at, w.at).inflate(1)).contains(w),
                            "An aimed power finds the wreckage as something it can answer");
                    f.stagger = f.spent = f.crash = 0;
                    SylarEntity s = f.sylar;
                    s.teleportTo(w.at.x, FrozenCityGeometry.stand(f.level, w.at.x, w.at.y, w.at.z), w.at.z);
                    for (int i = 0; i < 3; i++) w.answered(friend[0], STRONG_REACH);
                    health[0] = s.getHealth();
                    mark[0] = bar(o);
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().crash > 0, "Waiting for the wreckage to come down on him"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    float lost = health[0] - f.sylar.getHealth(), want = f.sylar.getMaxHealth() * FrozenCityGeometry.CRASH_SHARE;
                    h.assertTrue(Math.abs(lost - want) < 1, "A crash takes a tenth of him, through the caps: " + lost + " (want " + want + ")");
                    h.assertTrue(bar(owner[0]) > mark[0], "And the holder gets some bar back");
                    h.assertTrue(f.wrecks.getFirst().slab.displays.isEmpty(), "The wreckage is spent");
                    h.assertTrue(FrozenCityFight.castNow("nonsense").startsWith("No move"), "The console names his moves");
                    h.assertTrue(FrozenCityFight.castNow("torn").startsWith("Sylar winds up torn"), "The console makes him tear the city loose");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().shellAge >= 0, "Waiting for the shell"))
                .thenExecute(() -> {
                    SylarEntity s = FrozenCityFight.sylar();
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.shell.size() == FrozenCityGeometry.SHELL_PIECES && s.shelled(), "Slabs of the city circle him");
                    friend[0].moveTo(s.getX() + 2, s.getY(), s.getZ());
                    float before = s.getHealth();
                    s.hurt(s.damageSources().playerAttack(friend[0]), 20);
                    h.assertTrue(before - s.getHealth() < 20 * FrozenCityGeometry.PLAIN * 0.5F, "The shell takes most of a blow: " + (before - s.getHealth()));
                    mark[0] = bar(owner[0]);
                    // A power that breaks shields, aimed at him: three strong ones break it.
                    for (int i = 0; i < 3; i++) FrozenCityFight.answered(s, friend[0], STRONG_SHIELD);
                    h.assertTrue(f.shellAge < 0 && f.shell.isEmpty(), "The shell breaks");
                    h.assertTrue(f.stagger > 0 && bar(owner[0]) > mark[0], "He reels, and the holder gets some bar back");
                    h.assertTrue(FrozenCityFight.nextPhase().startsWith("Sylar goes to phase 2"), "On to the avenue");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.phase() == 2, "Waiting for the avenue"))
                .thenExecute(() -> {
                    quiet();
                    SylarEntity s = FrozenCityFight.sylar();
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    Vec3 holder = owner[0].position();
                    f.stagger = f.spent = f.crash = 0;
                    reach[0] = inSight(f, owner[0]);
                    s.teleportTo(reach[0].x, reach[0].y, reach[0].z);
                    boolean started = FrozenCityMoves.start(f, FrozenCityMoves.REACH, owner[0]);
                    h.assertTrue(started && f.reaching, "He reaches for the holder (started " + started + ", holder " + WayBackHold.holder()
                            + ", at " + holder + ", he is at " + s.position() + ", sees " + FrozenCityFight.seen(f.level, s.getEyePosition(), owner[0].getEyePosition(), s)
                            + ", casting " + (f.casting == null ? null : f.casting.id()) + ")");
                    mark[0] = bar(owner[0]);
                    for (int i = 0; i < 3; i++) FrozenCityFight.answered(s, friend[0], STRONG_SHIELD);
                    h.assertTrue(!f.reaching && f.casting == null && f.stagger > 0, "Cut, the line snaps and he reels");
                    h.assertTrue(bar(owner[0]) > mark[0], "And the holder gets some bar back");
                    // Again, and this time nobody cuts it.
                    f.stagger = f.spent = f.crash = 0;
                    s.teleportTo(reach[0].x, reach[0].y, reach[0].z);
                    h.assertTrue(FrozenCityMoves.start(f, FrozenCityMoves.REACH, owner[0]), "He reaches again");
                    PlayerEnergyService.spend(owner[0], Math.max(0, bar(owner[0]) - full(owner[0]) * 0.6));
                    mark[0] = bar(owner[0]);
                    slips[0] = WayBackHold.slips();
                })
                .thenIdle(FrozenCityGeometry.REACH_WINDUP + 3)
                .thenExecute(() -> {
                    // A kneeling holder's bar refills while he winds up (December 2026), so count that back in.
                    double refilled = WayBackHold.kneeling() ? WayBackHold.recovery(full(owner[0])) / 20 * (FrozenCityGeometry.REACH_WINDUP + 3) : 0;
                    double taken = mark[0] - bar(owner[0]) + refilled;
                    h.assertTrue(taken >= WayBackHold.WRENCH_SHARE * full(owner[0]) - 0.5, "The line reaches: a share of the bar is wrenched away ("
                            + String.format("%.2f", taken) + ")");
                    h.assertTrue(WayBackHold.slips() > slips[0], "And the grip slips");
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /**
     * His sword (FrozenCityBlade): a string can't be broken off, each cut lands on its own tick in the shape its mark
     * showed, moving out of it beats it, he is open after the last one, and a worn guard breaks.
     */
    @GameTest(template = "rewind_empty", batch = "frozencity.sword", timeoutTicks = 2400)
    public static void hisCutsLandWhereTheirMarksSaidAndHisGuardBreaks(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        float[] health = new float[1];
        double[] bar = new double[1];
        toTheStab(h, owner, friend, "fc-sword", 2400)
                .thenExecute(() -> {
                    // Every string, in every phase: a warning long enough to read, no two cuts on top of each other.
                    for (int phase = 1; phase <= 3; phase++)
                        for (List<com.jayptucker.heroesevolved.combat.duel.Duel.Cut> cuts : List.of(FrozenCityBlade.movement(phase), FrozenCityBlade.cadence(phase),
                                FrozenCityBlade.drawn(phase), FrozenCityBlade.above(phase), FrozenCityBlade.circle(phase))) {
                            int last = 0;
                            for (com.jayptucker.heroesevolved.combat.duel.Duel.Cut cut : cuts) {
                                h.assertTrue(cut.windup() >= com.jayptucker.heroesevolved.combat.duel.Duel.QUICKEST, "A cut to read before it lands: " + cut);
                                h.assertTrue(cut.at() >= last, "It starts after the last one landed: " + cut);
                                last = cut.lands();
                            }
                            h.assertTrue(cuts.getFirst().windup() >= 12, "The first of a string warns longest of the quick ones: " + cuts.getFirst());
                        }
                    for (FrozenCityMoves.Move m : FrozenCityMoves.ALL)
                        h.assertTrue(net.minecraft.locale.Language.getInstance().has("story.heroesevolved.sylar.city.move." + m.id()), "A name for " + m.id());
                    mortal(friend[0]);
                    beside(friend[0], 2.5);
                    health[0] = friend[0].getHealth();
                    h.assertTrue(FrozenCityMoves.start(FrozenCityFight.state(), FrozenCityBlade.MOVEMENT, friend[0]), "He starts a string");
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(!FrozenCityFight.breaksOff(f) && (f.sylar.flags() & SylarEntity.CASTING) == 0, "No glint: nothing breaks a string off");
                    f.sylar.hurt(f.sylar.damageSources().playerAttack(friend[0]), 1000);
                    h.assertTrue(f.casting == FrozenCityBlade.MOVEMENT && f.stagger == 0, "A heavy blow doesn't stop him");
                    h.assertTrue(f.stance > 0, "but it wears his guard: " + f.stance);
                })
                .thenIdle(13)
                .thenExecute(() -> h.assertTrue(friend[0].getHealth() == health[0], "Nothing lands before its mark has filled"))
                .thenIdle(2)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(friend[0].getHealth() < health[0], "The first cut lands on someone who stood still: they are at " + friend[0].position()
                            + ", it at " + f.mark + " toward " + f.facing + ", he at " + f.sylar.position() + ", " + f.castAge + " in, casting "
                            + (f.casting == null ? "nothing" : f.casting.id()) + ", kneeling " + f.kneels(friend[0]) + ", " + FrozenCityFight.status());
                    // Out of the way for the rest of it.
                    beside(friend[0], 14);
                    friend[0].setHealth(friend[0].getMaxHealth());
                    health[0] = friend[0].getHealth();
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().recover > 0, "Waiting for the end of the string"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(friend[0].getHealth() == health[0], "Out of reach, the others miss");
                    h.assertTrue(f.casting == null && f.recover > FrozenCityGeometry.RECOVER, "He is open after the heavy one: " + f.recover);
                    // His guard: the console breaks it, the holder gets some bar back, and everything lands harder.
                    PlayerEnergyService.spend(owner[0], Math.max(0, bar(owner[0]) - full(owner[0]) * 0.5));
                    bar[0] = bar(owner[0]);
                    h.assertTrue(FrozenCityFight.breakGuardNow().startsWith("Sylar's guard breaks"), "The console breaks his guard");
                    h.assertTrue(f.broken > 0 && f.breaks == 1 && f.sylar.stance() == 1, "He is down");
                    h.assertTrue(bar(owner[0]) > bar[0], "And the holder gets some bar back");
                    h.assertTrue(FrozenCityFight.status().contains("guard broken"), "The console says so: " + FrozenCityFight.status());
                    h.assertTrue(FrozenCityFight.breakGuardNow().startsWith("Not now"), "Not twice at once");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().broken == 0, "Waiting for him to get up"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.stance == 0 && f.sylar.stance() == 0, "His guard is whole again");
                    f.rest = 100_000;
                    // The Drawn Cut takes him through where someone stood, and past them.
                    beside(friend[0], 5);
                    health[0] = friend[0].getHealth();
                    Vec3 from = f.sylar.position();
                    h.assertTrue(FrozenCityMoves.start(f, FrozenCityBlade.DRAWN, friend[0]), "He draws the sword back");
                    h.assertTrue(f.cutTo.distanceTo(from) > 5, "to run a good way: " + f.cutTo.distanceTo(from));
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().casting == null, "Waiting for the run"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(friend[0].getHealth() < health[0], "It cuts who stood in its lane");
                    h.assertTrue(f.sylar.position().distanceTo(f.cutTo) < 1.5, "and leaves him at its end: " + f.sylar.position() + " / " + f.cutTo);
                    // Stolen Second: the cuts land after he is free again.
                    friend[0].setHealth(friend[0].getMaxHealth());
                    friend[0].invulnerableTime = 0;
                    beside(friend[0], 6);
                    health[0] = friend[0].getHealth();
                    f.recover = 0;
                    h.assertTrue(FrozenCityMoves.start(f, FrozenCityBlade.SECOND_CUT, friend[0]), "He steals a second");
                    h.assertTrue(f.waiting.size() >= 3, "Three cuts hang in the air: " + f.waiting.size());
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().casting == null, "Waiting for him to be free"))
                .thenExecute(() -> h.assertTrue(friend[0].getHealth() == health[0] && !FrozenCityFight.state().waiting.isEmpty(), "He is free before they land"))
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().waiting.isEmpty(), "Waiting for the second to run out"))
                .thenExecute(() -> {
                    h.assertTrue(friend[0].getHealth() < health[0], "They land on someone who stayed");
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /**
     * Through the Wall: his grip lays a lane into the nearest building; someone who stays goes through the front of it, which
     * comes down after them, and the whole of it is back when everyone goes home. Someone who steps out isn't thrown.
     */
    @GameTest(template = "rewind_empty", batch = "frozencity.throw", timeoutTicks = 1600)
    public static void heThrowsWhoeverStaysThroughABuildingAndItIsPutBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        Vec3[] from = new Vec3[1];
        float[] health = new float[1];
        Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before = new java.util.HashMap<>();
        toTheStab(h, owner, friend, "fc-throw", 1600)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    mortal(friend[0]);
                    besideABuilding(f, friend[0]);
                    from[0] = friend[0].position();
                    for (BlockPos pos : BlockPos.betweenClosed((int) from[0].x - 26, 64, (int) from[0].z - 26, (int) from[0].x + 26, 82, (int) from[0].z + 26))
                        before.put(pos.immutable(), f.level.getBlockState(pos));
                    h.assertTrue(FrozenCityMoves.THROW.want().of(f, friend[0], 6) > 0, "He wants it from the first phase, with a building near");
                    h.assertTrue(FrozenCityMoves.start(f, FrozenCityMoves.THROW, friend[0]), "His hand comes up");
                    // Out of the ring sideways before it seats.
                    Vec3 side = new Vec3(-f.throwDir.z, 0, f.throwDir.x).scale(2.4);
                    friend[0].moveTo(from[0].x + side.x, from[0].y, from[0].z + side.z);
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().casting == null, "Waiting for his hand to close"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.thrown == null && f.throwAge < 0, "Out of the lane, nobody is thrown");
                    friend[0].moveTo(from[0].x, from[0].y, from[0].z);
                    friend[0].setHealth(friend[0].getMaxHealth());
                    health[0] = friend[0].getHealth();
                    h.assertTrue(FrozenCityMoves.start(f, FrozenCityMoves.THROW, friend[0]), "Again");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().casting == null, "Waiting for his hand to close again"))
                .thenExecute(() -> h.assertTrue(FrozenCityFight.state().thrown == friend[0], "They stayed: they go"))
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().throwAge < 0, "Waiting for them to land"))
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    Vec3 at = friend[0].position();
                    h.assertTrue(f.throwWalls >= 1, "Through at least one wall: " + f.throwWalls + ", from " + from[0] + " to " + at);
                    h.assertTrue(at.distanceTo(from[0]) > 5 && FrozenCityThrow.lot((int) Math.floor(at.x), (int) Math.floor(at.z)), "and into the building: " + at);
                    h.assertTrue(friend[0].getHealth() < health[0], "It hurts");
                    h.assertTrue(friend[0].level().noCollision(friend[0]), "They are standing in the open, not in a wall");
                })
                .thenWaitUntil(() -> h.assertTrue(FrozenCityFight.state().crumbling.isEmpty(), "Waiting for the front to come down"))
                .thenExecute(() -> {
                    var city = FrozenCityFight.state().level;
                    long gone = before.entrySet().stream().filter(e -> !e.getValue().isAir() && city.getBlockState(e.getKey()).isAir()).count();
                    h.assertTrue(gone > 150, "A good piece of the building is gone: " + gone);
                    h.assertTrue(before.keySet().stream().anyMatch(p -> p.getY() >= from[0].y + 9 && !before.get(p).isAir() && city.getBlockState(p).isAir()), "well up its front");
                    h.assertTrue(before.keySet().stream().noneMatch(p -> !FrozenCityThrow.lot(p.getX(), p.getZ()) && com.jayptucker.heroesevolved.time.intro.city.CityGrid.avenue(p.getX(), p.getZ())
                            && !before.get(p).isAir() && city.getBlockState(p).isAir()), "and nothing of the avenue");
                    WayBack.cancel(server);
                    var changed = before.entrySet().stream().filter(e -> city.getBlockState(e.getKey()).getBlock() != e.getValue().getBlock()).findFirst();
                    h.assertTrue(changed.isEmpty(), "Home: the building stands again" + changed.map(e -> ", but " + e.getKey() + " was " + e.getValue()).orElse(""));
                    cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /** Stands {@code p} in the open a few blocks from him, near enough to a building to be thrown into one. */
    private static void besideABuilding(FrozenCityFight.Fight f, FakePlayer p) {
        Vec3 him = f.sylar.position();
        for (double away = 5; away <= 11; away++) for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            Vec3 to = him.add(Math.cos(a) * away, 0, Math.sin(a) * away);
            to = new Vec3(to.x, FrozenCityGeometry.stand(f.level, to.x, him.y + 0.5, to.z), to.z);
            if (Math.abs(to.y - him.y) > 1.1 || FrozenCityThrow.lot((int) Math.floor(to.x), (int) Math.floor(to.z))) continue;
            p.moveTo(to.x, to.y, to.z);
            if (p.level().noCollision(p) && FrozenCityThrow.into(f, p) != null) return;
        }
        throw new AssertionError("Nowhere near him to be thrown into a building from " + him);
    }

    /** {@code p} can be hurt from now on, its spawn protection over. */
    private static void mortal(FakePlayer p) {
        p.addTag(MORTAL);
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Puts {@code p} on Sylar's level, {@code away} blocks up the open road from him. */
    private static void beside(FakePlayer p, double away) {
        FrozenCityFight.Fight f = FrozenCityFight.state();
        Vec3 at = f.sylar.position();
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            Vec3 to = at.add(Math.cos(a) * away, 0, Math.sin(a) * away);
            to = new Vec3(to.x, FrozenCityGeometry.stand(f.level, to.x, at.y + 0.5, to.z), to.z);
            if (Math.abs(to.y - at.y) < 0.6 && FrozenCityFight.seen(f.level, f.sylar.getEyePosition(), to.add(0, 1.6, 0), f.sylar)
                    && com.jayptucker.heroesevolved.speed.SpeedService.swept(f.sylar, to.subtract(at)).distanceTo(to) < 0.8) {
                p.moveTo(to.x, to.y, to.z);
                return;
            }
        }
        throw new AssertionError("No open ground " + away + " from him at " + at);
    }
}
