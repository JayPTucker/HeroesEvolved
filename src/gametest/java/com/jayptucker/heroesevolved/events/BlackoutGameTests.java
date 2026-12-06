package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Totality's blackout (December 2026): the ground cracks for {@link BlackoutGeometry#RISE_TICKS} before something climbs
 * out, it comes only for those out under the sky, the light unmakes it, and every power comes back at once.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class BlackoutGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static ServerPlayer player(GameTestHelper h, Vec3 at) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Nightwatch"));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void gone(ServerPlayer p) { p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }

    private static List<Mob> dark(GameTestHelper h, BlockPos near) {
        return h.getLevel().getEntitiesOfClass(Mob.class, new AABB(near).inflate(3), m -> m.getTags().contains(Blackout.TAG));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "events.blackout.rise")
    public static void theGroundCracksBeforeSomethingClimbsOutAndTheLightUnmakesIt(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos a = at(h, 2, 2), b = at(h, 7, 7);
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 5, 5)));
        Blackout.rise(level, a, EntityType.SPIDER, p);
        Blackout.rise(level, b, EntityType.ZOMBIE, p);
        Vec3 middle = Vec3.atCenterOf(at(h, 5, 5));
        Mob[] made = new Mob[2];
        h.runAfterDelay(BlackoutGeometry.RISE_TICKS - 6, () -> {
            try {
                h.assertTrue(dark(h, a).isEmpty() && dark(h, b).isEmpty(), "The ground is still cracking: nothing out yet");
            } catch (RuntimeException | AssertionError e) { Blackout.clearNear(level, middle, 16); gone(p); throw e; }
        });
        h.runAfterDelay(BlackoutGeometry.RISE_TICKS + 3, () -> {
            try {
                List<Mob> spiders = dark(h, a), zombies = dark(h, b);
                h.assertTrue(spiders.size() == 1 && spiders.getFirst().getType() == EntityType.SPIDER, "A spider climbed out where the ground cracked");
                h.assertTrue(zombies.size() == 1 && zombies.getFirst().getType() == EntityType.ZOMBIE, "and a zombie");
                h.assertTrue(spiders.getFirst().getTarget() == p && zombies.getFirst().getTarget() == p, "Both come for the one out under the sky");
                Mob spider = spiders.getFirst(), zombie = zombies.getFirst();
                made[0] = spider;
                made[1] = zombie;
                // The light comes back.
                Blackout.unmake(level, spider);
                Blackout.unmake(level, zombie);
                h.assertTrue(spider.isRemoved(), "The spider sinks back into the ground");
                h.assertTrue(zombie.isAlive() && zombie.getRemainingFireTicks() > 0, "The dead catch fire");
                h.assertTrue(!zombie.getTags().contains(Blackout.TAG), "and are ordinary dead from then on");
                h.succeed();
            } finally {
                Blackout.clearNear(level, middle, 16);
                for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(middle, middle).inflate(16), m -> m.getTags().contains(Blackout.TAG))) m.discard();
                for (Mob m : made) if (m != null && !m.isRemoved()) m.discard();
                gone(p);
            }
        });
    }

    /**
     * Holds the chunks out to {@code r} of {@code middle} (those not held already). The dark rises only on entity-ticking
     * ground: round a real player that is their simulation distance, round a test only its own chunks, so whether this
     * passed once hung on where its neighbours stood.
     */
    private static java.util.List<net.minecraft.world.level.ChunkPos> hold(ServerLevel level, Vec3 middle, int r) {
        var out = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int cx = (Mth.floor(middle.x) - r) >> 4; cx <= (Mth.floor(middle.x) + r) >> 4; cx++)
            for (int cz = (Mth.floor(middle.z) - r) >> 4; cz <= (Mth.floor(middle.z) + r) >> 4; cz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                if (level.getForcedChunks().contains(chunk.toLong())) continue;
                level.setChunkForced(cx, cz, true);
                out.add(chunk);
            }
        return out;
    }

    private static boolean ticking(ServerLevel level, Vec3 middle, int r) {
        for (int cx = (Mth.floor(middle.x) - r) >> 4; cx <= (Mth.floor(middle.x) + r) >> 4; cx++)
            for (int cz = (Mth.floor(middle.z) - r) >> 4; cz <= (Mth.floor(middle.z) + r) >> 4; cz++)
                if (!level.isPositionEntityTicking(new net.minecraft.world.level.ChunkPos(cx, cz).getMiddleBlockPosition(Mth.floor(middle.y))))
                    return false;
        return true;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "events.blackout.wave")
    public static void aWaveComesOnlyForThoseOutUnderTheSky(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(at(h, 5, 5)));
        Vec3 middle = p.position();
        int reach = BlackoutGeometry.FAR + 1;
        var held = hold(level, middle, reach);
        int[] waited = {0};
        boolean[] done = {false};
        h.onEachTick(() -> {
            if (done[0] || !ticking(level, middle, reach) && ++waited[0] < 60) return;
            done[0] = true;
            try {
                wave(h, level, p, middle);
            } finally {
                for (var chunk : held) level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    private static void wave(GameTestHelper h, ServerLevel level, ServerPlayer p, Vec3 middle) {
        try {
            h.assertTrue(Blackout.perWave(Difficulty.PEACEFUL, 5) == 0 && Blackout.perWave(Difficulty.EASY, 0) == 1
                    && Blackout.perWave(Difficulty.NORMAL, 0) == 2 && Blackout.perWave(Difficulty.HARD, 0) == 3
                    && Blackout.perWave(Difficulty.NORMAL, 3) == 3, "More on harder difficulties and as the dark goes on; none on Peaceful");
            BlockPos spot = Blackout.spot(level, middle);
            h.assertTrue(spot != null, "Open ground near them");
            double d = Math.sqrt(Vec3.atBottomCenterOf(spot).multiply(1, 0, 1).distanceToSqr(middle.multiply(1, 0, 1)));
            h.assertTrue(d >= BlackoutGeometry.NEAR - 1 && d <= BlackoutGeometry.FAR + 1, "Not on top of them and not out of sight: " + d);
            h.assertTrue(Blackout.exposed(p), "Out under the sky");
            BlockPos roof = BlockPos.containing(p.getEyePosition()).above(2);
            level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            h.assertTrue(!Blackout.exposed(p), "Under a roof the dark doesn't find them");
            level.removeBlock(roof, false);
            int before = Blackout.rising();
            int sent = Blackout.send(level, p, 3);
            h.assertTrue(sent >= 1 && Blackout.rising() >= before + sent, "The ground cracks open near them: " + sent);
            h.assertTrue(Blackout.send(level, p, 20) <= BlackoutGeometry.MOST - sent, "Never more than " + BlackoutGeometry.MOST + " round anyone");
            h.succeed();
        } finally {
            Blackout.clearNear(level, middle, BlackoutGeometry.FAR + 4);
            gone(p);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "events.blackout.surge")
    public static void theLightBringsEveryPowerBackAtOnce(GameTestHelper h) {
        ServerPlayer gifted = player(h, Vec3.atBottomCenterOf(at(h, 3, 3)));
        ServerPlayer plain = player(h, Vec3.atBottomCenterOf(at(h, 7, 7)));
        try {
            gifted.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
            double full = PlayerEnergyService.getMaximumEnergy(gifted);
            if (PlayerEnergyService.getStamina(gifted) > full / 2) PlayerEnergyService.drain(gifted, PlayerEnergyService.getStamina(gifted) - full / 4);
            h.assertTrue(PlayerEnergyService.getStamina(gifted) < PlayerEnergyService.getMaximumEnergy(gifted), "Spent");
            h.assertTrue(Blackout.surge(gifted), "Their power comes back with the light");
            h.assertTrue(PlayerEnergyService.getStamina(gifted) >= PlayerEnergyService.getMaximumEnergy(gifted) - 1e-6, "all at once: a full bar");
            h.assertTrue(!Blackout.surge(plain), "Nothing surges in someone with no power");
            h.succeed();
        } finally {
            gone(gifted);
            gone(plain);
        }
    }
}
