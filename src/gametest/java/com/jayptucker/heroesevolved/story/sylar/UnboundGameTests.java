package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.time.OwnClock;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TemporalMobTime;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import othermod.Traps;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.SylarCollectionGameTests.*;

/**
 * Nothing but a power holds Sylar ({@link Unbound}, {@link Meddling}, {@code time/OwnClock}; the user, December 24, 2026):
 * every way another mod takes hold of a creature ({@code othermod/Traps}, which stands outside this mod's packages as a real
 * one does), a cage of blocks, whom he goes for after and the throw; stopped and slowed time; and a Super, which does hold
 * him. In the duel, his hall and the frozen city; the End's are in {@code InheritanceUnboundGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class UnboundGameTests {
    private UnboundGameTests() {}

    /** The duel, past its talk, with nothing of his own coming for {@code rest} ticks. */
    private static SylarEntity duel(GameTestHelper h, ServerPlayer lead, int rest) {
        SylarDuel.reset();
        SylarSightings.reset();
        OwnClock.clear();
        SylarData data = wake(h, lead);
        SylarStory.out(lead.getServer());
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(lead, HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get());
        data.stalk(lead.getUUID()).sightings = SylarStalk.before();
        // He steps out of things to anywhere eleven blocks round whoever he is after, well past the arena: ground that isn't
        // ticking yet there held him still for half a test once (his own ticks: 17 of 30).
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 12));
        List<BlockPos> ground = new ArrayList<>();
        for (int x = -24; x <= 24; x += 16) for (int z = -24; z <= 24; z += 16) ground.add(at.offset(x, 0, z));
        LoadedGround.hold(h, ground.toArray(BlockPos[]::new));
        h.assertTrue(SylarDuel.begin(lead, Vec3.atBottomCenterOf(at)), "The duel starts");
        SylarDuel.skipTalk();
        SylarDuel.holdOff(rest);
        return SylarDuel.sylar();
    }

    private static void over(GameTestHelper h, ServerPlayer... players) {
        Traps.STASIS.clear();
        SylarDuel.reset();
        OwnClock.clear();
        Dampening.clear();
        for (ServerPlayer p : players) { TimeStopService.stop(p); TimeSlowService.stop(p); }
        reset(h);
        remove(players);
    }

    /** Runs {@code step}, and cleans up if it fails. */
    private static Runnable step(GameTestHelper h, Runnable step, ServerPlayer... players) {
        return () -> { try { step.run(); } catch (RuntimeException | AssertionError error) { over(h, players); throw error; } };
    }

    private static void at(ServerPlayer p, Vec3 to) { p.teleportTo((ServerLevel) p.level(), to.x, to.y, to.z, 0, 0); p.setDeltaMovement(Vec3.ZERO); }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_doors", timeoutTicks = 200)
    public static void noOtherModTakesHoldOfHimButAPowerDoes(GameTestHelper h) {
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-doors");
        SylarEntity s;
        try {
            s = duel(h, p, 100_000);
            ServerLevel level = p.serverLevel();
            Traps.takes(s);
            h.assertTrue(!s.isRemoved() && SylarDuel.running(), "Taken out of the world, he is still standing there");
            Boat boat = EntityType.BOAT.create(level);
            boat.setPos(s.position().add(1, 0, 0));
            level.addFreshEntity(boat);
            h.assertTrue(!Traps.seats(s, boat) && !s.isPassenger() && boat.getDeltaMovement().horizontalDistance() > .5, "He shoves the boat off");
            boat.discard();
            Traps.leads(s, p);
            h.assertTrue(!s.isLeashed(), "nor leads him");
            h.assertTrue(!Traps.roots(s, p) && !s.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Their root doesn't take");
            h.assertTrue(Traps.poisons(s, p) && s.hasEffect(MobEffects.POISON), "What only hurts still does");
            s.removeAllEffects();
            Traps.switchesOff(s);
            h.assertTrue(!s.isNoAi(), "Nobody switches his mind off");
            Traps.weighs(s);
            h.assertTrue(Traps.sendsAway(s, level.getServer().getLevel(net.minecraft.world.level.Level.NETHER)) == null && s.level() == level && !s.isRemoved(), "Nobody sends him to another world");
            SylarEntity copy = ModEntities.SYLAR.get().create(level);
            copy.setPos(s.position());
            h.assertTrue(!Traps.letsOut(level, copy), "A copy let out of somebody's jar is nobody");
            s.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(.25, .05, .25));
            Vec3 was = s.position();
            s.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(.2, 0, 0));
            h.assertTrue(Math.abs(s.getX() - was.x) > .19, "A web is nothing to him (" + (s.getX() - was.x) + ")");
            // Ours: a slow of this mod's own takes, as it does on any boss.
            h.assertTrue(s.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3), p) && s.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "A power still slows him");
        } catch (RuntimeException | AssertionError error) { over(h, p); throw error; }
        h.runAfterDelay(2, step(h, () -> {
            h.assertTrue(s.getAttribute(Attributes.MOVEMENT_SPEED).getModifiers().stream().noneMatch(m -> m.id().getNamespace().equals("othermod")), "Their weight comes off him");
            over(h, p);
            h.succeed();
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_jar", timeoutTicks = 500)
    public static void aJarUsedOnHimSendsHimToSomebodyElseAndThrowsWhoeverUsedIt(GameTestHelper h) {
        reset(h);
        ServerPlayer trapper = player(h, ModAbilities.PHASING_ID, 4, "unbound-trapper"), friend = player(h, ModAbilities.PHASING_ID, 7, "unbound-friend");
        SylarEntity s;
        try {
            s = duel(h, trapper, 100_000);
            Vec3 m = SylarDuel.middle();
            at(trapper, s.position().add(2, 0, 0));
            at(friend, m.add(-14, 0, 6));
            trapper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traps.JAR));
            Traps.JAR.caught = 0;
            trapper.interactOn(s, InteractionHand.MAIN_HAND);
            h.assertTrue(Traps.JAR.caught == 0 && !s.isRemoved(), "The jar never closes on him");
        } catch (RuntimeException | AssertionError error) { over(h, trapper, friend); throw error; }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(s.unbound().outs() == 1, "He steps out of it (" + s.unbound().status() + ", " + s.position() + ", " + SylarDuel.describe() + ")"))
                .thenExecute(step(h, () -> {
                    h.assertTrue(s.distanceTo(friend) < 8 && s.distanceTo(trapper) > 6, "beside the other one (" + s.distanceTo(friend) + ", " + s.distanceTo(trapper) + ")");
                    at(trapper, s.position().add(1.5, 0, 0));
                    h.assertTrue(s.unbound().prefers(List.of(trapper, friend)).equals(List.of(friend)), "and goes for them, however near the first one comes");
                    h.assertTrue(s.unbound().prefers(List.of(trapper)).equals(List.of(trapper)), "though alone with him there is nobody else");
                }, trapper, friend))
                .thenIdle(Unbound.AGAIN + 25)
                .thenExecute(step(h, () -> {
                    at(trapper, s.position().add(2, 0, 0));
                    trapper.interactOn(s, InteractionHand.MAIN_HAND);
                }, trapper, friend))
                .thenWaitUntil(() -> h.assertTrue(s.unbound().outs() == 2 && s.unbound().flinging(), "The second time, a ring closes under them"))
                .thenIdle(Unbound.FLING - 3)
                .thenExecute(step(h, () -> h.assertTrue(trapper.getDeltaMovement().y < .5, "Nothing before it seats"), trapper, friend))
                .thenWaitUntil(() -> h.assertTrue(trapper.getDeltaMovement().y > .9 && trapper.getDeltaMovement().horizontalDistance() > .8, "and they are thrown (" + trapper.getDeltaMovement() + ")"))
                .thenIdle(Unbound.AGAIN + 5)
                .thenExecute(step(h, () -> {
                    at(trapper, s.position().add(2, 0, 0));
                    s.unbound().launch(trapper);
                    at(trapper, trapper.position().add(0, 0, Unbound.FLING_RADIUS + 1));
                }, trapper, friend))
                .thenIdle(Unbound.FLING + 2)
                .thenExecute(step(h, () -> {
                    h.assertTrue(!s.unbound().flinging() && trapper.getDeltaMovement().y < .5, "Off the ring in time, nothing happens to them");
                    over(h, trapper, friend);
                }, trapper, friend))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_cage", timeoutTicks = 500)
    public static void walledInHeStepsOutUnlessTheWallsAreAPowers(GameTestHelper h) {
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-cage");
        SylarEntity s;
        List<BlockPos> cage = new ArrayList<>();
        BlockPos feet;
        try {
            s = duel(h, p, 100_000);
            feet = s.blockPosition();
            at(p, s.position().add(7, 0, 0));
            s.setPos(Vec3.atBottomCenterOf(feet));
            for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1)))
                if (at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() == feet.getY() + 2) cage.add(at.immutable());
            // First a power's: the same walls, put up as every power puts its walls up.
            for (BlockPos at : cage) h.assertTrue(TemporaryBlocks.place(p.serverLevel(), at, Blocks.PACKED_ICE.defaultBlockState(), 200, p), "The power's walls go up");
        } catch (RuntimeException | AssertionError error) { over(h, p); throw error; }
        Runnable clear = () -> { for (BlockPos at : cage) { TemporaryBlocks.restoreBlock(p.serverLevel(), at); p.serverLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); } };
        h.startSequence()
                .thenIdle(70)
                .thenExecute(step(h, () -> {
                    try {
                        h.assertTrue(s.unbound().outs() == 0 && s.blockPosition().equals(feet), "A power's walls hold him (" + s.position() + ")");
                        for (BlockPos at : cage) TemporaryBlocks.restoreBlock(p.serverLevel(), at);
                        s.setPos(Vec3.atBottomCenterOf(feet));
                        for (BlockPos at : cage) p.serverLevel().setBlock(at, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } catch (RuntimeException | AssertionError error) { clear.run(); throw error; }
                }, p))
                .thenIdle(70)
                .thenExecute(step(h, () -> {
                    try {
                        h.assertTrue(s.unbound().outs() >= 1 && !s.blockPosition().equals(feet), "Anybody else's don't (" + s.position() + ")");
                        h.assertTrue(p.serverLevel().getBlockState(cage.getFirst()).is(Blocks.OBSIDIAN), "and he leaves them standing");
                        h.assertTrue(Math.hypot(s.getX() - SylarDuel.middle().x, s.getZ() - SylarDuel.middle().z) < SylarDuel.RING, "on his own ground");
                    } finally { clear.run(); }
                    over(h, p);
                }, p))
                .thenSucceed();
    }

    /** December 24, 2026, in the user's pack: blinded, or in another mod's fence or post box, he stood there for good. */
    @GameTest(template = "rewind_empty", batch = "sylar.unbound_feet", timeoutTicks = 900)
    public static void whereHisFeetCannotSetOutHeStepsOutUnlessItIsAPowers(GameTestHelper h) {
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-feet");
        SylarEntity s;
        BlockPos feet;
        List<BlockPos> ground = new ArrayList<>();
        try {
            s = duel(h, p, 100_000);
            feet = BlockPos.containing(s.ring().middle());
            // The test's own floor is a few blocks wide and stands in the air: room enough to walk.
            for (BlockPos at : BlockPos.betweenClosed(feet.offset(-10, -1, -10), feet.offset(16, -1, 10)))
                if (p.serverLevel().getBlockState(at).isAir()) { ground.add(at.immutable()); p.serverLevel().setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS); }
            at(p, Vec3.atBottomCenterOf(feet).add(14, 0, 0));
            s.setPos(Vec3.atBottomCenterOf(feet));
            Traps.blinds(s);
        } catch (RuntimeException | AssertionError error) { over(h, p); throw error; }
        ServerLevel level = p.serverLevel();
        BlockPos beside = feet.offset(-1, 0, 0);
        Vec3 stands = Vec3.atBottomCenterOf(feet);
        int[] outs = {0};
        Runnable back = () -> { s.setPos(stands); s.setDeltaMovement(Vec3.ZERO); s.getNavigation().stop(); outs[0] = s.unbound().outs(); };
        Runnable clear = () -> {
            TemporaryBlocks.restoreBlock(level, beside);
            for (BlockPos at : ground) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        };
        java.util.function.Consumer<Runnable> checks = check -> { try { check.run(); } catch (RuntimeException | AssertionError error) { clear.run(); throw error; } };
        h.startSequence()
                .thenIdle(35)
                .thenExecute(step(h, () -> checks.accept(() -> {
                    h.assertTrue(s.getAttributeValue(Attributes.FOLLOW_RANGE) > 32, "Blinded by another mod, he sees as far as ever (" + s.getAttributeValue(Attributes.FOLLOW_RANGE) + ")");
                    h.assertTrue(s.unbound().outs() == 0 && s.position().distanceTo(stands) > 1, "and walks (" + s.position().subtract(stands) + ")");
                    // Nowhere to set out from, and a power's block at his side.
                    back.run();
                    Traps.walks(s, false);
                    h.assertTrue(TemporaryBlocks.place(level, beside, Blocks.PACKED_ICE.defaultBlockState(), 400, p), "A power's own goes up");
                }), p))
                .thenIdle(90)
                .thenExecute(step(h, () -> checks.accept(() -> {
                    h.assertTrue(s.unbound().outs() == outs[0] && s.position().distanceTo(stands) < 1, "A power's block may keep him (" + s.unbound().status() + ", " + s.position().subtract(stands) + ")");
                    TemporaryBlocks.restoreBlock(level, beside);
                    back.run();
                }), p))
                .thenIdle(70)
                .thenExecute(step(h, () -> checks.accept(() -> {
                    h.assertTrue(s.unbound().outs() > outs[0] && s.position().distanceTo(stands) > 1, "Nothing else does (" + s.unbound().status() + ", " + s.position().subtract(stands) + ")");
                    // Near enough for him to wait where he is: no reason to go.
                    at(p, stands.add(7, 0, 0));
                    back.run();
                }), p))
                .thenIdle(90)
                .thenExecute(step(h, () -> checks.accept(() -> {
                    h.assertTrue(s.unbound().outs() == outs[0], "With somebody near he only waits (" + s.unbound().status() + ")");
                    Traps.walks(s, true);
                    at(p, stands.add(14, 0, 0));
                    back.run();
                }), p))
                // On his way, and hopping in place in what holds him.
                .thenExecuteFor(70, step(h, () -> {
                    if (s.unbound().outs() > outs[0]) return;
                    s.setPos(stands.x, s.getY(), stands.z);
                    if (s.onGround()) s.setDeltaMovement(0, 0.42, 0);
                }, p))
                .thenExecute(step(h, () -> {
                    clear.run();
                    h.assertTrue(s.unbound().outs() > outs[0], "Hopping where he stands isn't walking (" + s.unbound().status() + ", " + s.position().subtract(stands) + ")");
                    over(h, p);
                }, p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_stasis", timeoutTicks = 300)
    public static void aStasisFieldOfTheirsNeverStopsHisTime(GameTestHelper h) {
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-stasis");
        SylarEntity s;
        int[] ticked = new int[1];
        try {
            s = duel(h, p, 100_000);
            at(p, s.position().add(6, 0, 0));
            ticked[0] = s.tickCount;
            Traps.STASIS.add(s.getUUID());
        } catch (RuntimeException | AssertionError error) { over(h, p); throw error; }
        h.runAfterDelay(30, step(h, () -> {
            h.assertTrue(s.tickCount >= ticked[0] + 28, "His own ticks run on (" + (s.tickCount - ticked[0]) + " of 30)");
            h.assertTrue(s.unbound().outs() >= 1, "and he leaves the place where somebody tried it");
            over(h, p);
            h.succeed();
        }, p));
    }

    /**
     * The real things, when the run has them ({@code -Pterralith=<folder with their jars>}, docs/agents/testing.md): Industrial
     * Foregoing's Mob Imprisonment Tool, used as a player uses it and then by its own code past every event, and its Stasis
     * Chamber working under him. Without the mod there is nothing to try, and {@link Traps} stands in for it above.
     */
    @GameTest(template = "rewind_empty", batch = "sylar.unbound_real", timeoutTicks = 700)
    public static void industrialForegoingsOwnTrapsDontHoldHim(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("industrialforegoing")) { h.succeed(); return; }
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-real");
        var tool = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("industrialforegoing:mob_imprisonment_tool"));
        var chamber = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("industrialforegoing:stasis_chamber"));
        SylarEntity s;
        BlockPos[] put = new BlockPos[1];
        int[] outs = new int[1];
        try {
            h.assertTrue(tool != net.minecraft.world.item.Items.AIR && chamber != Blocks.AIR, "Both are still called that");
            s = duel(h, p, 100_000);
            at(p, s.position().add(2, 0, 0));
            // It takes a pig, so it works here at all.
            var pig = EntityType.PIG.create(p.serverLevel());
            pig.setPos(p.position().add(0, 0, 1));
            p.serverLevel().addFreshEntity(pig);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
            p.interactOn(pig, InteractionHand.MAIN_HAND);
            h.assertTrue(pig.isRemoved(), "The tool takes a pig");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
            p.interactOn(s, InteractionHand.MAIN_HAND);
            h.assertTrue(!s.isRemoved(), "but not him");
            tool.interactLivingEntity(p.getMainHandItem(), p, s, InteractionHand.MAIN_HAND);
            h.assertTrue(!s.isRemoved() && SylarDuel.running(), "nor by its own code");
        } catch (RuntimeException | AssertionError error) { over(h, p); throw error; }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(s.unbound().outs() == 1, "He steps out of its reach"))
                .thenIdle(Unbound.AGAIN + 40)
                .thenExecute(step(h, () -> {
                    outs[0] = s.unbound().outs();
                    put[0] = s.blockPosition().below();
                    s.setPos(Vec3.atBottomCenterOf(s.blockPosition()));
                    p.serverLevel().setBlock(put[0], chamber.defaultBlockState(), Block.UPDATE_ALL);
                    var power = p.serverLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, put[0], net.minecraft.core.Direction.DOWN);
                    if (power != null) for (int i = 0; i < 200; i++) power.receiveEnergy(100_000, false);
                    h.assertTrue(power != null && power.getEnergyStored() > 0, "The chamber has power");
                }, p))
                .thenIdle(120)
                .thenExecute(step(h, () -> {
                    p.serverLevel().setBlock(put[0], Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    h.assertTrue(!s.isNoAi() && s.unbound().outs() > outs[0], "Its field doesn't hold him: " + s.unbound().status() + ", " + s.isNoAi());
                    over(h, p);
                }, p))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_time", timeoutTicks = 700)
    public static void stoppedTimeHasHimForASecondAndASuperForItsWhole(GameTestHelper h) {
        reset(h);
        ServerPlayer owner = player(h, ModAbilities.TIME_MANIPULATION_ID, 4, "unbound-time"), friend = player(h, ModAbilities.PHASING_ID, 7, "unbound-stopped");
        owner.setData(ModDataAttachments.TIME_INTRO_SEEN, true); // or their own awakening calls them away in the middle of this
        SylarEntity s;
        try {
            s = duel(h, owner, 100_000);
            at(owner, s.position().add(6, 0, 0));
            at(friend, s.position().add(-6, 0, 2));
            TimeStopService.start(owner, 5);
            h.assertTrue(TimeStopService.isStopped(s) && TimeStopService.isStopped(friend), "The stop has them both");
            h.assertTrue(TemporalMobTime.interval(s) == 0, "He is as still as anything in it");
        } catch (RuntimeException | AssertionError error) { over(h, owner, friend); throw error; }
        h.startSequence()
                .thenIdle(OwnClock.CATCH + 2)
                .thenExecute(step(h, () -> {
                    h.assertTrue(TimeStopService.hasActiveField(owner) && TemporalMobTime.advances(s), "A second later he moves in it");
                    h.assertTrue(TimeStopService.isStopped(friend), "though nobody else does");
                    h.assertTrue(s.unbound().prefers(List.of(friend, owner)).equals(List.of(owner)), "He goes for whoever stopped it");
                    friend.invulnerableTime = 0;
                    float hp = friend.getHealth();
                    friend.hurt(s.damageSources().mobAttack(s), 5);
                    h.assertTrue(friend.getHealth() == hp, "and never hurts whoever can't move in it");
                    TimeStopService.stop(owner);
                    TimeSlowService.start(owner, 2);
                    h.assertTrue(TemporalMobTime.interval(s) == 1, "Slowed time straight after doesn't catch him at all");
                    h.assertTrue(OwnClock.hold(s, 100) == 0 && !SpaceTimeService.suspend(owner, s, 100), "nor does a stasis");
                    TimeSlowService.stop(owner);
                    // A Super does, for what it asks, and not again straight after.
                    h.assertTrue(OwnClock.pin(s) && TemporalMobTime.interval(s) == 0 && !OwnClock.pin(s), "A Super stops him where he stands");
                }, owner, friend))
                .thenIdle(OwnClock.PIN - 4)
                .thenExecute(step(h, () -> h.assertTrue(OwnClock.superHeld(s) && s.unbound().outs() == 0, "He can't step out of that"), owner, friend))
                .thenIdle(6)
                .thenExecute(step(h, () -> h.assertTrue(TemporalMobTime.interval(s) == 1 && !OwnClock.pin(s), "until it lets go; and the next one, for a while, only hurts"), owner, friend))
                .thenIdle(OwnClock.LOOSE)
                .thenExecute(step(h, () -> {
                    TimeSlowService.start(owner, 2);
                    h.assertTrue(TemporalMobTime.interval(s) > 1, "In time, slowed time catches him again (" + OwnClock.status(s) + ", " + owner.position() + ", " + s.position() + ", " + SylarDuel.describe() + ")");
                }, owner, friend))
                .thenIdle(OwnClock.CATCH + 2)
                .thenExecute(step(h, () -> {
                    h.assertTrue(TimeSlowService.hasActiveField(owner) && TemporalMobTime.interval(s) == 1, "and lets him go in a second");
                    TimeSlowService.stop(owner);
                    // With his gifts shot off he is like anyone.
                    OwnClock.clear();
                    Dampening.quiet(owner, s, 400);
                    TimeStopService.start(owner, 5);
                }, owner, friend))
                .thenIdle(OwnClock.CATCH * 2)
                .thenExecute(step(h, () -> {
                    h.assertTrue(TimeStopService.hasActiveField(owner) && TimeStopService.isStopped(s), "Dampened, he stays stopped");
                    over(h, owner, friend);
                }, owner, friend))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_admin", timeoutTicks = 200)
    public static void theConsoleShowsWhatHoldsHimAndDoesEachOfIt(GameTestHelper h) {
        reset(h);
        ServerPlayer p = player(h, ModAbilities.PHASING_ID, 4, "unbound-admin");
        var server = p.getServer();
        try {
            var before = row(server, p);
            h.assertTrue(!before.active() && !before.canStart(), "Nothing to do while he fights nobody");
            SylarEntity s = duel(h, p, 100_000);
            at(p, s.position().add(4, 0, 0));
            var now = row(server, p);
            h.assertTrue(now.active() && now.canStart() && now.status().contains("Duel: nothing has tried to hold him"), now.status());
            h.assertTrue(AdminEvents.start(server, p, "sylarunbound", 2).contains("stands still") && OwnClock.superHeld(s), "Held as a Super holds him");
            h.assertTrue(AdminEvents.start(server, p, "sylarunbound", 2).contains("a moment ago"), "and not twice running");
            AdminEvents.cancel(server, p, "sylarunbound");
            h.assertTrue(!OwnClock.superHeld(s), "Let go");
            h.assertTrue(AdminEvents.start(server, p, "sylarunbound", 1).contains("closing") && s.unbound().flinging(), "The ring");
            h.assertTrue(AdminEvents.start(server, p, "sylarunbound", 0).contains("stepped out") && s.unbound().outs() == 1, "Out of it");
            h.assertTrue(row(server, p).status().contains("leaving unbound-admin alone"), row(server, p).status());
            AdminEvents.cancel(server, p, "sylarunbound");
            h.assertTrue(!s.unbound().flinging() && !row(server, p).status().contains("alone"), "and all of it forgotten");
        } finally { over(h, p); }
        h.succeed();
    }
    private static AdminStatePayload.EventEntry row(net.minecraft.server.MinecraftServer server, ServerPlayer p) {
        return AdminEvents.describe(server, p).stream().filter(e -> e.id().equals("sylarunbound")).findFirst().orElseThrow();
    }

    @GameTest(template = "rewind_empty", batch = "sylar.unbound_hall", timeoutTicks = 900)
    public static void inHisHallHeStepsOutOfACageToo(GameTestHelper h) {
        reset(h);
        ServerPlayer trapper = player(h, ModAbilities.PHASING_ID, 4, "unbound-hall"), friend = player(h, ModAbilities.PHASING_ID, 7, "unbound-hall2");
        SylarEntity[] s = new SylarEntity[1];
        List<BlockPos> cage = new ArrayList<>();
        try { s[0] = open(h, trapper); } catch (RuntimeException | AssertionError error) { over(h, trapper, friend); throw error; }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ready(s[0]), unready(s[0])))
                .thenExecute(step(h, () -> {
                    at(trapper, SylarGeometry.center().add(4, 0, 0));
                    at(friend, SylarGeometry.center().add(-13, 0, 0));
                    ServerLevel hall = (ServerLevel) s[0].level();
                    s[0].still(false);
                    s[0].holdOff(100_000);
                    BlockPos feet = s[0].blockPosition();
                    for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1)))
                        if ((at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() == feet.getY() + 2) && hall.getBlockState(at).isAir()) {
                            hall.setBlock(at, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                            cage.add(at.immutable());
                        }
                    s[0].unbound().walled(trapper);
                }, trapper, friend))
                .thenIdle(70)
                .thenExecute(step(h, () -> {
                    for (BlockPos at : cage) s[0].level().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    h.assertTrue(s[0].unbound().outs() >= 1 && s[0].distanceTo(friend) < 10 && SylarGeometry.onFloor(s[0].position()),
                            "He is beside the one who didn't build it (" + s[0].position() + ", " + s[0].unbound().status() + ")");
                    Traps.takes(s[0]);
                    h.assertTrue(!s[0].isRemoved() && CollectionArena.sylar() == s[0], "and no jar has him");
                    over(h, trapper, friend);
                }, trapper, friend))
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "frozencity.unbound", timeoutTicks = 1400)
    public static void inTheFrozenCityTheMomentIsHisAndOnlyASuperStopsHim(GameTestHelper h) {
        var server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        List<BlockPos> cage = new ArrayList<>();
        int[] ticks = new int[1];
        FrozenCityGameTests.toTheStab(h, owner, friend, "fc-unbound", 1400)
                .thenExecute(() -> {
                    OwnClock.clear();
                    SylarEntity s = FrozenCityFight.sylar();
                    h.assertTrue(OwnClock.hold(s, 100) == 0, "Nobody stops him in his own stopped moment");
                    Traps.takes(s);
                    h.assertTrue(!s.isRemoved() && !Traps.roots(s, friend[0]), "and nothing of another mod's holds him");
                    ticks[0] = FrozenCityFight.state().ticks;
                    h.assertTrue(OwnClock.pin(s), "A Super does");
                })
                .thenIdle(OwnClock.PIN - 6)
                .thenExecute(() -> h.assertTrue(FrozenCityFight.state().ticks <= ticks[0] + 1, "His whole fight waits with him (" + (FrozenCityFight.state().ticks - ticks[0]) + ")"))
                .thenIdle(12)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    h.assertTrue(f.ticks > ticks[0] + 1, "and goes on after");
                    f.transition = -1;
                    BlockPos feet = f.sylar.blockPosition();
                    f.sylar.setPos(Vec3.atBottomCenterOf(feet).add(0, f.sylar.getY() - feet.getY(), 0));
                    for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 3, 1)))
                        if ((at.getX() != feet.getX() || at.getZ() != feet.getZ() || at.getY() >= feet.getY() + 2) && f.level.getBlockState(at).isAir()) {
                            f.level.setBlock(at, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                            cage.add(at.immutable());
                        }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    FrozenCityFight.Fight f = FrozenCityFight.state();
                    for (BlockPos at : cage) f.level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    h.assertTrue(f.sylar.unbound().outs() >= 1, "Walled in, he steps out (" + f.sylar.position() + ", " + f.sylar.unbound().status() + ")");
                    OwnClock.clear();
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }
}
