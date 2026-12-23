package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.harness.LoadedGround;
import com.jayptucker.heroesevolved.network.MindInputPayload;
import com.jayptucker.heroesevolved.network.PuppetCorrectionPayload;
import com.jayptucker.heroesevolved.network.PuppetMovePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Puppet walked on the controller's client: the server takes its steps through the body's own collisions, refuses
 * stale or over-long ones and says so, sends back what pushed the body, keeps a possessed player's view informed, and
 * runs each body's tricks; and the puppeteer's voice comes from the body's mouth.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PuppetGameTests {
    private record Actor(ServerPlayer player, List<Packet<?>> packets, boolean previousPvp) {}

    private static Actor player(GameTestHelper h, int z) {
        boolean previousPvp = h.getLevel().getServer().isPvpAllowed();
        h.getLevel().getServer().setPvpAllowed(true);
        List<Packet<?>> packets = new ArrayList<>();
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "puppet-test")) {
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return !isAlliedTo(other); }
        };
        try {
            Connection connection = p.connection.getConnection();
            var f = Connection.class.getDeclaredField("channel");
            f.setAccessible(true);
            if (connection.channel() == null) f.set(connection, new EmbeddedChannel());
            p.connection = new ServerGamePacketListenerImpl(p.server, connection, p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) { packets.add(packet); }
                @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) { packets.add(packet); }
            };
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 35, z))));
        p.setNoGravity(true);
        p.setYRot(0);
        p.setXRot(0);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TELEPATHY_ID).unlock(ModAbilities.TELEPATHY_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TELEPATHY_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        h.getLevel().addNewPlayer(p);
        return new Actor(p, packets, previousPvp);
    }

    private static void clean(Actor... actors) {
        for (int i = actors.length - 1; i >= 0; i--) {
            Actor a = actors[i];
            TelepathyService.stopAll(a.player);
            a.player.discard();
            a.player.server.setPvpAllowed(a.previousPvp);
        }
    }

    private static List<PuppetCorrectionPayload> corrections(Actor a, int kind) {
        return a.packets.stream().filter(p -> p instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof PuppetCorrectionPayload k && k.kind() == kind)
                .map(p -> (PuppetCorrectionPayload) ((ClientboundCustomPayloadPacket) p).payload()).toList();
    }

    /** A still mob ahead of the telepath on a stone floor, read deep enough to take. */
    private static <T extends Mob> T held(GameTestHelper h, Actor a, EntityType<T> type, double ahead) {
        T mob = type.create(h.getLevel());
        Vec3 spot = a.player.position().add(0, 0, ahead);
        BlockPos under = BlockPos.containing(spot).below();
        // The floor runs well past the test's own ground, and a mob in a chunk that hasn't loaded is seen by nobody.
        LoadedGround.hold(h, under.offset(-3, 0, -3), under.offset(3, 0, -3), under.offset(-3, 0, 9), under.offset(3, 0, 9),
                under.offset(-3, 0, 20), under.offset(3, 0, 20));
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 20; z++)
                h.getLevel().setBlock(under.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
        mob.setPos(spot);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        h.getLevel().addFreshEntity(mob);
        h.assertTrue(TelepathyFocus.start(a.player, 5), "Read the mob");
        for (int n = 0; n < 35; n++) TelepathyFocus.tick(h.getLevel().getServer());
        TelepathyFocus.stop(a.player);
        h.assertTrue(PossessionService.start(a.player, mob, 5, false), "Possess the mob");
        return mob;
    }

    private static void step(Actor a, int snap, Vec3 to, Vec3 velocity) {
        PossessionService.move(a.player, new PuppetMovePayload(snap, to.x, to.y, to.z, (float) velocity.x, (float) velocity.y, (float) velocity.z,
                a.player.getYRot(), a.player.getXRot()));
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet_rules")
    public static void aBodyIsPaidForInStaminaAndEachHasItsTricks(GameTestHelper h) {
        double unlock = PossessionService.drainPerSecond(10), mid = PossessionService.drainPerSecond(15), top = PossessionService.drainPerSecond(20);
        h.assertTrue(Math.abs(unlock - com.jayptucker.heroesevolved.ability.PowerBalance.drain(PossessionService.DRAIN, -1)) < 1e-9,
                "At the Level Puppet unlocks, a held body costs the balance table's drain (" + unlock + "/s)");
        h.assertTrue(unlock > mid && mid > top && Math.abs(top - unlock / 2) < 1e-9, "It falls evenly to half by Level 20 (" + unlock + ", " + mid + ", " + top + ")");
        h.assertTrue(PossessionService.drainPerSecond(3) == unlock, "Below the unlock level it costs no more than at it");
        var level = h.getLevel();
        var zombie = EntityType.ZOMBIE.create(level);
        var creeper = EntityType.CREEPER.create(level);
        var skeleton = EntityType.SKELETON.create(level);
        var enderman = EntityType.ENDERMAN.create(level);
        var ghast = EntityType.GHAST.create(level);
        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        float walk = PuppetBodies.walkSpeed(zombie);
        h.assertTrue(walk >= .07F && walk <= .14F, "A held zombie walks at about a player's pace, not its AI's attribute (" + walk + ")");
        h.assertTrue(PuppetBodies.attack(zombie) == PuppetBodies.Trick.STRIKE, "A zombie strikes");
        h.assertTrue(PuppetBodies.attack(creeper) == PuppetBodies.Trick.SWELL, "A creeper swells");
        h.assertTrue(PuppetBodies.attack(skeleton) == PuppetBodies.Trick.ARROW, "A skeleton with a bow looses arrows");
        h.assertTrue(PuppetBodies.use(enderman) == PuppetBodies.Trick.BLINK, "An enderman blinks");
        h.assertTrue(PuppetBodies.use(zombie) == PuppetBodies.Trick.NONE, "A zombie has nothing on the use key");
        h.assertTrue(PuppetBodies.steersInThreeD(ghast) && !PuppetBodies.steersInThreeD(zombie), "A ghast flies where you look; a zombie walks");
        h.assertTrue(PuppetBodies.steering(ghast, 1, 0, -30, false, false).y > .3, "Looking up, a flier climbs");
        h.assertTrue(PuppetBodies.steering(zombie, 1, 0, -30, false, true).z < .5, "Sneaking slows a walker");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 160)
    public static void aHeldBodyCostsStaminaEverySecondUntilTheBarRunsOut(GameTestHelper h) {
        Actor a = player(h, 3);
        var mob = held(h, a, EntityType.ZOMBIE, 4);
        double[] before = {0};
        int[] strain = {0};
        h.runAfterDelay(35, () -> {
            h.assertTrue(PossessionService.controlling(a.player), "Puppet takes hold");
            h.assertTrue(com.jayptucker.heroesevolved.energy.StaminaDrain.active(a.player, PossessionService.DRAIN), "Holding the body drains stamina");
            before[0] = PlayerEnergyService.getStamina(a.player);
            strain[0] = TelepathyFocus.strain(a.player);
        });
        h.runAfterDelay(55, () -> {
            double spent = before[0] - PlayerEnergyService.getStamina(a.player), rate = com.jayptucker.heroesevolved.energy.StaminaDrain.rate(a.player);
            h.assertTrue(rate > 0 && spent > rate * .8 && spent < rate * 1.2, "A second of holding costs a second's drain (" + spent + " at " + rate + "/s)");
            h.assertTrue(TelepathyFocus.strain(a.player) == strain[0], "Holding a body builds no Mental Strain");
            PlayerEnergyService.drain(a.player, PlayerEnergyService.getStamina(a.player) - .5);
        });
        h.runAfterDelay(75, () -> {
            try {
                h.assertTrue(PossessionService.controlling(a.player) && com.jayptucker.heroesevolved.energy.OverexertionService.straining(a.player),
                        "When the bar can't pay, the hold over-exerts rather than ending");
                com.jayptucker.heroesevolved.energy.OverexertionService.collapse(a.player);
            } catch (RuntimeException e) { mob.discard(); com.jayptucker.heroesevolved.energy.OverexertionService.forget(a.player); clean(a); throw e; }
        });
        h.runAfterDelay(78, () -> {
            try {
                h.assertTrue(!PossessionService.controlling(a.player) && !com.jayptucker.heroesevolved.energy.StaminaDrain.active(a.player, PossessionService.DRAIN),
                        "When the body gives out, the telepath wakes in their own body and the drain stops");
                h.assertTrue(mob.isAlive(), "The body is let go alive");
                h.succeed();
            } finally {
                com.jayptucker.heroesevolved.energy.OverexertionService.forget(a.player);
                mob.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void theClientsStepsAreTakenButNeverThroughAWall(GameTestHelper h) {
        Actor a = player(h, 3);
        var mob = held(h, a, EntityType.ZOMBIE, 4);
        h.runAfterDelay(35, () -> {
            try {
                h.assertTrue(PossessionService.controlling(a.player), "Puppet takes hold");
                Vec3 at = mob.position();
                step(a, 0, at.add(0, 0, .3), new Vec3(0, 0, .3));
                h.assertTrue(Math.abs(mob.getZ() - (at.z + .3)) < .02, "A step from the controller's client moves the body");
                h.assertTrue(corrections(a, PuppetCorrectionPayload.SNAP).isEmpty(), "A good step needs no correction");
                BlockPos wall = mob.blockPosition().offset(0, 0, 2);
                h.getLevel().setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                h.getLevel().setBlock(wall.above(), Blocks.STONE.defaultBlockState(), 3);
                Vec3 before = mob.position();
                step(a, 0, before.add(0, 0, 1.7), new Vec3(0, 0, .5));
                h.assertTrue(mob.getBoundingBox().maxZ <= wall.getZ() + 1e-6, "A step can't carry the body into a wall");
                var snaps = corrections(a, PuppetCorrectionPayload.SNAP);
                h.assertTrue(snaps.size() == 1 && snaps.get(0).snap() == 1 && Math.abs(snaps.get(0).z() - mob.getZ()) < 1e-6,
                        "The client is told where the body stopped");
                Vec3 stopped = mob.position();
                step(a, 0, stopped.add(.5, 0, 0), Vec3.ZERO);
                h.assertTrue(mob.position().distanceTo(stopped) < 1e-6, "A step sent before the correction arrived is ignored");
                step(a, 1, stopped.add(.5, 0, 0), Vec3.ZERO);
                h.assertTrue(Math.abs(mob.getX() - (stopped.x + .5)) < .02, "Steps after the correction are taken");
                Vec3 here = mob.position();
                step(a, 1, here.add(-10, 0, 0), Vec3.ZERO);
                h.assertTrue(here.x - mob.getX() <= PossessionService.MAX_STEP + 1e-6, "No step carries the body further than a sprint-jump");
                h.assertTrue(corrections(a, PuppetCorrectionPayload.SNAP).size() == 2, "...and the client is told");
                h.succeed();
            } finally {
                mob.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void aPushOnAHeldBodyReachesItsController(GameTestHelper h) {
        Actor a = player(h, 3);
        var mob = held(h, a, EntityType.ZOMBIE, 4);
        h.runAfterDelay(35, () -> {
            try {
                step(a, 0, mob.position().add(0, 0, .2), new Vec3(0, 0, .2));
                PossessionService.tick(h.getLevel().getServer());
                h.assertTrue(corrections(a, PuppetCorrectionPayload.IMPULSE).isEmpty(), "The body's own walking is no push");
                step(a, 0, mob.position().add(0, 0, .2), new Vec3(0, 0, .2));
                mob.setDeltaMovement(mob.getDeltaMovement().add(.6, .4, 0));
                PossessionService.tick(h.getLevel().getServer());
                var pushes = corrections(a, PuppetCorrectionPayload.IMPULSE);
                h.assertTrue(pushes.size() == 1 && Math.abs(pushes.get(0).vx() - .6) < .05 && Math.abs(pushes.get(0).vy() - .4) < .05,
                        "A knock the controller didn't make is sent to their client to add");
                h.succeed();
            } finally {
                mob.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void aCreeperSwellsOnlyWhileTheAttackKeyIsHeld(GameTestHelper h) {
        Actor a = player(h, 3);
        var creeper = held(h, a, EntityType.CREEPER, 6);
        h.runAfterDelay(35, () -> {
            try {
                PossessionService.input(a.player, new MindInputPayload(0, 2, 0, 0, 0, 0, 0, false, false));
                PossessionService.tick(h.getLevel().getServer());
                h.assertTrue(creeper.getSwellDir() == 1, "Holding the attack key swells the creeper");
                PossessionService.input(a.player, new MindInputPayload(6, 0, 0, 0, 0, 0, 0, false, false));
                h.assertTrue(creeper.isAlive(), "A press doesn't strike with it");
                PossessionService.input(a.player, new MindInputPayload(0, 0, 0, 0, 0, 0, 0, false, false));
                PossessionService.tick(h.getLevel().getServer());
                h.assertTrue(creeper.getSwellDir() == -1, "Letting go calms it");
                PossessionService.end(a.player, "Release");
                h.assertTrue(creeper.getSwellDir() == -1 && creeper.isNoAi(), "Released, it is calm, and as still as it was before");
                h.succeed();
            } finally {
                creeper.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void aSkeletonLoosesAnArrowWhereItLooks(GameTestHelper h) {
        Actor a = player(h, 3);
        var level = h.getLevel();
        var held = held(h, a, EntityType.SKELETON, 4);
        held.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        h.runAfterDelay(35, () -> {
            try {
                var area = held.getBoundingBox().inflate(6);
                int before = level.getEntitiesOfClass(AbstractArrow.class, area).size();
                PossessionService.input(a.player, new MindInputPayload(6, 0, 0, 0, 0, 0, 0, false, false));
                var arrows = level.getEntitiesOfClass(AbstractArrow.class, area);
                h.assertTrue(arrows.size() == before + 1 && arrows.stream().anyMatch(x -> x.getOwner() == held && x.getDeltaMovement().z > 1),
                        "The attack key looses one of the skeleton's arrows, flying the way it looks");
                PossessionService.input(a.player, new MindInputPayload(6, 0, 0, 0, 0, 0, 0, false, false));
                h.assertTrue(level.getEntitiesOfClass(AbstractArrow.class, area).size() == before + 1, "A second press at once is too soon");
                arrows.forEach(x -> x.discard());
                h.succeed();
            } finally {
                held.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void anEndermanBlinksToTheSpotItLooksAt(GameTestHelper h) {
        Actor a = player(h, 3);
        var enderman = held(h, a, EntityType.ENDERMAN, 4);
        h.runAfterDelay(35, () -> {
            try {
                Vec3 from = enderman.position();
                // Looking down the floor, about six blocks ahead.
                PossessionService.input(a.player, new MindInputPayload(7, 0, 0, 0, 0, 0, 24, false, false));
                h.assertTrue(enderman.getZ() > from.z + 3, "The use key blinks the enderman to the spot it looks at");
                h.assertTrue(!corrections(a, PuppetCorrectionPayload.SNAP).isEmpty(), "The controller's client is told where it went");
                h.succeed();
            } finally {
                enderman.discard();
                clean(a);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void aPuppeteersVoiceComesFromTheBodysMouth(GameTestHelper h) {
        double was = MindVoiceRoutes.voiceDistance();
        MindVoiceRoutes.voiceDistance(5);
        Actor a = player(h, 3), nearBody = player(h, 3), nearTelepath = player(h, 3);
        // Out of the telepath's line of sight to the body: beside where it will stand, and behind the telepath.
        nearBody.player.setPos(a.player.position().add(2, 0, 13));
        nearTelepath.player.setPos(a.player.position().add(0, 0, -2));
        var mob = held(h, a, EntityType.ZOMBIE, 12);
        h.runAfterDelay(35, () -> {
            try {
                PossessionService.tick(h.getLevel().getServer());
                var thrown = PuppetVoice.of(a.player.getUUID());
                h.assertTrue(thrown != null, "Holding a body, the puppeteer speaks through it");
                h.assertTrue(thrown.listeners().contains(nearBody.player.getUUID()), "Someone beside the body hears it");
                h.assertTrue(!thrown.listeners().contains(nearTelepath.player.getUUID()) && !thrown.listeners().contains(a.player.getUUID()),
                        "Nobody hears it from the telepath's own entranced body");
                h.assertTrue(thrown.mouth().distanceTo(mob.getEyePosition()) < .01, "The voice comes from the body's mouth");
                PossessionService.end(a.player, "Release");
                h.assertTrue(PuppetVoice.of(a.player.getUUID()) == null, "Let go, the voice is the telepath's own again at once");
                h.succeed();
            } finally {
                MindVoiceRoutes.voiceDistance(was);
                mob.discard();
                clean(a, nearBody, nearTelepath);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "telepathy.puppet", timeoutTicks = 120)
    public static void aHeldPlayerIsToldWhereTheirBodyIs(GameTestHelper h) {
        Actor a = player(h, 3), b = player(h, 7);
        PlayerProgressionService.setLevel(b.player, 5);
        h.assertTrue(TelepathyFocus.start(a.player, 5), "Read the player");
        for (int n = 0; n < 35; n++) TelepathyFocus.tick(h.getLevel().getServer());
        TelepathyFocus.stop(a.player);
        h.assertTrue(PossessionService.start(a.player, b.player, 5, false), "Take hold of the player");
        h.runAfterDelay(35, () -> {
            try {
                h.assertTrue(PossessionService.controlling(a.player), "Control begins");
                b.packets.clear();
                Vec3 at = b.player.position();
                step(a, 0, at.add(0, 0, .4), new Vec3(0, 0, .4));
                h.assertTrue(Math.abs(b.player.getZ() - (at.z + .4)) < .02, "The controller's step moves the possessed player");
                var poses = corrections(b, PuppetCorrectionPayload.POSE);
                h.assertTrue(!poses.isEmpty() && Math.abs(poses.get(poses.size() - 1).z() - b.player.getZ()) < 1e-6,
                        "The possessed player's own client is told where their body went, so their view glides with it");
                h.assertTrue(b.packets.stream().noneMatch(p -> p instanceof ClientboundPlayerPositionPacket), "...not snapped there by teleports");
                PossessionService.end(a.player, "Release");
                h.assertTrue(b.packets.stream().anyMatch(p -> p instanceof ClientboundPlayerPositionPacket),
                        "Let go, their movement check starts afresh from where they stand");
                h.succeed();
            } finally {
                clean(a, b);
            }
        });
    }
}
