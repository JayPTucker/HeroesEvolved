package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameType;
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
import java.util.function.Consumer;

/** The ice is real terrain; its control, counterplay and recovery remain server-owned. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryoReworkGameTests {
    static ServerPlayer player(GameTestHelper h, int x, boolean cryo) {
        return player(h, x, cryo, packet -> {});
    }

    private static ServerPlayer player(GameTestHelper h, int x, boolean cryo, Consumer<Packet<?>> packets) {
        for (BlockPos pos : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)),
                h.absolutePos(new BlockPos(11, 1, 11)))) h.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ice-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return !isAlliedTo(other); }
        };
        try {
            Connection c = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (c.channel() == null) channel.set(c, new EmbeddedChannel());
            p.connection = new ServerGamePacketListenerImpl(p.server, c, p,
                    CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) { packets.accept(packet); }
            };
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, 3))));
        p.setNoGravity(true); p.setYRot(0); p.setXRot(0); p.setGameMode(GameType.SURVIVAL);
        if (cryo) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                    .assignDormant(ModAbilities.CRYOKINESIS_ID).unlock(ModAbilities.CRYOKINESIS_ID));
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.CRYOKINESIS_ID));
        }
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        h.getLevel().addNewPlayer(p);
        return p;
    }
    private static Mob enemy(GameTestHelper h, ServerPlayer p, double distance) {
        var t = EntityType.PILLAGER.create(h.getLevel());
        t.setNoAi(true); t.setNoGravity(true); t.setPersistenceRequired();
        t.setPos(p.position().add(0, 0, distance)); h.getLevel().addFreshEntity(t); return t;
    }
    static void aim(ServerPlayer p, Vec3 point) {
        Vec3 delta = point.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
    }
    static void clean(ServerPlayer... players) {
        for (ServerPlayer p : players) { CryoService.stopAll(p); p.discard(); }
    }

    private static void assign(ServerPlayer player, ResourceLocation power) {
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        player.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                player.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
    }

    @SuppressWarnings("unchecked")
    private static void registerReactor(ServerPlayer player, boolean register) {
        try {
            PlayerList list = player.server.getPlayerList();
            Field players = PlayerList.class.getDeclaredField("players");
            Field byId = PlayerList.class.getDeclaredField("playersByUUID");
            players.setAccessible(true);
            byId.setAccessible(true);
            var connected = (List<ServerPlayer>) players.get(list);
            var indexed = (Map<UUID, ServerPlayer>) byId.get(list);
            if (register) {
                connected.add(player);
                indexed.put(player.getUUID(), player);
            } else {
                connected.remove(player);
                indexed.remove(player.getUUID());
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void cleanReactor(ServerPlayer caster, ServerPlayer reactor) {
        RadiationService.stopAll(reactor);
        registerReactor(reactor, false);
        clean(caster, reactor);
    }
    private static String ownerState(ServerPlayer p) {
        return " alive=" + p.isAlive() + " removed=" + p.isRemoved()
                + " canAct=" + com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p)
                + " authorized=" + CryoMoves.authorized(p) + " at=" + p.position()
                + " below=" + p.level().getBlockState(p.blockPosition().below())
                + " body=" + p.level().getBlockState(p.blockPosition());
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_stream")
    public static void heldIceBlastBuildsFrostAndReleaseStopsFeedingIt(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true); Mob t = enemy(h, p, 4);
        aim(p, t.getBoundingBox().getCenter());
        h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) == AbilityUseResult.SUCCESS,
                "The primary key must start Ice Blast");
        int initial = CryoService.frostAmount(t);
        h.runAfterDelay(12, () -> {
            h.assertTrue(CryoService.frostAmount(t) > initial, "Holding swept cold must keep building real Frost after its first pulse");
            AbilityUseService.releaseAssignedAction(p, AbilitySlot.PRIMARY);
            int before = CryoService.frostAmount(t);
            h.runAfterDelay(8, () -> {
                try {
                    h.assertTrue(!CryoBlastService.isStreaming(p) && CryoService.frostAmount(t) <= before,
                            "Releasing the key ends the stream and its Frost application");
                    h.succeed();
                } finally { t.discard(); clean(p); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rework_stream", timeoutTicks = 430)
    public static void heldIceBlastFreezesSolidsByHardness(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true);
        BlockPos stone = h.absolutePos(new BlockPos(3, 3, 6));
        BlockPos edge = stone.above();
        BlockPos corner = edge.east();
        BlockPos covered = stone.west();
        BlockPos obsidian = h.absolutePos(new BlockPos(5, 3, 6));
        BlockPos softerNeighbor = obsidian.east();
        var level = h.getLevel();
        for (BlockPos pos : List.of(stone, edge, corner, covered))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(covered.north(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(obsidian, Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(softerNeighbor, Blocks.DIRT.defaultBlockState());
        aim(caster, Vec3.atCenterOf(stone));

        try {
            h.assertTrue(CryoBlastService.start(caster, 5),
                    "The stream starts");
        } catch (RuntimeException e) {
            clean(caster);
            throw e;
        }
        h.runAfterDelay(12, () -> {
            try {
                h.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "A short hit does not freeze stone");
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(36, () -> {
            try {
                var frozen = level.getBlockState(stone);
                h.assertTrue(FrostConstructBlock.isFrost(frozen) && frozen.getDestroySpeed(level, stone) <= 1,
                        "Sustained cold turns the wall into brittle ice, including a block covered above");
                h.assertTrue(level.getBlockState(edge).is(Blocks.STONE) && level.getBlockState(corner).is(Blocks.STONE),
                        "The block under the aim freezes before the surrounding area");
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(52, () -> {
            try {
                h.assertTrue(FrostConstructBlock.isFrost(level.getBlockState(edge)) && level.getBlockState(corner).is(Blocks.STONE),
                        "The closest neighbor freezes before the corner");
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(65, () -> {
            try {
                h.assertTrue(FrostConstructBlock.isFrost(level.getBlockState(corner)), "Holding aim also freezes the corners");
                h.assertTrue(level.getBlockState(covered).is(Blocks.STONE), "Cold splash cannot reach through a covered face");
                h.assertTrue(caster.gameMode.destroyBlock(stone), "The brittle block can be broken by hand");
                aim(caster, Vec3.atCenterOf(obsidian));
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(125, () -> {
            try {
                h.assertTrue(level.getBlockState(obsidian).is(Blocks.OBSIDIAN), "Obsidian needs longer than stone");
                h.assertTrue(level.getBlockState(softerNeighbor).is(Blocks.DIRT),
                        "A softer neighbor cannot complete its freeze before the targeted block");
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(152, () -> {
            try {
                h.assertTrue(FrostConstructBlock.isFrost(level.getBlockState(obsidian))
                                && FrostConstructBlock.isFrost(level.getBlockState(softerNeighbor)),
                        "Sustained cold freezes the targeted obsidian and then its softer neighbor");
            } finally {
                clean(caster);
            }
        });
        h.runAfterDelay(405, () -> {
            h.assertTrue(level.getBlockState(stone).isAir(), "Shattered ice stays broken when the thaw timer expires");
            h.assertTrue(level.getBlockState(obsidian).is(Blocks.OBSIDIAN), "Unbroken ice thaws to its original block");
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rework_stream", timeoutTicks = 180)
    public static void heldIceBlastTurnsWaterToIceAndLavaToObsidian(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true);
        BlockPos water = h.absolutePos(new BlockPos(3, 3, 6));
        BlockPos lava = h.absolutePos(new BlockPos(6, 3, 6));
        var level = h.getLevel();
        for (BlockPos pos : List.of(water, lava)) {
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            for (Direction side : Direction.Plane.HORIZONTAL)
                level.setBlockAndUpdate(pos.relative(side), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
        caster.setPos(caster.position().add(0, 3, 0));
        aim(caster, Vec3.atBottomCenterOf(water).add(0, .78, 0));
        try {
            h.assertTrue(CryoBlastService.start(caster, 1), "Ice Blast starts while aiming at the tank");
        } catch (RuntimeException e) {
            clean(caster);
            throw e;
        }

        h.runAfterDelay(16, () -> {
            try {
                h.assertTrue(level.getBlockState(water).is(Blocks.ICE), "Aimed cold turns water directly into ice");
                aim(caster, Vec3.atBottomCenterOf(lava).add(0, .78, 0));
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(50, () -> {
            try {
                h.assertTrue(level.getBlockState(lava).is(Blocks.OBSIDIAN), "Aimed cold hardens lava into obsidian");
            } catch (RuntimeException e) {
                clean(caster);
                throw e;
            }
        });
        h.runAfterDelay(130, () -> {
            try {
                h.assertTrue(level.getBlockState(lava).is(Blocks.OBSIDIAN), "Continued contact leaves the newly cooled lava solid");
                h.succeed();
            } finally {
                clean(caster);
            }
        });
    }

    /** Stairs used to be skipped because they aren't a full block (Trello, November 2026). */
    @GameTest(template = "rewind_empty", batch = "cryo.rework_terrain_shapes")
    public static void stairsAndSlabsFreezeAndThawBackAsTheyWere(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true);
        var level = h.getLevel();
        BlockPos stair = h.absolutePos(new BlockPos(2, 3, 6)), slab = h.absolutePos(new BlockPos(6, 3, 6)),
                topSlab = h.absolutePos(new BlockPos(10, 3, 6)), fence = h.absolutePos(new BlockPos(6, 3, 10));
        var stairState = Blocks.STONE_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST)
                .setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
        var slabState = Blocks.STONE_SLAB.defaultBlockState();
        var topState = Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        level.setBlockAndUpdate(stair, stairState);
        level.setBlockAndUpdate(slab, slabState);
        level.setBlockAndUpdate(topSlab, topState);
        level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
        try {
            for (BlockPos pos : List.of(stair, slab, topSlab, fence)) {
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -.5), Direction.NORTH, pos, false);
                for (int i = 0; i < 4; i++) TerrainFrost.projectile(level, hit, caster, true);
            }
            var frozenStair = level.getBlockState(stair);
            h.assertTrue(FrostConstructBlock.isFrost(frozenStair)
                    && frozenStair.getValue(FrostConstructBlock.FORM) == FrostConstructBlock.Form.SURFACE,
                    "Sustained cold freezes stairs into a block of frost: " + frozenStair);
            h.assertTrue(level.getBlockState(slab).getValue(FrostConstructBlock.FORM) == FrostConstructBlock.Form.LOW,
                    "A bottom slab freezes into the low half, so the floor keeps its height");
            h.assertTrue(level.getBlockState(topSlab).getValue(FrostConstructBlock.FORM) == FrostConstructBlock.Form.DECK,
                    "A top slab freezes into the high half");
            h.assertTrue(level.getBlockState(fence).is(Blocks.OAK_FENCE), "A thin block like a fence is left alone");
            for (BlockPos pos : List.of(stair, slab, topSlab)) TemporaryBlocks.restore(level, pos, null);
            h.assertTrue(level.getBlockState(stair) == stairState, "Thawed stairs face the way they did: " + level.getBlockState(stair));
            h.assertTrue(level.getBlockState(slab) == slabState && level.getBlockState(topSlab) == topState,
                    "Thawed slabs come back as they were");
            h.succeed();
        } finally {
            clean(caster);
        }
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rework_terrain_fade", timeoutTicks = 160)
    public static void partialColdGradesAcrossThePatchAndFades(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true);
        var level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(3, 3, 6));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, 0), center.offset(1, 1, 0)))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        BlockPos edge = center.above(), corner = center.above().east();
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(center).add(0, 0, -.5), Direction.NORTH, center, false);
        try {
            // Three shard hits: well short of the thirty that stone needs.
            for (int i = 0; i < 3; i++) TerrainFrost.projectile(level, hit, caster, false);
            double middle = TerrainFrost.progress(level, center), side = TerrainFrost.progress(level, edge),
                    far = TerrainFrost.progress(level, corner);
            h.assertTrue(middle > side && side > far && far > 0,
                    "Cold builds fastest where it hits, then the edges, then the corners: " + middle + ", " + side + ", " + far);
            h.assertTrue(level.getBlockState(center).is(Blocks.STONE), "A few hits leave stone standing");
        } catch (RuntimeException e) {
            clean(caster);
            throw e;
        }
        h.runAfterDelay(TerrainFrost.CONTACT_TIMEOUT + 5, () -> {
            try {
                h.assertTrue(TerrainFrost.progress(level, center) == 0 && TerrainFrost.progress(level, corner) == 0,
                        "Unfinished cold fades once the hits stop");
                h.assertTrue(level.getBlockState(center).is(Blocks.STONE) && level.getBlockState(edge).is(Blocks.STONE),
                        "Faded cold leaves the terrain as it was");
                // Starting again starts from nothing.
                TerrainFrost.projectile(level, hit, caster, false);
                h.assertTrue(TerrainFrost.progress(level, center) < .2, "Cold that faded does not come back");
                h.succeed();
            } finally {
                clean(caster);
            }
        });
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_reactor", timeoutTicks=740)
    public static void iceBlastPausesAndDefusesALateInvoluntaryDetonation(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true), reactor = player(h, 3, false);
        reactor.setPos(caster.position().add(0, 0, 4));
        assign(reactor, ModAbilities.RADIATION_ID);
        registerReactor(reactor, true);
        RadiationService.addMass(reactor, RadiationService.MAXIMUM_MASS);
        RadiationService.beginDetonation(reactor, 5, false);
        int start = RadiationService.visualState(reactor).remaining() - 24;
        float health = reactor.getHealth();
        // Four blocks from a meltdown near its end is inside its lethal near-field: the cryokinetic needs a suit.
        com.jayptucker.heroesevolved.radiation.MeltdownFieldGameTests.suit(caster, false);
        aim(caster, reactor.getBoundingBox().getCenter());
        PlayerProgressionService.setLevel(caster, 1);
        // The heat eats the floor now and then; this player never falls, and a press off the ground is another move.
        caster.setOnGround(true);
        h.runAfterDelay(start, () -> {
            try {
                h.assertTrue(RadiationService.isDetonating(reactor), "The involuntary charge must be approaching detonation");
                h.assertTrue(AbilityUseService.activateAssignedAction(caster, AbilitySlot.PRIMARY, false) == AbilityUseResult.SUCCESS,
                        "A tier-one Ice Blast must be able to start the rescue");
            } catch (RuntimeException | AssertionError e) {
                cleanReactor(caster, reactor);
                throw e;
            }
        });
        h.runAfterDelay(start + 210, () -> {
            try {
                h.assertTrue(RadiationService.isDetonating(reactor) && RadiationService.mass(reactor) < 100,
                        "The aimed beam must keep the live charge on hold and still be cooling after ten seconds");
            } catch (RuntimeException | AssertionError e) {
                cleanReactor(caster, reactor);
                throw e;
            }
        });
        h.runAfterDelay(start + 248, () -> {
            try {
                h.assertTrue(!RadiationService.critical(reactor) && RadiationService.mass(reactor) <= 30,
                        "Twelve seconds of continuous contact must end the detonation and lower its Core");
                h.assertTrue(reactor.getHealth() == health && !CryoService.isFrozen(reactor),
                        "Cooling a reactor must be safe even in co-op");
                h.assertTrue(CryoBlastService.spendCharge(caster) && !CryoBlastService.spendCharge(caster),
                        "Absorbed Core must prime exactly one enhanced shatter");
                h.succeed();
            } finally { cleanReactor(caster, reactor); }
        });
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_pyro_quench")
    public static void solidFreezeCancelsPyroChannelsAndHeat(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true), pyro = player(h, 5, false);
        var foe = net.minecraft.world.entity.EntityType.PILLAGER.create(h.getLevel());
        try {
            assign(pyro, ModAbilities.PYROKINESIS_ID);
            foe.setNoAi(true); foe.setPos(pyro.position().add(0, 0, 3)); foe.setRemainingFireTicks(100);
            h.getLevel().addFreshEntity(foe);
            h.assertTrue(com.jayptucker.heroesevolved.pyro.Embers.starve(pyro, foe) && com.jayptucker.heroesevolved.pyro.Embers.breaths(pyro) == 1,
                    "A Pyro user must be able to hold a fire dark");
            h.assertTrue(CryoService.freezeSolid(pyro, 45, caster), "The Cryo shell must form around the Pyro user");
            h.assertTrue(com.jayptucker.heroesevolved.pyro.Embers.breaths(pyro) == 0 && !com.jayptucker.heroesevolved.pyro.PyroMoves.free(pyro),
                    "Freezing must immediately put out everything they held, and hold them");
            h.succeed();
        } finally {
            foe.discard();
            PyroService.forget(pyro);
            clean(caster, pyro);
        }
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_fire_cover")
    public static void iceBlastExtinguishesExposedFireButRespectsCover(GameTestHelper h) {
        ServerPlayer caster = player(h, 3, true);
        BlockPos near = h.absolutePos(new BlockPos(3, 3, 5));
        BlockPos far = h.absolutePos(new BlockPos(3, 3, 8));
        var level = h.getLevel();
        level.setBlock(near.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(far.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(near.south(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(near, Blocks.FIRE.defaultBlockState(), 3);
        level.setBlock(far, Blocks.SOUL_FIRE.defaultBlockState(), 3);
        level.setBlock(far.below(), Blocks.SOUL_SOIL.defaultBlockState(), 3);
        aim(caster, Vec3.atCenterOf(near));
        CryoBlastService.start(caster, 1);
        h.runAfterDelay(10, () -> {
            try {
                h.assertTrue(!level.getBlockState(near).is(Blocks.FIRE) && level.getBlockState(far).is(Blocks.SOUL_FIRE),
                        "Ice Blast must put out exposed fire and stop at cover");
                h.succeed();
            } finally { clean(caster); }
        });
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_struggle")
    public static void frozenPlayersCanCrackTheirShellButCannotSpamEscapePackets(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true), trapped = player(h, 6, false);
        h.assertTrue(CryoService.freezeSolid(trapped, 60, p), "The opposing player must be encased");
        h.assertTrue(CryoService.struggle(trapped), "A real first struggle press contributes a crack");
        h.assertTrue(!CryoService.struggle(trapped) && CryoService.isFrozen(trapped),
                "Repeated packets in the same tick cannot instantly break the shell");
        h.onEachTick(() -> { if (h.getLevel().getGameTime() % 4 == 0) CryoService.struggle(trapped); });
        h.runAfterDelay(44, () -> {
            try {
                h.assertTrue(!CryoService.isFrozen(trapped), "Repeated deliberate input can free a trapped player before expiry");
                h.succeed();
            } finally { clean(p, trapped); }
        });
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_iced_voice")
    public static void theVoiceChatHearsAFrozenPlayerThroughIceUntilItBreaks(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true), trapped = player(h, 6, false);
        try {
            h.assertTrue(CryoService.freezeSolid(trapped, 60, p), "The opposing player must be encased");
            CryoService.tick(h.getLevel().getServer());
            h.assertTrue(IcedVoice.muffled(trapped.getUUID()) && !IcedVoice.muffled(p.getUUID()),
                    "The encased player's voice comes from inside the ice, and nobody else's does");
            CryoService.releaseEntity(trapped);
            CryoService.tick(h.getLevel().getServer());
            h.assertTrue(!IcedVoice.muffled(trapped.getUUID()), "Once the ice breaks, the voice chat hears them clearly again");
            h.succeed();
        } finally { clean(p, trapped); }
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_iced_voice_sound")
    public static void iceMufflesAVoiceAndLetsItGoUntouched(GameTestHelper h) {
        h.assertTrue(toneLevel(250) > .3 && toneLevel(250) < 1.5, "A frozen voice's body still comes through (" + toneLevel(250) + ")");
        h.assertTrue(toneLevel(3000) < .1, "but the ice stops its brightness (" + toneLevel(3000) + ")");
        IcedVoice voice = new IcedVoice();
        int frame = 0;
        for (; frame < 10; frame++) voice.process(tone(3000, frame), false, frame * 20_000_000L);
        short[] first = tone(3000, frame), clear = first.clone();
        voice.process(first, true, frame++ * 20_000_000L);
        h.assertTrue(level(clear, first) > .7, "Freezing mid-sentence closes the ice over the voice rather than clicking shut");
        for (int i = 0; i < 8; i++, frame++) voice.process(tone(3000, frame), true, frame * 20_000_000L);
        short[] held = tone(3000, frame);
        voice.process(held, true, frame++ * 20_000_000L);
        h.assertTrue(level(tone(3000, frame - 1), held) < .1, "Within a tenth of a second or so the voice is fully muffled");
        for (int i = 0; i < 16; i++, frame++) voice.process(tone(3000, frame), false, frame * 20_000_000L);
        short[] thawed = tone(3000, frame);
        h.assertTrue(voice.process(thawed, false, frame++ * 20_000_000L) && java.util.Arrays.equals(thawed, tone(3000, frame - 1)),
                "A third of a second after the thaw the voice is exactly as spoken, still on the re-encoded stream mid-sentence");
        h.assertTrue(!voice.process(tone(3000, frame), false, frame * 20_000_000L + 500_000_000L),
                "and after a pause it goes back to the speaker's own stream");
        IcedVoice fresh = new IcedVoice();
        short[] opening = tone(3000, 0);
        fresh.process(opening, true, 0);
        h.assertTrue(level(tone(3000, 0), opening) < .1, "A sentence begun inside the ice is muffled from its first word");
        short[] silence = new short[960];
        fresh.process(silence, true, 5_000_000_000L);
        boolean quiet = true;
        for (short sample : silence) quiet &= sample == 0;
        h.assertTrue(quiet, "After a pause the last sentence's echo doesn't bleed into silence");
        h.succeed();
    }

    private static short[] tone(double hz, int frame) {
        short[] pcm = new short[960];
        for (int i = 0; i < 960; i++) pcm[i] = (short) (9000 * Math.sin(2 * Math.PI * hz * (frame * 960 + i) / 48000.0));
        return pcm;
    }

    private static double level(short[] clear, short[] heard) {
        double in = 0, out = 0;
        for (int i = 0; i < clear.length; i++) { in += clear[i] * (double) clear[i]; out += heard[i] * (double) heard[i]; }
        return Math.sqrt(out / in);
    }

    /** How loud a steady tone comes through once the ice has closed over it, as a fraction of the clear tone. */
    private static double toneLevel(double hz) {
        IcedVoice voice = new IcedVoice();
        double in = 0, out = 0;
        for (int frame = 0; frame < 20; frame++) {
            short[] pcm = tone(hz, frame), clear = pcm.clone();
            voice.process(pcm, true, frame * 20_000_000L);
            if (frame < 10) continue;
            for (int i = 0; i < 960; i++) { in += clear[i] * (double) clear[i]; out += pcm[i] * (double) pcm[i]; }
        }
        return Math.sqrt(out / in);
    }

    @GameTest(template="rewind_empty", batch="cryo.rework_heat_counter")
    public static void heatThawsAPlayerPrisonWithoutLeavingMovementLocked(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true), trapped = player(h, 6, false);
        try {
            CryoService.freezeSolid(trapped, 60, p);
            trapped.igniteForSeconds(2); CryoService.tick(h.getLevel().getServer());
            h.assertTrue(!CryoService.isFrozen(trapped), "Heat remains a counter to the ice shell");
            trapped.clearFire();
            h.assertTrue(!CryoService.shouldPauseMob(trapped), "Thaw must not leave a hidden simulation lock");
            h.succeed();
        } finally { clean(p, trapped); }
    }

    @GameTest(template="cryo_rework_arena", batch="cryo.rework_ride")
    public static void glacierRideUsesPhysicalIceAndRestoresItsMovementFlags(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true); p.setNoGravity(false); p.setOnGround(true);
        Vec3 start = p.position();
        h.assertTrue(CryoRideService.toggle(p, 5), "A grounded cryokinetic can step onto the ice ribbon" + ownerState(p));
        h.onEachTick(() -> {
            if (CryoRideService.isRiding(p)) {
                CryoRideService.input(p, 1, 0, false, false, false);
                CryoRideService.tick(p); // FakePlayer.tick() does not dispatch PlayerTickEvent.Post.
                p.move(MoverType.SELF, p.getDeltaMovement());
            }
        });
        h.runAfterDelay(16, () -> {
            try {
                h.assertTrue(p.position().distanceTo(start) > 1 && p.position().distanceTo(start) < 16 && p.getY() < start.y + 2,
                        "Skating produces movement along an actual ribbon without becoming free flight");
                h.assertTrue(CryoRideService.ribbonCells(p) > 1
                                && FrostConstructBlock.isFrost(h.getLevel().getBlockState(BlockPos.containing(p.position().add(0,-.08,0)))),
                        "The moving skater has actual solid ice beneath their feet");
                CryoRideService.stop(p, true);
                h.assertTrue(!CryoRideService.isRiding(p) && !p.isNoGravity(), "Stopping restores the original gravity flag");
                h.succeed();
            } finally { clean(p); }
        });
    }

    @GameTest(template="cryo_rework_arena", timeoutTicks=65, batch="cryo.rework_ride_slopes")
    public static void glacierRideKeepsMovingFromClimbToDescent(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true);
        PlayerProgressionService.setLevel(p, 3);
        Vec3 start = p.position();
        h.assertTrue(CryoRideService.toggle(p, 3), "Glacier Ride must start at its unlock level");
        double[] minTravel = {Double.POSITIVE_INFINITY};
        double[] peak = {start.y};
        h.onEachTick(() -> {
            long tick = h.getTick();
            Vec3 before = p.position();
            // Space and Shift alone carry the rider through the slope change.
            CryoRideService.input(p, 0, 0, tick <= 20, tick > 20, false);
            CryoRideService.tick(p);
            p.move(MoverType.SELF, p.getDeltaMovement());
            if (tick > 8) minTravel[0] = Math.min(minTravel[0], p.getZ() - before.z);
            peak[0] = Math.max(peak[0], p.getY());
        });
        h.runAfterDelay(43, () -> {
            try {
                h.assertTrue(peak[0] >= start.y + 2 && p.getY() < peak[0] - 1.5,
                        "Space must climb and Shift must descend at tier three, peak=" + peak[0] + ", end=" + p.getY());
                h.assertTrue(CryoRideService.isRiding(p) && minTravel[0] >= .4,
                        "Every tick after acceleration must retain forward progress, minimum=" + minTravel[0]);
                BlockPos feet = BlockPos.containing(p.position().add(0,-.08,0));
                h.assertTrue(List.of(feet, feet.below()).stream().anyMatch(pos -> {
                    var state = h.getLevel().getBlockState(pos);
                    if (!FrostConstructBlock.isFrost(state)) return false;
                    double clearance = p.getY() - (pos.getY() + state.getValue(FrostConstructBlock.FORM).top);
                    return clearance >= -.001 && clearance <= .55;
                }), "A physical ice tread must be within a half step of the descending skater at " + p.position());
                h.succeed();
            } finally { clean(p); }
        });
    }

    @GameTest(template="cryo_rework_arena", timeoutTicks=150, batch="cryo.rework_ride_ceiling")
    public static void risingRideBuildsSolidStepsButCannotClimbWithoutLimit(GameTestHelper h) {
        ServerPlayer p = player(h, 3, true); p.setNoGravity(false); p.setOnGround(true);
        double groundHeight = p.getY();
        h.assertTrue(CryoRideService.toggle(p, 5), "Rising skating must begin on actual ground" + ownerState(p));
        h.onEachTick(() -> {
            if (CryoRideService.isRiding(p)) {
                CryoRideService.input(p, 1, 0, true, false, false);
                CryoRideService.tick(p);
                p.move(MoverType.SELF, p.getDeltaMovement());
            }
        });
        h.runAfterDelay(110, () -> {
            try {
                h.assertTrue(p.getY() > groundHeight + 3 && p.getY() <= groundHeight + 6.3,
                        "Held rise must create a useful ramp while respecting its six-block ceiling");
                h.assertTrue(CryoRideService.isRiding(p)
                                && FrostConstructBlock.isFrost(h.getLevel().getBlockState(BlockPos.containing(p.position().add(0,-.08,0)))),
                        "The bounded rising path continues to support the rider with real ice");
                CryoRideService.stop(p, true);
                h.assertTrue(!p.isNoGravity(), "Leaving the raised ribbon restores ordinary gravity");
                h.succeed();
            } finally { clean(p); }
        });
    }

}
