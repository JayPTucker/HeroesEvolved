package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything slowed time catches runs at the field's one rate (December 2026, "bullets move a bit too fast, players can
 * move a bit too fast"): shots, a caught player's walking, jumping, item use and trigger, and the clock under the feet of
 * a guest the traveller lets move in their time.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SlowedTimeBalanceGameTests {
    /** Players kept in the player list (the server's spare rule and the picture walk it), taken out again at the end. */
    private static final class Scene implements AutoCloseable {
        final GameTestHelper h;
        final List<ServerPlayer> players = new ArrayList<>();
        Scene(GameTestHelper h) { this.h = h; }

        ServerPlayer player(boolean traveller, int x, int z) {
            var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), traveller ? "slow-traveller" : "slow-caught"));
            // Listed players are sent the time every second: without a channel the server crashes (previews.md).
            try {
                var connection = player.connection.getConnection();
                var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
            for (int dz = -1; dz <= 9; dz++)
                h.getLevel().setBlockAndUpdate(at.offset(0, -1, dz), Blocks.STONE.defaultBlockState());
            player.setPos(Vec3.atBottomCenterOf(at));
            player.setYRot(0);
            player.setXRot(0);
            if (traveller) {
                player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
                PlayerProgressionService.setLevel(player, 5);
            }
            PlayerList list = h.getLevel().getServer().getPlayerList();
            SlowedTimeBalanceGameTests.<List<ServerPlayer>>field(list, "players").add(player);
            SlowedTimeBalanceGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(player.getUUID(), player);
            players.add(player);
            START.put(player, player.position());
            settle(player);
            return player;
        }

        @Override public void close() {
            for (var player : players) {
                TimeStopService.stop(player); TimeSlowService.stop(player); TimeVeil.forget(player);
                PlayerTimeSlow.update(player);
            }
            PlayerList list = h.getLevel().getServer().getPlayerList();
            for (var player : players) {
                SlowedTimeBalanceGameTests.<List<ServerPlayer>>field(list, "players").remove(player);
                SlowedTimeBalanceGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(player.getUUID());
            }
            TimeFieldTestSupport.reset();
            TemporalVoiceState.publish(h.getLevel().getServer());
        }
    }

    /** The interval of {@code owner}'s live field (one tick in n). */
    private static int interval(ServerPlayer owner) {
        for (TimeFlow.Field field : TimeFlow.fields(owner.getServer()))
            if (field.owner().equals(owner.getUUID())) return field.interval();
        throw new AssertionError("No field for " + owner.getName().getString());
    }

    // ------------------------------------------------------------------
    // Shots
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.shots")
    public static void bulletsAndArrowsCrawlAtTheFieldsRateAtEveryLevel(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var owner = scene.player(true, 3, 3);
            double[] perLevel = new double[2];
            int[] levels = {1, 5};
            for (int i = 0; i < 2; i++) {
                TimeSlowService.start(owner, levels[i]);
                int n = interval(owner);
                Projectile bullet = (Projectile) PowerWeapons.testBullet(h.getLevel(), 0);
                if (bullet == null) { TimeSlowService.stop(owner); h.succeed(); return; }
                double moved = fly(h, bullet, owner.getEyePosition().add(0, 0, 4), new Vec3(0, 0, 60), 1);
                h.assertTrue(Math.abs(moved - Math.min(ProjectileTimeService.SHOT_CEILING / n, ProjectileTimeService.CATCH_SPEED)) < 1e-3,
                        "A bullet at Level " + levels[i] + " travels its ceiling over the field's rate (1/" + n + "): " + moved);
                h.assertTrue(Math.abs(moved - ProjectileTimeService.slowedSpeed(60, n)) < 1e-6, "The one shot rule says the same");
                perLevel[i] = moved;
                var arrow = new Arrow(EntityType.ARROW, h.getLevel());
                double arrowMoved = fly(h, arrow, owner.getEyePosition().add(1, 0, 4), new Vec3(0, 0, 1.2), 1);
                h.assertTrue(Math.abs(arrowMoved - Math.min(1.2 / n, ProjectileTimeService.CATCH_SPEED)) < .02,
                        "A slower arrow keeps the field's rate of its own speed: " + arrowMoved);
                TimeSlowService.stop(owner);
            }
            h.assertTrue(perLevel[1] < perLevel[0] * .5,
                    "A stronger field slows bullets further, as it slows everything else: " + perLevel[0] + " then " + perLevel[1]);
            h.succeed();
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.fuse")
    public static void anExplosiveRoundsFuseBurnsOnlyAsTheRoundCoversFullTicks(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var owner = scene.player(true, 3, 3);
            Projectile round = (Projectile) PowerWeapons.testBullet(h.getLevel(), 2);
            if (round == null) { h.succeed(); return; }
            try {
                var fuse = round.getClass().getDeclaredField("explosionDelayCount");
                fuse.setAccessible(true);
                fuse.setInt(round, 3);
                TimeSlowService.start(owner, 5); // Slowest: one tick in 20 (Trello #271)
                round.setPos(owner.getEyePosition().add(0, 0, 6));
                round.setDeltaMovement(new Vec3(0, 0, 40));
                h.getLevel().addFreshEntity(round);
                for (int i = 0; i < 8; i++) {
                    TimeStopService.shouldStopEntityTick(round);
                    round.tick();
                    ProjectileTimeService.afterTick(round);
                }
                h.assertTrue(!round.isRemoved() && fuse.getInt(round) == 3,
                        "Eight slowed ticks cover far less than one of the round's own: its three-tick fuse hasn't burned ("
                                + fuse.getInt(round) + ")");
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("TaCZ's round has no fuse field", e);
            } finally { round.discard(); }
            h.succeed();
        }
    }

    /** Puts {@code shot} at {@code from} flying {@code velocity}, runs {@code ticks} of it as the level would, and says how far it went. */
    private static double fly(GameTestHelper h, Projectile shot, Vec3 from, Vec3 velocity, int ticks) {
        shot.setPos(from);
        shot.setDeltaMovement(velocity);
        shot.setNoGravity(true);
        h.getLevel().addFreshEntity(shot);
        try {
            for (int i = 0; i < ticks; i++) {
                TimeStopService.shouldStopEntityTick(shot);
                shot.tick();
                ProjectileTimeService.afterTick(shot);
            }
            return shot.position().distanceTo(from) / ticks;
        } finally { shot.discard(); }
    }

    // ------------------------------------------------------------------
    // Caught players
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.players", timeoutTicks = 200)
    public static void aCaughtPlayerRunsJumpsAndFallsAtTheFieldsRate(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var owner = scene.player(true, 1, 1);
            var caught = scene.player(false, 7, 1);
            TimeSlowService.start(owner, 1);
            PlayerTimeSlow.update(owner);
            PlayerTimeSlow.update(caught);
            int n = interval(owner);
            h.assertTrue(PlayerTimeSlow.rate(owner) == 1 && Math.abs(PlayerTimeSlow.rate(caught) - 1D / n) < 1e-9,
                    "The traveller runs free; the caught player's time runs at the field's 1/" + n);
            h.assertTrue(PlayerTimeSlow.movementScale(caught) == 1,
                    "Their stride isn't cut as well, or they would cross the ground at the rate twice over");

            // A sprint: what the free traveller covers in 12 ticks, the caught player covers in 12 n.
            double free = run(owner, 12), slowed = run(caught, 12 * n);
            h.assertTrue(Math.abs(slowed - free) < free * .08,
                    "A caught sprint covers in " + 12 * n + " ticks what a free one covers in 12: " + slowed + " against " + free);
            settle(caught);
            double first = run(caught, 12);
            h.assertTrue(first < free / n * 1.2, "Over the same 12 ticks they cover about 1/" + n + " of it: " + first);

            // A sprinting jump: as high and as far, n times as long in the air.
            settle(owner); settle(caught);
            double[] freeJump = jump(owner), slowJump = jump(caught);
            h.assertTrue(Math.abs(slowJump[0] - freeJump[0]) < freeJump[0] * .1,
                    "The jump rises as high: " + slowJump[0] + " against " + freeJump[0]);
            h.assertTrue(Math.abs(slowJump[1] - freeJump[1]) < freeJump[1] * .15,
                    "A sprint-jump carries as far, not further: " + slowJump[1] + " against " + freeJump[1]);
            h.assertTrue(Math.abs(slowJump[2] / freeJump[2] - n) < n * .25,
                    "It takes " + n + " times as long: " + slowJump[2] + " ticks against " + freeJump[2]);

            TimeSlowService.stop(owner);
            PlayerTimeSlow.update(caught);
            h.assertTrue(PlayerTimeSlow.rate(caught) == 1, "When the field ends their time runs again");
            h.succeed();
        }
    }

    /** Where each test player began, so each run starts from the same spot inside the test's own floor. */
    private static final Map<ServerPlayer, Vec3> START = new java.util.WeakHashMap<>();

    /** Puts {@code player} back where they began, standing still on the ground for a few ticks. */
    private static void settle(ServerPlayer player) {
        player.setSprinting(false);
        player.setJumping(false);
        player.zza = 0;
        player.setDeltaMovement(Vec3.ZERO);
        player.setPos(START.getOrDefault(player, player.position()));
        for (int i = 0; i < 4; i++) player.aiStep();
    }

    /** Sprints {@code player} forward for {@code ticks} from standing, holding the key as a client does, and says how far they went. */
    private static double run(ServerPlayer player, int ticks) {
        Vec3 from = player.position();
        player.setSprinting(true);
        for (int i = 0; i < ticks; i++) {
            player.zza = 1;
            player.aiStep();
        }
        player.zza = 0;
        player.setSprinting(false);
        return player.position().subtract(from).horizontalDistance();
    }

    /** A standing sprint-jump forward: its peak, how far it carried, and how many ticks it was in the air. */
    private static double[] jump(ServerPlayer player) {
        Vec3 from = player.position();
        player.setSprinting(true);
        player.setJumping(true);
        double peak = 0;
        int ticks = 0;
        for (; ticks < 400; ticks++) {
            player.zza = 1;
            player.aiStep();
            player.setJumping(false);
            peak = Math.max(peak, player.getY() - from.y);
            if (ticks > 0 && player.onGround()) break;
        }
        player.setSprinting(false);
        player.zza = 0;
        return new double[] {peak, player.position().subtract(from).horizontalDistance(), ticks + 1};
    }

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.items", timeoutTicks = 200)
    public static void aCaughtPlayerDrawsABowAtTheFieldsRate(GameTestHelper h) {
        var scene = new Scene(h);
        var owner = scene.player(true, 1, 1);
        var caught = scene.player(false, 5, 1);
        TimeSlowService.start(owner, 1);
        PlayerTimeSlow.update(caught);
        int n = interval(owner);
        for (var archer : List.of(owner, caught)) {
            archer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            archer.startUsingItem(InteractionHand.MAIN_HAND);
        }
        int ticks = 6 * n;
        h.onEachTick(() -> { using(owner); using(caught); });
        h.runAfterDelay(ticks, () -> {
            try {
                int drawn = caught.getTicksUsingItem(), free = owner.getTicksUsingItem();
                h.assertTrue(free >= ticks - 1, "The traveller draws at full speed: " + free);
                h.assertTrue(Math.abs(drawn - ticks / n) <= 1,
                        "The caught archer's bow draws one tick in " + n + ": " + drawn + " of " + ticks);
                h.succeed();
            } finally {
                owner.stopUsingItem(); caught.stopUsingItem();
                scene.close();
            }
        });
    }

    /** One tick of item use, as the player's own tick runs it. */
    private static void using(LivingEntity entity) {
        try {
            var method = LivingEntity.class.getDeclaredMethod("updatingUsingItem");
            method.setAccessible(true);
            method.invoke(entity);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.trigger")
    public static void aCaughtShootersGunFiresAtTheFieldsRate(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            var owner = scene.player(true, 1, 1);
            var caught = scene.player(false, 5, 1);
            ItemStack gun = PowerWeapons.gun(PowerWeapons.AGENT_PISTOL);
            if (gun.isEmpty() || !PowerWeapons.available()) { h.succeed(); return; }
            TimeSlowService.start(owner, 1);
            PlayerTimeSlow.update(caught);
            int n = interval(owner);
            long normal = PowerWeapons.slowedShotGap(caught, gun, 1), slowed = PowerWeapons.slowedShotGap(caught, gun, PlayerTimeSlow.rate(caught));
            h.assertTrue(Math.abs(slowed - normal * n) <= Math.max(1, n / 2),
                    "The gun's own gap between shots stretches by the field's rate: " + slowed + " against " + normal + " x " + n);
            h.assertTrue(!shoot(caught, gun) && shoot(caught, gun),
                    "A caught shooter's first shot goes; a second in the same tick is held back");
            h.assertTrue(!shoot(owner, gun) && !shoot(owner, gun), "The traveller fires at the gun's own rate");
            h.succeed();
        }
    }

    /** Posts TaCZ's server-side shot event for {@code shooter}; true if it was cancelled. */
    private static boolean shoot(ServerPlayer shooter, ItemStack gun) {
        return NeoForge.EVENT_BUS.post(new com.tacz.guns.api.event.common.GunShootEvent(shooter, gun, LogicalSide.SERVER)).isCanceled();
    }

    // ------------------------------------------------------------------
    // A guest's clock
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "time.slow_balance.guest")
    public static void aGuestWearsAClockWhileTheFieldHoldsThemAndLosesIt(GameTestHelper h) {
        try (var scene = new Scene(h)) {
            TimeFieldTestSupport.catches(TimeFlow.Catches.NEVER);
            var owner = scene.player(true, 1, 1);
            var guest = scene.player(false, 5, 1);
            var server = h.getLevel().getServer();
            h.assertTrue(TimeFlow.mover(TimeFlow.fields(server), guest) == null, "No field, no clock");
            TimeSlowService.start(owner, 1);
            TemporalSharing.tick(server);
            PlayerTimeSlow.update(guest);
            TimeFlowPayload.Mover mover = TimeFlow.mover(TimeFlow.fields(server), guest);
            h.assertTrue(TemporalSharing.shared(guest) && PlayerTimeSlow.rate(guest) == 1, "The server's rule lets the guest move in the traveller's time");
            h.assertTrue(mover != null && mover.guest() && mover.host() == owner.getId(),
                    "The picture every client gets names the guest and their host, so a clock is drawn under them");
            TimeFlowPayload.Mover own = TimeFlow.mover(TimeFlow.fields(server), owner);
            h.assertTrue(own != null && !own.guest(), "The traveller is a mover, not a guest");

            Vec3 inside = guest.position();
            guest.setPos(inside.add(TimeFlow.radius() + 20, 0, 0));
            TemporalSharing.tick(server);
            h.assertTrue(TimeFlow.mover(TimeFlow.fields(server), guest) == null, "Walking out of the field takes the clock away");
            guest.setPos(inside);
            TemporalSharing.tick(server);
            mover = TimeFlow.mover(TimeFlow.fields(server), guest);
            h.assertTrue(mover != null && mover.guest(), "Walking back in brings it back");

            TimeSlowService.stop(owner);
            TemporalSharing.tick(server);
            mover = TimeFlow.mover(TimeFlow.fields(server), guest);
            h.assertTrue(!TemporalSharing.shared(guest) && (mover == null || !mover.guest()), "When the field ends the clock goes");

            // Brought in by a touch while every player is caught: the same clock, violet in stopped time.
            TimeFieldTestSupport.catches(TimeFlow.Catches.ALWAYS);
            TimeStopService.start(owner, 5);
            guest.setPos(owner.position().add(1.5, 0, 0));
            h.assertTrue(TemporalSharing.include(owner, guest), "A touch brings them into stopped time");
            mover = TimeFlow.mover(TimeFlow.fields(server), guest);
            h.assertTrue(mover != null && mover.host() == owner.getId(), "A touched guest wears the clock too");
            TimeStopService.stop(owner);
            h.assertTrue(TimeFlow.mover(TimeFlow.fields(server), guest) == null, "And loses it when time runs again");
            h.succeed();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object owner, String name) {
        try {
            var field = PlayerList.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
