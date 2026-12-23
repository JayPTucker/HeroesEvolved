package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Peter and Claire as companions (docs/time-travel-plan.md, "Peter and Claire as companions"): a bed of their own taken
 * as a villager takes one, kept through a call and a death; asleep at night, awake for a foe within 24 blocks of home;
 * following, they cross worlds with their leader, and never into the story's own places; Follow me is a promise: from any
 * distance, beaten, unloaded, out of the void, after a death, a log-out or a story place, they end up beside their leader
 * again; an unload is not a death, and one lost is back at home and goes on from there; Peter mends asleep in his bed while Claire gets straight up; Claire mends and catches her
 * friends; their blows leave players, bosses' last stretch and kill claims alone; a creeper after them breaks nothing.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CompanionGameTests {
    /** A fake player that can be hurt (a FakePlayer can't) and remembers what chat told them. */
    private static final class Friend extends FakePlayer {
        final List<String> heard = new ArrayList<>();
        /** Logged out. */
        boolean gone;
        Friend(GameTestHelper h, String name) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), name)); }
        @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        @Override public void sendSystemMessage(Component message) { heard.add(message.getString()); }
        @Override public void sendSystemMessage(Component message, boolean overlay) { heard.add(message.getString()); }
        boolean heard(String part) { return heard.stream().anyMatch(line -> line.contains(part)); }
        void unremove() { unsetRemoved(); }
        @Override public boolean hasDisconnected() { return gone || super.hasDisconnected(); }
    }

    private static Friend player(GameTestHelper h, String name, BlockPos at) {
        Friend p = new Friend(h, name);
        p.moveTo(h.absolutePos(at).getBottomCenter(), 180, 0);
        p.setOnGround(true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        // A new player's few seconds of spawn protection would turn every blow away.
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /** A bed whose foot is at {@code foot} (relative), facing south; returns its head (absolute). */
    private static BlockPos bed(GameTestHelper h, BlockPos foot) {
        BlockPos f = h.absolutePos(foot), head = f.relative(Direction.SOUTH);
        h.getLevel().setBlock(f, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        h.getLevel().setBlock(head, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
        return head;
    }

    /**
     * {@code p} changes worlds as a portal moves a player (a fake player has no channel for the real thing): out of one
     * level, into the other, and the event a real change of world fires.
     */
    private static void travel(Friend p, ServerLevel to, Vec3 at) {
        ResourceKey<Level> from = p.level().dimension();
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.CHANGED_DIMENSION);
        p.unremove();
        p.setServerLevel(to);
        p.moveTo(at.x, at.y, at.z, p.getYRot(), p.getXRot());
        to.addNewPlayer(p);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(p, from, to.dimension()));
    }

    /** A spot in the Nether whose ground generates once per test world (a new one for each test would be slow under load). */
    private static final BlockPos NETHER_SPOT = new BlockPos(20_008, 80, 20_008);

    /** Holds {@link #NETHER_SPOT} loaded under {@code key} and lays a platform there to arrive on. */
    private static void netherSpot(ServerLevel nether, String key) {
        VillageTickets.hold(nether, NETHER_SPOT, key, 1);
        nether.getChunk(NETHER_SPOT.getX() >> 4, NETHER_SPOT.getZ() >> 4);
        for (BlockPos p : BlockPos.betweenClosed(NETHER_SPOT.offset(-4, 0, -4), NETHER_SPOT.offset(4, 4, 4)))
            nether.setBlock(p, p.getY() == NETHER_SPOT.getY() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
    }

    /** Whether the Nether spot's creatures are loaded too (they come off the server thread, after the chunk). */
    private static boolean netherReady(ServerLevel nether) { return nether.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(NETHER_SPOT)); }

    private static Vec3 onNetherSpot() { return Vec3.atBottomCenterOf(NETHER_SPOT.above()); }

    /** {@code c} is loaded, in {@code level} and beside {@code leader}, following them. */
    private static boolean beside(CompanionEntity c, ServerPlayer leader) {
        return c != null && c.level() == leader.level() && c.distanceTo(leader) < 5 && c.order() == CompanionEntity.Order.FOLLOW && leader.getUUID().equals(c.leader());
    }

    private static int tickets(ServerLevel level, BlockPos bed) {
        var poi = level.getPoiManager();
        return poi.exists(bed, t -> t.is(PoiTypes.HOME)) ? poi.getFreeTickets(bed) : -1;
    }

    /** Leaves the world as the test found it (a sequence's failed step is retried each tick, so only the timeout cleans up there): no Peter, no Claire, the way back as it was, the time of day as it was. */
    private static void cleanUp(MinecraftServer server, boolean wasWon, long dayTime, ServerPlayer... players) {
        PeterHome.reset(server);
        ClaireStory.reset(server);
        if (!wasWon) WayBackData.get(server).reset();
        if (dayTime >= 0) server.overworld().setDayTime(dayTime);
        CompanionFight.readyCatch();
        for (ServerPlayer p : players) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null) Dialogue.end(talk);
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    private static void guarded(Runnable cleanUp, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            cleanUp.run();
            throw e;
        }
    }

    @GameTest(template = "rewind_empty", batch = "companion.bed", timeoutTicks = 500)
    public static void aBedOfTheirOwnIsHomeAndTheirSpawnPoint(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        boolean wasWon = WayBackData.get(server).won();
        Friend a = player(h, "cb-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, wasWon, -1, a);
        h.runAtTickTime(498, clean);
        BlockPos peterBed = bed(h, new BlockPos(2, 2, 4)), claireBed = bed(h, new BlockPos(5, 2, 4));
        CompanionEntity[] peter = new CompanionEntity[1];
        h.startSequence()
                // A bed's home point is registered a tick after it is placed.
                .thenWaitUntil(() -> h.assertTrue(tickets(level, peterBed) == 1 && tickets(level, claireBed) == 1, "Waiting for the beds' home points"))
                .thenExecute(() -> {
                    PeterHome.reset(server);
                    ClaireStory.reset(server);
                    WayBackData.get(server).win();
                    PeterHome.summon(a);
                    CompanionEntity p = PeterHome.find(server);
                    h.assertTrue(peterBed.equals(p.bedNear(a.position())), "The nearest free bed is offered: " + p.bedNear(a.position()));
                    p.claimBed(peterBed);
                    h.assertTrue(tickets(level, peterBed) == 0, "His bed's home point is his, as a villager takes one");
                    ClaireStory.freeNow(a);
                    CompanionEntity c = ClaireHome.find(server);
                    h.assertTrue(c != null && claireBed.equals(c.bedNear(a.position())), "Peter's bed isn't offered to Claire: " + (c == null ? "no Claire" : c.bedNear(a.position())));
                    c.claimBed(claireBed);
                    h.assertTrue(c.bedNear(a.position()) == null && p.bedNear(a.position()) == null, "Each has their own, and no bed is left free");
                    h.assertTrue(ClaireData.get(server).hasBed() && PeterData.get(server).hasBed(), "Their worlds remember both beds");
                    // Called to someone again, he keeps his bed.
                    PeterHome.summon(a);
                    CompanionEntity again = PeterHome.find(server);
                    h.assertTrue(again != p && peterBed.equals(again.bed()) && peterBed.equals(again.home()), "Called again, his bed is still his");
                    // Killed outright (a command): back in his bed, his spawn point.
                    again.kill();
                    h.assertTrue(!again.isAlive() && PeterData.get(server).dead(), "A command kills him outright");
                    peter[0] = again;
                })
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server) != peter[0], "Waiting for him to come back"))
                .thenExecute(() -> {
                    CompanionEntity back = PeterHome.find(server);
                    h.assertTrue(peterBed.equals(back.bed()) && back.order() == CompanionEntity.Order.HOME
                            && back.distanceToSqr(Vec3.atCenterOf(peterBed)) < 9, "Back in his own bed: " + back.blockPosition() + ", bed " + back.bed());
                    h.assertTrue(tickets(level, peterBed) == 0, "And its home point is still his");
                    peter[0] = back;
                    level.setBlock(peterBed, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(peterBed.relative(Direction.NORTH), Blocks.AIR.defaultBlockState(), 3);
                })
                .thenWaitUntil(() -> h.assertTrue(peter[0].bed() == null, "Waiting for him to notice his bed is gone"))
                .thenExecute(() -> {
                    h.assertTrue(peter[0].bedLost(), "He knows it was broken");
                    peter[0].interact(a, InteractionHand.MAIN_HAND);
                    Dialogue.Talk talk = Dialogue.of(a);
                    h.assertTrue(talk != null && talk.line().startsWith("Someone broke my bed"), "He asks for another: " + (talk == null ? "none" : talk.line()));
                    Dialogue.end(talk);
                    ClaireStory.reset(server);
                    h.assertTrue(tickets(level, claireBed) == 1, "A reset lets go of her bed for villagers");
                    clean.run();
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.sleep", timeoutTicks = 400)
    public static void theySleepAtNightAndWakeToGuardHome(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        long dayTime = level.getDayTime();
        Friend a = player(h, "cs-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, WayBackData.get(server).won(), dayTime, a);
        h.runAtTickTime(398, clean);
        BlockPos home = bed(h, new BlockPos(2, 2, 4));
        CompanionEntity[] peter = new CompanionEntity[1];
        Zombie[] zombie = new Zombie[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tickets(level, home) == 1, "Waiting for the bed's home point"))
                .thenExecute(() -> {
                    PeterHome.reset(server);
                    PeterHome.summon(a);
                    peter[0] = PeterHome.find(server);
                    h.assertTrue(!peter[0].changed(), "Just landed: still in the clothes he was saved in");
                    peter[0].claimBed(home);
                    peter[0].goHome();
                    level.setDayTime(level.getDayTime() / 24000 * 24000 + 14000);
                    h.assertTrue(CompanionEntity.night(level), "Night");
                })
                .thenWaitUntil(() -> h.assertTrue(peter[0].isSleeping(), "Waiting for him to go to bed at night"))
                .thenExecute(() -> {
                    h.assertTrue(home.equals(peter[0].getSleepingPos().orElse(null)) && PeterHome.status(server).contains("asleep in his bed"),
                            "Asleep in his own bed: " + PeterHome.status(server));
                    h.assertTrue(peter[0].changed(), "Gone to bed: he has changed into his own clothes");
                    // Saved and read back he keeps them; one saved before there were two outfits is in his own already.
                    var saved = new net.minecraft.nbt.CompoundTag();
                    peter[0].addAdditionalSaveData(saved);
                    CompanionEntity copy = com.jayptucker.heroesevolved.registry.ModEntities.COMPANION.get().create(level);
                    copy.readAdditionalSaveData(saved);
                    h.assertTrue(copy.changed(), "Changed for good");
                    saved.putBoolean("Changed", false);
                    copy.readAdditionalSaveData(saved);
                    h.assertTrue(!copy.changed(), "Not yet changed is remembered too");
                    saved.remove("Changed");
                    copy.readAdditionalSaveData(saved);
                    h.assertTrue(copy.changed(), "An old save has him in his own clothes");
                    // A monster 20 blocks from home: within his guard.
                    zombie[0] = EntityType.ZOMBIE.create(level);
                    zombie[0].moveTo(Vec3.atBottomCenterOf(home).add(20, 0, 0));
                    zombie[0].setNoAi(true);
                    zombie[0].setPersistenceRequired();
                    level.addFreshEntity(zombie[0]);
                })
                .thenWaitUntil(() -> h.assertTrue(!peter[0].isSleeping() && peter[0].getTarget() == zombie[0], "Waiting for him to wake for the monster"))
                .thenExecute(() -> {
                    zombie[0].discard();
                    peter[0].setTarget(null);
                })
                .thenWaitUntil(() -> h.assertTrue(peter[0].isSleeping(), "Waiting for him to go back to bed"))
                .thenExecute(() -> {
                    peter[0].interact(a, InteractionHand.MAIN_HAND);
                    Dialogue.Talk talk = Dialogue.of(a);
                    h.assertTrue(!peter[0].isSleeping() && talk != null && talk.line().startsWith("Hm? No, I'm awake"),
                            "A word wakes him, and the talk opens with it: " + (talk == null ? "none" : talk.line()));
                    Dialogue.end(talk);
                    level.setDayTime(level.getDayTime() / 24000 * 24000 + 24000 + 1000);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertTrue(!peter[0].isSleeping(), "Morning: up");
                    clean.run();
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.cross", timeoutTicks = 4000)
    public static void theyCrossIntoOtherWorldsBesideTheirLeader(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        Friend a = player(h, "cx-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> {
            VillageTickets.releaseAll("test:companion.cross");
            cleanUp(server, WayBackData.get(server).won(), -1, a);
        };
        h.runAtTickTime(3997, () -> com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("COMPANION_TIMEOUT Peter {}; Claire {}", PeterHome.status(server), ClaireHome.status(server)));
        h.runAtTickTime(3998, clean);
        BlockPos base = NETHER_SPOT;
        CompanionEntity[] peter = new CompanionEntity[1];
        guarded(clean, () -> {
            h.assertTrue(nether != null, "The Nether exists");
            netherSpot(nether, "test:companion.cross");
            VillageTickets.hold(h.getLevel(), BlockPos.containing(a.position().add(70, 0, 0)), "test:companion.cross.far", 1);
            PeterHome.reset(server);
            PeterHome.summon(a);
            peter[0] = PeterHome.find(server);
            h.assertTrue(!peter[0].canUsePortal(false), "He never steps into a portal on his own");
            h.assertTrue(CompanionTravel.mayFollowInto(Level.NETHER) && CompanionTravel.mayFollowInto(Level.END)
                    && CompanionTravel.mayFollowInto(com.jayptucker.heroesevolved.wither.WitherGeometry.DIMENSION)
                    && !CompanionTravel.mayFollowInto(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                            ResourceLocation.fromNamespaceAndPath("heroesevolved", "asylum")))
                    && !CompanionTravel.mayFollowInto(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                            ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_fracture"))),
                    "They follow into the Nether, the End and the Ossuary, never the Asylum or the past");
        });
        h.startSequence()
                // Its creatures load off the server thread after the chunk itself, and the test server runs ticks as fast
                // as it can: wait for them by what has happened, not by a count of ticks.
                .thenWaitUntil(() -> h.assertTrue(netherReady(nether) && h.getLevel().areEntitiesLoaded(
                        net.minecraft.world.level.ChunkPos.asLong(BlockPos.containing(a.position().add(70, 0, 0)))), "Waiting for both spots to load"))
                .thenIdle(3)
                .thenExecute(() -> {
                    // However far behind he was: seventy blocks off, he crosses all the same.
                    peter[0].moveTo(a.position().add(70, 0, 0));
                    h.assertTrue(peter[0].crossesWith(a), "Following Ana");
                    travel(a, nether, Vec3.atBottomCenterOf(base.above()));
                    h.assertTrue(a.level() == nether && CompanionTravel.pending() == 1, "Ana is in the Nether, and he is to cross with her");
                    CompanionTravel.flush();
                    h.assertTrue(peter[0].isRemoved() && PeterData.get(server).world() == Level.NETHER, "He has gone, and his world remembers where");
                })
                // Somewhere nobody has been, the chunk's creatures load a moment after the chunk itself.
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).level() == nether,
                        "Waiting for him in the Nether: " + PeterHome.status(server)))
                .thenExecute(() -> {
                    CompanionEntity there = PeterHome.find(server);
                    h.assertTrue(there.distanceTo(a) < 3 && there.order() == CompanionEntity.Order.FOLLOW && a.getUUID().equals(there.leader()),
                            "He steps out beside her, still following her: " + there.distanceTo(a));
                    peter[0] = there;
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    // Told to wait, he stays where he is.
                    peter[0].waitHere();
                    h.assertTrue(!peter[0].crossesWith(a), "Waiting, he doesn't cross");
                    peter[0].follow(a);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    travel(a, h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)).getBottomCenter());
                    CompanionTravel.flush();
                })
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).level() == h.getLevel()
                        && PeterHome.find(server).distanceTo(a) < 3, "Waiting for him back beside her: " + PeterHome.status(server)))
                .thenExecute(clean)
                .thenSucceed();
    }

    /**
     * Whatever kept a follower from crossing with its leader, it ends up beside them: a leader high in the air, Claire
     * beaten as they left, a body whose chunk had unloaded, and a fall into the void.
     */
    @GameTest(template = "rewind_empty", batch = "companion.promise", timeoutTicks = 4000)
    public static void whateverComesBetweenThemTheyEndUpBesideTheirLeader(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        boolean wasWon = WayBackData.get(server).won();
        Friend a = player(h, "cq-ana", new BlockPos(2, 2, 2));
        Vec3 start = a.position();
        Runnable clean = () -> {
            VillageTickets.release("test:companion.promise");
            cleanUp(server, wasWon, -1, a);
        };
        h.runAtTickTime(3997, () -> com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("COMPANION_TIMEOUT Peter {}; Claire {}", PeterHome.status(server), ClaireHome.status(server)));
        h.runAtTickTime(3998, clean);
        guarded(clean, () -> {
            netherSpot(nether, "test:companion.promise");
            PeterHome.reset(server);
            ClaireStory.reset(server);
            WayBackData.get(server).win();
            PeterHome.summon(a);
            ClaireStory.freeNow(a);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(netherReady(nether) && ClaireHome.find(server) != null, "Waiting for the Nether spot to load"))
                .thenIdle(3)
                .thenExecute(() -> guarded(clean, () -> {
                    CompanionEntity peter = PeterHome.find(server), claire = ClaireHome.find(server);
                    h.assertTrue(CompanionTravel.beside(h.getLevel(), start.add(0, 40, 0), peter, CompanionTravel.DROP) == null
                            && CompanionTravel.beside(h.getLevel(), start.add(0, 3, 0), peter, CompanionTravel.DROP) != null,
                            "Nowhere to stand under a leader high in the air; under one gliding low, there is");
                    // Claire is beaten as Ana leaves, and Ana arrives high above the platform: neither can cross yet.
                    claire.hurt(h.getLevel().damageSources().generic(), 10_000);
                    h.assertTrue(GuardianDown.down(claire), "Claire is down");
                    travel(a, nether, onNetherSpot().add(0, 20, 0));
                    CompanionTravel.flush();
                    h.assertTrue(PeterHome.find(server) == peter && peter.level() == h.getLevel() && peter.order() == CompanionEntity.Order.FOLLOW,
                            "Nowhere to stand by her yet: he stays where he is, still following: " + PeterHome.status(server));
                    CompanionTravel.watch(server);
                    h.assertTrue(VillageTickets.held("companion:peter") && VillageTickets.held("companion:claire"), "The ground under both is held meanwhile");
                    a.moveTo(onNetherSpot());
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && beside(ClaireHome.find(server), a),
                        "Waiting for both beside her in the Nether: Peter " + PeterHome.status(server) + "; Claire " + ClaireHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    CompanionTravel.watch(server);
                    h.assertTrue(!VillageTickets.held("companion:peter") && !VillageTickets.held("companion:claire"), "Beside her, nothing needs holding");
                    // Into the void: home, and from there straight back to her.
                    CompanionEntity peter = PeterHome.find(server);
                    peter.hurt(nether.damageSources().fellOutOfWorld(), 4);
                    h.assertTrue(peter.isRemoved() && PeterData.get(server).order().equals("FOLLOW") && PeterData.get(server).world() == h.getLevel().dimension(),
                            "Out of the void he is at home, still following: " + PeterHome.status(server));
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && a.level() == nether, "Waiting for him back from the void: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    // His chunk has unloaded before she goes, and his body isn't in it when it is held: he is still found a way back.
                    PeterHome.find(server).remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    travel(a, h.getLevel(), start);
                    CompanionTravel.flush();
                    for (int i = 0; i * CompanionTravel.WATCH_EVERY <= CompanionTravel.HOLD_TICKS; i++) CompanionTravel.watch(server);
                    h.assertTrue(PeterData.get(server).dead(), "Not found: on his way home");
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && beside(ClaireHome.find(server), a),
                        "Waiting for both beside her again: Peter " + PeterHome.status(server) + "; Claire " + ClaireHome.status(server)))
                // She leaves the Nether and stays high in the air for longer than an empty world goes on ticking
                // (300 ticks without a player in it): they are still on their way when she lands.
                .thenExecute(() -> guarded(clean, () -> travel(a, nether, onNetherSpot())))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && beside(ClaireHome.find(server), a) && a.level() == nether,
                        "Waiting for both in the Nether once more: Peter " + PeterHome.status(server) + "; Claire " + ClaireHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> travel(a, h.getLevel(), start.add(0, 40, 0))))
                .thenIdle(400)
                .thenExecute(() -> guarded(clean, () -> {
                    h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).level() == nether && ClaireHome.find(server) != null && ClaireHome.find(server).level() == nether,
                            "Nowhere to stand by her: they wait in the Nether: " + PeterHome.status(server));
                    a.moveTo(start);
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && beside(ClaireHome.find(server), a) && a.level() == h.getLevel(),
                        "Waiting for both out of a Nether nobody is in: Peter " + PeterHome.status(server) + "; Claire " + ClaireHome.status(server)))
                .thenExecute(clean)
                .thenSucceed();
    }

    /**
     * While the one they follow is somewhere they can't be (offline, dead, a story place), they wait at home without
     * giving up on them, asleep at night; when they can, they go to them, and any other order ends it.
     */
    @GameTest(template = "rewind_empty", batch = "companion.apart", timeoutTicks = 4000)
    public static void theyWaitAtHomeForALeaderTheyCantBeWith(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel(), nether = server.getLevel(Level.NETHER), past = server.getLevel(ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("heroesevolved", "night_three")));
        long dayTime = level.getDayTime();
        Friend a = player(h, "cw-ana", new BlockPos(2, 2, 2)), b = player(h, "cw-ben", new BlockPos(3, 2, 2));
        Vec3 start = a.position();
        Runnable clean = () -> {
            VillageTickets.release("test:companion.apart");
            cleanUp(server, WayBackData.get(server).won(), dayTime, a, b);
        };
        h.runAtTickTime(3997, () -> com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("COMPANION_TIMEOUT Peter {}; Claire {}", PeterHome.status(server), ClaireHome.status(server)));
        h.runAtTickTime(3998, clean);
        BlockPos home = bed(h, new BlockPos(9, 2, 9));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tickets(level, home) == 1, "Waiting for the bed's home point"))
                .thenExecute(() -> guarded(clean, () -> {
                    netherSpot(nether, "test:companion.apart");
                    PeterHome.reset(server);
                    PeterHome.summon(a);
                    CompanionEntity peter = PeterHome.find(server);
                    peter.claimBed(home);
                    h.assertTrue(past != null && !CompanionTravel.mayFollow(Level.OVERWORLD, past.dimension())
                            && !CompanionTravel.mayFollow(Level.END, com.jayptucker.heroesevolved.newworld.NewWorld.WORLD)
                            && CompanionTravel.mayFollow(com.jayptucker.heroesevolved.newworld.NewWorld.WORLD, com.jayptucker.heroesevolved.newworld.NewWorld.NETHER)
                            && CompanionTravel.mayFollow(Level.NETHER, Level.END),
                            "Never into a story place, nor through the black hole on his own; anywhere else on the same side");
                }))
                .thenWaitUntil(() -> h.assertTrue(netherReady(nether), "Waiting for the Nether spot to load"))
                .thenExecute(() -> guarded(clean, () -> {
                    // She logs out at night: he holds his ground a moment, then waits at home, asleep.
                    level.setDayTime(level.getDayTime() / 24000 * 24000 + 14000);
                    a.gone = true;
                }))
                .thenIdle(20)
                .thenExecute(() -> guarded(clean, () -> h.assertTrue(PeterHome.find(server).order() == CompanionEntity.Order.FOLLOW && !PeterHome.find(server).keepsHome(),
                        "A moment first: she may be straight back: " + PeterHome.status(server))))
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server).isSleeping(), "Waiting for him to go to bed at home: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    CompanionEntity peter = PeterHome.find(server);
                    h.assertTrue(peter.keepsHome() && peter.order() == CompanionEntity.Order.FOLLOW && a.getUUID().equals(peter.leader()), "At home, still following Ana");
                    CompanionTravel.watch(server);
                    h.assertTrue(!VillageTickets.held("companion:peter"), "Home isn't held loaded for a leader who is away");
                    // She is back, in the Nether of all places: up, and to her side.
                    a.gone = false;
                    travel(a, nether, onNetherSpot());
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && a.level() == nether && !PeterHome.find(server).isSleeping(),
                        "Waiting for him beside her in the Nether: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    // Into a place he never enters: she is told where he will be, once.
                    a.heard.clear();
                    travel(a, past, new Vec3(.5, 100, .5));
                    h.assertTrue(CompanionTravel.pending() == 0 && a.heard("Peter can't follow you here"), "He doesn't cross, and she is told: " + a.heard);
                    CompanionTravel.watch(server);
                    h.assertTrue(VillageTickets.held("companion:peter"), "The ground under him is held until he is home");
                }))
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).level() == level && PeterHome.find(server).keepsHome()
                        && PeterHome.status(server).contains("waiting") && PeterHome.status(server).contains("who is in night_three"), "Waiting for him to wait at home: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    level.setDayTime(level.getDayTime() / 24000 * 24000 + 24000 + 1000);
                    travel(a, level, start);
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && !PeterHome.find(server).keepsHome(), "Waiting for him beside her again: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    // She dies: he waits for her too; Ben asks him along meanwhile, and that is the end of it.
                    a.setHealth(0);
                    h.assertTrue(PeterHome.status(server).contains("who is dead"), "Waiting for her: " + PeterHome.status(server));
                    PeterHome.find(server).follow(b);
                    a.setHealth(20);
                }))
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertTrue(beside(PeterHome.find(server), b), "Whoever asked last leads him");
                    clean.run();
                })
                .thenSucceed();
    }

    /**
     * Another mod turns him away as he arrives in another world: he isn't left in no world at all, but is put back at
     * home and goes on to his leader. And a second body with his id (a crash between two saves) never joins him.
     */
    @GameTest(template = "rewind_empty", batch = "companion.refused", timeoutTicks = 4000)
    public static void turnedAwayAtTheDoorHeStillReachesHisLeaderAndThereIsOnlyOneOfHim(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        Friend a = player(h, "cr-ana", new BlockPos(2, 2, 2));
        int[] refusals = {1};
        CompanionEntity[] old = new CompanionEntity[1];
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity() instanceof CompanionEntity && event.getLevel() == nether && refusals[0]-- > 0) event.setCanceled(true);
        };
        Runnable clean = () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(refuse);
            VillageTickets.release("test:companion.refused");
            cleanUp(server, WayBackData.get(server).won(), -1, a);
        };
        h.runAtTickTime(3997, () -> com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("COMPANION_TIMEOUT Peter {}; Claire {}", PeterHome.status(server), ClaireHome.status(server)));
        h.runAtTickTime(3998, clean);
        guarded(clean, () -> {
            netherSpot(nether, "test:companion.refused");
            PeterHome.reset(server);
            PeterHome.summon(a);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(netherReady(nether), "Waiting for the Nether spot to load"))
                .thenExecute(() -> guarded(clean, () -> {
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, refuse);
                    travel(a, nether, onNetherSpot());
                    CompanionTravel.flush();
                    h.assertTrue(refusals[0] == 0 && PeterHome.find(server) == null && PeterData.get(server).dead() && PeterData.get(server).order().equals("FOLLOW"),
                            "Turned away: in no world, so on his way home: " + PeterHome.status(server));
                }))
                .thenWaitUntil(() -> h.assertTrue(beside(PeterHome.find(server), a) && a.level() == nether, "Waiting for him beside her after all: " + PeterHome.status(server)))
                .thenExecute(() -> guarded(clean, () -> {
                    CompanionEntity peter = PeterHome.find(server), copy = com.jayptucker.heroesevolved.registry.ModEntities.COMPANION.get().create(h.getLevel());
                    copy.restoreFrom(peter);
                    copy.moveTo(h.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
                    h.assertTrue(copy.getUUID().equals(peter.getUUID()) && !h.getLevel().addFreshEntity(copy) && PeterHome.find(server) == peter, "Only one of him");
                    // Given up for lost and replaced, then back after all: the old body goes.
                    PeterData.get(server).respawned(UUID.randomUUID());
                    h.assertTrue(!PeterHome.own(peter), "He isn't the world's own any more");
                    old[0] = peter;
                }))
                .thenWaitUntil(() -> h.assertTrue(old[0].isRemoved(), "Waiting for the old body to go"))
                .thenExecute(clean)
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.unload", timeoutTicks = 400)
    public static void anUnloadIsNotADeathAndOneLostComesHomeStillFollowing(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Friend a = player(h, "cu-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, WayBackData.get(server).won(), -1, a);
        h.runAtTickTime(398, clean);
        CompanionEntity[] peter = new CompanionEntity[1];
        guarded(clean, () -> {
            PeterHome.reset(server);
            PeterHome.summon(a);
            peter[0] = PeterHome.find(server);
        });
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    peter[0].moveTo(a.position().add(6, 0, 0));
                    BlockPos was = peter[0].blockPosition();
                    // His chunk unloads under him (and, here, keeps nothing).
                    peter[0].remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    PeterData data = PeterData.get(server);
                    h.assertTrue(!data.dead() && was.equals(data.at()), "Not dead; where he was is remembered: " + data.at());
                    CompanionTravel.watch(server);
                    h.assertTrue(CompanionTravel.holding(CompanionEntity.Role.PETER) && PeterHome.status(server).contains("held loaded"),
                            "His last chunk is held loaded so he can catch up: " + PeterHome.status(server));
                    for (int i = 0; i * CompanionTravel.WATCH_EVERY <= CompanionTravel.HOLD_TICKS; i++) CompanionTravel.watch(server);
                    h.assertTrue(data.dead() && !CompanionTravel.holding(CompanionEntity.Role.PETER), "Not found: he is lost, and on his way home");
                })
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null, "Waiting for him to be back at home"))
                .thenExecute(() -> {
                    CompanionEntity back = PeterHome.find(server);
                    h.assertTrue(back.order() == CompanionEntity.Order.FOLLOW && a.getUUID().equals(back.leader()) && back.distanceToSqr(Vec3.atBottomCenterOf(back.home())) < 9,
                            "Back at home, and still following Ana: " + PeterHome.status(server));
                    // Killed is not lost: as a player respawns, he is back in his bed and stays there.
                    back.kill();
                    h.assertTrue(PeterData.get(server).dead() && PeterData.get(server).order().equals("HOME") && PeterData.get(server).leader() == null, "Killed, he follows nobody");
                })
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).order() == CompanionEntity.Order.HOME, "Waiting for him to be back in his bed"))
                .thenExecute(clean)
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.down", timeoutTicks = 300)
    public static void peterMendsInHisBedAndClaireGetsStraightBackUp(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        boolean wasWon = WayBackData.get(server).won();
        Friend a = player(h, "cd-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, wasWon, -1, a);
        h.runAtTickTime(298, clean);
        BlockPos home = bed(h, new BlockPos(9, 2, 9));
        CompanionEntity[] both = new CompanionEntity[2];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tickets(level, home) == 1, "Waiting for the bed's home point"))
                .thenExecute(() -> {
                    PeterHome.reset(server);
                    ClaireStory.reset(server);
                    WayBackData.get(server).win();
                    PeterHome.summon(a);
                    both[0] = PeterHome.find(server);
                    both[0].claimBed(home);
                    both[0].follow(a);
                    ClaireStory.freeNow(a);
                    both[1] = ClaireHome.find(server);
                    h.assertTrue(both[1] != null && both[1].order() == CompanionEntity.Order.FOLLOW, "Claire follows Ana");
                    // What kills Peter only puts Claire down: a drained body.
                    both[1].addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jayptucker.heroesevolved.registry.ModItems.DRAINED, 200));
                    both[1].hurt(level.damageSources().generic(), 10_000);
                    h.assertTrue(both[1].isAlive() && GuardianDown.down(both[1]) && GuardianDown.left(both[1]) <= 60,
                            "Drained, Claire is only down, and not for long: " + GuardianDown.left(both[1]));
                    both[0].hurt(level.damageSources().generic(), 10_000);
                    h.assertTrue(both[0].isAlive() && GuardianDown.down(both[0]), "Peter is down");
                })
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server).isSleeping(), "Waiting for Peter to fold home to his bed: " + PeterHome.status(server)))
                .thenExecute(() -> {
                    CompanionEntity p = PeterHome.find(server);
                    h.assertTrue(GuardianDown.down(p) && home.equals(p.getSleepingPos().orElse(null)) && PeterHome.status(server).contains("mending"),
                            "He mends asleep in his own bed: " + PeterHome.status(server));
                    CompanionEntity c = ClaireHome.find(server);
                    h.assertTrue(c.order() == CompanionEntity.Order.FOLLOW, "Claire carries on following");
                    GuardianDown.revive(p);
                    h.assertTrue(!p.isSleeping() && p.order() == CompanionEntity.Order.HOME, "Up, he is at home");
                })
                .thenWaitUntil(() -> h.assertTrue(ClaireHome.find(server) != null && !GuardianDown.down(ClaireHome.find(server)), "Waiting for Claire to get up: " + ClaireHome.status(server)))
                .thenExecute(() -> {
                    h.assertTrue(ClaireHome.find(server).order() == CompanionEntity.Order.FOLLOW, "Up where she fell, still following Ana");
                    // Only the void and a command end her.
                    CompanionEntity c = ClaireHome.find(server);
                    c.kill();
                    h.assertTrue(!c.isAlive() && ClaireData.get(server).dead(), "A command ends her (for now)");
                    clean.run();
                })
                .thenSucceed();
    }

    /**
     * A singleplayer world closed while they are marked dead: the next one's ticks start again from nothing, so the tick
     * they died on goes with it. They are back at once, not once the new world has run as long as the old one had.
     */
    @GameTest(template = "rewind_empty", batch = "companion.reopened", timeoutTicks = 90)
    public static void aWorldClosedWhileTheyAreDeadBringsThemStraightBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        Friend a = player(h, "cr-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, wasWon, -1, a);
        h.runAtTickTime(88, clean);
        CompanionEntity[] both = new CompanionEntity[2];
        guarded(clean, () -> {
            PeterHome.reset(server);
            ClaireStory.reset(server);
            WayBackData.get(server).win();
            PeterHome.summon(a);
            ClaireStory.freeNow(a);
            both[0] = PeterHome.find(server);
            both[1] = ClaireHome.find(server);
            h.assertTrue(both[0] != null && both[1] != null, "Both are here");
            both[0].kill();
            both[1].kill();
            h.assertTrue(PeterData.get(server).dead() && ClaireData.get(server).dead(), "A command kills them");
            var closing = new net.neoforged.neoforge.event.server.ServerStoppingEvent(server);
            PeterHome.stop(closing);
            ClaireHome.stop(closing);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(PeterHome.find(server) != null && PeterHome.find(server) != both[0]
                        && ClaireHome.find(server) != null && ClaireHome.find(server) != both[1], "Waiting for them to be back at home"))
                .thenExecute(clean)
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.claire", timeoutTicks = 200)
    public static void claireMendsHerFriendsAndCatchesADeath(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean wasWon = WayBackData.get(server).won();
        Friend a = player(h, "cc-ana", new BlockPos(2, 2, 2)), stranger = player(h, "cc-sam", new BlockPos(3, 2, 2));
        Runnable clean = () -> cleanUp(server, wasWon, -1, a, stranger);
        h.runAtTickTime(198, clean);
        guarded(clean, () -> {
            ClaireStory.reset(server);
            CompanionFight.readyCatch();
            WayBackData.get(server).win();
            ClaireStory.freeNow(a);
            CompanionEntity c = ClaireHome.find(server);
            h.assertTrue(c.befriends(a) && !c.befriends(stranger), "Ana saved her; Sam is nobody's ally");
            a.setHealth(6);
            stranger.setHealth(6);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(a.getHealth() >= 10, "Waiting for Claire to mend Ana: " + a.getHealth()))
                .thenExecute(() -> {
                    h.assertTrue(stranger.getHealth() <= 6, "She mends only her friends");
                    h.assertTrue(!CompanionFight.catches(stranger, stranger.damageSources().generic()), "She doesn't catch a stranger");
                    h.assertTrue(!CompanionFight.catches(a, a.damageSources().genericKill()) && !CompanionFight.catches(a, a.damageSources().fellOutOfWorld()),
                            "Never against a command or the void");
                    a.setHealth(3);
                    a.hurt(a.damageSources().generic(), 1000);
                    h.assertTrue(a.isAlive() && a.getHealth() >= CompanionFight.CATCH_LEFT && a.heard("Claire catches"),
                            "A killing blow leaves Ana standing, and chat says why: " + a.getHealth());
                    h.assertTrue(!CompanionFight.catches(a, a.damageSources().generic()) && ClaireHome.status(server).contains("catches a death again"),
                            "Not again for a while: " + ClaireHome.status(server));
                    clean.run();
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "companion.fight", timeoutTicks = 100)
    public static void theirBlowsAreStorySafe(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        Friend a = player(h, "cf-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, WayBackData.get(server).won(), -1, a);
        guarded(clean, () -> {
            PeterHome.reset(server);
            PeterHome.summon(a);
            CompanionEntity peter = PeterHome.find(server);
            var g = GiftedMobs.of(peter);
            h.assertTrue(CompanionFight.blow(a, 9) == 0 && !com.jayptucker.heroesevolved.gifted.MobMoves.foe(g, a), "Never a player, whatever PvP allows");
            // Two crossing together step out on either side of their leader, never inside each other.
            CompanionEntity claire = com.jayptucker.heroesevolved.registry.ModEntities.COMPANION.get().create(level);
            claire.role(CompanionEntity.Role.CLAIRE);
            Vec3 his = CompanionTravel.beside(level, a.position(), peter, 0), hers = CompanionTravel.beside(level, a.position(), claire, 0);
            h.assertTrue(his.distanceTo(hers) > 2 && his.distanceTo(a.position()) < 2 && hers.distanceTo(a.position()) < 2,
                    "Beside her, apart: " + his + " and " + hers);
            Zombie zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(h.absolutePos(new BlockPos(5, 2, 5)).getBottomCenter());
            zombie.setNoAi(true);
            level.addFreshEntity(zombie);
            h.assertTrue(peter.foe(zombie) && CompanionFight.blow(zombie, 9) == 9, "A monster takes the whole blow");
            // A fight Ana started stays hers.
            zombie.hurt(level.damageSources().playerAttack(a), 1);
            CompanionFight.strike(peter, zombie, 1000);
            h.assertTrue(zombie.isDeadOrDying() && zombie.getKillCredit() == a, "The kill he finished is Ana's: " + zombie.getKillCredit());
            // A boss: a share, never its last stretch.
            var wither = EntityType.WITHER.create(level);
            float max = wither.getMaxHealth();
            h.assertTrue(CompanionFight.boss(wither) && Math.abs(CompanionFight.blow(wither, 30) - Math.min(30 * CompanionFight.BOSS_SHARE, max * CompanionFight.BOSS_BLOW)) < .01,
                    "A third of the blow, at most a twentieth of its health: " + CompanionFight.blow(wither, 30));
            wither.setHealth(max * CompanionFight.BOSS_FLOOR + 1);
            h.assertTrue(Math.abs(CompanionFight.blow(wither, 30) - 1) < .01, "Never below its last stretch: " + CompanionFight.blow(wither, 30));
            wither.setHealth(max * CompanionFight.BOSS_FLOOR);
            h.assertTrue(CompanionFight.blow(wither, 30) == 0 && CompanionFight.leaves(wither) && !com.jayptucker.heroesevolved.gifted.MobMoves.foe(g, wither),
                    "Its last stretch is left to the players");
            wither.discard();
            // A creeper that went for him breaks nothing; one that didn't does.
            BlockPos dirt = h.absolutePos(new BlockPos(8, 2, 8));
            level.setBlock(dirt, Blocks.DIRT.defaultBlockState(), 3);
            Creeper after = EntityType.CREEPER.create(level);
            after.moveTo(Vec3.atBottomCenterOf(dirt.above()));
            after.setTarget(peter);
            level.explode(after, after.getX(), after.getY(), after.getZ(), 2, Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "A creeper after him leaves the ground alone");
            Creeper wild = EntityType.CREEPER.create(level);
            wild.moveTo(Vec3.atBottomCenterOf(dirt.above()));
            level.explode(wild, wild.getX(), wild.getY(), wild.getZ(), 2, Level.ExplosionInteraction.TNT);
            h.assertTrue(!level.getBlockState(dirt).is(Blocks.DIRT), "Another creeper's blast still breaks it");
            after.discard();
            wild.discard();
        });
        clean.run();
        h.succeed();
    }

    private static void power(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(power));
    }

    /**
     * Peter answers a friend's danger only with a power near him that answers it ({@code Danger.answers}), without a
     * block; and Peter and Claire weigh a third of a fighter each in a boss's party (docs/time-travel-plan.md, "Peter's
     * pick and the boss scaling").
     */
    @GameTest(template = "rewind_empty", batch = "companion.pick", timeoutTicks = 100)
    public static void peterAnswersWithWhatIsNearAndTheyCountInAParty(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Friend a = player(h, "cp-ana", new BlockPos(2, 2, 2));
        Runnable clean = () -> cleanUp(server, WayBackData.get(server).won(), -1, a);
        guarded(clean, () -> {
            PeterHome.reset(server);
            ClaireStory.reset(server);
            PeterHome.summon(a);
            CompanionEntity peter = PeterHome.find(server);
            var gift = GiftedMobs.of(peter);
            // Burning to death beside him, with lightning as her power: lightning, the throw and flight answer no fire.
            power(a, com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID);
            a.setHealth(3);
            a.setRemainingFireTicks(200);
            peter.answeredAt = -1000;
            h.assertTrue(PeterPick.peril(a) == com.jayptucker.heroesevolved.intro.Danger.Peril.FIRE, "She is burning to death");
            h.assertTrue(!PeterPick.answer(peter) && a.isOnFire(), "No power near him answers fire, so he can't put her out");
            // Her own power can: he copies it from her and the flames go out.
            power(a, com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID);
            peter.answeredAt = -1000;
            BlockPos under = a.blockPosition();
            h.assertTrue(PeterPick.answer(peter) && !a.isOnFire() && a.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)
                            && gift.power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID),
                    "He copies her water and puts her out: " + gift.power());
            h.assertTrue(h.getLevel().getBlockState(under).isAir(), "Not a block placed");
            h.assertTrue(!PeterPick.answer(peter), "Once a second at most");
            // No lock, no danger: as before, the foe's power, else hers.
            Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
            zombie.moveTo(h.absolutePos(new BlockPos(5, 2, 5)).getBottomCenter());
            h.assertTrue(PeterPick.against(peter, zombie).power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID)
                    && PeterPick.against(peter, zombie).from() == a, "A foe with no power: he copies his leader's");
            // A drone is out of reach: water hits there strongly, and hers comes before his own.
            var drone = com.jayptucker.heroesevolved.registry.ModEntities.COMPANY_DRONE.get().create(h.getLevel());
            drone.moveTo(h.absolutePos(new BlockPos(5, 8, 5)).getBottomCenter());
            h.getLevel().addFreshEntity(drone);
            var keyed = PeterPick.against(peter, drone);
            h.assertTrue(PeterPick.lockOf(drone) == com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH
                    && keyed.power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID) && keyed.from() == a,
                    "Against a lock, the strongest hitting key near him, hers first: " + keyed.power());
            // A shapeshifter only reaches it well: his own flight reaches it strongly, and a strong key beats a good one.
            power(a, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SHAPESHIFTING_ID);
            var pick = PeterPick.against(peter, drone);
            h.assertTrue(pick.power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.FLIGHT_ID) && pick.from() == null,
                    "A strong key of his own beats her good one: " + pick.power());
            gift.imprint(pick.power(), null);
            float factor = com.jayptucker.heroesevolved.combat.BossLocks.hitFactor(h.getLevel().damageSources().mobAttack(peter),
                    com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH);
            h.assertTrue(factor == com.jayptucker.heroesevolved.combat.BossLocks.STRONG_HITS, "His hits count with the key: " + factor);
            h.assertTrue(CompanionFight.boss(drone), "A lock target is part of its boss: the share and the line hold");
            drone.discard();
            // A boss's party: each following companion weighs a third of a fighter; one told to wait, nothing.
            ClaireStory.freeNow(a);
            float both = com.jayptucker.heroesevolved.combat.BossScaling.companionWeight(List.of(a));
            h.assertTrue(Math.abs(both - 2 * com.jayptucker.heroesevolved.combat.BossScaling.COMPANION) < 1e-4, "Peter and Claire: two thirds of a fighter, " + both);
            peter.waitHere();
            float one = com.jayptucker.heroesevolved.combat.BossScaling.companionWeight(List.of(a));
            h.assertTrue(Math.abs(one - com.jayptucker.heroesevolved.combat.BossScaling.COMPANION) < 1e-4, "Waiting, he isn't in her fight: " + one);
            var strengths = new java.util.HashMap<UUID, Float>();
            com.jayptucker.heroesevolved.combat.BossScaling.companions(List.of(a), strengths);
            h.assertTrue(strengths.size() == 1 && strengths.containsKey(ClaireHome.find(server).getUUID()), "Claire joins a boss's strengths by her own id");
        });
        clean.run();
        h.succeed();
    }
}
