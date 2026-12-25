package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Breaches at any angle, anywhere (December 2026, "less obstructed and able to be made at any angle anywhere"): straight
 * up and slanted, flush under a ceiling, in a corridor one block wide and two high that used to be refused, and a body
 * carried through a slanted mouth.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeBreachAngleGameTests {
    /** What each test viber was last told on the action bar, so a refusal says why. */
    private static final Map<UUID, String> SAID = new java.util.concurrent.ConcurrentHashMap<>();

    private static String said(ServerPlayer player) { return " (told: " + SAID.get(player.getUUID()) + ")"; }

    /** A Level 15 viber at {@code (x, 2, z)} looking along {@code yaw}, {@code pitch}, who can really be moved. */
    private static ServerPlayer viber(GameTestHelper h, double x, double z, float yaw, float pitch) {
        ServerPlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "vibe-angle")) {
            @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean bar) {
                SAID.put(getUUID(), message.getString());
            }

            @Override public boolean teleportTo(ServerLevel world, double tx, double ty, double tz,
                                                Set<RelativeMovement> relative, float ry, float rp) {
                if (world != serverLevel()) return false;
                absMoveTo(tx, ty, tz, ry, rp);
                return true;
            }
        };
        try {
            Connection connection = player.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
        PlayerProgressionService.setPowerLevel(player, 15);
        PlayerEnergyService.restore(player, 999);
        player.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.VIBE_ID.toString(),
                new SkillTreeData.Build(15, Set.of(), Map.of(), 0)));
        Vec3 at = Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(0, 2, 0))).add(x, 0, z);
        player.moveTo(at.x, at.y, at.z, yaw, pitch);
        player.setYHeadRot(yaw);
        player.setOnGround(true);
        h.getLevel().addNewPlayer(player);
        return player;
    }

    private static void clean(ServerPlayer player) {
        VibeService.forget(player);
        VibeBreaches.close(player);
        if (player.serverLevel().getPlayerByUUID(player.getUUID()) != null)
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    private static void done(GameTestHelper h, ServerPlayer player, List<BlockPos> built, Runnable check) {
        try {
            check.run();
            h.succeed();
        } finally {
            clean(player);
            for (BlockPos at : built) h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static void stone(GameTestHelper h, List<BlockPos> built, int x, int y, int z) {
        BlockPos at = h.absolutePos(new BlockPos(x, y, z));
        h.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        built.add(at);
    }

    @GameTest(template = "rewind_empty", batch = "vibe.angle.up", timeoutTicks = 40, skyAccess = true)
    public static void aBreachOpensStraightUpOrSlantedAlongTheAim(GameTestHelper h) {
        ServerPlayer up = viber(h, 5.5, 5.5, 0, -90);
        done(h, up, List.of(), () -> {
            h.assertTrue(VibeBreaches.aimHold(up), "Looking straight up, a breach opens" + said(up));
            var entry = VibeBreaches.entryOf(up);
            var exit = VibeBreaches.exitOf(up);
            h.assertTrue(entry.direction().y > .99, "Its near mouth faces straight up: " + entry.direction());
            h.assertTrue(exit.center().y > entry.center().y + 3, "and its far mouth is up along the aim: " + exit.center());
            VibeBreaches.close(up);
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(up);
            PlayerEnergyService.restore(up, 999);
            up.setXRot(-35);
            h.assertTrue(VibeBreaches.aimHold(up), "Slanted, it opens too" + said(up));
            Vec3 look = Vec3.directionFromRotation(-35, 0);
            h.assertTrue(VibeBreaches.entryOf(up).direction().dot(look) > .99,
                    "with the near mouth tilted to the aim: " + VibeBreaches.entryOf(up).direction());
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.angle.ceiling", timeoutTicks = 40, skyAccess = true)
    public static void aimedAtACeilingTheFarMouthOpensFlushUnderIt(GameTestHelper h) {
        List<BlockPos> built = new ArrayList<>();
        // A stone ceiling four blocks over the floor, over the whole room.
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) stone(h, built, x, 6, z);
        ServerPlayer p = viber(h, 5.5, 1.5, 0, -20);
        double under = h.absolutePos(new BlockPos(0, 6, 0)).getY();
        done(h, p, built, () -> {
            h.assertTrue(VibeBreaches.aimHold(p), "Aimed at a ceiling, a breach opens (it used to find no exit)" + said(p));
            var exit = VibeBreaches.exitOf(p);
            h.assertTrue(exit.direction().y < -.99, "Its far mouth faces down out of the ceiling: " + exit.direction());
            h.assertTrue(Math.abs(exit.center().y - under) < .2, "flush under it: " + exit.center().y + " vs " + under);
            Vec3 arrival = exit.arrival(p, 1);
            h.assertTrue(arrival.y < under - 1.8, "and whoever comes through drops out below it: " + arrival);
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.angle.tight", timeoutTicks = 40, skyAccess = true)
    public static void aCorridorOneBlockWideAndTwoHighNoLongerRefusesABreach(GameTestHelper h) {
        List<BlockPos> built = new ArrayList<>();
        // A tunnel along +Z at x = 5: walls at x = 4 and 6, a roof at y = 4, closed at z = 11.
        for (int z = 0; z < 12; z++) {
            for (int y = 2; y <= 3; y++) {
                stone(h, built, 4, y, z);
                stone(h, built, 6, y, z);
            }
            for (int x = 4; x <= 6; x++) stone(h, built, x, 4, z);
        }
        stone(h, built, 5, 2, 11);
        stone(h, built, 5, 3, 11);
        ServerPlayer p = viber(h, 5.5, 1.5, 0, 0);
        double left = h.absolutePos(new BlockPos(5, 0, 0)).getX(), right = left + 1;
        done(h, p, built, () -> {
            h.assertTrue(VibeBreaches.aimHold(p),
                    "In a corridor too narrow and low for the whole rim, a breach opens anyway (it used to be blocked)" + said(p));
            for (var mouth : List.of(VibeBreaches.entryOf(p), VibeBreaches.exitOf(p))) {
                h.assertTrue(mouth.feet().x > left && mouth.feet().x < right, "Both mouths stand in the corridor: " + mouth.feet());
            }
            h.assertTrue(VibeBreaches.exitOf(p).feet().z > VibeBreaches.entryOf(p).feet().z + 3,
                    "the far one farther along it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.angle.travel", timeoutTicks = 60, skyAccess = true)
    public static void aBodyIsCarriedThroughASlantedMouth(GameTestHelper h) {
        ServerPlayer p = viber(h, 5.5, 2.5, 0, -30);
        Vec3[] arrive = new Vec3[1];
        h.startSequence()
                .thenExecute(() -> {
                    h.assertTrue(VibeBreaches.aimHold(p), "A slanted breach opens" + said(p));
                    // It opens once the ground at both ends is ticking. The far end is some 60 blocks out and loads in real time.
                    h.assertTrue(LoadedGround.ticking(h.getLevel(), BlockPos.containing(VibeBreaches.mouthAt(p, 0)),
                            BlockPos.containing(VibeBreaches.mouthAt(p, 1))), "The ground at both ends loads");
                })
                .thenWaitUntil(() -> h.assertTrue(VibeBreaches.view(p, 0) != null, "and finishes opening"))
                .thenExecute(() -> {
                    var entry = VibeBreaches.entryOf(p);
                    h.assertTrue(Math.abs(entry.direction().y) > .4, "Its near mouth is tilted: " + entry.direction());
                    arrive[0] = VibeBreaches.exitOf(p).arrival(p, 1);
                    // The body's middle just short of the slanted plane...
                    Vec3 before = entry.center().subtract(entry.direction().scale(.6)).subtract(0, p.getBbHeight() / 2, 0);
                    p.setPos(before);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    var entry = VibeBreaches.entryOf(p);
                    // ...and then just past it.
                    p.setPos(entry.center().add(entry.direction().scale(.6)).subtract(0, p.getBbHeight() / 2, 0));
                })
                .thenExecuteAfter(2, () -> done(h, p, List.of(), () -> h.assertTrue(p.position().distanceTo(arrive[0]) < 1.5,
                        "Passing through the slanted mouth brings the body out of the far one: " + p.position() + " vs " + arrive[0])));
    }

    // --- Faster with level: the beam, then the punch (Trello #262) ---

    @GameTest(template = "rewind_empty", batch = "vibe.punch.curve", timeoutTicks = 20)
    public static void openingABreachNeverGetsSlowerAsAViberLevelsUp(GameTestHelper h) {
        int last = Integer.MAX_VALUE;
        for (int level = 1; level <= 20; level++) {
            int ticks = VibeGeometry.punches(level) ? VibeGeometry.punchTicks(level) : VibeGeometry.channelTicks(level);
            h.assertTrue(ticks <= last, "Level " + level + " opens in " + ticks + " ticks, slower than the Level before (" + last + ")");
            last = ticks;
        }
        h.assertTrue(VibeGeometry.channelTicks(1) == 30 && VibeGeometry.channelTicks(5) == 18 && VibeGeometry.channelTicks(9) == 14,
                "The beam: 30 ticks at Level 1, 18 at 5, 14 at 9");
        h.assertTrue(!VibeGeometry.punches(9) && VibeGeometry.punches(VibeGeometry.PUNCH_LEVEL)
                && VibeGeometry.punchTicks(10) == 8 && VibeGeometry.punchTicks(13) == 7
                && VibeGeometry.punchTicks(VibeGeometry.INSTANT_LEVEL) == 0 && VibeGeometry.punchTicks(20) == 0,
                "From Level 10 a punch cracks it open in 8 ticks, and from Level 14 it is open as the fist lands");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "vibe.punch.open", timeoutTicks = 40, skyAccess = true)
    public static void aPractisedViberPunchesABreachOpenAndNeedNotKeepHolding(GameTestHelper h) {
        ServerPlayer p = viber(h, 5.5, 1.5, 0, 0);
        int ticks = VibeGeometry.punchTicks(PlayerProgressionService.getPowerLevel(p));
        try {
            h.assertTrue(com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(p,
                    com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY, false)
                    == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "The Breach key goes down" + said(p));
            VibeBreaches.holdNow(p);
            h.assertTrue(VibeBreaches.isOpen(p) && VibeBreaches.punched(p) && VibeBreaches.opening(p) < 1,
                    "Held, a Level 15 viber punches the breach open, no beam" + said(p));
            VibeBreaches.letGo(p);
            h.assertTrue(VibeBreaches.isOpen(p), "Letting go at once doesn't pinch it shut: the punch already cracked it");
        } catch (RuntimeException | AssertionError failure) {
            clean(p);
            throw failure;
        }
        h.runAfterDelay(ticks + 2, () -> done(h, p, List.of(), () ->
                h.assertTrue(VibeBreaches.opening(p) >= 1, "It is open " + ticks + " ticks later: " + VibeBreaches.opening(p))));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.punch.run", timeoutTicks = 40, skyAccess = true)
    public static void aRunnersBreachOpensAheadOfWhereTheyWillBe(GameTestHelper h) {
        ServerPlayer still = viber(h, 3.5, 1.5, 0, 0), runner = viber(h, 8.5, 1.5, 0, 0);
        done(h, runner, List.of(), () -> {
            try {
                for (ServerPlayer p : List.of(still, runner)) {
                    // Where it still takes a moment to crack open: from Level 14 there is hardly any way to run in the time.
                    PlayerProgressionService.setPowerLevel(p, VibeGeometry.PUNCH_LEVEL);
                    if (p == runner) p.setDeltaMovement(0, 0, .3);
                    com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(p,
                            com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY, false);
                    VibeBreaches.holdNow(p);
                    h.assertTrue(VibeBreaches.isOpen(p), "A breach opens" + said(p));
                }
                double standing = VibeBreaches.entryOf(still).feet().z - still.getZ();
                double running = VibeBreaches.entryOf(runner).feet().z - runner.getZ();
                h.assertTrue(running > standing + 1.5,
                        "Running, the mouth opens farther ahead (" + running + ") than standing (" + standing + "), so they run into it");
            } finally {
                clean(still);
            }
        });
    }
}
