package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.flare.SunStrike;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.BiConsumer;

/** Turning the flare (docs/the-director.md): the masts, the ring, the Director's rules and phases, the push, the finish, and his Glass. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TurningGameTests {
    private TurningGameTests() {}

    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = AbsorptionGameTests.player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        return p;
    }

    /** A bare yard, far from any other test's, by day; {@code run} gets it with everything of the turning forgotten, before and after. */
    private static void yard(GameTestHelper h, int x, BiConsumer<ServerLevel, OutpostStructure.Site> run) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos corner = new BlockPos(x, -50, 17_600);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(corner.offset(-8, 0, -12)), new ChunkPos(corner.offset(48, 0, 40))).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        long time = level.getDayTime();
        for (BlockPos at : BlockPos.betweenClosed(corner.offset(-2, 14, -8), corner.offset(43, 16, 34))) level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos at : BlockPos.betweenClosed(corner.offset(-2, 17, -8), corner.offset(43, 24, 34))) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        TurningData data = TurningData.get(server);
        FlareWatch.clear(server);
        data.clear();
        // What is added to chunks that aren't ticking yet can't be found by a search of the level, and on a busy machine they
        // take longer than any fixed wait.
        h.runAfterDelay(20, () -> {
            day(level, 4_000);
            try {
                LoadedGround.hold(h, chunks.stream().map(c -> c.getMiddleBlockPosition(corner.getY())).toArray(BlockPos[]::new));
                run.accept(level, new OutpostStructure.Site(corner, Rotation.NONE));
            }
            finally {
                NoonFight.stop();
                NoonGlassItem.stop();
                Masts.sent().forEach(MeridianGuard::discard);
                Masts.stop();
                data.clear();
                FlareWatch.clear(server);
                level.setDayTime(time);
                level.updateSkyBrightness();
                chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            }
            h.succeed();
        });
    }
    private static void day(ServerLevel level, long time) { level.setDayTime(level.getDayTime() / 24_000 * 24_000 + time); level.updateSkyBrightness(); }
    /** Nobody ticks a test's player, so their pose has to be said. */
    private static void crouch(ServerPlayer p, boolean down) { p.setShiftKeyDown(down); p.setPose(down ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING); }
    private static void put(ServerPlayer p, OutpostStructure.Site site, double x, double z, double lookX, double lookZ) {
        Vec3 at = site.point(x, NoonGeometry.FLOOR, z), to = site.point(lookX, NoonGeometry.FLOOR, lookZ).subtract(at);
        p.setPos(at);
        p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        p.setXRot(0);
        p.setYHeadRot(p.getYRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.invulnerableTime = 0;
        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        p.clearFire();
    }
    private static NoonFight begin(ServerLevel level, OutpostStructure.Site site, ServerPlayer p) {
        put(p, site, 20.5, 8, 20.5, 14);
        NoonFight f = NoonFight.begin(level, site, List.of(p), NoonFight.Why.TURNING);
        for (int i = 0; i <= NoonGeometry.RISE; i++) f.step();
        NoonFight.hold(100_000);
        return f;
    }
    private static void steps(NoonFight f, int n) { for (int i = 0; i < n; i++) f.step(); }
    /** Him at a place of the drawing, and {@code move} from its start to {@code past} ticks after it lands. */
    private static void cast(GameTestHelper h, NoonFight f, NoonMoves.Move move, double x, double z, int past) {
        Vec3 at = f.site().point(x, NoonGeometry.FLOOR, z);
        f.director().moveTo(at.x, at.y, at.z, f.director().getYRot(), 0);
        h.assertTrue(NoonFight.castNow(move), "He starts " + move);
        steps(f, f.cast.windup + past);
    }

    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", batch = "turning.masts", timeoutTicks = 100)
    public static void aMastFillsAndGuardsComeForIt(GameTestHelper h) {
        yard(h, 17_000, (level, site) -> {
            ServerPlayer p = player(h, "masts-1");
            put(p, site, 20.5, 12.5, 20.5, 20);
            MinecraftServer server = level.getServer();
            TurningData data = TurningData.get(server);
            h.assertTrue(Turning.lead(server, p).contains("ask people"), "First, somebody who knows the sky: " + Turning.lead(server, p));
            data.plan = true;
            BlockPos foot = Turning.middle(site);
            Masts.charge(level, foot, Masts.FULL * .25F, List.of(p));
            int first = Masts.sent().size();
            h.assertTrue(Math.abs(data.charge.get(foot) - .25F) < .001F && data.masts.isEmpty(), "A quarter full: " + data.charge);
            h.assertTrue(first >= 1 && Masts.sent().stream().allMatch(g -> foot.equals(g.post())), "Guards are on their way to it: " + first);
            h.assertTrue("flare".equals(Missions.at(p)), "With guards after them they are in the middle of a mission: " + Missions.at(p));
            put(p, site, 90, 12.5, 20.5, 20);
            h.assertTrue(Missions.at(p) == null, "and well away from it they aren't: " + Missions.at(p));
            put(p, site, 20.5, 12.5, 20.5, 20);
            Masts.charge(level, foot, Masts.FULL * .1F, List.of(p));
            h.assertTrue(Masts.sent().size() == first, "Not again for every blow of it");
            Masts.charge(level, foot, Masts.FULL * .2F, List.of(p));
            h.assertTrue(Masts.sent().size() > first, "More at the half");
            Masts.charge(level, foot, Masts.FULL, List.of(p));
            h.assertTrue(data.masts.equals(List.of(foot)) && data.charge.isEmpty(), "Full, it is turned for good: " + data.masts);
            h.assertTrue(Turning.lead(server, p).contains("2 more"), "The Journal counts: " + Turning.lead(server, p));
            var saved = TurningData.load(data.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
            h.assertTrue(saved.masts.equals(data.masts) && saved.plan, "and it is remembered");
        });
    }

    /** "RF first, a spot to plug in something, plus the powers": nothing anybody can do fills the coil before it, and once it is in, only powers do. */
    @GameTest(template = "rewind_empty", batch = "turning.socket", timeoutTicks = 100)
    public static void aMastWantsItsForgeEnergyAndThenPowers(GameTestHelper h) {
        yard(h, 17_050, (level, site) -> {
            ServerPlayer p = player(h, "socket-1");
            put(p, site, 20.5, 12.5, 20.5, 20);
            TurningData data = TurningData.get(level.getServer());
            data.plan = true;
            BlockPos foot = Turning.middle(site);
            level.setBlock(foot, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);        // as a station built before there were sockets has it
            MastSocket.Entity socket = Masts.socket(level, foot);
            h.assertTrue(socket != null && level.getBlockState(foot).is(com.jayptucker.heroesevolved.registry.ModBlocks.MAST_SOCKET.get()), "A station that never had one is given one");
            int most = socket.energy().getMaxEnergyStored();
            Masts.used(p, socket, 80);
            h.assertTrue(data.charge.isEmpty() && Masts.sent().isEmpty(), "A power does nothing for a dead mast, and nobody hears of it");
            // A cable, on any side of it.
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                var plug = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, foot, side);
                h.assertTrue(plug != null && plug.canReceive() && !plug.canExtract() && plug.receiveEnergy(1_000, false) == 1_000 && plug.extractEnergy(1_000, false) == 0, "It takes electricity from the " + side + ", and gives none back");
            }
            h.assertTrue(socket.energy().getEnergyStored() == 6_000, "All of it is in there: " + socket.energy().getEnergyStored());
            // By hand.
            Masts.crank(p, socket);
            h.assertTrue(socket.energy().getEnergyStored() == 6_000 + Masts.CRANK && data.charge.isEmpty(), "The crank makes electricity, and nothing else");
            // Lightning.
            int bolt = com.jayptucker.heroesevolved.grid.GridDisruption.charge(null, level, foot, 40_000);
            h.assertTrue(bolt == 40_000, "A Thunderstrike goes in whole: " + bolt);
            // A battery somebody holds against it: it gives what it has, and no more than is wanted.
            var small = new net.neoforged.neoforge.energy.EnergyStorage(100_000, 100_000, 1_000, 100_000);
            h.assertTrue(socket.pour(small) == 100_000 && small.getEnergyStored() == 0, "A battery empties into it");
            h.assertTrue(!socket.powered() && data.charge.isEmpty(), "Not yet: " + socket.energy().getEnergyStored());
            var large = new net.neoforged.neoforge.energy.EnergyStorage(5_000_000, 5_000_000, 5_000_000, 5_000_000);
            socket.pour(large);
            h.assertTrue(socket.powered() && large.getEnergyStored() == 5_000_000 - (most - 146_000 - Masts.CRANK), "and a big one is only out by what was wanted: " + large.getEnergyStored());
            // Then powers, and only powers.
            Masts.crank(p, socket);
            h.assertTrue(data.charge.isEmpty(), "The crank never fills the coil");
            Masts.used(p, socket, 80);
            h.assertTrue(Math.abs(data.charge.get(foot) - 80 / Masts.FULL) < .001F && !Masts.sent().isEmpty(), "A power does: " + data.charge);
            var saved = socket.saveWithoutMetadata(level.registryAccess());
            var again = new MastSocket.Entity(foot, level.getBlockState(foot));
            again.loadWithComponents(saved, level.registryAccess());
            h.assertTrue(again.powered(), "It keeps its electricity");
            Masts.used(p, socket, (int) Masts.FULL);
            h.assertTrue(data.masts.equals(List.of(foot)) && socket.energy().getEnergyStored() == 0, "Turned, it has used it");
        });
    }

    @GameTest(template = "rewind_empty", batch = "turning.ring", timeoutTicks = 100)
    public static void theRingWantsThreeMastsDaylightAndEverybody(GameTestHelper h) {
        yard(h, 17_100, (level, site) -> {
            TurningData data = TurningData.get(level.getServer());
            ServerPlayer a = player(h, "ring-1"), b = player(h, "ring-2");
            put(a, site, 20.5, 10, 20.5, 20);
            put(b, site, 24.5, 12.5, 20.5, 20);
            crouch(a, true); crouch(b, true);
            List<ServerPlayer> both = List.of(a, b);
            java.util.function.IntSupplier asks = () -> { int n = 0; while (n < 6 && !Turning.call(level, site, both)) n++; return n; };
            h.assertTrue(asks.getAsInt() == 6, "Nobody with a plan: a ring in the ground");
            data.plan = true;
            for (int i = 0; i < Masts.NEEDED - 1; i++) data.masts.add(new BlockPos(i, 0, 0));
            h.assertTrue(asks.getAsInt() == 6, "One mast short");
            data.masts.add(new BlockPos(99, 0, 0));
            day(level, 18_000);
            h.assertTrue(asks.getAsInt() == 6, "Not at night");
            day(level, 4_000);
            crouch(b, false);
            h.assertTrue(asks.getAsInt() == 6, "Not with one of them standing");
            crouch(b, true);
            int n = asks.getAsInt();
            h.assertTrue(n == NoonGeometry.CALL / 10 - 1 && NoonFight.now() != null, "All of them, by day, for two seconds: " + n);
            h.assertTrue("flare".equals(Missions.at(a)), "They are in the middle of a mission: " + Missions.at(a));
            h.assertTrue(NoonFight.now().fighters().size() == 2 && NoonFight.sheltered(a) && !SolarFlare.exposed(a), "Both are under the dome, and the flare doesn't reach them there");
            put(a, site, 90, 12.5, 20.5, 20);
            h.assertTrue(!NoonFight.sheltered(a), "Outside it is outside");
        });
    }

    /** The mirrors shield him, their light turns on him when they break, no one blow is too much of him, and left alone he recovers. */
    @GameTest(template = "rewind_empty", batch = "turning.mirrors", timeoutTicks = 100)
    public static void theMirrorsComeFirst(GameTestHelper h) {
        yard(h, 17_200, (level, site) -> {
            ServerPlayer p = player(h, "mirrors-1");
            NoonFight f = begin(level, site, p);
            DirectorEntity d = f.director();
            h.assertTrue(f.stage() == NoonFight.Stage.FIGHT && f.mirrors().size() == 2 && BossBars.of(net.minecraft.network.chat.Component.translatable("turning.heroesevolved.director.1")) == BossBars.Look.DIRECTOR, "He is out, behind two mirrors, under his own bar");
            h.assertTrue(!d.shouldDespawnInPeaceful() && f.mirrors().stream().noneMatch(NoonMirror::shouldDespawnInPeaceful), "A Peaceful world has him too: the story can't get past him without");
            float full = d.getMaxHealth();
            d.hurt(p.damageSources().playerAttack(p), 10);
            float shielded = full - d.getHealth();
            h.assertTrue(shielded > 0 && shielded <= 10 * NoonGeometry.SHIELDED + .01F, "Their light turns most of it aside: " + shielded);
            f.mirrors().getFirst().hurt(p.damageSources().playerAttack(p), 1000);
            h.assertTrue(f.mirrors().size() == 2, "Nothing breaks one at a blow");
            while (f.mirrors().size() == 2) f.mirrors().getFirst().hurt(p.damageSources().playerAttack(p), 1000);
            h.assertTrue(d.getHealth() <= full - shielded - full * NoonGeometry.BACKFIRE + .1F && d.state() == DirectorEntity.REELING, "Broken, it goes back through him: " + d.getHealth() + " of " + full);
            while (!f.mirrors().isEmpty()) f.mirrors().getFirst().hurt(p.damageSources().playerAttack(p), 1000);
            steps(f, NoonGeometry.BACKFIRE_REEL + 22);
            float before = d.getHealth();
            for (int i = 0; i < 5; i++) d.hurt(p.damageSources().playerAttack(p), 500);
            h.assertTrue(before - d.getHealth() > full * .02F && before - d.getHealth() <= full * NoonGeometry.HIT_CAP + .1F, "No burst takes him down: " + (before - d.getHealth()));
            put(p, site, 60, 12.5, 20.5, 14);
            before = d.getHealth();
            d.hurt(p.damageSources().playerAttack(p), 100);
            h.assertTrue(d.getHealth() == before, "Nor anyone from outside the dome");
            put(p, site, 20.5, 8, 20.5, 14);
            f.mirrors().forEach(m -> {});
            steps(f, NoonGeometry.IDLE + 100);
            h.assertTrue(d.getHealth() > before, "Left alone he gets his breath back: " + before + " to " + d.getHealth());
        });
    }

    /** Each of his lights has a way out: aside, a shadow, a turned head; and a blow that breaks him off. */
    @GameTest(template = "rewind_empty", batch = "turning.moves", timeoutTicks = 200)
    public static void everyLightHasAWayOut(GameTestHelper h) {
        yard(h, 17_300, (level, site) -> {
            ServerPlayer p = player(h, "moves-1");
            NoonFight f = begin(level, site, p);
            // The line, through where they stood.
            put(p, site, 20.5, 5, 20.5, 14);
            cast(h, f, NoonMoves.Move.LINE, 20.5, 14, 1);
            h.assertTrue(p.getHealth() < p.getMaxHealth(), "Standing in it: " + p.getHealth());
            put(p, site, 20.5, 5, 20.5, 14);
            Vec3 at = site.point(20.5, NoonGeometry.FLOOR, 14);
            f.director().moveTo(at.x, at.y, at.z, 0, 0);
            NoonFight.castNow(NoonMoves.Move.LINE);
            steps(f, 6);
            Vec3 aside = site.point(24.5, NoonGeometry.FLOOR, 5);
            p.setPos(aside);
            steps(f, f.cast.windup);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Beside it: " + p.getHealth());
            // The flash.
            put(p, site, 20.5, 6, 20.5, -4);
            cast(h, f, NoonMoves.Move.FLASH, 20.5, 14, 1);
            h.assertTrue(!p.hasEffect(MobEffects.BLINDNESS) && p.getHealth() == p.getMaxHealth(), "Looking away");
            put(p, site, 20.5, 6, 20.5, 14);
            cast(h, f, NoonMoves.Move.FLASH, 20.5, 14, 1);
            h.assertTrue(p.hasEffect(MobEffects.BLINDNESS), "Watching the glass");
            steps(f, 90);   // a cure before it is over is a blow of its own
            // Noon.
            put(p, site, 20.5, 6, 20.5, 14);
            cast(h, f, NoonMoves.Move.NOON, 20.5, 14, 1);
            float open = p.getMaxHealth() - p.getHealth();
            h.assertTrue(open >= 6, "In the open it is most of a life: " + open);
            double[] m = NoonGeometry.MIRRORS[0];
            double dx = m[0] - 20.5, dz = m[1] - 14, l = Math.hypot(dx, dz);
            put(p, site, m[0] + dx / l * 1.6, m[1] + dz / l * 1.6, 20.5, 14);
            cast(h, f, NoonMoves.Move.NOON, 20.5, 14, 1);
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "In a mirror's shadow, nothing: " + p.getHealth());
            steps(f, 21);
            h.assertTrue(f.director().state() == DirectorEntity.SPENT, "and he is spent after it");
            // A charged blow while he gathers one of them breaks it off.
            steps(f, NoonGeometry.SPENT_TICKS + 2);
            put(p, site, 20.5, 6, 20.5, 14);
            NoonFight.castNow(NoonMoves.Move.FOCUS);
            steps(f, 4);
            f.director().hurt(p.damageSources().playerAttack(p), 2);
            h.assertTrue(f.cast != null, "A tap doesn't");
            f.director().hurt(p.damageSources().playerAttack(p), 40);
            h.assertTrue(f.cast == null && f.director().state() == DirectorEntity.REELING, "A real one does");
        });
    }

    /** Three phases, his end, the rings, the flare thrown back; and it can all be tried again when it is lost. */
    @GameTest(template = "rewind_empty", batch = "turning.whole", timeoutTicks = 200)
    public static void fromHisFirstLightToTheLast(GameTestHelper h) {
        yard(h, 17_400, (level, site) -> {
            MinecraftServer server = level.getServer();
            TurningData data = TurningData.get(server);
            ServerPlayer p = player(h, "whole-1");
            FlareWatch.hitsIn(server, 60 * 60_000);
            data.plan = true;
            NoonFight f = begin(level, site, p);
            put(p, site, 80, 12.5, 20.5, 14);
            steps(f, NoonGeometry.EMPTY + 2);
            h.assertTrue(NoonFight.now() == null && level.getEntitiesOfClass(DirectorEntity.class, new net.minecraft.world.phys.AABB(Turning.middle(site)).inflate(60), e -> !e.isRemoved()).isEmpty(), "Nobody left under it: the dome falls and he goes");
            h.assertTrue(data.beaten == 0, "and he is still to be met");

            f = begin(level, site, p);
            h.assertTrue(NoonFight.truce(p), "To begin with his guards keep out of it");
            for (int phase = 2; phase <= 3; phase++) {
                NoonFight.next();
                h.assertTrue(f.phase() == phase && f.director().state() == DirectorEntity.CALLING, "Phase " + phase);
                steps(f, NoonGeometry.CHANGE + 1);
                NoonFight.hold(100_000);
                h.assertTrue(f.mirrors().size() == NoonGeometry.LIT[phase - 1], "More mirrors each time: " + f.mirrors().size());
                h.assertTrue(!NoonFight.truce(p) && NoonFight.status().contains("phase " + phase), "and his guards are in it: " + NoonFight.status());
            }
            // The light he pours stops in a shadow, and any power that cuts a curse stops it too.
            put(p, site, 20.5, 6, 20.5, 14);
            cast(h, f, NoonMoves.Move.WICK, 20.5, 14, 3);
            h.assertTrue(f.wick == p && f.director().lock() == com.jayptucker.heroesevolved.combat.BossLocks.Lock.CURSE, "The light is on them, and it is a lock to open");
            f.director().hurt(p.damageSources().playerAttack(p), 40);
            h.assertTrue(f.wick == null && f.director().lock() == null, "A hard blow at him puts it out");
            NoonFight.next();
            h.assertTrue(f.stage() == NoonFight.Stage.DYING, "He is beaten");
            steps(f, NoonGeometry.DEATH + 1);
            h.assertTrue(f.stage() == NoonFight.Stage.PUSH && data.beaten == 1, "What is left is the push");
            h.assertTrue(p.getInventory().contains(s -> s.is(ModItems.NOON_GLASS.get())), "His Glass is theirs");

            // The rings: any power, the right one far more, a crouch a little, and a ring left alone runs back.
            put(p, site, NoonGeometry.FIELD[0], NoonGeometry.FIELD[1], 20.5, 20);
            Turning.used(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", "pyrokinesis"), 20);
            float any = f.field();
            Turning.used(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", "aurora"), 20);
            float own = f.field() - any;
            h.assertTrue(any > 0 && Math.abs(own - any * NoonGeometry.OWN) < .001F && f.light() == 0, "Any power feeds the ring its user stands in, its own three times over: " + any + ", " + own);
            crouch(p, true);
            float before = f.field();
            steps(f, 20);
            h.assertTrue(f.field() > before, "Crouching in it helps");
            crouch(p, false);
            put(p, site, 20.5, 20, 20.5, 6);
            before = f.field();
            steps(f, 40);
            h.assertTrue(f.field() < before, "Left alone it runs back");
            NoonFight.stop();
            f = NoonFight.begin(level, site, List.of(p), NoonFight.Why.TURNING);
            steps(f, NoonGeometry.RISE / 2 + 1);
            h.assertTrue(f.stage() == NoonFight.Stage.PUSH && f.director() == null, "Tried again, it goes straight to the push");
            NoonFight.next();
            f.step();
            h.assertTrue(f.stage() == NoonFight.Stage.FINISH && !FlareWatch.turned(server), "Both full: it goes");
            steps(f, NoonGeometry.THROWN + 1);
            h.assertTrue(FlareWatch.turned(server) && FlareNews.stage(server) == FlareNews.Stage.TURNED, "The flare is turned");
            steps(f, NoonGeometry.FINISH);
            h.assertTrue(NoonFight.now() == null, "and it is over");

            // Again, for its own sake, with his Glass.
            put(p, site, 20.5, 10, 20.5, 20);
            crouch(p, true);
            int n = 0;
            while (n < 6 && !Turning.call(level, site, List.of(p))) n++;
            h.assertTrue(n < 6 && NoonFight.now().again, "The Glass calls him back");
            steps(NoonFight.now(), NoonGeometry.RISE + 1);
            h.assertTrue(NoonFight.now().stage() == NoonFight.Stage.FIGHT, "He comes");
        });
    }

    /** Noon, brought down with his Glass. */
    @GameTest(template = "rewind_empty", batch = "turning.glass", timeoutTicks = 100)
    public static void theGlassBringsNoonDown(GameTestHelper h) {
        yard(h, 17_500, (level, site) -> {
            ServerPlayer p = player(h, "glass-1");
            put(p, site, 20.5, 6, 20.5, 14);
            var near = EntityType.ZOMBIE.create(level);
            var far = EntityType.ZOMBIE.create(level);
            Vec3 at = site.point(20.5, NoonGeometry.FLOOR, 14), away = site.point(20.5, NoonGeometry.FLOOR, 20);
            near.setNoAi(true); far.setNoAi(true);
            near.moveTo(at.x, at.y, at.z, 0, 0); far.moveTo(away.x, away.y, away.z, 0, 0);
            level.addFreshEntity(near); level.addFreshEntity(far);
            NoonGlassItem.cast(p, at);
            int now = level.getServer().getTickCount();
            NoonGlassItem.tick(now + 5);
            h.assertTrue(near.getHealth() == near.getMaxHealth(), "It is marked first");
            NoonGlassItem.tick(now + 40);
            h.assertTrue(near.getHealth() < near.getMaxHealth() && far.getHealth() == far.getMaxHealth() && p.getHealth() == p.getMaxHealth(), "Then it lands, there and nowhere else: " + near.getHealth() + ", " + far.getHealth());
            near.discard(); far.discard();
        });
    }

    /** Guynorman, asked everything he can be asked: he can't name the flare until it is found, and can't have a plan until he has read of it. */
    @GameTest(template = "rewind_empty", batch = "turning.neighbour", timeoutTicks = 100)
    public static void heKnowsOnlyWhatHeCould(GameTestHelper h) {
        yard(h, 17_700, (level, site) -> {
            MinecraftServer server = level.getServer();
            TurningData data = TurningData.get(server);
            ServerPlayer p = player(h, "neighbour-1");
            put(p, site, 20.5, 8, 20.5, 14);
            var him = com.jayptucker.heroesevolved.story.actor.StoryActorEntity.spawn(level, com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.GUYNORMAN, site.point(20.5, NoonGeometry.FLOOR, 10), 0, Neighbour.TAG);
            h.assertTrue(him != null, "He is there");
            try {
                java.util.Set<String> before = everything(p, him);
                h.assertTrue(before.size() > 12, "He has plenty to say: " + before.size());
                for (String line : before) {
                    String low = line.toLowerCase(java.util.Locale.ROOT);
                    for (String no : List.of("flare", "sylar", "odessa", "primatech", "eclipse")) h.assertTrue(!low.contains(no), "He can't know of " + no + ": " + line);
                }
                h.assertTrue(!data.plan && data.met.contains(p.getUUID()), "They have met, and that is all");
                FlareWatch.found(p);
                java.util.Set<String> after = everything(p, him);
                h.assertTrue(data.plan && after.stream().anyMatch(l -> l.contains("flare")), "Shown the readings, he says what it is and has a plan");
                h.assertTrue(Turning.lead(server, p) != null && !Turning.lead(server, p).contains("ask people"), "and the Journal goes on: " + Turning.lead(server, p));
            } finally {
                com.jayptucker.heroesevolved.story.dialogue.Dialogue.quit(p);
                him.discard();
            }
        });
    }
    /** Every line he says, choosing each reply that hasn't been chosen, until only the goodbye is left. */
    private static java.util.Set<String> everything(ServerPlayer p, com.jayptucker.heroesevolved.story.actor.StoryActorEntity him) {
        java.util.Set<String> said = new java.util.LinkedHashSet<>(), chosen = new java.util.HashSet<>();
        Neighbour.talk(p, him);
        var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
        for (int i = 0; i < 400 && talk != null && !talk.over(); i++) {
            said.add(talk.line());
            if (!talk.asking()) { com.jayptucker.heroesevolved.story.dialogue.Dialogue.advance(p); continue; }
            List<String> replies = com.jayptucker.heroesevolved.story.dialogue.Dialogue.replies(talk);
            int at = 0;
            while (at < replies.size() - 1 && !replies.get(at).startsWith("(") && !chosen.add(replies.get(at))) at++;
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.choose(p, at);
        }
        return said;
    }

    /** What anyone says of it: nothing of a flare before the readings are found, and never anything of the old world. */
    @GameTest(template = "rewind_empty", batch = "turning.words", timeoutTicks = 100)
    public static void nobodySaysMoreThanTheyKnow(GameTestHelper h) {
        yard(h, 17_600, (level, site) -> {
            MinecraftServer server = level.getServer();
            FlareWatch.clear(server);
            SunStrike.undo(server);
            // (Whole; struck; and then what the readings say is left.)
            long[] left = {-1, -1, 13 * 86_400_000L, 5 * 86_400_000L, 2 * 86_400_000L, 3_600_000L, 0};
            for (int s = 0; s <= left.length; s++) {
                if (s == left.length) FlareWatch.turn(server); else if (left[s] >= 0) FlareWatch.hitsIn(server, left[s]); else if (s == 1) FlareWatch.strike(server);
                h.assertTrue(FlareNews.stage(server).ordinal() == s, "Stage " + s + ": " + FlareNews.stage(server));
                java.util.Set<String> said = new java.util.HashSet<>(List.of(FlareNews.street(server)));
                for (int i = 0; i < 120; i++) { said.add(FlareNews.radio(server, "Milford", level.random)); said.add(FlareNews.lamps(server, level.random)); }
                for (String line : said) {
                    String low = line.toLowerCase(java.util.Locale.ROOT);
                    h.assertTrue(s > 1 || !low.contains("flare"), "Before the readings nobody says so: " + line);
                    if (s == 0) for (String no : List.of("sun ", "sun.", "sun!", "sun,", "hiss", "struck")) h.assertTrue(!low.contains(no), "There is nothing the matter with a whole sun: " + line);
                    for (String old : List.of("sylar", "odessa", "primatech", "the company", "eclipse", "suresh")) h.assertTrue(!low.contains(old), "Nobody here has heard of " + old + ": " + line);
                }
            }
        });
    }

    /** The Bureau's people aren't set alight by the sun they were dressed for. */
    @GameTest(template = "rewind_empty", batch = "turning.coats", timeoutTicks = 60)
    public static void theSunSparesTheirCoats(GameTestHelper h) {
        MeridianGuard g = ModEntities.MERIDIAN_GUARD.get().create(h.getLevel());
        h.assertTrue(SolarFlare.spares(g) && !SolarFlare.spares(EntityType.COW.create(h.getLevel())), "Guards are spared, cattle aren't");
        h.succeed();
    }
}
