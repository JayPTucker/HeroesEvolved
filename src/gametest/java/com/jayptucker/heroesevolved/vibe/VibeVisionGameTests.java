package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.network.FrequencyChoicePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Breach held open as Cisco does it (a channel from the palm that tears open slowly, follows the look, collapses if let
 * go, and goes back to the last frequency), and Vibe's visions: who triggers one, leaving the body for a still double,
 * the hologram and its voice, being torn back by a blow, seeing a village's trouble before it starts, recovering
 * from a crash mid-vision, and a vision offering only the breach a hold could really open (a cramped viber is told to
 * step out, a crowded place is reached from the nearest ground with room, and nowhere at all means going on foot).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VibeVisionGameTests {
    /** What each test viber was last told: on the action bar, and in chat. */
    private static final Map<UUID, Component> BAR = new ConcurrentHashMap<>(), CHAT = new ConcurrentHashMap<>();

    /** The lang key of what the viber was last told there (or the text, if it wasn't translated). */
    private static String told(Map<UUID, Component> where, ServerPlayer player) {
        Component said = where.get(player.getUUID());
        return said != null && said.getContents() instanceof TranslatableContents key ? key.getKey() : String.valueOf(said);
    }

    private static ServerPlayer player(GameTestHelper h, String name, int powerLevel, double x, double z) {
        ServerPlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean teleportTo(ServerLevel world, double x, double y, double z,
                                                Set<RelativeMovement> relative, float yaw, float pitch) {
                if (world != serverLevel()) return false;
                absMoveTo(x, y, z, yaw, pitch);
                return true;
            }

            @Override public void displayClientMessage(Component message, boolean bar) {
                (bar ? BAR : CHAT).put(getUUID(), message);
            }

            @Override public void sendSystemMessage(Component message, boolean bypassHiddenChat) {
                CHAT.put(getUUID(), message);
            }
        };
        try {
            Connection connection = player.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        if (powerLevel > 0) {
            player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                    .assignDormant(ModAbilities.VIBE_ID).unlock(ModAbilities.VIBE_ID));
            PlayerProgressionService.setPowerLevel(player, powerLevel);
            PlayerEnergyService.restore(player, 999);
            player.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.VIBE_ID.toString(),
                    new SkillTreeData.Build(15, Set.of(), Map.of(), 0)));
        }
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 2, 0))).add(x, 0, z));
        player.setYRot(0);
        player.setXRot(0);
        player.setOnGround(true);
        player.setGameMode(GameType.SURVIVAL);
        h.getLevel().addNewPlayer(player);
        return player;
    }

    private static void clean(ServerPlayer... players) {
        for (ServerPlayer player : players) {
            List<ChunkPos> held = HELD.remove(player.getUUID());
            if (held != null) held.forEach(c -> player.serverLevel().setChunkForced(c.x, c.z, false));
            VibeService.forget(player);
            VibeBreaches.close(player);
            if (player.serverLevel().getPlayerByUUID(player.getUUID()) != null)
                player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }

    private static void guarded(Runnable check, ServerPlayer... players) {
        try {
            check.run();
        } catch (RuntimeException | AssertionError failure) {
            clean(players);
            throw failure;
        }
    }

    private static void done(GameTestHelper h, Runnable check, ServerPlayer... players) {
        try {
            check.run();
            h.succeed();
        } finally {
            clean(players);
        }
    }

    private static int channel(ServerPlayer player) {
        return VibeGeometry.channelTicks(PlayerProgressionService.getPowerLevel(player));
    }

    // --- The held breach (the beam, below VibeGeometry.PUNCH_LEVEL; a punch is tested in VibeBreachAngleGameTests) ---

    @GameTest(template = "rewind_empty", batch = "vibe.channel", timeoutTicks = 100)
    public static void aHeldBreachIsChannelledOpenSlowlyAndTurnsWithTheLook(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-channel", VibeGeometry.PUNCH_LEVEL - 1, 5, 1);
        double stamina = PlayerEnergyService.getStamina(p);
        guarded(() -> {
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS
                    && !VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina,
                    "Pressing Breach does nothing yet, and costs nothing");
        }, p);
        int open = channel(p);
        h.runAfterDelay(VibeBreaches.HOLD_TICKS + 1, () -> guarded(() -> {
            h.assertTrue(VibeBreaches.holding(p) && VibeBreaches.isOpen(p) && VibeBreaches.kind(p) == VibeBreaches.Kind.AIMED,
                    "Held, it starts a breach where the viber looks (no frequency used yet)");
            h.assertTrue(PlayerEnergyService.getStamina(p) < stamina, "which pays Breach's cost");
            float opening = VibeBreaches.opening(p);
            h.assertTrue(opening >= 0 && opening < .3F, "It is only just starting to tear open: " + opening);
            p.setYRot(-35);
            p.setYHeadRot(-35);
        }, p));
        h.runAfterDelay(VibeBreaches.HOLD_TICKS + 4, () -> guarded(() -> {
            Vec3 facing = VibeBreaches.facing(p);
            h.assertTrue(facing != null && facing.dot(Vec3.directionFromRotation(0, -35)) > .99,
                    "While it opens, the tear turns to where the viber now looks: " + facing);
            float opening = VibeBreaches.opening(p);
            h.assertTrue(opening > 0 && opening < 1, "and it is still opening: " + opening);
        }, p));
        h.runAfterDelay(VibeBreaches.HOLD_TICKS + open + 3, () -> done(h, () -> {
            h.assertTrue(VibeBreaches.opening(p) == 1, "After the channel's " + open + " ticks the breach is open");
            VibeBreaches.letGo(p);
            h.assertTrue(VibeBreaches.isOpen(p), "Letting go once it is open leaves it open");
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.channel", timeoutTicks = 60)
    public static void lettingGoTooSoonCollapsesTheBreachAndGivesTheStaminaBack(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-letgo", VibeGeometry.PUNCH_LEVEL - 1, 5, 1);
        double stamina = PlayerEnergyService.getStamina(p);
        guarded(() -> h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS,
                "The press is taken"), p);
        h.runAfterDelay(VibeBreaches.HOLD_TICKS + 3, () -> done(h, () -> {
            h.assertTrue(VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) < stamina, "The breach is channelling");
            VibeBreaches.letGo(p);
            h.assertFalse(VibeBreaches.isOpen(p), "Let go before it opens, it pinches shut");
            h.assertTrue(Math.abs(PlayerEnergyService.getStamina(p) - stamina) < .01, "and its stamina comes back");
            h.assertFalse(CooldownService.isOnCooldown(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", "vibe_breach")),
                    "and Breach isn't left cooling down");
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.channel", timeoutTicks = 60)
    public static void holdingBreachGoesBackToTheLastPickUntilWhereYouLookIsPicked(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-last", VibeGeometry.PUNCH_LEVEL - 1, 5, 2);
        done(h, () -> {
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 8))));
            h.assertTrue(VibeFrequencies.mark(p, 0), "A frequency tunes");
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 2, 0))).add(5, 0, 2));
            h.assertTrue(VibeFrequencies.last(p) == -1, "Nothing has been used yet");
            VibeBreaches.pickAndHold(p, 0);
            h.assertTrue(VibeBreaches.kind(p) == VibeBreaches.Kind.FREQUENCY && VibeFrequencies.last(p) == 0,
                    "A breach picked from the wheel is remembered");
            h.assertTrue(VibeBreaches.opening(p) < 1, "A wheel pick is channelled open too");
            VibeBreaches.close(p);
            CooldownService.clearAll(p);
            PlayerEnergyService.restore(p, 999);
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS,
                    "The key goes down");
            VibeBreaches.holdNow(p);
            h.assertTrue(VibeBreaches.kind(p) == VibeBreaches.Kind.FREQUENCY, "Held, it goes back to that frequency on its own");
            VibeBreaches.letGo(p);
            CooldownService.clearAll(p);
            PlayerEnergyService.restore(p, 999);
            h.assertTrue(VibeBreaches.pickAndHold(p, -1) && VibeBreaches.kind(p) == VibeBreaches.Kind.AIMED,
                    "With \"where you look\" picked on the wheel, it opens where the viber looks instead");
        }, p);
    }

    // --- Visions ---

    /** The land round an ally far from the test's own ground, held loaded until {@link #clean} lets it go. */
    private static final Map<UUID, List<ChunkPos>> HELD = new ConcurrentHashMap<>();

    /**
     * An ally fifty blocks off, down to two hearts. The land round them is held: in about one plot in four it is a chunk past what
     * the plot itself keeps loaded, and it was gone again before the watcher's footing was looked at two ticks later.
     */
    private static ServerPlayer endangered(GameTestHelper h) {
        ServerPlayer ally = player(h, "vibe-ally", 0, 5, 51);
        ally.setHealth(4);
        HELD.put(ally.getUUID(), ChunkPos.rangeClosed(ally.chunkPosition(), 1).filter(c -> h.getLevel().setChunkForced(c.x, c.z, true)).toList());
        return ally;
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.ally", timeoutTicks = 100)
    public static void anAllyInDangerPullsTheViberIntoAVisionAndAHologram(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-seer", 15, 5, 1);
        ServerPlayer ally = endangered(h);
        Vec3 home = p.position();
        guarded(() -> {
            h.assertTrue(VibeVisions.trigger(p) && VibeVisions.kind(p) == VibeVisions.Kind.ALLY,
                    "An ally below three hearts, more than 32 blocks off and within twelve chunks, is what the vision shows");
            h.assertTrue(VibeVisions.next(p) > h.getLevel().getServer().overworld().getGameTime(),
                    "A vision brought on by hand starts the wait too, so the next check cannot bring it straight back");
            h.assertFalse(VibeVisions.inside(p), "First the view only flickers");
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) != AbilityUseResult.SUCCESS,
                    "Powers don't answer while a vision takes hold");
        }, p, ally);
        h.runAfterDelay(VibeVisions.FLICKER + 2, () -> guarded(() -> {
            h.assertTrue(VibeVisions.inside(p) && !p.isSpectator() && p.gameMode.getGameModeForPlayer() == VibeVisions.WATCHING
                    && p.getAbilities().invulnerable, "Then the viber watches from outside their body, on their feet and untouchable (Trello #278)");
            h.assertTrue(BreachGround.standable(h.getLevel(), p.blockPosition()),
                    "standing on the ground, not floating or inside it: " + p.position());
            h.assertFalse(p.broadcastToPlayer(ally), "The people there can't see them");
            h.assertFalse(com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p),
                    "and out of the body they can't act there either: no strike, dodge, combo or held power (adventure mode lets them walk, not fight)");
            h.assertTrue(p.position().distanceToSqr(ally.position()) < 49, "beside the ally in danger: " + p.position());
            var body = VibeVisions.body(p);
            h.assertTrue(body != null && body.isAlive() && body.position().distanceToSqr(home) < .01,
                    "A still double of them stands where they were");
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) == AbilityUseResult.SUCCESS
                    && VibeVisions.projecting(p), "From Power Level 12, a power key projects them as a hologram");
        }, p, ally));
        h.runAfterDelay(VibeVisions.FLICKER + 4, () -> guarded(() -> {
            var voices = VibeVisions.voices(p.getUUID());
            h.assertTrue(voices.stream().anyMatch(v -> v.listener().equals(ally.getUUID())),
                    "The ally near the hologram hears the viber through it");
            var body = VibeVisions.body(p);
            body.hurt(h.getLevel().damageSources().generic(), 2);
            h.assertFalse(VibeVisions.watching(p), "A blow to the double tears the viber back");
            h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !p.getAbilities().invulnerable
                    && p.position().distanceToSqr(home) < .01, "into their own body, where they stood, as they were");
            h.assertTrue(com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p), "where they can act again");
            h.assertFalse(body.isAlive(), "and the double is gone");
            h.assertTrue(VibeVisions.voices(p.getUUID()).isEmpty() || !VibeVisions.projecting(p), "The hologram is gone too");
            h.assertTrue(VibeVisions.spot(p) != null && VibeFrequencies.holdTarget(p) == VibeFrequencies.VISION,
                    "Afterwards, holding Breach opens toward what the vision showed");
        }, p, ally));
        h.runAfterDelay(VibeVisions.FLICKER + 6, () -> done(h, () -> h.assertTrue(VibeVisions.voices(p.getUUID()).isEmpty(),
                "Nobody hears a hologram that has gone"), p, ally));
    }

    /**
     * A tester's vision of a villager put them inside the ground: the watcher's spot was taken blind, 9 blocks toward the
     * viber and 5 up, which behind a hill is solid stone. The spot must be open air that sees what it shows.
     */
    private static String clipped(ServerLevel level, Vec3 from, Vec3 to) {
        var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() + " " + hit.getBlockPos() + " " + level.getBlockState(hit.getBlockPos());
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.vantage", timeoutTicks = 20, skyAccess = true)
    public static void aVisionNeverPutsTheWatcherInsideTheGround(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 villager = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 5))), towardViber = new Vec3(1, 0, 0);
        Vec3 planned = villager.add(towardViber.scale(9)).add(0, 5, 0);
        Vec3 open = VibeVisions.vantage(level, villager, towardViber, false);
        h.assertTrue(open.distanceTo(planned) < 1e-6, "In open country the watcher stands where they always did: " + open
                + " not " + planned + " (" + level.getBlockState(BlockPos.containing(planned)) + ", below "
                + level.getBlockState(BlockPos.containing(planned).below()) + ", line hits " + clipped(level, planned, villager.add(0, 1, 0)) + ", villager on " + level.getBlockState(BlockPos.containing(villager).below()) + ")");
        java.util.List<BlockPos> hill = new java.util.ArrayList<>();
        // Inside the test's own walls (at 12; skyAccess lifts only the lid), so nothing outside is touched.
        for (int x = 7; x <= 11; x++) for (int y = 2; y <= 11; y++) for (int z = 0; z <= 11; z++) hill.add(h.absolutePos(new BlockPos(x, y, z)));
        try {
            for (BlockPos at : hill) level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(!level.getBlockState(BlockPos.containing(planned)).isAir(), "The old spot is inside the hill");
            Vec3 eye = VibeVisions.vantage(level, villager, towardViber, false);
            BlockPos head = BlockPos.containing(eye);
            h.assertTrue(level.getBlockState(head).isAir() && level.getBlockState(head.below()).isAir(),
                    "The watcher's head and body are in open air: " + eye);
            var sight = level.clip(new net.minecraft.world.level.ClipContext(eye, villager.add(0, 1, 0),
                    net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            h.assertTrue(sight.getType() == net.minecraft.world.phys.HitResult.Type.MISS, "And they can see the villager from there: " + eye);
            h.succeed();
        } finally {
            for (BlockPos at : hill) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /**
     * Trello #278: testers were put in random spots underground. A scene out in the open never puts the watcher below
     * the surface, even when the hill beside it has a cave pocket with a floor, and they stand on the ground seeing it.
     */
    @GameTest(template = "rewind_empty", batch = "vibe.vision.stand", timeoutTicks = 20, skyAccess = true)
    public static void aWatcherStandsOnTheGroundAndNeverInACaveBesideAnOpenScene(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 villager = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 5))), towardViber = new Vec3(1, 0, 0);
        java.util.List<BlockPos> hill = new java.util.ArrayList<>();
        for (int x = 7; x <= 11; x++) for (int y = 2; y <= 11; y++) for (int z = 0; z <= 11; z++) hill.add(h.absolutePos(new BlockPos(x, y, z)));
        try {
            for (BlockPos at : hill) level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            // A pocket in the hill on the viber's side, at the scene's height, with a stone floor: standable, but underground.
            for (int x = 7; x <= 10; x++) for (int y = 2; y <= 3; y++) for (int z = 4; z <= 6; z++)
                level.setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(h.absolutePos(new BlockPos(7, 2, 5)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(h.absolutePos(new BlockPos(7, 3, 5)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            Vec3 feet = VibeVisions.stand(level, villager, towardViber, true);
            BlockPos at = BlockPos.containing(feet);
            h.assertTrue(BreachGround.standable(level, at), "On ground with room for a body: " + feet);
            h.assertFalse(VibeVisions.underground(level, feet.add(0, 1.62, 0)), "Never inside the hill: " + feet);
            h.assertTrue(feet.x < h.absolutePos(new BlockPos(7, 2, 5)).getX(), "Out in the open beside it, not in the pocket: " + feet);
            h.succeed();
        } finally {
            for (BlockPos at : hill) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.young", timeoutTicks = 60)
    public static void aYoungViberOnlyWatchesAndTheVisionEndsOnItsOwn(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-young", 6, 5, 1);
        ServerPlayer ally = endangered(h);
        Vec3 home = p.position();
        guarded(() -> h.assertTrue(VibeVisions.trigger(p), "The vision comes at any level"), p, ally);
        h.runAfterDelay(VibeVisions.FLICKER + 2, () -> done(h, () -> {
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) == AbilityUseResult.CANNOT_USE
                    && !VibeVisions.projecting(p), "Below Power Level 12 the viber can only watch");
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, true) == AbilityUseResult.SUCCESS,
                    "Shift and a power key ends the vision at will (Trello #278)");
            h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && p.position().distanceToSqr(home) < .01
                    && !VibeVisions.watching(p), "When it ends they are back in their body");
        }, p, ally));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.calm", timeoutTicks = 40)
    public static void nothingTriggersAVisionWhenEveryoneIsSafeOrClose(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-calm", 15, 5, 1);
        ServerPlayer near = player(h, "vibe-near", 0, 5, 28);
        ServerPlayer hurt = player(h, "vibe-hurt", 0, 5, 60);
        near.setHealth(2);
        hurt.setHealth(7);
        done(h, () -> {
            h.assertTrue(VibeVisions.find(p) == null,
                    "An ally on one heart within 32 blocks, or one far off on three and a half hearts, brings no vision");
            hurt.setHealth(5);
            h.assertTrue(VibeVisions.find(p) != null, "Below three hearts and far off, they do");
        }, p, near, hurt);
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.fight", timeoutTicks = 40)
    public static void anAllyThirtyFourBlocksOffBringsAVisionUnlessTheViberIsInTheSameFight(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-fighter", 15, 5, 1);
        ServerPlayer ally = player(h, "vibe-fighting", 0, 5, 35);
        ally.setHealth(4);
        var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
        zombie.setNoAi(true);
        zombie.moveTo(ally.getX() + 2, ally.getY(), ally.getZ(), 0, 0);
        // (Some plots end a chunk short of it, and in a chunk still asleep it is found by nothing.)
        LoadedGround.hold(h, ally.blockPosition(), zombie.blockPosition());
        h.getLevel().addFreshEntity(zombie);
        try {
            done(h, () -> {
                h.assertTrue(VibeVisions.find(p) != null, "An ally 34 blocks off, below three hearts, is far enough for a vision");
                zombie.setTarget(p);
                h.assertTrue(VibeVisions.find(p) == null,
                        "But not while what is hurting them is after the viber too: they are in the same fight");
                zombie.setTarget(ally);
                p.setLastHurtMob(zombie);
                h.assertTrue(VibeVisions.find(p) == null, "nor once the viber has struck it");
            }, p, ally);
        } finally {
            zombie.discard();
        }
    }

    /** The voice chat's earshot, shrunk for a test so the two places are well out of each other's hearing. */
    private static double earshot(double distance) {
        try {
            Field field = com.jayptucker.heroesevolved.telepathy.MindVoiceRoutes.class.getDeclaredField("voiceDistance");
            field.setAccessible(true);
            double was = field.getDouble(null);
            field.setDouble(null, distance);
            return was;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.voice", timeoutTicks = 60)
    public static void inAVisionTheViberSpeaksFromTheirBodyAndHearsBothPlaces(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-voice", 6, 5, 1);
        ServerPlayer friend = player(h, "vibe-home", 0, 7, 1);
        ServerPlayer ally = endangered(h);
        double was = earshot(12);
        Runnable restore = () -> earshot(was);
        guarded(() -> h.assertTrue(VibeVisions.trigger(p), "A vision of the ally takes the viber"), p, friend, ally);
        h.runAfterDelay(VibeVisions.FLICKER + 3, () -> {
            try {
                done(h, () -> {
                    h.assertTrue(VibeVisions.inside(p), "The viber is out of their body");
                    Vec3 body = VibeVisions.body(p).getEyePosition();
                    var spoken = VibeVisions.carried(p.getUUID());
                    h.assertTrue(spoken.stream().anyMatch(v -> v.listener().equals(friend.getUUID()) && v.position().distanceTo(body) < .01),
                            "The friend by the body hears the viber from the body: " + spoken);
                    h.assertTrue(spoken.stream().noneMatch(v -> v.listener().equals(ally.getUUID())),
                            "and the ally in the vision doesn't hear them");
                    var heard = VibeVisions.carried(friend.getUUID()).stream()
                            .filter(v -> v.listener().equals(p.getUUID())).findFirst().orElse(null);
                    Vec3 expected = p.getEyePosition().add(friend.getEyePosition().subtract(body));
                    h.assertTrue(heard != null && heard.position().distanceTo(expected) < .01,
                            "The viber hears the friend as if standing by their body: " + heard + " vs " + expected);
                    var clear = VibeVisions.heardClearly(p.getUUID());
                    h.assertTrue(clear != null && clear.contains(friend.getUUID()) && !clear.contains(ally.getUUID()),
                            "The friend is heard clearly; the ally, heard in the vision, is not: " + clear);
                    h.assertTrue(VibeVisions.heardClearly(friend.getUUID()) == null, "Nobody else is in a vision");
                    VibeVisions.wake(p);
                }, p, friend, ally);
            } finally {
                restore.run();
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.far", timeoutTicks = 20)
    public static void aBreachToAFarVisionWaitsForThePlaceToLoadBeforePaying(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-far", 15, 5, 1);
        done(h, () -> {
            Vec3 distant = p.position().add(4096, 0, 0);
            h.assertFalse(p.serverLevel().hasChunkAt(BlockPos.containing(distant)), "The village seen starts unloaded");
            VibeVisions.spotForTests(p, new VibeFrequencies.Frequency("", "", p.serverLevel().dimension().location(), distant, 0));
            double stamina = PlayerEnergyService.getStamina(p);
            VibeFrequencies.press(p, VibeFrequencies.VISION);
            h.assertTrue(VibeFrequencies.pending(p) && !VibeBreaches.isOpen(p) && PlayerEnergyService.getStamina(p) == stamina,
                    "A held Breach loads the far place first (it used to refuse with \"no exit\"), and pays only once it opens");
            h.assertTrue(VibeBreaches.close(p) && !VibeFrequencies.pending(p), "A press cancels it");
        }, p);
    }

    /**
     * Trello #232: a vision told the viber to hold Breach when no breach could open, because there was no room where they
     * stood, or none where the vision sent them (only three blocks round one spot beside what it showed were tried). A
     * viber walled into a nook has a vision of a friend in a cave room behind solid rock: the vision's last line must not
     * offer a breach from the nook, a hold there must say to step into the open (and cost nothing), and with room at
     * their side the breach turns to it and comes out in the cave room beside the friend.
     */
    @GameTest(template = "rewind_empty", batch = "vibe.vision.cramped", timeoutTicks = 40)
    public static void aVisionFromACrampedSpotNeverAsksForABreachThatCannotOpen(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, "vibe-cramped", 15, 1, 1);
        List<BlockPos> built = new ArrayList<>();
        try {
            // The nook: stone round the viber's two blocks, and over them.
            for (int x = 0; x <= 2; x++) for (int y = 2; y <= 4; y++) for (int z = 0; z <= 2; z++)
                if (!(x == 1 && z == 1 && y < 4)) built.add(new BlockPos(x, y, z));
            // A hill of rock up to the lid, with a cave room carved in its far end, where the friend stands.
            for (int x = 0; x <= 11; x++) for (int y = 2; y <= 5; y++) for (int z = 3; z <= 11; z++)
                if (!(x >= 3 && x <= 8 && y <= 3 && z >= 9)) built.add(new BlockPos(x, y, z));
            for (BlockPos at : built) h.setBlock(at, Blocks.STONE);
            Vec3 seen = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 10)));
            Vec3 toward = p.position().subtract(seen).multiply(1, 0, 1).normalize();
            Vec3 beside = seen.add(toward.scale(3));
            var guess = new VibeFrequencies.Frequency("", "", level.dimension().location(),
                    com.jayptucker.heroesevolved.styles.StyleOps.ground(level, beside.add(0, 1.5, 0)), VibeGeometry.yaw(toward.reverse()));
            h.assertTrue(VibeBreaches.frequencyExit(p, level, guess) == null,
                    "Three blocks round the spot beside the friend, all the old search tried, nothing has room: it is rock");

            double stamina = PlayerEnergyService.getStamina(p);
            h.assertTrue(VibeVisions.afterward(p, level, seen, toward) == VibeVisions.After.STEP_OUT,
                    "Walled in, the vision's last line doesn't offer a breach from here");
            h.assertTrue("vibe.heroesevolved.vision.after_cramped".equals(told(CHAT, p)), "It says to step into the open: " + told(CHAT, p));
            var spot = VibeVisions.spot(p);
            h.assertTrue(spot != null && spot.feet().distanceTo(seen) < 3
                            && BreachGround.standable(level, BlockPos.containing(spot.feet())),
                    "The breach will come out on open ground in the cave room beside the friend: " + (spot == null ? null : spot.feet()));
            h.assertTrue(VibeFrequencies.holdTarget(p) == VibeFrequencies.VISION, "and a hold still goes there for thirty seconds");

            VibeFrequencies.press(p, VibeFrequencies.VISION);
            h.assertTrue(!VibeBreaches.isOpen(p) && !VibeFrequencies.pending(p) && PlayerEnergyService.getStamina(p) == stamina,
                    "Holding Breach in the nook is refused, for free");
            h.assertTrue("vibe.heroesevolved.vision_no_room".equals(told(BAR, p)), "and says to step into the open: " + told(BAR, p));

            // A way out at their side: the viber still faces the nook's wall.
            h.setBlock(new BlockPos(2, 2, 1), Blocks.AIR);
            h.setBlock(new BlockPos(2, 3, 1), Blocks.AIR);
            VibeFrequencies.press(p, VibeFrequencies.VISION);
            h.assertTrue(VibeBreaches.isOpen(p) && VibeBreaches.kind(p) == VibeBreaches.Kind.FREQUENCY,
                    "With room at their side, a hold opens the breach to what they saw" + " (told: " + told(BAR, p) + ")");
            Vec3 facing = VibeBreaches.facing(p);
            h.assertTrue(facing.x > .5 && facing.z < .5, "Its near mouth turns to the open side, not the wall ahead: " + facing);
            h.assertTrue(VibeBreaches.exitOf(p).feet().distanceToSqr(spot.feet()) < 1e-4,
                    "and its far mouth stands where the vision found room: " + VibeBreaches.exitOf(p).feet());
            h.assertTrue(PlayerEnergyService.getStamina(p) < stamina, "That one is paid for");
            h.succeed();
        } finally {
            clean(p);
            for (BlockPos at : built) h.setBlock(at, Blocks.AIR);
        }
    }

    /**
     * The other half of Trello #232: when nothing near what a vision showed has room for a breach to come out (here a
     * friend flying high over the Nether's roof, where there is no ground for sixty blocks and the roof hides the sky),
     * the last line says to go on foot and which way, and no spot is kept, so a hold goes where it would anyway.
     */
    @GameTest(template = "rewind_empty", batch = "vibe.vision.on_foot", timeoutTicks = 100)
    public static void aVisionWithNowhereToComeOutSaysToGoOnFoot(GameTestHelper h) {
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "Test requires a Nether");
        BlockPos sky = new BlockPos(-232, 200, 296);
        ChunkPos chunk = new ChunkPos(sky);
        boolean wasForced = nether.getForcedChunks().contains(chunk.toLong());
        nether.setChunkForced(chunk.x, chunk.z, true);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) nether.getChunk(chunk.x + x, chunk.z + z);
        ServerPlayer p = player(h, "vibe-on-foot", 15, 5, 1);
        try {
            Vec3 seen = Vec3.atBottomCenterOf(sky);
            h.assertTrue(BreachGround.loaded(nether, seen), "The place seen is loaded, so its ground can be judged");
            h.assertTrue(VibeVisions.afterward(p, nether, seen, new Vec3(0, 0, 1)) == VibeVisions.After.ON_FOOT,
                    "Nothing near it has ground for a breach to come out on");
            h.assertTrue("vibe.heroesevolved.vision.after_on_foot".equals(told(CHAT, p)),
                    "The last line says to get there yourself, and which way: " + told(CHAT, p));
            h.assertTrue(VibeVisions.spot(p) == null && VibeFrequencies.holdTarget(p) != VibeFrequencies.VISION,
                    "No breach to it is offered: a hold goes where it would have anyway");
            h.succeed();
        } finally {
            clean(p);
            if (!wasForced) nether.setChunkForced(chunk.x, chunk.z, false);
        }
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.sound", timeoutTicks = 20)
    public static void aVoiceInAVisionStaysClearButHangsInTheAir(GameTestHelper h) {
        VisionVoice voice = new VisionVoice();
        double in = 0, out = 0;
        int peak = 0;
        long now = 0;
        for (int frame = 0; frame < 50; frame++, now += 20_000_000L) {
            short[] pcm = new short[960];
            for (int i = 0; i < pcm.length; i++) pcm[i] = (short) Math.round(9000 * Math.sin(2 * Math.PI * 440 * (frame * 960 + i) / 48_000.0));
            for (short sample : pcm) in += sample * (double) sample;
            voice.process(pcm, now);
            for (short sample : pcm) { out += sample * (double) sample; peak = Math.max(peak, Math.abs(sample)); }
        }
        double ratio = Math.sqrt(out / in);
        h.assertTrue(ratio > .6 && ratio < 1.6 && peak < 32767, "The words keep their level and never clip: " + ratio + ", peak " + peak);
        short[] after = new short[960];
        voice.process(after, now);
        int tail = 0;
        for (short sample : after) tail = Math.max(tail, Math.abs(sample));
        h.assertTrue(tail > 300, "A faint hall hangs on after the words: " + tail);
        short[] later = new short[960];
        voice.process(later, now + 1_000_000_000L);
        int quiet = 0;
        for (short sample : later) quiet = Math.max(quiet, Math.abs(sample));
        h.assertTrue(quiet == 0, "and a new sentence doesn't start in the last one's tail");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.wait", timeoutTicks = 20)
    public static void theWaitBetweenVisionsIsSavedOnThePlayer(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-wait", 15, 5, 1);
        done(h, () -> {
            h.assertTrue(VibeVisions.next(p) == Long.MIN_VALUE, "A viber who has never had a vision can have one");
            VibeVisions.rest(p, 123_456L);
            h.assertTrue(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(VibeVisions.NEXT) == 123_456L
                    && VibeVisions.next(p) == 123_456L, "The wait is kept in the player's saved data, so relogging can't reset it");
        }, p);
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.future", timeoutTicks = 60)
    public static void aVillageIncidentCanBeSeenBeforeItHappens(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-future", 15, 5, 1);
        guarded(() -> {
            VibeVisions.foresee(h.getLevel(), BlockPos.containing(p.position()).offset(0, 0, 60), VillageIncidents.Kind.MELTDOWN);
            h.assertTrue(VibeVisions.trigger(p) && VibeVisions.kind(p) == VibeVisions.Kind.FUTURE,
                    "A village about to have a meltdown shows in a vision before it starts");
        }, p);
        h.runAfterDelay(VibeVisions.FLICKER + 2, () -> done(h, () -> {
            h.assertTrue(VibeVisions.inside(p), "The viber is shown the village");
            h.assertFalse(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) == AbilityUseResult.SUCCESS
                    || VibeVisions.projecting(p), "There is nobody yet to appear to");
            VibeVisions.clear();
        }, p));
    }

    /**
     * The user, December 25, 2026: "when they get visions of a power awakening for villagers, they get put underground". The
     * game's search gives a village at height 0, far under its houses. Here that is a cave in a hill, with its bell on top.
     */
    @GameTest(template = "rewind_empty", batch = "vibe.vision.village", timeoutTicks = 60, skyAccess = true)
    public static void aVillageAboutToBeInTroubleIsSeenFromItsBellAndNeverFromTheCavesUnderIt(GameTestHelper h) {
        VibeVisions.clear();
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, "vibe-village", 15, 5, 40);
        List<BlockPos> hill = new ArrayList<>();
        for (int x = 0; x <= 11; x++) for (int y = 2; y <= 6; y++) for (int z = 0; z <= 11; z++) hill.add(h.absolutePos(new BlockPos(x, y, z)));
        // (Seven blocks from the bell toward the viber is still on the hill, short of the test's own walls.)
        BlockPos bell = h.absolutePos(new BlockPos(5, 7, 3)), found = h.absolutePos(new BlockPos(5, 2, 5));
        Runnable flatten = () -> {
            level.setBlock(bell, Blocks.AIR.defaultBlockState(), 2);
            for (BlockPos at : hill) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        };
        guarded(() -> {
            try {
                for (BlockPos at : hill) level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
                for (int x = 1; x <= 10; x++) for (int y = 2; y <= 4; y++) for (int z = 1; z <= 10; z++)
                    level.setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
                h.assertTrue(BreachGround.standable(level, found), "The place the search gives is a cave they could be stood in");
                VibeVisions.foresee(level, found, VillageIncidents.Kind.AWAKENING);
                h.assertTrue(VibeVisions.trigger(p) && VibeVisions.kind(p) == VibeVisions.Kind.FUTURE, "They see a gift about to wake there");
            } catch (RuntimeException | AssertionError failure) { flatten.run(); throw failure; }
        }, p);
        h.runAfterDelay(VibeVisions.FLICKER + 2, () -> done(h, () -> {
            try {
                h.assertTrue(VibeVisions.inside(p), "The viber is shown the village");
                h.assertTrue(p.getBlockY() == bell.getY() && BreachGround.standable(level, p.blockPosition()), "On the ground by its bell, not under it: "
                        + p.position() + " for a bell at " + bell);
                h.assertFalse(VibeVisions.underground(level, p.getEyePosition()), "With the sky over them");
            } finally {
                VibeVisions.clear();
                flatten.run();
            }
        }, p));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.crash", timeoutTicks = 20)
    public static void aViberLeftInAVisionByACrashWakesInTheirBody(GameTestHelper h) {
        ServerPlayer p = player(h, "vibe-crash", 15, 5, 1);
        done(h, () -> {
            Vec3 home = p.position();
            CompoundTag tag = new CompoundTag();
            tag.putString("dimension", h.getLevel().dimension().location().toString());
            tag.putDouble("x", home.x);
            tag.putDouble("y", home.y);
            tag.putDouble("z", home.z);
            tag.putInt("mode", GameType.SURVIVAL.getId());
            CompoundTag persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            persisted.put(VibeVisions.SAVE, tag);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            p.setGameMode(GameType.SPECTATOR);
            p.absMoveTo(home.x + 30, home.y + 8, home.z, 0, 0);
            VibeVisions.login(p);
            h.assertTrue(!p.isSpectator() && p.position().distanceToSqr(home) < .01,
                    "Logging in still marked as in a vision puts them back in their body, as they were");
            h.assertFalse(p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(VibeVisions.SAVE),
                    "and forgets the mark");
        }, p);
    }

    // --- Touch ---

    @GameTest(template = "rewind_empty", batch = "vibe.vision.touch", timeoutTicks = 60)
    public static void touchingAnotherPlayersChestGivesAVisionOfThem(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-touch", 15, 5, 1);
        ServerPlayer owner = player(h, "vibe-owner", 0, 5, 90);
        BlockPos chest = new BlockPos(5, 2, 3);
        guarded(() -> {
            h.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
            // Eyes 1.62 up and two steps back: looking 30 degrees down puts the hand on the chest's front.
            p.setXRot(30);
            h.assertFalse(VibeVisions.touch(p), "A chest nobody is remembered on is only read as a scene");
            VibeVisions.placed(h.getLevel(), h.absolutePos(chest), owner.getUUID());
            h.assertTrue(owner.getUUID().equals(VibeVisions.placedBy(h.getLevel(), h.absolutePos(chest))),
                    "A chest remembers who placed it");
            h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.TERTIARY, false) == AbilityUseResult.SUCCESS
                    && VibeVisions.kind(p) == VibeVisions.Kind.TOUCH, "Read the Vibe with a hand on it gives a vision of its owner");
        }, p, owner);
        h.runAfterDelay(VibeVisions.FLICKER + 2, () -> done(h, () -> {
            h.assertTrue(VibeVisions.inside(p) && p.position().distanceToSqr(owner.position()) < 49,
                    "The viber watches beside the owner, however far off they are: " + p.position());
            VibeVisions.wake(p);
            h.assertTrue(VibeVisions.touch(p) && !VibeVisions.watching(p),
                    "Touching it again at once is refused: one vision by touch every thirty seconds");
        }, p, owner));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.pet", timeoutTicks = 40)
    public static void touchingAPlayersPetGivesAVisionOfItsOwner(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-pet", 15, 5, 1);
        ServerPlayer owner = player(h, "vibe-master", 0, 5, 70);
        var wolf = net.minecraft.world.entity.EntityType.WOLF.create(h.getLevel());
        wolf.setNoAi(true);
        wolf.moveTo(p.position().add(0, 0, 1.6));
        wolf.setTame(true, false);
        wolf.setOwnerUUID(UUID.randomUUID());
        h.getLevel().addFreshEntity(wolf);
        try {
            done(h, () -> {
                p.setXRot(37);
                h.assertTrue(VibeVisions.touch(p) && !VibeVisions.watching(p),
                        "A pet whose owner can't be seen spends the read but shows nobody");
                wolf.setOwnerUUID(owner.getUUID());
                h.assertTrue(VibeVisions.touch(p) && VibeVisions.kind(p) == VibeVisions.Kind.TOUCH,
                        "A hand on someone's tamed wolf gives a vision of them");
            }, p, owner);
        } finally {
            wolf.discard();
        }
    }

    // --- Traces: things that remember their first owner, and blocks that remember who changed them ---

    @GameTest(template = "rewind_empty", batch = "vibe.vision.held", timeoutTicks = 40)
    public static void holdingAnotherPlayersSwordAndShiftReadingGivesAVisionOfThem(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-holder", 15, 5, 1);
        ServerPlayer owner = player(h, "vibe-smith", 0, 5, 80);
        done(h, () -> {
            var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            var planks = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 8);
            Belongings.claim(sword, owner);
            Belongings.claim(planks, owner);
            Belongings.claim(sword, p);
            h.assertTrue(Belongings.owner(sword) != null && owner.getUUID().equals(Belongings.owner(sword).id()),
                    "A sword keeps its first owner, whoever carries it after");
            h.assertTrue(Belongings.owner(planks) == null, "A stack keeps no owner, so it still stacks with anyone's");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
            p.setXRot(-60);
            h.assertFalse(VibeVisions.touch(p, false), "A plain read with it in hand still reads the scene");
            h.assertTrue(VibeVisions.touch(p, true) && VibeVisions.kind(p) == VibeVisions.Kind.TOUCH,
                    "Shift + Read the Vibe holding it gives a vision of the one it belonged to");
            var own = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE);
            Belongings.claim(own, p);
            VibeVisions.wake(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, own);
            h.assertFalse(VibeVisions.touch(p, true), "Your own things lead nowhere: the read is the scene's");
        }, p, owner);
    }

    /**
     * What a vision shows can be somewhere that isn't loaded: a coming disaster's ground, or a friend whose surroundings
     * are still loading. It is loaded before the viber is stood there: with no ground to find, they were put down in the
     * bedrock. (GitHub's quick ticks got there before the ally's chunks in anAllyInDangerPullsTheViber...)
     */
    @GameTest(template = "rewind_empty", batch = "vibe.vision.unloaded")
    public static void aVisionLoadsTheGroundItStandsTheViberOn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // Four hundred blocks to the side of the tests, where nobody is.
        Vec3 seen = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(-400, 0, 5)));
        Vec3 feet = VibeVisions.stand(level, seen, new Vec3(1, 0, 0), true);
        h.assertTrue(BreachGround.standable(level, BlockPos.containing(feet)) && feet.distanceTo(seen) < 7,
                "The viber stands on the ground beside what they see: " + feet + " for " + seen);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.history", timeoutTicks = 40)
    public static void blocksRememberWhoChangedThemAndAReadShowsIt(GameTestHelper h) {
        VibeVisions.clear();
        ServerPlayer p = player(h, "vibe-reader", 15, 5, 1);
        ServerPlayer owner = player(h, "vibe-miner", 0, 5, 80);
        BlockPos stone = new BlockPos(5, 2, 3), furnace = new BlockPos(5, 2, 6);
        ServerLevel level = h.getLevel();
        // Memory is kept by chunk, and the stone may stand on a chunk's edge (where a test is placed changes every run).
        Set<ChunkPos> chunks = new java.util.HashSet<>();
        for (BlockPos at : List.of(stone, stone.west(), stone.east(), furnace)) chunks.add(new ChunkPos(h.absolutePos(at)));
        java.util.function.IntSupplier kept = () -> chunks.stream().mapToInt(chunk -> BlockMemory.count(level, chunk)).sum();
        guarded(() -> {
            chunks.forEach(chunk -> BlockMemory.clear(level, chunk));
            h.setBlock(stone, Blocks.STONE);
            h.setBlock(furnace, Blocks.FURNACE);
            // The real path: a player's break posts the event the memory listens to.
            owner.gameMode.destroyBlock(h.absolutePos(stone));
            h.assertBlockPresent(Blocks.AIR, stone);
            // A break event posted only to ask (WorldMutationPolicy.canEdit, as an EMP or Kill Switch does before it
            // stalls a machine) breaks nothing; it was once remembered as "broke Furnace".
            h.assertTrue(com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(owner, level, h.absolutePos(furnace)),
                    "The miner may change the furnace");
            h.assertBlockPresent(Blocks.FURNACE, furnace);
        }, p, owner);
        // Breaks are settled at the end of the tick they happened in.
        h.runAfterDelay(2, () -> done(h, () -> {
            h.assertTrue(BlockMemory.near(level, Vec3.atCenterOf(h.absolutePos(furnace)), .5, null).isEmpty(),
                    "Asking whether a block may change is not breaking it: nobody broke the furnace that still stands");
            var changes = BlockMemory.near(level, Vec3.atCenterOf(h.absolutePos(stone)), 1, null);
            h.assertTrue(changes.size() == 1 && changes.getFirst().kind() == BlockMemory.Kind.BROKE
                    && changes.getFirst().actor().equals(owner.getUUID()) && changes.getFirst().block().equals("minecraft:stone"),
                    "Breaking a block is remembered with who did it and what it was: " + changes);
            // A crater's worth of breaks by one hand at once is one entry.
            for (int i = 1; i <= 4; i++)
                BlockMemory.note(level, h.absolutePos(stone.above(i)), Blocks.DIRT.defaultBlockState(), BlockMemory.Kind.BROKE, owner);
            h.assertTrue(kept.getAsInt() == 1
                    && BlockMemory.near(level, Vec3.atCenterOf(h.absolutePos(stone)), 1, null).getFirst().count() == 5,
                    "Changes by one hand in one way, together, merge into one entry");
            // Nature and the reader's own work aren't shown.
            BlockMemory.note(level, h.absolutePos(stone.east()), Blocks.STONE.defaultBlockState(), BlockMemory.Kind.PLACED, null);
            BlockMemory.note(level, h.absolutePos(stone.west()), Blocks.STONE.defaultBlockState(), BlockMemory.Kind.PLACED, p);
            h.assertTrue(kept.getAsInt() == 2, "No hand, nothing remembered; the reader's own change is kept: " + kept.getAsInt());
            h.assertTrue(BlockMemory.near(level, Vec3.atCenterOf(h.absolutePos(stone)), 2.5, p.getUUID()).size() == 1,
                    "but a read never shows the reader their own");
            // A plain read on the spot replays it.
            p.setXRot(30);
            h.assertTrue(VibeSight.read(p, false, false) && VibeSight.changesReplayed(p) == 1,
                    "Read the Vibe on the spot replays the change: " + VibeSight.changesReplayed(p));
            h.assertTrue(told(CHAT, p).equals("vibe.heroesevolved.history.broke"), "and says who did what: " + told(CHAT, p));
            // Shift follows the hands that made it.
            h.assertTrue(VibeVisions.touch(p, true) && VibeVisions.kind(p) == VibeVisions.Kind.TOUCH,
                    "Shift + Read the Vibe where they changed it gives a vision of them");
            VibeVisions.wake(p);
            chunks.forEach(chunk -> BlockMemory.clear(level, chunk));
        }, p, owner));
    }

    @GameTest(template = "rewind_empty", batch = "vibe.vision.history", timeoutTicks = 40)
    public static void aChunkRemembersOnlyItsNewestChanges(GameTestHelper h) {
        ServerPlayer owner = player(h, "vibe-builder", 0, 5, 1);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        ChunkPos chunk = new ChunkPos(at);
        done(h, () -> {
            BlockMemory.clear(level, chunk);
            // Alternating kinds never merge, so each is its own entry.
            for (int i = 0; i < BlockMemory.CAP + 10; i++)
                BlockMemory.note(level, at, Blocks.STONE.defaultBlockState(),
                        i % 2 == 0 ? BlockMemory.Kind.PLACED : BlockMemory.Kind.BROKE, owner);
            h.assertTrue(BlockMemory.count(level, chunk) == BlockMemory.CAP,
                    "A chunk keeps at most " + BlockMemory.CAP + " changes: " + BlockMemory.count(level, chunk));
            var codec = BlockMemory.Memory.CODEC;
            var saved = codec.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                    level.getChunkAt(at).getData(ModDataAttachments.BLOCK_MEMORY)).getOrThrow();
            h.assertTrue(codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow().changes().size() == BlockMemory.CAP,
                    "and saves them with the chunk");
            BlockMemory.clear(level, chunk);
        }, owner);
    }
}
