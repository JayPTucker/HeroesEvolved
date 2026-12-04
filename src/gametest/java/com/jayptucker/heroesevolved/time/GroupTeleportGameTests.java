package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Shift + Fold Space (Group Teleport) and the Spatial Anchor take your friends with you, and only them. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GroupTeleportGameTests {
    /** A player in the level, so the fold's search finds them and a teleport moves them as it would a real client. */
    private static ServerPlayer joined(GameTestHelper h, String name, Vec3 at) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, p, CommonListenerCookie.createInitial(profile, false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) {}
        };
        p.moveTo(at.x, at.y, at.z, -90, 0);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static <T extends net.minecraft.world.entity.Mob> T creature(GameTestHelper h, EntityType<T> type, Vec3 at) {
        T creature = type.create(h.getLevel());
        creature.moveTo(at.x, at.y, at.z, 0, 0);
        creature.setNoAi(true);
        h.getLevel().addFreshEntity(creature);
        return creature;
    }

    /** Aims the traveller at the top of a floor block, as a player looking at where they want to land. */
    private static void aim(GameTestHelper h, ServerPlayer p, BlockPos floor) {
        Vec3 look = Vec3.atCenterOf(h.absolutePos(floor)).add(0, .5, 0).subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)));
        p.setYRot(yaw); p.setXRot(pitch); p.setYHeadRot(yaw);
    }

    private static boolean near(Entity e, Vec3 at) { return e.position().distanceToSqr(at) < .01; }

    /**
     * "Group Teleport" was what the HUD called Shift + Fold Space, but the fold took one creature touching you, and a
     * player only on your scoreboard team or crouching: a friend standing beside you in an ordinary world was left behind
     * (Trello). Now Shift folds up to three of the people you'd take along with you (SpaceTimeService.takes, the same
     * question the anchor and Still World ask), each landing where they stood beside you; monsters, and creatures not
     * touching you, stay.
     */
    @GameTest(template = "rewind_empty", batch = "time.group_teleport", timeoutTicks = 60)
    public static void groupTeleportTakesYourFriendsAndLeavesTheRest(GameTestHelper h) {
        var server = h.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
        Vec3 a = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        ServerPlayer p = joined(h, "traveller", a), friend = joined(h, "friend", a.add(0, 0, 2));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 5);
        var wolf = creature(h, EntityType.WOLF, a.add(-1.5, 0, 0));
        wolf.tame(p);
        var held = creature(h, EntityType.PIG, a.add(0, 0, -.95));
        var apart = creature(h, EntityType.PIG, a.add(-2, 0, 1.5));
        var foe = creature(h, EntityType.PILLAGER, a.add(.95, 0, 0));
        var fold = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
        try {
            // An ordinary co-op world: no teams, PvP off. Your friend, your wolf and the pig in your arms come; the
            // pillager at your elbow and the pig a few steps off stay.
            server.setPvpAllowed(false);
            aim(h, p, new BlockPos(8, 1, 2));
            h.assertTrue(fold.activate(new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 2, true)) == AbilityActivationResult.SUCCESS,
                    "Shift + Fold Space goes");
            Vec3 b = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 2)));
            h.assertTrue(near(p, b), "The traveller lands on the block they looked at: " + p.position() + " vs " + b);
            h.assertTrue(near(friend, b.add(0, 0, 2)), "A friend two steps away comes, still two steps away: " + friend.position());
            h.assertTrue(near(wolf, b.add(-1.5, 0, 0)), "Your wolf comes: " + wolf.position());
            h.assertTrue(near(held, b.add(0, 0, -.95)), "A creature touching you comes: " + held.position());
            h.assertTrue(near(foe, a.add(.95, 0, 0)), "A monster touching you stays: " + foe.position());
            h.assertTrue(near(apart, a.add(-2, 0, 1.5)), "A creature that isn't touching you stays: " + apart.position());
            List<Entity> arrived = List.of(p, friend, wolf, held);
            for (Entity one : arrived) for (Entity other : arrived)
                h.assertTrue(one == other || !one.getBoundingBox().intersects(other.getBoundingBox()), "Nobody lands inside anybody");

            // Without Shift the fold is yours alone.
            aim(h, p, new BlockPos(3, 1, 8));
            h.assertTrue(fold.activate(new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 2, false)) == AbilityActivationResult.SUCCESS,
                    "A plain Fold Space goes");
            Vec3 c = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 8)));
            h.assertTrue(near(p, c) && near(friend, b.add(0, 0, 2)) && near(wolf, b.add(-1.5, 0, 0)),
                    "Only the traveller moves: " + p.position() + ", friend " + friend.position());

            // The anchor asks the same question: planted here, it calls the traveller home with that friend too.
            p.setOnGround(true);
            h.assertTrue(SpaceTimeService.remember(p), "The anchor plants");
            p.teleportTo(b.x, b.y, b.z);
            h.assertTrue(SpaceTimeService.recall(p) && near(p, c), "The anchor calls the traveller home");
            h.assertTrue(near(friend, c.add(0, 0, 2)), "The friend beside them comes home too: " + friend.position());

            // With PvP on, a player who isn't on your team comes only by crouching to be taken.
            server.setPvpAllowed(true);
            h.assertTrue(!SpaceTimeService.takes(p, friend), "With PvP on, a stranger standing by is not taken");
            friend.setShiftKeyDown(true);
            h.assertTrue(SpaceTimeService.takes(p, friend), "A player crouching beside you is taken");
            h.succeed();
        } finally {
            server.setPvpAllowed(pvp);
            SpaceTimeService.forget(p);
            for (Entity e : List.of(wolf, held, apart, foe)) e.discard();
            for (ServerPlayer one : List.of(p, friend)) {
                one.serverLevel().removePlayerImmediately(one, Entity.RemovalReason.DISCARDED);
                one.connection.getConnection().channel().close();
            }
        }
    }
}
